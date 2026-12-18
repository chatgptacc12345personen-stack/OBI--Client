use crate::*;

// Mojang's public runtime index used by the official launcher. No bundled Java.
const RUNTIMES:&str="https://piston-meta.mojang.com/v1/products/java-runtime/2ec0cc96c44e5a76b9c8b7c39df7210883d12871/all.json";
pub async fn probe(path: &Path) -> Result<u64> {
    if !path.is_file() {
        return Err("Java executable not found / Java nicht gefunden".into());
    }
    let mut command = tokio::process::Command::new(path);
    command.arg("-version").kill_on_drop(true);
    #[cfg(windows)]
    command.creation_flags(0x08000000);
    let output = tokio::time::timeout(Duration::from_secs(10), command.output())
        .await
        .map_err(|_| "Java version check timed out")?
        .map_err(|_| "Java version check failed")?;
    if !output.status.success() {
        return Err("Java version check failed".into());
    }
    crate::process::java_major(&String::from_utf8_lossy(&output.stderr))
        .ok_or("Cannot determine Java version".into())
}
pub async fn discover(major: u64, root: &Path) -> Result<PathBuf> {
    let mut candidates = Vec::new();
    if let Some(home) = std::env::var_os("JAVA_HOME") {
        candidates.push(PathBuf::from(home).join("bin/java.exe"));
    }
    if let Some(paths) = std::env::var_os("PATH") {
        for p in std::env::split_paths(&paths) {
            if p.is_absolute() {
                candidates.push(p.join("java.exe"));
            }
        }
    }
    for base in [
        root.join("runtimes"),
        PathBuf::from("C:/Program Files/Eclipse Adoptium"),
        PathBuf::from("C:/Program Files/Java"),
        PathBuf::from("C:/Program Files/Microsoft"),
    ] {
        if let Ok(entries) = std::fs::read_dir(base) {
            for e in entries.flatten() {
                if !e.path().starts_with(root.join("runtimes"))
                    || e.path().join(".complete").is_file()
                {
                    candidates.push(e.path().join("bin/java.exe"));
                }
            }
        }
    }
    for p in candidates {
        if p.is_absolute() && probe(&p).await.ok() == Some(major) {
            return Ok(p);
        }
    }
    Err(format!("Java {major} not found / nicht gefunden. Install a matching 64-bit runtime or use the runtime download."))
}
pub async fn ensure(
    installed: &Installed,
    root: &Path,
    notify: impl Fn(Progress) + Send + Sync,
) -> Result<PathBuf> {
    if let Ok(java) = discover(installed.java_major, root).await {
        return Ok(java);
    }
    install_official(installed, root, notify).await
}
/// Explicit official-runtime installation, also used to test downloads when a
/// compatible system Java already exists. Does not change JAVA_HOME or PATH.
pub async fn install_official(
    installed: &Installed,
    root: &Path,
    notify: impl Fn(Progress) + Send + Sync,
) -> Result<PathBuf> {
    let component = installed
        .metadata
        .pointer("/javaVersion/component")
        .and_then(Value::as_str)
        .ok_or("No official Java runtime component for this version")?;
    safe_join(root, component)?;
    let c = client()?;
    let index: Value = serde_json::from_slice(
        &bounded_body(response(&c, RUNTIMES).await?, 4 * 1024 * 1024).await?,
    )
    .map_err(|_| "Invalid Java runtime index")?;
    let manifest = index["windows-x64"][component]
        .as_array()
        .and_then(|a| a.first())
        .and_then(|a| a.get("manifest"))
        .ok_or("Official Windows x64 Java runtime unavailable")?;
    let d = download_field(manifest)?;
    if d.size > 8 * 1024 * 1024 {
        return Err("Java manifest exceeds size limit".into());
    }
    let dir = safe_join(root, &format!("runtimes/{component}"))?;
    let manifest_path = safe_join(&dir, "runtime-manifest.json")?;
    download(&c, &d, &manifest_path).await?;
    let data: Value = serde_json::from_slice(
        &tokio::fs::read(&manifest_path)
            .await
            .map_err(|e| e.to_string())?,
    )
    .map_err(|_| "Invalid Java runtime manifest")?;
    let files = data["files"]
        .as_object()
        .ok_or("Java runtime file list missing")?;
    for (i, (name, file)) in files.iter().enumerate() {
        let path = safe_join(&dir, name)?;
        match file["type"].as_str() {
            Some("directory") => {
                tokio::fs::create_dir_all(&path)
                    .await
                    .map_err(|e| e.to_string())?;
            }
            Some("file") => {
                download(&c, &download_field(&file["downloads"]["raw"])?, &path).await?;
            }
            _ => return Err("Unsupported runtime link or file type".into()),
        }
        notify(Progress {
            phase: format!("Java {}", installed.java_major),
            completed: i + 1,
            total: files.len(),
        });
    }
    let java = dir.join("bin/java.exe");
    if probe(&java).await? != installed.java_major {
        return Err("Downloaded runtime has wrong Java version".into());
    }
    tokio::fs::write(dir.join(".complete"), installed.java_major.to_string())
        .await
        .map_err(|e| e.to_string())?;
    Ok(java)
}
/// For mods built for Java 16 or newer on a version that names an older Java (OBI on 1.16.5, where
/// Minecraft names Java 8): the version starts with Mojang's official Java 17 ("java-runtime-gamma").
/// Versions that already need Java 16 or more stay as they are.
pub fn java17_below_16(installed: &mut Installed) -> bool {
    if installed.java_major >= 16 {
        return false;
    }
    installed.java_major = 17;
    installed.metadata["javaVersion"] = serde_json::json!({ "component": "java-runtime-gamma", "majorVersion": 17 });
    true
}
#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn java17_for_old_versions_only() {
        let mut old = Installed {
            version: "1.16.5".into(),
            directory: PathBuf::new(),
            classpath: vec![],
            main_class: "m".into(),
            java_major: 8,
            metadata: serde_json::json!({ "javaVersion": { "component": "jre-legacy", "majorVersion": 8 } }),
        };
        assert!(java17_below_16(&mut old));
        assert_eq!(old.java_major, 17);
        assert_eq!(old.metadata["javaVersion"]["component"], "java-runtime-gamma");
        let mut new = Installed { java_major: 16, ..old.clone() };
        new.metadata["javaVersion"]["component"] = "java-runtime-alpha".into();
        assert!(!java17_below_16(&mut new));
        assert_eq!(new.java_major, 16);
        assert_eq!(new.metadata["javaVersion"]["component"], "java-runtime-alpha");
    }
    #[tokio::test]
    async fn missing_runtime() {
        assert!(probe(Path::new("Z:/onyx-missing-runtime/java.exe"))
            .await
            .unwrap_err()
            .contains("not found"));
    }
}
