//! Mods from Modrinth (public API, no key) plus local .jar import.
//!
//! Every file is checked against Modrinth's SHA-1 and size before it lands in the
//! profile's `mods` folder. Required dependencies are resolved and installed too.
//! Installed mods are tracked in `mods/.onyx-mods.json`; jars dropped in by hand
//! show up as unmanaged entries.
use crate::{approved_url, bounded_body, client, download, safe_join, Download, Result};
use serde::{Deserialize, Serialize};
use serde_json::Value;
use std::{
    collections::HashSet,
    io::Read,
    path::{Path, PathBuf},
};

pub const API: &str = "https://api.modrinth.com/v2";
const MANIFEST: &str = ".onyx-mods.json";
const MAX_JAR: usize = 128 * 1024 * 1024;
/// The mods almost every ONYX player wants, in display order (Modrinth slugs).
/// Iris (shader loader) project id; installed automatically with the first shader pack.
pub const IRIS: &str = "YL57xq9U";
pub const ESSENTIALS: &[&str] = &[
    "fabric-api",
    "sodium",
    "lithium",
    "ferrite-core",
    "entityculling",
    "immediatelyfast",
    "iris",
    "modmenu",
];
/// What a Modrinth project is and where it lives in the game directory.
#[derive(Deserialize, Serialize, Debug, Clone, Copy, PartialEq, Eq, Default)]
#[serde(rename_all = "lowercase")]
pub enum Kind {
    #[default]
    Mod,
    Resourcepack,
    Shader,
    /// Browsed here, installed as a new profile by `modpack::install`.
    Modpack,
}
impl Kind {
    pub fn project_type(self) -> &'static str {
        match self {
            Kind::Mod => "mod",
            Kind::Resourcepack => "resourcepack",
            Kind::Shader => "shader",
            Kind::Modpack => "modpack",
        }
    }
    /// Folder inside the game directory.
    pub fn folder(self) -> &'static str {
        match self {
            Kind::Mod => "mods",
            Kind::Resourcepack => "resourcepacks",
            Kind::Shader => "shaderpacks",
            Kind::Modpack => "modpacks",
        }
    }
    fn extension(self) -> &'static str {
        match self {
            Kind::Mod => ".jar",
            Kind::Modpack => ".mrpack",
            _ => ".zip",
        }
    }
    /// Modrinth "loader" a file must declare: the profile's mod loader for mods,
    /// "minecraft" for resource packs, Iris for shaders.
    pub fn loader(self, mod_loader: &str) -> &str {
        match self {
            Kind::Mod | Kind::Modpack => mod_loader,
            Kind::Resourcepack => "minecraft",
            Kind::Shader => "iris",
        }
    }
}
/// Mod loaders ONYX can install and launch.
pub const LOADERS: &[&str] = &["fabric", "quilt", "neoforge", "forge"];

const SORTS: &[&str] = &["relevance", "downloads", "follows", "newest", "updated"];

#[derive(Deserialize, Debug, Clone, Default)]
#[serde(rename_all = "camelCase")]
pub struct SearchQuery {
    pub query: String,
    pub game_version: String,
    #[serde(default)]
    pub category: String,
    #[serde(default)]
    pub sort: String,
    #[serde(default)]
    pub offset: u32,
    #[serde(default)]
    pub kind: Kind,
    /// The profile's mod loader (only used for mods).
    #[serde(default)]
    pub loader: String,
}

#[derive(Serialize, Debug, Clone, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct ModHit {
    pub project_id: String,
    pub slug: String,
    pub title: String,
    pub description: String,
    pub author: String,
    pub icon_url: Option<String>,
    pub downloads: u64,
    pub categories: Vec<String>,
    /// Set for curated lists: has a Fabric build for the requested version.
    #[serde(skip_serializing_if = "Option::is_none")]
    pub compatible: Option<bool>,
}

#[derive(Serialize, Debug, Clone)]
#[serde(rename_all = "camelCase")]
pub struct SearchPage {
    pub hits: Vec<ModHit>,
    pub offset: u32,
    pub total: u64,
}

#[derive(Serialize, Deserialize, Debug, Clone, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct InstalledMod {
    pub project_id: String,
    pub version_id: String,
    pub title: String,
    pub version_number: String,
    pub file_name: String,
    #[serde(default)]
    pub icon_url: Option<String>,
    /// Title of the mod that pulled this one in as a dependency.
    #[serde(default)]
    pub required_by: Option<String>,
    /// false: switched off in the launcher, the file is renamed to "<file_name>.disabled".
    #[serde(default = "on", skip_serializing_if = "is_on")]
    pub enabled: bool,
}

fn on() -> bool {
    true
}
fn is_on(b: &bool) -> bool {
    *b
}

/// Suffix of a switched-off mod or pack (the game skips such files; renaming back turns it on).
pub const DISABLED: &str = ".disabled";

fn text(v: &Value, key: &str, max: usize) -> String {
    v[key]
        .as_str()
        .unwrap_or("")
        .chars()
        .filter(|c| !c.is_control())
        .take(max)
        .collect::<String>()
        .trim()
        .to_owned()
}

/// Modrinth ids are 8 base62 characters.
pub fn valid_id(id: &str) -> bool {
    (6..=16).contains(&id.len()) && id.bytes().all(|b| b.is_ascii_alphanumeric())
}

/// Only icons from Modrinth's CDN reach the UI.
pub(crate) fn icon(v: &Value) -> Option<String> {
    let raw = v["icon_url"].as_str()?;
    let url = reqwest::Url::parse(raw).ok()?;
    (url.scheme() == "https" && url.host_str() == Some("cdn.modrinth.com")).then(|| url.to_string())
}

/// A file name we are willing to write: plain name, `.jar` or `.zip`, no path parts.
pub fn valid_file_name(name: &str) -> bool {
    let lower = name.to_ascii_lowercase();
    name.len() <= 200
        && (lower.ends_with(".jar") || lower.ends_with(".zip"))
        && !name.starts_with('.')
        && !name.contains(['/', '\\', ':', '\0', '*', '?', '"', '<', '>', '|'])
        && safe_join(Path::new("mods"), name).is_ok()
}

pub fn search_url(q: &SearchQuery) -> Result<reqwest::Url> {
    if (q.game_version.is_empty() && q.kind != Kind::Modpack)
        || (!q.game_version.is_empty() && safe_join(Path::new("v"), &q.game_version).is_err())
    {
        return Err("Choose a Minecraft version for this profile first".into());
    }
    if !q.category.is_empty() && !q.category.bytes().all(|b| b.is_ascii_lowercase() || b == b'-') {
        return Err("Unknown category".into());
    }
    let loader = if q.loader.is_empty() { "fabric" } else { q.loader.as_str() };
    if q.kind == Kind::Mod && !LOADERS.contains(&loader) {
        return Err("Unknown mod loader".into());
    }
    let sort = if SORTS.contains(&q.sort.as_str()) { q.sort.as_str() } else { "relevance" };
    let mut facets = vec![vec![format!("project_type:{}", q.kind.project_type())]];
    if !q.game_version.is_empty() {
        facets.push(vec![format!("versions:{}", q.game_version)]);
    }
    match q.kind {
        Kind::Mod => facets.push(vec![format!("categories:{loader}")]),
        Kind::Shader => facets.push(vec!["categories:iris".to_string()]),
        Kind::Resourcepack | Kind::Modpack => {}
    }
    if !q.category.is_empty() {
        facets.push(vec![format!("categories:{}", q.category)]);
    }
    let mut url = approved_url(&format!("{API}/search"))?;
    url.query_pairs_mut()
        .append_pair("query", &q.query.chars().take(100).collect::<String>())
        .append_pair("facets", &serde_json::to_string(&facets).unwrap())
        .append_pair("index", sort)
        .append_pair("offset", &q.offset.min(10_000).to_string())
        .append_pair("limit", "24");
    Ok(url)
}

pub fn parse_search(body: &[u8]) -> Result<SearchPage> {
    let v: Value = serde_json::from_slice(body).map_err(|_| "Invalid Modrinth response")?;
    let hits = v["hits"]
        .as_array()
        .ok_or("Invalid Modrinth response")?
        .iter()
        .filter(|h| h["project_id"].as_str().is_some_and(valid_id))
        .map(|h| ModHit {
            project_id: text(h, "project_id", 16),
            slug: text(h, "slug", 80),
            title: text(h, "title", 80),
            description: text(h, "description", 300),
            author: text(h, "author", 60),
            icon_url: icon(h),
            downloads: h["downloads"].as_u64().unwrap_or(0),
            categories: h["display_categories"]
                .as_array()
                .or(h["categories"].as_array())
                .map(|a| {
                    a.iter()
                        .filter_map(Value::as_str)
                        .filter(|c| !LOADERS.contains(c) && !matches!(*c, "minecraft" | "iris" | "optifine" | "canvas" | "vanilla"))
                        .map(str::to_owned)
                        .take(3)
                        .collect()
                })
                .unwrap_or_default(),
            compatible: None,
        })
        .collect();
    Ok(SearchPage {
        hits,
        offset: v["offset"].as_u64().unwrap_or(0) as u32,
        total: v["total_hits"].as_u64().unwrap_or(0),
    })
}

async fn fetch(c: &reqwest::Client, url: reqwest::Url, max: usize) -> Result<Vec<u8>> {
    let r = c
        .get(url)
        .send()
        .await
        .map_err(|e| format!("Network request failed: {}", e.without_url()))?;
    match r.status().as_u16() {
        200 => {}
        404 => return Err("Modrinth: mod or version not found".into()),
        429 => return Err("Modrinth: too many requests (HTTP 429)".into()),
        s => return Err(format!("Modrinth: HTTP {s}")),
    }
    bounded_body(r, max).await
}
pub(crate) async fn get_json(c: &reqwest::Client, url: reqwest::Url, max: usize) -> Result<Value> {
    serde_json::from_slice(&fetch(c, url, max).await?).map_err(|_| "Invalid Modrinth response".into())
}

pub async fn search(q: &SearchQuery) -> Result<SearchPage> {
    let c = client()?;
    parse_search(&fetch(&c, search_url(q)?, 2 * 1024 * 1024).await?)
}

/// Curated projects (ESSENTIALS) in their fixed order, marked compatible or not.
pub fn parse_projects(body: &[u8], order: &[&str], game_version: &str, loader: &str) -> Result<Vec<ModHit>> {
    let list: Vec<Value> = serde_json::from_slice(body).map_err(|_| "Invalid Modrinth response")?;
    let has = |p: &Value, key: &str, want: &str| p[key].as_array().is_some_and(|a| a.iter().any(|x| x == want));
    Ok(order
        .iter()
        .filter_map(|slug| list.iter().find(|p| p["slug"] == *slug))
        .filter(|p| p["id"].as_str().is_some_and(valid_id))
        .map(|p| ModHit {
            project_id: text(p, "id", 16),
            slug: text(p, "slug", 80),
            title: text(p, "title", 80),
            description: text(p, "description", 300),
            author: String::new(),
            icon_url: icon(p),
            downloads: p["downloads"].as_u64().unwrap_or(0),
            categories: Vec::new(),
            compatible: Some(has(p, "loaders", loader) && has(p, "game_versions", game_version)),
        })
        .collect())
}

pub async fn essentials(game_version: &str, loader: &str) -> Result<Vec<ModHit>> {
    projects(ESSENTIALS, game_version, loader).await
}

/// Most projects one curated list (a "Paket") may name.
pub const MAX_PACK_PROJECTS: usize = 40;

/// Modrinth slugs: lowercase letters, digits, `-` and `_`.
pub fn valid_slug(slug: &str) -> bool {
    (1..=64).contains(&slug.len())
        && slug.bytes().all(|b| b.is_ascii_lowercase() || b.is_ascii_digit() || b == b'-' || b == b'_')
}

/// A curated list of projects (by slug) in the given order, each marked
/// compatible or not with the profile's Minecraft version and loader.
pub async fn projects<S: AsRef<str>>(slugs: &[S], game_version: &str, loader: &str) -> Result<Vec<ModHit>> {
    if safe_join(Path::new("v"), game_version).is_err() {
        return Err("Invalid Minecraft version".into());
    }
    let slugs: Vec<&str> = slugs.iter().map(AsRef::as_ref).collect();
    if slugs.is_empty() || slugs.len() > MAX_PACK_PROJECTS || !slugs.iter().all(|s| valid_slug(s)) {
        return Err("Invalid mod list".into());
    }
    let mut url = approved_url(&format!("{API}/projects"))?;
    url.query_pairs_mut().append_pair("ids", &serde_json::to_string(&slugs).unwrap());
    let c = client()?;
    let loader = if LOADERS.contains(&loader) { loader } else { "fabric" };
    parse_projects(&fetch(&c, url, 4 * 1024 * 1024).await?, &slugs, game_version, loader)
}

/// Newest compatible Fabric version of a project: releases first, then betas/alphas.
pub fn pick_version(list: &Value, game_version: &str, loader: &str) -> Option<Value> {
    let list = list.as_array()?;
    let fits = |v: &&Value| {
        v["loaders"].as_array().is_some_and(|l| l.iter().any(|x| x == loader))
            && v["game_versions"].as_array().is_some_and(|g| g.iter().any(|x| x == game_version))
    };
    list.iter()
        .filter(fits)
        .find(|v| v["version_type"] == "release")
        .or_else(|| list.iter().find(fits))
        .cloned()
}

/// The primary .jar of a version as a verified download.
pub fn primary_file(version: &Value, kind: Kind) -> Result<(String, Download)> {
    let files = version["files"].as_array().ok_or("Version has no files")?;
    let f = files
        .iter()
        .find(|f| f["primary"] == true)
        .or_else(|| files.first())
        .ok_or("Version has no files")?;
    let name = f["filename"].as_str().unwrap_or("");
    if !valid_file_name(name) || !name.to_ascii_lowercase().ends_with(kind.extension()) {
        return Err("Modrinth file name is not a safe file name".into());
    }
    let url = f["url"].as_str().unwrap_or("");
    approved_url(url)?;
    Ok((
        name.to_owned(),
        Download {
            url: url.to_owned(),
            sha1: f["hashes"]["sha1"].as_str().unwrap_or("").to_owned(),
            size: f["size"].as_u64().ok_or("Missing file size")?,
            path: String::new(),
        },
    ))
}

pub fn read_manifest(mods: &Path) -> Vec<InstalledMod> {
    std::fs::read(mods.join(MANIFEST))
        .ok()
        .and_then(|b| serde_json::from_slice::<Vec<InstalledMod>>(&b).ok())
        .unwrap_or_default()
        .into_iter()
        .filter(|m| valid_file_name(&m.file_name))
        .collect()
}

pub(crate) fn write_manifest(mods: &Path, list: &[InstalledMod]) -> Result<()> {
    std::fs::create_dir_all(mods).map_err(|e| e.to_string())?;
    let mut temp = tempfile::NamedTempFile::new_in(mods).map_err(|e| e.to_string())?;
    serde_json::to_writer_pretty(&mut temp, list).map_err(|e| e.to_string())?;
    temp.persist(mods.join(MANIFEST)).map_err(|e| e.to_string())?;
    Ok(())
}

/// Manifest entries whose file exists, plus hand-placed jars (empty project id).
pub fn installed(mods: &Path) -> Vec<InstalledMod> {
    let mut list: Vec<InstalledMod> = read_manifest(mods)
        .into_iter()
        .filter_map(|mut m| {
            if mods.join(&m.file_name).is_file() {
                m.enabled = true;
            } else if mods.join(format!("{}{DISABLED}", m.file_name)).is_file() {
                m.enabled = false;
            } else {
                return None;
            }
            Some(m)
        })
        .collect();
    let known: HashSet<String> = list.iter().map(|m| m.file_name.to_lowercase()).collect();
    if let Ok(dir) = std::fs::read_dir(mods) {
        let mut extra: Vec<InstalledMod> = dir
            .flatten()
            .filter_map(|e| e.file_name().into_string().ok())
            .map(|n| match n.strip_suffix(DISABLED) {
                Some(base) => (base.to_owned(), false),
                None => (n, true),
            })
            .filter(|(n, _)| valid_file_name(n) && !known.contains(&n.to_lowercase()))
            .map(|(n, enabled)| InstalledMod {
                project_id: String::new(),
                version_id: String::new(),
                title: n.trim_end_matches(".jar").to_owned(),
                version_number: String::new(),
                file_name: n,
                icon_url: None,
                required_by: None,
                enabled,
            })
            .collect();
        extra.sort_by(|a, b| a.title.to_lowercase().cmp(&b.title.to_lowercase()));
        list.extend(extra);
    }
    list
}

/// Installs a project (newest compatible Fabric build) and its required dependencies.
/// Returns the mods that were added or updated.
pub async fn install(
    project_id: &str,
    game_version: &str,
    mod_loader: &str,
    kind: Kind,
    mods: &Path,
) -> Result<Vec<InstalledMod>> {
    if kind == Kind::Modpack {
        return Err("Modpacks are installed as a new profile".into());
    }
    if kind == Kind::Mod && !LOADERS.contains(&mod_loader) {
        return Err("Mods require a mod loader profile".into());
    }
    let loader = kind.loader(mod_loader);
    if !valid_id(project_id) {
        return Err("Invalid Modrinth project".into());
    }
    let c = client()?;
    let mut manifest = read_manifest(mods);
    let mut added = Vec::new();
    let mut seen = HashSet::new();
    // (project, pinned version, title of the mod that needs it)
    let mut queue: Vec<(String, Option<String>, Option<String>)> = vec![(project_id.to_owned(), None, None)];
    while let Some((project, pinned, required_by)) = queue.pop() {
        if !seen.insert(project.clone()) || seen.len() > 60 {
            continue;
        }
        let is_root = project == project_id;
        if !is_root
            && manifest
                .iter()
                .any(|m| m.project_id == project && mods.join(&m.file_name).is_file())
        {
            continue; // dependency already there
        }
        let version = match pinned.filter(|v| valid_id(v)) {
            Some(id) => get_json(&c, approved_url(&format!("{API}/version/{id}"))?, 1024 * 1024).await?,
            None => {
                let mut url = approved_url(&format!("{API}/project/{project}/version"))?;
                url.query_pairs_mut()
                    .append_pair("loaders", &format!("[\"{loader}\"]"))
                    .append_pair("game_versions", &format!("[\"{game_version}\"]"));
                let list = get_json(&c, url, 8 * 1024 * 1024).await?;
                pick_version(&list, game_version, loader).ok_or_else(|| {
                    format!("No {loader} build for Minecraft {game_version} (Modrinth project {project})")
                })?
            }
        };
        let info = get_json(&c, approved_url(&format!("{API}/project/{project}"))?, 1024 * 1024).await?;
        let title = text(&info, "title", 80);
        let (file_name, file) = primary_file(&version, kind)?;
        let target = safe_join(mods, &file_name)?;
        download(&c, &file, &target).await?;
        // Replace an older file of the same project.
        if let Some(old) = manifest.iter().find(|m| m.project_id == project) {
            if !old.file_name.eq_ignore_ascii_case(&file_name) {
                let _ = std::fs::remove_file(mods.join(&old.file_name));
            }
            let _ = std::fs::remove_file(mods.join(format!("{}{DISABLED}", old.file_name)));
        }
        manifest.retain(|m| m.project_id != project && !m.file_name.eq_ignore_ascii_case(&file_name));
        let entry = InstalledMod {
            project_id: project.clone(),
            version_id: text(&version, "id", 16),
            title: if title.is_empty() { file_name.clone() } else { title.clone() },
            version_number: text(&version, "version_number", 60),
            file_name,
            icon_url: icon(&info),
            required_by: required_by.clone(),
            enabled: true,
        };
        manifest.push(entry.clone());
        write_manifest(mods, &manifest)?;
        let needed_by = entry.title.clone();
        added.push(entry);
        let deps = if kind == Kind::Mod { version["dependencies"].as_array() } else { None };
        for d in deps.into_iter().flatten() {
            if d["dependency_type"] != "required" {
                continue;
            }
            let dep_project = d["project_id"].as_str().filter(|p| valid_id(p));
            let dep_version = d["version_id"].as_str().map(str::to_owned);
            if let Some(p) = dep_project {
                queue.push((p.to_owned(), dep_version, Some(needed_by.clone())));
            } else if let Some(vid) = dep_version.filter(|v| valid_id(v)) {
                // Only a version id: look up its project.
                let v = get_json(&c, approved_url(&format!("{API}/version/{vid}"))?, 1024 * 1024).await?;
                if let Some(p) = v["project_id"].as_str().filter(|p| valid_id(p)) {
                    queue.push((p.to_owned(), Some(vid), Some(needed_by.clone())));
                }
            }
        }
    }
    Ok(added)
}

/// Deletes a mod file and its manifest entry.
pub fn remove(mods: &Path, file_name: &str) -> Result<()> {
    if !valid_file_name(file_name) {
        return Err("Invalid mod file".into());
    }
    let path = safe_join(mods, file_name)?;
    if path.is_file() {
        std::fs::remove_file(&path).map_err(|e| e.to_string())?;
    }
    let off = safe_join(mods, &format!("{file_name}{DISABLED}"))?;
    if off.is_file() {
        std::fs::remove_file(&off).map_err(|e| e.to_string())?;
    }
    let mut manifest = read_manifest(mods);
    let before = manifest.len();
    manifest.retain(|m| !m.file_name.eq_ignore_ascii_case(file_name));
    if manifest.len() != before {
        write_manifest(mods, &manifest)?;
    }
    Ok(())
}

/// Checks that bytes are a Fabric mod jar (zip with fabric.mod.json) and stores it.
pub fn import_jar(mods: &Path, file_name: &str, bytes: &[u8]) -> Result<PathBuf> {
    if !valid_file_name(file_name) || !file_name.to_ascii_lowercase().ends_with(".jar") {
        return Err("Only .jar files with a plain name can be imported".into());
    }
    if bytes.len() > MAX_JAR {
        return Err("Mod file is larger than 128 MB".into());
    }
    if !bytes.starts_with(b"PK\x03\x04") {
        return Err("Not a .jar archive".into());
    }
    let mut zip = zip::ZipArchive::new(std::io::Cursor::new(bytes)).map_err(|_| "Not a valid .jar archive")?;
    // Any supported loader's mod descriptor marks a real mod.
    const DESCRIPTORS: &[&str] =
        &["fabric.mod.json", "quilt.mod.json", "META-INF/mods.toml", "META-INF/neoforge.mods.toml"];
    let found = DESCRIPTORS.iter().find(|d| zip.by_name(d).is_ok()).ok_or("Not a mod (no fabric.mod.json, quilt.mod.json or mods.toml)")?;
    let mut meta = String::new();
    zip.by_name(found)
        .map_err(|_| "Unreadable mod descriptor")?
        .take(256 * 1024)
        .read_to_string(&mut meta)
        .map_err(|_| "Unreadable mod descriptor")?;
    if found.ends_with(".json") {
        serde_json::from_str::<Value>(meta.trim_start_matches('\u{feff}')).map_err(|_| "Invalid mod descriptor")?;
    }
    std::fs::create_dir_all(mods).map_err(|e| e.to_string())?;
    let target = safe_join(mods, file_name)?;
    let mut temp = tempfile::NamedTempFile::new_in(mods).map_err(|e| e.to_string())?;
    std::io::Write::write_all(&mut temp, bytes).map_err(|e| e.to_string())?;
    temp.persist(&target).map_err(|e| e.to_string())?;
    Ok(target)
}

/// Switches a mod (or pack) on or off by renaming it to and from "<name>.disabled". Nothing is deleted,
/// so it can always be undone. Already in the wanted state: nothing happens.
pub fn set_enabled(mods: &Path, file_name: &str, enabled: bool) -> Result<()> {
    if !valid_file_name(file_name) {
        return Err("Invalid mod file".into());
    }
    let on = safe_join(mods, file_name)?;
    let off = safe_join(mods, &format!("{file_name}{DISABLED}"))?;
    let (from, to) = if enabled { (&off, &on) } else { (&on, &off) };
    if !from.is_file() {
        return if to.is_file() { Ok(()) } else { Err("Mod file not found".into()) };
    }
    if to.exists() {
        return Err("Both an active and a switched-off copy exist".into());
    }
    std::fs::rename(from, to).map_err(|e| e.to_string())
}

#[cfg(test)]
mod tests {
    #[test]
    fn mods_switch_off_and_on_by_renaming() {
        let dir = tempfile::tempdir().unwrap();
        let m = dir.path();
        std::fs::write(m.join("sodium.jar"), b"x").unwrap();
        std::fs::write(m.join("other.jar.disabled"), b"y").unwrap();
        super::write_manifest(m, &[super::InstalledMod {
            project_id: "AANobbMI".into(), version_id: "v".into(), title: "Sodium".into(), version_number: "1".into(),
            file_name: "sodium.jar".into(), icon_url: None, required_by: None, enabled: true,
        }]).unwrap();
        super::set_enabled(m, "sodium.jar", false).unwrap();
        assert!(!m.join("sodium.jar").exists() && m.join("sodium.jar.disabled").is_file());
        let list = super::installed(m);
        assert_eq!(list.len(), 2);
        assert!(list.iter().all(|x| !x.enabled));
        assert_eq!(list[0].title, "Sodium");
        assert_eq!(list[1].file_name, "other.jar");
        super::set_enabled(m, "sodium.jar", false).unwrap(); // already off: fine
        super::set_enabled(m, "other.jar", true).unwrap();
        assert!(m.join("other.jar").is_file());
        assert!(super::set_enabled(m, "../evil.jar", true).is_err());
        assert!(super::set_enabled(m, "missing.jar", true).is_err());
        super::remove(m, "sodium.jar").unwrap();
        assert!(!m.join("sodium.jar.disabled").exists());
        assert_eq!(super::installed(m).len(), 1);
    }

    use super::*;

    #[test]
    fn search_url_filters_fabric_and_version() {
        let q = SearchQuery {
            query: "sodium".into(),
            game_version: "1.21.11".into(),
            category: "optimization".into(),
            sort: "downloads".into(),
            offset: 24,
            kind: Kind::Mod,
            loader: "fabric".into(),
        };
        let url = search_url(&q).unwrap();
        assert_eq!(url.host_str(), Some("api.modrinth.com"));
        let pairs: std::collections::HashMap<_, _> = url.query_pairs().into_owned().collect();
        assert_eq!(pairs["index"], "downloads");
        assert!(pairs["facets"].contains("categories:fabric"));
        assert!(pairs["facets"].contains("versions:1.21.11"));
        assert!(pairs["facets"].contains("categories:optimization"));
        assert!(search_url(&SearchQuery { category: "../x".into(), ..q.clone() }).is_err());
        let shader = search_url(&SearchQuery { kind: Kind::Shader, category: "".into(), ..q.clone() }).unwrap();
        let facets: String = shader.query_pairs().find(|(k, _)| k == "facets").unwrap().1.into_owned();
        assert!(facets.contains("project_type:shader") && facets.contains("categories:iris"));
        assert!(search_url(&SearchQuery { loader: "evil".into(), ..q.clone() }).is_err());
        assert!(search_url(&SearchQuery { game_version: "".into(), ..q }).is_err());
    }

    #[test]
    fn parses_hits_and_drops_foreign_icons() {
        let body = br#"{"hits":[
          {"project_id":"AANobbMI","slug":"sodium","title":"Sodium","description":"Fast","author":"jellysquid3",
           "icon_url":"https://cdn.modrinth.com/data/AANobbMI/icon.png","downloads":5,"display_categories":["optimization","fabric"]},
          {"project_id":"../bad","title":"x"},
          {"project_id":"P7dR8mSH","title":"API","icon_url":"https://evil.example/x.png"}
        ],"offset":0,"total_hits":2}"#;
        let page = parse_search(body).unwrap();
        assert_eq!(page.hits.len(), 2);
        assert_eq!(page.hits[0].categories, vec!["optimization"]);
        assert!(page.hits[0].icon_url.is_some());
        assert!(page.hits[1].icon_url.is_none());
    }

    #[test]
    fn picks_release_for_version_and_safe_file() {
        let list = serde_json::json!([
          {"id":"b1","version_type":"beta","loaders":["fabric"],"game_versions":["1.21.11"]},
          {"id":"r0","version_type":"release","loaders":["forge"],"game_versions":["1.21.11"]},
          {"id":"r1","version_type":"release","loaders":["fabric","quilt"],"game_versions":["1.21.11"],
           "files":[{"primary":true,"filename":"sodium.jar","url":"https://cdn.modrinth.com/data/x/sodium.jar","size":10,
                     "hashes":{"sha1":"0123456789abcdef0123456789abcdef01234567"}}]}
        ]);
        let v = pick_version(&list, "1.21.11", "fabric").unwrap();
        assert_eq!(v["id"], "r1");
        let (name, d) = primary_file(&v, Kind::Mod).unwrap();
        assert!(primary_file(&v, Kind::Shader).is_err());
        assert_eq!(name, "sodium.jar");
        assert_eq!(d.size, 10);
        assert!(pick_version(&list, "1.20.1", "fabric").is_none());
        assert_eq!(pick_version(&list, "1.21.11", "forge").unwrap()["id"], "r0");
        let mut bad = v.clone();
        bad["files"][0]["filename"] = "../../evil.jar".into();
        assert!(primary_file(&bad, Kind::Mod).is_err());
        bad["files"][0]["filename"] = "ok.jar".into();
        bad["files"][0]["url"] = "https://evil.example/ok.jar".into();
        assert!(primary_file(&bad, Kind::Mod).is_err());
    }

    #[test]
    fn essentials_keep_order_and_flag_compatibility() {
        let body = br#"[
          {"id":"AANobbMI","slug":"sodium","title":"Sodium","loaders":["fabric"],"game_versions":["1.21.11"]},
          {"id":"P7dR8mSH","slug":"fabric-api","title":"Fabric API","loaders":["fabric"],"game_versions":["1.21.10"]}
        ]"#;
        let list = parse_projects(body, ESSENTIALS, "1.21.11", "fabric").unwrap();
        assert_eq!(list[0].title, "Fabric API");
        assert_eq!(list[0].compatible, Some(false));
        assert_eq!(list[1].compatible, Some(true));
    }

    #[test]
    fn slugs_are_plain_modrinth_names() {
        assert!(valid_slug("fabric-api"));
        assert!(valid_slug("better-ping-display-fabric"));
        assert!(valid_slug("3dskinlayers"));
        assert!(!valid_slug(""));
        assert!(!valid_slug("Sodium"));
        assert!(!valid_slug("../x"));
        assert!(!valid_slug("a\"]"));
        assert!(!valid_slug(&"a".repeat(65)));
    }

    #[test]
    fn file_names_are_plain_jars() {
        assert!(valid_file_name("sodium-fabric-0.6.jar"));
        assert!(!valid_file_name("a/b.jar"));
        assert!(!valid_file_name("..\\x.jar"));
        assert!(!valid_file_name("x.exe"));
        assert!(!valid_file_name(".onyx-mods.json"));
        assert!(!valid_file_name("CON.jar"));
    }

    #[test]
    fn import_requires_fabric_jar_and_lists_and_removes() {
        let dir = tempfile::tempdir().unwrap();
        let mods = dir.path().join("mods");
        let mut buf = std::io::Cursor::new(Vec::new());
        {
            let mut z = zip::ZipWriter::new(&mut buf);
            z.start_file("fabric.mod.json", zip::write::SimpleFileOptions::default()).unwrap();
            std::io::Write::write_all(&mut z, br#"{"id":"demo"}"#).unwrap();
            z.finish().unwrap();
        }
        let jar = buf.into_inner();
        assert!(import_jar(&mods, "demo.jar", b"MZ not a jar").is_err());
        assert!(import_jar(&mods, "../demo.jar", &jar).is_err());
        import_jar(&mods, "demo.jar", &jar).unwrap();
        let list = installed(&mods);
        assert_eq!(list.len(), 1);
        assert_eq!(list[0].title, "demo");
        assert!(list[0].project_id.is_empty());
        remove(&mods, "demo.jar").unwrap();
        assert!(installed(&mods).is_empty());
    }
}
