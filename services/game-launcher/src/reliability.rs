use super::*;
use tokio::net::TcpListener;
async fn fixture(body: &[u8], status: u16) -> reqwest::Response {
    let listener = TcpListener::bind("127.0.0.1:0").await.unwrap();
    let addr = listener.local_addr().unwrap();
    let body = body.to_vec();
    tokio::spawn(async move {
        let (mut socket, _) = listener.accept().await.unwrap();
        let mut buf = [0; 4096];
        let _ = socket.read(&mut buf).await;
        let header = format!(
            "HTTP/1.1 {status} Test\r\nContent-Length: {}\r\nConnection: close\r\n\r\n",
            body.len()
        );
        socket.write_all(header.as_bytes()).await.unwrap();
        socket.write_all(&body).await.unwrap();
    });
    reqwest::Client::new()
        .get(format!("http://{addr}"))
        .send()
        .await
        .unwrap()
}
fn descriptor() -> Download {
    Download {
        url: "https://piston-data.mojang.com/test".into(),
        sha1: "a9993e364706816aba3e25717850c26c9cd0d89d".into(),
        size: 3,
        path: "asset".into(),
    }
}
#[tokio::test]
async fn corrupt_download_preserves_previous_file() {
    let dir = tempfile::tempdir().unwrap();
    let path = dir.path().join("asset");
    std::fs::write(&path, b"old").unwrap();
    assert!(
        persist_response(fixture(b"bad", 200).await, &descriptor(), &path)
            .await
            .is_err()
    );
    assert_eq!(std::fs::read(&path).unwrap(), b"old");
    assert_eq!(std::fs::read_dir(dir.path()).unwrap().count(), 1);
}
#[tokio::test]
async fn verified_download_replaces_corrupt_cache() {
    let dir = tempfile::tempdir().unwrap();
    let path = dir.path().join("asset");
    std::fs::write(&path, b"bad").unwrap();
    assert!(!matches_hash(&path, &descriptor()).await);
    persist_response(fixture(b"abc", 200).await, &descriptor(), &path)
        .await
        .unwrap();
    assert!(matches_hash(&path, &descriptor()).await);
}
#[tokio::test]
async fn oversized_and_truncated_downloads_rejected() {
    for bytes in [&b"ab"[..], &b"abcd"[..]] {
        let dir = tempfile::tempdir().unwrap();
        let path = dir.path().join("asset");
        assert!(
            persist_response(fixture(bytes, 200).await, &descriptor(), &path)
                .await
                .is_err()
        );
        assert!(!path.exists());
    }
}
#[tokio::test]
async fn metadata_stream_is_bounded() {
    assert!(bounded_body(fixture(b"12345", 200).await, 4).await.is_err());
}
#[tokio::test]
async fn network_connection_refused() {
    let listener = TcpListener::bind("127.0.0.1:0").await.unwrap();
    let addr = listener.local_addr().unwrap();
    drop(listener);
    let r = reqwest::Client::builder()
        .timeout(Duration::from_secs(2))
        .build()
        .unwrap()
        .get(format!("http://{addr}"))
        .send()
        .await;
    assert!(r.is_err());
}
#[test]
fn validates_version_metadata() {
    assert!(parse_versions(b"not json").is_err());
    let v = serde_json::json!({"id":"1.21.11","type":"release","url":"https://piston-meta.mojang.com/test","sha1":"a".repeat(40)});
    assert_eq!(
        parse_versions(&serde_json::to_vec(&serde_json::json!({"versions":[v.clone()]})).unwrap())
            .unwrap()
            .len(),
        1
    );
    assert!(parse_versions(
        &serde_json::to_vec(&serde_json::json!({"versions":[v.clone(),v]})).unwrap()
    )
    .is_err());
}
fn installed() -> Installed {
    Installed {
        version: "1.21.11".into(),
        directory: PathBuf::from("C:/ONYX data/versions/1.21.11"),
        classpath: vec![PathBuf::from("C:/ONYX data/client.jar")],
        main_class: "net.minecraft.client.main.Main".into(),
        java_major: 21,
        metadata: serde_json::json!({"assetIndex":{"id":"29"},"arguments":{"jvm":["-cp","${classpath}"],"game":["--username","${auth_player_name}","--gameDir","${game_directory}","--accessToken","${auth_access_token}",{"rules":[{"action":"allow","features":{"is_demo_user":true}}],"value":"--demo"}]}}),
    }
}
fn session() -> VerifiedSession {
    VerifiedSession {
        name: "UnitTest".into(),
        uuid: "1".repeat(32),
        access_token: "SYNTHETIC_UNIT_TEST_ONLY".into(),
        client_id: String::new(),
        xuid: String::new(),
    }
}
#[test]
fn arguments_preserve_spaces_without_shell_quoting() {
    let args = launch_arguments(
        &installed(),
        Path::new("C:/ONYX data"),
        Path::new("C:/ONYX data/profiles/test"),
        4096,
        &[],
        &session(),
    )
    .unwrap();
    assert!(args.contains(&"C:/ONYX data/profiles/test".to_owned()));
    assert!(!args.contains(&"--demo".to_owned()));
    assert!(args.contains(&"-Xmx4096M".to_owned()));
    assert!(!args.iter().any(|s| s.contains("${")));
    // fast-start defaults, but a profile with its own collector keeps full control
    assert!(args.contains(&"-Xms2048M".to_owned()) && args.contains(&"-XX:+UseG1GC".to_owned()));
    let own = launch_arguments(&installed(), Path::new("r"), Path::new("g"), 4096, &["-XX:+UseZGC".into()], &session()).unwrap();
    assert!(!own.iter().any(|a| a == "-XX:+UseG1GC" || a.starts_with("-Xms")) && own.contains(&"-XX:+UseZGC".to_owned()));
}
#[test]
fn arguments_reject_unresolved_placeholders_and_empty_sessions() {
    let mut i = installed();
    i.metadata["arguments"]["game"] = serde_json::json!(["${unimplemented}"]);
    assert!(launch_arguments(
        &i,
        Path::new("root"),
        Path::new("game"),
        4096,
        &[],
        &session()
    )
    .is_err());
    let mut s = session();
    s.access_token.clear();
    assert!(launch_arguments(
        &installed(),
        Path::new("root"),
        Path::new("game"),
        4096,
        &[],
        &s
    )
    .is_err());
}
#[test]
fn windows_version_rules_are_evaluated() {
    assert!(allowed(
        &serde_json::json!({"rules":[{"action":"allow","os":{"name":"windows","version":"^10\\."}}]})
    ));
    assert!(!allowed(
        &serde_json::json!({"rules":[{"action":"allow","os":{"name":"windows","version":"^6\\."}}]})
    ));
}
