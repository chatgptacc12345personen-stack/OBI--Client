//! Brings every mod of a profile up to date, imported ones too, and makes the set startable.
//!
//! Mods are recognised by the SHA-1 of their file (Modrinth knows every file it hosts), so it does not matter
//! where a jar came from. New files are downloaded and checked next to the mods folder first; then the whole set
//! is checked the way Fabric checks it (required mods, their versions, the Minecraft version, "breaks").
//! Only a set that fits is moved into place. Every replaced file goes to `.obi-mods/backup/<time>`, so the last
//! update can be taken back. Mods without a known source stay as they are. Nothing is ever deleted outright.
use crate::mods::{self, InstalledMod, Kind, API, DISABLED};
use crate::{approved_url, bounded_body, client, download, safe_join, Progress, Result};
use futures_util::StreamExt;
use serde::{Deserialize, Serialize};
use serde_json::{json, Value};
use sha1::{Digest, Sha1};
use std::collections::{HashMap, HashSet};
use std::io::Read;
use std::path::{Path, PathBuf};
use std::time::Duration;

/// Next to the mods folder: backups and the last report.
pub const DIR: &str = ".obi-mods";
const STATE: &str = "state.json";
const LOG: &str = "log.json";
const KEEP_BACKUPS: usize = 5;
/// An unchanged mods folder is not checked again before this many seconds.
const FRESH: u64 = 6 * 3600;
/// Brought by Fabric itself or by the game.
const BUILTIN: &[&str] = &["minecraft", "java", "fabricloader", "fabric-loader", "mixinextras", "quilt_loader", "quilt_base"];
/// OBI's own mod: the launcher writes it before every start.
const OWN: &[&str] = &["obi-cosmetics", "onyx-cosmetics"];

/* ---------- What a jar says about itself ---------- */

#[derive(Clone, Debug, Default, PartialEq)]
pub struct Jar {
    pub id: String,
    pub name: String,
    pub version: String,
    /// every id it brings (own, "provides", nested jars) with its version
    pub ids: Vec<(String, String)>,
    pub depends: Vec<(String, Vec<String>)>,
    pub breaks: Vec<(String, Vec<String>)>,
}

fn predicates(v: &Value) -> Vec<String> {
    match v {
        Value::String(s) => vec![s.clone()],
        Value::Array(a) => a.iter().filter_map(|x| x.as_str().map(String::from)).collect(),
        _ => vec!["*".into()],
    }
}

fn fabric_json<R: Read + std::io::Seek>(zip: &mut zip::ZipArchive<R>) -> Option<Value> {
    let mut text = String::new();
    zip.by_name("fabric.mod.json").ok()?.take(1024 * 1024).read_to_string(&mut text).ok()?;
    // some mods put real line breaks into their description, Fabric allows that
    let text: String = text.chars().map(|c| if c.is_control() { ' ' } else { c }).collect();
    serde_json::from_str(text.trim_start_matches('\u{feff}')).ok()
}

fn read_zip<R: Read + std::io::Seek>(zip: &mut zip::ZipArchive<R>, depth: u32) -> Option<Jar> {
    let v = fabric_json(zip)?;
    let word = |k: &str| v[k].as_str().unwrap_or("").to_owned();
    let mut jar = Jar { id: word("id"), name: word("name"), version: word("version"), ..Jar::default() };
    if jar.name.is_empty() {
        jar.name = jar.id.clone();
    }
    jar.ids.push((jar.id.clone(), jar.version.clone()));
    for p in v["provides"].as_array().into_iter().flatten().filter_map(Value::as_str) {
        jar.ids.push((p.to_owned(), jar.version.clone()));
    }
    // a mod for servers only is not loaded in the client, so what it needs does not matter
    if v["environment"] != "server" {
        let map = |k: &str| v[k].as_object().map(|o| o.iter().map(|(id, p)| (id.clone(), predicates(p))).collect()).unwrap_or_default();
        jar.depends = map("depends");
        jar.breaks = map("breaks");
    }
    if depth < 3 {
        for file in v["jars"].as_array().into_iter().flatten().filter_map(|j| j["file"].as_str()).take(200) {
            let mut bytes = Vec::new();
            let ok = zip.by_name(file).ok().and_then(|f| f.take(64 * 1024 * 1024).read_to_end(&mut bytes).ok());
            if ok.is_none() {
                continue;
            }
            if let Some(inner) = zip::ZipArchive::new(std::io::Cursor::new(bytes)).ok().and_then(|mut z| read_zip(&mut z, depth + 1)) {
                jar.ids.extend(inner.ids);
            }
        }
    }
    Some(jar)
}

/// Err: the file is no readable archive. Ok(None): readable, but no Fabric mod.
pub fn read_jar(path: &Path) -> std::result::Result<Option<Jar>, ()> {
    let file = std::fs::File::open(path).map_err(|_| ())?;
    let mut zip = zip::ZipArchive::new(std::io::BufReader::new(file)).map_err(|_| ())?;
    Ok(read_zip(&mut zip, 0))
}

/* ---------- Versions, compared like Fabric does ---------- */

#[derive(Clone, Debug, PartialEq)]
struct Ver {
    nums: Vec<u64>,
    pre: Option<String>,
}

fn ver(s: &str) -> Option<Ver> {
    let s = s.trim().split('+').next()?;
    let (core, pre) = match s.split_once('-') {
        Some((c, p)) => (c, Some(p.to_owned())),
        None => (s, None),
    };
    let nums: Option<Vec<u64>> = core.split('.').map(|n| n.parse().ok()).collect();
    nums.filter(|n| !n.is_empty()).map(|nums| Ver { nums, pre })
}

fn compare(a: &Ver, b: &Ver) -> std::cmp::Ordering {
    use std::cmp::Ordering::*;
    for i in 0..a.nums.len().max(b.nums.len()) {
        let o = a.nums.get(i).unwrap_or(&0).cmp(b.nums.get(i).unwrap_or(&0));
        if o != Equal {
            return o;
        }
    }
    match (&a.pre, &b.pre) {
        (None, None) => Equal,
        (None, Some(_)) => Greater,
        (Some(_), None) => Less,
        (Some(x), Some(y)) => {
            let (mut x, mut y) = (x.split('.').filter(|p| !p.is_empty()), y.split('.').filter(|p| !p.is_empty()));
            loop {
                let o = match (x.next(), y.next()) {
                    (None, None) => return Equal,
                    (None, Some(_)) => return Less,
                    (Some(_), None) => return Greater,
                    (Some(p), Some(q)) => match (p.parse::<u64>(), q.parse::<u64>()) {
                        (Ok(p), Ok(q)) => p.cmp(&q),
                        (Ok(_), Err(_)) => Less,
                        (Err(_), Ok(_)) => Greater,
                        _ => p.cmp(q),
                    },
                };
                if o != Equal {
                    return o;
                }
            }
        }
    }
}

/// One term such as ">=1.21", "~1.21.1" or "1.21.x". None: cannot be judged.
fn term(t: &str, v: &Ver) -> Option<bool> {
    use std::cmp::Ordering::*;
    if t == "*" {
        return Some(true);
    }
    let op = [">=", "<=", ">", "<", "=", "~", "^"].into_iter().find(|o| t.starts_with(o)).unwrap_or("");
    let rest = &t[op.len()..];
    let parts: Vec<&str> = rest.split('.').collect();
    if let Some(i) = parts.iter().position(|p| matches!(*p, "x" | "X" | "*")) {
        if !matches!(op, "" | "=") {
            return None;
        }
        let want: Option<Vec<u64>> = parts[..i].iter().map(|n| n.parse().ok()).collect();
        return want.map(|w| w.iter().enumerate().all(|(i, n)| v.nums.get(i).unwrap_or(&0) == n));
    }
    let w = ver(rest)?;
    let o = compare(v, &w);
    let same = |n: usize| (0..n).all(|i| v.nums.get(i).unwrap_or(&0) == w.nums.get(i).unwrap_or(&0));
    Some(match op {
        ">=" => o != Less,
        "<=" => o != Greater,
        ">" => o == Greater,
        "<" => o == Less,
        "~" => o != Less && same(2),
        "^" => o != Less && same(1),
        _ => o == Equal,
    })
}

/// Does `version` meet one of the predicates? None when that cannot be judged (then nothing is changed).
pub fn meets(version: &str, any_of: &[String]) -> Option<bool> {
    if any_of.is_empty() || any_of.iter().any(|p| p.trim().is_empty() || p.trim() == "*") {
        return Some(true);
    }
    let v = ver(version)?;
    let mut unknown = false;
    for p in any_of {
        let terms: Vec<Option<bool>> = p.split_whitespace().map(|t| term(t, &v)).collect();
        if terms.iter().all(|t| *t == Some(true)) {
            return Some(true);
        }
        unknown |= !terms.contains(&Some(false));
    }
    if unknown { None } else { Some(false) }
}

/* ---------- Is a set of mods startable? ---------- */

#[derive(Clone, Debug, PartialEq)]
enum Problem {
    /// built for another Minecraft version
    Minecraft { at: usize },
    Missing { at: usize, id: String, want: Vec<String> },
    Wrong { at: usize, dep: usize, id: String, want: Vec<String> },
    Breaks { at: usize, other: usize, id: String, bad: Vec<String> },
}

/// Everything Fabric would refuse to start with. `None` entries are switched off or no Fabric mods.
fn problems(set: &[Option<&Jar>], minecraft: &str) -> Vec<Problem> {
    let mut out = vec![];
    // first the Minecraft version: what it removes can leave gaps elsewhere
    for (at, j) in set.iter().enumerate() {
        let Some(j) = j else { continue };
        let no = |list: &[(String, Vec<String>)], want: bool| list.iter().any(|(id, p)| id == "minecraft" && meets(minecraft, p) == Some(want));
        if no(&j.depends, false) || no(&j.breaks, true) {
            out.push(Problem::Minecraft { at });
        }
    }
    let find = |id: &str| -> Vec<(usize, &str)> {
        set.iter().enumerate().filter_map(|(i, j)| j.map(|j| (i, j)))
            .flat_map(|(i, j)| j.ids.iter().filter(|(x, _)| x == id).map(move |(_, v)| (i, v.as_str()))).collect()
    };
    for (at, j) in set.iter().enumerate() {
        let Some(j) = j else { continue };
        for (id, want) in j.depends.iter().filter(|(id, _)| !BUILTIN.contains(&id.as_str())) {
            let there = find(id);
            if there.is_empty() {
                out.push(Problem::Missing { at, id: id.clone(), want: want.clone() });
            } else if there.iter().all(|(_, v)| meets(v, want) == Some(false)) {
                // the mod itself rather than a copy inside another one
                let dep = there.iter().find(|(i, _)| set[*i].is_some_and(|d| d.id == *id)).unwrap_or(&there[0]).0;
                out.push(Problem::Wrong { at, dep, id: id.clone(), want: want.clone() });
            }
        }
        for (id, bad) in j.breaks.iter().filter(|(id, _)| !BUILTIN.contains(&id.as_str())) {
            if let Some((other, _)) = find(id).into_iter().find(|(i, v)| *i != at && meets(v, bad) == Some(true)) {
                out.push(Problem::Breaks { at, other, id: id.clone(), bad: bad.clone() });
            }
        }
    }
    out
}

/* ---------- Report and saved state ---------- */

#[derive(Clone, Debug, Default, Serialize, Deserialize, PartialEq)]
#[serde(rename_all = "camelCase", default)]
pub struct Change {
    pub title: String,
    pub file: String,
    pub from: String,
    pub to: String,
    /// for added mods: who needs it; for switched-off ones: minecraft, missing, version, conflict or broken
    pub reason: String,
    /// the other mod or the Minecraft version the reason is about
    pub detail: String,
}

#[derive(Clone, Debug, Default, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct Report {
    pub checked_at: u64,
    pub game_version: String,
    pub loader: String,
    pub total: usize,
    pub updated: Vec<Change>,
    pub added: Vec<Change>,
    pub switched_off: Vec<Change>,
    pub switched_on: Vec<Change>,
    /// newer versions that do not go together with the other mods
    pub kept: Vec<Change>,
    /// no source found on Modrinth
    pub unknown: Vec<String>,
    /// downloads that failed; those mods stayed as they were
    pub failed: Vec<String>,
    /// backup folder of this run ("" = nothing changed)
    pub backup: String,
}
impl Report {
    pub fn changed(&self) -> bool {
        !(self.updated.is_empty() && self.added.is_empty() && self.switched_off.is_empty() && self.switched_on.is_empty())
    }
}

#[derive(Clone, Debug, Default, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct State {
    /// what was in the folder when it was last checked
    pub fingerprint: String,
    pub last_check: u64,
    /// the last run that changed something
    pub last_change: Option<Report>,
    pub last: Option<Report>,
    /// the player took an update back: no automatic updates here until they ask for one
    pub paused: bool,
    /// project -> version that crashed here and was taken back; a newer one is tried again
    pub held: HashMap<String, String>,
}

/// One rename, relative to the game folder. Undo goes through them backwards.
#[derive(Clone, Debug, Serialize, Deserialize)]
struct Move {
    from: String,
    to: String,
}
#[derive(Clone, Debug, Default, Serialize, Deserialize)]
struct Log {
    moves: Vec<Move>,
    /// new file name -> (old file name, project, new version id)
    replaced: HashMap<String, (String, String, String)>,
    manifest: Vec<InstalledMod>,
    /// holds a file that Modrinth does not have: this backup is never cleaned up
    keep: bool,
}

pub fn now() -> u64 {
    std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH).map(|d| d.as_secs()).unwrap_or(0)
}
pub fn state(game: &Path) -> State {
    std::fs::read(game.join(DIR).join(STATE)).ok().and_then(|b| serde_json::from_slice(&b).ok()).unwrap_or_default()
}
fn save<T: Serialize>(path: &Path, value: &T) -> Result<()> {
    let dir = path.parent().ok_or("Invalid folder")?;
    std::fs::create_dir_all(dir).map_err(|e| e.to_string())?;
    let mut temp = tempfile::NamedTempFile::new_in(dir).map_err(|e| e.to_string())?;
    serde_json::to_writer_pretty(&mut temp, value).map_err(|e| e.to_string())?;
    temp.persist(path).map_err(|e| e.to_string())?;
    Ok(())
}
fn save_state(game: &Path, s: &State) -> Result<()> {
    save(&game.join(DIR).join(STATE), s)
}

/// Jars in the mods folder as (name without ".disabled", switched on).
fn files(mods: &Path) -> Vec<(String, bool)> {
    let mut v: Vec<(String, bool)> = std::fs::read_dir(mods).into_iter().flatten().flatten()
        .filter(|e| e.path().is_file())
        .filter_map(|e| e.file_name().into_string().ok())
        .map(|n| match n.strip_suffix(DISABLED) { Some(b) => (b.to_owned(), false), None => (n, true) })
        .filter(|(n, _)| mods::valid_file_name(n) && n.to_ascii_lowercase().ends_with(".jar"))
        .collect();
    v.sort();
    v.truncate(1000);
    v
}
fn fingerprint(mods: &Path, version: &str, loader: &str) -> String {
    let mut h = Sha1::new();
    h.update(format!("{version}|{loader}"));
    for (n, on) in files(mods) {
        h.update(format!("|{n}{on}"));
    }
    format!("{:x}", h.finalize())
}

/// Should the automatic check before a start run now?
pub fn due(game: &Path, version: &str, loader: &str) -> bool {
    let s = state(game);
    let dir = game.join("mods");
    !s.paused && !files(&dir).is_empty()
        && (s.fingerprint != fingerprint(&dir, version, loader) || now().saturating_sub(s.last_check) >= FRESH)
}

/* ---------- Modrinth ---------- */

struct Net {
    c: reqwest::Client,
    loaders: Vec<String>,
    version: String,
    lists: HashMap<String, Vec<Value>>,
}
impl Net {
    fn new(version: &str, loader: &str) -> Result<Self> {
        let mut loaders = vec![loader.to_owned()];
        if loader == "quilt" {
            loaders.push("fabric".into()); // Quilt runs Fabric mods too
        }
        Ok(Self { c: client()?, loaders, version: version.to_owned(), lists: HashMap::new() })
    }
    async fn post(&self, path: &str, body: Value) -> Result<Value> {
        let r = self.c.post(approved_url(&format!("{API}/{path}"))?).json(&body).send().await
            .map_err(|e| format!("Network request failed: {}", e.without_url()))?;
        match r.status().as_u16() {
            200 => {}
            429 => return Err("Modrinth: too many requests (HTTP 429)".into()),
            s => return Err(format!("Modrinth: HTTP {s}")),
        }
        serde_json::from_slice(&bounded_body(r, 32 * 1024 * 1024).await?).map_err(|_| "Invalid Modrinth response".into())
    }
    fn fits(&self, v: &Value) -> bool {
        let has = |k: &str, w: &str| v[k].as_array().is_some_and(|a| a.iter().any(|x| x == w));
        has("game_versions", &self.version) && self.loaders.iter().any(|l| has("loaders", l))
    }
    /// Fitting versions of a project (id or slug), newest first, releases before betas. Unknown project: empty.
    async fn list(&mut self, project: &str) -> Result<Vec<Value>> {
        if let Some(l) = self.lists.get(project) {
            return Ok(l.clone());
        }
        if !mods::valid_id(project) && !mods::valid_slug(project) {
            return Ok(vec![]);
        }
        let mut url = approved_url(&format!("{API}/project/{project}/version"))?;
        url.query_pairs_mut()
            .append_pair("loaders", &json!(self.loaders).to_string())
            .append_pair("game_versions", &json!([self.version]).to_string());
        let list = match mods::get_json(&self.c, url, 16 * 1024 * 1024).await {
            Ok(v) => v.as_array().cloned().unwrap_or_default(),
            Err(e) if e.contains("not found") => vec![],
            Err(e) => return Err(e),
        };
        let mut list: Vec<Value> = list.into_iter().filter(|v| self.fits(v)).collect();
        list.sort_by_key(|v| v["version_type"] != "release"); // stable: keeps newest first
        self.lists.insert(project.to_owned(), list.clone());
        Ok(list)
    }
    async fn version(&self, id: &str) -> Result<Option<Value>> {
        if !mods::valid_id(id) {
            return Ok(None);
        }
        match mods::get_json(&self.c, approved_url(&format!("{API}/version/{id}"))?, 2 * 1024 * 1024).await {
            Ok(v) => Ok(Some(v)),
            Err(e) if e.contains("not found") => Ok(None),
            Err(e) => Err(e),
        }
    }
}

fn id_of(v: &Value) -> &str {
    v["id"].as_str().unwrap_or("")
}
fn project_of(v: &Value) -> &str {
    v["project_id"].as_str().unwrap_or("")
}
fn number_of(v: &Value) -> String {
    v["version_number"].as_str().unwrap_or("").chars().filter(|c| !c.is_control()).take(60).collect()
}

/// A mod id as a Modrinth slug, most likely first.
fn slugs(id: &str) -> Vec<String> {
    let low = id.to_lowercase();
    if low == "fabric" || low == "fabric-api-base" || (low.starts_with("fabric-") && low.rsplit('-').next().is_some_and(|t| t.starts_with('v') && t[1..].parse::<u32>().is_ok())) {
        return vec!["fabric-api".into()];
    }
    let known = match low.as_str() {
        "cloth-config2" => "cloth-config",
        "yet_another_config_lib_v3" | "yet-another-config-lib" => "yacl",
        "placeholder-api" => "placeholder-api",
        "geckolib3" => "geckolib",
        "architectury" => "architectury-api",
        _ => "",
    };
    let mut out: Vec<String> = [known.to_owned(), low.clone(), low.replace('_', "-")].into_iter().filter(|s| mods::valid_slug(s)).collect();
    out.dedup();
    out
}

/* ---------- One run ---------- */

/// A jar as it is now, or (added mods) as it will be.
struct Slot {
    /// None for added mods
    old_file: Option<String>,
    was_on: bool,
    on: bool,
    old_jar: Option<Jar>,
    old_version: Option<Value>,
    broken: bool,
    /// the file is one Modrinth has
    known: bool,
    project: String,
    /// the new version with its downloaded file
    new: Option<(Value, PathBuf, Option<Jar>)>,
    off_reason: Option<(String, String)>,
    needed_by: String,
}
impl Slot {
    fn jar(&self) -> Option<&Jar> {
        match &self.new {
            Some((_, _, j)) => j.as_ref(),
            None => self.old_jar.as_ref(),
        }
    }
    fn version(&self) -> Option<&Value> {
        self.new.as_ref().map(|n| &n.0).or(self.old_version.as_ref())
    }
    fn title(&self) -> String {
        self.jar().or(self.old_jar.as_ref()).map(|j| j.name.clone()).filter(|n| !n.is_empty())
            .or_else(|| self.old_file.as_ref().map(|f| f.trim_end_matches(".jar").to_owned()))
            .unwrap_or_default()
    }
}

struct Run<'a> {
    net: Net,
    stage: &'a Path,
    minecraft: String,
    slots: Vec<Slot>,
    tried: HashSet<(usize, String)>,
    kept: Vec<Change>,
    failed: Vec<String>,
}
impl Run<'_> {
    /// Downloads a version into the staging folder (once) and reads it.
    async fn fetch(&self, v: &Value) -> Result<(PathBuf, Option<Jar>)> {
        fetch(&self.net.c, self.stage, v).await
    }
    fn active(&self) -> Vec<Option<&Jar>> {
        self.slots.iter().map(|s| if s.on { s.jar() } else { None }).collect()
    }
    fn minecraft_ok(&self, j: &Jar) -> bool {
        problems(&[Some(j)], &self.minecraft).iter().all(|p| !matches!(p, Problem::Minecraft { .. }))
    }
    fn off(&mut self, at: usize, reason: &str, detail: String) {
        self.slots[at].on = false;
        self.slots[at].off_reason = Some((reason.into(), detail));
    }
    /// Takes the planned update of one mod back, if the old file works on this Minecraft version.
    fn revert(&mut self, at: usize, because: String) -> bool {
        let s = &self.slots[at];
        let (Some((v, _, _)), Some(old)) = (&s.new, &s.old_jar) else { return false };
        if s.broken || !self.minecraft_ok(old) {
            return false;
        }
        let c = Change { title: s.title(), file: s.old_file.clone().unwrap_or_default(), from: old.version.clone(), to: number_of(v), reason: "version".into(), detail: because };
        self.kept.push(c);
        self.slots[at].new = None;
        true
    }
    /// Tries versions of one mod until one brings `id` in a wanted version.
    async fn swap(&mut self, at: usize, versions: Vec<Value>, id: &str, ok: impl Fn(&str) -> bool) -> Result<bool> {
        for v in versions {
            if !self.tried.insert((at, id_of(&v).to_owned())) {
                continue;
            }
            let (path, jar) = self.fetch(&v).await?;
            let good = jar.as_ref().is_some_and(|j| self.minecraft_ok(j) && j.ids.iter().any(|(x, n)| x == id && ok(n)));
            if good {
                self.slots[at].new = Some((v, path, jar));
                return Ok(true);
            }
        }
        Ok(false)
    }
    /// The versions a mod names on Modrinth for the project it needs.
    async fn pinned(&self, by: usize, project: &str) -> Result<Vec<Value>> {
        let ids: Vec<String> = self.slots[by].version().and_then(|v| v["dependencies"].as_array()).into_iter().flatten()
            .filter(|d| d["project_id"].as_str() == Some(project)).filter_map(|d| d["version_id"].as_str().map(String::from)).collect();
        let mut out = vec![];
        for id in ids {
            out.extend(self.net.version(&id).await?.filter(|v| self.net.fits(v)));
        }
        Ok(out)
    }
    /// Gets a missing mod: one that is switched off here, one its Modrinth page names, or one with that name.
    async fn add(&mut self, by: usize, id: &str, want: &[String]) -> Result<bool> {
        let by_title = self.slots[by].title();
        let good = |j: &Jar| j.ids.iter().any(|(x, v)| x == id && meets(v, want) != Some(false));
        if let Some(i) = (0..self.slots.len()).find(|&i| !self.slots[i].on && self.slots[i].off_reason.is_none() && self.slots[i].jar().is_some_and(|j| good(j) && self.minecraft_ok(j))) {
            self.slots[i].on = true;
            self.slots[i].needed_by = by_title;
            return Ok(true);
        }
        let mut projects: Vec<String> = self.slots[by].version().and_then(|v| v["dependencies"].as_array()).into_iter().flatten()
            .filter(|d| d["dependency_type"] == "required").filter_map(|d| d["project_id"].as_str().map(String::from)).collect();
        // the most likely one first: a listed project whose files name the id
        projects.retain(|p| !self.slots.iter().any(|s| s.project == *p && s.on));
        projects.extend(slugs(id));
        for p in projects {
            let mut versions = self.pinned(by, &p).await?;
            versions.extend(self.net.list(&p).await?.into_iter().take(3));
            for v in versions {
                let (path, jar) = self.fetch(&v).await?;
                if !jar.as_ref().is_some_and(|j| good(j) && self.minecraft_ok(j)) {
                    if jar.as_ref().is_some_and(|j| !j.ids.iter().any(|(x, _)| x == id)) {
                        break; // another mod, older versions of it will not help
                    }
                    continue;
                }
                let project = project_of(&v).to_owned();
                self.slots.push(Slot { old_file: None, was_on: false, on: true, old_jar: None, old_version: None, broken: false, known: true, project, new: Some((v, path, jar)), off_reason: None, needed_by: by_title });
                return Ok(true);
            }
        }
        Ok(false)
    }

    /// Changes the set until Fabric would start it. Only what surely stops the game is switched off.
    async fn settle(&mut self) -> Result<()> {
        for _ in 0..200 {
            let Some(p) = problems(&self.active(), &self.minecraft).into_iter().next() else { return Ok(()) };
            match p {
                Problem::Minecraft { at } => {
                    if self.slots[at].new.is_some() && self.revert(at, format!("Minecraft {}", self.minecraft)) {
                        continue;
                    }
                    self.off(at, "minecraft", self.minecraft.clone());
                }
                Problem::Missing { at, id, want } => {
                    if self.add(at, &id, &want).await? || self.revert_for(at, &id, &want) {
                        continue;
                    }
                    self.off(at, "missing", id);
                }
                Problem::Wrong { at, dep, id, want } => {
                    let project = self.slots[dep].project.clone();
                    let ok = |v: &str| meets(v, &want) != Some(false);
                    let own = self.slots[dep].known || self.slots[dep].broken;
                    if own && !project.is_empty() {
                        let pinned = self.pinned(at, &project).await?;
                        if self.swap(dep, pinned, &id, ok).await? {
                            continue;
                        }
                    }
                    let old_ok = self.slots[dep].new.is_some() && self.slots[dep].old_jar.as_ref().is_some_and(|j| j.ids.iter().any(|(x, v)| *x == id && ok(v)));
                    let who = self.slots[at].title();
                    if old_ok && self.revert(dep, who) {
                        continue;
                    }
                    if own && !project.is_empty() {
                        let list = self.net.list(&project).await?.into_iter().take(4).collect();
                        if self.swap(dep, list, &id, ok).await? {
                            continue;
                        }
                    }
                    let other = self.slots[dep].title();
                    if !self.revert(at, other.clone()) {
                        self.off(at, "version", other);
                    }
                }
                Problem::Breaks { at, other, id, bad } => {
                    let ok = |v: &str| meets(v, &bad) != Some(true);
                    let (a, o) = (self.slots[at].title(), self.slots[other].title());
                    let old_ok = self.slots[other].new.is_some() && self.slots[other].old_jar.as_ref().is_some_and(|j| j.ids.iter().filter(|(x, _)| *x == id).all(|(_, v)| ok(v)));
                    if old_ok && self.revert(other, a.clone()) {
                        continue;
                    }
                    let project = self.slots[other].project.clone();
                    if self.slots[other].known && !project.is_empty() {
                        let list = self.net.list(&project).await?.into_iter().take(4).collect();
                        if self.swap(other, list, &id, ok).await? {
                            continue;
                        }
                    }
                    if self.revert(at, o.clone()) {
                        continue;
                    }
                    // the one nobody else needs goes
                    let set = self.active();
                    let needed = |i: usize| set[i].is_some_and(|j| set.iter().enumerate().any(|(k, s)| k != i && s.is_some_and(|s| s.depends.iter().any(|(d, _)| j.ids.iter().any(|(x, _)| x == d)))));
                    if needed(other) && !needed(at) { self.off(at, "conflict", o) } else { self.off(other, "conflict", a) }
                }
            }
        }
        Err("The mods could not be brought together".into())
    }
    /// A new version needs something that cannot be found: stay on the old one if that did not need it.
    fn revert_for(&mut self, at: usize, id: &str, want: &[String]) -> bool {
        let needs = self.slots[at].old_jar.as_ref().is_some_and(|j| j.depends.iter().any(|(d, w)| d == id && w == want));
        !needs && self.revert(at, id.to_owned())
    }
}

async fn fetch(c: &reqwest::Client, stage: &Path, v: &Value) -> Result<(PathBuf, Option<Jar>)> {
    let (_, file) = mods::primary_file(v, Kind::Mod)?;
    let path = safe_join(stage, &format!("{}.jar", file.sha1))?;
    download(c, &file, &path).await?;
    let p = path.clone();
    let jar = tokio::task::spawn_blocking(move || read_jar(&p)).await.map_err(|_| "Reading a mod failed")?.map_err(|_| "Not a valid .jar archive")?;
    Ok((path, jar))
}

fn sha1_file(path: &Path) -> Result<String> {
    let mut f = std::fs::File::open(path).map_err(|e| e.to_string())?;
    let mut h = Sha1::new();
    std::io::copy(&mut f, &mut h).map_err(|e| e.to_string())?;
    Ok(format!("{:x}", h.finalize()))
}

/// Updates all mods of the profile and gets what is missing. On an error nothing was changed.
pub async fn run(game: &Path, version: &str, loader: &str, notify: impl Fn(Progress) + Send + Sync) -> Result<Report> {
    if !mods::LOADERS.contains(&loader) {
        return Err("Mods require a mod loader profile".into());
    }
    if version.is_empty() || safe_join(Path::new("v"), version).is_err() {
        return Err("Choose a Minecraft version for this profile first".into());
    }
    let dir = game.join("mods");
    let mut st = state(game);
    let phase = |completed, total| notify(Progress { phase: "Mods".into(), completed, total });
    phase(0, 1);

    // 1. what is there
    let manifest = mods::read_manifest(&dir);
    let scan_dir = dir.clone();
    let scanned = tokio::task::spawn_blocking(move || -> Result<Vec<_>> {
        let mut out = vec![];
        for (name, on) in files(&scan_dir) {
            let path = scan_dir.join(if on { name.clone() } else { format!("{name}{DISABLED}") });
            out.push((name, on, sha1_file(&path)?, read_jar(&path)));
        }
        Ok(out)
    }).await.map_err(|_| "Reading the mods failed")??;
    let mut hashes = vec![];
    let mut slots = vec![];
    for (name, on, sha1, jar) in scanned {
        let broken = jar.is_err();
        let jar = jar.ok().flatten();
        if jar.as_ref().is_some_and(|j| OWN.contains(&j.id.as_str())) {
            continue;
        }
        let project = manifest.iter().find(|m| m.file_name.eq_ignore_ascii_case(&name)).map(|m| m.project_id.clone()).unwrap_or_default();
        hashes.push(sha1);
        slots.push(Slot { old_file: Some(name), was_on: on, on, old_jar: jar, old_version: None, broken, known: false, project, new: None, off_reason: None, needed_by: String::new() });
    }
    let mut report = Report { checked_at: now(), game_version: version.into(), loader: loader.into(), total: slots.len(), ..Report::default() };
    if slots.is_empty() {
        return Ok(report);
    }

    // 2. which mods these are and what is newest for this Minecraft version
    let net = Net::new(version, loader)?;
    let body = json!({ "hashes": hashes, "algorithm": "sha1" });
    let mut wanted = body.clone();
    wanted["loaders"] = json!(net.loaders);
    wanted["game_versions"] = json!([version]);
    // offline or Modrinth down: give up quickly, the game should start all the same
    let (known, newest) = tokio::time::timeout(Duration::from_secs(20), async {
        tokio::try_join!(net.post("version_files", body), net.post("version_files/update", wanted))
    }).await.map_err(|_| "Network request failed: Modrinth timed out")??;

    let parent = game.join(DIR);
    std::fs::create_dir_all(&parent).map_err(|e| e.to_string())?;
    let stage = tempfile::Builder::new().prefix("new-").tempdir_in(&parent).map_err(|e| e.to_string())?;
    let mut run = Run { net, stage: stage.path(), minecraft: version.into(), slots, tried: HashSet::new(), kept: vec![], failed: vec![] };

    let mut plan: Vec<(usize, Value)> = vec![];
    for i in 0..run.slots.len() {
        let (hash, s) = (&hashes[i], &mut run.slots[i]);
        let cur = known.get(hash).cloned();
        if let Some(v) = &cur {
            s.project = project_of(v).to_owned();
            s.known = true;
            // an extra file of a version (sources, a second edition): not what "newest version" would bring
            let main = mods::primary_file(v, Kind::Mod).is_ok_and(|(_, f)| f.sha1.eq_ignore_ascii_case(hash));
            s.old_version = cur.clone();
            if !main {
                s.project.clear();
                continue;
            }
        }
        let fits_now = cur.as_ref().is_some_and(|v| run.net.fits(v));
        let mut next = newest.get(hash).cloned().filter(|v| run.net.fits(v));
        let project = run.slots[i].project.clone();
        // releases before betas; a file changed by hand or broken is found by its project
        let look = !project.is_empty() && (next.as_ref().is_some_and(|v| v["version_type"] != "release") || (cur.is_none() && run.slots[i].broken));
        if look {
            next = run.net.list(&project).await?.into_iter().next();
        }
        let Some(next) = next else { continue };
        let (Some(cur), false) = (&cur, run.slots[i].broken) else {
            plan.push((i, next));
            continue;
        };
        let newer = next["date_published"].as_str() > cur["date_published"].as_str();
        if id_of(&next) != id_of(cur) && (newer || !fits_now) && st.held.get(&project).map(String::as_str) != Some(id_of(&next)) {
            plan.push((i, next));
        }
    }
    // unknown files that cannot run on this Minecraft version: the mod's own page, checked by its id
    for i in 0..run.slots.len() {
        let s = &run.slots[i];
        let Some(j) = s.old_jar.clone().filter(|j| !s.known && !run.minecraft_ok(j)) else { continue };
        'found: for slug in slugs(&j.id) {
            for v in run.net.list(&slug).await?.into_iter().take(1) {
                if let Ok((path, Some(n))) = run.fetch(&v).await {
                    if n.id == j.id && run.minecraft_ok(&n) {
                        run.slots[i].project = project_of(&v).to_owned();
                        run.slots[i].new = Some((v, path, Some(n)));
                        break 'found;
                    }
                }
            }
        }
    }

    // 3. download everything next to the mods folder, a few at a time
    let total = plan.len();
    let mut done = 0;
    let (c, stage_dir) = (run.net.c.clone(), stage.path().to_path_buf());
    let mut jobs = futures_util::stream::iter(plan.into_iter().map(|(i, v)| {
        let (c, stage_dir) = (c.clone(), stage_dir.clone());
        async move { let r = fetch(&c, &stage_dir, &v).await; (i, v, r) }
    })).buffer_unordered(4);
    while let Some((i, v, r)) = jobs.next().await {
        done += 1;
        phase(done, total);
        match r {
            Ok((path, jar)) => run.slots[i].new = Some((v, path, jar)),
            Err(_) => { let t = run.slots[i].title(); run.failed.push(t) }
        }
    }
    drop(jobs);

    // 4. do they go together? (only Fabric's rules are known here)
    for s in run.slots.iter_mut().filter(|s| s.broken && s.new.is_none() && s.on) {
        s.on = false;
        s.off_reason = Some(("broken".into(), String::new()));
    }
    // the same mod twice: the newer file stays on
    for i in 0..run.slots.len() {
        for k in i + 1..run.slots.len() {
            let (a, b) = (&run.slots[i], &run.slots[k]);
            let (Some(x), Some(y)) = (a.jar(), b.jar()) else { continue };
            if !(a.on && b.on && x.id == y.id && !x.id.is_empty()) {
                continue;
            }
            let first_newer = matches!((ver(&x.version), ver(&y.version)), (Some(x), Some(y)) if compare(&x, &y) != std::cmp::Ordering::Less);
            let (stays, goes) = if first_newer { (i, k) } else { (k, i) };
            let title = run.slots[stays].title();
            run.slots[goes].new = None;
            run.off(goes, "twice", title);
        }
    }
    if loader == "fabric" {
        run.settle().await?;
    }

    // 5. put it in place
    report.unknown = run.slots.iter().filter(|s| s.old_file.is_some() && !s.known && s.new.is_none()).map(Slot::title).collect();
    report.failed = run.failed.clone();
    report.kept = run.kept.clone();
    let ids: Vec<&str> = run.slots.iter().filter(|s| !s.project.is_empty()).map(|s| s.project.as_str()).collect();
    let pages = pages(&run.net.c, &ids).await;
    apply(game, &run.slots, manifest, &pages, &mut report)?;
    st.fingerprint = fingerprint(&dir, version, loader);
    st.last_check = report.checked_at;
    st.last = Some(report.clone());
    if report.changed() {
        st.last_change = Some(report.clone());
    }
    st.paused = false;
    save_state(game, &st)?;
    phase(1, 1);
    Ok(report)
}

/// Titles and icons; without them the names from the files are used.
async fn pages(c: &reqwest::Client, ids: &[&str]) -> HashMap<String, (String, Option<String>)> {
    let mut out = HashMap::new();
    for part in ids.chunks(100) {
        let Ok(mut url) = approved_url(&format!("{API}/projects")) else { continue };
        url.query_pairs_mut().append_pair("ids", &json!(part).to_string());
        let Ok(list) = mods::get_json(c, url, 16 * 1024 * 1024).await else { continue };
        for p in list.as_array().into_iter().flatten() {
            let title: String = p["title"].as_str().unwrap_or("").chars().filter(|c| !c.is_control()).take(80).collect();
            if let (Some(id), false) = (p["id"].as_str(), title.is_empty()) {
                out.insert(id.to_owned(), (title, mods::icon(p)));
            }
        }
    }
    out
}

fn apply(game: &Path, slots: &[Slot], mut manifest: Vec<InstalledMod>, pages: &HashMap<String, (String, Option<String>)>, report: &mut Report) -> Result<()> {
    let mods_dir = game.join("mods");
    let mut stamp = report.checked_at;
    while game.join(DIR).join("backup").join(stamp.to_string()).exists() {
        stamp += 1;
    }
    let backup = format!("{DIR}/backup/{stamp}");
    let mut log = Log { manifest: manifest.clone(), ..Log::default() };
    let suffix = |on: bool| if on { "" } else { DISABLED };
    let mut taken: HashSet<String> = slots.iter().filter(|s| s.new.is_none()).filter_map(|s| s.old_file.as_ref().map(|f| f.to_lowercase())).collect();
    // old files leave first, so a new file can have the same name
    let (mut leave, mut arrive) = (vec![], vec![]);
    for s in slots {
        let title = pages.get(&s.project).map(|p| p.0.clone()).unwrap_or_else(|| s.title());
        let old = s.old_file.clone().unwrap_or_default();
        let old_number = s.old_version.as_ref().map(number_of).or_else(|| s.old_jar.as_ref().map(|j| j.version.clone())).unwrap_or_default();
        let mut change = Change { title: title.clone(), file: old.clone(), from: old_number, ..Change::default() };
        let mut file_name = old.clone();
        if let Some((v, path, _)) = &s.new {
            file_name = mods::primary_file(v, Kind::Mod)?.0;
            if !taken.insert(file_name.to_lowercase()) {
                file_name = format!("{}-{file_name}", id_of(v));
                taken.insert(file_name.to_lowercase());
            }
            if s.old_file.is_some() {
                leave.push(Move { from: format!("mods/{old}{}", suffix(s.was_on)), to: format!("{backup}/{old}{}", suffix(s.was_on)) });
                log.keep |= !s.known;
                log.replaced.insert(file_name.clone(), (old.clone(), s.project.clone(), id_of(v).to_owned()));
            }
            let staged = path.strip_prefix(game).map_err(|_| "Invalid folder")?.to_string_lossy().replace('\\', "/");
            arrive.push(Move { from: staged, to: format!("mods/{file_name}{}", suffix(s.on)) });
            change.to = number_of(v);
            change.file = file_name.clone();
            if s.old_file.is_some() { report.updated.push(change.clone()) } else {
                report.added.push(Change { reason: s.needed_by.clone(), ..change.clone() });
            }
        } else if s.on != s.was_on {
            arrive.push(Move { from: format!("mods/{old}{}", suffix(s.was_on)), to: format!("mods/{old}{}", suffix(s.on)) });
        }
        if s.old_file.is_some() && s.on != s.was_on {
            if s.on {
                report.switched_on.push(Change { reason: s.needed_by.clone(), ..change.clone() });
            } else {
                let (reason, detail) = s.off_reason.clone().unwrap_or_default();
                report.switched_off.push(Change { reason, detail, ..change.clone() });
            }
        }
        // the list in the launcher: recognised mods get their name, picture and version
        if let Some(v) = s.version().filter(|_| !s.project.is_empty()) {
            let before = manifest.iter().find(|m| m.file_name.eq_ignore_ascii_case(&old)).cloned();
            manifest.retain(|m| !m.file_name.eq_ignore_ascii_case(&old) && !m.file_name.eq_ignore_ascii_case(&file_name));
            manifest.push(InstalledMod {
                project_id: s.project.clone(),
                version_id: id_of(v).to_owned(),
                title,
                version_number: number_of(v),
                file_name,
                icon_url: pages.get(&s.project).and_then(|p| p.1.clone()).or_else(|| before.as_ref().and_then(|b| b.icon_url.clone())),
                required_by: before.and_then(|b| b.required_by).or_else(|| (s.old_file.is_none()).then(|| s.needed_by.clone())),
                enabled: true,
            });
        }
    }
    let moves: Vec<Move> = leave.into_iter().chain(arrive).collect();
    if !moves.is_empty() {
        std::fs::create_dir_all(game.join(&backup)).map_err(|e| e.to_string())?;
        // the log first: a crash in between can still be taken back
        log.moves = moves;
        save(&game.join(&backup).join(LOG), &log)?;
        for (i, m) in log.moves.iter().enumerate() {
            let to = game.join(&m.to);
            let r = if to.exists() { Err("A file with this name already exists".to_string()) } else { std::fs::rename(game.join(&m.from), &to).map_err(|e| e.to_string()) };
            if let Err(e) = r {
                for m in log.moves[..i].iter().rev() {
                    let _ = std::fs::rename(game.join(&m.to), game.join(&m.from));
                }
                let _ = std::fs::remove_file(game.join(&backup).join(LOG));
                let _ = std::fs::remove_dir(game.join(&backup));
                return Err(format!("Mods could not be replaced: {e}"));
            }
        }
        report.backup = stamp.to_string();
    }
    mods::write_manifest(&mods_dir, &manifest)?;
    clean_backups(game);
    Ok(())
}

fn backups(game: &Path) -> Vec<(u64, PathBuf)> {
    let mut v: Vec<(u64, PathBuf)> = std::fs::read_dir(game.join(DIR).join("backup")).into_iter().flatten().flatten()
        .filter_map(|e| Some((e.file_name().to_str()?.parse().ok()?, e.path()))).collect();
    v.sort();
    v
}
fn read_log(dir: &Path) -> Option<Log> {
    std::fs::read(dir.join(LOG)).ok().and_then(|b| serde_json::from_slice(&b).ok())
}
/// Old backups go once there are more than a few, but only when Modrinth still has every file in them.
fn clean_backups(game: &Path) {
    let all = backups(game);
    for (_, dir) in all.iter().take(all.len().saturating_sub(KEEP_BACKUPS)) {
        if read_log(dir).is_some_and(|l| !l.keep) {
            let _ = std::fs::remove_dir_all(dir);
        }
    }
}

/// Takes the last update back, file by file. Files the player has changed since then are left alone.
pub fn undo(game: &Path) -> Result<()> {
    let mut st = state(game);
    let stamp = st.last_change.as_ref().map(|r| r.backup.clone()).filter(|b| !b.is_empty() && b.bytes().all(|c| c.is_ascii_digit())).ok_or("There is no mod update to take back")?;
    let dir = game.join(DIR).join("backup").join(&stamp);
    let log = read_log(&dir).ok_or("There is no mod update to take back")?;
    let taken_out = dir.join("undone");
    std::fs::create_dir_all(&taken_out).map_err(|e| e.to_string())?;
    let mut done: Vec<(PathBuf, PathBuf)> = vec![];
    for m in log.moves.iter().rev() {
        safe_join(game, &m.from)?;
        let now = safe_join(game, &m.to)?;
        // switched on or off since then: take the file as it is called now
        let now = if now.is_file() { now } else {
            let other = m.to.strip_suffix(DISABLED).map(String::from).unwrap_or_else(|| format!("{}{DISABLED}", m.to));
            safe_join(game, &other)?
        };
        let back = if m.from.contains("/new-") { taken_out.join(m.to.rsplit('/').next().unwrap_or("mod.jar")) } else { game.join(&m.from) };
        if !now.is_file() || back.exists() {
            continue;
        }
        if let Err(e) = std::fs::rename(&now, &back) {
            for (a, b) in done.iter().rev() {
                let _ = std::fs::rename(b, a);
            }
            return Err(format!("Mods could not be replaced: {e}"));
        }
        done.push((now, back));
    }
    mods::write_manifest(&game.join("mods"), &log.manifest)?;
    st.paused = true;
    st.last_change = None;
    save_state(game, &st)
}

/// The file OBI replaced with `file` in the last update, if it is still there.
fn replaced(game: &Path, file: &str) -> Option<(PathBuf, String, String, String)> {
    let (_, dir) = backups(game).into_iter().next_back()?;
    let (old, project, version) = read_log(&dir)?.replaced.get(file)?.clone();
    dir.join(&old).is_file().then_some((dir, old, project, version))
}
pub fn can_restore(game: &Path, file: &str) -> bool {
    mods::valid_file_name(file) && replaced(game, file).is_some() && game.join("mods").join(file).is_file()
}

/// Puts one mod back to the version before the last update and skips the new version from now on.
/// With `again` the new version comes back.
pub fn restore(game: &Path, file: &str, again: bool) -> Result<()> {
    if !mods::valid_file_name(file) {
        return Err("Invalid mod file".into());
    }
    let mods_dir = game.join("mods");
    let (dir, old, project, version) = if again {
        let (_, dir) = backups(game).into_iter().next_back().ok_or("Mod file not found")?;
        let (o, p, v) = read_log(&dir).and_then(|l| l.replaced.get(file).cloned()).ok_or("Mod file not found")?;
        (dir, o, p, v)
    } else {
        replaced(game, file).ok_or("Mod file not found")?
    };
    let aside = dir.join(format!("{file}.new"));
    let (new, old_here, old_there) = (mods_dir.join(file), mods_dir.join(&old), dir.join(&old));
    let io = |e: std::io::Error| format!("Mods could not be replaced: {e}");
    let mut st = state(game);
    if again {
        std::fs::rename(&old_here, &old_there).map_err(io)?;
        std::fs::rename(&aside, &new).map_err(io)?;
        st.held.remove(&project);
    } else {
        std::fs::rename(&new, &aside).map_err(io)?;
        if let Err(e) = std::fs::rename(&old_there, &old_here) {
            let _ = std::fs::rename(&aside, &new);
            return Err(io(e));
        }
        st.held.insert(project, version);
    }
    // the list keeps its entry under the file that is there now
    let (gone, here) = if again { (&old, file) } else { (&file.to_owned(), old.as_str()) };
    let mut list = mods::read_manifest(&mods_dir);
    let before = read_log(&dir).and_then(|l| l.manifest.into_iter().find(|m| m.file_name == here));
    if let Some(m) = list.iter_mut().find(|m| m.file_name.eq_ignore_ascii_case(gone)) {
        m.file_name = here.to_owned();
        match before {
            Some(b) => { m.version_id = b.version_id; m.version_number = b.version_number }
            None => m.version_number.clear(),
        }
    }
    mods::write_manifest(&mods_dir, &list)?;
    save_state(game, &st)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn p(s: &str) -> Vec<String> {
        vec![s.into()]
    }
    fn jar(id: &str, version: &str, depends: &[(&str, &str)], breaks: &[(&str, &str)]) -> Jar {
        let map = |l: &[(&str, &str)]| l.iter().map(|(a, b)| (a.to_string(), p(b))).collect();
        Jar { id: id.into(), name: id.into(), version: version.into(), ids: vec![(id.into(), version.into())], depends: map(depends), breaks: map(breaks) }
    }
    fn write_jar(path: &Path, id: &str, version: &str) {
        let mut z = zip::ZipWriter::new(std::fs::File::create(path).unwrap());
        z.start_file("fabric.mod.json", zip::write::SimpleFileOptions::default()).unwrap();
        std::io::Write::write_all(&mut z, json!({"id": id, "name": id, "version": version}).to_string().as_bytes()).unwrap();
        z.finish().unwrap();
    }

    #[test]
    fn versions_are_judged_like_fabric() {
        for (v, want, r) in [
            ("1.21.11", ">=1.21", Some(true)), ("1.21.11", "~1.21.1", Some(true)), ("1.21.11", "1.21.x", Some(true)),
            ("1.21.11", ">=1.21 <1.21.5", Some(false)), ("1.21.11", "1.21.1", Some(false)), ("26.4", "^26.1", Some(true)),
            ("26.4", "~26.1", Some(false)), ("1.21", ">=1.21-", Some(true)), ("1.21", "<1.21-", Some(false)), ("1.21.2-rc.1", "<1.21.2", Some(true)),
            ("0.8.2-beta.1+mc1.21.11", ">=0.8.2-beta.2", Some(false)), ("0.8.2-beta.10", ">0.8.2-beta.9", Some(true)),
            ("0.6.13+mc1.21.4", "0.6.x", Some(true)), ("1.21.11", "*", Some(true)), ("1.21.11", "1.21.11", Some(true)),
            ("25w14a", ">=1.21", None), ("1.21.11", ">=25w14a", None), ("${version}", ">=1", None),
        ] {
            assert_eq!(meets(v, &p(want)), r, "{v} {want}");
        }
        assert_eq!(meets("1.21.11", &["1.21.1".into(), "1.21.11".into()]), Some(true));
        assert_eq!(meets("1.21.11", &["1.21.1".into(), "abc".into()]), None);
    }

    #[test]
    fn finds_what_stops_the_start() {
        let a = jar("iris", "1.8", &[("sodium", "0.6.x"), ("minecraft", "1.21.4"), ("fabricloader", ">=99")], &[]);
        let b = jar("sodium", "0.7.0", &[("fabric-api", "*")], &[("optifabric", "*")]);
        let c = jar("optifabric", "1", &[], &[]);
        let found = problems(&[Some(&a), Some(&b), None, Some(&c)], "1.21.11");
        assert_eq!(found, vec![
            Problem::Minecraft { at: 0 },
            Problem::Wrong { at: 0, dep: 1, id: "sodium".into(), want: p("0.6.x") },
            Problem::Missing { at: 1, id: "fabric-api".into(), want: p("*") },
            Problem::Breaks { at: 1, other: 3, id: "optifabric".into(), bad: p("*") },
        ]);
        assert_eq!(problems(&[Some(&c)], "1.21.11"), vec![]);
    }

    #[test]
    fn mod_ids_lead_to_modrinth_pages() {
        assert_eq!(slugs("fabric"), ["fabric-api"]);
        assert_eq!(slugs("fabric-rendering-v1"), ["fabric-api"]);
        assert_eq!(slugs("fabric-language-kotlin"), ["fabric-language-kotlin"]);
        assert_eq!(slugs("cloth-config2")[0], "cloth-config");
        assert_eq!(slugs("fzzy_config"), ["fzzy_config", "fzzy-config"]);
        assert!(slugs("../x").is_empty());
    }

    /// An update, an added mod and a switched-off one; then everything back.
    fn applied(game: &Path) -> Report {
        let m = game.join("mods");
        std::fs::create_dir_all(&m).unwrap();
        let stage = game.join(DIR).join("new-1");
        std::fs::create_dir_all(&stage).unwrap();
        write_jar(&m.join("a-1.jar"), "a", "1");
        write_jar(&m.join("old.jar"), "old", "1");
        write_jar(&stage.join("x.jar"), "a", "2");
        write_jar(&stage.join("y.jar"), "lib", "1");
        let v = |id: &str, project: &str, file: &str| json!({"id": id, "project_id": project, "version_number": id, "files": [{"primary": true, "filename": file, "url": "https://cdn.modrinth.com/a.jar", "size": 1, "hashes": {"sha1": "a"}}]});
        let slot = |f: Option<&str>, project: &str, new: Option<(Value, PathBuf)>| Slot {
            old_file: f.map(String::from), was_on: f.is_some(), on: true, old_jar: None, old_version: None, broken: false, known: true,
            project: project.into(), new: new.map(|(v, p)| (v, p, None)), off_reason: None, needed_by: "a".into(),
        };
        let mut old = slot(Some("old.jar"), "", None);
        old.on = false;
        old.off_reason = Some(("minecraft".into(), "1.21.11".into()));
        let slots = [
            slot(Some("a-1.jar"), "PROJECTA", Some((v("VERSION2", "PROJECTA", "a-2.jar"), stage.join("x.jar")))),
            slot(None, "PROJECTL", Some((v("VERSIONL", "PROJECTL", "lib.jar"), stage.join("y.jar")))),
            old,
        ];
        let mut r = Report { checked_at: 1000, ..Report::default() };
        apply(game, &slots, vec![], &HashMap::new(), &mut r).unwrap();
        save_state(game, &State { last_change: Some(r.clone()), ..State::default() }).unwrap();
        r
    }

    #[test]
    fn an_update_can_be_taken_back() {
        let t = tempfile::tempdir().unwrap();
        let (game, m) = (t.path(), t.path().join("mods"));
        let r = applied(game);
        assert_eq!((r.updated.len(), r.added.len(), r.switched_off.len()), (1, 1, 1));
        assert_eq!(files(&m), [("a-2.jar".into(), true), ("lib.jar".into(), true), ("old.jar".into(), false)]);
        assert!(game.join(DIR).join("backup/1000/a-1.jar").is_file());
        assert_eq!(mods::read_manifest(&m).len(), 2);
        // the player switched the new mod off in between: it still goes
        mods::set_enabled(&m, "lib.jar", false).unwrap();
        undo(game).unwrap();
        assert_eq!(files(&m), [("a-1.jar".into(), true), ("old.jar".into(), true)]);
        assert!(state(game).paused && !due(game, "1.21.11", "fabric"));
        assert!(undo(game).is_err());
        assert!(mods::read_manifest(&m).is_empty());
    }

    #[test]
    fn one_mod_goes_back_and_its_new_version_is_skipped() {
        let t = tempfile::tempdir().unwrap();
        let (game, m) = (t.path(), t.path().join("mods"));
        applied(game);
        assert!(can_restore(game, "a-2.jar") && !can_restore(game, "lib.jar"));
        restore(game, "a-2.jar", false).unwrap();
        assert!(m.join("a-1.jar").is_file() && !m.join("a-2.jar").exists());
        assert_eq!(state(game).held.get("PROJECTA").unwrap(), "VERSION2");
        restore(game, "a-2.jar", true).unwrap();
        assert!(m.join("a-2.jar").is_file() && !m.join("a-1.jar").exists() && state(game).held.is_empty());
    }

    #[test]
    fn a_failed_move_leaves_everything_as_it_was() {
        let t = tempfile::tempdir().unwrap();
        let (game, m) = (t.path(), t.path().join("mods"));
        std::fs::create_dir_all(&m).unwrap();
        std::fs::write(m.join("a.jar"), b"old").unwrap();
        let v = json!({"id": "VERSION2", "files": [{"filename": "a-2.jar", "url": "https://cdn.modrinth.com/a.jar", "size": 1, "hashes": {"sha1": "a"}}]});
        let s = Slot { old_file: Some("a.jar".into()), was_on: true, on: true, old_jar: None, old_version: None, broken: false, known: true, project: String::new(),
            new: Some((v, game.join("not-there.jar"), None)), off_reason: None, needed_by: String::new() };
        assert!(apply(game, &[s], vec![], &HashMap::new(), &mut Report::default()).is_err());
        assert_eq!(std::fs::read(m.join("a.jar")).unwrap(), b"old");
        assert!(backups(game).is_empty());
    }

    #[test]
    fn a_folder_is_checked_again_only_when_something_changed() {
        let t = tempfile::tempdir().unwrap();
        let (game, m) = (t.path(), t.path().join("mods"));
        assert!(!due(game, "1.21.11", "fabric")); // no mods at all
        std::fs::create_dir_all(&m).unwrap();
        std::fs::write(m.join("a.jar"), b"x").unwrap();
        assert!(due(game, "1.21.11", "fabric"));
        save_state(game, &State { fingerprint: fingerprint(&m, "1.21.11", "fabric"), last_check: now(), ..State::default() }).unwrap();
        assert!(!due(game, "1.21.11", "fabric"));
        assert!(due(game, "26.4", "fabric")); // another Minecraft version in the profile
        std::fs::write(m.join("b.jar"), b"x").unwrap();
        assert!(due(game, "1.21.11", "fabric"));
    }
}
