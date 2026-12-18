//! Item designs (OBI Premium): one look per item (end crystal, totem, obsidian, …), chosen in the launcher or
//! in the game. Only the choice is stored here ({slot: {style, c1, c2, move}}); the OBI mod paints the textures
//! from the player's own Minecraft files when the game starts. Minecraft's textures never leave the PC.
use base64::Engine;
use std::io::Read;
use std::path::Path;

const FILE: &str = "item-designs.json";
const SEEN: &str = "premium-seen";
const WEEK_MS: u128 = 7 * 86_400_000;

fn now_ms() -> u128 {
    std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH).map(|d| d.as_millis()).unwrap_or(0)
}

/// The AI server told us the plan of this player; kept for a week so offline starts still know it.
pub fn note_premium(data: &Path, on: bool) {
    let f = data.join(SEEN);
    if on {
        let _ = std::fs::write(f, now_ms().to_string());
    } else {
        let _ = std::fs::remove_file(f);
    }
}

fn seen(file: &Path) -> bool {
    std::fs::read_to_string(file).ok().and_then(|s| s.trim().parse::<u128>().ok()).is_some_and(|t| t <= now_ms() + 60_000 && now_ms().saturating_sub(t) < WEEK_MS)
}

/// Premium by key (launcher) or by the account in the game (noted by the mod in its config folder).
pub fn premium<'a>(data: &Path, games: impl Iterator<Item = &'a Path>) -> bool {
    seen(&data.join(SEEN)) || games.into_iter().any(|g| seen(&g.join(crate::cosmetics::CONFIG_DIR).join(SEEN)))
}

fn word(s: &str) -> bool {
    (1..=24).contains(&s.len()) && s.bytes().all(|b| b.is_ascii_lowercase() || b == b'_')
}
fn hex(v: &serde_json::Value) -> Option<String> {
    v.as_str().filter(|s| s.len() == 6 && s.bytes().all(|b| b.is_ascii_hexdigit())).map(|s| s.to_ascii_lowercase())
}

fn tex_path(p: &str) -> bool {
    (1..=80).contains(&p.len()) && p.bytes().all(|b| b.is_ascii_lowercase() || b.is_ascii_digit() || b == b'_' || b == b'/') && !p.contains("//")
}

/// Pixels painted by hand (style "own"): {texture path: {w, h, px: AARRGGBB per pixel}}, at most 128x128 each.
fn own(v: &serde_json::Value) -> Option<serde_json::Value> {
    let mut out = serde_json::Map::new();
    let mut total = 0usize;
    for (path, o) in v.as_object()?.iter().take(16) {
        let (Some(w), Some(h), Some(px)) = (o["w"].as_u64(), o["h"].as_u64(), o["px"].as_str()) else { continue };
        if !tex_path(path) || !(1..=128).contains(&w) || !(1..=128).contains(&h) || px.len() as u64 != w * h * 8 || !px.bytes().all(|b| b.is_ascii_hexdigit()) {
            continue;
        }
        total += px.len();
        if total > 600_000 {
            break;
        }
        out.insert(path.clone(), serde_json::json!({ "w": w, "h": h, "px": px.to_ascii_lowercase() }));
    }
    (!out.is_empty()).then_some(serde_json::Value::Object(out))
}

/// Known fields only; anything odd is left out.
pub fn clean(v: &serde_json::Value) -> serde_json::Value {
    let mut out = serde_json::Map::new();
    for (slot, d) in v.as_object().into_iter().flatten().take(100) {
        if d["style"] == "own" && word(slot) {
            if let Some(o) = own(&d["own"]) {
                out.insert(slot.clone(), serde_json::json!({ "style": "own", "c1": "000000", "c2": "000000", "move": false, "own": o }));
            }
            continue;
        }
        let (Some(style), Some(c1), Some(c2)) = (d["style"].as_str().filter(|s| word(s)), hex(&d["c1"]), hex(&d["c2"])) else { continue };
        if word(slot) {
            out.insert(slot.clone(), serde_json::json!({ "style": style, "c1": c1, "c2": c2, "move": d["move"].as_bool().unwrap_or(false) }));
        }
    }
    serde_json::Value::Object(out)
}

pub fn get(data: &Path) -> serde_json::Value {
    let v = std::fs::read(data.join(FILE)).ok().and_then(|b| serde_json::from_slice::<serde_json::Value>(&b).ok());
    clean(v.as_ref().map(|v| &v["items"]).unwrap_or(&serde_json::Value::Null))
}

pub fn save(data: &Path, items: &serde_json::Value) -> Result<(), String> {
    std::fs::create_dir_all(data).map_err(|e| e.to_string())?;
    let v = serde_json::json!({ "version": 1, "items": clean(items) });
    std::fs::write(data.join(FILE), serde_json::to_vec(&v).map_err(|e| e.to_string())?).map_err(|e| e.to_string())
}

/// Picks made in the game: "item.<slot>": "none" or "style|c1|c2|1".
pub fn take(data: &Path, choice: &serde_json::Value) {
    let mut items = get(data);
    let mut changed = false;
    for (k, v) in choice.as_object().into_iter().flatten() {
        let (Some(slot), Some(text)) = (k.strip_prefix("item.").filter(|s| word(s)), v.as_str()) else { continue };
        changed = true;
        if text == "none" {
            items.as_object_mut().map(|o| o.remove(slot));
            continue;
        }
        let p: Vec<&str> = text.split('|').collect();
        if p.len() == 4 && p[0] != "own" {
            items[slot] = serde_json::json!({ "style": p[0], "c1": p[1], "c2": p[2], "move": p[3] == "1" });
        }
    }
    if changed {
        let _ = save(data, &items);
    }
}

/// The game's own textures for the pictures in the launcher, from the installed client jar (as base64 PNG).
pub fn textures(jar: &Path, paths: &[String]) -> Result<std::collections::BTreeMap<String, String>, String> {
    let mut out = std::collections::BTreeMap::new();
    let Ok(file) = std::fs::File::open(jar) else { return Ok(out) };
    let mut zip = zip::ZipArchive::new(file).map_err(|e| e.to_string())?;
    for p in paths.iter().take(120) {
        if !tex_path(p) {
            return Err("Invalid texture".into());
        }
        let Ok(e) = zip.by_name(&format!("assets/minecraft/textures/{p}.png")) else { continue };
        let mut b = vec![];
        e.take(1024 * 1024).read_to_end(&mut b).map_err(|e| e.to_string())?;
        out.insert(p.clone(), base64::engine::general_purpose::STANDARD.encode(&b));
    }
    Ok(out)
}

/// Mods switched on or off in the OBI menu (config/obi-cosmetics/mods-next.json). A jar the running game still
/// holds cannot be renamed yet: such entries stay for the next try.
pub fn take_mod_switches(game: &Path) -> Vec<String> {
    let file = game.join(crate::cosmetics::CONFIG_DIR).join("mods-next.json");
    let Some(v) = std::fs::read(&file).ok().and_then(|b| serde_json::from_slice::<serde_json::Map<String, serde_json::Value>>(&b).ok()) else { return vec![] };
    let mods = game.join("mods");
    let (mut done, mut left) = (vec![], serde_json::Map::new());
    for (name, on) in v {
        let Some(on) = on.as_bool() else { continue };
        if name.eq_ignore_ascii_case("obi-cosmetics.jar") || name.contains(['/', '\\']) {
            continue;
        }
        let there = mods.join(&name).is_file() || mods.join(format!("{name}.disabled")).is_file();
        match onyx_game_launcher::mods::set_enabled(&mods, &name, on) {
            Ok(()) => done.push(format!("{name} {}", if on { "on" } else { "off" })),
            Err(_) if there => {
                left.insert(name, on.into());
            }
            Err(_) => {}
        }
    }
    if left.is_empty() {
        let _ = std::fs::remove_file(&file);
    } else {
        let _ = std::fs::write(&file, serde_json::Value::Object(left).to_string());
    }
    done
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn keeps_own_pixels_and_drops_bad_ones() {
        let v = clean(&serde_json::json!({
            "totem": { "style": "own", "own": { "item/totem_of_undying": { "w": 2, "h": 1, "px": "FF112233ff445566" }, "../x": { "w": 1, "h": 1, "px": "ff000000" } } },
            "pearl": { "style": "own", "own": { "item/ender_pearl": { "w": 2, "h": 2, "px": "ff000000" } } },
        }));
        assert_eq!(v["totem"]["own"]["item/totem_of_undying"]["px"], "ff112233ff445566");
        assert!(v["totem"]["own"].get("../x").is_none());
        assert!(v.get("pearl").is_none());
    }

    #[test]
    fn keeps_only_sound_choices() {
        let v = clean(&serde_json::json!({
            "crystal": { "style": "neon", "c1": "FF00aa", "c2": "00ffee", "move": true, "x": 1 },
            "../bad": { "style": "neon", "c1": "ff00aa", "c2": "00ffee" },
            "totem": { "style": "neon", "c1": "red", "c2": "00ffee" },
        }));
        assert_eq!(v, serde_json::json!({ "crystal": { "style": "neon", "c1": "ff00aa", "c2": "00ffee", "move": true } }));
    }

    #[test]
    fn picks_from_the_game_are_kept() {
        let d = tempfile::tempdir().unwrap();
        take(d.path(), &serde_json::json!({ "item.totem": "fade|112233|445566|0", "item.crystal": "neon|112233|445566|1", "sky": "x" }));
        assert_eq!(get(d.path())["crystal"]["move"], true);
        take(d.path(), &serde_json::json!({ "item.totem": "none" }));
        assert!(get(d.path())["totem"].is_null());
        assert_eq!(get(d.path())["crystal"]["style"], "neon");
    }

    #[test]
    fn premium_lasts_a_week() {
        let d = tempfile::tempdir().unwrap();
        let none = || std::iter::empty::<&Path>();
        assert!(!premium(d.path(), none()));
        note_premium(d.path(), true);
        assert!(premium(d.path(), none()));
        std::fs::write(d.path().join(SEEN), (now_ms() - WEEK_MS - 1).to_string()).unwrap();
        assert!(!premium(d.path(), none()));
        note_premium(d.path(), true);
        note_premium(d.path(), false);
        assert!(!premium(d.path(), none()));
    }

    #[test]
    fn mods_from_the_menu_are_switched() {
        let d = tempfile::tempdir().unwrap();
        let g = d.path();
        std::fs::create_dir_all(g.join("mods")).unwrap();
        std::fs::create_dir_all(g.join(crate::cosmetics::CONFIG_DIR)).unwrap();
        for n in ["a.jar", "b.jar.disabled", "obi-cosmetics.jar"] {
            std::fs::write(g.join("mods").join(n), b"x").unwrap();
        }
        let f = g.join(crate::cosmetics::CONFIG_DIR).join("mods-next.json");
        std::fs::write(&f, r#"{"a.jar":false,"b.jar":true,"obi-cosmetics.jar":false,"gone.jar":false,"../x.jar":false}"#).unwrap();
        assert_eq!(take_mod_switches(g).len(), 2);
        assert!(g.join("mods/a.jar.disabled").is_file() && g.join("mods/b.jar").is_file() && g.join("mods/obi-cosmetics.jar").is_file());
        assert!(!f.exists());
    }
}
