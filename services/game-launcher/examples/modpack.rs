//! Live check: cargo run --release --example modpack -- <project-id> <game-dir>
#[tokio::main]
async fn main() {
    let a: Vec<String> = std::env::args().collect();
    match onyx_game_launcher::modpack::install(&a[1], std::path::Path::new(&a[2])).await {
        Ok(p) => println!("{p:?}"),
        Err(e) => {
            eprintln!("ERR {e}");
            std::process::exit(1)
        }
    }
}
