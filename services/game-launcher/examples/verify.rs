//! Explicit live installation smoke test. Writes only to the provided directory.
#[tokio::main]
async fn main() {
    let mut args = std::env::args().skip(1);
    let version = args.next().expect("version required");
    let dir = std::path::PathBuf::from(args.next().expect("output directory required"));
    let loader = args.next().unwrap_or_else(|| "vanilla".into());
    let runtime = args.next().is_some_and(|s| s == "--runtime");
    let progress = |p: onyx_game_launcher::Progress| {
        if p.completed % 250 == 0 || p.completed == p.total {
            println!("{} {}/{}", p.phase, p.completed, p.total);
        }
    };
    let result = if loader == "fabric" {
        onyx_game_launcher::fabric::install(&version, &dir, progress).await
    } else {
        onyx_game_launcher::install(&version, &dir, progress).await
    };
    match result {
        Ok(i) => {
            println!(
                "Verified {}. Java {}. {} classpath entries.",
                i.version,
                i.java_major,
                i.classpath.len()
            );
            let result = if runtime {
                onyx_game_launcher::runtime::install_official(&i, &dir, progress).await
            } else {
                onyx_game_launcher::runtime::ensure(&i, &dir, progress).await
            };
            match result {
                Ok(java) => println!("Java verified: {}", java.display()),
                Err(e) => {
                    eprintln!("{e}");
                    std::process::exit(1);
                }
            }
        }
        Err(e) => {
            eprintln!("{e}");
            std::process::exit(1);
        }
    }
}
