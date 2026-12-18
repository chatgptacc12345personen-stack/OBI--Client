//! OBI graphics preset ("Client Preset" in the Studio, also set by the AI). Only vanilla video settings
//! every player can change in Minecraft's own menu. Stored in <data>/designs/preset.settings.json and,
//! when switched on, written into the profile's options.txt just before the game starts: once per press
//! of "use in game" and profile, so whatever the player changes in Minecraft afterwards (FOV!) stays. Keys follow
//! options.txt of Java Edition 1.21.x; all other lines of the file stay untouched.
use std::path::Path;

const FILE: &str = "preset.settings.json";
/// In the game folder: which preset was written there last.
const MARK: &str = ".obi-preset";

fn file(data: &Path) -> std::path::PathBuf {
    data.join("designs").join(FILE)
}

pub fn get(data: &Path) -> serde_json::Value {
    std::fs::read(file(data)).ok().and_then(|b| serde_json::from_slice(&b).ok()).unwrap_or(serde_json::Value::Null)
}

pub fn save(data: &Path, settings: &serde_json::Value) -> Result<(), String> {
    let bytes = serde_json::to_vec(settings).map_err(|e| e.to_string())?;
    if bytes.len() > 16 * 1024 || !settings.is_object() {
        return Err("Invalid preset".into());
    }
    let p = file(data);
    std::fs::create_dir_all(p.parent().unwrap()).map_err(|e| e.to_string())?;
    let tmp = p.with_extension("tmp");
    std::fs::write(&tmp, &bytes).map_err(|e| e.to_string())?;
    std::fs::rename(&tmp, &p).map_err(|e| e.to_string())
}

fn int(v: &serde_json::Value, lo: i64, hi: i64) -> Option<i64> {
    v.as_f64().filter(|f| f.is_finite()).map(|f| (f.round() as i64).clamp(lo, hi))
}
fn float(v: &serde_json::Value, lo: f64, hi: f64) -> Option<f64> {
    v.as_f64().filter(|f| f.is_finite()).map(|f| f.clamp(lo, hi))
}

/// Preset (as the Studio stores it) → options.txt key and value. Unknown or broken fields are skipped.
pub fn option_lines(p: &serde_json::Value) -> Vec<(&'static str, String)> {
    let mut out: Vec<(&'static str, String)> = vec![];
    let b = |v: &serde_json::Value| v.as_bool().map(|x| x.to_string());
    let mut put = |k: &'static str, v: Option<String>| {
        if let Some(v) = v {
            out.push((k, v));
        }
    };
    put("renderDistance", int(&p["renderDistance"], 2, 32).map(|x| x.to_string()));
    put("simulationDistance", int(&p["simulationDistance"], 5, 32).map(|x| x.to_string()));
    // 1.21.11 stores the graphics preset by name ("graphicsPreset", the old "graphicsMode" number is
    // ignored); the game only fills in the preset's detail settings when it is picked in the menu, so
    // write those too: leaves, transparency and rain range like Minecraft's own presets.
    if let Some(g) = p["graphics"].as_str().filter(|g| ["fast", "fancy", "fabulous"].contains(g)) {
        put("graphicsPreset", Some(format!("\"{g}\"")));
        put("cutoutLeaves", Some((g != "fast").to_string()));
        put("improvedTransparency", Some((g == "fabulous").to_string()));
        put("weatherRadius", Some(if g == "fast" { "5" } else { "10" }.to_string()));
    }
    put("maxFps", int(&p["maxFps"], 10, 260).map(|x| x.to_string()));
    put("enableVsync", b(&p["vsync"]));
    put("particles", p["particles"].as_str().and_then(|g| ["all", "decreased", "minimal"].iter().position(|x| *x == g)).map(|i| i.to_string()));
    put("renderClouds", p["clouds"].as_str().and_then(|c| match c { "off" => Some("\"false\""), "fast" => Some("\"fast\""), "fancy" => Some("\"true\""), _ => None }).map(String::from));
    put("entityShadows", b(&p["entityShadows"]));
    put("biomeBlendRadius", int(&p["biomeBlend"], 0, 7).map(|x| x.to_string()));
    put("mipmapLevels", int(&p["mipmap"], 0, 4).map(|x| x.to_string()));
    put("ao", b(&p["smoothLighting"]));
    put("entityDistanceScaling", float(&p["entityDistance"], 0.5, 5.0).map(|x| format!("{x:.2}")));
    // options.txt stores the field of view as (degrees − 70) / 40
    put("fov", int(&p["fov"], 30, 110).map(|d| format!("{:.4}", (d as f64 - 70.0) / 40.0)));
    put("guiScale", int(&p["guiScale"], 0, 4).map(|x| x.to_string()));
    put("bobView", b(&p["bobbing"]));
    put("gamma", float(&p["brightness"], 0.0, 1.0).map(|x| format!("{x:.2}")));
    out
}

/// Sets the preset's keys in the text of options.txt; every other line stays as it is. A string value
/// keeps the quoting the file already uses for that key.
pub fn merge(options: &str, preset: &serde_json::Value) -> String {
    let lines = option_lines(preset);
    let mut done = vec![false; lines.len()];
    let mut out: Vec<String> = options
        .lines()
        .map(|l| {
            let Some((k, old)) = l.split_once(':') else { return l.to_string() };
            match lines.iter().position(|(key, _)| *key == k) {
                Some(i) => {
                    done[i] = true;
                    let v = &lines[i].1;
                    let v = if old.starts_with('"') == v.starts_with('"') { v.clone() } else if old.starts_with('"') { format!("\"{v}\"") } else { v.trim_matches('"').to_string() };
                    format!("{k}:{v}")
                }
                None => l.to_string(),
            }
        })
        .collect();
    for (i, (k, v)) in lines.iter().enumerate() {
        if !done[i] {
            out.push(format!("{k}:{v}"));
        }
    }
    out.join("\n") + "\n"
}

/// Before the game starts: writes the preset into the profile's options.txt when it is switched on.
/// The very first start of a profile has no options.txt yet; Minecraft makes it, and the preset
/// is applied from the next start on (so the game's own version and defaults stay in the file).
pub fn apply(data: &Path, game: &Path) -> Result<Option<&'static str>, String> {
    let s = get(data);
    if s["on"].as_bool() != Some(true) {
        return Ok(None);
    }
    let p = game.join("options.txt");
    let mark = game.join(MARK);
    let Ok(text) = std::fs::read_to_string(&p) else {
        let _ = std::fs::write(&mark, "pending");
        return Ok(Some("preset-after-first-start"));
    };
    let version = format!("{} {}", s["saved"], s["current"]);
    let last = std::fs::read_to_string(&mark).ok();
    if last.as_deref() == Some(version.as_str()) {
        return Ok(Some("already written, the player's own changes stay"));
    }
    // launchers up to 1.0.5 wrote the preset at every start: it is in this file already, keep what the player has now
    let old_launcher = last.is_none() && s["saved"].is_null();
    if !old_launcher {
        let merged = merge(&text, &s["current"]);
        if merged != text {
            std::fs::write(&p, merged).map_err(|e| e.to_string())?;
        }
    }
    std::fs::write(&mark, version).map_err(|e| e.to_string())?;
    Ok(Some(if old_launcher { "already written, the player's own changes stay" } else { "preset" }))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn maps_and_clamps_vanilla_settings() {
        let p = serde_json::json!({"renderDistance": 99, "graphics": "fast", "clouds": "off", "fov": 90, "brightness": 7, "particles": "minimal", "vsync": false, "x": 1});
        let l = option_lines(&p);
        let get = |k: &str| l.iter().find(|(key, _)| *key == k).map(|(_, v)| v.clone());
        assert_eq!(get("renderDistance").as_deref(), Some("32"));
        assert_eq!(get("graphicsPreset").as_deref(), Some("\"fast\""));
        assert_eq!(get("cutoutLeaves").as_deref(), Some("false"));
        assert_eq!(get("weatherRadius").as_deref(), Some("5"));
        assert!(get("graphicsMode").is_none()); // gone in 1.21.11
        assert_eq!(get("renderClouds").as_deref(), Some("\"false\""));
        assert_eq!(get("fov").as_deref(), Some("0.5000"));
        assert_eq!(get("gamma").as_deref(), Some("1.00")); // never brighter than the vanilla slider
        assert_eq!(get("particles").as_deref(), Some("2"));
        assert_eq!(get("enableVsync").as_deref(), Some("false"));
        assert!(get("simulationDistance").is_none());
    }

    #[test]
    fn merge_keeps_other_lines_and_quoting() {
        let text = "version:4556\nrenderDistance:12\nrenderClouds:true\nkey_key.jump:key.keyboard.space\nlang:de_de\n";
        let m = merge(text, &serde_json::json!({"renderDistance": 6, "clouds": "fast", "bobbing": false}));
        assert!(m.starts_with("version:4556\nrenderDistance:6\nrenderClouds:fast\nkey_key.jump:key.keyboard.space\nlang:de_de\n"));
        assert!(m.ends_with("bobView:false\n"));
        let q = merge("renderClouds:\"true\"\n", &serde_json::json!({"clouds": "off"}));
        assert_eq!(q, "renderClouds:\"false\"\n");
    }

    /// Dev only: writes an AI-style "max FPS" preset into the options.txt of OBI_TEST_GAME (the mod's
    /// client gametest run folder), which StudioAreasTest then checks inside the running game.
    #[test]
    #[ignore]
    fn apply_test_preset() {
        let Ok(game) = std::env::var("OBI_TEST_GAME") else { return };
        let data = tempfile::tempdir().unwrap();
        save(data.path(), &serde_json::json!({"on": true, "current": {"renderDistance": 6, "simulationDistance": 5, "graphics": "fast", "maxFps": 260,
            "vsync": false, "particles": "minimal", "clouds": "off", "entityShadows": false, "biomeBlend": 0, "mipmap": 0, "smoothLighting": false,
            "entityDistance": 1, "fov": 80, "guiScale": 0, "bobbing": false, "brightness": 0.6}})).unwrap();
        println!("{:?}", apply(data.path(), Path::new(&game)).unwrap());
    }

    #[test]
    fn apply_only_when_on_and_options_exist() {
        let data = tempfile::tempdir().unwrap();
        let game = tempfile::tempdir().unwrap();
        assert_eq!(apply(data.path(), game.path()).unwrap(), None);
        save(data.path(), &serde_json::json!({"on": true, "current": {"renderDistance": 8}})).unwrap();
        assert_eq!(apply(data.path(), game.path()).unwrap(), Some("preset-after-first-start"));
        assert!(!game.path().join("options.txt").exists());
        std::fs::write(game.path().join("options.txt"), "version:4556\nrenderDistance:12\n").unwrap();
        assert_eq!(apply(data.path(), game.path()).unwrap(), Some("preset"));
        assert_eq!(std::fs::read_to_string(game.path().join("options.txt")).unwrap(), "version:4556\nrenderDistance:8\n");
        assert!(save(data.path(), &serde_json::json!([1])).is_err());
    }

    #[test]
    fn changes_made_in_the_game_survive_the_next_start() {
        let data = tempfile::tempdir().unwrap();
        let game = tempfile::tempdir().unwrap();
        let o = game.path().join("options.txt");
        let fov = || std::fs::read_to_string(&o).unwrap();
        // stored by an older launcher, which wrote it at every start: the player's FOV stays
        save(data.path(), &serde_json::json!({"on": true, "current": {"fov": 70}})).unwrap();
        std::fs::write(&o, "fov:1.0\n").unwrap();
        apply(data.path(), game.path()).unwrap();
        assert_eq!(fov(), "fov:1.0\n");
        // "use in game" pressed: written once
        save(data.path(), &serde_json::json!({"on": true, "saved": 1, "current": {"fov": 90}})).unwrap();
        apply(data.path(), game.path()).unwrap();
        assert_eq!(fov(), "fov:0.5000\n");
        std::fs::write(&o, "fov:1.0\n").unwrap();
        apply(data.path(), game.path()).unwrap();
        assert_eq!(fov(), "fov:1.0\n");
        // pressed again with the same values: written again
        save(data.path(), &serde_json::json!({"on": true, "saved": 2, "current": {"fov": 90}})).unwrap();
        apply(data.path(), game.path()).unwrap();
        assert_eq!(fov(), "fov:0.5000\n");
    }
}
