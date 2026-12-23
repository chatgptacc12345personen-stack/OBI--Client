//! Studio designs (swords, skies) and how they reach the game. Everything is client-side:
//! - swords: a generated resource pack "OBI-Designs" that swaps the held-item model of the vanilla
//!   sword (first/third person only; inventory icon and other players stay vanilla). Real 3D models
//!   ("onyx:mesh") are drawn by the bundled OBI Cosmetics Fabric mod (one jar per Minecraft version, see MODS),
//! - tools (knives, pickaxes, axes, shovels, mace, spears, bow): same pack, 3D models from the
//!   Studio tool kit, with the fake first-person hand inside the mesh (drawn by the mod),
//! - sky and visuals: config/obi-cosmetics/*.json, read by the same mod.
//! Names from before the rename to OBI (ONYX-Designs, onyx-cosmetics) are cleaned up.
use serde::{Deserialize, Serialize};
use std::path::{Path, PathBuf};

pub const PACK_DIR: &str = "OBI-Designs";
pub const PACK_ENTRY: &str = "file/OBI-Designs";
/// The OBI mod for each Minecraft version (scripts/build-mods.ps1). A version belongs here only after a real game test.
const MODS: &[(&str, &[u8])] = &[
    ("1.15.2", include_bytes!("../resources/mods/obi-1.15.2.jar")),
    ("1.16.1", include_bytes!("../resources/mods/obi-1.16.1.jar")),
    ("1.16.5", include_bytes!("../resources/mods/obi-1.16.5.jar")),
    ("1.17", include_bytes!("../resources/mods/obi-1.17.jar")),
    ("1.17.1", include_bytes!("../resources/mods/obi-1.17.1.jar")),
    ("1.18.1", include_bytes!("../resources/mods/obi-1.18.1.jar")),
    ("1.18.2", include_bytes!("../resources/mods/obi-1.18.2.jar")),
    ("1.19.2", include_bytes!("../resources/mods/obi-1.19.2.jar")),
    ("1.19.3", include_bytes!("../resources/mods/obi-1.19.3.jar")),
    ("1.19.4", include_bytes!("../resources/mods/obi-1.19.4.jar")),
    ("1.20.1", include_bytes!("../resources/mods/obi-1.20.1.jar")),
    ("1.20.2", include_bytes!("../resources/mods/obi-1.20.2.jar")),
    ("1.20.4", include_bytes!("../resources/mods/obi-1.20.4.jar")),
    ("1.20.6", include_bytes!("../resources/mods/obi-1.20.6.jar")),
    ("1.21.1", include_bytes!("../resources/mods/obi-1.21.1.jar")),
    ("1.21.3", include_bytes!("../resources/mods/obi-1.21.3.jar")),
    ("1.21.4", include_bytes!("../resources/mods/obi-1.21.4.jar")),
    ("1.21.5", include_bytes!("../resources/mods/obi-1.21.5.jar")),
    ("1.21.8", include_bytes!("../resources/mods/obi-1.21.8.jar")),
    ("1.21.10", include_bytes!("../resources/mods/obi-1.21.10.jar")),
    ("1.21.11", include_bytes!("../resources/mods/obi-1.21.11.jar")),
    ("26.1", include_bytes!("../resources/mods/obi-26.1.jar")),
    ("26.2", include_bytes!("../resources/mods/obi-26.2.jar")),
    ("26.3", include_bytes!("../resources/mods/obi-26.3.jar")),
    ("26.4", include_bytes!("../resources/mods/obi-26.4.jar")),
];

/// The OBI mod for this Minecraft version. Small updates (26.1.2) use the mod of their version (26.1),
/// 1.15 and 1.15.1 the one of 1.15.2, 1.18 the one of 1.18.1, 1.19 and 1.19.1 the one of 1.19.2, 1.20 the one of 1.20.1, 1.20.3 the one of 1.20.4, 1.21 the one of 1.21.1, 1.21.6 and 1.21.7 the one of 1.21.8, 1.21.9 the one of 1.21.10. Keep apps/launcher/src/obiVersions.ts the same.
pub fn mod_jar(version: &str) -> Option<&'static [u8]> {
    let version = match version {
        "1.15" | "1.15.1" => "1.15.2",
        "1.16" => "1.16.1",
        "1.16.2" | "1.16.3" | "1.16.4" => "1.16.5",
        "1.18" => "1.18.1",
        "1.19" | "1.19.1" => "1.19.2",
        "1.20" => "1.20.1",
        "1.20.3" => "1.20.4",
        "1.21" => "1.21.1",
        "1.21.6" | "1.21.7" => "1.21.8",
        "1.21.9" => "1.21.10",
        v => v,
    };
    MODS.iter().find(|(v, _)| version == *v || (v.starts_with("26.") && version.strip_prefix(v).is_some_and(|r| {
        r.strip_prefix('.').is_some_and(|n| !n.is_empty() && n.bytes().all(|b| b.is_ascii_digit()))
    }))).map(|(_, jar)| *jar)
}
const LOGO_PNG: &[u8] = include_bytes!("../icons/128x128@2x.png");

/// Saves the title picture the launcher rendered (PNG only, at most 8 MB), the player on it and, for a
/// world with a film, the part of the picture that stands in front of him (front.png).
pub fn title_save(data: &Path, png: &[u8], actor: Option<(&[u8], &serde_json::Value)>, front: Option<&[u8]>) -> Result<(), String> {
    let is_png = |b: &[u8]| b.len() <= 8 * 1024 * 1024 && b.starts_with(b"\x89PNG\r\n\x1a\n");
    if !is_png(png) || actor.is_some_and(|(a, _)| !is_png(a)) || front.is_some_and(|f| !is_png(f)) {
        return Err("Not a PNG picture".into());
    }
    write(&data.join("title.png"), png)?;
    match front {
        Some(f) if actor.is_some() => write(&data.join("front.png"), f)?,
        _ => { let _ = std::fs::remove_file(data.join("front.png")); }
    }
    match actor {
        Some((a, meta)) => {
            write(&data.join("actor.png"), a)?;
            write(&data.join("actor.json"), &serde_json::to_vec(&actor_meta(meta)).map_err(|e| e.to_string())?)
        }
        None => {
            let _ = std::fs::remove_file(data.join("actor.png"));
            let _ = std::fs::remove_file(data.join("actor.json"));
            Ok(())
        }
    }
}

/// The moving player on the title picture (sprite sheet + path), checked field by field.
/// Positions are fractions of the title picture; kind says how it moves (boat on water, swimming, walking).
fn actor_meta(m: &serde_json::Value) -> serde_json::Value {
    if m["kind"] == "scene" {
        return scene_meta(m);
    }
    let pt = |v: &serde_json::Value, lo: f64, hi: f64, d: [f64; 2]| [num(&v[0], lo, hi, d[0]), num(&v[1], lo, hi, d[1])];
    serde_json::json!({
        "frames": num(&m["frames"], 1.0, 16.0, 1.0).round(),
        "frameMs": num(&m["frameMs"], 40.0, 400.0, 120.0).round(),
        "from": pt(&m["from"], -0.6, 1.6, [1.2, 0.8]),
        "to": pt(&m["to"], 0.0, 1.0, [0.75, 0.8]),
        "size": num(&m["size"], 0.05, 0.9, 0.3),
        "enterMs": num(&m["enterMs"], 0.0, 15000.0, 5000.0).round(),
        "kind": pick(&m["kind"], &["boat", "swim", "walk"], "walk"),
        "reflect": m["reflect"].as_bool().unwrap_or(false),
        // which OBI world the picture shows (life in the background) and your accent colour (menu buttons)
        "world": pick(&m["world"], &WORLDS, ""),
        "accent": hex6(&m["accent"], "8b5cf6"),
    })
}

const WORLDS: [&str; 6] = ["Amethyst", "Dunes", "Alpine", "Golden Hour", "Ocean", "Obsidian"];

/// Your player inside the world film (ObiScene in the mod): sprite sheet cells and a timeline of steps in film
/// pixels, every field checked and clamped.
fn scene_meta(m: &serde_json::Value) -> serde_json::Value {
    let pt = |v: &serde_json::Value, d: [f64; 2]| [num(&v[0], -400.0, 1700.0, d[0]), num(&v[1], -400.0, 1100.0, d[1])];
    let steps: Vec<serde_json::Value> = m["steps"].as_array().map(|a| a.as_slice()).unwrap_or(&[]).iter().take(32).map(|s| {
        let from = pt(&s["from"], [640.0, 360.0]);
        serde_json::json!({
            "row": num(&s["row"], 0.0, 31.0, 0.0).round(),
            "frames": num(&s["frames"], 1.0, 32.0, 1.0).round(),
            "frameMs": num(&s["frameMs"], 20.0, 1000.0, 120.0).round(),
            "loop": s["loop"].as_bool().unwrap_or(false),
            "start": num(&s["start"], 0.0, 120000.0, 0.0).round(),
            "dur": num(&s["dur"], 0.0, 60000.0, 0.0).round(),
            "from": from,
            "to": if s["to"].is_array() { pt(&s["to"], from) } else { from },
            "size": [num(&s["size"][0], 8.0, 800.0, 100.0), num(&s["size"][1], 8.0, 800.0, 100.0)],
            "shadow": s["shadow"].as_bool().unwrap_or(false),
            "behind": s["behind"].as_bool().unwrap_or(false),
            "fadeIn": num(&s["fadeIn"], 0.0, 10000.0, 0.0).round(),
            "fadeOut": num(&s["fadeOut"], 0.0, 10000.0, 0.0).round(),
            "fx": pick(&s["fx"], &["teleport", "bobber", "flicker", "underwater"], ""),
            "bobber": if s["bobber"].is_array() { serde_json::json!(pt(&s["bobber"], from)) } else { serde_json::Value::Null },
        })
    }).collect();
    // rod tip per sprite cell (fractions of the cell) or null
    let tips: Vec<Vec<serde_json::Value>> = m["tips"].as_array().map(|a| a.as_slice()).unwrap_or(&[]).iter().take(32).map(|row| {
        row.as_array().map(|a| a.as_slice()).unwrap_or(&[]).iter().take(32).map(|t| {
            if t.is_array() { serde_json::json!([num(&t[0], -1.0, 2.0, 0.5), num(&t[1], -1.0, 2.0, 0.5)]) } else { serde_json::Value::Null }
        }).collect()
    }).collect();
    // where the stand-in player of the recording was, per film frame: [x, y, height, row, frame] or null
    let pts: Vec<serde_json::Value> = m["track"]["pts"].as_array().map(|a| a.as_slice()).unwrap_or(&[]).iter().take(3000).map(|p| {
        if p.is_array() {
            serde_json::json!([num(&p[0], -400.0, 1700.0, 640.0).round(), num(&p[1], -400.0, 1100.0, 360.0).round(), num(&p[2], 1.0, 900.0, 100.0).round(),
                num(&p[3], 0.0, 31.0, 0.0).round(), num(&p[4], -1.0, 31.0, -1.0).round()])
        } else {
            serde_json::Value::Null
        }
    }).collect();
    let track = if pts.is_empty() { serde_json::Value::Null } else { serde_json::json!({ "fps": num(&m["track"]["fps"], 1.0, 120.0, 30.0), "pts": pts }) };
    serde_json::json!({
        "kind": "scene",
        "track": track,
        "cell": num(&m["cell"], 32.0, 512.0, 256.0).round(),
        "view": num(&m["view"], 8.0, 200.0, 56.0),
        "anchor": num(&m["anchor"], 0.0, 1.0, 0.84),
        "film": [num(&m["film"][0], 16.0, 4096.0, 1280.0).round(), num(&m["film"][1], 16.0, 4096.0, 720.0).round()],
        "shadow": [num(&m["shadow"][0], -1.0, 1.0, 0.0), num(&m["shadow"][1], -1.0, 1.0, 0.0), num(&m["shadow"][2], 0.0, 1.0, 0.3)],
        "steps": steps,
        "tips": tips,
        "world": pick(&m["world"], &WORLDS, ""),
        "accent": hex6(&m["accent"], "8b5cf6"),
    })
}

/// File name of a world's film in the bundled films folder (make-films.mjs).
fn film_name(world: &str) -> String {
    format!("{}.obif", world.to_lowercase().replace(' ', "-"))
}

/// Puts the film of your OBI world (with your player in it) next to the title picture in the game's config,
/// or removes it: only when apply() has written the title picture (OBI menu on, the OBI mod runs) and the
/// player is a scene for that world. The film is copied only when it changed (they are 13–33 MB).
pub fn film_apply(data: &Path, game: &Path, films: Option<&Path>) -> Result<bool, String> {
    let cfg = game.join(CONFIG_DIR);
    let target = cfg.join("film.obif");
    let meta: serde_json::Value = std::fs::read(cfg.join("actor.json")).ok().and_then(|b| serde_json::from_slice(&b).ok()).unwrap_or_default();
    let world = pick(&meta["world"], &WORLDS, "");
    let src = films.filter(|_| meta["kind"] == "scene" && !world.is_empty() && cfg.join("title.png").exists()).map(|f| f.join(film_name(world)));
    let _ = data;
    match src.filter(|s| s.is_file()) {
        Some(s) => {
            let len = |p: &Path| std::fs::metadata(p).map(|m| m.len()).ok();
            if len(&s) != len(&target) || std::fs::read(&s).ok() != std::fs::read(&target).ok() {
                let b = std::fs::read(&s).map_err(|e| e.to_string())?;
                if !b.starts_with(b"OBIF") {
                    return Err("Not an OBI film".into());
                }
                write(&target, &b)?;
            }
            Ok(true)
        }
        None => {
            let _ = std::fs::remove_file(&target);
            Ok(false)
        }
    }
}

/// Puts the live scene of your OBI world (scene.json and a small copy of the world, zipped) into the game's
/// config, or removes it: only with the OBI menu (title picture written) and a known world. Your player in it
/// wears your OBI skin or your Minecraft skin.
/// The mod loads it behind the main menu unless the scene is switched off (menu.scene in the visuals).
pub fn scene_apply(game: &Path, scenes: Option<&Path>) -> Result<bool, String> {
    let cfg = game.join(CONFIG_DIR);
    let target = cfg.join("scene.zip");
    let meta: serde_json::Value = std::fs::read(cfg.join("actor.json")).ok().and_then(|b| serde_json::from_slice(&b).ok()).unwrap_or_default();
    let world = pick(&meta["world"], &WORLDS, "");
    let name = world.to_lowercase().replace(' ', "-") + ".zip";
    let src = scenes.filter(|_| !world.is_empty() && cfg.join("title.png").exists()).map(|f| f.join(&name));
    match src.filter(|s| s.is_file()) {
        Some(s) => {
            let b = std::fs::read(&s).map_err(|e| e.to_string())?;
            if !b.starts_with(&[b'P', b'K', 3, 4]) {
                return Err("Not an OBI scene".into());
            }
            if std::fs::read(&target).ok().as_deref() != Some(&b[..]) {
                write(&target, &b)?;
            }
            Ok(true)
        }
        None => {
            let _ = std::fs::remove_file(&target);
            Ok(false)
        }
    }
}

/// The OBI skin you wear: {"png": [bytes], "slim"} or None.
pub fn skin_worn(data: &Path) -> Option<serde_json::Value> {
    let g = skin_game(data)?;
    let png = std::fs::read(dir(data).join(SKIN_PNG)).ok()?;
    Some(serde_json::json!({ "png": png, "slim": g["slim"] }))
}
pub const MOD_FILE: &str = "obi-cosmetics.jar";
pub const CONFIG_DIR: &str = "config/obi-cosmetics";
// before the rename (0.0.7 and older)
const OLD_PACK_DIR: &str = "ONYX-Designs";
const OLD_PACK_ENTRY: &str = "file/ONYX-Designs";
const OLD_MOD_FILE: &str = "onyx-cosmetics.jar";
const OLD_CONFIG_DIR: &str = "config/onyx-cosmetics";
const MATERIALS: [&str; 6] = ["wood", "stone", "iron", "gold", "diamond", "netherite"];
const TIERS: [&str; 7] = ["wooden", "stone", "copper", "iron", "golden", "diamond", "netherite"];
const TOOL_KINDS: [&str; 5] = ["sword", "pickaxe", "axe", "shovel", "spear"];

/// Vanilla items a tool design may replace (1.21.11).
pub fn tool_item_ok(item: &str) -> bool {
    item == "mace" || item == "bow" || item.split_once('_').is_some_and(|(t, k)| TIERS.contains(&t) && TOOL_KINDS.contains(&k))
}

#[derive(Serialize, Deserialize, Default, Clone, Debug, PartialEq)]
pub struct Active {
    #[serde(default)]
    pub swords: std::collections::BTreeMap<String, String>,
    #[serde(default)]
    pub sky: Option<String>,
    /// vanilla item name → tool design id (wins over `swords` for the same item)
    #[serde(default)]
    pub tools: std::collections::BTreeMap<String, String>,
}

fn dir(data: &Path) -> PathBuf {
    data.join("designs")
}
fn valid_id(id: &str) -> bool {
    (1..=40).contains(&id.len()) && id.bytes().all(|b| b.is_ascii_lowercase() || b.is_ascii_digit() || b == b'-')
}

pub fn list(data: &Path) -> Result<Vec<serde_json::Value>, String> {
    let d = dir(data);
    let Ok(entries) = std::fs::read_dir(&d) else { return Ok(vec![]) };
    let mut out = vec![];
    for e in entries.flatten() {
        let p = e.path();
        let name = p.file_name().and_then(|n| n.to_str()).unwrap_or("");
        if name == "active.json" || name.starts_with("visuals.") || !name.ends_with(".json") || name.ends_with(".mesh.json") {
            continue;
        }
        if let Ok(v) = std::fs::read(&p).map_err(|e| e.to_string()).and_then(|b| serde_json::from_slice::<serde_json::Value>(&b).map_err(|e| e.to_string())) {
            out.push(v);
        }
    }
    Ok(out)
}

/// Extra files of a design: texture, glow texture and the 3D mesh for the ONYX mod.
#[derive(Default)]
pub struct Files<'a> {
    pub png: Option<&'a [u8]>,
    pub glow: Option<&'a [u8]>,
    pub mesh: Option<&'a str>,
}

const MAX_DESIGN: usize = 12 * 1024 * 1024; // imported models keep their own copy for re-editing
const MAX_PNG: usize = 2 * 1024 * 1024;
const MAX_MESH: usize = 8 * 1024 * 1024;
const MAX_TRIANGLES: usize = 40_000;
const MAX_PULLS: usize = 3;
const EXTS: [&str; 4] = ["json", "png", "glow.png", "mesh.json"];

fn png_ok(b: &[u8]) -> bool {
    b.len() <= MAX_PNG && b.starts_with(b"\x89PNG\r\n\x1a\n")
}

/// One triangle mesh (positions, normals, uvs, indices), checked; returns it and its triangle count.
fn check_part(v: &serde_json::Value) -> Result<(serde_json::Value, usize), String> {
    let nums = |k: &str| -> Result<Vec<f64>, String> {
        v[k].as_array().ok_or("Invalid model")?.iter().map(|x| x.as_f64().filter(|f| f.is_finite() && f.abs() < 64.0).ok_or_else(|| "Invalid model".to_string())).collect()
    };
    let (pos, nrm, uv) = (nums("pos")?, nums("nrm")?, nums("uv")?);
    let idx: Vec<u64> = v["idx"].as_array().ok_or("Invalid model")?.iter().map(|x| x.as_u64().ok_or("Invalid model")).collect::<Result<_, _>>()?;
    let n = pos.len() / 3;
    if n == 0 || pos.len() % 3 != 0 || nrm.len() != pos.len() || uv.len() != n * 2 || idx.len() % 3 != 0 || idx.is_empty() || idx.len() / 3 > MAX_TRIANGLES || idx.iter().any(|&i| i as usize >= n) {
        return Err("Invalid model".into());
    }
    let tris = idx.len() / 3;
    Ok((serde_json::json!({ "pos": pos, "nrm": nrm, "uv": uv, "idx": idx }), tris))
}

/// Checks a mesh from the editor and returns it in a compact, trusted form.
/// v1: one mesh (swords). v2 (tool kit): + optional `hand` (fake first-person hand), `idle`
/// motion and up to three bow `pulls`, each with its own optional hand.
pub fn check_mesh(text: &str) -> Result<Vec<u8>, String> {
    if text.len() > MAX_MESH {
        return Err("Model too large".into());
    }
    let v: serde_json::Value = serde_json::from_str(text).map_err(|_| "Invalid model")?;
    let (mut out, mut tris) = check_part(&v)?;
    out["v"] = serde_json::json!(if v["v"] == 2 { 2 } else { 1 });
    out["glow"] = serde_json::json!(v["glow"].as_bool().unwrap_or(false));
    if v["v"] == 2 {
        out["idle"] = serde_json::json!(match v["idle"].as_str() {
            Some(s @ ("breathe" | "pulse")) => s,
            _ => "none",
        });
        for key in ["hand", "handSlim"] {
            if v.get(key).is_some_and(|h| !h.is_null()) {
                let (h, t) = check_part(&v[key])?;
                tris += t;
                out[key] = h;
            }
        }
        // the arm is drawn with the player's own skin (uvs into the 64x64 skin)
        if v["handSkin"] == true && out.get("hand").is_some() {
            out["handSkin"] = serde_json::json!(true);
        }
        // pivot and axis (item space) the held model turns around for inspect/swing spins; the arm stays
        if let Some(sp) = spin_of(&v["spin"]) {
            out["spin"] = sp;
        }
        if let Some(pulls) = v.get("pulls").and_then(|p| p.as_array()) {
            if pulls.len() > MAX_PULLS {
                return Err("Invalid model".into());
            }
            let mut list = vec![];
            for p in pulls {
                let (mut m, t) = check_part(p)?;
                tris += t;
                for key in ["hand", "handSlim"] {
                    if p.get(key).is_some_and(|h| !h.is_null()) {
                        let (h, t) = check_part(&p[key])?;
                        tris += t;
                        m[key] = h;
                    }
                }
                list.push(m);
            }
            out["pulls"] = serde_json::Value::Array(list);
        }
    }
    if tris > MAX_TRIANGLES * 2 {
        return Err("Model too large".into());
    }
    serde_json::to_vec(&out).map_err(|e| e.to_string())
}

fn spin_of(v: &serde_json::Value) -> Option<serde_json::Value> {
    let vec3 = |k: &str| -> Option<Vec<f64>> {
        let a = v[k].as_array()?;
        let n: Vec<f64> = a.iter().filter_map(|x| x.as_f64()).filter(|x| x.is_finite() && x.abs() < 64.0).collect();
        (a.len() == 3 && n.len() == 3).then_some(n)
    };
    let at = vec3("at")?;
    let axis = vec3("axis")?;
    let l = (axis[0] * axis[0] + axis[1] * axis[1] + axis[2] * axis[2]).sqrt();
    if l < 1e-6 {
        return None;
    }
    Some(serde_json::json!({ "at": at, "axis": [axis[0] / l, axis[1] / l, axis[2] / l] }))
}

/// A checked v2 mesh → the files for the mod: (suffix, mesh json) — "" for the main mesh, "-p1".. for bow pulls.
fn game_meshes(checked: &[u8]) -> Result<Vec<(String, Vec<u8>)>, String> {
    let v: serde_json::Value = serde_json::from_slice(checked).map_err(|e| e.to_string())?;
    let mut main = v.clone();
    let pulls = main.as_object_mut().and_then(|o| o.remove("pulls"));
    let mut out = vec![(String::new(), serde_json::to_vec(&main).map_err(|e| e.to_string())?)];
    if let Some(serde_json::Value::Array(list)) = pulls {
        for (i, mut p) in list.into_iter().enumerate() {
            p["v"] = v["v"].clone();
            p["glow"] = v["glow"].clone();
            p["idle"] = v["idle"].clone();
            if v["handSkin"] == true {
                p["handSkin"] = serde_json::json!(true);
            }
            out.push((format!("-p{}", i + 1), serde_json::to_vec(&p).map_err(|e| e.to_string())?));
        }
    }
    Ok(out)
}

pub fn save(data: &Path, design: &serde_json::Value, files: &Files) -> Result<(), String> {
    let id = design["id"].as_str().ok_or("Design without id")?;
    let kind = design["kind"].as_str().unwrap_or("");
    // sound designs are stored for the Studio library only (no game files yet)
    if !valid_id(id) || !["sword", "sky", "tool", "sound"].contains(&kind) {
        return Err("Invalid design".into());
    }
    let bytes = serde_json::to_vec(design).map_err(|e| e.to_string())?;
    if bytes.len() > MAX_DESIGN {
        return Err("Design too large".into());
    }
    if files.png.is_some_and(|p| !png_ok(p)) || files.glow.is_some_and(|p| !png_ok(p)) {
        return Err("Invalid texture".into());
    }
    let mesh = files.mesh.map(check_mesh).transpose()?;
    let d = dir(data);
    std::fs::create_dir_all(&d).map_err(|e| e.to_string())?;
    write_atomic(&d.join(format!("{id}.json")), &bytes)?;
    // files of an older version of this design go away, so nothing stale reaches the game
    for (ext, new) in [("png", files.png.map(|b| b.to_vec())), ("glow.png", files.glow.map(|b| b.to_vec())), ("mesh.json", mesh)] {
        let p = d.join(format!("{id}.{ext}"));
        match new {
            Some(b) => write_atomic(&p, &b)?,
            None if p.exists() => std::fs::remove_file(&p).map_err(|e| e.to_string())?,
            None => {}
        }
    }
    Ok(())
}

pub fn delete(data: &Path, id: &str) -> Result<(), String> {
    if !valid_id(id) {
        return Err("Invalid design".into());
    }
    for ext in EXTS {
        let p = dir(data).join(format!("{id}.{ext}"));
        if p.exists() {
            std::fs::remove_file(p).map_err(|e| e.to_string())?;
        }
    }
    Ok(())
}

pub fn active(data: &Path) -> Active {
    std::fs::read(dir(data).join("active.json")).ok().and_then(|b| serde_json::from_slice(&b).ok()).unwrap_or_default()
}
pub fn set_active(data: &Path, a: &Active) -> Result<(), String> {
    if a.swords.iter().any(|(m, id)| !MATERIALS.contains(&m.as_str()) || !valid_id(id))
        || a.tools.iter().any(|(item, id)| !tool_item_ok(item) || !valid_id(id))
        || a.sky.as_deref().is_some_and(|s| !valid_id(s))
    {
        return Err("Invalid selection".into());
    }
    std::fs::create_dir_all(dir(data)).map_err(|e| e.to_string())?;
    write_atomic(&dir(data).join("active.json"), &serde_json::to_vec_pretty(a).map_err(|e| e.to_string())?)
}

fn write_atomic(path: &Path, bytes: &[u8]) -> Result<(), String> {
    let tmp = path.with_file_name(format!("{}.tmp", path.file_name().and_then(|n| n.to_str()).unwrap_or("x")));
    std::fs::write(&tmp, bytes).map_err(|e| e.to_string())?;
    std::fs::rename(&tmp, path).map_err(|e| e.to_string())
}

// ---------------------------------------------------------------- visual effects
// designs/visuals.settings.json (editor state), visuals.game.json (checked config for the mod),
// visuals.cape.png, visuals.glint.png.
const VIS_SETTINGS: &str = "visuals.settings.json";
const VIS_GAME: &str = "visuals.game.json";
const VIS_CAPE: &str = "visuals.cape.png";
const VIS_GLINT: &str = "visuals.glint.png";

pub fn visuals_get(data: &Path) -> serde_json::Value {
    std::fs::read(dir(data).join(VIS_SETTINGS)).ok().and_then(|b| serde_json::from_slice(&b).ok()).unwrap_or(serde_json::Value::Null)
}

fn num(v: &serde_json::Value, lo: f64, hi: f64, d: f64) -> f64 {
    v.as_f64().filter(|f| f.is_finite()).map(|f| f.clamp(lo, hi)).unwrap_or(d)
}
fn pick<'a>(v: &serde_json::Value, allowed: &[&'a str], d: &'a str) -> &'a str {
    v.as_str().and_then(|s| allowed.iter().find(|a| **a == s).copied()).unwrap_or(d)
}

/// Rebuilds the game config from known keys only, with every number clamped.
/// Own pixel crosshair: exactly n rows of n chars, only "." and "1"-"4".
fn pixel_rows(v: &serde_json::Value, n: usize) -> Option<Vec<String>> {
    let rows = v.as_array()?;
    if rows.len() != n {
        return None;
    }
    let out: Vec<String> = rows.iter().filter_map(|r| r.as_str()).filter(|r| r.len() == n && r.chars().all(|c| c == '.' || ('1'..='4').contains(&c))).map(String::from).collect();
    (out.len() == n && out.iter().any(|r| r.chars().any(|c| c != '.'))).then_some(out)
}

/// Four colors as 6-digit hex (defaults where missing).
fn palette4(v: &serde_json::Value) -> Vec<String> {
    let d = ["ffffff", "ffffff", "111111", "ff3b5c"];
    (0..4).map(|i| hex6(&v[i], d[i])).collect()
}

pub fn visuals_game(g: &serde_json::Value) -> serde_json::Value {
    let (c, o, s, k, l) = (&g["crosshair"], &g["outline"], &g["swing"], &g["cape"], &g["glint"]);
    let (j, st, i, w, cr) = (&g["jump"], &g["steps"], &g["inspect"], &g["wings"], &g["crown"]);
    // exact crosshair: sizes in real screen pixels, finer ranges
    let exact = c["exact"].as_bool().unwrap_or(false);
    let (smin, smax, gmax, tmax) = if exact { (1.0, 40.0, 30.0, 8.0) } else { (2.0, 12.0, 8.0, 3.0) };
    serde_json::json!({
        "version": 1,
        "crosshair": {
            "style": if c["style"] == "pixel" && pixel_rows(&c["pixels"], 15).is_some() { "pixel" } else { pick(&c["style"], &["vanilla", "cross", "dot", "circle", "ring", "cross_dot", "t_cross", "brackets", "none"], "vanilla") },
            "pixels": pixel_rows(&c["pixels"], 15), "palette": palette4(&c["palette"]),
            "color": hex6(&c["color"], "ffffff"), "size": num(&c["size"], smin, smax, 5.0), "gap": num(&c["gap"], 0.0, gmax, 2.0),
            "thickness": num(&c["thickness"], 1.0, tmax, 1.0), "outline": c["outline"].as_bool().unwrap_or(true), "exact": exact, "smooth": c["smooth"].as_bool().unwrap_or(false),
        },
        "outline": {
            "on": o["on"].as_bool().unwrap_or(false), "color": hex6(&o["color"], "8b5cf6"), "width": num(&o["width"], 1.0, 6.0, 3.0),
            "pulse": o["pulse"].as_bool().unwrap_or(false), "rainbow": o["rainbow"].as_bool().unwrap_or(false),
            "style": pick(&o["style"], &["solid", "gradient", "heartbeat", "flicker"], "solid"), "color2": hex6(&o["color2"], "22d3ee"),
        },
        "swing": {
            "style": pick(&s["style"], &["vanilla", "smooth", "slow", "punch"], "vanilla"), "speed": num(&s["speed"], 0.4, 2.0, 1.0),
            "scale": num(&s["scale"], 0.5, 1.5, 1.0), "x": num(&s["x"], -0.5, 0.5, 0.0), "y": num(&s["y"], -0.5, 0.5, 0.0),
            "noEquipDip": s["noEquipDip"].as_bool().unwrap_or(false),
        },
        "cape": { "on": k["on"].as_bool().unwrap_or(false) },
        "glint": { "on": l["on"].as_bool().unwrap_or(false), "speed": num(&l["speed"], 0.0, 1.0, 0.5), "strength": num(&l["strength"], 0.0, 1.0, 0.75) },
        "jump": {
            "on": j["on"].as_bool().unwrap_or(false), "color": hex6(&j["color"], "b07cf0"), "rainbow": j["rainbow"].as_bool().unwrap_or(false),
            "size": num(&j["size"], 0.5, 2.0, 1.0), "double": j["double"].as_bool().unwrap_or(false),
        },
        "steps": {
            "on": st["on"].as_bool().unwrap_or(false), "color": hex6(&st["color"], "4fe3e0"), "rainbow": st["rainbow"].as_bool().unwrap_or(false),
            "fade": num(&st["fade"], 0.5, 3.0, 1.2),
        },
        "inspect": {
            "on": i["on"].as_bool().unwrap_or(false), "style": inspect_style(&i["style"]),
            "key": pick(&i["key"], &["G", "H", "J", "K", "N", "V", "Z", "Y"], "G"), "speed": num(&i["speed"], 0.5, 2.0, 1.0),
        },
        "wings": {
            "on": w["on"].as_bool().unwrap_or(false), "style": pick(&w["style"], &["feather", "crystal"], "feather"),
            "a": hex6(&w["a"], "f2f2f2"), "b": hex6(&w["b"], "7cc6f5"), "size": num(&w["size"], 0.6, 1.4, 1.0),
        },
        "crown": {
            "on": cr["on"].as_bool().unwrap_or(false), "style": pick(&cr["style"], &["crown", "halo"], "crown"),
            "color": hex6(&cr["color"], "f2c33d"), "gem": hex6(&cr["gem"], "d23a3a"),
        },
        "back": { "on": g["back"]["on"].as_bool().unwrap_or(false) },
        "menu": { "on": g["menu"]["on"].as_bool().unwrap_or(true), "scene": g["menu"]["scene"].as_bool().unwrap_or(true) },
    })
}

pub fn visuals_save(data: &Path, settings: &serde_json::Value, game: &serde_json::Value, cape: Option<&[u8]>, glint: Option<&[u8]>) -> Result<(), String> {
    let bytes = serde_json::to_vec(settings).map_err(|e| e.to_string())?;
    if bytes.len() > 64 * 1024 || cape.is_some_and(|p| !png_ok(p)) || glint.is_some_and(|p| !png_ok(p)) {
        return Err("Invalid visuals".into());
    }
    let d = dir(data);
    std::fs::create_dir_all(&d).map_err(|e| e.to_string())?;
    write_atomic(&d.join(VIS_SETTINGS), &bytes)?;
    write_atomic(&d.join(VIS_GAME), &serde_json::to_vec_pretty(&visuals_game(game)).map_err(|e| e.to_string())?)?;
    for (name, new) in [(VIS_CAPE, cape), (VIS_GLINT, glint)] {
        let p = d.join(name);
        match new {
            Some(b) => write_atomic(&p, b)?,
            None if p.exists() => std::fs::remove_file(&p).map_err(|e| e.to_string())?,
            None => {}
        }
    }
    Ok(())
}

// ---------------------------------------------------------------- own skin (client-side only)
// designs/skin.settings.json (editor state), skin.png (64x64), skin.game.json ({"on","slim"}).
const SKIN_SETTINGS: &str = "skin.settings.json";
const SKIN_PNG: &str = "skin.png";
const SKIN_GAME: &str = "skin.game.json";

pub fn skin_get(data: &Path) -> serde_json::Value {
    std::fs::read(dir(data).join(SKIN_SETTINGS)).ok().and_then(|b| serde_json::from_slice(&b).ok()).unwrap_or(serde_json::Value::Null)
}

/// A real Minecraft skin: PNG, 64x64 (IHDR width/height).
fn skin_png_ok(b: &[u8]) -> bool {
    png_ok(b) && b.len() > 24 && &b[12..16] == b"IHDR" && b[16..20] == 64u32.to_be_bytes() && b[20..24] == 64u32.to_be_bytes()
}

/// Saves the skin editor state; `png` = Some → wear it, None → OBI skin off.
pub fn skin_save(data: &Path, settings: &serde_json::Value, png: Option<&[u8]>, slim: bool) -> Result<(), String> {
    let bytes = serde_json::to_vec(settings).map_err(|e| e.to_string())?;
    if bytes.len() > 2 * 1024 * 1024 || png.is_some_and(|p| !skin_png_ok(p)) {
        return Err("Invalid skin".into());
    }
    let d = dir(data);
    std::fs::create_dir_all(&d).map_err(|e| e.to_string())?;
    write_atomic(&d.join(SKIN_SETTINGS), &bytes)?;
    match png {
        Some(p) => {
            write_atomic(&d.join(SKIN_PNG), p)?;
            write_atomic(&d.join(SKIN_GAME), &serde_json::to_vec(&serde_json::json!({ "on": true, "slim": slim })).map_err(|e| e.to_string())?)?;
        }
        None => {
            let _ = std::fs::remove_file(d.join(SKIN_PNG));
            let _ = std::fs::remove_file(d.join(SKIN_GAME));
        }
    }
    Ok(())
}

/// {"on","slim"} when a valid skin is saved, else None.
fn skin_game(data: &Path) -> Option<serde_json::Value> {
    let g: serde_json::Value = serde_json::from_slice(&std::fs::read(dir(data).join(SKIN_GAME)).ok()?).ok()?;
    let png = std::fs::read(dir(data).join(SKIN_PNG)).ok()?;
    (g["on"] == true && skin_png_ok(&png)).then(|| serde_json::json!({ "on": true, "slim": g["slim"].as_bool().unwrap_or(false) }))
}

/// Sets `key:value` lines in options.txt (vanilla accessibility settings such as glint speed).
fn set_options(options: &Path, pairs: &[(&str, String)]) -> Result<(), String> {
    let text = std::fs::read_to_string(options).unwrap_or_default();
    let mut lines: Vec<String> = text.lines().map(str::to_string).collect();
    for (k, v) in pairs {
        let prefix = format!("{k}:");
        match lines.iter_mut().find(|l| l.starts_with(&prefix)) {
            Some(l) => *l = format!("{k}:{v}"),
            None => lines.push(format!("{k}:{v}")),
        }
    }
    write(options, (lines.join("\n") + "\n").as_bytes())
}

fn load(data: &Path, id: &str) -> Option<serde_json::Value> {
    if !valid_id(id) {
        return None;
    }
    std::fs::read(dir(data).join(format!("{id}.json"))).ok().and_then(|b| serde_json::from_slice(&b).ok())
}

fn item_name(material: &str) -> &'static str {
    match material {
        "wood" => "wooden_sword",
        "stone" => "stone_sword",
        "iron" => "iron_sword",
        "gold" => "golden_sword",
        "diamond" => "diamond_sword",
        _ => "netherite_sword",
    }
}

const COLORS: &[(&str, &str)] = &[
    ("red", "d23a3a"), ("crimson", "8e1b2c"), ("orange", "ef7d2d"), ("gold", "f2c33d"), ("yellow", "f6e04b"), ("lime", "9be04a"),
    ("green", "3fae4f"), ("emerald", "1fbf7a"), ("teal", "1f9e95"), ("cyan", "4fe3e0"), ("sky", "7cc6f5"), ("blue", "3466d9"),
    ("navy", "1f2d6b"), ("purple", "7a3fd1"), ("violet", "b07cf0"), ("pink", "f07cbf"), ("magenta", "d93cb8"), ("white", "f2f2f2"),
    ("silver", "c4c8cf"), ("gray", "7d8087"), ("black", "1c1b1f"), ("brown", "6e4a2a"), ("bronze", "b07a3a"), ("copper", "d0794f"),
];
fn rgb(name: &serde_json::Value, fallback: &str) -> String {
    let n = name.as_str().unwrap_or("");
    COLORS.iter().find(|(k, _)| *k == n).map(|(_, v)| *v).unwrap_or(fallback).to_string()
}

/// Six hex digits, or the fallback.
fn hex6(v: &serde_json::Value, fallback: &str) -> String {
    match v.as_str() {
        Some(s) if s.len() == 6 && s.bytes().all(|b| b.is_ascii_hexdigit()) => s.to_ascii_lowercase(),
        _ => fallback.to_string(),
    }
}
fn unit(v: &serde_json::Value, fallback: f64) -> f64 {
    v.as_f64().filter(|f| f.is_finite()).unwrap_or(fallback).clamp(0.0, 1.0)
}

/// Photo sky for the mod: exactly PHOTO_W × PHOTO_H RGB pixels as base64 (skyMath.ts / SkyMath.java), else null.
const PHOTO_W: u64 = 256;
const PHOTO_H: u64 = 96;
fn sky_photo(p: &serde_json::Value) -> serde_json::Value {
    let len = ((PHOTO_W * PHOTO_H * 3).div_ceil(3) * 4) as usize;
    let ok = p["w"].as_u64() == Some(PHOTO_W)
        && p["h"].as_u64() == Some(PHOTO_H)
        && p["rgb"].as_str().is_some_and(|s| s.len() == len && s.bytes().all(|b| b.is_ascii_alphanumeric() || b == b'+' || b == b'/' || b == b'='));
    if ok {
        serde_json::json!({ "w": PHOTO_W, "h": PHOTO_H, "rgb": p["rgb"] })
    } else {
        serde_json::Value::Null
    }
}

/// A figure cut out of a picture, standing in the sky (skyMath.ts figureMesh): RGBA pixels as base64, else null.
fn sky_figure(p: &serde_json::Value) -> serde_json::Value {
    let (Some(w), Some(h), Some(px)) = (p["w"].as_u64(), p["h"].as_u64(), p["rgba"].as_str()) else { return serde_json::Value::Null };
    let side = 4..=200u64;
    if !side.contains(&w) || !side.contains(&h) || px.len() as u64 != (w * h * 4).div_ceil(3) * 4 || !px.bytes().all(|b| b.is_ascii_alphanumeric() || b == b'+' || b == b'/' || b == b'=') {
        return serde_json::Value::Null;
    }
    let size = p["size"].as_f64().filter(|f| f.is_finite()).unwrap_or(60.0).clamp(20.0, 80.0);
    serde_json::json!({ "w": w, "h": h, "rgba": px, "size": size, "copies": p["copies"].as_u64().unwrap_or(1).clamp(1, 4) })
}

/// AI-placed sky objects (skyMath.ts objectsMesh): at most 6, known types, clamped numbers.
const SKY_OBJECTS: [&str; 4] = ["black_hole", "galaxy", "comet", "star"];
fn sky_objects(v: &serde_json::Value) -> serde_json::Value {
    let num = |o: &serde_json::Value, k: &str, d: f64, lo: f64, hi: f64| o[k].as_f64().filter(|f| f.is_finite()).unwrap_or(d).clamp(lo, hi);
    let list: Vec<serde_json::Value> = v
        .as_array()
        .map(|a| a.as_slice())
        .unwrap_or(&[])
        .iter()
        .filter(|o| o["type"].as_str().is_some_and(|t| SKY_OBJECTS.contains(&t)))
        .take(6)
        .map(|o| {
            serde_json::json!({
                "type": o["type"], "az": num(o, "az", 0.0, -720.0, 720.0).rem_euclid(360.0), "el": num(o, "el", 30.0, 3.0, 88.0),
                "size": num(o, "size", 10.0, 1.0, 35.0), "tilt": num(o, "tilt", 0.0, -360.0, 360.0),
                "color": hex6(&o["color"], "ffb366"), "color2": hex6(&o["color2"], "ffffff"),
            })
        })
        .collect();
    serde_json::Value::Array(list)
}

/// Moving patterns over the gradient (skyPattern.ts PATTERNS, SkyConfig.PATTERNS in the mod): at most 2, clamped numbers.
const SKY_PATTERNS: [&str; 18] = [
    "web", "strands", "cells", "hex", "grid", "silk", "lightning", "vortex", "smoke", "rain", "bokeh", "crystal", "ripples", "mandala", "circuit", "embers",
    "beams", "warp",
];
fn sky_layers(v: &serde_json::Value) -> serde_json::Value {
    let num = |o: &serde_json::Value, k: &str, lo: f64, hi: f64| o[k].as_f64().filter(|f| f.is_finite()).unwrap_or(1.0).clamp(lo, hi);
    let list: Vec<serde_json::Value> = v
        .as_array()
        .map(|a| a.as_slice())
        .unwrap_or(&[])
        .iter()
        .filter(|o| o["type"].as_str().is_some_and(|t| SKY_PATTERNS.contains(&t)))
        .take(2)
        .map(|o| {
            serde_json::json!({
                "type": o["type"], "color": hex6(&o["color"], "2f6bff"), "color2": hex6(&o["color2"], "ffffff"),
                "scale": num(o, "scale", 0.4, 3.0), "speed": num(o, "speed", 0.0, 3.0), "strength": num(o, "strength", 0.15, 1.5),
            })
        })
        .collect();
    serde_json::Value::Array(list)
}

/// sky.json for the mod. New designs carry the finished colors (`mc.sky`), old ones only color names.
fn sky_json(d: &serde_json::Value) -> serde_json::Value {
    let g = &d["mc"]["sky"];
    if g.is_object() {
        let zenith = hex6(&g["zenith"], "3466d9");
        return serde_json::json!({
            "version": 2,
            "zenith": zenith, "top": zenith, "mid": hex6(&g["mid"], "5a8fe6"), "horizon": hex6(&g["horizon"], "a9d4f5"), "fog": hex6(&g["fog"], "c2def5"),
            "dark": g["dark"].as_bool().unwrap_or(false),
            "aurora": unit(&g["aurora"], 0.0), "auroraA": hex6(&g["auroraA"], "1fbf7a"), "auroraB": hex6(&g["auroraB"], "1f9e95"),
            "auroraAcross": g["auroraAcross"].as_bool().unwrap_or(false),
            "stars": unit(&g["stars"], 0.5), "milkyway": g["milkyway"].as_bool().unwrap_or(false),
            "sun": g["sun"].as_bool().unwrap_or(true), "moon": g["moon"].as_bool().unwrap_or(true), "clouds": g["clouds"].as_bool().unwrap_or(true),
            "planets": g["planets"].as_bool().unwrap_or(false),
            "nebula": g["nebula"].as_bool().unwrap_or(false),
            "meteors": unit(&g["meteors"], 0.5),
            "photo": sky_photo(&g["photo"]),
            "objects": sky_objects(&g["objects"]),
            "figure": sky_figure(&g["figure"]),
            "layers": sky_layers(&g["layers"]),
        });
    }
    let s = &d["spec"];
    serde_json::json!({
        "version": 1,
        "top": rgb(&s["top"], "3466d9"), "horizon": rgb(&s["horizon"], "7cc6f5"), "fog": rgb(&s["fog"], "7cc6f5"),
        "aurora": match s["aurora"].as_str() { Some("strong") => 1.0, Some("soft") => 0.55, _ => 0.0 },
        "auroraA": rgb(&s["auroraColors"][0], "1fbf7a"), "auroraB": rgb(&s["auroraColors"][1], "1f9e95"),
        "stars": match s["stars"].as_str() { Some("many") => 1.0, Some("none") => 0.0, _ => 0.5 },
        "sun": s["sun"].as_bool().unwrap_or(true), "moon": s["moon"].as_bool().unwrap_or(true), "clouds": s["clouds"].as_bool().unwrap_or(true),
    })
}

fn write(path: &Path, bytes: &[u8]) -> Result<(), String> {
    if let Some(p) = path.parent() {
        std::fs::create_dir_all(p).map_err(|e| e.to_string())?;
    }
    std::fs::write(path, bytes).map_err(|e| e.to_string())
}

/// Writes the selected designs into a profile's game directory right before Minecraft starts.
/// `jar`: the OBI mod for this version when the profile can run it (Fabric and a version in MODS).
/// True when the game folder has no mod jars besides OBI's own (vanilla profiles may then start with Fabric).
pub fn only_obi_mods(game: &Path) -> bool {
    let Ok(dir) = std::fs::read_dir(game.join("mods")) else { return true };
    dir.flatten().all(|e| {
        let n = e.file_name().to_string_lossy().to_lowercase();
        !n.ends_with(".jar") || n == "obi-cosmetics.jar"
    })
}

/// Chat session the launcher hands to the game menu (server "" = OBI Lobby).
#[derive(serde::Deserialize, Debug, Clone)]
pub struct ChatSession {
    pub server: String,
    pub token: String,
    /// shown in the CHAT box of the game menu
    #[serde(default)]
    pub name: String,
}

/// Hands the launcher's surface (Designs, Interface) and accent colour to the mod: the lobby, the escape menu and
/// the OBI menu in-game look the same as the launcher (config/obi-cosmetics/style.json).
pub fn style_save(game: &Path, mod_ok: bool, ui: &str, accent: &str) -> Result<(), String> {
    let file = game.join(CONFIG_DIR).join("style.json");
    if !mod_ok {
        let _ = std::fs::remove_file(&file);
        return Ok(());
    }
    let v = serde_json::json!({ "ui": ui, "accent": hex6(&serde_json::json!(accent.trim_start_matches('#')), "8b5cf6") });
    write(&file, &serde_json::to_vec(&v).map_err(|e| e.to_string())?)
}

/// Writes config/obi-cosmetics/chat.json ({server, token?}) for the chat in the OBI main menu. Without a
/// valid session the menu can only read. Only our own lobby or the server saved in the settings.
pub fn chat_save(game: &Path, mod_ok: bool, chat: Option<&ChatSession>, more: &[ChatSession]) -> Result<(), String> {
    let file = game.join(CONFIG_DIR).join("chat.json");
    if !mod_ok {
        let _ = std::fs::remove_file(&file);
        return Ok(());
    }
    let server = chat.map(|c| c.server.as_str()).unwrap_or("");
    let server = if server.is_empty() { crate::community::LOBBY } else { server };
    if !crate::community::valid_server_url(server) {
        let _ = std::fs::remove_file(&file);
        return Ok(());
    }
    let token = chat
        .map(|c| c.token.as_str())
        .filter(|t| (16..=128).contains(&t.len()) && t.bytes().all(|b| b.is_ascii_alphanumeric() || b == b'-' || b == b'_'));
    let mut v = match token {
        Some(t) => serde_json::json!({ "server": server, "token": t }),
        None => serde_json::json!({ "server": server }),
    };
    // every chat you are in (the general chat first), for the CHAT box; only OBI's own lobby and rooms
    let mut chats = vec![];
    let first_name = chat.map(|c| c.name.as_str()).filter(|n| !n.is_empty()).unwrap_or("Allgemein");
    chats.push(serde_json::json!({ "name": clean_name(first_name), "server": server, "token": v.get("token") }));
    for c in more.iter().take(12) {
        let room = c.server.strip_prefix(crate::community::LOBBY).and_then(|r| r.strip_prefix("/r/"));
        if !room.is_some_and(|r| (4..=24).contains(&r.len()) && r.bytes().all(|b| b.is_ascii_lowercase() || b.is_ascii_digit())) || c.server == server {
            continue;
        }
        let tok = Some(c.token.as_str()).filter(|t| (16..=128).contains(&t.len()) && t.bytes().all(|b| b.is_ascii_alphanumeric() || b == b'-' || b == b'_'));
        chats.push(serde_json::json!({ "name": clean_name(&c.name), "server": c.server, "token": tok }));
    }
    v["chats"] = serde_json::Value::Array(chats);
    write(&file, &serde_json::to_vec(&v).map_err(|e| e.to_string())?)
}

fn clean_name(n: &str) -> String {
    let s: String = n.chars().filter(|c| !c.is_control()).take(24).collect();
    if s.trim().is_empty() { "Chat".into() } else { s }
}

/// A sky picked in the OBI main menu in-game (config/obi-cosmetics/choice.json) becomes the active
/// sky here, so the next start keeps it. The file is removed once read.
pub fn take_game_choice(data: &Path, game: &Path) {
    let file = game.join(CONFIG_DIR).join("choice.json");
    let Ok(bytes) = std::fs::read(&file) else { return };
    let _ = std::fs::remove_file(&file);
    let Ok(v) = serde_json::from_slice::<serde_json::Value>(&bytes) else { return };
    crate::items::take(data, &v);
    // friends switched on or off in the game
    if let Some(f) = v["friends"].as_str() {
        let _ = crate::social::choose(data, f == "on");
    }
    let mut a = active(data);
    match v["sky"].as_str() {
        Some("none") => a.sky = None,
        Some(id) if valid_id(id) && load(data, id).is_some_and(|d| d["kind"] == "sky") => a.sky = Some(id.to_string()),
        _ => {}
    }
    // designs picked in the menu (DESIGN box): one per tool type, on every tier of that tool
    for slot in SLOTS {
        let key = format!("design.{slot}");
        let w = v[key.as_str()].as_str().or(if slot == "blade" { v["weapon"].as_str() } else { None });
        if let Some(w) = w {
            set_slot(data, &mut a, slot, w);
        }
    }
    let _ = set_active(data, &a);
}

/// Tool types of the DESIGN box in the OBI main menu (same as the Studio's slots).
const SLOTS: [&str; 7] = ["blade", "pickaxe", "axe", "shovel", "mace", "spear", "bow"];
const MODEL_SLOTS: [(&str, &str); 20] = [
    ("classic", "pickaxe"), ("warpick", "pickaxe"), ("crystal", "pickaxe"), ("bearded", "axe"), ("double", "axe"), ("tomahawk", "axe"),
    ("spade", "shovel"), ("trench", "shovel"), ("flanged", "mace"), ("morningstar", "mace"), ("hammer", "mace"), ("leaf", "spear"),
    ("winged", "spear"), ("trident", "spear"), ("recurve", "bow"), ("longbow", "bow"), ("compound", "bow"), ("katana", "blade"), ("knife", "blade"), ("machete", "blade"),
];

/// Tool type of a 3D design for the DESIGN box, None for skies, capes and the like.
fn design_slot(d: &serde_json::Value) -> Option<&'static str> {
    if is_blade(d) {
        return Some("blade");
    }
    if d["kind"] != "tool" {
        return None;
    }
    let by_slot = d["spec"]["slot"].as_str().and_then(|s| SLOTS.iter().copied().find(|x| *x == s));
    by_slot.or_else(|| d["spec"]["model"].as_str().and_then(|m| MODEL_SLOTS.iter().find(|(mm, _)| *mm == m).map(|(_, s)| *s)))
}

/// Vanilla items a tool type covers (old Studio swords exist for six materials only: no copper).
fn slot_items(slot: &str, old_sword: bool) -> Vec<String> {
    match slot {
        "mace" | "bow" => vec![slot.to_string()],
        "blade" => TIERS.iter().filter(|t| !(old_sword && **t == "copper")).map(|t| format!("{t}_sword")).collect(),
        k => TIERS.iter().map(|t| format!("{t}_{k}")).collect(),
    }
}

/// Puts design `w` (or "none") on every item of one tool type.
fn set_slot(data: &Path, a: &mut Active, slot: &str, w: &str) {
    let d = if w == "none" { None } else { load(data, w).filter(|d| valid_id(w) && design_slot(d) == Some(slot)) };
    if w != "none" && d.is_none() {
        return;
    }
    let items = slot_items(slot, false);
    a.tools.retain(|item, _| !items.contains(item));
    if slot == "blade" {
        a.swords.clear();
    }
    match d.as_ref().map(|d| d["kind"].as_str().unwrap_or("")) {
        Some("sword") => {
            for m in MATERIALS {
                a.swords.insert(m.to_string(), w.to_string());
            }
        }
        Some(_) => {
            for i in items {
                a.tools.insert(i, w.to_string());
            }
        }
        None => {}
    }
}

/// A 3D design that can be held as a sword: Studio swords with a mesh, and blade models of the tool kit.
fn is_blade(d: &serde_json::Value) -> bool {
    const BLADES: [&str; 7] = ["sword", "katana", "machete", "knife", "dagger", "karambit", "butterfly"];
    match d["kind"].as_str() {
        Some("sword") => true,
        Some("tool") => d["spec"]["model"].as_str().is_some_and(|m| BLADES.contains(&m)),
        _ => false,
    }
}

/// Every 3D design for the DESIGN box in the OBI main menu, with its files copied into the pack and the
/// ready item definitions, so a pick shows at once:
/// {"current": {slot: id}, "items": [{id, name, kind, slot, defs: {item: definition}}]}.
fn design_library(data: &Path, a: &Active, pack: &Path) -> Result<serde_json::Value, String> {
    let mut items: Vec<serde_json::Value> = vec![];
    for d in list(data).unwrap_or_default() {
        let Some(id) = d["id"].as_str().filter(|id| valid_id(id)) else { continue };
        let Some(slot) = design_slot(&d) else { continue };
        let png = dir(data).join(format!("{id}.png"));
        let mesh = dir(data).join(format!("{id}.mesh.json"));
        if !png.is_file() || !mesh.is_file() {
            continue;
        }
        let Ok(m) = std::fs::read(&mesh).map_err(|e| e.to_string()).and_then(|m| String::from_utf8(m).map_err(|e| e.to_string())).and_then(|m| check_mesh(&m)) else { continue };
        let meshes = if d["kind"] == "tool" { game_meshes(&m)? } else { vec![(String::new(), m)] };
        let has_pulls = meshes.iter().any(|(s, _)| s == "-p1");
        for (suffix, bytes) in &meshes {
            write(&pack.join(format!("assets/onyx/meshes/{id}{suffix}.json")), bytes)?;
        }
        let tex = pack.join("assets/onyx/textures/item/mesh");
        write(&tex.join(format!("{id}.png")), &std::fs::read(&png).map_err(|e| e.to_string())?)?;
        let glow = dir(data).join(format!("{id}.glow.png"));
        if glow.is_file() {
            write(&tex.join(format!("{id}_glow.png")), &std::fs::read(&glow).map_err(|e| e.to_string())?)?;
        }
        // the same model as an item look of its own (onyx:d_<id>): the menu previews designs you have not chosen
        let base = match slot { "mace" | "bow" => slot.to_string(), "blade" => "diamond_sword".into(), k => format!("diamond_{k}") };
        let look = serde_json::json!({ "model": { "type": "minecraft:special", "base": format!("minecraft:item/{base}"), "model": { "type": "onyx:mesh", "id": id } } });
        write(&pack.join(format!("assets/onyx/items/d_{id}.json")), &serde_json::to_vec(&look).map_err(|e| e.to_string())?)?;
        let name: String = d["name"].as_str().unwrap_or("Design").chars().filter(|c| !c.is_control()).take(40).collect();
        let defs: serde_json::Map<String, serde_json::Value> =
            slot_items(slot, d["kind"] == "sword").into_iter().map(|i| { let v = tool_item_def(&i, id, has_pulls); (i, v) }).collect();
        items.push(serde_json::json!({ "id": id, "name": name, "kind": d["kind"], "slot": slot, "defs": defs }));
    }
    items.sort_by(|x, y| x["name"].as_str().cmp(&y["name"].as_str()));
    items.truncate(80);
    let mut current = serde_json::Map::new();
    for slot in SLOTS {
        let rep = if slot == "mace" || slot == "bow" { slot.to_string() } else { format!("diamond_{}", if slot == "blade" { "sword" } else { slot }) };
        let cur = a.tools.get(&rep).or(if slot == "blade" { a.swords.get("diamond") } else { None });
        if let Some(c) = cur.filter(|c| items.iter().any(|i| i["id"] == c.as_str() && i["slot"] == slot)) {
            current.insert(slot.to_string(), serde_json::json!(c));
        }
    }
    Ok(serde_json::json!({ "current": current, "items": items }))
}

/// All saved skies for the in-game picker: [{id, name, sky}] (sky = the checked config the mod reads).
fn sky_library(data: &Path) -> serde_json::Value {
    let mut out: Vec<serde_json::Value> = list(data)
        .unwrap_or_default()
        .into_iter()
        .filter(|d| d["kind"] == "sky" && d["id"].as_str().is_some_and(valid_id))
        .map(|d| {
            let name: String = d["name"].as_str().unwrap_or("Himmel").chars().filter(|c| !c.is_control()).take(40).collect();
            serde_json::json!({ "id": d["id"], "name": name, "sky": sky_json(&d) })
        })
        .collect();
    out.sort_by(|x, y| x["name"].as_str().cmp(&y["name"].as_str()));
    out.truncate(60);
    serde_json::Value::Array(out)
}

/// Before 1.21 a resource pack must carry exactly the number of its Minecraft version, otherwise the game
/// takes it off the list when it starts. Keep packFormat in mods/obi-old/build.gradle the same.
fn pack_format(version: &str) -> Option<u32> {
    Some(match version {
        "1.15.2" | "1.16.1" => 5,
        "1.16.5" => 6,
        "1.17" | "1.17.1" => 7,
        "1.18.1" | "1.18.2" => 8,
        "1.19.2" => 9,
        "1.19.3" => 12,
        "1.19.4" => 13,
        "1.20.1" => 15,
        "1.20.2" => 18,
        "1.20.4" => 22,
        "1.20.6" => 32,
        _ => return None,
    })
}

/// pack.mcmeta for the version this mod jar belongs to: every version takes the pack without "made for another version".
fn pack_meta(jar: Option<&[u8]>) -> serde_json::Value {
    let version = jar.and_then(|j| MODS.iter().find(|(_, m)| *m == j)).map(|(v, _)| *v);
    match version.and_then(pack_format) {
        Some(n) => serde_json::json!({ "pack": { "description": "OBI Client designs (generated)", "pack_format": n } }),
        // old and new way to name the format
        None => serde_json::json!({ "pack": { "description": "OBI Client designs (generated)", "pack_format": 34, "supported_formats": [34, 999], "min_format": 34, "max_format": 999 } }),
    }
}

pub fn apply(data: &Path, game: &Path, jar: Option<&[u8]>) -> Result<Vec<String>, String> {
    let mod_ok = jar.is_some();
    take_game_choice(data, game);
    let a = active(data);
    let mut notes: Vec<String> = vec![];
    let mut need_mod = false;
    // ---- swords → resource pack (+ the mod for real 3D models)
    let old_pack = game.join("resourcepacks").join(OLD_PACK_DIR);
    if old_pack.exists() {
        let _ = std::fs::remove_dir_all(&old_pack);
    }
    let _ = std::fs::remove_file(game.join("mods").join(OLD_MOD_FILE));
    let _ = std::fs::remove_dir_all(game.join(OLD_CONFIG_DIR));
    let pack = game.join("resourcepacks").join(PACK_DIR);
    if pack.exists() {
        std::fs::remove_dir_all(&pack).map_err(|e| e.to_string())?;
    }
    let mut any_sword = false;
    for (material, id) in &a.swords {
        let Some(d) = load(data, id) else { continue };
        if d["kind"] != "sword" {
            continue;
        }
        let item = item_name(material);
        if a.tools.contains_key(item) {
            continue; // a tool design for the same item wins
        }
        let png = dir(data).join(format!("{id}.png"));
        let glow = dir(data).join(format!("{id}.glow.png"));
        let mesh = dir(data).join(format!("{id}.mesh.json"));
        let hand = serde_json::json!(["firstperson_righthand", "firstperson_lefthand", "thirdperson_righthand", "thirdperson_lefthand"]);
        let vanilla = serde_json::json!({ "type": "minecraft:model", "model": format!("minecraft:item/{item}") });
        let held = if mesh.is_file() && png.is_file() {
            if !mod_ok {
                notes.push("swords-need-fabric".into());
                continue;
            }
            // Real 3D model, drawn by the OBI Cosmetics mod ("onyx:mesh" special model).
            let m = std::fs::read(&mesh).map_err(|e| e.to_string())?;
            let m = check_mesh(std::str::from_utf8(&m).map_err(|e| e.to_string())?)?;
            write(&pack.join(format!("assets/onyx/meshes/{id}.json")), &m)?;
            let tex = pack.join("assets/onyx/textures/item/mesh");
            write(&tex.join(format!("{id}.png")), &std::fs::read(&png).map_err(|e| e.to_string())?)?;
            if glow.is_file() {
                write(&tex.join(format!("{id}_glow.png")), &std::fs::read(&glow).map_err(|e| e.to_string())?)?;
            }
            need_mod = true;
            serde_json::json!({ "type": "minecraft:special", "base": format!("minecraft:item/{item}"), "model": { "type": "onyx:mesh", "id": id } })
        } else if d["mc"]["model"].is_object() && png.is_file() {
            // Older block-style design: plain resource pack model, works without mods.
            let mut model = d["mc"]["model"].clone();
            model["textures"] = serde_json::json!({ "p": format!("onyx:item/{id}"), "particle": format!("onyx:item/{id}") });
            write(&pack.join(format!("assets/onyx/models/item/{id}.json")), &serde_json::to_vec(&model).map_err(|e| e.to_string())?)?;
            write(&pack.join(format!("assets/onyx/textures/item/{id}.png")), &std::fs::read(&png).map_err(|e| e.to_string())?)?;
            serde_json::json!({ "type": "minecraft:model", "model": format!("onyx:item/{id}") })
        } else {
            continue;
        };
        // Only the held item changes: inventory, ground and item frames keep the vanilla sword.
        let def = serde_json::json!({
            "model": { "type": "minecraft:select", "property": "minecraft:display_context", "cases": [{ "when": hand, "model": held }], "fallback": vanilla }
        });
        write(&pack.join(format!("assets/minecraft/items/{item}.json")), &serde_json::to_vec_pretty(&def).map_err(|e| e.to_string())?)?;
        any_sword = true;
    }
    if any_sword {
        notes.insert(0, "swords".into());
    }
    // ---- tool kit designs → special models (always 3D, so always the mod)
    let mut any_tool = false;
    // item → own first-person swing of the tool kit model (only drawn by the mod, purely visual)
    let mut tool_swing = serde_json::Map::new();
    let mut tool_inspect = serde_json::Map::new();
    for (item, id) in &a.tools {
        let Some(d) = load(data, id) else { continue };
        if d["kind"] != "tool" || !tool_item_ok(item) {
            continue;
        }
        let png = dir(data).join(format!("{id}.png"));
        let glow = dir(data).join(format!("{id}.glow.png"));
        let mesh = dir(data).join(format!("{id}.mesh.json"));
        if !mesh.is_file() || !png.is_file() {
            continue;
        }
        if !mod_ok {
            if !notes.iter().any(|n| n == "tools-need-fabric") {
                notes.push("tools-need-fabric".into());
            }
            continue;
        }
        let m = std::fs::read(&mesh).map_err(|e| e.to_string())?;
        let m = check_mesh(std::str::from_utf8(&m).map_err(|e| e.to_string())?)?;
        let meshes = game_meshes(&m)?;
        for (suffix, bytes) in &meshes {
            write(&pack.join(format!("assets/onyx/meshes/{id}{suffix}.json")), bytes)?;
        }
        let tex = pack.join("assets/onyx/textures/item/mesh");
        write(&tex.join(format!("{id}.png")), &std::fs::read(&png).map_err(|e| e.to_string())?)?;
        if glow.is_file() {
            write(&tex.join(format!("{id}_glow.png")), &std::fs::read(&glow).map_err(|e| e.to_string())?)?;
        }
        let def = tool_item_def(item, id, meshes.len() > 1);
        write(&pack.join(format!("assets/minecraft/items/{item}.json")), &serde_json::to_vec_pretty(&def).map_err(|e| e.to_string())?)?;
        need_mod = true;
        any_tool = true;
        if let Some(style) = tool_swing_of(&d["spec"]) {
            tool_swing.insert(item.clone(), serde_json::json!(style));
        }
        tool_inspect.insert(item.clone(), serde_json::json!(tool_inspect_of(&d["spec"])));
    }
    if any_tool {
        notes.push("tools".into());
    }
    // ---- every 3D design for the DESIGN box in the OBI main menu
    let _ = std::fs::remove_file(game.join(CONFIG_DIR).join("library").join("weapons.json")); // before 0.0.23
    let weapons_file = game.join(CONFIG_DIR).join("library").join("designs.json");
    let mut any_weapon = false;
    if mod_ok {
        let lib = design_library(data, &a, &pack)?;
        if lib["items"].as_array().is_some_and(|l| !l.is_empty()) {
            write(&weapons_file, &serde_json::to_vec(&lib).map_err(|e| e.to_string())?)?;
            any_weapon = true;
            need_mod = true;
        } else {
            let _ = std::fs::remove_file(&weapons_file);
        }
    } else {
        let _ = std::fs::remove_file(&weapons_file);
    }
    // ---- visual effects: textures in the pack, config for the mod, glint options in options.txt
    let mut vis = std::fs::read(dir(data).join(VIS_GAME)).ok().and_then(|b| serde_json::from_slice::<serde_json::Value>(&b).ok()).map(|g| visuals_game(&g))
        // no saved effects yet: still the defaults (the OBI menu look is on by default)
        .or_else(|| Some(visuals_game(&serde_json::json!({}))));
    let mut any_texture = false;
    let mut vis_for_mod = false;
    // own skin: texture in the pack, {"on","slim"} in visuals.json for the mod
    if let Some(sk) = skin_game(data) {
        write(&pack.join("assets/obi/textures/entity/skin.png"), &std::fs::read(dir(data).join(SKIN_PNG)).map_err(|e| e.to_string())?)?;
        any_texture = true;
        vis.get_or_insert_with(|| visuals_game(&serde_json::json!({})))["skin"] = sk;
    }
    if !tool_swing.is_empty() {
        vis.get_or_insert_with(|| visuals_game(&serde_json::json!({})))["toolSwing"] = serde_json::Value::Object(tool_swing);
    }
    if !tool_inspect.is_empty() {
        vis.get_or_insert_with(|| visuals_game(&serde_json::json!({})))["toolInspect"] = serde_json::Value::Object(tool_inspect);
    }
    if let Some(v) = &vis {
        let cape = dir(data).join(VIS_CAPE);
        if v["cape"]["on"] == true && cape.is_file() {
            write(&pack.join("assets/obi/textures/entity/cape.png"), &std::fs::read(&cape).map_err(|e| e.to_string())?)?;
            any_texture = true;
        }
        let glint = dir(data).join(VIS_GLINT);
        if v["glint"]["on"] == true && glint.is_file() {
            let b = std::fs::read(&glint).map_err(|e| e.to_string())?;
            write(&pack.join("assets/minecraft/textures/misc/enchanted_glint_item.png"), &b)?;
            write(&pack.join("assets/minecraft/textures/misc/enchanted_glint_armor.png"), &b)?;
            set_options(&game.join("options.txt"), &[("glintSpeed", format!("{}", v["glint"]["speed"])), ("glintStrength", format!("{}", v["glint"]["strength"]))])?;
            any_texture = true;
            notes.push("glint".into());
        }
        vis_for_mod = v["crosshair"]["style"] != "vanilla" || v["outline"]["on"] == true || v["swing"]["style"] != "vanilla" || v["swing"]["noEquipDip"] == true || v["cape"]["on"] == true || v["skin"]["on"] == true
            || v["toolSwing"].as_object().is_some_and(|o| !o.is_empty())
            || v["toolInspect"].as_object().is_some_and(|o| o.values().any(|s| s != "none"))
            || ["jump", "steps", "inspect", "wings", "crown", "back"].iter().any(|k| v[*k]["on"] == true);
        if v["skin"]["on"] == true {
            notes.push(if mod_ok { "skin" } else { "skin-needs-fabric" }.into());
        }
    }
    // ---- item designs: the mod paints their textures into the same pack when the game starts
    let items = crate::items::get(data);
    let any_item = mod_ok && items.as_object().is_some_and(|o| !o.is_empty());
    let items_file = game.join(CONFIG_DIR).join("items.json");
    if mod_ok {
        // "premium": item designs are for everybody since December 2026, but OBI mods up to 1.0.5 still look for it
        let v = serde_json::json!({ "version": 1, "items": items, "premium": true });
        write(&items_file, &serde_json::to_vec(&v).map_err(|e| e.to_string())?)?;
    } else {
        let _ = std::fs::remove_file(&items_file);
    }
    if any_item {
        need_mod = true;
        notes.push("items".into());
    }
    let any_pack = any_sword || any_tool || any_texture || any_weapon || any_item;
    if any_pack {
        write(&pack.join("pack.mcmeta"), &serde_json::to_vec_pretty(&pack_meta(jar)).map_err(|e| e.to_string())?)?;
    }
    set_pack_enabled(&game.join("options.txt"), any_pack)?;

    // ---- sky → mod config
    let cfg = game.join(CONFIG_DIR);
    let sky_file = cfg.join("sky.json");
    let sky = a.sky.as_deref().and_then(|id| load(data, id)).filter(|d| d["kind"] == "sky");
    match (sky, mod_ok) {
        (Some(d), true) => {
            write(&sky_file, &serde_json::to_vec_pretty(&sky_json(&d)).map_err(|e| e.to_string())?)?;
            need_mod = true;
            notes.push("sky".into());
        }
        (sky, _) => {
            if sky_file.exists() {
                let _ = std::fs::remove_file(&sky_file);
            }
            if sky.is_some() {
                notes.push("sky-needs-fabric".into());
            }
        }
    }
    // every saved sky, so the OBI main menu in-game can switch between them
    let lib_file = cfg.join("library").join("skies.json");
    if mod_ok {
        let lib = sky_library(data);
        if lib.as_array().is_some_and(|l| !l.is_empty()) {
            write(&lib_file, &serde_json::to_vec(&lib).map_err(|e| e.to_string())?)?;
        } else {
            let _ = std::fs::remove_file(&lib_file);
        }
    }
    let vis_file = cfg.join("visuals.json");
    // the OBI menu look alone also needs the mod (on by default), but is no "visuals" note of its own
    let menu_on = vis.as_ref().is_some_and(|v| v["menu"]["on"] == true);
    match (&vis, (vis_for_mod || menu_on) && mod_ok) {
        (Some(v), true) => {
            write(&vis_file, &serde_json::to_vec_pretty(v).map_err(|e| e.to_string())?)?;
            need_mod = true;
            if vis_for_mod {
                notes.push("visuals".into());
            }
        }
        _ => {
            let _ = std::fs::remove_file(&vis_file);
            if vis_for_mod {
                notes.push("visuals-need-fabric".into());
            }
        }
    }
    // ---- OBI title picture (world + your skin, made by the launcher) and logo for the loading screen
    let read = |n: &str| std::fs::read(data.join(n)).ok();
    for (name, bytes) in [("title.png", read("title.png")), ("logo.png", Some(LOGO_PNG.to_vec())), ("actor.png", read("actor.png")), ("actor.json", read("actor.json")), ("front.png", read("front.png"))] {
        let file = cfg.join(name);
        match bytes {
            Some(b) if menu_on && mod_ok => write(&file, &b)?,
            _ => { let _ = std::fs::remove_file(&file); }
        }
    }
    // ---- the mod itself: only our own jar, nothing else in mods/ is touched
    let file = game.join("mods").join(MOD_FILE);
    match jar.filter(|_| need_mod) {
        Some(b) => write(&file, b)?,
        None => { let _ = std::fs::remove_file(&file); }
    }
    Ok(notes)
}

/// Own swing per base model (mirrors the mod's ToolSwing): knives stab, the karambit hooks, the
/// butterfly spins, long blades slash, tools chop, spears thrust; bows keep the vanilla draw.
/// The design's own choice wins (spec.swing); "vanilla" keeps the normal Minecraft swing.
fn tool_swing_of(spec: &serde_json::Value) -> Option<String> {
    const STYLES: [&str; 9] = ["stab", "slash", "hook", "flip", "chop", "thrust", "cleave", "scoop", "smash"];
    match spec["swing"].as_str() {
        Some("vanilla") => None,
        Some("custom") => anim_keys(&spec["swingKeys"]).or_else(|| tool_swing_style(spec["model"].as_str().unwrap_or("")).map(String::from)),
        Some(s) if STYLES.contains(&s) => Some(s.to_string()),
        _ => tool_swing_style(spec["model"].as_str().unwrap_or("")).map(String::from),
    }
}

/// Own animation track of the Studio AI → the mod's text form ("keys:at,x,y,z,rx,ry,rz,spin|…", see
/// AnimKeys.java). Numbers are clamped, keys sorted, and the track always starts at rest and ends on a
/// pose that looks like rest (the last spin rounded to whole turns), so it blends into idle.
fn anim_keys(v: &serde_json::Value) -> Option<String> {
    let keys = v.as_array()?;
    let mut rows: Vec<[f64; 8]> = Vec::new();
    for k in keys.iter().take(8) {
        let n = |f: &str, lo: f64, hi: f64| k[f].as_f64().filter(|x| x.is_finite()).map(|x| x.clamp(lo, hi));
        let at = n("at", 0.02, 0.98)?;
        rows.push([at, n("x", -0.6, 0.6)?, n("y", -0.6, 0.6)?, n("z", -0.8, 0.6)?, n("rx", -180.0, 180.0)?, n("ry", -180.0, 180.0)?, n("rz", -180.0, 180.0)?, n("spin", -1080.0, 1080.0)?]);
    }
    if rows.is_empty() {
        return None;
    }
    rows.sort_by(|a, b| a[0].total_cmp(&b[0]));
    rows.dedup_by(|a, b| (a[0] - b[0]).abs() < 0.01);
    let end_spin = (rows.last()?[7] / 360.0).round() * 360.0;
    let mut out = vec!["0,0,0,0,0,0,0,0".to_string()];
    for r in &rows {
        out.push(r.iter().map(|x| format!("{}", (x * 1000.0).round() / 1000.0)).collect::<Vec<_>>().join(","));
    }
    out.push(format!("1,0,0,0,0,0,0,{end_spin}"));
    Some(format!("keys:{}", out.join("|")))
}

/// Global inspect of visuals.json: a named style, or an own track ("keys:…", from the AI or a video) checked
/// against the same limits as the tool tracks.
fn inspect_style(v: &serde_json::Value) -> String {
    const STYLES: [&str; 8] = ["karambit", "flip", "spin", "toss", "edge", "heft", "raise", "twirl"];
    let s = v.as_str().unwrap_or("");
    if let Some(rest) = s.strip_prefix("keys:") {
        let keys: Vec<serde_json::Value> = rest.split('|').take(10).filter_map(|k| {
            let n: Vec<f64> = k.split(',').filter_map(|x| x.parse().ok()).collect();
            (n.len() == 8 && n[0] > 0.0 && n[0] < 1.0).then(|| serde_json::json!({"at":n[0],"x":n[1],"y":n[2],"z":n[3],"rx":n[4],"ry":n[5],"rz":n[6],"spin":n[7]}))
        }).collect();
        if let Some(k) = anim_keys(&serde_json::Value::Array(keys)) {
            return k;
        }
    }
    STYLES.iter().copied().find(|x| *x == s).unwrap_or("karambit").to_string()
}

/// Inspect animation per item (mirrors the mod's InspectAnim): the karambit spins around the finger
/// in its ring, the butterfly is tossed and caught, small knives turn once, everything else is lifted
/// and shown. "none" switches inspect off for that item; "custom" plays the AI's own track.
fn tool_inspect_of(spec: &serde_json::Value) -> String {
    const STYLES: [&str; 10] = ["fingerspin", "flip", "spin", "show", "toss", "heft", "edge", "raise", "twirl", "none"];
    if spec["inspect"].as_str() == Some("custom") {
        if let Some(k) = anim_keys(&spec["inspectKeys"]) {
            return k;
        }
    }
    if let Some(s) = spec["inspect"].as_str().and_then(|s| STYLES.iter().copied().find(|x| *x == s)) {
        return s.to_string();
    }
    match spec["model"].as_str().unwrap_or("") {
        "karambit" => "fingerspin",
        "butterfly" => "flip",
        "knife" | "dagger" | "katana" | "bearded" | "double" | "tomahawk" => "toss",
        "sword" | "machete" => "edge",
        "classic" | "warpick" | "crystal" | "spade" | "trench" | "flanged" | "morningstar" | "hammer" => "heft",
        _ => "show",
    }
    .to_string()
}

fn tool_swing_style(model: &str) -> Option<&'static str> {
    Some(match model {
        "knife" | "dagger" => "stab",
        "karambit" => "hook",
        "butterfly" => "flip",
        "katana" | "sword" | "machete" => "slash",
        "classic" | "warpick" | "crystal" => "chop",
        "bearded" | "double" | "tomahawk" => "cleave",
        "spade" | "trench" => "scoop",
        "flanged" | "morningstar" | "hammer" => "smash",
        "leaf" | "winged" | "trident" => "thrust",
        _ => return None,
    })
}

/// Item definition for a tool design: only the held item (first/third person) changes; inventory,
/// ground and item frames keep the vanilla look. Spears keep their in-hand base model, bows switch
/// between the idle mesh and the three pull meshes like the vanilla bow does.
fn tool_item_def(item: &str, id: &str, has_pulls: bool) -> serde_json::Value {
    let hand = serde_json::json!(["firstperson_righthand", "firstperson_lefthand", "thirdperson_righthand", "thirdperson_lefthand"]);
    let model = |m: &str| serde_json::json!({ "type": "minecraft:model", "model": m });
    let special = |base: &str, mesh: &str| serde_json::json!({ "type": "minecraft:special", "base": base, "model": { "type": "onyx:mesh", "id": mesh } });
    if item == "bow" {
        let pull = |n: u8, mesh: String| if has_pulls { special(&format!("minecraft:item/bow_pulling_{n}"), &mesh) } else { special("minecraft:item/bow", id) };
        let held = serde_json::json!({
            "type": "minecraft:condition", "property": "minecraft:using_item",
            "on_false": special("minecraft:item/bow", id),
            "on_true": { "type": "minecraft:range_dispatch", "property": "minecraft:use_duration", "scale": 0.05,
                "entries": [{ "threshold": 0.65, "model": pull(1, format!("{id}-p2")) }, { "threshold": 0.9, "model": pull(2, format!("{id}-p3")) }],
                "fallback": pull(0, format!("{id}-p1")) }
        });
        let vanilla = serde_json::json!({
            "type": "minecraft:condition", "property": "minecraft:using_item", "on_false": model("minecraft:item/bow"),
            "on_true": { "type": "minecraft:range_dispatch", "property": "minecraft:use_duration", "scale": 0.05,
                "entries": [{ "threshold": 0.65, "model": model("minecraft:item/bow_pulling_1") }, { "threshold": 0.9, "model": model("minecraft:item/bow_pulling_2") }],
                "fallback": model("minecraft:item/bow_pulling_0") }
        });
        return serde_json::json!({ "model": { "type": "minecraft:select", "property": "minecraft:display_context", "cases": [{ "when": hand, "model": held }], "fallback": vanilla } });
    }
    if item.ends_with("_spear") {
        return serde_json::json!({
            "model": { "type": "minecraft:select", "property": "minecraft:display_context",
                "cases": [
                    { "when": ["gui", "ground", "fixed", "on_shelf"], "model": model(&format!("minecraft:item/{item}")) },
                    { "when": hand, "model": special(&format!("minecraft:item/{item}_in_hand"), id) }
                ],
                "fallback": model(&format!("minecraft:item/{item}_in_hand")) },
            "swap_animation_scale": 1.95
        });
    }
    serde_json::json!({
        "model": { "type": "minecraft:select", "property": "minecraft:display_context",
            "cases": [{ "when": hand, "model": special(&format!("minecraft:item/{item}"), id) }], "fallback": model(&format!("minecraft:item/{item}")) }
    })
}

/// Adds or removes our pack in options.txt `resourcePacks:[...]` without touching other entries.
fn set_pack_enabled(options: &Path, on: bool) -> Result<(), String> {
    let text = std::fs::read_to_string(options).unwrap_or_default();
    let mut found = false;
    let mut lines: Vec<String> = text
        .lines()
        .map(|l| {
            if let Some(list) = l.strip_prefix("resourcePacks:") {
                found = true;
                let mut packs: Vec<String> = serde_json::from_str(list).unwrap_or_else(|_| vec!["vanilla".into()]);
                packs.retain(|p| p != PACK_ENTRY && p != OLD_PACK_ENTRY);
                if on {
                    packs.push(PACK_ENTRY.into()); // last = highest priority
                }
                format!("resourcePacks:{}", serde_json::to_string(&packs).unwrap_or_default())
            } else {
                l.to_string()
            }
        })
        .collect();
    if !found {
        if !on {
            return Ok(());
        }
        lines.push(format!("resourcePacks:{}", serde_json::to_string(&["vanilla", PACK_ENTRY]).unwrap_or_default()));
    }
    std::fs::write(options, lines.join("\n") + "\n").map_err(|e| e.to_string())
}

#[cfg(test)]
mod tests {
    #[test]
    fn every_version_accepts_the_pack() {
        for (v, n) in [("1.15", 5), ("1.16.1", 5), ("1.16.4", 6), ("1.17", 7), ("1.18", 8), ("1.19", 9), ("1.19.3", 12), ("1.19.4", 13), ("1.20", 15), ("1.20.2", 18), ("1.20.3", 22), ("1.20.6", 32)] {
            let m = super::pack_meta(super::mod_jar(v));
            assert_eq!(m["pack"]["pack_format"], n, "{v}");
            assert!(m["pack"].get("supported_formats").is_none(), "{v}");
        }
        for v in ["1.21", "1.21.8", "1.21.11", "26.1.2", "26.4.1"] {
            assert_eq!(super::pack_meta(super::mod_jar(v))["pack"]["max_format"], 999, "{v}");
        }
    }

    #[test]
    fn every_version_gets_its_own_mod() {
        for v in ["1.15", "1.15.1", "1.15.2", "1.16", "1.16.1", "1.16.2", "1.16.3", "1.16.4", "1.16.5", "1.17", "1.17.1", "1.18", "1.18.1", "1.18.2", "1.19", "1.19.1", "1.19.2", "1.19.3", "1.19.4", "1.20", "1.20.1", "1.20.2", "1.20.3", "1.20.4", "1.20.6", "1.21", "1.21.1", "1.21.3", "1.21.4", "1.21.5", "1.21.6", "1.21.7", "1.21.8", "1.21.9", "1.21.10", "1.21.11", "26.1", "26.1.2", "26.2", "26.3", "26.4", "26.4.1"] {
            assert!(super::mod_jar(v).is_some_and(|j| j.starts_with(b"PK")), "{v}");
        }
        for v in ["1.20.5", "1.20.0", "1.19.0", "1.18.0", "1.18.20", "1.17.0", "1.17.2", "1.16.0", "1.15.0", "1.15.3", "1.15.20", "1.14.4", "1.16.6", "1.16.50", "1.19.30", "1.19.40", "1.19.5", "1.20.10", "1.20.40", "1.20.60", "1.21.0", "1.21.2", "1.21.110", "1.21.11.1", "26.10", "26.5", "26", "26.4-rc1", "26.4.", "1.8.9", ""] {
            assert!(super::mod_jar(v).is_none(), "{v}");
        }
        // the jar must say the same: Fabric refuses a mod made for another version
        for &(v, jar) in super::MODS {
            let mut z = zip::ZipArchive::new(std::io::Cursor::new(jar)).unwrap();
            let j: serde_json::Value = serde_json::from_reader(z.by_name("fabric.mod.json").unwrap()).unwrap();
            let need = j["depends"]["minecraft"].as_str().unwrap().to_string();
            let old = matches!((v, need.as_str()), ("1.15.2", ">=1.15 <1.16") | ("1.16.1", ">=1.16 <1.16.2") | ("1.16.5", ">=1.16.2 <1.16.6") | ("1.17", "1.17") | ("1.18.1", ">=1.18 <1.18.2") | ("1.19.2", ">=1.19 <1.19.3") | ("1.20.1", ">=1.20 <1.20.2") | ("1.20.4", ">=1.20.3 <1.20.5") | ("1.21.1", ">=1.21 <1.21.2") | ("1.21.3", ">=1.21.2 <1.21.4") | ("1.21.8", ">=1.21.6 <1.21.9") | ("1.21.10", ">=1.21.9 <1.21.11"));
            assert!(old || need == format!("~{v}") || need.starts_with(&format!(">={v} <")), "{v}: {need}");
            // Fabric's resource loader travels inside every jar: without Fabric API Minecraft would never load OBI's own
            // fonts, icons and shaders (all text turned into small dots)
            let nested = j["jars"].as_array().map(|a| a.iter().filter_map(|x| x["file"].as_str()).collect::<Vec<_>>()).unwrap_or_default();
            assert!(nested.iter().any(|f| f.starts_with("META-INF/jars/fabric-resource-loader-v")), "{v}: no resource loader in the jar");
            for f in nested {
                assert!(z.by_name(f).is_ok(), "{v}: {f} missing");
            }
        }
    }
    use super::*;
    #[test]
    fn options_pack_is_added_and_removed_without_touching_others() {
        let d = tempfile::tempdir().unwrap();
        let o = d.path().join("options.txt");
        std::fs::write(&o, "fov:0.5\nresourcePacks:[\"vanilla\",\"file/Faithful\"]\nlang:de_de\n").unwrap();
        set_pack_enabled(&o, true).unwrap();
        let t = std::fs::read_to_string(&o).unwrap();
        assert!(t.contains("resourcePacks:[\"vanilla\",\"file/Faithful\",\"file/OBI-Designs\"]"));
        assert!(t.contains("fov:0.5") && t.contains("lang:de_de"));
        set_pack_enabled(&o, true).unwrap();
        assert_eq!(std::fs::read_to_string(&o).unwrap().matches("OBI-Designs").count(), 1);
        set_pack_enabled(&o, false).unwrap();
        assert!(std::fs::read_to_string(&o).unwrap().contains("resourcePacks:[\"vanilla\",\"file/Faithful\"]"));
        // fresh game dir without options.txt
        let n = d.path().join("new.txt");
        set_pack_enabled(&n, true).unwrap();
        assert!(std::fs::read_to_string(&n).unwrap().contains("file/OBI-Designs"));
    }

    #[test]
    fn inspect_style_keeps_own_track() {
        let t = "keys:0,0,0,0,0,0,0,0|0.5,0,0.2,0,0,90,0,720|1,0,0,0,0,0,0,720";
        assert_eq!(inspect_style(&serde_json::json!(t)), t);
        assert_eq!(inspect_style(&serde_json::json!("twirl")), "twirl");
        assert_eq!(inspect_style(&serde_json::json!("keys:junk")), "karambit");
    }

    #[test]
    fn only_obi_mods_ignores_own_jar() {
        let dir = std::env::temp_dir().join(format!("obi-only-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&dir);
        assert!(only_obi_mods(&dir));
        std::fs::create_dir_all(dir.join("mods")).unwrap();
        std::fs::write(dir.join("mods/obi-cosmetics.jar"), b"x").unwrap();
        std::fs::write(dir.join("mods/readme.txt"), b"x").unwrap();
        assert!(only_obi_mods(&dir));
        std::fs::write(dir.join("mods/other.jar"), b"x").unwrap();
        assert!(!only_obi_mods(&dir));
        let _ = std::fs::remove_dir_all(&dir);
    }

    #[test]
    fn apply_writes_pack_and_sky_and_cleans_up() {
        let data = tempfile::tempdir().unwrap();
        let game = tempfile::tempdir().unwrap();
        let png = b"\x89PNG\r\n\x1a\nfake".to_vec();
        let sword = serde_json::json!({"id":"d1","kind":"sword","name":"Test","spec":{},"mc":{"model":{"elements":[],"textures":{}}},"updated":1});
        save(data.path(), &sword, &Files { png: Some(&png), ..Default::default() }).unwrap();
        let sky = serde_json::json!({"id":"s1","kind":"sky","name":"Gelb","spec":{"top":"yellow","horizon":"yellow","fog":"yellow","aurora":"none","auroraColors":["green","teal"],"stars":"few","sun":true,"moon":false,"clouds":true},"updated":1});
        save(data.path(), &sky, &Files::default()).unwrap();
        let mut a = Active::default();
        a.swords.insert("diamond".into(), "d1".into());
        a.sky = Some("s1".into());
        set_active(data.path(), &a).unwrap();
        let notes = apply(data.path(), game.path(), mod_jar("1.21.11")).unwrap();
        assert_eq!(notes, vec!["swords", "sky"]);
        let item = std::fs::read_to_string(game.path().join("resourcepacks/OBI-Designs/assets/minecraft/items/diamond_sword.json")).unwrap();
        assert!(item.contains("onyx:item/d1") && item.contains("minecraft:item/diamond_sword"));
        let s = std::fs::read_to_string(game.path().join("config/obi-cosmetics/sky.json")).unwrap();
        assert!(s.contains("f6e04b") && s.contains("\"moon\": false"));
        assert!(game.path().join("mods/obi-cosmetics.jar").is_file());
        // switch everything off → our files are gone, options entry removed
        set_active(data.path(), &Active::default()).unwrap();
        apply(data.path(), game.path(), mod_jar("1.21.11")).unwrap();
        assert!(!game.path().join("resourcepacks/OBI-Designs").exists());
        // the OBI menu look is on by default, so the mod stays
        assert!(game.path().join("mods/obi-cosmetics.jar").is_file());
        assert!(!std::fs::read_to_string(game.path().join("options.txt")).unwrap().contains("OBI-Designs"));
    }

    #[test]
    fn mesh_sword_needs_fabric_and_writes_special_model() {
        let data = tempfile::tempdir().unwrap();
        let game = tempfile::tempdir().unwrap();
        let png = b"\x89PNG\r\n\x1a\nfake".to_vec();
        let mesh = r#"{"v":1,"glow":true,"pos":[0,0,0.5,1,0,0.5,0,1,0.5],"nrm":[0,0,1,0,0,1,0,0,1],"uv":[0,0,1,0,0,1],"idx":[0,1,2]}"#;
        let d = serde_json::json!({"id":"m1","kind":"sword","name":"3D","spec":{},"updated":1});
        save(data.path(), &d, &Files { png: Some(&png), glow: Some(&png), mesh: Some(mesh) }).unwrap();
        let mut a = Active::default();
        a.swords.insert("netherite".into(), "m1".into());
        set_active(data.path(), &a).unwrap();
        // vanilla / other versions: nothing written, user gets a note
        assert_eq!(apply(data.path(), game.path(), None).unwrap(), vec!["swords-need-fabric"]);
        assert!(!game.path().join("mods/obi-cosmetics.jar").exists());
        assert_eq!(apply(data.path(), game.path(), mod_jar("1.21.11")).unwrap(), vec!["swords"]);
        let p = game.path().join("resourcepacks/OBI-Designs/assets");
        let item = std::fs::read_to_string(p.join("minecraft/items/netherite_sword.json")).unwrap();
        assert!(item.contains("onyx:mesh") && item.contains("minecraft:special") && item.contains("minecraft:item/netherite_sword"));
        assert!(p.join("onyx/meshes/m1.json").is_file() && p.join("onyx/textures/item/mesh/m1_glow.png").is_file());
        assert!(game.path().join("mods/obi-cosmetics.jar").is_file());
        // re-saving without a mesh removes the stale mesh file
        save(data.path(), &d, &Files { png: Some(&png), ..Default::default() }).unwrap();
        assert!(!data.path().join("designs/m1.mesh.json").exists() && !data.path().join("designs/m1.glow.png").exists());
        delete(data.path(), "m1").unwrap();
        assert!(!data.path().join("designs/m1.png").exists());
    }

    fn tool_mesh(pulls: bool) -> String {
        let tri = r#""pos":[0,0,0.5,1,0,0.5,0,1,0.5],"nrm":[0,0,1,0,0,1,0,0,1],"uv":[0,0,1,0,0,1],"idx":[0,1,2]"#;
        let p = if pulls { format!(r#","pulls":[{{{tri}}},{{{tri},"hand":{{{tri}}}}},{{{tri}}}]"#) } else { String::new() };
        format!(r#"{{"v":2,"glow":false,"idle":"pulse",{tri},"hand":{{{tri}}}{p}}}"#)
    }

    #[test]
    fn tool_designs_write_special_models_with_hand_and_bow_pulls() {
        let data = tempfile::tempdir().unwrap();
        let game = tempfile::tempdir().unwrap();
        let png = b"\x89PNG\r\n\x1a\nfake".to_vec();
        let k = serde_json::json!({"id":"k1","kind":"tool","name":"Karambit","spec":{},"updated":1});
        save(data.path(), &k, &Files { png: Some(&png), mesh: Some(&tool_mesh(false)), ..Default::default() }).unwrap();
        let b = serde_json::json!({"id":"b1","kind":"tool","name":"Bogen","spec":{},"updated":1});
        save(data.path(), &b, &Files { png: Some(&png), mesh: Some(&tool_mesh(true)), ..Default::default() }).unwrap();
        let mut a = Active::default();
        for item in ["diamond_sword", "netherite_sword", "iron_spear"] {
            a.tools.insert(item.into(), "k1".into());
        }
        a.tools.insert("bow".into(), "b1".into());
        // an old sword design on the same item is overridden by the tool
        let sword = serde_json::json!({"id":"d1","kind":"sword","name":"Alt","spec":{},"mc":{"model":{"elements":[],"textures":{}}},"updated":1});
        save(data.path(), &sword, &Files { png: Some(&png), ..Default::default() }).unwrap();
        a.swords.insert("diamond".into(), "d1".into());
        set_active(data.path(), &a).unwrap();
        assert_eq!(apply(data.path(), game.path(), None).unwrap(), vec!["tools-need-fabric"]);
        assert_eq!(apply(data.path(), game.path(), mod_jar("1.21.11")).unwrap(), vec!["tools", "visuals"]);
        let vis = std::fs::read_to_string(game.path().join("config/obi-cosmetics/visuals.json")).unwrap_or_default();
        assert!(vis.contains("toolInspect"), "{vis}");
        let p = game.path().join("resourcepacks/OBI-Designs/assets");
        let sw = std::fs::read_to_string(p.join("minecraft/items/diamond_sword.json")).unwrap();
        assert!(sw.contains("onyx:mesh") && sw.contains("\"k1\"") && !sw.contains("onyx:item/d1"));
        let sp = std::fs::read_to_string(p.join("minecraft/items/iron_spear.json")).unwrap();
        assert!(sp.contains("minecraft:item/iron_spear_in_hand") && sp.contains("swap_animation_scale"));
        let bow = std::fs::read_to_string(p.join("minecraft/items/bow.json")).unwrap();
        assert!(bow.contains("b1-p1") && bow.contains("b1-p3") && bow.contains("minecraft:item/bow_pulling_2"));
        for f in ["k1", "b1", "b1-p1", "b1-p2", "b1-p3"] {
            assert!(p.join(format!("onyx/meshes/{f}.json")).is_file(), "{f}");
        }
        let main: serde_json::Value = serde_json::from_slice(&std::fs::read(p.join("onyx/meshes/b1.json")).unwrap()).unwrap();
        assert!(main["hand"].is_object() && main.get("pulls").is_none() && main["idle"] == "pulse" && main["v"] == 2);
        let p2: serde_json::Value = serde_json::from_slice(&std::fs::read(p.join("onyx/meshes/b1-p2.json")).unwrap()).unwrap();
        assert!(p2["hand"].is_object() && p2["idle"] == "pulse");
        assert!(game.path().join("mods/obi-cosmetics.jar").is_file());
    }

    #[test]
    fn tool_swing_and_inspect_follow_the_design() {
        use serde_json::json;
        let some = |s: &str| Some(s.to_string());
        assert_eq!(tool_swing_of(&json!({"model":"karambit"})), some("hook"));
        assert_eq!(tool_swing_of(&json!({"model":"karambit","swing":"slash"})), some("slash"));
        assert_eq!(tool_swing_of(&json!({"model":"katana","swing":"vanilla"})), None);
        assert_eq!(tool_swing_of(&json!({"model":"katana","swing":"bogus"})), some("slash"));
        assert_eq!(tool_swing_of(&json!({"model":"tomahawk"})), some("cleave"));
        assert_eq!(tool_swing_of(&json!({"model":"spade"})), some("scoop"));
        assert_eq!(tool_swing_of(&json!({"model":"hammer"})), some("smash"));
        assert_eq!(tool_swing_of(&json!({"model":"classic"})), some("chop"));
        // the AI's own track: clamped, sorted, framed by rest, ends on whole turns
        let own = json!({"model":"knife","swing":"custom","swingKeys":[{"at":0.7,"x":0,"y":0,"z":0,"rx":0,"ry":0,"rz":0,"spin":350},{"at":0.3,"x":-5,"y":0.1,"z":0,"rx":-400,"ry":20,"rz":0,"spin":0}]});
        assert_eq!(tool_swing_of(&own), some("keys:0,0,0,0,0,0,0,0|0.3,-0.6,0.1,0,-180,20,0,0|0.7,0,0,0,0,0,0,350|1,0,0,0,0,0,0,360"));
        assert_eq!(tool_swing_of(&json!({"model":"knife","swing":"custom","swingKeys":[{"at":"x"}]})), some("stab"));
        assert_eq!(tool_inspect_of(&json!({"model":"knife","inspect":"custom","inspectKeys":[{"at":0.5,"x":0,"y":0.2,"z":0,"rx":0,"ry":90,"rz":0,"spin":720}]})), "keys:0,0,0,0,0,0,0,0|0.5,0,0.2,0,0,90,0,720|1,0,0,0,0,0,0,720");
        assert_eq!(tool_swing_of(&json!({"model":"recurve"})), None);
        assert_eq!(tool_inspect_of(&json!({"model":"karambit"})), "fingerspin");
        assert_eq!(tool_inspect_of(&json!({"model":"butterfly","inspect":"auto"})), "flip");
        assert_eq!(tool_inspect_of(&json!({"model":"classic","inspect":"none"})), "none");
        assert_eq!(tool_inspect_of(&json!({"model":"classic","inspect":"x"})), "heft");
        assert_eq!(tool_inspect_of(&json!({"model":"katana"})), "toss");
        assert_eq!(tool_inspect_of(&json!({"model":"knife"})), "toss");
        assert_eq!(tool_inspect_of(&json!({"model":"recurve"})), "show");
    }

    #[test]
    fn tool_items_and_meshes_are_checked() {
        for ok in ["wooden_sword", "copper_pickaxe", "netherite_spear", "golden_axe", "stone_shovel", "mace", "bow"] {
            assert!(tool_item_ok(ok), "{ok}");
        }
        for bad in ["diamond_hoe", "trident", "dirt", "../x", "diamond_sword/x", ""] {
            assert!(!tool_item_ok(bad), "{bad}");
        }
        let mut a = Active::default();
        a.tools.insert("diamond_hoe".into(), "x".into());
        assert!(set_active(tempfile::tempdir().unwrap().path(), &a).is_err());
        // broken hand or too many pulls never reach the game
        assert!(check_mesh(&tool_mesh(false).replace(r#""hand":{"pos":[0,0,0.5"#, r#""hand":{"pos":[0,0,"x""#)).is_err());
        let four = tool_mesh(true).replace(r#""pulls":["#, r#""pulls":[{"pos":[0,0,0.5,1,0,0.5,0,1,0.5],"nrm":[0,0,1,0,0,1,0,0,1],"uv":[0,0,1,0,0,1],"idx":[0,1,2]},"#);
        assert!(check_mesh(&four).is_err());
        // unknown idle values fall back to none; v1 meshes stay v1 without the extras
        let m: serde_json::Value = serde_json::from_slice(&check_mesh(&tool_mesh(false).replace("pulse", "spin")).unwrap()).unwrap();
        assert_eq!(m["idle"], "none");
        let v1: serde_json::Value = serde_json::from_slice(&check_mesh(&tool_mesh(false).replace(r#""v":2"#, r#""v":1"#)).unwrap()).unwrap();
        assert!(v1.get("hand").is_none() && v1["v"] == 1);
        // spin pivot: kept and normalized when sane, dropped otherwise
        let with = |sp: &str| -> serde_json::Value { serde_json::from_slice(&check_mesh(&tool_mesh(false).replace(r#""idle":"pulse","#, &format!(r#""idle":"pulse","spin":{sp},"#))).unwrap()).unwrap() };
        assert_eq!(with(r#"{"at":[0.5,0.4,0.5],"axis":[0,0,2]}"#)["spin"]["axis"], serde_json::json!([0.0, 0.0, 1.0]));
        assert!(with(r#"{"at":[0.5,"x",0.5],"axis":[0,0,1]}"#).get("spin").is_none());
        assert!(with(r#"{"at":[0.5,0.4,0.5],"axis":[0,0,0]}"#).get("spin").is_none());
    }

    #[test]
    fn sky_objects_and_aurora_across_are_passed_and_checked() {
        let objs: Vec<serde_json::Value> = (0..8).map(|i| serde_json::json!({"type": if i == 1 { "ufo" } else { "black_hole" }, "az": 400, "el": 99, "size": 0.2, "tilt": 5, "color": "FFAA00", "color2": "zz"})).collect();
        let d = serde_json::json!({"kind":"sky","spec":{},"mc":{"sky":{"auroraAcross":true,"objects":objs}}});
        let s = sky_json(&d);
        assert_eq!(s["auroraAcross"], true);
        let o = s["objects"].as_array().unwrap();
        assert_eq!(o.len(), 6);
        assert_eq!(o[0]["az"], 40.0);
        assert_eq!(o[0]["el"], 88.0);
        assert_eq!(o[0]["size"], 1.0);
        assert_eq!(o[0]["color"], "ffaa00");
        assert_eq!(o[0]["color2"], "ffffff");
        assert_eq!(sky_json(&serde_json::json!({"kind":"sky","spec":{},"mc":{"sky":{}}}))["objects"], serde_json::json!([]));
    }

    #[test]
    fn sky_patterns_reach_the_game_and_its_picker() {
        let layer = serde_json::json!({"type":"strands","color":"FFFFFF","color2":"zz","scale":9,"speed":1,"strength":0.9});
        let d = serde_json::json!({"kind":"sky","spec":{},"mc":{"sky":{"layers":[{"type":"ufo"}, layer, {"type":"warp"}, {"type":"web"}]}}});
        let l = sky_json(&d)["layers"].clone();
        assert_eq!(l.as_array().unwrap().len(), 2);
        assert_eq!(l[0], serde_json::json!({"type":"strands","color":"ffffff","color2":"ffffff","scale":3.0,"speed":1.0,"strength":0.9}));
        assert_eq!(l[1]["type"], "warp");
        let data = tempfile::tempdir().unwrap();
        save(data.path(), &serde_json::json!({"id":"sky-a","kind":"sky","name":"A","spec":{},"mc":d["mc"],"updated":1}), &Files::default()).unwrap();
        assert_eq!(sky_library(data.path())[0]["sky"]["layers"][0]["type"], "strands");
    }

    #[test]
    fn sky_photo_and_nebula_are_passed_and_checked() {
        let rgb = "A".repeat(98304);
        let d = serde_json::json!({"kind":"sky","spec":{},"mc":{"sky":{"zenith":"0a0f2c","nebula":true,"photo":{"w":256,"h":96,"rgb":rgb}}}});
        let s = sky_json(&d);
        assert_eq!(s["nebula"], true);
        assert_eq!(s["photo"]["rgb"].as_str().unwrap().len(), 98304);
        for bad in [serde_json::json!({"w":256,"h":96,"rgb":"AAAA"}), serde_json::json!({"w":512,"h":96,"rgb":rgb}), serde_json::json!({"w":256,"h":96,"rgb":"\"".repeat(98304)})] {
            let d = serde_json::json!({"kind":"sky","spec":{},"mc":{"sky":{"photo":bad}}});
            assert!(sky_json(&d)["photo"].is_null());
        }
    }
    #[test]
    fn sky_v2_colors_are_passed_and_checked() {
        let d = serde_json::json!({"kind":"sky","spec":{},"mc":{"sky":{"zenith":"0a0f2c","mid":"ZZZZZZ","horizon":"ff8844","fog":"ffaa66","dark":true,"aurora":7,"auroraA":"1fbf7a","auroraB":"7a3fd1","stars":1,"milkyway":true,"sun":false,"moon":true,"clouds":false}}});
        let s = sky_json(&d);
        assert_eq!(s["version"], 2);
        assert_eq!(s["zenith"], "0a0f2c");
        assert_eq!(s["top"], "0a0f2c");
        assert_eq!(s["mid"], "5a8fe6"); // invalid → fallback
        assert_eq!(s["aurora"], 1.0); // clamped
        assert_eq!(s["milkyway"], true);
        assert_eq!(s["sun"], false);
    }

    #[test]
    fn own_skin_is_checked_written_and_switched_off() {
        let data = tempfile::tempdir().unwrap();
        let game = tempfile::tempdir().unwrap();
        // minimal PNG header with IHDR 64x64
        let mut png = b"\x89PNG\r\n\x1a\n\0\0\0\rIHDR".to_vec();
        png.extend(64u32.to_be_bytes());
        png.extend(64u32.to_be_bytes());
        png.extend([8, 6, 0, 0, 0]);
        let mut small = png.clone();
        small[16..20].copy_from_slice(&32u32.to_be_bytes());
        let settings = serde_json::json!({"on": true, "current": {"base": "knight"}});
        assert!(skin_save(data.path(), &settings, Some(&small), false).is_err());
        assert!(skin_save(data.path(), &settings, Some(b"not a png"), false).is_err());
        skin_save(data.path(), &settings, Some(&png), true).unwrap();
        assert_eq!(skin_get(data.path())["current"]["base"], "knight");
        // without Fabric: texture is written, the mod part gets a note
        let notes = apply(data.path(), game.path(), None).unwrap();
        assert!(notes.contains(&"skin-needs-fabric".to_string()));
        assert!(game.path().join("resourcepacks/OBI-Designs/assets/obi/textures/entity/skin.png").is_file());
        // with Fabric: visuals.json carries the skin even without other effects, and the mod is installed
        let notes = apply(data.path(), game.path(), mod_jar("1.21.11")).unwrap();
        assert!(notes.contains(&"skin".to_string()));
        let cfg: serde_json::Value = serde_json::from_slice(&std::fs::read(game.path().join("config/obi-cosmetics/visuals.json")).unwrap()).unwrap();
        assert_eq!(cfg["skin"], serde_json::json!({"on": true, "slim": true}));
        assert_eq!(cfg["crosshair"]["style"], "vanilla");
        assert!(game.path().join("mods/obi-cosmetics.jar").is_file());
        // switched off: texture, config and mod are gone, editor state stays
        skin_save(data.path(), &serde_json::json!({"on": false}), None, false).unwrap();
        apply(data.path(), game.path(), mod_jar("1.21.11")).unwrap();
        assert!(!game.path().join("resourcepacks/OBI-Designs").exists());
        let cfg: serde_json::Value = serde_json::from_slice(&std::fs::read(game.path().join("config/obi-cosmetics/visuals.json")).unwrap()).unwrap();
        assert!(cfg["skin"]["on"] != true && cfg["menu"]["on"] == true);
        assert_eq!(skin_get(data.path())["on"], false);
    }
    #[test]
    fn the_launcher_surface_reaches_the_game() {
        let game = tempfile::tempdir().unwrap();
        let file = game.path().join(CONFIG_DIR).join("style.json");
        style_save(game.path(), true, "carbon", "#F9A8D4").unwrap();
        let v: serde_json::Value = serde_json::from_slice(&std::fs::read(&file).unwrap()).unwrap();
        assert_eq!(v["ui"], "carbon");
        assert_eq!(v["accent"].as_str().unwrap().to_lowercase(), "f9a8d4");
        style_save(game.path(), false, "carbon", "#F9A8D4").unwrap();
        assert!(!file.exists());
    }

    #[test]
    fn game_menu_chat_and_sky_choice() {
        let game = tempfile::tempdir().unwrap();
        let file = game.path().join(CONFIG_DIR).join("chat.json");
        let good = ChatSession { server: String::new(), token: "abcDEF123_-abcdefgh".into(), name: String::new() };
        let room = ChatSession { server: format!("{}/r/abc123", crate::community::LOBBY), token: "roomTOKEN1234567890".into(), name: "Crew".into() };
        let evil = ChatSession { server: "https://evil.example/r/abc123".into(), token: "x".repeat(20), name: "Evil".into() };
        chat_save(game.path(), true, Some(&good), &[room, evil]).unwrap();
        let v: serde_json::Value = serde_json::from_slice(&std::fs::read(&file).unwrap()).unwrap();
        assert_eq!(v["server"], crate::community::LOBBY);
        assert_eq!(v["chats"].as_array().unwrap().len(), 2);
        assert_eq!(v["chats"][0]["name"], "Allgemein");
        assert_eq!(v["chats"][1]["name"], "Crew");
        assert_eq!(v["chats"][1]["token"], "roomTOKEN1234567890");
        assert_eq!(v["token"], "abcDEF123_-abcdefgh");
        // odd token: read only; foreign scheme: no file; not Fabric: no file
        chat_save(game.path(), true, Some(&ChatSession { server: String::new(), token: "a b\"c".into(), name: String::new() }), &[]).unwrap();
        assert!(serde_json::from_slice::<serde_json::Value>(&std::fs::read(&file).unwrap()).unwrap().get("token").is_none());
        chat_save(game.path(), true, Some(&ChatSession { server: "file:///C:/x".into(), token: good.token.clone(), name: String::new() }), &[]).unwrap();
        assert!(!file.exists());
        chat_save(game.path(), true, None, &[]).unwrap();
        chat_save(game.path(), false, None, &[]).unwrap();
        assert!(!file.exists());

        // a sky picked in game becomes active, unknown ids are ignored, the file is consumed
        let data = tempfile::tempdir().unwrap();
        std::fs::create_dir_all(dir(data.path())).unwrap();
        std::fs::write(dir(data.path()).join("sky-a.json"), br#"{"id":"sky-a","kind":"sky","name":"A"}"#).unwrap();
        let choice = game.path().join(CONFIG_DIR).join("choice.json");
        std::fs::create_dir_all(choice.parent().unwrap()).unwrap();
        std::fs::write(&choice, br#"{"sky":"../evil"}"#).unwrap();
        take_game_choice(data.path(), game.path());
        assert_eq!(active(data.path()).sky, None);
        assert!(!choice.exists());
        std::fs::write(&choice, br#"{"sky":"sky-a"}"#).unwrap();
        take_game_choice(data.path(), game.path());
        assert_eq!(active(data.path()).sky.as_deref(), Some("sky-a"));
        assert_eq!(sky_library(data.path()).as_array().unwrap().len(), 1);
        std::fs::write(&choice, br#"{"sky":"none"}"#).unwrap();
        take_game_choice(data.path(), game.path());
        assert_eq!(active(data.path()).sky, None);
    }

    #[test]
    fn item_designs_reach_the_game() {
        let (data, game) = (tempfile::tempdir().unwrap(), tempfile::tempdir().unwrap());
        crate::items::save(data.path(), &serde_json::json!({ "obsidian": { "style": "e_heart", "c1": "111111", "c2": "ff0033", "move": true } })).unwrap();
        assert!(list(data.path()).unwrap().is_empty()); // the choice is no Studio design
        let notes = apply(data.path(), game.path(), mod_jar("1.21.11")).unwrap();
        assert!(notes.contains(&"items".to_string()));
        let file = game.path().join(CONFIG_DIR).join("items.json");
        let v: serde_json::Value = serde_json::from_slice(&std::fs::read(&file).unwrap()).unwrap();
        assert_eq!((v["items"]["obsidian"]["style"].as_str(), v["premium"].as_bool()), (Some("e_heart"), Some(true)));
        assert!(game.path().join("mods").join(MOD_FILE).is_file());
        assert!(std::fs::read_to_string(game.path().join("options.txt")).unwrap().contains("OBI-Designs"));
        // picked in the game, kept for the next start; other Minecraft versions get nothing
        std::fs::write(game.path().join(CONFIG_DIR).join("choice.json"), r#"{"item.obsidian":"none","item.totem":"neon|112233|445566|1"}"#).unwrap();
        apply(data.path(), game.path(), None).unwrap();
        assert!(!file.exists());
        assert_eq!(crate::items::get(data.path()), serde_json::json!({ "totem": { "style": "neon", "c1": "112233", "c2": "445566", "move": true } }));
    }

    #[test]
    fn game_menu_weapon_library_and_choice() {
        let data = tempfile::tempdir().unwrap();
        let game = tempfile::tempdir().unwrap();
        let png = b"\x89PNG\r\n\x1a\nfake".to_vec();
        let mesh = r#"{"v":1,"pos":[0,0,0.5,1,0,0.5,0,1,0.5],"nrm":[0,0,1,0,0,1,0,0,1],"uv":[0,0,1,0,0,1],"idx":[0,1,2]}"#;
        let s = serde_json::json!({"id":"s1","kind":"sword","name":"Glut","spec":{},"updated":1});
        let k = serde_json::json!({"id":"k1","kind":"tool","name":"Katana","spec":{"model":"katana"},"updated":1});
        let p = serde_json::json!({"id":"p1","kind":"tool","name":"Pick","spec":{"model":"classic"},"updated":1});
        for d in [&s, &k, &p] {
            save(data.path(), d, &Files { png: Some(&png), mesh: Some(mesh), ..Default::default() }).unwrap();
        }
        apply(data.path(), game.path(), mod_jar("1.21.11")).unwrap();
        let lib: serde_json::Value = serde_json::from_slice(&std::fs::read(game.path().join(CONFIG_DIR).join("library/designs.json")).unwrap()).unwrap();
        let ids: Vec<&str> = lib["items"].as_array().unwrap().iter().map(|i| i["id"].as_str().unwrap()).collect();
        assert_eq!(ids, vec!["s1", "k1", "p1"]); // sorted by name, every tool type
        assert_eq!(lib["items"][2]["slot"], "pickaxe");
        assert!(lib["items"][2]["defs"]["copper_pickaxe"]["model"].is_object());
        assert!(lib["items"][0]["defs"].get("copper_sword").is_none()); // old swords: no copper
        assert!(lib["current"].as_object().unwrap().is_empty());
        let pack = game.path().join("resourcepacks/OBI-Designs/assets/onyx");
        assert!(pack.join("meshes/k1.json").is_file() && pack.join("textures/item/mesh/s1.png").is_file());
        assert!(pack.join("items/d_k1.json").is_file()); // the preview in the menus
        assert!(std::fs::read_to_string(game.path().join("options.txt")).unwrap().contains("OBI-Designs"));
        // a katana picked in game goes on all swords, then "none" clears them; pickaxes are left alone
        let choice = game.path().join(CONFIG_DIR).join("choice.json");
        let mut a = active(data.path());
        a.tools.insert("diamond_pickaxe".into(), "p1".into());
        set_active(data.path(), &a).unwrap();
        std::fs::write(&choice, br#"{"weapon":"k1"}"#).unwrap();
        apply(data.path(), game.path(), mod_jar("1.21.11")).unwrap();
        let a = active(data.path());
        assert_eq!(a.tools.get("copper_sword").map(String::as_str), Some("k1"));
        assert_eq!(a.tools.get("diamond_pickaxe").map(String::as_str), Some("p1"));
        let lib: serde_json::Value = serde_json::from_slice(&std::fs::read(game.path().join(CONFIG_DIR).join("library/designs.json")).unwrap()).unwrap();
        assert_eq!(lib["current"]["blade"], "k1");
        assert_eq!(lib["current"]["pickaxe"], "p1");
        std::fs::write(&choice, br#"{"weapon":"p1","design.axe":"k1"}"#).unwrap(); // wrong types: ignored
        take_game_choice(data.path(), game.path());
        assert_eq!(active(data.path()).tools.get("iron_sword").map(String::as_str), Some("k1"));
        std::fs::write(&choice, br#"{"weapon":"none"}"#).unwrap();
        take_game_choice(data.path(), game.path());
        let a = active(data.path());
        assert!(a.tools.keys().all(|i| !i.ends_with("_sword")) && a.swords.is_empty());
        assert_eq!(a.tools.len(), 1);
        std::fs::write(&choice, br#"{"design.pickaxe":"none"}"#).unwrap();
        take_game_choice(data.path(), game.path());
        assert!(active(data.path()).tools.is_empty());
        assert_eq!(crate::social::chosen(data.path()), None);
        std::fs::write(&choice, br#"{"friends":"on"}"#).unwrap();
        take_game_choice(data.path(), game.path());
        assert_eq!(crate::social::chosen(data.path()), Some(true));
    }

    #[test]
    fn title_actor_is_checked() {
        let data = tempfile::tempdir().unwrap();
        let png: &[u8] = b"\x89PNG\r\n\x1a\nrest";
        let meta = serde_json::json!({"frames": 99, "kind": "rocket", "to": [0.7, 5], "reflect": true});
        title_save(data.path(), png, Some((png, &meta)), None).unwrap();
        let m: serde_json::Value = serde_json::from_slice(&std::fs::read(data.path().join("actor.json")).unwrap()).unwrap();
        assert_eq!((m["frames"].as_f64(), m["kind"].as_str(), m["to"][1].as_f64()), (Some(16.0), Some("walk"), Some(1.0)));
        assert!(title_save(data.path(), png, Some((&b"nope"[..], &meta)), None).is_err());
        title_save(data.path(), png, None, None).unwrap();
        assert!(!data.path().join("actor.png").exists());
    }

    #[test]
    fn scene_and_film_reach_the_game_only_with_the_menu() {
        let data = tempfile::tempdir().unwrap();
        let game = tempfile::tempdir().unwrap();
        let films = tempfile::tempdir().unwrap();
        let png: &[u8] = b"\x89PNG\r\n\x1a\nrest";
        std::fs::write(films.path().join("golden-hour.obif"), b"OBIF film").unwrap();
        let meta = serde_json::json!({"kind": "scene", "world": "Golden Hour", "view": 9999, "steps": [{"row": 2, "from": [5000, 10], "fx": "rocket", "size": [120, 90]}], "tips": [[[0.5, 0.2], null]], "track": {"fps": 30, "pts": [[640, 5000, 100, 1, 2], null]}});
        title_save(data.path(), png, Some((png, &meta)), Some(png)).unwrap();
        let m: serde_json::Value = serde_json::from_slice(&std::fs::read(data.path().join("actor.json")).unwrap()).unwrap();
        assert_eq!((m["kind"].as_str(), m["view"].as_f64(), m["steps"][0]["from"][0].as_f64(), m["steps"][0]["fx"].as_str()), (Some("scene"), Some(200.0), Some(1700.0), Some("")));
        assert_eq!(m["tips"][0][1], serde_json::Value::Null);
        assert_eq!((m["track"]["pts"][0][1].as_f64(), &m["track"]["pts"][1]), (Some(1100.0), &serde_json::Value::Null));
        assert!(data.path().join("front.png").exists());
        let cfg = game.path().join(CONFIG_DIR);
        // menu off: no title picture in the game, so no film either
        visuals_save(data.path(), &serde_json::json!({}), &serde_json::json!({"menu": {"on": false}}), None, None).unwrap();
        apply(data.path(), game.path(), mod_jar("1.21.11")).unwrap();
        assert!(!film_apply(data.path(), game.path(), Some(films.path())).unwrap());
        // menu on
        visuals_save(data.path(), &serde_json::json!({}), &serde_json::json!({"menu": {"on": true}}), None, None).unwrap();
        apply(data.path(), game.path(), mod_jar("1.21.11")).unwrap();
        assert!(cfg.join("front.png").exists());
        assert!(film_apply(data.path(), game.path(), Some(films.path())).unwrap());
        assert_eq!(std::fs::read(cfg.join("film.obif")).unwrap(), b"OBIF film");
        // the live scene of the same world (zip with scene.json and the world)
        let scenes = tempfile::tempdir().unwrap();
        assert!(!scene_apply(game.path(), Some(scenes.path())).unwrap());
        std::fs::write(scenes.path().join("golden-hour.zip"), b"PKscene").unwrap();
        assert!(scene_apply(game.path(), Some(scenes.path())).unwrap());
        assert_eq!(std::fs::read(cfg.join("scene.zip")).unwrap(), b"PKscene");
        std::fs::write(scenes.path().join("golden-hour.zip"), b"no zip").unwrap();
        assert!(scene_apply(game.path(), Some(scenes.path())).is_err());
        // without the player (no skin): the film goes away again
        title_save(data.path(), png, None, None).unwrap();
        apply(data.path(), game.path(), mod_jar("1.21.11")).unwrap();
        assert!(!film_apply(data.path(), game.path(), Some(films.path())).unwrap());
        assert!(!cfg.join("film.obif").exists() && !cfg.join("front.png").exists());
        // menu off: no title picture, no scene
        visuals_save(data.path(), &serde_json::json!({}), &serde_json::json!({"menu": {"on": false}}), None, None).unwrap();
        apply(data.path(), game.path(), mod_jar("1.21.11")).unwrap();
        assert!(!scene_apply(game.path(), Some(scenes.path())).unwrap() && !cfg.join("scene.zip").exists());
    }

    #[test]
    fn exact_crosshair_allows_fine_sizes() {
        let g = visuals_game(&serde_json::json!({"crosshair": {"style": "dot", "exact": true, "thickness": 1, "size": 30}}));
        assert_eq!(g["crosshair"]["exact"], true);
        assert_eq!(g["crosshair"]["thickness"], 1.0);
        assert_eq!(g["crosshair"]["size"], 30.0);
        let n = visuals_game(&serde_json::json!({"crosshair": {"style": "dot", "size": 30}}));
        assert_eq!(n["crosshair"]["size"], 12.0);
    }

    #[test]
    fn own_pixel_crosshair_is_checked() {
        let row = |s: &str| s.to_string();
        let mut rows: Vec<String> = (0..15).map(|_| row("...............")).collect();
        rows[7] = row(".......1.......");
        let g = visuals_game(&serde_json::json!({"crosshair": {"style": "pixel", "pixels": rows, "palette": ["ff00aa", "zz", "000000", "ffffff"]}}));
        assert_eq!(g["crosshair"]["style"], "pixel");
        assert_eq!(g["crosshair"]["pixels"][7], ".......1.......");
        assert_eq!(g["crosshair"]["palette"][0], "ff00aa");
        assert_eq!(g["crosshair"]["palette"][1], "ffffff");
        // wrong size or characters → normal crosshair
        rows[3] = row("....X..........");
        let bad = visuals_game(&serde_json::json!({"crosshair": {"style": "pixel", "pixels": rows}}));
        assert_eq!(bad["crosshair"]["style"], "vanilla");
        assert!(bad["crosshair"]["pixels"].is_null());
    }

    #[test]
    fn visuals_are_clamped_written_and_cleaned_up() {
        let data = tempfile::tempdir().unwrap();
        let game = tempfile::tempdir().unwrap();
        // legacy ONYX files from older versions are removed
        std::fs::create_dir_all(game.path().join("resourcepacks/ONYX-Designs")).unwrap();
        std::fs::create_dir_all(game.path().join("mods")).unwrap();
        std::fs::write(game.path().join("mods/onyx-cosmetics.jar"), b"old").unwrap();
        let png = b"\x89PNG\r\n\x1a\nfake".to_vec();
        let g = serde_json::json!({
            "crosshair": {"style": "cross_dot", "color": "FF00AA", "size": 99, "gap": -3},
            "outline": {"on": true, "color": "nothex", "width": 0, "style": "laser"},
            "swing": {"style": "fly", "speed": 9},
            "cape": {"on": true}, "glint": {"on": true, "speed": 0.3, "strength": 5}
        });
        let v = visuals_game(&g);
        assert_eq!(v["outline"]["style"], "solid");
        assert_eq!(v["outline"]["color2"], "22d3ee");
        assert_eq!(v["crosshair"]["style"], "cross_dot");
        assert_eq!(v["crosshair"]["color"], "ff00aa");
        assert_eq!(v["crosshair"]["size"], 12.0);
        assert_eq!(v["crosshair"]["gap"], 0.0);
        assert_eq!(v["outline"]["color"], "8b5cf6");
        assert_eq!(v["outline"]["width"], 1.0);
        assert_eq!(v["swing"]["style"], "vanilla"); // unknown style → vanilla
        assert_eq!(v["swing"]["speed"], 2.0);
        assert_eq!(v["glint"]["strength"], 1.0);
        // new effects: off by default, clamped, unknown styles and keys fall back
        assert_eq!(v["jump"]["on"], false);
        assert_eq!(v["inspect"]["key"], "G");
        let fx = visuals_game(&serde_json::json!({
            "jump": {"on": true, "size": 9, "color": "AABBCC"}, "steps": {"on": true, "fade": 0},
            "inspect": {"on": true, "style": "aimbot", "key": "F1", "speed": 7},
            "wings": {"on": true, "style": "crystal", "size": 0}, "crown": {"on": true, "style": "halo", "gem": "nothex"}
        }));
        assert_eq!(fx["jump"]["size"], 2.0);
        assert_eq!(fx["jump"]["color"], "aabbcc");
        assert_eq!(fx["steps"]["fade"], 0.5);
        assert_eq!(fx["inspect"]["style"], "karambit");
        assert_eq!(fx["inspect"]["key"], "G");
        assert_eq!(fx["inspect"]["speed"], 2.0);
        assert_eq!(fx["wings"]["style"], "crystal");
        assert_eq!(fx["wings"]["size"], 0.6);
        assert_eq!(fx["crown"]["style"], "halo");
        assert_eq!(fx["crown"]["gem"], "d23a3a");
        assert!(visuals_save(data.path(), &serde_json::json!({}), &g, Some(b"not a png"), None).is_err());
        visuals_save(data.path(), &serde_json::json!({"a": 1}), &g, Some(&png), Some(&png)).unwrap();
        // without Fabric: textures still work, mod effects get a note
        let notes = apply(data.path(), game.path(), None).unwrap();
        assert!(notes.contains(&"glint".to_string()) && notes.contains(&"visuals-need-fabric".to_string()));
        let p = game.path().join("resourcepacks/OBI-Designs");
        assert!(p.join("assets/obi/textures/entity/cape.png").is_file());
        assert!(p.join("assets/minecraft/textures/misc/enchanted_glint_item.png").is_file());
        assert!(p.join("pack.mcmeta").is_file());
        assert!(!game.path().join("config/obi-cosmetics/visuals.json").exists());
        assert!(!game.path().join("mods/obi-cosmetics.jar").exists());
        assert!(!game.path().join("resourcepacks/ONYX-Designs").exists() && !game.path().join("mods/onyx-cosmetics.jar").exists());
        let o = std::fs::read_to_string(game.path().join("options.txt")).unwrap();
        assert!(o.contains("glintSpeed:0.3") && o.contains("glintStrength:1.0") && o.contains("file/OBI-Designs"));
        // with Fabric: config + mod
        let notes = apply(data.path(), game.path(), mod_jar("1.21.11")).unwrap();
        assert!(notes.contains(&"visuals".to_string()));
        let cfg = std::fs::read_to_string(game.path().join("config/obi-cosmetics/visuals.json")).unwrap();
        assert!(cfg.contains("cross_dot") && cfg.contains("ff00aa"));
        assert!(game.path().join("mods/obi-cosmetics.jar").is_file());
        // everything back to normal → pack, config and mod are gone
        visuals_save(data.path(), &serde_json::json!({}), &serde_json::json!({}), None, None).unwrap();
        assert!(apply(data.path(), game.path(), mod_jar("1.21.11")).unwrap().is_empty());
        assert!(!p.exists());
        assert!(game.path().join("mods/obi-cosmetics.jar").is_file(), "menu look on by default keeps the mod");
        // menu look off as well → config and mod are gone
        visuals_save(data.path(), &serde_json::json!({}), &serde_json::json!({"menu": {"on": false}}), None, None).unwrap();
        assert!(apply(data.path(), game.path(), mod_jar("1.21.11")).unwrap().is_empty());
        assert!(!game.path().join("config/obi-cosmetics/visuals.json").exists());
        assert!(!game.path().join("mods/obi-cosmetics.jar").exists());
    }

    #[test]
    fn new_effects_alone_install_the_mod() {
        let data = tempfile::tempdir().unwrap();
        let game = tempfile::tempdir().unwrap();
        visuals_save(data.path(), &serde_json::json!({}), &serde_json::json!({"wings": {"on": true}}), None, None).unwrap();
        let notes = apply(data.path(), game.path(), mod_jar("1.21.11")).unwrap();
        assert!(notes.contains(&"visuals".to_string()));
        let cfg: serde_json::Value = serde_json::from_slice(&std::fs::read(game.path().join("config/obi-cosmetics/visuals.json")).unwrap()).unwrap();
        assert_eq!(cfg["wings"]["on"], true);
        assert_eq!(cfg["wings"]["style"], "feather");
        assert!(game.path().join("mods/obi-cosmetics.jar").is_file());
        // without Fabric 1.21.11 nothing is written, only a note
        let game2 = tempfile::tempdir().unwrap();
        let notes = apply(data.path(), game2.path(), None).unwrap();
        assert!(notes.contains(&"visuals-need-fabric".to_string()));
        assert!(!game2.path().join("mods/obi-cosmetics.jar").exists());
    }

    #[test]
    fn rejects_bad_ids() {
        let data = tempfile::tempdir().unwrap();
        assert!(save(data.path(), &serde_json::json!({"id":"../x","kind":"sword"}), &Files::default()).is_err());
        // broken meshes never reach the game
        let d = serde_json::json!({"id":"m1","kind":"sword","spec":{}});
        for bad in ["{}", "{\"pos\":[0,0,0],\"nrm\":[0,0,1],\"uv\":[0,0],\"idx\":[0,0,1]}", "{\"pos\":[0,0,0,1,0,0,0,1,0],\"nrm\":[0,0,1,0,0,1,0,0,1],\"uv\":[0,0,1,0,0,1],\"idx\":[0,1]}"] {
            assert!(save(data.path(), &d, &Files { mesh: Some(bad), ..Default::default() }).is_err(), "{bad}");
        }
        assert!(delete(data.path(), "a/b").is_err());
        let mut a = Active::default();
        a.swords.insert("emerald".into(), "x".into());
        assert!(set_active(data.path(), &a).is_err());
    }

    /// Dev helper for the mod gametest: builds the game pack from real Studio exports.
    /// OBI_TEST_DATA=<dir with designs/> OBI_TEST_GAME=<game dir> cargo test apply_test_designs -- --ignored
    #[test]
    #[ignore]
    fn apply_test_designs() {
        let (Ok(data), Ok(game)) = (std::env::var("OBI_TEST_DATA"), std::env::var("OBI_TEST_GAME")) else { return };
        let notes = apply(Path::new(&data), Path::new(&game), mod_jar("1.21.11")).expect("apply");
        println!("notes: {notes:?}");
    }
}
