//! Real check against Modrinth: mod_update <game folder with mods/> <minecraft> [loader]. Changes that folder.
#[tokio::main]
async fn main() {
    let a: Vec<String> = std::env::args().skip(1).collect();
    let game = std::path::PathBuf::from(&a[0]);
    if a.get(1).is_some_and(|x| x == "undo") {
        return println!("{:?}", onyx_game_launcher::mod_updates::undo(&game));
    }
    let r = onyx_game_launcher::mod_updates::run(&game, &a[1], a.get(2).map_or("fabric", String::as_str), |_| {}).await;
    println!("{}", r.map(|r| serde_json::to_string_pretty(&r).unwrap()).unwrap_or_else(|e| format!("ERROR {e}")));
}
