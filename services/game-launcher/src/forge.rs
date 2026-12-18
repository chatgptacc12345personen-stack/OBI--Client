//! NeoForge and Forge through their official installers.
//!
//! The installer jar is downloaded from the project's own Maven, checked against
//! the published SHA-1 and run headless with `--installClient`. It fetches its
//! libraries and patches the client itself; ONYX then reads the version JSON it
//! wrote and builds the launch classpath from it.
use crate::*;

pub struct Flavor {
    pub name: &'static str,
    maven: &'static str,
}
pub const NEOFORGE: Flavor = Flavor {
    name: "NeoForge",
    maven: "https://maven.neoforged.net/releases/net/neoforged/neoforge",
};
pub const FORGE: Flavor = Flavor {
    name: "Forge",
    maven: "https://maven.minecraftforge.net/net/minecraftforge/forge",
};

fn plain(v: &str) -> bool {
    !v.is_empty() && v.len() <= 64 && v.bytes().all(|b| b.is_ascii_alphanumeric() || b".-+_".contains(&b))
}

/// NeoForge numbers follow Minecraft without the leading "1.": 1.21.1 → 21.1.x, 1.21 → 21.0.x, 26.1 → 26.1.x.
pub fn neoforge_prefix(mc: &str) -> String {
    let rest = mc.strip_prefix("1.").unwrap_or(mc);
    let mut parts: Vec<&str> = rest.split('.').collect();
    if parts.len() == 1 {
        parts.push("0");
    }
    format!("{}.{}.", parts[0], parts[1])
}

/// Newest NeoForge build for a Minecraft version: stable first, betas only if nothing else.
pub fn pick_neoforge(versions: &Value, mc: &str) -> Option<String> {
    let prefix = neoforge_prefix(mc);
    let list: Vec<&str> = versions["versions"]
        .as_array()?
        .iter()
        .filter_map(Value::as_str)
        .filter(|v| v.starts_with(&prefix) && plain(v))
        .collect();
    list.iter()
        .rev()
        .find(|v| !v.contains("beta"))
        .or_else(|| list.last())
        .map(|v| v.to_string())
}

/// Forge's recommended build, else its latest one.
pub fn pick_forge(promos: &Value, mc: &str) -> Option<String> {
    let p = &promos["promos"];
    p[format!("{mc}-recommended")]
        .as_str()
        .or_else(|| p[format!("{mc}-latest")].as_str())
        .filter(|v| plain(v))
        .map(|v| format!("{mc}-{v}"))
}

/// The version id the installer writes (`versions/<id>/<id>.json`).
pub fn version_id(f: &Flavor, mc: &str, build: &str) -> String {
    if f.name == "NeoForge" {
        format!("neoforge-{build}")
    } else {
        // build is "<mc>-<forge>"; Forge names the version "<mc>-forge-<forge>".
        format!("{mc}-forge-{}", build.trim_start_matches(&format!("{mc}-")))
    }
}

async fn latest(c: &reqwest::Client, f: &Flavor, mc: &str) -> Result<String> {
    let build = if f.name == "NeoForge" {
        let body = bounded_body(
            response(c, "https://maven.neoforged.net/api/maven/versions/releases/net/neoforged/neoforge").await?,
            4 * 1024 * 1024,
        )
        .await?;
        let v: Value = serde_json::from_slice(&body).map_err(|_| "Invalid NeoForge version list")?;
        pick_neoforge(&v, mc)
    } else {
        let body = bounded_body(
            response(c, "https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json").await?,
            4 * 1024 * 1024,
        )
        .await?;
        let v: Value = serde_json::from_slice(&body).map_err(|_| "Invalid Forge version list")?;
        pick_forge(&v, mc)
    };
    build.ok_or_else(|| format!("No {} build for Minecraft {mc}", f.name))
}

/// Downloads and verifies the installer jar (SHA-1 published next to it).
async fn installer(c: &reqwest::Client, f: &Flavor, build: &str, root: &Path) -> Result<PathBuf> {
    let name = if f.name == "NeoForge" {
        format!("neoforge-{build}-installer.jar")
    } else {
        format!("forge-{build}-installer.jar")
    };
    let url = format!("{}/{build}/{name}", f.maven);
    let sha1 = String::from_utf8(bounded_body(response(c, &format!("{url}.sha1")).await?, 256).await?)
        .map_err(|_| "Invalid installer checksum")?
        .split_whitespace()
        .next()
        .unwrap_or("")
        .to_owned();
    if !valid_hash(&sha1) {
        return Err(format!("{} installer has no valid checksum", f.name));
    }
    let target = safe_join(root, &format!("installers/{name}"))?;
    let r = response(c, &url).await?;
    let size = r.content_length().ok_or("Installer has no content length")?;
    if size > 64 * 1024 * 1024 {
        return Err("Installer too large".into());
    }
    let d = Download { url, sha1, size, path: String::new() };
    if !matches_hash(&target, &d).await {
        persist_response(r, &d, &target).await?;
    }
    Ok(target)
}

/// Library path inside `libraries/` from a version JSON entry.
fn library_path(lib: &Value) -> Result<String> {
    if let Some(p) = lib.pointer("/downloads/artifact/path").and_then(Value::as_str) {
        safe_join(Path::new("libraries"), p)?;
        return Ok(p.to_owned());
    }
    let name = lib["name"].as_str().ok_or("Library without name")?;
    // group:artifact:version[:classifier][@ext]
    let (coord, ext) = name.split_once('@').unwrap_or((name, "jar"));
    let p: Vec<&str> = coord.split(':').collect();
    if p.len() < 3 || p.len() > 4 || p.iter().any(|s| s.is_empty() || !plain(s)) || !plain(ext) {
        return Err("Invalid library coordinate".into());
    }
    let file = match p.get(3) {
        Some(cls) => format!("{}-{}-{cls}.{ext}", p[1], p[2]),
        None => format!("{}-{}.{ext}", p[1], p[2]),
    };
    let path = format!("{}/{}/{}/{file}", p[0].replace('.', "/"), p[1], p[2]);
    safe_join(Path::new("libraries"), &path)?;
    Ok(path)
}

/// Directory that identifies a library regardless of its version (group/artifact).
fn artifact_key(path: &Path) -> Option<PathBuf> {
    let name = path.file_name()?.to_string_lossy().to_lowercase();
    if name.contains("natives") {
        return None;
    }
    Some(path.parent()?.parent()?.to_path_buf())
}

/// Merges the installer's child version over the vanilla parent (child libraries first,
/// parent duplicates of the same artifact dropped, arguments appended).
pub fn merge(mut parent: Installed, child: &Value, root: &Path) -> Result<Installed> {
    let libs = child["libraries"].as_array().ok_or("Loader libraries missing")?;
    let mut classpath = Vec::new();
    for lib in libs {
        if !allowed(lib) {
            continue;
        }
        let path = safe_join(&root.join("libraries"), &library_path(lib)?)?;
        if !path.is_file() {
            return Err(format!("Loader library missing after install: {}", path.display()));
        }
        classpath.push(path);
    }
    let keys: HashSet<PathBuf> = classpath.iter().filter_map(|p| artifact_key(p)).collect();
    classpath.extend(
        parent
            .classpath
            .into_iter()
            .filter(|p| artifact_key(p).is_none_or(|k| !keys.contains(&k))),
    );
    parent.classpath = classpath;
    parent.main_class = child["mainClass"].as_str().ok_or("Loader main class missing")?.into();
    parent.metadata["mainClass"] = child["mainClass"].clone();
    for kind in ["jvm", "game"] {
        if let Some(args) = child["arguments"][kind].as_array() {
            parent.metadata["arguments"][kind]
                .as_array_mut()
                .ok_or("Parent arguments missing")?
                .extend(args.iter().cloned());
        }
    }
    let id = child["id"].as_str().ok_or("Loader version id missing")?;
    safe_join(root, id)?;
    parent.version = id.into();
    Ok(parent)
}

pub async fn install(
    f: &Flavor,
    mc: &str,
    root: &Path,
    notify: impl Fn(Progress) + Send + Sync,
) -> Result<Installed> {
    safe_join(root, mc)?;
    let c = client()?;
    let build = latest(&c, f, mc).await?;
    let id = version_id(f, mc, &build);
    safe_join(root, &format!("versions/{id}"))?;
    // Vanilla first: client jar, libraries, assets and the right Java for the installer.
    let parent = crate::install(mc, root, &notify).await?;
    let java = crate::runtime::ensure(&parent, root, &notify).await?;
    let json = root.join(format!("versions/{id}/{id}.json"));
    if !json.is_file() {
        notify(Progress { phase: format!("{} {build}", f.name), completed: 0, total: 2 });
        let jar = installer(&c, f, &build, root).await?;
        // The installer expects an official-launcher folder layout.
        let profiles = root.join("launcher_profiles.json");
        if !profiles.is_file() {
            tokio::fs::write(&profiles, br#"{"profiles":{}}"#).await.map_err(|e| e.to_string())?;
        }
        notify(Progress { phase: format!("{} {build}", f.name), completed: 1, total: 2 });
        let mut cmd = tokio::process::Command::new(&java);
        cmd.arg("-jar").arg(&jar).arg("--installClient").arg(root).current_dir(root);
        #[cfg(windows)]
        cmd.creation_flags(0x0800_0000); // no console window
        let out = tokio::time::timeout(Duration::from_secs(900), cmd.output())
            .await
            .map_err(|_| format!("{} installer timed out", f.name))?
            .map_err(|e| format!("{} installer could not start: {e}", f.name))?;
        let log = String::from_utf8_lossy(&out.stdout);
        let _ = tokio::fs::write(root.join(format!("installers/{id}.log")), log.as_bytes()).await;
        if !out.status.success() || !json.is_file() {
            let tail: String = log.lines().rev().take(3).collect::<Vec<_>>().join(" | ");
            return Err(format!("{} installer failed: {tail}", f.name));
        }
    }
    let child: Value = serde_json::from_slice(&tokio::fs::read(&json).await.map_err(|e| e.to_string())?)
        .map_err(|_| "Invalid loader version file")?;
    if child["inheritsFrom"].as_str() != Some(mc) {
        return Err("Loader parent version mismatch".into());
    }
    notify(Progress { phase: format!("{} {build}", f.name), completed: 2, total: 2 });
    merge(parent, &child, root)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn picks_builds_for_minecraft_versions() {
        assert_eq!(neoforge_prefix("1.21.1"), "21.1.");
        assert_eq!(neoforge_prefix("1.21"), "21.0.");
        assert_eq!(neoforge_prefix("26.1"), "26.1.");
        let v = serde_json::json!({"versions":["21.1.70","21.1.77","21.10.1-beta","21.1.80-beta","20.4.1"]});
        assert_eq!(pick_neoforge(&v, "1.21.1").as_deref(), Some("21.1.77"));
        assert_eq!(pick_neoforge(&v, "1.19.2"), None);
        let p = serde_json::json!({"promos":{"1.20.1-recommended":"47.3.0","1.20.1-latest":"47.4.1","1.21.1-latest":"52.0.1"}});
        assert_eq!(pick_forge(&p, "1.20.1").as_deref(), Some("1.20.1-47.3.0"));
        assert_eq!(pick_forge(&p, "1.21.1").as_deref(), Some("1.21.1-52.0.1"));
        assert_eq!(version_id(&FORGE, "1.20.1", "1.20.1-47.3.0"), "1.20.1-forge-47.3.0");
        assert_eq!(version_id(&NEOFORGE, "1.21.1", "21.1.77"), "neoforge-21.1.77");
    }

    #[test]
    fn library_paths_are_safe() {
        let lib = serde_json::json!({"name":"net.neoforged:neoforge:21.1.77:client"});
        assert_eq!(library_path(&lib).unwrap(), "net/neoforged/neoforge/21.1.77/neoforge-21.1.77-client.jar");
        assert!(library_path(&serde_json::json!({"name":"../x:y:1"})).is_err());
        assert!(library_path(&serde_json::json!({"downloads":{"artifact":{"path":"../../evil.jar"}}})).is_err());
    }

    #[test]
    fn merge_prefers_loader_libraries() {
        let dir = tempfile::tempdir().unwrap();
        let root = dir.path();
        let new = root.join("libraries/org/ow2/asm/asm/9.8/asm-9.8.jar");
        let old = root.join("libraries/org/ow2/asm/asm/9.6/asm-9.6.jar");
        let nat = root.join("libraries/org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3-natives-windows.jar");
        for p in [&new, &old, &nat] {
            std::fs::create_dir_all(p.parent().unwrap()).unwrap();
            std::fs::write(p, b"x").unwrap();
        }
        let parent = Installed {
            version: "1.21.1".into(),
            directory: root.join("versions/1.21.1"),
            classpath: vec![old.clone(), nat.clone(), root.join("versions/1.21.1/1.21.1.jar")],
            main_class: "net.minecraft.client.main.Main".into(),
            java_major: 21,
            metadata: serde_json::json!({"arguments":{"jvm":[],"game":["--a"]}}),
        };
        let child = serde_json::json!({"id":"neoforge-21.1.77","inheritsFrom":"1.21.1","mainClass":"cpw.mods.bootstraplauncher.BootstrapLauncher",
            "arguments":{"game":["--fml.neoForgeVersion","21.1.77"],"jvm":["-DlibraryDirectory=${library_directory}"]},
            "libraries":[{"name":"org.ow2.asm:asm:9.8"}]});
        let m = merge(parent, &child, root).unwrap();
        assert_eq!(m.classpath[0], new);
        assert!(!m.classpath.contains(&old));
        assert!(m.classpath.contains(&nat));
        assert_eq!(m.version, "neoforge-21.1.77");
        assert_eq!(m.metadata["arguments"]["game"].as_array().unwrap().len(), 3);
    }
}
