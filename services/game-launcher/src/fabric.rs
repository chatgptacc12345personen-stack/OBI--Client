use crate::*;

pub fn maven_path(name: &str) -> Result<String> {
    let p: Vec<_> = name.split(':').collect();
    if p.len() != 3
        || p.iter().any(|s| {
            s.is_empty()
                || !s
                    .bytes()
                    .all(|b| b.is_ascii_alphanumeric() || b"._-+".contains(&b))
        })
    {
        return Err("Invalid Fabric Maven coordinate".into());
    }
    let path = format!(
        "{}/{}/{}/{}-{}.jar",
        p[0].replace('.', "/"),
        p[1],
        p[2],
        p[1],
        p[2]
    );
    safe_join(Path::new("libraries"), &path)?;
    Ok(path)
}
/// Fabric and Quilt share the same profile format (meta service + Maven libraries).
pub struct Meta {
    pub name: &'static str,
    pub meta: &'static str,
    pub repos: &'static [&'static str],
}
pub const FABRIC: Meta = Meta {
    name: "Fabric",
    meta: "https://meta.fabricmc.net/v2",
    repos: &["https://maven.fabricmc.net/"],
};
pub const QUILT: Meta = Meta {
    name: "Quilt",
    meta: "https://meta.quiltmc.org/v3",
    repos: &["https://maven.fabricmc.net/", "https://maven.quiltmc.org/repository/release/"],
};
/// Newest stable loader: Fabric marks it, Quilt uses pre-release suffixes.
pub fn pick_loader(list: &Value) -> Option<String> {
    let list = list.as_array()?;
    let stable = |v: &&Value| match v["loader"]["stable"].as_bool() {
        Some(s) => s,
        None => v["loader"]["version"].as_str().is_some_and(|x| !x.contains('-')),
    };
    list.iter()
        .find(stable)
        .or_else(|| list.first())
        .and_then(|v| v["loader"]["version"].as_str())
        .map(str::to_owned)
}
pub async fn install(
    version: &str,
    root: &Path,
    notify: impl Fn(Progress) + Send + Sync,
) -> Result<Installed> {
    install_with(&FABRIC, version, root, notify).await
}
pub async fn install_with(
    m: &Meta,
    version: &str,
    root: &Path,
    notify: impl Fn(Progress) + Send + Sync,
) -> Result<Installed> {
    safe_join(root, version)?;
    let c = client()?;
    let list: Value = serde_json::from_slice(
        &bounded_body(
            response(
                &c,
                &format!("{}/versions/loader/{version}", m.meta),
            )
            .await?,
            4 * 1024 * 1024,
        )
        .await?,
    )
    .map_err(|_| "Invalid Fabric loader list")?;
    let loader = pick_loader(&list)
        .ok_or_else(|| format!("No {} loader for this Minecraft version", m.name))?;
    let loader = loader.as_str();
    safe_join(root, loader)?;
    let profile: Value = serde_json::from_slice(
        &bounded_body(
            response(
                &c,
                &format!("{}/versions/loader/{version}/{loader}/profile/json", m.meta),
            )
            .await?,
            4 * 1024 * 1024,
        )
        .await?,
    )
    .map_err(|_| "Invalid Fabric profile")?;
    if profile["inheritsFrom"].as_str() != Some(version) {
        return Err("Fabric parent version mismatch".into());
    }
    let mut installed = crate::install(version, root, &notify).await?;
    let libs = profile["libraries"]
        .as_array()
        .ok_or("Fabric libraries missing")?;
    let mut extra = Vec::new();
    for (i, lib) in libs.iter().enumerate() {
        let path = maven_path(lib["name"].as_str().ok_or("Missing Maven name")?)?;
        let repo = lib["url"]
            .as_str()
            .filter(|u| m.repos.contains(u))
            .ok_or("Unapproved loader Maven repository")?;
        let url = format!("{repo}{path}");
        let sha1 = if let Some(hash) = lib["sha1"].as_str() {
            hash.to_owned()
        } else {
            String::from_utf8(bounded_body(response(&c, &format!("{url}.sha1")).await?, 256).await?)
                .map_err(|_| "Invalid Maven checksum")?
                .split_whitespace()
                .next()
                .ok_or("Empty Maven checksum")?
                .to_owned()
        };
        if !valid_hash(&sha1) {
            return Err("Invalid Fabric SHA-1".into());
        }
        let target = safe_join(&root.join("libraries"), &path)?;
        if let Some(size) = lib["size"].as_u64() {
            download(
                &c,
                &Download {
                    url,
                    sha1,
                    size,
                    path,
                },
                &target,
            )
            .await?;
        } else {
            // The publisher provides .sha1 for loader/intermediary; HTTP length is only
            // a size bound. Cryptographic integrity still comes from that checksum.
            let r = response(&c, &url).await?;
            let size = r
                .content_length()
                .ok_or("Fabric artifact has no content length")?;
            if size > 128 * 1024 * 1024 {
                return Err("Fabric library too large".into());
            }
            let d = Download {
                url,
                sha1,
                size,
                path,
            };
            if !matches_hash(&target, &d).await {
                persist_response(r, &d, &target).await?;
            }
        }
        extra.push(target);
        notify(Progress {
            phase: format!("{} {loader}", m.name),
            completed: i + 1,
            total: libs.len(),
        });
    }
    extra.extend(installed.classpath);
    installed.classpath = extra;
    installed.main_class = profile["mainClass"]
        .as_str()
        .ok_or("Fabric main class missing")?
        .into();
    installed.metadata["mainClass"] = profile["mainClass"].clone();
    for kind in ["jvm", "game"] {
        if let Some(args) = profile["arguments"][kind].as_array() {
            installed.metadata["arguments"][kind]
                .as_array_mut()
                .ok_or("Parent arguments missing")?
                .extend(args.iter().cloned());
        }
    }
    let id = profile["id"].as_str().ok_or("Fabric version ID missing")?;
    safe_join(root, id)?;
    installed.version = id.into();
    // Keep the parent directory: its native extraction belongs to this game version.
    let dir = safe_join(root, &format!("versions/{id}"))?;
    tokio::fs::create_dir_all(&dir)
        .await
        .map_err(|e| e.to_string())?;
    tokio::fs::write(
        dir.join("fabric-profile.json"),
        serde_json::to_vec_pretty(&profile).map_err(|e| e.to_string())?,
    )
    .await
    .map_err(|e| e.to_string())?;
    Ok(installed)
}
#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn coordinate_paths() {
        assert_eq!(
            maven_path("net.fabricmc:fabric-loader:0.20.1").unwrap(),
            "net/fabricmc/fabric-loader/0.20.1/fabric-loader-0.20.1.jar"
        );
        for bad in ["../../bad:x:1", "x:y:1:classifier", "x:y:/evil", "x::1"] {
            assert!(maven_path(bad).is_err());
        }
    }
}
