//! Official Minecraft metadata and integrity-checked installation for Windows x64.
//! Authentication is deliberately not simulated. Installation does not imply launch certification.
use futures_util::StreamExt;
use serde::{Deserialize, Serialize};
use serde_json::Value;
use sha1::{Digest, Sha1};
use std::{
    collections::HashSet,
    path::{Component, Path, PathBuf},
    time::Duration,
};
use tokio::io::{AsyncReadExt, AsyncWriteExt};
pub mod fabric;
pub mod forge;
pub mod modpack;
pub mod mod_updates;
pub mod mods;
pub mod news;
pub mod process;
#[cfg(test)]
mod reliability;
pub mod runtime;

pub type Result<T> = std::result::Result<T, String>;
pub const MANIFEST: &str = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";

#[derive(Clone, Debug, Serialize, Deserialize)]
pub struct Version {
    pub id: String,
    #[serde(rename = "type")]
    pub kind: String,
    pub url: String,
    pub sha1: String,
}
#[derive(Deserialize)]
struct Manifest {
    versions: Vec<Version>,
}
#[derive(Clone, Debug, Serialize)]
pub struct Progress {
    pub phase: String,
    pub completed: usize,
    pub total: usize,
}
#[derive(Clone, Debug, Deserialize, Serialize)]
pub struct Download {
    pub url: String,
    pub sha1: String,
    pub size: u64,
    #[serde(default)]
    pub path: String,
}
#[derive(Clone, Debug)]
pub struct Installed {
    pub version: String,
    pub directory: PathBuf,
    pub classpath: Vec<PathBuf>,
    pub main_class: String,
    pub java_major: u64,
    pub metadata: Value,
}

pub fn safe_join(base: &Path, relative: &str) -> Result<PathBuf> {
    if relative.is_empty()
        || relative.contains(':')
        || relative.contains('\\')
        || relative.contains('\0')
        || relative.split('/').any(|p| {
            p.is_empty()
                || p == ".."
                || p == "."
                || p.ends_with('.')
                || p.ends_with(' ')
                || reserved(p)
        })
    {
        return Err("Unsafe file path rejected".into());
    }
    let path = Path::new(relative);
    if path
        .components()
        .any(|p| !matches!(p, Component::Normal(_)))
    {
        return Err("Absolute or parent path rejected".into());
    }
    let result = base.join(path);
    // Do not follow existing symlinks/junctions at any directory level.
    for parent in result.ancestors() {
        if let Ok(m) = std::fs::symlink_metadata(parent) {
            #[cfg(windows)]
            {
                use std::os::windows::fs::MetadataExt;
                if m.file_attributes() & 0x400 != 0 {
                    return Err("Reparse point rejected in installation path".into());
                }
            }
            if m.file_type().is_symlink() {
                return Err("Symbolic link rejected".into());
            }
        }
    }
    Ok(result)
}
fn reserved(s: &str) -> bool {
    let stem = s.split('.').next().unwrap_or("").to_ascii_uppercase();
    matches!(stem.as_str(), "CON" | "PRN" | "AUX" | "NUL")
        || (stem.len() == 4
            && (stem.starts_with("COM") || stem.starts_with("LPT"))
            && matches!(stem.as_bytes()[3], b'1'..=b'9'))
}
pub fn approved_url(value: &str) -> Result<reqwest::Url> {
    let url = reqwest::Url::parse(value).map_err(|_| "Invalid download URL")?;
    if url.scheme() != "https"
        || !url.username().is_empty()
        || url.password().is_some()
        || url.port().is_some_and(|p| p != 443)
        || !matches!(
            url.host_str(),
            Some(
                "piston-meta.mojang.com"
                    | "piston-data.mojang.com"
                    | "launchermeta.mojang.com"
                    | "launcher.mojang.com"
                    | "libraries.minecraft.net"
                    | "resources.download.minecraft.net"
                    | "meta.fabricmc.net"
                    | "maven.fabricmc.net"
                    | "launchercontent.mojang.com"
                    | "meta.quiltmc.org"
                    | "maven.quiltmc.org"
                    | "maven.neoforged.net"
                    | "maven.minecraftforge.net"
                    | "files.minecraftforge.net"
                    | "api.modrinth.com"
                    | "cdn.modrinth.com"
            )
        )
    {
        return Err("Download host is not approved".into());
    }
    Ok(url)
}
pub(crate) fn client() -> Result<reqwest::Client> {
    reqwest::Client::builder()
        .https_only(true)
        .connect_timeout(Duration::from_secs(20))
        .timeout(Duration::from_secs(300))
        .redirect(reqwest::redirect::Policy::none())
        .user_agent("ONYX-Client/0.0.1")
        .build()
        .map_err(|e| e.to_string())
}
pub(crate) async fn response(client: &reqwest::Client, url: &str) -> Result<reqwest::Response> {
    let r = client
        .get(approved_url(url)?)
        .send()
        .await
        .map_err(|e| format!("Network request failed: {}", e.without_url()))?;
    if !r.status().is_success() {
        return Err(format!("Download failed: HTTP {}", r.status()));
    }
    Ok(r)
}
pub async fn versions() -> Result<Vec<Version>> {
    let c = client()?;
    let r = response(&c, MANIFEST).await?;
    parse_versions(&bounded_body(r, 8 * 1024 * 1024).await?)
}
pub fn parse_versions(body: &[u8]) -> Result<Vec<Version>> {
    let m: Manifest = serde_json::from_slice(body).map_err(|_| "Invalid Minecraft manifest")?;
    let mut ids = HashSet::new();
    for v in &m.versions {
        safe_join(Path::new("versions"), &v.id)?;
        approved_url(&v.url)?;
        if !valid_hash(&v.sha1) || !ids.insert(&v.id) {
            return Err("Invalid or duplicate Minecraft version".into());
        }
    }
    Ok(m.versions)
}
pub(crate) async fn bounded_body(r: reqwest::Response, max: usize) -> Result<Vec<u8>> {
    let mut stream = r.bytes_stream();
    let mut body = Vec::new();
    while let Some(chunk) = stream.next().await {
        let chunk = chunk.map_err(|_| "Network stream interrupted")?;
        if body.len().saturating_add(chunk.len()) > max {
            return Err("Response exceeds size limit".into());
        }
        body.extend_from_slice(&chunk);
    }
    Ok(body)
}
fn valid_hash(hash: &str) -> bool {
    hash.len() == 40 && hash.bytes().all(|b| b.is_ascii_hexdigit())
}
async fn matches_hash(path: &Path, d: &Download) -> bool {
    let Ok(mut f) = tokio::fs::File::open(path).await else {
        return false;
    };
    let Ok(meta) = f.metadata().await else {
        return false;
    };
    if meta.len() != d.size {
        return false;
    }
    let mut h = Sha1::new();
    // Keep the buffer off the async future's stack. Nested install futures on
    // Windows otherwise exceed the executable's default 1 MiB stack in debug.
    let mut buf = vec![0u8; 65536];
    loop {
        match f.read(&mut buf).await {
            Ok(0) => break,
            Ok(n) => h.update(&buf[..n]),
            Err(_) => return false,
        }
    }
    format!("{:x}", h.finalize()).eq_ignore_ascii_case(&d.sha1)
}
async fn download(c: &reqwest::Client, d: &Download, path: &Path) -> Result<()> {
    if !valid_hash(&d.sha1) || d.size > 2 * 1024 * 1024 * 1024 {
        return Err("Invalid download integrity metadata".into());
    }
    approved_url(&d.url)?;
    if matches_hash(path, d).await {
        return Ok(());
    }
    persist_response(response(c, &d.url).await?, d, path).await
}
async fn persist_response(response: reqwest::Response, d: &Download, path: &Path) -> Result<()> {
    let parent = path.parent().ok_or("Invalid target")?;
    tokio::fs::create_dir_all(parent)
        .await
        .map_err(|e| e.to_string())?;
    let temp = tempfile::NamedTempFile::new_in(parent).map_err(|e| e.to_string())?;
    let mut output = tokio::fs::File::from_std(temp.reopen().map_err(|e| e.to_string())?);
    let mut stream = response.bytes_stream();
    let mut hasher = Sha1::new();
    let mut size = 0u64;
    while let Some(chunk) = stream.next().await {
        let chunk = chunk.map_err(|_| "Download interrupted")?;
        size += chunk.len() as u64;
        if size > d.size {
            return Err("Download exceeded expected size".into());
        }
        hasher.update(&chunk);
        output.write_all(&chunk).await.map_err(|e| e.to_string())?;
    }
    if size != d.size || !format!("{:x}", hasher.finalize()).eq_ignore_ascii_case(&d.sha1) {
        return Err("Download integrity check failed (SHA-1 or size mismatch)".into());
    }
    output.sync_all().await.map_err(|e| e.to_string())?;
    drop(output);
    temp.persist(path).map_err(|e| e.to_string())?;
    Ok(())
}
fn download_field(v: &Value) -> Result<Download> {
    serde_json::from_value(v.clone()).map_err(|_| "Missing download metadata".into())
}
pub fn allowed(v: &Value) -> bool {
    let Some(rules) = v.get("rules").and_then(Value::as_array) else {
        return true;
    };
    let mut allowed = false;
    for rule in rules {
        if rule.get("features").is_some() {
            continue;
        }
        if let Some(os) = rule.get("os") {
            if os
                .get("name")
                .and_then(Value::as_str)
                .is_some_and(|s| s != "windows")
            {
                continue;
            }
            if os
                .get("arch")
                .and_then(Value::as_str)
                .is_some_and(|s| s != "x86_64" && s != "amd64")
            {
                continue;
            }
            // Windows 10 and 11 both expose NT version 10.0. Build-specific rules
            // remain unsupported and are rejected rather than silently misapplied.
            if let Some(pattern) = os.get("version").and_then(Value::as_str) {
                if !regex::Regex::new(pattern).is_ok_and(|r| r.is_match("10.0")) {
                    continue;
                }
            }
        }
        allowed = rule.get("action").and_then(Value::as_str) == Some("allow");
    }
    allowed
}
fn extract_native(archive: &Path, target: &Path) -> Result<()> {
    std::fs::create_dir_all(target).map_err(|e| e.to_string())?;
    let mut zip = zip::ZipArchive::new(std::fs::File::open(archive).map_err(|e| e.to_string())?)
        .map_err(|e| e.to_string())?;
    let mut expanded = 0u64;
    for i in 0..zip.len() {
        let mut entry = zip.by_index(i).map_err(|e| e.to_string())?;
        if entry.is_dir() || entry.name().starts_with("META-INF/") {
            continue;
        }
        if entry.unix_mode().is_some_and(|m| m & 0o170000 == 0o120000) {
            return Err("Archive symlink rejected".into());
        }
        expanded += entry.size();
        if expanded > 512 * 1024 * 1024 {
            return Err("Native archive expansion limit exceeded".into());
        }
        let path = safe_join(target, entry.name())?;
        if let Some(p) = path.parent() {
            std::fs::create_dir_all(p).map_err(|e| e.to_string())?;
        }
        let mut f = std::fs::File::create(path).map_err(|e| e.to_string())?;
        std::io::copy(&mut entry, &mut f).map_err(|e| e.to_string())?;
    }
    Ok(())
}
pub async fn install(
    version: &str,
    root: &Path,
    notify: impl Fn(Progress) + Send + Sync,
) -> Result<Installed> {
    notify(Progress {
        phase: "Manifest".into(),
        completed: 0,
        total: 1,
    });
    let selected = versions()
        .await?
        .into_iter()
        .find(|v| v.id == version)
        .ok_or("Version not in official manifest")?;
    if !valid_hash(&selected.sha1) {
        return Err("Invalid metadata hash".into());
    }
    let c = client()?;
    let bytes = bounded_body(response(&c, &selected.url).await?, 16 * 1024 * 1024).await?;
    if bytes.len() > 16 * 1024 * 1024 || format!("{:x}", Sha1::digest(&bytes)) != selected.sha1 {
        return Err("Version metadata integrity failed".into());
    }
    let metadata: Value = serde_json::from_slice(&bytes).map_err(|_| "Invalid version JSON")?;
    if metadata.get("arguments").is_none() {
        return Err("Legacy version launch format is not supported yet".into());
    }
    let directory = safe_join(root, &format!("versions/{version}"))?;
    let version_json = safe_join(&directory, &format!("{version}.json"))?;
    tokio::fs::create_dir_all(&directory)
        .await
        .map_err(|e| e.to_string())?;
    tokio::fs::write(version_json, &bytes)
        .await
        .map_err(|e| e.to_string())?;
    let mut tasks: Vec<(Download, PathBuf)> = Vec::new();
    let mut classpath = Vec::new();
    let mut natives = Vec::new();
    let client_path = safe_join(&directory, &format!("{version}.jar"))?;
    tasks.push((
        download_field(&metadata["downloads"]["client"])?,
        client_path.clone(),
    ));
    for lib in metadata["libraries"]
        .as_array()
        .ok_or("Missing libraries")?
    {
        if !allowed(lib) {
            continue;
        }
        if let Some(artifact) = lib.pointer("/downloads/artifact") {
            let d = download_field(artifact)?;
            let path = safe_join(&root.join("libraries"), &d.path)?;
            classpath.push(path.clone());
            tasks.push((d, path));
        }
        if let Some(classifier) = lib.pointer("/natives/windows").and_then(Value::as_str) {
            let classifier = classifier.replace("${arch}", "64");
            let d = download_field(&lib["downloads"]["classifiers"][&classifier])?;
            let path = safe_join(&root.join("libraries"), &d.path)?;
            natives.push(path.clone());
            tasks.push((d, path));
        }
    }
    classpath.push(client_path);
    let index = download_field(&metadata["assetIndex"])?;
    if index.size > 32 * 1024 * 1024 {
        return Err("Asset index exceeds size limit".into());
    }
    let index_id = metadata["assetIndex"]["id"]
        .as_str()
        .ok_or("Missing assets index ID")?;
    let index_path = safe_join(root, &format!("assets/indexes/{index_id}.json"))?;
    download(&c, &index, &index_path).await?;
    let asset_json: Value = serde_json::from_slice(
        &tokio::fs::read(index_path)
            .await
            .map_err(|e| e.to_string())?,
    )
    .map_err(|_| "Invalid asset index")?;
    if asset_json["virtual"].as_bool() == Some(true)
        || asset_json["map_to_resources"].as_bool() == Some(true)
    {
        return Err("Legacy asset layouts are not supported yet".into());
    }
    for asset in asset_json["objects"]
        .as_object()
        .ok_or("Missing asset objects")?
        .values()
    {
        let hash = asset["hash"].as_str().ok_or("Missing asset hash")?;
        if !valid_hash(hash) {
            return Err("Invalid asset hash".into());
        }
        let key = format!("{}/{hash}", &hash[..2]);
        let path = safe_join(root, &format!("assets/objects/{key}"))?;
        tasks.push((
            Download {
                url: format!("https://resources.download.minecraft.net/{key}"),
                sha1: hash.into(),
                size: asset["size"].as_u64().ok_or("Missing asset size")?,
                path: String::new(),
            },
            path,
        ));
    }
    if let Some(logging) = metadata.pointer("/logging/client/file") {
        let d = download_field(logging)?;
        let id = logging["id"].as_str().ok_or("Missing logging ID")?;
        tasks.push((d, safe_join(root, &format!("assets/log_configs/{id}"))?));
    }
    let mut seen = HashSet::new();
    tasks.retain(|(_, p)| seen.insert(p.clone()));
    let total = tasks.len();
    let mut completed = 0usize;
    let mut stream = futures_util::stream::iter(tasks.into_iter().map(|(d, p)| {
        let c = c.clone();
        async move { download(&c, &d, &p).await }
    }))
    .buffer_unordered(6);
    while let Some(result) = stream.next().await {
        result?;
        completed += 1;
        notify(Progress {
            phase: "Minecraft files".into(),
            completed,
            total,
        });
    }
    let native_dir = safe_join(&directory, "natives")?;
    for path in natives {
        extract_native(&path, &native_dir)?;
    }
    let main_class = metadata["mainClass"]
        .as_str()
        .ok_or("Missing main class")?
        .to_owned();
    let java_major = metadata
        .pointer("/javaVersion/majorVersion")
        .and_then(Value::as_u64)
        .unwrap_or(8);
    notify(Progress {
        phase: "Verified".into(),
        completed: total,
        total,
    });
    Ok(Installed {
        version: version.into(),
        directory,
        classpath,
        main_class,
        java_major,
        metadata,
    })
}

/// Standard HotSpot G1 options for a game client: short pauses, no full GC from System.gc() calls.
const FAST_START_FLAGS: [&str; 8] = [
    "-XX:+UseG1GC",
    "-XX:+ParallelRefProcEnabled",
    "-XX:MaxGCPauseMillis=130",
    "-XX:+UnlockExperimentalVMOptions",
    "-XX:+DisableExplicitGC",
    "-XX:G1NewSizePercent=30",
    "-XX:G1ReservePercent=20",
    "-XX:G1HeapRegionSize=16M",
];

/// Pure argument builder. Caller must supply a verified Minecraft session from native auth.
/// Not exposed to the frontend until the official authentication integration is complete.
pub fn launch_arguments(
    installed: &Installed,
    root: &Path,
    game_dir: &Path,
    ram: u32,
    extra: &[String],
    session: &VerifiedSession,
) -> Result<Vec<String>> {
    if session.access_token.is_empty()
        || session.uuid.len() != 32
        || !session.uuid.bytes().all(|b| b.is_ascii_hexdigit())
        || session.name.is_empty()
    {
        return Err("Verified Minecraft session required".into());
    }
    if !(1024..=32768).contains(&ram) {
        return Err("Invalid RAM allocation".into());
    }
    let cp = std::env::join_paths(&installed.classpath)
        .map_err(|_| "Invalid classpath")?
        .to_string_lossy()
        .into_owned();
    let vars = std::collections::HashMap::from([
        ("auth_player_name", session.name.clone()),
        ("auth_uuid", session.uuid.clone()),
        ("auth_access_token", session.access_token.clone()),
        ("user_type", "msa".into()),
        ("version_name", installed.version.clone()),
        ("version_type", "release".into()),
        ("game_directory", game_dir.to_string_lossy().into_owned()),
        (
            "assets_root",
            root.join("assets").to_string_lossy().into_owned(),
        ),
        (
            "assets_index_name",
            installed.metadata["assetIndex"]["id"]
                .as_str()
                .unwrap_or("")
                .into(),
        ),
        (
            "natives_directory",
            installed
                .directory
                .join("natives")
                .to_string_lossy()
                .into_owned(),
        ),
        ("launcher_name", "ONYX Client".into()),
        ("launcher_version", "0.0.1".into()),
        ("classpath", cp),
        ("clientid", session.client_id.clone()),
        ("auth_xuid", session.xuid.clone()),
        (
            "library_directory",
            root.join("libraries").to_string_lossy().into_owned(),
        ),
        ("classpath_separator", ";".into()),
    ]);
    let expand = |s: &str| -> Result<String> {
        let mut s = s.to_owned();
        for (k, v) in &vars {
            s = s.replace(&format!("${{{k}}}"), v);
        }
        if s.contains("${") {
            return Err("Unsupported launch argument placeholder".into());
        }
        Ok(s)
    };
    let collect = |kind: &str| -> Result<Vec<String>> {
        let mut out = Vec::new();
        for arg in installed.metadata["arguments"][kind]
            .as_array()
            .ok_or("Missing launch arguments")?
        {
            if let Some(s) = arg.as_str() {
                out.push(expand(s)?);
            } else if allowed(arg) {
                match &arg["value"] {
                    Value::String(s) => out.push(expand(s)?),
                    Value::Array(a) => {
                        for s in a {
                            out.push(expand(s.as_str().ok_or("Invalid argument")?)?);
                        }
                    }
                    _ => return Err("Invalid launch argument".into()),
                }
            }
        }
        Ok(out)
    };
    let mut args = vec![format!("-Xmx{ram}M")];
    // Faster, smoother start: the heap starts at half its size (fewer pauses while the game loads) and
    // G1 is tuned for a client with short pauses. Skipped when the profile picks its own collector.
    if !extra.iter().any(|a| a.starts_with("-XX:+Use") && a.ends_with("GC")) {
        args.push(format!("-Xms{}M", (ram / 2).max(512).min(ram)));
        args.extend(FAST_START_FLAGS.iter().map(|s| s.to_string()));
    }
    for arg in extra {
        if !(arg.starts_with("-XX:") || arg.starts_with("-D")) || arg.contains(['\r', '\n']) {
            return Err("Invalid custom JVM argument".into());
        }
        args.push(arg.clone());
    }
    args.extend(collect("jvm")?);
    if let Some(logging) = installed.metadata.pointer("/logging/client") {
        let id = logging["file"]["id"].as_str().ok_or("Missing log config")?;
        let path = safe_join(root, &format!("assets/log_configs/{id}"))?;
        args.push(
            logging["argument"]
                .as_str()
                .ok_or("Missing logging argument")?
                .replace("${path}", &path.to_string_lossy()),
        );
    }
    args.push(installed.main_class.clone());
    args.extend(collect("game")?);
    Ok(args)
}
pub struct VerifiedSession {
    pub name: String,
    pub uuid: String,
    pub access_token: String,
    pub client_id: String,
    pub xuid: String,
}
pub async fn java_version() -> Result<String> {
    let output = tokio::process::Command::new("java")
        .arg("-version")
        .output()
        .await
        .map_err(|_| "Java not found in PATH. Install the matching Java runtime.")?;
    if !output.status.success() {
        return Err("Java version check failed".into());
    }
    Ok(String::from_utf8_lossy(&output.stderr).into_owned())
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::io::Write;
    #[test]
    fn rejects_traversal() {
        for path in [
            "../secret",
            "a/../../b",
            "C:/secret",
            "/root",
            "a\\b",
            "a//b",
            "CON.txt",
            "a/NUL",
            "a/./b",
            "x:stream",
            "a. /b",
        ] {
            assert!(safe_join(Path::new("test"), path).is_err(), "{path}");
        }
        assert!(safe_join(Path::new("test"), "assets/ab/0123").is_ok());
    }
    #[test]
    fn restricts_sources() {
        for url in [
            "http://libraries.minecraft.net/a",
            "https://evil.example/a",
            "https://libraries.minecraft.net.evil/a",
            "https://user@libraries.minecraft.net/a",
            "https://libraries.minecraft.net:444/a",
        ] {
            assert!(approved_url(url).is_err());
        }
        assert!(approved_url("https://piston-data.mojang.com/a").is_ok());
    }
    #[test]
    fn windows_rules() {
        assert!(allowed(&serde_json::json!({})));
        assert!(!allowed(
            &serde_json::json!({"rules":[{"action":"allow","os":{"name":"linux"}}]})
        ));
        assert!(allowed(
            &serde_json::json!({"rules":[{"action":"allow"},{"action":"disallow","os":{"name":"osx"}}]})
        ));
        assert!(!allowed(
            &serde_json::json!({"rules":[{"action":"allow","features":{"is_demo_user":true}}]})
        ));
    }
    #[tokio::test]
    async fn detects_corruption() {
        let dir = tempfile::tempdir().unwrap();
        let path = dir.path().join("asset");
        std::fs::write(&path, b"abc").unwrap();
        let mut d = Download {
            url: String::new(),
            sha1: "a9993e364706816aba3e25717850c26c9cd0d89d".into(),
            size: 3,
            path: String::new(),
        };
        assert!(matches_hash(&path, &d).await);
        d.sha1 = "0".repeat(40);
        assert!(!matches_hash(&path, &d).await);
        d.size = 4;
        assert!(!matches_hash(&path, &d).await);
    }
    #[test]
    fn archive_zip_slip() {
        let dir = tempfile::tempdir().unwrap();
        let archive = dir.path().join("bad.zip");
        let mut z = zip::ZipWriter::new(std::fs::File::create(&archive).unwrap());
        z.start_file("../escape.dll", zip::write::SimpleFileOptions::default())
            .unwrap();
        z.write_all(b"bad").unwrap();
        z.finish().unwrap();
        assert!(extract_native(&archive, &dir.path().join("natives")).is_err());
        assert!(!dir.path().join("escape.dll").exists());
    }
}
