//! Repair after a crash: reads the output of the last game start (and the newest crash report), recognises
//! known causes and changes one thing per round. A crash while the game is starting is repaired and started
//! again by itself (at most MAX_ROUNDS times); later crashes only when the player asks. Everything can be
//! taken back: mods are switched off, never deleted. What is not recognised is said honestly, not guessed.
use onyx_game_launcher::mod_updates;
use serde::{Deserialize, Serialize};
use std::io::Read;
use std::path::{Path, PathBuf};

pub const MAX_ROUNDS: usize = 3;

#[derive(Serialize, Deserialize, Clone, Debug, PartialEq)]
#[serde(tag = "kind", rename_all = "camelCase")]
pub enum Fix {
    /// rename mods/<file> to <file>.disabled
    DisableMod { file: String, name: String },
    /// set the profile's RAM (MB)
    Ram { from: u32, to: u32 },
    /// use Mojang's official Java runtime for this game instead of one found on the PC
    OfficialJava,
    /// bring all mods to versions that fit and get what is missing
    UpdateMods,
    /// one mod back to the version before the last update
    RestoreMod { file: String, name: String },
    /// the whole last mod update back
    UndoUpdate,
}

#[derive(Serialize, Clone, Debug, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct Finding {
    /// short code: missing-dependency, wrong-minecraft, incompatible, mixin, entrypoint, broken-jar, memory, java
    pub cause: String,
    /// the log line that shows it (redacted output from the game)
    pub evidence: String,
    /// name of the mod it is about ("" = none)
    pub name: String,
    pub fix: Option<Fix>,
}

/// One repair round: what was wrong and what was changed.
#[derive(Serialize, Clone, Debug, Default)]
#[serde(rename_all = "camelCase")]
pub struct Round {
    pub cause: String,
    pub evidence: String,
    pub name: String,
    pub fixes: Vec<Fix>,
    /// what the mod update of this round did
    pub report: Option<mod_updates::Report>,
}

/// What the start field shows. state: working, restarting, fixed, ready (repaired by hand, not started yet),
/// stuck (still crashes) or unknown (no known cause, nothing changed)
#[derive(Serialize, Clone, Debug, Default)]
#[serde(rename_all = "camelCase")]
pub struct Run {
    pub profile_id: String,
    pub state: String,
    pub rounds: Vec<Round>,
    /// the cause that is left when it could not be repaired
    pub left: Option<Finding>,
}

/// A mod jar in the profile: file name, mod id and display name from fabric.mod.json.
#[derive(Clone, Debug, PartialEq)]
pub struct ModFile {
    pub file: String,
    pub id: String,
    pub name: String,
}
impl ModFile {
    fn own(&self) -> bool {
        self.file.eq_ignore_ascii_case(crate::cosmetics::MOD_FILE)
    }
}

pub fn mod_files(mods: &Path) -> Vec<ModFile> {
    let mut out = vec![];
    for e in std::fs::read_dir(mods).into_iter().flatten().flatten().take(1000) {
        let file = e.file_name().to_string_lossy().to_string();
        if !file.to_ascii_lowercase().ends_with(".jar") || !e.path().is_file() {
            continue;
        }
        let meta = std::fs::File::open(e.path()).ok().and_then(|f| zip::ZipArchive::new(f).ok()).and_then(|mut z| {
            let mut s = String::new();
            z.by_name("fabric.mod.json").ok()?.take(256 * 1024).read_to_string(&mut s).ok()?;
            serde_json::from_str::<serde_json::Value>(&s).ok()
        });
        let id = meta.as_ref().and_then(|m| m["id"].as_str()).unwrap_or("").to_string();
        let name = meta.as_ref().and_then(|m| m["name"].as_str()).map(String::from).unwrap_or_else(|| file.trim_end_matches(".jar").to_string());
        out.push(ModFile { file, id, name });
    }
    out
}

/// Text between the first pair of `open`/`close` after `from` in `line`.
fn between(line: &str, from: usize, open: char, close: char) -> Option<&str> {
    let rest = &line[from..];
    let a = rest.find(open)? + 1;
    let b = rest[a..].find(close)? + a;
    Some(&rest[a..b])
}

fn mod_by_id<'a>(mods: &'a [ModFile], id: &str) -> Option<&'a ModFile> {
    mods.iter().find(|m| !m.id.is_empty() && m.id.eq_ignore_ascii_case(id))
}

fn clip(s: &str) -> String {
    let s = s.trim().trim_start_matches("<log4j:Message>").trim_start_matches("<log4j:Throwable>").trim_start_matches("<![CDATA[");
    s.trim_end_matches("</log4j:Message>").trim_end_matches("]]>").trim_start_matches("- ").chars().take(300).collect()
}

/// The game has finished loading; a crash after this is not a start crash.
pub fn loaded(line: &str) -> bool {
    ["Sound engine started", "Error starting SoundSystem", "Starting integrated minecraft server", "Connecting to "].iter().any(|k| line.contains(k))
}

/// Recognises known causes in the game output. `ram` is the profile's RAM, `system_mb` the PC's memory.
pub fn diagnose(lines: &[String], mods: &[ModFile], ram: u32, system_mb: u64) -> Vec<Finding> {
    let mut out: Vec<Finding> = vec![];
    fn add(out: &mut Vec<Finding>, cause: &str, line: &str, m: Option<&ModFile>, fix: Option<Fix>) {
        // OBI's own mod comes back with every start, switching it off would change nothing
        let fix = fix.or_else(|| m.filter(|m| !m.own()).map(|m| Fix::DisableMod { file: m.file.clone(), name: m.name.clone() }));
        let f = Finding { cause: cause.into(), evidence: clip(line), name: m.map(|m| m.name.clone()).unwrap_or_default(), fix };
        if !out.iter().any(|o| o.fix == f.fix && o.name == f.name) && out.len() < 20 {
            out.push(f);
        }
    }
    // Warnings name mods all the time without anything being wrong ("@Mixin target ... was not found ... from mod x"),
    // only errors count. The level stands in the line before the message (log4j XML) or in it ("[main/WARN]").
    let mut harmless = false;
    for line in lines {
        let l = line.as_str();
        if l.contains("<log4j:Event") {
            harmless = ["WARN", "INFO", "DEBUG", "TRACE"].iter().any(|v| l.contains(&format!("level=\"{v}\"")));
            continue;
        }
        if l.contains("</log4j:Event>") {
            harmless = false;
        } else if ["/WARN]", "/INFO]", "/DEBUG]"].iter().any(|v| l.contains(v)) {
            harmless = true;
        } else if l.contains("/ERROR]") || l.contains("/FATAL]") {
            harmless = false;
        }
        if l.contains("java.lang.OutOfMemoryError") || l.contains("Could not reserve enough space for object heap") {
            let max = ((system_mb as f64 * 0.6) as u32 / 512 * 512).max(ram);
            let to = (ram + 2048).min(max).min(16384);
            let fix = if l.contains("Could not reserve") {
                // the PC cannot give that much: less, not more
                Some(Fix::Ram { from: ram, to: (ram / 2).max(2048).min(ram) }).filter(|f| matches!(f, Fix::Ram { from, to } if to < from))
            } else {
                Some(Fix::Ram { from: ram, to }).filter(|f| matches!(f, Fix::Ram { from, to } if to > from))
            };
            add(&mut out, "memory", l, None, fix);
        }
        if harmless {
            continue;
        }
        // Fabric: "- Mod 'Name' (modid) 1.2 requires any version of fabric-api, which is missing!"
        // and "... requires version 1.21.4 of 'Minecraft' (minecraft), but only the wrong version is present: 1.21.11!"
        if let Some(i) = l.find("Mod '") {
            if l.contains(" requires ") || l.contains(" is incompatible with ") || l.contains(" breaks ") {
                let needs = l.split(" requires ").nth(1).unwrap_or("");
                let cause = if l.contains("missing") {
                    "missing-dependency"
                } else if needs.contains("of minecraft") || needs.contains("(minecraft)") {
                    "wrong-minecraft"
                } else {
                    "incompatible"
                };
                if let Some(m) = between(l, i, '(', ')').and_then(|id| mod_by_id(mods, id)) {
                    add(&mut out, cause, l, Some(m), None);
                }
            }
        }
        // "Could not execute entrypoint stage 'client' due to errors, provided by 'modid' at '...'"
        if let Some(i) = l.find("entrypoint").and_then(|i| l[i..].find("provided by '").map(|k| i + k)) {
            if let Some(m) = between(l, i, '\'', '\'').and_then(|id| mod_by_id(mods, id)) {
                add(&mut out, "entrypoint", l, Some(m), None);
            }
        }
        // Mixin failures name the mod: "Mixin apply for mod modid failed" / "... from mod modid ..."
        for key in ["Mixin apply for mod ", "from mod "] {
            if let Some(i) = l.find(key).filter(|_| l.to_ascii_lowercase().contains("mixin")) {
                let id: String = l[i + key.len()..].chars().take_while(|c| c.is_ascii_alphanumeric() || *c == '_' || *c == '-').collect();
                if let Some(m) = mod_by_id(mods, &id) {
                    add(&mut out, "mixin", l, Some(m), None);
                }
            }
        }
        // a broken jar in the mods folder
        if l.contains("ZipException") || l.contains("zip END header not found") || l.contains("invalid LOC header") || l.contains("Error reading mod file") {
            if let Some(m) = mods.iter().find(|m| l.contains(&m.file)) {
                add(&mut out, "broken-jar", l, Some(m), None);
            }
        }
        if l.contains("UnsupportedClassVersionError") || l.contains("compiled by a more recent version of the Java Runtime")
            || l.contains("A fatal error has been detected by the Java Runtime Environment") || l.contains("Error: could not open `")
        {
            add(&mut out, "java", l, None, Some(Fix::OfficialJava));
        }
    }
    out
}

/// What the rounds of one start have already tried.
#[derive(Default)]
pub struct Tried {
    pub update: bool,
    /// the mods were updated right before this start
    pub fresh_update: bool,
    pub disabled: bool,
    pub undone: bool,
}

/// The next change for these findings: the gentlest one first. Several fixes only when Fabric itself lists
/// several mods that cannot start. None = nothing known is left to try.
/// `updates`: mods may be updated here; `official`: the game already uses Mojang's Java.
pub fn plan(findings: &[Finding], game: &Path, tried: &Tried, updates: bool, official: bool) -> Option<(Finding, Vec<Fix>)> {
    let list = |f: &Finding| matches!(f.cause.as_str(), "missing-dependency" | "wrong-minecraft" | "incompatible");
    // other versions of the mods solve these; not after switching one off, that could bring it back
    if updates && !tried.update && !tried.disabled {
        if let Some(f) = findings.iter().find(|f| list(f)) {
            return Some((f.clone(), vec![Fix::UpdateMods]));
        }
    }
    // the mod that crashed was updated: its old version worked
    for f in findings.iter().filter(|f| matches!(f.cause.as_str(), "mixin" | "entrypoint" | "incompatible")) {
        if let Some(Fix::DisableMod { file, name }) = &f.fix {
            if mod_updates::can_restore(game, file) {
                return Some((f.clone(), vec![Fix::RestoreMod { file: file.clone(), name: name.clone() }]));
            }
        }
    }
    if updates && !tried.update && !tried.disabled {
        if let Some(f) = findings.iter().find(|f| matches!(f.cause.as_str(), "mixin" | "entrypoint")) {
            return Some((f.clone(), vec![Fix::UpdateMods]));
        }
    }
    let usable = |f: &&Finding| f.fix.is_some() && !(official && f.fix == Some(Fix::OfficialJava));
    if let Some(first) = findings.iter().find(|f| list(f) && usable(f)) {
        return Some((first.clone(), findings.iter().filter(|f| list(f)).filter_map(|f| f.fix.clone()).collect()));
    }
    if let Some(f) = findings.iter().find(usable) {
        return Some((f.clone(), f.fix.clone().into_iter().collect()));
    }
    // nothing known, but the mods are new since this start
    (tried.fresh_update && !tried.undone && mod_updates::state(game).last_change.is_some()).then(|| {
        (Finding { cause: "after-update".into(), evidence: String::new(), name: String::new(), fix: None }, vec![Fix::UndoUpdate])
    })
}

/// Newest crash report written after `since` (unix seconds), as lines.
pub fn crash_report(game: &Path, since: u64) -> Vec<String> {
    let mut newest: Option<(u64, PathBuf)> = None;
    for e in std::fs::read_dir(game.join("crash-reports")).into_iter().flatten().flatten() {
        let t = e.metadata().ok().and_then(|m| m.modified().ok()).and_then(|t| t.duration_since(std::time::UNIX_EPOCH).ok()).map(|d| d.as_secs()).unwrap_or(0);
        if t >= since && newest.as_ref().is_none_or(|(n, _)| t > *n) {
            newest = Some((t, e.path()));
        }
    }
    newest.and_then(|(_, p)| std::fs::read_to_string(p).ok()).map(|s| s.lines().take(4000).map(String::from).collect()).unwrap_or_default()
}

/// Applies a fix to the mods folder; RAM, Java and mod updates are done by the caller.
pub fn apply_mod_fix(game: &Path, fix: &Fix, undo: bool) -> Result<(), String> {
    match fix {
        Fix::DisableMod { file, .. } => onyx_game_launcher::mods::set_enabled(&game.join("mods"), file, undo),
        Fix::RestoreMod { file, .. } => mod_updates::restore(game, file, undo),
        Fix::UpdateMods if undo => mod_updates::undo(game),
        Fix::UndoUpdate if !undo => mod_updates::undo(game),
        _ => Ok(()),
    }
}

/// Physical memory of this PC in MB (Windows API, no extra crate); 8 GB if unknown.
pub fn system_mb() -> u64 {
    #[cfg(windows)]
    {
        #[repr(C)]
        struct MemoryStatusEx {
            length: u32,
            load: u32,
            total_phys: u64,
            avail_phys: u64,
            total_page: u64,
            avail_page: u64,
            total_virtual: u64,
            avail_virtual: u64,
            avail_ext_virtual: u64,
        }
        #[link(name = "kernel32")]
        extern "system" {
            fn GlobalMemoryStatusEx(buffer: *mut MemoryStatusEx) -> i32;
        }
        let mut m = MemoryStatusEx { length: std::mem::size_of::<MemoryStatusEx>() as u32, load: 0, total_phys: 0, avail_phys: 0, total_page: 0, avail_page: 0, total_virtual: 0, avail_virtual: 0, avail_ext_virtual: 0 };
        // SAFETY: m is a correctly sized, initialised MEMORYSTATUSEX with dwLength set, as the API requires.
        if unsafe { GlobalMemoryStatusEx(&mut m) } != 0 && m.total_phys > 0 {
            return m.total_phys / (1024 * 1024);
        }
    }
    8192
}

#[cfg(test)]
mod tests {
    use super::*;

    fn m(file: &str, id: &str, name: &str) -> ModFile {
        ModFile { file: file.into(), id: id.into(), name: name.into() }
    }
    fn mods() -> Vec<ModFile> {
        vec![m("sodium-0.6.jar", "sodium", "Sodium"), m("oldmod-1.0.jar", "oldmod", "Old Mod"), m("broken.jar", "", "broken"), m("obi-cosmetics.jar", "obi-cosmetics", "OBI")]
    }
    fn find(lines: &[&str]) -> Vec<Finding> {
        diagnose(&lines.iter().map(|s| s.to_string()).collect::<Vec<_>>(), &mods(), 4096, 16384)
    }
    fn off(file: &str, name: &str) -> Fix {
        Fix::DisableMod { file: file.into(), name: name.into() }
    }

    #[test]
    fn recognises_known_causes() {
        let f = find(&[
            "[main/ERROR]: Incompatible mods found!",
            "\t - Mod 'Old Mod' (oldmod) 1.0 requires version 1.21.4 of 'Minecraft' (minecraft), but only the wrong version is present: 1.21.11!",
            "\t - Mod 'Sodium' (sodium) 0.6 requires any version of fabric-api, which is missing!",
            "java.util.zip.ZipException: zip END header not found (mods/broken.jar)",
            "java.lang.OutOfMemoryError: Java heap space",
            "Exception: something nobody knows",
        ]);
        let causes: Vec<&str> = f.iter().map(|x| x.cause.as_str()).collect();
        assert_eq!(causes, vec!["wrong-minecraft", "missing-dependency", "broken-jar", "memory"]);
        assert_eq!(f[0].fix, Some(off("oldmod-1.0.jar", "Old Mod")));
        assert_eq!(f[0].name, "Old Mod");
        assert_eq!(f[3].fix, Some(Fix::Ram { from: 4096, to: 6144 }));
    }

    #[test]
    fn memory_is_not_raised_past_the_pc_and_java_errors_get_mojangs_java() {
        let oom = vec!["java.lang.OutOfMemoryError: Java heap space".to_string()];
        assert_eq!(diagnose(&oom, &[], 4096, 6000)[0].fix, None); // 60 % of 6 GB is less than 4 GB
        let reserve = vec!["Error occurred during initialization of VM: Could not reserve enough space for object heap".to_string()];
        assert_eq!(diagnose(&reserve, &[], 8192, 8000)[0].fix, Some(Fix::Ram { from: 8192, to: 4096 }));
        let java = vec!["java.lang.UnsupportedClassVersionError: net/minecraft/client/main/Main has been compiled by a more recent version of the Java Runtime".to_string()];
        assert_eq!(diagnose(&java, &[], 4096, 16384)[0].fix, Some(Fix::OfficialJava));
        assert!(diagnose(&["all fine".to_string()], &mods(), 4096, 16384).is_empty());
    }

    #[test]
    fn crashes_name_the_mod_but_warnings_do_not_count() {
        let f = find(&["Mixin apply for mod sodium failed sodium.mixins.json:Foo from mod sodium -> net.minecraft.Bar"]);
        assert_eq!((f.len(), f[0].cause.as_str()), (1, "mixin"));
        let f = find(&["java.lang.RuntimeException: Could not execute entrypoint stage 'client' due to errors, provided by 'oldmod' at 'a.b.C'!"]);
        assert_eq!((f[0].cause.as_str(), f[0].name.as_str()), ("entrypoint", "Old Mod"));
        // as the game writes it: a warning in every healthy start
        assert!(find(&[
            "  <log4j:Event logger=\"mixin\" timestamp=\"1\" level=\"WARN\" thread=\"main\">",
            "    <log4j:Message><![CDATA[@Mixin target a.B was not found sodium.mixins.json:C from mod sodium]]></log4j:Message>",
            "  </log4j:Event>",
        ]).is_empty());
        // a real failed start (Fabric Loader 0.20.1): the reason stands in an error block after an INFO event
        let f = find(&[
            "  <log4j:Event logger=\"FabricLoader/Resolution\" timestamp=\"1\" level=\"INFO\" thread=\"main\">",
            "    <log4j:Message><![CDATA[Fix: add [add:fabric-api 1 ([(-∞,∞)])], remove [], replace []]]></log4j:Message>",
            "  </log4j:Event>",
            "  <log4j:Event logger=\"FabricLoader\" timestamp=\"2\" level=\"ERROR\" thread=\"main\">",
            "    <log4j:Message><![CDATA[Incompatible mods found!]]></log4j:Message>",
            "\t - Mod 'Old Mod' (oldmod) 1.0.0 requires any version of fabric-api, which is missing!",
            "]]></log4j:Throwable>",
        ]);
        assert_eq!((f.len(), f[0].cause.as_str()), (1, "missing-dependency"));
        assert_eq!(f[0].evidence, "Mod 'Old Mod' (oldmod) 1.0.0 requires any version of fabric-api, which is missing!");
        // OBI's own mod is named, not switched off
        let f = find(&["Mixin apply for mod obi-cosmetics failed"]);
        assert_eq!((f[0].name.as_str(), f[0].fix.clone()), ("OBI", None));
    }

    #[test]
    fn plans_the_gentlest_change_first() {
        let game = tempfile::tempdir().unwrap();
        let g = game.path();
        let f = find(&["Mod 'Old Mod' (oldmod) 1.0 requires any version of x, which is missing!", "Mod 'Sodium' (sodium) 1 requires any version of y, which is missing!"]);
        let mut tried = Tried::default();
        assert_eq!(plan(&f, g, &tried, true, false).unwrap().1, vec![Fix::UpdateMods]);
        let both = vec![off("oldmod-1.0.jar", "Old Mod"), off("sodium-0.6.jar", "Sodium")];
        assert_eq!(plan(&f, g, &tried, false, false).unwrap().1, both); // updates off
        tried.update = true;
        assert_eq!(plan(&f, g, &tried, true, false).unwrap().1, both);
        let java = find(&["UnsupportedClassVersionError"]);
        assert_eq!(plan(&java, g, &tried, true, false).unwrap().1, vec![Fix::OfficialJava]);
        assert!(plan(&java, g, &tried, true, true).is_none()); // already in use
        tried.fresh_update = true;
        assert!(plan(&[], g, &tried, true, false).is_none()); // nothing to take back
    }
}
