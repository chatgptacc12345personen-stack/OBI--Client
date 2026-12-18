//! Modrinth modpacks (.mrpack): every file is downloaded from an approved host
//! and checked by SHA-1 and size; overrides are unpacked with safe paths only.
use crate::{approved_url, client, download, mods, safe_join, Download, Result};
use futures_util::{stream, StreamExt};
use serde::Serialize;
use serde_json::Value;
use std::{
    io::Read,
    path::{Path, PathBuf},
};

const MAX_PACK: u64 = 1024 * 1024 * 1024;
const MAX_INDEX: u64 = 16 * 1024 * 1024;
const MAX_OVERRIDES: u64 = 2 * 1024 * 1024 * 1024;
const MAX_FILES: usize = 2000;

#[derive(Clone, Debug, Serialize, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct PackInfo {
    pub name: String,
    pub version_number: String,
    pub game_version: String,
    /// ONYX loader id: vanilla, fabric, quilt, neoforge or forge.
    pub loader: String,
    /// The loader version the pack names; ONYX installs the current stable one.
    pub loader_version: String,
    pub files: usize,
}

/// What the pack index says, before anything is downloaded.
#[derive(Debug)]
pub struct Index {
    pub name: String,
    pub game_version: String,
    pub loader: String,
    pub loader_version: String,
    pub files: Vec<(String, Download)>,
}

/// Reads and validates `modrinth.index.json`. Files are kept only for the client;
/// every path must stay inside the game directory and every file needs an approved URL.
pub fn parse_index(body: &[u8]) -> Result<Index> {
    let v: Value = serde_json::from_slice(body).map_err(|_| "Invalid modpack index")?;
    if v["formatVersion"] != 1 || v["game"] != "minecraft" {
        return Err("Unsupported modpack format".into());
    }
    let deps = &v["dependencies"];
    let game_version = deps["minecraft"].as_str().unwrap_or("").to_owned();
    if game_version.is_empty()
        || game_version.len() > 32
        || !game_version.chars().all(|c| c.is_ascii_alphanumeric() || ".-_ ".contains(c))
    {
        return Err("Modpack has no valid Minecraft version".into());
    }
    let mut loader = ("vanilla", String::new());
    for (key, id) in [("fabric-loader", "fabric"), ("quilt-loader", "quilt"), ("neoforge", "neoforge"), ("forge", "forge")] {
        if let Some(ver) = deps[key].as_str() {
            loader = (id, ver.chars().take(40).collect());
        }
    }
    let list = v["files"].as_array().map(Vec::as_slice).unwrap_or(&[]);
    if list.len() > MAX_FILES {
        return Err("Modpack has too many files".into());
    }
    let mut files = Vec::new();
    for f in list {
        if f["env"]["client"] == "unsupported" {
            continue;
        }
        let path = f["path"].as_str().unwrap_or("");
        safe_join(Path::new("."), path)?;
        let url = f["downloads"]
            .as_array()
            .and_then(|d| d.iter().filter_map(Value::as_str).find(|u| approved_url(u).is_ok()))
            .ok_or_else(|| format!("Modpack file {path} is not hosted on Modrinth"))?;
        files.push((
            path.to_owned(),
            Download {
                url: url.to_owned(),
                sha1: f["hashes"]["sha1"].as_str().unwrap_or("").to_owned(),
                size: f["fileSize"].as_u64().ok_or("Modpack file without size")?,
                path: String::new(),
            },
        ));
    }
    Ok(Index {
        name: v["name"].as_str().unwrap_or("").chars().take(80).collect(),
        game_version,
        loader: loader.0.to_owned(),
        loader_version: loader.1,
        files,
    })
}

/// Unpacks `overrides/` and `client-overrides/` (the latter wins) into the game directory.
pub fn extract_overrides(zip: &mut zip::ZipArchive<std::fs::File>, game: &Path) -> Result<usize> {
    let mut total = 0u64;
    let mut count = 0;
    for prefix in ["overrides/", "client-overrides/"] {
        for i in 0..zip.len() {
            let mut entry = zip.by_index(i).map_err(|_| "Unreadable modpack")?;
            let Some(rel) = entry.name().strip_prefix(prefix).map(str::to_owned) else { continue };
            if entry.is_dir() || rel.is_empty() {
                continue;
            }
            total = total.saturating_add(entry.size());
            if total > MAX_OVERRIDES {
                return Err("Modpack overrides are too large".into());
            }
            let target = safe_join(game, &rel)?;
            if let Some(parent) = target.parent() {
                std::fs::create_dir_all(parent).map_err(|e| e.to_string())?;
            }
            let mut out = std::fs::File::create(&target).map_err(|e| e.to_string())?;
            let copied = std::io::copy(&mut (&mut entry).take(MAX_OVERRIDES), &mut out).map_err(|e| e.to_string())?;
            if copied != entry.size() {
                return Err("Modpack override size mismatch".into());
            }
            count += 1;
        }
    }
    Ok(count)
}

/// Installs the newest release of a Modrinth modpack project into `game`.
pub async fn install(project_id: &str, game: &Path) -> Result<PackInfo> {
    if !mods::valid_id(project_id) {
        return Err("Invalid Modrinth project".into());
    }
    let c = client()?;
    let list = mods::get_json(&c, approved_url(&format!("{}/project/{project_id}/version", mods::API))?, 8 * 1024 * 1024).await?;
    let versions = list.as_array().ok_or("Modpack has no versions")?;
    let has_pack = |v: &&Value| {
        v["files"].as_array().is_some_and(|f| f.iter().any(|f| f["filename"].as_str().is_some_and(|n| n.ends_with(".mrpack"))))
    };
    let version = versions
        .iter()
        .filter(has_pack)
        .find(|v| v["version_type"] == "release")
        .or_else(|| versions.iter().find(has_pack))
        .ok_or("Modpack has no .mrpack file")?;
    let file = version["files"]
        .as_array()
        .and_then(|f| f.iter().find(|f| f["filename"].as_str().is_some_and(|n| n.ends_with(".mrpack"))))
        .ok_or("Modpack has no .mrpack file")?;
    let pack = Download {
        url: approved_url(file["url"].as_str().unwrap_or(""))?.to_string(),
        sha1: file["hashes"]["sha1"].as_str().unwrap_or("").to_owned(),
        size: file["size"].as_u64().filter(|s| *s <= MAX_PACK).ok_or("Modpack file too large")?,
        path: String::new(),
    };
    std::fs::create_dir_all(game).map_err(|e| e.to_string())?;
    let archive: PathBuf = game.join(".onyx-modpack.mrpack");
    download(&c, &pack, &archive).await?;
    let result = unpack(&c, &archive, game).await;
    let _ = std::fs::remove_file(&archive);
    let (index, _) = result?;
    Ok(PackInfo {
        name: index.name,
        version_number: version["version_number"].as_str().unwrap_or("").chars().take(60).collect(),
        game_version: index.game_version,
        loader: index.loader,
        loader_version: index.loader_version,
        files: index.files.len(),
    })
}

async fn unpack(c: &reqwest::Client, archive: &Path, game: &Path) -> Result<(Index, usize)> {
    let mut zip = zip::ZipArchive::new(std::fs::File::open(archive).map_err(|e| e.to_string())?)
        .map_err(|_| "Modpack is not a valid archive")?;
    let mut body = Vec::new();
    zip.by_name("modrinth.index.json")
        .map_err(|_| "Modpack index missing")?
        .take(MAX_INDEX)
        .read_to_end(&mut body)
        .map_err(|_| "Unreadable modpack index")?;
    let index = parse_index(&body)?;
    let jobs = index
        .files
        .iter()
        .map(|(path, d)| Ok::<_, String>((safe_join(game, path)?, d.clone())))
        .collect::<Result<Vec<_>>>()?;
    {
        // Owned jobs keep the future `Send` for Tauri commands.
        let mut results = stream::iter(jobs.into_iter().map(|(target, d)| {
            let c = c.clone();
            async move {
                if let Some(parent) = target.parent() {
                    std::fs::create_dir_all(parent).map_err(|e| e.to_string())?;
                }
                download(&c, &d, &target).await
            }
        }))
        .buffer_unordered(8);
        while let Some(r) = results.next().await {
            r?;
        }
    }
    let overrides = extract_overrides(&mut zip, game)?;
    Ok((index, overrides))
}

#[cfg(test)]
mod tests {
    use super::*;

    fn index(files: &str) -> String {
        format!(
            r#"{{"formatVersion":1,"game":"minecraft","name":"Pack","versionId":"1",
            "dependencies":{{"minecraft":"1.21.1","fabric-loader":"0.16.10"}},"files":[{files}]}}"#
        )
    }
    const SHA: &str = "0123456789abcdef0123456789abcdef01234567";

    #[test]
    fn parses_loader_and_client_files() {
        let f = format!(
            r#"{{"path":"mods/a.jar","hashes":{{"sha1":"{SHA}"}},"fileSize":10,
               "downloads":["https://evil.example/a.jar","https://cdn.modrinth.com/data/x/a.jar"]}},
               {{"path":"mods/server.jar","env":{{"client":"unsupported","server":"required"}},
               "hashes":{{"sha1":"{SHA}"}},"fileSize":1,"downloads":["https://cdn.modrinth.com/s.jar"]}}"#
        );
        let i = parse_index(index(&f).as_bytes()).unwrap();
        assert_eq!((i.loader.as_str(), i.loader_version.as_str(), i.game_version.as_str()), ("fabric", "0.16.10", "1.21.1"));
        assert_eq!(i.files.len(), 1);
        assert_eq!(i.files[0].1.url, "https://cdn.modrinth.com/data/x/a.jar");
    }

    #[test]
    fn rejects_unsafe_paths_and_foreign_hosts() {
        for path in ["../evil.jar", "C:/x.jar", "mods\\\\a.jar"] {
            let f = format!(
                r#"{{"path":"{path}","hashes":{{"sha1":"{SHA}"}},"fileSize":1,"downloads":["https://cdn.modrinth.com/a.jar"]}}"#
            );
            assert!(parse_index(index(&f).as_bytes()).is_err(), "{path}");
        }
        let f = format!(r#"{{"path":"mods/a.jar","hashes":{{"sha1":"{SHA}"}},"fileSize":1,"downloads":["https://evil.example/a.jar"]}}"#);
        assert!(parse_index(index(&f).as_bytes()).unwrap_err().contains("not hosted on Modrinth"));
        assert!(parse_index(br#"{"formatVersion":2,"game":"minecraft"}"#).is_err());
    }

    #[test]
    fn extracts_overrides_inside_game_dir() {
        use std::io::Write;
        let dir = std::env::temp_dir().join(format!("onyx-pack-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&dir);
        std::fs::create_dir_all(&dir).unwrap();
        let file = dir.join("p.mrpack");
        {
            let mut w = zip::ZipWriter::new(std::fs::File::create(&file).unwrap());
            let o = zip::write::SimpleFileOptions::default();
            w.start_file("overrides/config/a.txt", o).unwrap();
            w.write_all(b"one").unwrap();
            w.start_file("client-overrides/config/a.txt", o).unwrap();
            w.write_all(b"two").unwrap();
            w.start_file("other/ignored.txt", o).unwrap();
            w.finish().unwrap();
        }
        let game = dir.join("game");
        let mut zip = zip::ZipArchive::new(std::fs::File::open(&file).unwrap()).unwrap();
        assert_eq!(extract_overrides(&mut zip, &game).unwrap(), 2);
        assert_eq!(std::fs::read_to_string(game.join("config/a.txt")).unwrap(), "two");
        assert!(!game.join("other").exists());
        let _ = std::fs::remove_dir_all(&dir);
    }
}
