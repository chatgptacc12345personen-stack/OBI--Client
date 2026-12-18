//! Live check: cargo run --release --example mods -- <query> <mc-version> <mods-dir>
use onyx_game_launcher::mods;
#[tokio::main]
async fn main() {
    let a: Vec<String> = std::env::args().collect();
    let (q, v, dir) = (&a[1], &a[2], std::path::PathBuf::from(&a[3]));
    let page = mods::search(&mods::SearchQuery { query: q.clone(), game_version: v.clone(), ..Default::default() })
        .await
        .expect("search");
    println!("{} hits total", page.total);
    for h in page.hits.iter().take(5) {
        println!("  {} ({}) {} downloads", h.title, h.project_id, h.downloads);
    }
    let first = &page.hits[0];
    let added = mods::install(&first.project_id, v, "fabric", mods::Kind::Mod, &dir).await.expect("install");
    for m in &added {
        println!("installed {} {} -> {} (needed by {:?})", m.title, m.version_number, m.file_name, m.required_by);
    }
    println!("in folder: {:?}", mods::installed(&dir).iter().map(|m| &m.file_name).collect::<Vec<_>>());
}
