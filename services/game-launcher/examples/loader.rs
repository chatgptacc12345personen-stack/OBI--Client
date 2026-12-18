//! Live check: cargo run --release --example loader -- <mc-version> <root> <quilt|neoforge|forge>
use onyx_game_launcher::{fabric, forge};
#[tokio::main]
async fn main() {
    let a: Vec<String> = std::env::args().collect();
    let (mc, root, loader) = (&a[1], std::path::PathBuf::from(&a[2]), a[3].as_str());
    let notify = |p: onyx_game_launcher::Progress| eprintln!("{} {}/{}", p.phase, p.completed, p.total);
    let installed = match loader {
        "quilt" => fabric::install_with(&fabric::QUILT, mc, &root, notify).await,
        "neoforge" => forge::install(&forge::NEOFORGE, mc, &root, notify).await,
        "forge" => forge::install(&forge::FORGE, mc, &root, notify).await,
        _ => panic!("loader"),
    }
    .expect("install");
    println!("{} main={} classpath={} java={}", installed.version, installed.main_class, installed.classpath.len(), installed.java_major);
}
