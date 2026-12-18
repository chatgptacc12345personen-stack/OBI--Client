//! "Automatisch reparieren" after a crash: reads the output of the last game start (and the newest crash
//! report) and recognises known causes. Each finding names one fix that can be undone: switch a mod off
//! (renamed to .disabled), give the game more memory, or use Mojang's own Java. What is not recognised is
//! said honestly instead of guessed.
use serde::{Deserialize, Serialize};
use std::io::Read;
use std::path::{Path, PathBuf};

#[derive(Serialize, Deserialize, Clone, Debug, PartialEq)]
#[serde(tag = "kind", rename_all = "camelCase")]
pub enum Fix {
    /// rename mods/<file> to <file>.disabled
    DisableMod { file: String, name: String },
    /// set the profile's RAM (MB)
    Ram { from: u32, to: u32 },
    /// use Mojang's official Java runtime for this game instead of one found on the PC
    OfficialJava,
}

#[derive(Serialize, Clone, Debug, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct Finding {
    /// short code: missing-dependency, wrong-minecraft, incompatible, mixin, broken-jar, memory, java, unknown
    pub cause: String,
    /// the log line that shows it (redacted output from the game)
    pub evidence: String,
    pub fix: Option<Fix>,
}

/// A mod jar in the profile: file name, mod id and display name from fabric.mod.json.
#[derive(Clone, Debug, PartialEq)]
pub struct ModFile {
    pub file: String,
    pub id: String,
    pub name: String,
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
fn between<'a>(line: &'a str, from: usize, open: char, close: char) -> Option<&'a str> {
    let rest = &line[from..];
    let a = rest.find(open)? + 1;
    let b = rest[a..].find(close)? + a;
    Some(&rest[a..b])
}

fn mod_by_id<'a>(mods: &'a [ModFile], id: &str) -> Option<&'a ModFile> {
    mods.iter().find(|m| !m.id.is_empty() && m.id.eq_ignore_ascii_case(id))
}

fn disable(m: &ModFile) -> Option<Fix> {
    Some(Fix::DisableMod { file: m.file.clone(), name: m.name.clone() })
}

fn clip(s: &str) -> String {
    s.trim().chars().take(300).collect()
}

/// Recognises known causes in the game output. `ram` is the profile's RAM, `system_mb` the PC's memory.
pub fn diagnose(lines: &[String], mods: &[ModFile], ram: u32, system_mb: u64) -> Vec<Finding> {
    let mut out: Vec<Finding> = vec![];
    let add = |f: Finding, out: &mut Vec<Finding>| {
        if !out.iter().any(|o| o.fix.is_some() && o.fix == f.fix) && out.len() < 8 {
            out.push(f);
        }
    };
    for line in lines {
        let l = line.as_str();
        // Fabric: "- Mod 'Name' (modid) 1.2 requires any version of fabric-api, which is missing!"
        // and "... requires version 1.21.4 of minecraft, but only the wrong version is present: 1.21.11!"
        if let Some(i) = l.find("Mod '") {
            if l.contains(" requires ") || l.contains(" is incompatible with ") || l.contains(" breaks ") {
                if let Some(id) = between(l, i, '(', ')') {
                    let cause = if l.contains("which is missing") {
                        "missing-dependency"
                    } else if l.contains("of minecraft") {
                        "wrong-minecraft"
                    } else {
                        "incompatible"
                    };
                    if let Some(m) = mod_by_id(mods, id) {
                        add(Finding { cause: cause.into(), evidence: clip(l), fix: disable(m) }, &mut out);
                    }
                }
            }
        }
        // Mixin failures name the mod: "Mixin apply for mod modid failed" / "... from mod modid ..."
        for key in ["Mixin apply for mod ", "from mod "] {
            if let Some(i) = l.find(key) {
                if !l.contains("Mixin") && key == "from mod " {
                    continue;
                }
                let id: String = l[i + key.len()..].chars().take_while(|c| c.is_ascii_alphanumeric() || *c == '_' || *c == '-').collect();
                if let Some(m) = mod_by_id(mods, &id) {
                    add(Finding { cause: "mixin".into(), evidence: clip(l), fix: disable(m) }, &mut out);
                }
            }
        }
        // a broken jar in the mods folder
        if l.contains("ZipException") || l.contains("zip END header not found") || l.contains("invalid LOC header") || l.contains("Error reading mod file") {
            if let Some(m) = mods.iter().find(|m| l.contains(&m.file)) {
                add(Finding { cause: "broken-jar".into(), evidence: clip(l), fix: disable(m) }, &mut out);
            }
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
            add(Finding { cause: "memory".into(), evidence: clip(l), fix }, &mut out);
        }
        if l.contains("UnsupportedClassVersionError") || l.contains("compiled by a more recent version of the Java Runtime")
            || l.contains("A fatal error has been detected by the Java Runtime Environment") || l.contains("Error: could not open `")
        {
            add(Finding { cause: "java".into(), evidence: clip(l), fix: Some(Fix::OfficialJava) }, &mut out);
        }
    }
    out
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

/// Applies a fix to the mods folder; RAM and Java are changed by the caller (config / flag file).
pub fn apply_mod_fix(mods: &Path, fix: &Fix, undo: bool) -> Result<(), String> {
    match fix {
        Fix::DisableMod { file, .. } => onyx_game_launcher::mods::set_enabled(mods, file, undo),
        _ => Ok(()),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn mods() -> Vec<ModFile> {
        vec![
            ModFile { file: "sodium-0.6.jar".into(), id: "sodium".into(), name: "Sodium".into() },
            ModFile { file: "oldmod-1.0.jar".into(), id: "oldmod".into(), name: "Old Mod".into() },
            ModFile { file: "broken.jar".into(), id: "".into(), name: "broken".into() },
        ]
    }

    #[test]
    fn recognises_known_causes() {
        let lines: Vec<String> = [
            "[main/ERROR]: Incompatible mods found!",
            "\t - Mod 'Old Mod' (oldmod) 1.0 requires version 1.21.4 of minecraft, but only the wrong version is present: 1.21.11!",
            "\t - Mod 'Sodium' (sodium) 0.6 requires any version of fabric-api, which is missing!",
            "java.util.zip.ZipException: zip END header not found (mods/broken.jar)",
            "java.lang.OutOfMemoryError: Java heap space",
            "Exception: something nobody knows",
        ].iter().map(|s| s.to_string()).collect();
        let f = diagnose(&lines, &mods(), 4096, 16384);
        let causes: Vec<&str> = f.iter().map(|x| x.cause.as_str()).collect();
        assert_eq!(causes, vec!["wrong-minecraft", "missing-dependency", "broken-jar", "memory"]);
        assert_eq!(f[0].fix, Some(Fix::DisableMod { file: "oldmod-1.0.jar".into(), name: "Old Mod".into() }));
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
    fn mixin_failure_names_the_mod() {
        let l = vec!["Mixin apply for mod sodium failed sodium.mixins.json:Foo from mod sodium -> net.minecraft.Bar".to_string()];
        let f = diagnose(&l, &mods(), 4096, 16384);
        assert_eq!(f.len(), 1);
        assert_eq!(f[0].cause, "mixin");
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
