// Profile import from other launchers/clients. Read-only scan of the usual folders on this PC; nothing is
// copied or changed there. Each hit becomes a suggestion (name, Minecraft version, loader, game folder);
// the launcher copies the ones the player picks into new OBI profiles (mods, packs, options, servers and,
// if wanted, the singleplayer worlds). The old folders are never changed.
use serde::Serialize;
use serde_json::Value;
use std::path::{Path, PathBuf};

#[derive(Serialize, Clone, Debug, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct Candidate {
    pub source: String,
    pub name: String,
    pub version: String,
    pub loader: String,
    pub game_directory: String,
    /// Short honest note shown under the entry (e.g. mods that the old client downloads itself).
    pub note: String,
    /// What OBI copies over into the new profile.
    pub content: Content,
    /// Mods this client keeps outside the game folder (file, switched on)
    #[serde(skip)]
    pub extra: Vec<(PathBuf, bool)>,
}

#[derive(Serialize, Clone, Debug, PartialEq, Default)]
#[serde(rename_all = "camelCase")]
pub struct Content {
    pub mods: u32,
    pub resourcepacks: u32,
    pub shaderpacks: u32,
    /// options.txt (video, controls, sound) found
    pub options: bool,
    pub servers: bool,
    pub worlds: u32,
    /// size of all worlds together in MB, shown before copying
    pub worlds_mb: u64,
    /// cheat clients that OBI leaves out
    pub skipped: u32,
    /// mods that belong to the old client itself (its menus, HUDs and designs), left out too
    pub own: u32,
}

/// Cheat clients are never copied into an OBI profile.
const CHEATS: [&str; 16] = ["wurst", "meteor-client", "meteorclient", "aristois", "impact", "liquidbounce", "rusherhack", "thunderhack",
    "bleachhack", "inertia", "kami", "salhack", "future-client", "boze", "coffeeclient", "prestige"];

fn is_cheat(file: &str) -> bool {
    let f = file.to_lowercase();
    CHEATS.iter().any(|c| f.starts_with(c) || f.contains(&format!("-{c}")) || f.contains(&format!("{c}-")))
}

/// What a Fabric/Quilt-style mod says about itself in fabric.mod.json.
#[derive(Default)]
struct ModInfo {
    /// its id first, then everything it also provides
    ids: Vec<String>,
    authors: String,
    depends: Vec<String>,
}

fn mod_info(jar: &Path) -> ModInfo {
    use std::io::Read;
    let read = || -> Option<Value> {
        let mut zip = zip::ZipArchive::new(std::io::BufReader::new(std::fs::File::open(jar).ok()?)).ok()?;
        let mut text = String::new();
        zip.by_name("fabric.mod.json").ok()?.take(1024 * 1024).read_to_string(&mut text).ok()?;
        // some mods put real line breaks into their description, Fabric allows that
        let text: String = text.chars().map(|c| if c.is_control() { ' ' } else { c }).collect();
        serde_json::from_str(text.trim_start_matches('\u{feff}')).ok()
    };
    let Some(v) = read() else { return ModInfo::default() };
    let list = |k: &str| v[k].as_array().cloned().unwrap_or_default();
    ModInfo {
        ids: v["id"].as_str().map(String::from).into_iter().chain(list("provides").iter().filter_map(|x| x.as_str().map(String::from))).collect(),
        authors: list("authors").iter().filter_map(|a| a.as_str().or(a["name"].as_str())).collect::<Vec<_>>().join(", ").to_lowercase(),
        depends: v["depends"].as_object().map(|o| o.keys().cloned().collect()).unwrap_or_default(),
    }
}

/// "Nicer-Skies" and "nicer_skies" are the same mod.
fn plain(id: &str) -> String {
    id.chars().filter(|c| c.is_ascii_alphanumeric()).collect::<String>().to_lowercase()
}

/// Mods that are a part of another client: its library, its HUDs, menus and designs.
fn is_client_own(m: &ModInfo) -> bool {
    const MAKERS: [&str; 7] = ["polyfrost", "norisk", "moonsworth", "lunar client", "feather client", "badlion", "labymedia"];
    const STARTS: [&str; 8] = ["norisk", "nrc-", "nrc_", "oneconfig", "lunarclient", "featherclient", "badlionclient", "labymod"];
    const IDS: [&str; 9] = ["nrc", "polycompose", "polydium", "polyplus", "feather", "lunar", "badlion", "axolotlclient", "saturnclient"];
    MAKERS.iter().any(|a| m.authors.contains(a))
        || m.ids.iter().any(|id| { let (low, p) = (id.to_lowercase(), plain(id)); STARTS.iter().any(|s| low.starts_with(s) || p.starts_with(s)) || IDS.contains(&p.as_str()) })
}

/// Mods that draw what OBI draws itself (menus and loading screens, sky, crosshair, block outline, capes, hand,
/// hidden armour). OBI's own look comes first, so they come along switched off; the player can switch them on.
const OVERLAPS: [&str; 45] = [
    "fancymenu", "bettertitlescreen", "titlescreencleaner", "simplemenu", "customsplashscreen", "darkloadingscreen",
    "skyboxify", "nuit", "fabricskyboxes", "customskyboxes", "nicerskies",
    "customcrosshairmod", "customcrosshair", "crosshair", "advcrosshair",
    "customblockhighlight", "blockoutlinecustomizer", "blockoutline", "har3nzsblockoutline",
    "essential", "essentialcontainer", "essentialloader", "cosmetica", "minecraftcapes", "capes", "waveycapes", "bettercapes", "customcapes", "optifinecapesreborn", "morecosmetics", "morecosmeticsmod",
    "showmeyourskin", "hidearmor", "hidearmormod", "armorhider", "zannaghsarmorhider", "invisibleplayerarmor",
    "viewmodel", "viewmodelmod", "viewmodelchanger", "viewmodelcustomizer", "customviewmodel", "fancyviewmodel",
    "swinganimation", "swinganimationplus",
];

/// Brought along, but not running: it crashes often, or it would cover OBI's own design.
fn stays_off(m: &ModInfo) -> bool {
    m.ids.iter().any(|id| { let p = plain(id); p == "sodiumextra" || OVERLAPS.contains(&p.as_str()) })
}
/// What happens to each mod on import.
#[derive(Clone, Copy, PartialEq, Debug)]
enum Plan {
    Take,
    /// comes along, but switched off
    TakeOff,
    Cheat,
    Own,
}

/// Decides for every mod: cheat clients and the old client's own mods stay behind; what covers OBI's design or
/// crashes often comes along switched off. What cannot start without one of those goes the same way, otherwise
/// the game would stop at the start.
fn plan(jars: &[(PathBuf, String)]) -> Vec<Plan> {
    let info: Vec<ModInfo> = jars.iter().map(|(p, _)| mod_info(p)).collect();
    let mut out: Vec<Plan> = jars.iter().zip(&info).map(|((_, n), m)| {
        if is_cheat(n) { Plan::Cheat } else if is_client_own(m) { Plan::Own } else if stays_off(m) { Plan::TakeOff } else { Plan::Take }
    }).collect();
    let off = |i: usize| jars[i].1.to_lowercase().ends_with(".disabled");
    // first what hangs on mods that are not there at all, then what hangs on switched-off ones
    for (gone, then) in [(&[Plan::Own, Plan::Cheat][..], Plan::Own), (&[Plan::Own, Plan::Cheat, Plan::TakeOff][..], Plan::TakeOff)] {
        loop {
            let next = (0..out.len()).find(|&i| out[i] != then && !gone.contains(&out[i]) && info[i].depends.iter().any(|d| {
                let with = |j: usize| info[j].ids.contains(d);
                (0..out.len()).any(|j| gone.contains(&out[j]) && with(j)) && !(0..out.len()).any(|j| !gone.contains(&out[j]) && with(j) && (!off(j) || off(i)))
            }));
            match next { Some(i) => out[i] = then, None => break }
        }
    }
    out
}

/// For profiles imported before OBI knew this: switches the old client's own mods and everything that covers
/// OBI's design off. Nothing is deleted. Returns how many were switched off.
pub fn tidy(game: &Path) -> Result<u32, String> {
    Ok(switch_off(game, &[])?.len() as u32)
}

/// The same before every start, but only once for each mod: what you switch on again afterwards stays on.
pub fn tidy_once(game: &Path) -> Result<Vec<String>, String> {
    let file = game.join(crate::cosmetics::CONFIG_DIR).join("mods-tidied.json");
    let mut known: Vec<String> = std::fs::read(&file).ok().and_then(|b| serde_json::from_slice(&b).ok()).unwrap_or_default();
    let off = switch_off(game, &known)?;
    if !off.is_empty() {
        known.extend(off.iter().cloned());
        std::fs::create_dir_all(file.parent().ok_or("No folder")?).map_err(|e| e.to_string())?;
        std::fs::write(&file, serde_json::to_vec(&known).map_err(|e| e.to_string())?).map_err(|e| e.to_string())?;
    }
    Ok(off)
}

fn switch_off(game: &Path, keep: &[String]) -> Result<Vec<String>, String> {
    let jars = all_mods(game, &[]);
    let mut off = vec![];
    for ((p, name), what) in jars.iter().zip(plan(&jars)) {
        if matches!(what, Plan::Own | Plan::TakeOff) && !name.to_lowercase().ends_with(".disabled") && !keep.contains(name) {
            let to = p.with_file_name(format!("{name}.disabled"));
            if !to.exists() {
                std::fs::rename(p, to).map_err(|e| e.to_string())?;
                off.push(name.clone());
            }
        }
    }
    Ok(off)
}
fn files(p: &Path, ext: &[&str]) -> Vec<PathBuf> {
    let mut v: Vec<PathBuf> = std::fs::read_dir(p)
        .map(|r| r.flatten().map(|e| e.path())
            .filter(|p| ext.is_empty() || p.extension().is_some_and(|x| ext.iter().any(|e| x.eq_ignore_ascii_case(e))) || (ext.contains(&"dir") && p.is_dir()))
            .collect())
        .unwrap_or_default();
    v.sort();
    v.truncate(400);
    v
}

/// OneClient keeps options and server list in one shared .minecraft next to its "clusters".
fn shared_minecraft(dir: &Path) -> Option<PathBuf> {
    let parent = dir.parent()?;
    (parent.file_name()? == "clusters").then(|| parent.parent().map(|p| p.join(".minecraft"))).flatten().filter(|p| p.is_dir())
}

/// options.txt of a game folder; Lunar/modpacks keep a default copy under config/modpack_defaults.
fn options_file(dir: &Path) -> Option<PathBuf> {
    let mut c = vec![dir.join("options.txt"), dir.join("config").join("modpack_defaults").join("options.txt")];
    if let Some(s) = shared_minecraft(dir) {
        c.push(s.join("options.txt"));
    }
    c.into_iter().find(|p| p.is_file())
}

fn servers_file(dir: &Path) -> Option<PathBuf> {
    std::iter::once(dir.join("servers.dat")).chain(shared_minecraft(dir).map(|s| s.join("servers.dat"))).find(|p| p.is_file())
}

/// Singleplayer worlds: "saves" (OneClient clusters: "worlds"). Only folders with a level.dat.
fn worlds(dir: &Path) -> Vec<PathBuf> {
    let base = if dir.join("saves").is_dir() { dir.join("saves") } else { dir.join("worlds") };
    dirs(&base).into_iter().filter(|w| w.join("level.dat").is_file()).collect()
}

fn size_of(p: &Path, depth: u32, budget: &mut u32) -> u64 {
    if depth > 8 || *budget == 0 {
        return 0;
    }
    let mut sum = 0;
    for e in std::fs::read_dir(p).into_iter().flatten().flatten() {
        *budget = budget.saturating_sub(1);
        let Ok(ft) = e.file_type() else { continue };
        if ft.is_dir() {
            sum += size_of(&e.path(), depth + 1, budget);
        } else if ft.is_file() {
            sum += e.metadata().map(|m| m.len()).unwrap_or(0);
        }
    }
    sum
}

/// Mod files to bring along: active ones and ones switched off with ".disabled" (they stay off).
fn mod_files(dir: &Path) -> Vec<PathBuf> {
    // custom_mods: where older NoRisk Client profiles keep the player's own jars
    files(&dir.join("mods"), &[]).into_iter().chain(files(&dir.join("custom_mods"), &[])).filter(|p| {
        let n = p.file_name().unwrap_or_default().to_string_lossy().to_lowercase();
        p.is_file() && (n.ends_with(".jar") || n.ends_with(".jar.disabled"))
    }).collect()
}

/// All mods to copy with their file name in the new profile; a name never comes twice.
fn all_mods(dir: &Path, extra: &[(PathBuf, bool)]) -> Vec<(PathBuf, String)> {
    let mut out: Vec<(PathBuf, String)> = Vec::new();
    let name = |p: &Path| p.file_name().unwrap_or_default().to_string_lossy().to_string();
    let own = mod_files(dir).into_iter().map(|p| { let n = name(&p); (p, n) });
    for (p, n) in own.chain(extra.iter().map(|(p, on)| (p.clone(), if *on { name(p) } else { format!("{}.disabled", name(p)) }))) {
        let base = |s: &str| s.trim_end_matches(".disabled").to_lowercase();
        if !out.iter().any(|(_, o)| base(o) == base(&n)) {
            out.push((p, n));
        }
    }
    out
}

pub fn content_of(dir: &Path, extra: &[(PathBuf, bool)]) -> Content {
    let jars = all_mods(dir, extra);
    let plan = plan(&jars);
    let count = |k: Plan| plan.iter().filter(|p| **p == k).count() as u32;
    let (skipped, own) = (count(Plan::Cheat), count(Plan::Own));
    let w = worlds(dir);
    let mut budget = 200_000;
    Content {
        mods: jars.len() as u32 - skipped - own,
        resourcepacks: files(&dir.join("resourcepacks"), &["zip", "dir"]).len() as u32,
        shaderpacks: files(&dir.join("shaderpacks"), &["zip", "dir"]).len() as u32,
        options: options_file(dir).is_some(),
        servers: servers_file(dir).is_some(),
        worlds: w.len() as u32,
        worlds_mb: w.iter().map(|p| size_of(p, 0, &mut budget)).sum::<u64>().div_ceil(1024 * 1024),
        skipped,
        own,
    }
}

/// Minecraft version most mod file names name ("sodium-fabric-0.6.0+mc1.21.4.jar", "iris-fabric-1.11.7+mc26.3.jar").
pub fn version_from_mods(dir: &Path) -> String {
    let mut count: Vec<(String, u32)> = Vec::new();
    for p in files(&dir.join("mods"), &["jar"]) {
        let name = p.file_name().unwrap_or_default().to_string_lossy().to_lowercase();
        let mut seen = Vec::new();
        for tok in name.split(|c: char| !(c.is_ascii_digit() || c == '.')) {
            let tok = tok.trim_matches('.');
            let parts: Vec<&str> = tok.split('.').collect();
            let ok = (2..=3).contains(&parts.len()) && parts.iter().all(|x| !x.is_empty() && x.len() <= 2 && x.chars().all(|c| c.is_ascii_digit()))
                && (parts[0] == "1" && parts[1].parse::<u32>().is_ok_and(|m| (8..=21).contains(&m))
                    || parts[0].parse::<u32>().is_ok_and(|y| (26..=40).contains(&y)));
            if ok && !seen.contains(&tok.to_string()) {
                seen.push(tok.to_string());
                match count.iter_mut().find(|(v, _)| v == tok) { Some(c) => c.1 += 1, None => count.push((tok.into(), 1)) }
            }
        }
    }
    count.sort_by(|a, b| b.1.cmp(&a.1).then(b.0.len().cmp(&a.0.len())));
    count.first().filter(|(_, n)| *n >= 2).map(|(v, _)| v.clone()).unwrap_or_default()
}

#[derive(Serialize, Debug, Default)]
#[serde(rename_all = "camelCase")]
pub struct Copied {
    pub mods: u32,
    pub resourcepacks: u32,
    pub shaderpacks: u32,
    pub options: bool,
    pub servers: bool,
    pub config: bool,
    pub worlds: u32,
    pub skipped: u32,
    /// mods of the old client itself that stayed behind
    pub own: u32,
    /// came along switched off (Sodium Extra, mods that cover OBI's design)
    pub switched_off: u32,
}

const MAX_FILE: u64 = 1024 * 1024 * 1024;

fn copy_tree(src: &Path, dst: &Path, depth: u32, budget: &mut u64) -> std::io::Result<()> {
    if depth > 8 {
        return Ok(());
    }
    std::fs::create_dir_all(dst)?;
    for e in std::fs::read_dir(src)?.flatten().take(20_000) {
        let ft = e.file_type()?;
        if ft.is_symlink() {
            continue;
        }
        let name = e.file_name();
        if name == "session.lock" {
            continue; // the world's lock belongs to the game that has it open
        }
        let target = dst.join(&name);
        if ft.is_dir() {
            copy_tree(&e.path(), &target, depth + 1, budget)?;
        } else {
            let len = e.metadata()?.len();
            if len > MAX_FILE || len > *budget {
                continue;
            }
            *budget -= len;
            std::fs::copy(e.path(), target)?;
        }
    }
    Ok(())
}

/// Copies what matters from an old game folder into a fresh OBI profile folder: mods (no cheat clients),
/// resource and shader packs, options, server list, mod configs and, with `with_worlds`, the singleplayer
/// worlds (into saves/). The old folder is only read.
pub fn copy_content(src: &Path, dst: &Path, with_worlds: bool, extra: &[(PathBuf, bool)]) -> Result<Copied, String> {
    let io = |e: std::io::Error| e.to_string();
    let mut out = Copied::default();
    let mut budget: u64 = 8 * 1024 * 1024 * 1024;
    std::fs::create_dir_all(dst).map_err(io)?;
    let jars = all_mods(src, extra);
    for ((p, mut name), what) in jars.iter().cloned().zip(plan(&jars)) {
        match what {
            Plan::Cheat => { out.skipped += 1; continue }
            Plan::Own => { out.own += 1; continue }
            Plan::TakeOff if !name.to_lowercase().ends_with(".disabled") => { name.push_str(".disabled"); out.switched_off += 1 }
            _ => {}
        }
        std::fs::create_dir_all(dst.join("mods")).map_err(io)?;
        let len = p.metadata().map(|m| m.len()).unwrap_or(0);
        if len <= MAX_FILE && len <= budget {
            budget -= len;
            std::fs::copy(&p, dst.join("mods").join(&name)).map_err(io)?;
            out.mods += 1;
        }
    }
    for (kind, n) in [("resourcepacks", &mut out.resourcepacks), ("shaderpacks", &mut out.shaderpacks)] {
        for p in files(&src.join(kind), &["zip", "dir", "txt"]) {
            let target = dst.join(kind).join(p.file_name().unwrap_or_default());
            if p.is_dir() {
                copy_tree(&p, &target, 0, &mut budget).map_err(io)?;
            } else {
                std::fs::create_dir_all(dst.join(kind)).map_err(io)?;
                let len = p.metadata().map(|m| m.len()).unwrap_or(0);
                if len > MAX_FILE || len > budget {
                    continue;
                }
                budget -= len;
                std::fs::copy(&p, &target).map_err(io)?;
            }
            if p.extension().is_none_or(|x| x != "txt") {
                *n += 1;
            }
        }
    }
    if let Some(o) = options_file(src) {
        std::fs::copy(o, dst.join("options.txt")).map_err(io)?;
        out.options = true;
    }
    for extra in ["optionsof.txt", "optionsshaders.txt"] {
        if src.join(extra).is_file() {
            std::fs::copy(src.join(extra), dst.join(extra)).map_err(io)?;
        }
    }
    if let Some(s) = servers_file(src) {
        std::fs::copy(s, dst.join("servers.dat")).map_err(io)?;
        out.servers = true;
    }
    if with_worlds {
        let mut world_budget: u64 = 64 * 1024 * 1024 * 1024;
        for w in worlds(src) {
            let name = w.file_name().unwrap_or_default();
            let mut target = dst.join("saves").join(name);
            // never mix into a world that is already there: "Name (2)"
            let mut n = 2;
            while target.exists() {
                target = dst.join("saves").join(format!("{} ({n})", name.to_string_lossy()));
                n += 1;
            }
            copy_tree(&w, &target, 0, &mut world_budget).map_err(io)?;
            out.worlds += 1;
        }
    }
    if src.join("config").is_dir() && out.mods > 0 {
        copy_tree(&src.join("config"), &dst.join("config"), 0, &mut budget).map_err(io)?;
        out.config = true;
    }
    Ok(out)
}

fn json(p: &Path) -> Option<Value> {
    let text = std::fs::read_to_string(p).ok()?;
    // big CurseForge packs describe every mod in there, that can be many MB
    if text.len() > 64 * 1024 * 1024 {
        return None;
    }
    serde_json::from_str(text.trim_start_matches('\u{feff}')).ok()
}

fn dirs(p: &Path) -> Vec<PathBuf> {
    let mut v: Vec<PathBuf> = std::fs::read_dir(p)
        .map(|r| r.flatten().map(|e| e.path()).filter(|p| p.is_dir()).collect())
        .unwrap_or_default();
    v.sort();
    v.truncate(60);
    v
}

fn clean_name(s: &str) -> String {
    let s: String = s.chars().filter(|c| !c.is_control()).collect();
    let s = s.trim();
    let s: String = s.chars().take(40).collect();
    if s.is_empty() { "Import".into() } else { s }
}

/// Folder slug to a readable name: "3-world" -> "3 World", "fabulously_optimized" -> "Fabulously Optimized".
fn pretty_slug(s: &str) -> String {
    s.split(|c: char| c == '-' || c == '_' || c.is_whitespace())
        .filter(|w| !w.is_empty())
        .map(|w| {
            let mut c = w.chars();
            match c.next() {
                Some(f) => f.to_uppercase().collect::<String>() + c.as_str(),
                None => String::new(),
            }
        })
        .collect::<Vec<_>>()
        .join(" ")
}

fn mc_version_ok(v: &str) -> bool {
    !v.is_empty() && v.len() <= 32 && v.chars().all(|c| c.is_ascii_alphanumeric() || c == '.' || c == '-' || c == '_') && !v.contains("..")
}

/// Version id of the official launcher (e.g. "fabric-loader-0.16.9-1.21.4", "1.20.1-forge-47.2.0",
/// "neoforge-21.1.77", "1.21.4") → (Minecraft version, loader).
pub fn parse_version_id(id: &str) -> (String, String) {
    let id = id.trim();
    if let Some(rest) = id.strip_prefix("fabric-loader-") {
        return (rest.rsplit('-').next().unwrap_or("").into(), "fabric".into());
    }
    if let Some(rest) = id.strip_prefix("quilt-loader-") {
        return (rest.rsplit('-').next().unwrap_or("").into(), "quilt".into());
    }
    if let Some(rest) = id.strip_prefix("neoforge-") {
        // NeoForge 21.1.x belongs to Minecraft 1.21.1, 20.4.x to 1.20.4, 21.0.x to 1.21
        let mut it = rest.split('.');
        if let (Some(a), Some(b)) = (it.next(), it.next()) {
            return (if b == "0" { format!("1.{a}") } else { format!("1.{a}.{b}") }, "neoforge".into());
        }
    }
    if let Some((mc, _)) = id.split_once("-forge") {
        return (mc.into(), "forge".into());
    }
    if id.starts_with("latest-") {
        return (String::new(), "vanilla".into());
    }
    (id.into(), "vanilla".into())
}

fn push(out: &mut Vec<Candidate>, source: &str, name: &str, version: String, loader: String, dir: &Path, note: &str) {
    push_with(out, source, name, version, loader, dir, note, Vec::new());
}

#[allow(clippy::too_many_arguments)]
fn push_with(out: &mut Vec<Candidate>, source: &str, name: &str, version: String, loader: String, dir: &Path, note: &str, extra: Vec<(PathBuf, bool)>) {
    let dir_s = dir.to_string_lossy().to_string();
    if dir_s.len() > 260 || !dir.is_absolute() || out.iter().any(|c| c.game_directory == dir_s && c.name == clean_name(name)) {
        return;
    }
    let version = if mc_version_ok(&version) { version } else { String::new() };
    let version = if version.is_empty() { version_from_mods(dir) } else { version };
    let content = content_of(dir, &extra);
    // empty Lunar profiles (nothing installed, nothing set) are just noise in the list
    if source == "Lunar Client" && version.is_empty() && content == Content::default() {
        return;
    }
    let loader = if matches!(loader.as_str(), "vanilla" | "fabric" | "quilt" | "neoforge" | "forge") { loader } else { "vanilla".into() };
    out.push(Candidate { source: source.into(), name: clean_name(name), version, loader, game_directory: dir_s, note: note.into(), content, extra });
}

/// Official Minecraft launcher: launcher_profiles.json, or the bare .minecraft folder.
fn official(appdata: &Path, out: &mut Vec<Candidate>) {
    let mc = appdata.join(".minecraft");
    if !mc.is_dir() {
        return;
    }
    // the launcher from the Microsoft Store writes its own file; an empty list is no reason to stop
    let before = out.len();
    for file in ["launcher_profiles.json", "launcher_profiles_microsoft_store.json"] {
        let Some(v) = json(&mc.join(file)) else { continue };
        if let Some(map) = v["profiles"].as_object() {
            for p in map.values().take(40) {
                let (version, loader) = parse_version_id(p["lastVersionId"].as_str().unwrap_or(""));
                let name = p["name"].as_str().filter(|s| !s.is_empty()).unwrap_or(if version.is_empty() { "Minecraft (neueste)" } else { "Minecraft" });
                let dir = p["gameDir"].as_str().map(PathBuf::from).filter(|d| d.is_absolute() && d.is_dir()).unwrap_or_else(|| mc.clone());
                push(out, "Minecraft Launcher", name, version, loader, &dir, "");
            }
        }
    }
    if out.len() > before {
        return;
    }
    // no launcher profiles: offer the folder itself with its newest installed version
    let mut best: Option<(String, String)> = None;
    for d in dirs(&mc.join("versions")) {
        let id = d.file_name().unwrap_or_default().to_string_lossy().to_string();
        let (v, l) = parse_version_id(&id);
        if best.as_ref().map_or(true, |(bv, bl)| (l != "vanilla" && bl == "vanilla") || (l == *bl && v > *bv)) {
            best = Some((v, l));
        }
    }
    let (version, loader) = best.unwrap_or_default();
    let modded = std::fs::read_dir(mc.join("mods")).map(|r| r.flatten().any(|e| e.path().extension().is_some_and(|x| x == "jar"))).unwrap_or(false);
    let loader = if loader.is_empty() { if modded { "fabric".into() } else { "vanilla".into() } } else { loader };
    push(out, "Minecraft Launcher", "Minecraft (.minecraft)", version, loader, &mc, "Welten, Optionen, Mods und Packs aus deinem .minecraft-Ordner.");
}

/// Prism Launcher / MultiMC instances (instance.cfg + mmc-pack.json).
fn prism(base: &Path, source: &str, out: &mut Vec<Candidate>) {
    for inst in dirs(&base.join("instances")) {
        let Some(pack) = json(&inst.join("mmc-pack.json")) else { continue };
        let mut version = String::new();
        let mut loader = "vanilla".to_string();
        for c in pack["components"].as_array().into_iter().flatten() {
            match c["uid"].as_str().unwrap_or("") {
                "net.minecraft" => version = c["version"].as_str().unwrap_or("").into(),
                "net.fabricmc.fabric-loader" => loader = "fabric".into(),
                "org.quiltmc.quilt-loader" => loader = "quilt".into(),
                "net.minecraftforge" => loader = "forge".into(),
                "net.neoforged" => loader = "neoforge".into(),
                _ => {}
            }
        }
        let cfg = std::fs::read_to_string(inst.join("instance.cfg")).unwrap_or_default();
        let name = cfg.lines().find_map(|l| l.strip_prefix("name=")).map(str::to_string).unwrap_or_else(|| inst.file_name().unwrap_or_default().to_string_lossy().into());
        let game = [".minecraft", "minecraft"].iter().map(|d| inst.join(d)).find(|d| d.is_dir()).unwrap_or_else(|| inst.join(".minecraft"));
        push(out, source, &name, version, loader, &game, "");
    }
}

/// CurseForge instances (minecraftinstance.json).
fn curseforge(home: &Path, out: &mut Vec<Candidate>) {
    let roots = [home.to_path_buf(), home.join("Documents"), home.join("OneDrive").join("Documents"), home.join("OneDrive").join("Dokumente")];
    for inst in roots.iter().flat_map(|r| dirs(&r.join("curseforge").join("minecraft").join("Instances"))) {
        let Some(v) = json(&inst.join("minecraftinstance.json")) else { continue };
        let ml = v["baseModLoader"]["name"].as_str().unwrap_or("").to_lowercase();
        let loader = ["neoforge", "fabric", "quilt", "forge"].into_iter().find(|l| ml.starts_with(l)).unwrap_or("vanilla");
        let name = v["name"].as_str().unwrap_or("CurseForge");
        push(out, "CurseForge", name, v["gameVersion"].as_str().unwrap_or("").into(), loader.into(), &inst, "");
    }
}

/// Reads another client's SQLite file from a copy, so its own file is never opened or locked (it may be running).
fn read_db<T>(db: &Path, read: impl FnOnce(&rusqlite::Connection) -> rusqlite::Result<T>) -> Option<T> {
    if !db.is_file() || db.metadata().ok()?.len() > 512 * 1024 * 1024 {
        return None;
    }
    let tmp = tempfile::tempdir().ok()?;
    let copy = tmp.path().join("app.db");
    std::fs::copy(db, &copy).ok()?;
    let wal = PathBuf::from(format!("{}-wal", db.display()));
    if wal.is_file() {
        std::fs::copy(wal, tmp.path().join("app.db-wal")).ok()?; // the newest changes
    }
    let con = rusqlite::Connection::open(&copy).ok()?;
    read(&con).ok()
}

/// ATLauncher: instances/<name>/instance.json, the game folder is the instance itself.
fn atlauncher(base: &Path, out: &mut Vec<Candidate>) {
    for inst in dirs(&base.join("instances")) {
        let Some(v) = json(&inst.join("instance.json")) else { continue };
        let loader = v["launcher"]["loaderVersion"]["type"].as_str().unwrap_or("vanilla").to_lowercase();
        let name = v["launcher"]["name"].as_str().map(str::to_string).unwrap_or_else(|| inst.file_name().unwrap_or_default().to_string_lossy().into());
        push(out, "ATLauncher", &name, v["id"].as_str().unwrap_or("").into(), loader, &inst, "");
    }
}

struct Nrc { id: String, name: String, path: String, version: String, loader: String, group: String, shared: bool, mods: Vec<(String, bool)> }

/// File name of a NoRisk mod entry ("source" is tagged JSON; Maven and embedded ones have no file of their own).
fn nrc_mod(source: &Value, name: Option<&str>, on: bool) -> Option<(String, bool)> {
    let n = name.filter(|n| !n.is_empty()).or_else(|| source["file_name"].as_str())?;
    let n = Path::new(n).file_name()?.to_string_lossy().to_string();
    n.to_lowercase().ends_with(".jar").then_some((n, on))
}

fn nrc_db(db: &Path) -> Option<Vec<Nrc>> {
    read_db(db, |c| {
        let mut q = c.prepare("SELECT id, name, path, game_version, loader, COALESCE(group_name, ''), use_shared_minecraft_folder FROM profiles ORDER BY COALESCE(last_played, 0) DESC")?;
        let mut list = q.query_map([], |r| Ok(Nrc { id: r.get(0)?, name: r.get(1)?, path: r.get(2)?, version: r.get(3)?, loader: r.get(4)?, group: r.get(5)?, shared: r.get(6)?, mods: vec![] }))?
            .flatten().collect::<Vec<_>>();
        let mut q = c.prepare("SELECT source, file_name_override, enabled FROM profile_mods WHERE profile_id = ?1 ORDER BY ordinal")?;
        for p in &mut list {
            p.mods = q.query_map([&p.id], |r| Ok((r.get::<_, String>(0)?, r.get::<_, Option<String>>(1)?, r.get::<_, bool>(2)?)))?
                .flatten().filter_map(|(s, n, on)| nrc_mod(&serde_json::from_str(&s).unwrap_or_default(), n.as_deref(), on)).collect();
        }
        Ok(list)
    })
}

/// profiles.json: before NoRisk moved to its database (afterwards kept as profiles.json.migrated).
fn nrc_json(file: &Path) -> Option<Vec<Nrc>> {
    let v = json(file)?;
    let s = |p: &Value, k: &str| p[k].as_str().unwrap_or("").to_string();
    Some(v.as_array()?.iter().map(|p| Nrc {
        id: s(p, "id"), name: s(p, "name"), path: s(p, "path"), version: s(p, "game_version"), loader: s(p, "loader"), group: s(p, "group"),
        shared: p["use_shared_minecraft_folder"].as_bool().unwrap_or(false),
        mods: p["mods"].as_array().into_iter().flatten().filter_map(|m| nrc_mod(&m["source"], m["file_name_override"].as_str(), m["enabled"].as_bool().unwrap_or(true))).collect(),
    }).collect())
}

/// Version and loader from the folder NoRisk fills at every start: mods/nrc-1.21.11-fabric[-id]; the last used one.
fn nrc_played(dir: &Path) -> (String, String) {
    dirs(&dir.join("mods")).into_iter().filter_map(|d| {
        let n = d.file_name()?.to_string_lossy().to_string();
        let mut it = n.strip_prefix("nrc-")?.split('-');
        Some((d.metadata().ok()?.modified().ok()?, it.next()?.to_string(), it.next()?.to_string()))
    }).max_by_key(|x| x.0).map(|(_, v, l)| (v, l)).unwrap_or((String::new(), "fabric".into()))
}

/// NoRisk Client (launcher V3): %APPDATA%/norisk/NoRiskClientV3 with meta/app.db and data/profiles, or the folder
/// the player chose. Its own mods (mods/nrc-*) need the NoRisk launcher and stay there; the player's mods come along.
fn norisk(root: &Path, out: &mut Vec<Candidate>) {
    if !root.is_dir() {
        return;
    }
    const NOTE: &str = "NoRisk-eigene Mods und Cosmetics gibt es nur in NoRisk. Deine Mods, Packs, Einstellungen und Welten kommen mit.";
    let custom = json(&root.join("launcher_config.json")).and_then(|c| c["custom_game_directory"].as_str().map(PathBuf::from)).filter(|d| d.is_absolute());
    let meta = root.join("meta");
    let profiles = custom.clone().unwrap_or_else(|| root.join("data")).join("profiles");
    let cache = custom.clone().unwrap_or_else(|| meta.clone()).join("mod_cache");
    let list = nrc_db(&meta.join("app.db")).filter(|l| !l.is_empty())
        .or_else(|| custom.and_then(|c| nrc_db(&c.join("app.db"))).filter(|l| !l.is_empty()))
        .or_else(|| nrc_json(&root.join("profiles.json")))
        .or_else(|| nrc_json(&root.join("profiles.json.migrated")))
        .unwrap_or_default();
    let mut known = Vec::new();
    for p in list {
        let g = p.group.to_lowercase();
        let parts: Vec<&str> = if !p.shared || g.is_empty() || g == "server" || g == "modpacks" { p.path.split('/').filter(|s| !s.is_empty()).collect() }
            else if ["nrc", "noriskclient", "norisk client"].contains(&g.as_str()) {
                let old = p.version.strip_prefix("1.").and_then(|v| v.split('.').next()).and_then(|m| m.parse::<u32>().ok()).is_some_and(|m| m < 13);
                vec!["noriskclient", if old { "legacy" } else { "new" }]
            } else { vec!["groups", &g] };
        if parts.is_empty() || parts.iter().any(|s| *s == ".." || s.contains(['\\', ':'])) {
            continue;
        }
        let dir = parts.iter().fold(profiles.clone(), |d, s| d.join(s));
        let extra = p.mods.iter().map(|(n, on)| (cache.join(n), *on)).filter(|(f, _)| f.is_file()).collect();
        push_with(out, "NoRisk Client", &format!("NoRisk · {}", p.name), p.version, p.loader, &dir, NOTE, extra);
        known.push(dir);
    }
    // NoRisk's ready-made versions are in no list: every other folder that was really played in
    let mut rest: Vec<PathBuf> = dirs(&profiles).into_iter().filter(|d| !d.ends_with("groups") && !d.ends_with("noriskclient")).collect();
    rest.extend(dirs(&profiles.join("noriskclient")));
    rest.extend(dirs(&profiles.join("groups")));
    for d in rest.into_iter().filter(|d| !known.contains(d)) {
        let c = content_of(&d, &[]);
        if c == Content::default() && dirs(&d.join("mods")).is_empty() {
            continue;
        }
        let (version, loader) = nrc_played(&d);
        let slug = pretty_slug(&d.file_name().unwrap_or_default().to_string_lossy());
        let name = match slug.as_str() { "New" => "NoRisk Client".into(), "Legacy" => "NoRisk Client 1.8".into(), _ => format!("NoRisk · {slug}") };
        push(out, "NoRisk Client", &name, version, loader, &d, NOTE);
    }
}

/// Folder, name, version and loader of the profiles in the Modrinth App's database (two layouts over time).
fn modrinth_db(db: &Path) -> Vec<(String, String, String, String)> {
    read_db(db, |c| {
        let get = |sql: &str| -> rusqlite::Result<Vec<_>> {
            let mut q = c.prepare(sql)?;
            let l = q.query_map([], |r| Ok((r.get(0)?, r.get(1)?, r.get::<_, Option<String>>(2)?.unwrap_or_default(), r.get::<_, Option<String>>(3)?.unwrap_or_default())))?.flatten().collect();
            Ok(l)
        };
        get("SELECT i.path, i.name, cs.game_version, cs.loader FROM instances i LEFT JOIN instance_content_sets cs ON cs.id = i.applied_content_set_id")
            .or_else(|_| get("SELECT path, name, game_version, mod_loader FROM profiles"))
    }).unwrap_or_default()
}

/// Modrinth App (database; older versions keep profile.json per profile).
fn modrinth(appdata: &Path, out: &mut Vec<Candidate>) {
    for base in ["ModrinthApp", "com.modrinth.theseus"] {
        let known = modrinth_db(&appdata.join(base).join("app.db"));
        for p in dirs(&appdata.join(base).join("profiles")) {
            let folder = p.file_name().unwrap_or_default().to_string_lossy().to_string();
            if let Some((_, name, version, loader)) = known.iter().find(|k| k.0 == folder) {
                push(out, "Modrinth App", name, version.clone(), loader.to_lowercase(), &p, "");
                continue;
            }
            let meta = json(&p.join("profile.json"));
            let m = meta.as_ref().map(|v| &v["metadata"]);
            let name = m.and_then(|m| m["name"].as_str()).map(str::to_string).unwrap_or_else(|| pretty_slug(&p.file_name().unwrap_or_default().to_string_lossy()));
            let version = m.and_then(|m| m["game_version"].as_str()).unwrap_or("").to_string();
            let loader = m.and_then(|m| m["loader"].as_str()).unwrap_or("vanilla").to_lowercase();
            push(out, "Modrinth App", &name, version, loader, &p, if meta.is_none() { "Version bitte im Profil wählen." } else { "" });
        }
    }
}

/// Lunar Client profiles (~/.lunarclient/profiles/<name>): version from the bundled modpack name.
/// OneClient (Polyfrost): every "cluster" is an instance with its own mods and worlds.
fn oneclient(appdata: &Path, out: &mut Vec<Candidate>) {
    for p in dirs(&appdata.join("Polyfrost").join("OneClient").join("clusters")) {
        let Some(v) = json(&p.join(".instance.json")) else { continue };
        let name = clean_name(v["name"].as_str().unwrap_or(""));
        let name = if name.is_empty() { p.file_name().unwrap_or_default().to_string_lossy().to_string() } else { name };
        let version = v["mc_version"].as_str().unwrap_or("").to_string();
        let loader = v["mc_loader"].as_str().unwrap_or("vanilla").to_lowercase();
        push(out, "OneClient", &format!("OneClient · {name}"), version, loader, &p,
            "OneClient-eigene Funktionen gibt es nur dort. Deine Mods (ausgeschaltete bleiben aus), Packs und Welten kommen mit.");
    }
}

fn lunar(home: &Path, out: &mut Vec<Candidate>) {
    for p in dirs(&home.join(".lunarclient").join("profiles")) {
        let name = p.file_name().unwrap_or_default().to_string_lossy().to_string();
        let mut version = String::new();
        for f in std::fs::read_dir(p.join("versions")).into_iter().flatten().flatten() {
            let n = f.file_name().to_string_lossy().to_string();
            if let Some(v) = n.strip_prefix("lunar-modpack-fabric-").and_then(|r| r.strip_suffix(".mrpack")) {
                version = v.into();
            }
        }
        push(out, "Lunar Client", &format!("Lunar · {}", pretty_slug(&name)), version, "fabric".into(), &p,
            "Lunar-eigene Mods (Lunar-Features) gibt es nur in Lunar. Deine Fabric-Mods, Packs und Einstellungen kommen mit.");
    }
}

pub fn scan() -> Vec<Candidate> {
    let mut out = Vec::new();
    let appdata = std::env::var_os("APPDATA").map(PathBuf::from);
    let home = std::env::var_os("USERPROFILE").or_else(|| std::env::var_os("HOME")).map(PathBuf::from);
    if let Some(a) = &appdata {
        official(a, &mut out);
        prism(&a.join("PrismLauncher"), "Prism Launcher", &mut out);
        prism(&a.join("MultiMC"), "MultiMC", &mut out);
        modrinth(a, &mut out);
        norisk(&a.join("norisk").join("NoRiskClientV3"), &mut out);
        atlauncher(&a.join("ATLauncher"), &mut out);
        oneclient(a, &mut out);
    }
    if let Some(h) = &home {
        curseforge(h, &mut out);
        lunar(h, &mut out);
    }
    out.truncate(120);
    out
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn readable_profile_names() {
        assert_eq!(pretty_slug("3-world"), "3 World");
        assert_eq!(pretty_slug("fabulously_optimized"), "Fabulously Optimized");
        assert_eq!(pretty_slug("1.21"), "1.21");
    }
    #[test]
    #[ignore]
    fn print_scan() {
        for c in scan() { println!("SCAN {} | {} | {} | {:?}", c.source, c.version, c.loader, c.content); }
    }

    #[test]
    fn copies_content_without_cheats() {
        let root = std::env::temp_dir().join(format!("obi-copy-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&root);
        let src = root.join("src");
        for d in ["mods", "resourcepacks/Faithful", "shaderpacks", "config/sodium", "saves/World/region", "saves/NoWorld"] {
            std::fs::create_dir_all(src.join(d)).unwrap();
        }
        for f in ["mods/sodium-fabric-0.6.0+mc1.21.4.jar", "mods/iris-fabric-1.8.1+mc1.21.4.jar", "mods/Wurst-Client-v7.46-MC1.21.4.jar",
            "resourcepacks/Faithful/pack.mcmeta", "resourcepacks/x.zip", "shaderpacks/BSL.zip", "options.txt", "servers.dat", "config/sodium/options.json",
            "mods/zoomify-2.14.jar.disabled", "saves/World/level.dat", "saves/World/region/r.0.0.mca", "saves/World/session.lock"] {
            std::fs::write(src.join(f), b"x").unwrap();
        }
        let c = content_of(&src, &[]);
        assert_eq!((c.mods, c.skipped, c.resourcepacks, c.shaderpacks, c.worlds, c.worlds_mb), (3, 1, 2, 1, 1, 1));
        assert_eq!(version_from_mods(&src), "1.21.4");
        let dst = root.join("dst");
        let out = copy_content(&src, &dst, false, &[]).unwrap();
        assert_eq!((out.mods, out.skipped, out.resourcepacks, out.shaderpacks, out.worlds), (3, 1, 2, 1, 0));
        assert!(dst.join("mods/zoomify-2.14.jar.disabled").is_file());
        assert!(dst.join("options.txt").is_file() && dst.join("servers.dat").is_file() && dst.join("config/sodium/options.json").is_file());
        assert!(dst.join("resourcepacks/Faithful/pack.mcmeta").is_file());
        assert!(!dst.join("mods/Wurst-Client-v7.46-MC1.21.4.jar").exists() && !dst.join("saves").exists());
        // with worlds: copied without the lock, a second copy never mixes into the first
        let out = copy_content(&src, &dst, true, &[]).unwrap();
        assert_eq!(out.worlds, 1);
        assert!(dst.join("saves/World/region/r.0.0.mca").is_file() && !dst.join("saves/World/session.lock").exists());
        assert!(!dst.join("saves/NoWorld").exists());
        copy_content(&src, &dst, true, &[]).unwrap();
        assert!(dst.join("saves/World (2)/level.dat").is_file());
        assert!(src.join("saves/World/session.lock").is_file()); // the old folder is untouched
        let _ = std::fs::remove_dir_all(&root);
    }

    #[test]
    fn leaves_the_old_clients_own_mods_behind() {
        use std::io::Write;
        let root = std::env::temp_dir().join(format!("obi-own-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&root);
        std::fs::create_dir_all(root.join("src/mods")).unwrap();
        let jar = |file: &str, json: &str| {
            let mut z = zip::ZipWriter::new(std::fs::File::create(root.join("src/mods").join(file)).unwrap());
            z.start_file("fabric.mod.json", zip::write::SimpleFileOptions::default()).unwrap();
            z.write_all(json.as_bytes()).unwrap();
            z.finish().unwrap();
        };
        jar("oneconfig.jar", r#"{"id":"oneconfig","provides":["oneconfigv1"],"authors":["Polyfrost"]}"#);
        jar("hud.jar", r#"{"id":"evergreenhud","authors":[{"name":"Polyfrost"}],"depends":{"oneconfig":"*"}}"#);
        jar("polydium.jar", r#"{"id":"polydium","provides":["sodium"],"authors":["someone"]}"#);
        jar("freelook.jar", r#"{"id":"freelook","authors":["other"],"depends":{"oneconfigv1":"*"}}"#); // cannot start without it
        jar("chain.jar", r#"{"id":"chain","depends":{"freelook":"*"}}"#);
        jar("sodium.jar", r#"{"id":"sodium","authors":["jelly"]}"#);
        jar("iris.jar", r#"{"id":"iris","depends":{"sodium":"*","minecraft":"1.21.11"}}"#); // sodium is still there
        jar("polytone.jar", "{\"id\":\"polytone\",\"description\":\"two\nlines\",\"authors\":[\"MehVahdJukaar\"]}");
        jar("sodium-extra.jar", r#"{"id":"sodium-extra","depends":{"sodium":"*"}}"#);
        jar("nrc.jar", r#"{"id":"nrc-core","authors":["NoRiskk"]}"#);
        jar("axolotl.jar", r#"{"id":"axolotlclient"}"#);
        jar("skies.jar", r#"{"id":"nicer-skies"}"#);
        jar("fancymenu.jar", r#"{"id":"fancymenu","depends":{"konkrete":"*"}}"#);
        jar("konkrete.jar", r#"{"id":"konkrete"}"#);
        jar("menu-addon.jar", r#"{"id":"menu-addon","depends":{"fancymenu":"*"}}"#); // cannot start without it
        std::fs::write(root.join("src/mods/unreadable.jar"), b"x").unwrap();
        let c = content_of(&root.join("src"), &[]);
        assert_eq!((c.mods, c.own, c.skipped), (9, 7, 0));
        let out = copy_content(&root.join("src"), &root.join("dst"), false, &[]).unwrap();
        assert_eq!((out.mods, out.own, out.switched_off), (9, 7, 4));
        let mut names: Vec<String> = std::fs::read_dir(root.join("dst/mods")).unwrap().flatten().map(|e| e.file_name().to_string_lossy().to_string()).collect();
        names.sort();
        assert_eq!(names, ["fancymenu.jar.disabled", "iris.jar", "konkrete.jar", "menu-addon.jar.disabled", "polytone.jar", "skies.jar.disabled", "sodium-extra.jar.disabled", "sodium.jar", "unreadable.jar"]);
        // a profile that was imported before: the same mods are switched off, nothing is deleted
        assert_eq!(tidy(&root.join("src")).unwrap(), 11);
        assert_eq!(std::fs::read_dir(root.join("src/mods")).unwrap().count(), 16);
        assert!(root.join("src/mods/oneconfig.jar.disabled").is_file() && root.join("src/mods/sodium.jar").is_file());
        assert_eq!(tidy(&root.join("src")).unwrap(), 0);
        // before every start: a mod goes off once, and stays on when you switch it on again
        let (on, off) = (root.join("src/mods/oneconfig.jar"), root.join("src/mods/oneconfig.jar.disabled"));
        std::fs::rename(&off, &on).unwrap();
        assert_eq!(tidy_once(&root.join("src")).unwrap(), ["oneconfig.jar"]);
        assert!(off.is_file());
        std::fs::rename(&off, &on).unwrap();
        assert!(tidy_once(&root.join("src")).unwrap().is_empty() && on.is_file());
        let _ = std::fs::remove_dir_all(&root);
    }

    /// Real folder: OBI_MODS_DIR=<game folder> cargo test print_plan -- --ignored --nocapture
    #[test]
    #[ignore]
    fn print_plan() {
        let jars = all_mods(Path::new(&std::env::var("OBI_MODS_DIR").unwrap()), &[]);
        for ((_, n), p) in jars.iter().zip(plan(&jars)) { if p != Plan::Take { println!("PLAN {p:?} {n}"); } }
        println!("PLAN total {}", jars.len());
    }

    #[test]
    fn oneclient_clusters() {
        let root = std::env::temp_dir().join(format!("obi-oneclient-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&root);
        let oc = root.join("Polyfrost/OneClient");
        let cl = oc.join("clusters/1.21.11 Fabric");
        for d in ["mods", "worlds/Insel"] {
            std::fs::create_dir_all(cl.join(d)).unwrap();
        }
        std::fs::create_dir_all(oc.join(".minecraft")).unwrap();
        std::fs::write(cl.join(".instance.json"), br#"{"name":"1.21.11 Fabric","mc_version":"1.21.11","mc_loader":"Fabric"}"#).unwrap();
        std::fs::write(cl.join("worlds/Insel/level.dat"), b"x").unwrap();
        std::fs::write(oc.join(".minecraft/options.txt"), b"fov:0.5").unwrap();
        std::fs::write(oc.join(".minecraft/servers.dat"), b"x").unwrap();
        let mut out = vec![];
        oneclient(&root, &mut out);
        assert_eq!(out.len(), 1);
        assert_eq!((out[0].version.as_str(), out[0].loader.as_str()), ("1.21.11", "fabric"));
        assert!(out[0].content.options && out[0].content.servers && out[0].content.worlds == 1);
        let dst = root.join("dst");
        let c = copy_content(&cl, &dst, true, &[]).unwrap();
        assert!(c.options && c.servers && c.worlds == 1 && dst.join("saves/Insel/level.dat").is_file());
        let _ = std::fs::remove_dir_all(&root);
    }

    #[test]
    fn norisk_database_json_and_played_folders() {
        let root = std::env::temp_dir().join(format!("obi-norisk-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&root);
        for d in ["meta/mod_cache", "data/profiles/pvp/saves/Welt", "data/profiles/noriskclient/new/mods/nrc-1.21.11-fabric", "data/profiles/leer"] {
            std::fs::create_dir_all(root.join(d)).unwrap();
        }
        for f in ["meta/mod_cache/sodium.jar", "meta/mod_cache/zoomify.jar", "data/profiles/pvp/saves/Welt/level.dat", "data/profiles/pvp/options.txt", "data/profiles/noriskclient/new/options.txt",
            "data/profiles/noriskclient/new/mods/nrc-1.21.11-fabric/noriskclient.jar"] {
            std::fs::write(root.join(f), b"x").unwrap();
        }
        // the columns of NoRisk's own migration 0002_profiles.sql, written in WAL mode while "NoRisk" is still open
        let db = rusqlite::Connection::open(root.join("meta/app.db")).unwrap();
        db.query_row("PRAGMA journal_mode=WAL", [], |_| Ok(())).unwrap();
        db.execute_batch(r#"CREATE TABLE profiles (id TEXT, name TEXT, path TEXT, game_version TEXT, loader TEXT, last_played INTEGER, group_name TEXT, use_shared_minecraft_folder INTEGER);
            CREATE TABLE profile_mods (profile_id TEXT, ordinal INTEGER, source TEXT, file_name_override TEXT, enabled INTEGER);
            INSERT INTO profiles VALUES ('a', 'PvP', 'pvp', '1.21.11', 'fabric', 5, NULL, 0), ('b', 'Boese', '../../x', '1.21.11', 'fabric', 1, NULL, 0);
            INSERT INTO profile_mods VALUES ('a', 0, '{"type":"modrinth","file_name":"sodium.jar"}', NULL, 1), ('a', 1, '{"type":"modrinth","file_name":"zoomify.jar"}', NULL, 0), ('a', 2, '{"type":"maven","coordinates":"a:b:c"}', NULL, 1);"#).unwrap();
        let mut out = vec![];
        norisk(&root, &mut out);
        assert_eq!(out.iter().map(|c| (c.name.as_str(), c.version.as_str(), c.loader.as_str(), c.content.mods)).collect::<Vec<_>>(),
            [("NoRisk · PvP", "1.21.11", "fabric", 2), ("NoRisk Client", "1.21.11", "fabric", 0)]);
        assert!(out[0].content.options && out[0].content.worlds == 1);
        let dst = root.join("dst");
        let c = copy_content(Path::new(&out[0].game_directory), &dst, true, &out[0].extra).unwrap();
        assert_eq!((c.mods, c.worlds), (2, 1));
        assert!(dst.join("mods/sodium.jar").is_file() && dst.join("mods/zoomify.jar.disabled").is_file());
        drop(db);
        // older launcher: profiles.json, with a folder the player chose himself
        std::fs::remove_file(root.join("meta/app.db")).unwrap();
        let own = root.join("eigen");
        std::fs::create_dir_all(own.join("profiles/groups/smp")).unwrap();
        std::fs::write(root.join("launcher_config.json"), serde_json::json!({ "custom_game_directory": own }).to_string()).unwrap();
        std::fs::write(root.join("profiles.json"), r#"[{"id":"c","name":"SMP","path":"smp","game_version":"1.21.4","loader":"fabric","group":"SMP","use_shared_minecraft_folder":true,"mods":[]}]"#).unwrap();
        let mut out = vec![];
        norisk(&root, &mut out);
        assert_eq!(out.len(), 1);
        assert!(out[0].version == "1.21.4" && Path::new(&out[0].game_directory).ends_with("eigen/profiles/groups/smp"));
        let _ = std::fs::remove_dir_all(&root);
    }

    #[test]
    fn store_launcher_atlauncher_and_modrinth_database() {
        let root = std::env::temp_dir().join(format!("obi-more-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&root);
        for d in [".minecraft", "ATLauncher/instances/Pack", "ModrinthApp/profiles/Fabulous"] {
            std::fs::create_dir_all(root.join(d)).unwrap();
        }
        std::fs::write(root.join(".minecraft/launcher_profiles.json"), r#"{"profiles":{}}"#).unwrap();
        std::fs::write(root.join(".minecraft/launcher_profiles_microsoft_store.json"), r#"{"profiles":{"x":{"name":"Fabric","lastVersionId":"fabric-loader-0.17.2-1.21.11"}}}"#).unwrap();
        std::fs::write(root.join("ATLauncher/instances/Pack/instance.json"), r#"{"id":"1.20.1","launcher":{"name":"Mein Pack","loaderVersion":{"type":"Forge","version":"47"}}}"#).unwrap();
        let db = rusqlite::Connection::open(root.join("ModrinthApp/app.db")).unwrap();
        db.execute_batch("CREATE TABLE profiles (path TEXT, name TEXT, game_version TEXT, mod_loader TEXT); INSERT INTO profiles VALUES ('Fabulous', 'Fabulously Optimized', '1.21.11', 'fabric')").unwrap();
        drop(db);
        let mut out = vec![];
        official(&root, &mut out);
        atlauncher(&root.join("ATLauncher"), &mut out);
        modrinth(&root, &mut out);
        assert_eq!(out.iter().map(|c| (c.name.as_str(), c.version.as_str(), c.loader.as_str())).collect::<Vec<_>>(),
            [("Fabric", "1.21.11", "fabric"), ("Mein Pack", "1.20.1", "forge"), ("Fabulously Optimized", "1.21.11", "fabric")]);
        let _ = std::fs::remove_dir_all(&root);
    }

    #[test]
    fn version_ids() {
        assert_eq!(parse_version_id("fabric-loader-0.16.9-1.21.4"), ("1.21.4".into(), "fabric".into()));
        assert_eq!(parse_version_id("quilt-loader-0.26.0-1.20.1"), ("1.20.1".into(), "quilt".into()));
        assert_eq!(parse_version_id("1.20.1-forge-47.2.0"), ("1.20.1".into(), "forge".into()));
        assert_eq!(parse_version_id("neoforge-21.1.77"), ("1.21.1".into(), "neoforge".into()));
        assert_eq!(parse_version_id("neoforge-21.0.10"), ("1.21".into(), "neoforge".into()));
        assert_eq!(parse_version_id("latest-release"), ("".into(), "vanilla".into()));
        assert_eq!(parse_version_id("1.21.11"), ("1.21.11".into(), "vanilla".into()));
    }
    #[test]
    fn prism_and_lunar_folders() {
        let root = std::env::temp_dir().join(format!("obi-import-{}", std::process::id()));
        let inst = root.join("Prism").join("instances").join("pvp");
        std::fs::create_dir_all(inst.join(".minecraft")).unwrap();
        std::fs::write(inst.join("instance.cfg"), "InstanceType=OneSix\nname=PvP Pack\n").unwrap();
        std::fs::write(inst.join("mmc-pack.json"), r#"{"components":[{"uid":"net.minecraft","version":"1.21.11"},{"uid":"net.fabricmc.fabric-loader","version":"0.16"}]}"#).unwrap();
        let lp = root.join(".lunarclient").join("profiles").join("fps");
        std::fs::create_dir_all(lp.join("versions")).unwrap();
        std::fs::write(lp.join("versions").join("lunar-modpack-fabric-1.21.11.mrpack"), "").unwrap();
        let mut out = Vec::new();
        prism(&root.join("Prism"), "Prism Launcher", &mut out);
        lunar(&root, &mut out);
        std::fs::remove_dir_all(&root).ok();
        assert_eq!(out.len(), 2);
        assert_eq!((out[0].name.as_str(), out[0].version.as_str(), out[0].loader.as_str()), ("PvP Pack", "1.21.11", "fabric"));
        assert!(out[0].game_directory.ends_with(".minecraft"));
        assert_eq!((out[1].name.as_str(), out[1].version.as_str()), ("Lunar · Fps", "1.21.11"));
    }
}
