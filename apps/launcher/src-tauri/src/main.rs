#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]
use serde::{Deserialize, Serialize};
use std::{io::Write, path::PathBuf};
use tauri::{Emitter, Manager};
mod ai;
mod community;
mod cosmetics;
mod import;
mod items;
mod preset;
mod repair;
mod social;

#[derive(Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", deny_unknown_fields)]
struct Profile {
    id: String,
    name: String,
    version: String,
    loader: String,
    ram: u32,
    jvm_args: Vec<String>,
    /// Optional per-profile game directory (saves, mods, options). Empty = ONYX default.
    #[serde(default)]
    game_directory: String,
}
#[derive(Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", deny_unknown_fields)]
struct Settings {
    language: String,
    accent: String,
    animations: bool,
    blur: bool,
    game_directory: String,
    ram: u32,
    launch_behavior: String,
    /// Background world on Home (scene name). Empty = default.
    #[serde(default)]
    world: String,
    /// Optional local Studio AI (background download + on-demand loading). Default on.
    #[serde(default = "default_true")]
    ai_enabled: bool,
    /// Community chat server origin ("http(s)://host[:port]"). Empty = not set.
    #[serde(default)]
    community_server: String,
    /// Launcher look (see UI_STYLES in shared-types). Default "obsidian".
    #[serde(default = "default_ui_style")]
    ui_style: String,
    /// Bring the mods to the newest fitting version before a start. Default on.
    #[serde(default = "default_true")]
    mod_updates: bool,
}
fn default_true() -> bool {
    true
}
fn default_ui_style() -> String {
    "obsidian".into()
}
const UI_STYLES: [&str; 6] = ["obsidian", "carbon", "nebula", "crystal", "block", "contrast"];
#[derive(Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", deny_unknown_fields)]
struct Config {
    schema_version: u32,
    active_profile: String,
    profiles: Vec<Profile>,
    settings: Settings,
}
impl Config {
    fn validate(&self) -> Result<(), String> {
        if self.schema_version != 1 || self.profiles.is_empty() || self.profiles.len() > 100 {
            return Err("Invalid configuration schema".into());
        }
        let mut ids = std::collections::HashSet::new();
        for p in &self.profiles {
            if p.id.is_empty()
                || p.id.len() > 64
                || !p.id.bytes().all(|b| b.is_ascii_alphanumeric() || b == b'-')
                || !ids.insert(&p.id)
                || p.name.trim().is_empty()
                || p.name.chars().count() > 80
                || p.version.len() > 100
                || (!p.version.is_empty()
                    && onyx_game_launcher::safe_join(std::path::Path::new("versions"), &p.version)
                        .is_err())
                || !matches!(p.loader.as_str(), "vanilla" | "fabric" | "quilt" | "neoforge" | "forge")
                || !(1024..=32768).contains(&p.ram)
                || p.jvm_args.len() > 64
                || p.jvm_args.iter().any(|a| {
                    a.len() > 1024
                        || !(a.starts_with("-XX:") || a.starts_with("-D"))
                        || a.contains(['\r', '\n', '\0'])
                })
            {
                return Err("Invalid profile".into());
            }
            validate_directory(&p.game_directory)?;
        }
        if !ids.contains(&self.active_profile) {
            return Err("Active profile missing".into());
        }
        let s = &self.settings;
        if !matches!(s.language.as_str(), "de" | "en")
            || s.accent.len() != 7
            || !s.accent.starts_with('#')
            || !s.accent[1..].bytes().all(|b| b.is_ascii_hexdigit())
            || !(1024..=32768).contains(&s.ram)
            || !matches!(s.launch_behavior.as_str(), "keep" | "hide")
            || s.world.len() > 40
            || !s.world.chars().all(|c| c.is_ascii_alphanumeric() || c == ' ')
            || !community::valid_server_url(&s.community_server)
            || !UI_STYLES.contains(&s.ui_style.as_str())
        {
            return Err("Invalid settings".into());
        }
        validate_directory(&s.game_directory)
    }
}
/// Accepts "" (default) or a local absolute path without parent components or UNC prefix.
fn validate_directory(dir: &str) -> Result<(), String> {
    if dir.is_empty() {
        return Ok(());
    }
    let path = PathBuf::from(dir);
    if dir.len() > 260
        || !path.is_absolute()
        || dir.starts_with("\\\\")
        || dir.contains('\0')
        || path
            .components()
            .any(|c| matches!(c, std::path::Component::ParentDir))
    {
        return Err("Use a local absolute game directory".into());
    }
    onyx_game_launcher::safe_join(&path, "profiles")?;
    Ok(())
}
/// Shared install root (versions, libraries, assets, runtimes) and the profile's game directory.
fn game_paths(
    app: &tauri::AppHandle,
    config: &Config,
    profile: &Profile,
) -> Result<(PathBuf, PathBuf), String> {
    let root = if config.settings.game_directory.is_empty() {
        data(app)?.join("games")
    } else {
        PathBuf::from(&config.settings.game_directory)
    };
    let game = if profile.game_directory.is_empty() {
        onyx_game_launcher::safe_join(&root, &format!("profiles/{}", profile.id))?
    } else {
        PathBuf::from(&profile.game_directory)
    };
    Ok((root, game))
}
#[derive(Default)]
struct State {
    config_lock: tokio::sync::Mutex<()>,
    install_lock: tokio::sync::Mutex<()>,
    auth_lock: tokio::sync::Mutex<()>,
    session: tokio::sync::Mutex<Option<onyx_authentication::Session>>,
    friends: tokio::sync::Mutex<social::Friends>,
    auth_cancel: tokio::sync::Mutex<Option<tokio::sync::oneshot::Sender<()>>>,
    /// output of the last game start (unix start time, lines) for "Automatisch reparieren"
    last_run: std::sync::Mutex<(u64, Vec<String>)>,
    /// that start got past loading (a crash afterwards is not a start crash)
    loaded: std::sync::atomic::AtomicBool,
    /// what the repair did, for the start field
    repair: std::sync::Mutex<repair::Run>,
}
fn now_secs() -> u64 {
    std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH).map(|d| d.as_secs()).unwrap_or(0)
}
fn data(app: &tauri::AppHandle) -> Result<PathBuf, String> {
    if let Ok(exe) = std::env::current_exe() {
        if let Some(dir) = exe.parent() {
            if dir.join("portable.flag").is_file() {
                return Ok(dir.join("ONYX-data"));
            }
        }
    }
    app.path().app_data_dir().map_err(|e| e.to_string())
}
fn read(app: &tauri::AppHandle) -> Result<Option<Config>, String> {
    let path = data(app)?.join("config.json");
    read_config_path(&path)
}
fn read_config_path(path: &std::path::Path) -> Result<Option<Config>, String> {
    if !path.exists() {
        return Ok(None);
    }
    let bytes = std::fs::read(path).map_err(|e| e.to_string())?;
    if bytes.len() > 1024 * 1024 {
        return Err("Configuration exceeds size limit".into());
    }
    let c: Config = serde_json::from_slice(&bytes).map_err(|_| {
        "Configuration damaged. Original file preserved; inspect config.json in app data."
    })?;
    c.validate()?;
    Ok(Some(c))
}
#[tauri::command]
async fn load_config(
    app: tauri::AppHandle,
    state: tauri::State<'_, State>,
) -> Result<Option<Config>, String> {
    let _guard = state.config_lock.lock().await;
    read(&app)
}
#[tauri::command]
async fn save_config(
    app: tauri::AppHandle,
    state: tauri::State<'_, State>,
    config: Config,
) -> Result<(), String> {
    config.validate()?;
    let _guard = state.config_lock.lock().await;
    let dir = data(&app)?;
    persist_config(&dir, &config)
}
fn persist_config(dir: &std::path::Path, config: &Config) -> Result<(), String> {
    config.validate()?;
    std::fs::create_dir_all(&dir).map_err(|e| e.to_string())?;
    let mut file = tempfile::NamedTempFile::new_in(&dir).map_err(|e| e.to_string())?;
    let bytes = serde_json::to_vec_pretty(&config).map_err(|e| e.to_string())?;
    file.write_all(&bytes).map_err(|e| e.to_string())?;
    file.as_file().sync_all().map_err(|e| e.to_string())?;
    file.persist(dir.join("config.json"))
        .map_err(|e| e.to_string())?;
    Ok(())
}
/// Portable copies update by replacing the folder, so the in-app updater stays off there.
#[tauri::command]
fn portable() -> bool {
    std::env::current_exe()
        .ok()
        .and_then(|exe| exe.parent().map(|d| d.join("portable.flag").is_file()))
        .unwrap_or(false)
}
/// Title, text and button of the Windows message about a new version; None for anything that is no version number.
fn update_words(version: &str, en: bool) -> Option<[String; 3]> {
    if version.is_empty() || version.len() > 20 || !version.bytes().all(|b| b.is_ascii_digit() || b == b'.') {
        return None;
    }
    Some(if en {
        [format!("OBI {version} is here"), "A new update is ready. Click to install it.".into(), "Open OBI".into()]
    } else {
        [format!("OBI {version} ist da"), "Ein neues Update ist bereit. Klicke, um es zu installieren.".into(), "OBI öffnen".into()]
    })
}
/// Large Windows message about a new version. The web UI calls it once per version; a click brings OBI to the front.
#[tauri::command]
async fn update_alert(app: tauri::AppHandle, version: String, en: bool) -> Result<(), String> {
    let [title, text, open] = update_words(&version, en).ok_or("Invalid version")?;
    #[cfg(windows)]
    {
        use tauri_winrt_notification::{Duration, Toast};
        let picture = data(&app)?.join("update.jpg");
        std::fs::write(&picture, include_bytes!("../../../../assets/branding/update.jpg")).map_err(|e| e.to_string())?;
        // Windows only shows messages of registered apps; the installer registers OBI, a debug build is not.
        let id = if cfg!(debug_assertions) { Toast::POWERSHELL_APP_ID.to_string() } else { app.config().identifier.clone() };
        let front = app.clone();
        Toast::new(&id)
            .hero(&picture, "OBI")
            .title(&title)
            .text1(&text)
            .add_button(&open, "open")
            .duration(Duration::Long)
            .on_activated(move |_| {
                if let Some(w) = front.get_webview_window("main") {
                    let _ = w.unminimize();
                    let _ = w.show();
                    let _ = w.set_focus();
                }
                Ok(())
            })
            .show()
            .map_err(|e| e.to_string())?;
        append_log(&app, &format!("Update message shown: {version}"));
    }
    #[cfg(not(windows))]
    let _ = (app, title, text, open);
    Ok(())
}
/// Community chat: forwards a request to the server saved in the config.
/// Going through Rust keeps the webview CSP closed for arbitrary hosts.
#[tauri::command]
async fn community_request(
    app: tauri::AppHandle,
    method: String,
    path: String,
    token: Option<String>,
    body: Option<serde_json::Value>,
    room: Option<String>,
) -> Result<community::Reply, String> {
    // an own chat (code) always lives on OBI's lobby host; otherwise the server saved in the settings
    let server = match room {
        Some(r) if (4..=24).contains(&r.len()) && r.bytes().all(|b| b.is_ascii_lowercase() || b.is_ascii_digit()) => format!("{}/r/{r}", community::LOBBY),
        Some(_) => return Err("Community: invalid request".into()),
        None => read(&app)?.map(|c| c.settings.community_server).unwrap_or_default(),
    };
    community::request(&server, &method, &path, token.as_deref(), body).await
}
/// Friends (Community page): on or off, for the launcher and the game.
#[tauri::command]
fn friends_on(app: tauri::AppHandle) -> Result<bool, String> {
    Ok(social::chosen(&data(&app)?) == Some(true))
}
#[tauri::command]
async fn friends_set(app: tauri::AppHandle, state: tauri::State<'_, State>, on: bool) -> Result<(), String> {
    social::choose(&data(&app)?, on)?;
    state.friends.lock().await.forget();
    Ok(())
}
/// Your Minecraft id and sign-in, only while friends are switched on.
async fn friends_session(app: &tauri::AppHandle, state: &State) -> Result<(String, String), String> {
    if social::chosen(&data(app)?) != Some(true) {
        return Err("Friends: off".into());
    }
    account_session(state).await
}
async fn account_session(state: &State) -> Result<(String, String), String> {
    let _auth = state.auth_lock.try_lock().map_err(|_| "Wait for sign-in to finish")?;
    let mut stored = state.session.lock().await;
    if stored.as_ref().is_none_or(|s| s.expires <= std::time::Instant::now() + std::time::Duration::from_secs(60)) {
        *stored = onyx_authentication::restore().await?;
    }
    let s = stored.as_ref().ok_or("Sign in with a Minecraft Java account first")?;
    Ok((s.account.uuid.replace('-', "").to_ascii_lowercase(), s.access_token.to_string()))
}
#[tauri::command]
async fn friends_state(app: tauri::AppHandle, state: tauri::State<'_, State>) -> Result<serde_json::Value, String> {
    let (me, access) = friends_session(&app, &state).await?;
    let playing = state.install_lock.try_lock().is_err();
    state.friends.lock().await.state(&me, &access, playing).await
}
#[tauri::command]
async fn friends_act(app: tauri::AppHandle, state: tauri::State<'_, State>, action: String, who: String) -> Result<(), String> {
    let (me, access) = friends_session(&app, &state).await?;
    state.friends.lock().await.act(&me, &access, &action, who.trim()).await
}
/// Links the chat name to the Minecraft account, only on OBI's own lobby host: real name, role shown.
#[tauri::command]
async fn chat_link(state: tauri::State<'_, State>, token: String, room: Option<String>) -> Result<community::Reply, String> {
    let server = match room {
        Some(r) => format!("{}/r/{r}", community::LOBBY),
        None => community::LOBBY.to_owned(),
    };
    let (me, access) = account_session(&state).await?;
    let pass = state.friends.lock().await.pass(&me, &access).await?;
    let profile = social::Friends::signed_profile(&me).await?;
    community::request(&server, "POST", "/api/link", Some(&token), Some(serde_json::json!({ "proof": pass, "profile": profile }))).await
}
/// Roles of the OBI team (the server only answers the inventor). With `who`: gives or takes ("") a role first.
#[tauri::command]
async fn roles(state: tauri::State<'_, State>, who: Option<String>, role: Option<String>) -> Result<serde_json::Value, String> {
    let (me, access) = account_session(&state).await?;
    let set = who.as_deref().map(|w| (w.trim(), role.as_deref().unwrap_or("")));
    state.friends.lock().await.roles(&me, &access, set).await
}
#[tauri::command]
async fn news() -> Result<Vec<onyx_game_launcher::news::NewsItem>, String> {
    onyx_game_launcher::news::latest(8).await
}
#[tauri::command]
async fn versions() -> Result<Vec<onyx_game_launcher::Version>, String> {
    onyx_game_launcher::versions().await
}
fn append_log(app: &tauri::AppHandle, message: &str) {
    if let Ok(dir) = data(app) {
        let _ = std::fs::create_dir_all(&dir);
        let path = dir.join("launcher.log");
        if std::fs::metadata(&path).is_ok_and(|m| m.len() > 1024 * 1024) {
            let _ = std::fs::rename(&path, dir.join("launcher.previous.log"));
        }
        if let Ok(mut file) = std::fs::OpenOptions::new()
            .create(true)
            .append(true)
            .open(path)
        {
            let _ = writeln!(file, "{message}");
        }
    }
    // live view on the home screen (process output is already redacted)
    let _ = app.emit("game-log", message.trim_end());
}
#[tauri::command]
async fn install(
    app: tauri::AppHandle,
    state: tauri::State<'_, State>,
    profile_id: String,
) -> Result<String, String> {
    let _guard = state
        .install_lock
        .try_lock()
        .map_err(|_| "An installation is already running")?;
    let config = {
        let _guard = state.config_lock.lock().await;
        read(&app)?.ok_or("Save a profile before installing")?
    };
    let profile = config
        .profiles
        .iter()
        .find(|p| p.id == profile_id)
        .ok_or("Profile not found")?;
    let (root, game) = game_paths(&app, &config, profile)?;
    std::fs::create_dir_all(game).map_err(|e| e.to_string())?;
    append_log(&app, "Installation started (official Minecraft sources)");
    let result = install_profile(profile, &root, &app).await;
    match result {
        Ok(installed) => {
            let java = onyx_game_launcher::runtime::ensure(&installed, &root, |p| {
                let _ = app.emit("install-progress", p);
            })
            .await?;
            append_log(
                &app,
                "Installation completed; all downloaded files verified",
            );
            Ok(format!(
                "Minecraft {}: Dateien geprüft / files verified. Java {}: {}",
                installed.version,
                installed.java_major,
                java.display()
            ))
        }
        Err(e) => {
            append_log(&app, &format!("Installation failed: {e}"));
            Err(e)
        }
    }
}
#[tauri::command]
async fn diagnostics(app: tauri::AppHandle) -> Result<String, String> {
    let java = onyx_game_launcher::java_version()
        .await
        .unwrap_or_else(|e| e);
    Ok(format!("OBI Client {}\nOS: {} / {}\nData: {}\n\n{}\nOAuth app configured: {}\nLoaders: Fabric, Quilt, NeoForge, Forge; gameplay requires authenticated test\nEnhanced ingame client: planned",env!("CARGO_PKG_VERSION"),std::env::consts::OS,std::env::consts::ARCH,data(&app)?.display(),java,onyx_authentication::client_id().is_ok()))
}
async fn install_profile(
    profile: &Profile,
    root: &std::path::Path,
    app: &tauri::AppHandle,
) -> Result<onyx_game_launcher::Installed, String> {
    let notify = |p| {
        let _ = app.emit("install-progress", p);
    };
    use onyx_game_launcher::{fabric, forge};
    match profile.loader.as_str() {
        "fabric" => fabric::install(&profile.version, root, notify).await,
        "quilt" => fabric::install_with(&fabric::QUILT, &profile.version, root, notify).await,
        "neoforge" => forge::install(&forge::NEOFORGE, &profile.version, root, notify).await,
        "forge" => forge::install(&forge::FORGE, &profile.version, root, notify).await,
        _ => onyx_game_launcher::install(&profile.version, root, notify).await,
    }
}
#[derive(Serialize)]
struct AuthStatus {
    configured: bool,
    account: Option<onyx_authentication::Account>,
}
#[tauri::command]
async fn account_status(state: tauri::State<'_, State>) -> Result<AuthStatus, String> {
    Ok(AuthStatus {
        configured: onyx_authentication::client_id().is_ok(),
        account: state
            .session
            .lock()
            .await
            .as_ref()
            .map(|s| s.account.clone()),
    })
}
#[tauri::command]
async fn sign_in(
    app: tauri::AppHandle,
    state: tauri::State<'_, State>,
) -> Result<onyx_authentication::Account, String> {
    let _guard = state
        .auth_lock
        .try_lock()
        .map_err(|_| "Sign-in already in progress")?;
    let pending = onyx_authentication::begin().await?;
    onyx_authentication::open_browser(&pending.url)?;
    append_log(&app, "Sign-in: browser opened");
    let _ = app.emit("auth-stage", "browser");
    let (tx, rx) = tokio::sync::oneshot::channel();
    *state.auth_cancel.lock().await = Some(tx);
    let stage = |s: &str| {
        append_log(&app, &format!("Sign-in: {s}"));
        let _ = app.emit("auth-stage", s);
        if s == "microsoft" {
            // Browser redirect arrived: bring OBI back to the front.
            if let Some(w) = app.get_webview_window("main") {
                let _ = w.unminimize();
                let _ = w.show();
                let _ = w.set_focus();
            }
        }
    };
    let result = tokio::select! {result=onyx_authentication::finish(pending, stage)=>result,_=rx=>Err("Sign-in cancelled / Anmeldung abgebrochen".into())};
    state.auth_cancel.lock().await.take();
    if let Err(e) = &result {
        append_log(&app, &format!("Sign-in failed: {e}"));
    } else {
        append_log(&app, "Sign-in completed");
    }
    let session = result?;
    let account = session.account.clone();
    *state.session.lock().await = Some(session);
    Ok(account)
}
#[tauri::command]
async fn cancel_sign_in(state: tauri::State<'_, State>) -> Result<(), String> {
    if let Some(tx) = state.auth_cancel.lock().await.take() {
        let _ = tx.send(());
    }
    Ok(())
}
/// Profiles of other launchers on this PC (read only), for the import dialog.
#[tauri::command]
async fn scan_import_profiles() -> Result<Vec<import::Candidate>, String> {
    tokio::task::spawn_blocking(import::scan).await.map_err(|_| "Scan failed".to_string())
}
/// Copies mods, packs, options and server list of a scanned old profile into an OBI profile's own folder.
/// The source must be one the scan found, so the UI cannot make OBI read arbitrary folders.
#[tauri::command]
async fn import_profile_content(
    app: tauri::AppHandle,
    state: tauri::State<'_, State>,
    source: String,
    name: String,
    profile_id: String,
    worlds: Option<bool>,
) -> Result<import::Copied, String> {
    let known = tokio::task::spawn_blocking(import::scan).await.map_err(|_| "Scan failed".to_string())?;
    // several profiles can share one folder and differ only in their mods
    let extra = known.into_iter().find(|c| c.game_directory == source && c.name == name).ok_or("Unknown import source")?.extra;
    let config = {
        let _guard = state.config_lock.lock().await;
        read(&app)?.ok_or("Save a profile first")?
    };
    let profile = config.profiles.iter().find(|p| p.id == profile_id).ok_or("Profile not found")?.clone();
    if !profile.game_directory.is_empty() {
        return Err("Profile already plays in its own folder".into());
    }
    let (_, game) = game_paths(&app, &config, &profile)?;
    let src = PathBuf::from(&source);
    let copied = tokio::task::spawn_blocking(move || import::copy_content(&src, &game, worlds.unwrap_or(false), &extra)).await.map_err(|_| "Copy failed".to_string())??;
    append_log(&app, &format!("Profile imported: {} mods, {} resource packs, {} shader packs, {} worlds, {} cheat clients left out",
        copied.mods, copied.resourcepacks, copied.shaderpacks, copied.worlds, copied.skipped));
    Ok(copied)
}
/// Switches the old client's own mods and those that cover OBI's design off in a profile imported earlier.
#[tauri::command]
async fn tidy_imported_profile(app: tauri::AppHandle, state: tauri::State<'_, State>, profile_id: String) -> Result<u32, String> {
    let config = {
        let _guard = state.config_lock.lock().await;
        read(&app)?.ok_or("Save a profile first")?
    };
    let profile = config.profiles.iter().find(|p| p.id == profile_id).ok_or("Profile not found")?.clone();
    // only OBI's own folder: a profile that plays in the old client's folder is left alone
    if !profile.game_directory.is_empty() {
        return Err("Profile plays in its own folder".into());
    }
    let (_, game) = game_paths(&app, &config, &profile)?;
    let n = tokio::task::spawn_blocking(move || import::tidy(&game)).await.map_err(|_| "Tidy failed".to_string())??;
    append_log(&app, &format!("Imported profile tidied: {n} mods switched off"));
    Ok(n)
}
#[tauri::command]
async fn restore_account(
    state: tauri::State<'_, State>,
) -> Result<Option<onyx_authentication::Account>, String> {
    let _guard = state
        .auth_lock
        .try_lock()
        .map_err(|_| "Sign-in already in progress")?;
    let session = onyx_authentication::restore().await?;
    let account = session.as_ref().map(|s| s.account.clone());
    *state.session.lock().await = session;
    Ok(account)
}
#[tauri::command]
async fn sign_out(state: tauri::State<'_, State>) -> Result<(), String> {
    let _guard = state
        .auth_lock
        .try_lock()
        .map_err(|_| "Cancel the active sign-in first")?;
    onyx_authentication::logout()?;
    *state.session.lock().await = None;
    Ok(())
}
#[tauri::command]
async fn launch(
    app: tauri::AppHandle,
    state: tauri::State<'_, State>,
    profile_id: String,
    chat: Option<cosmetics::ChatSession>,
    chats: Option<Vec<cosmetics::ChatSession>>,
) -> Result<String, String> {
    let _guard = state
        .install_lock
        .try_lock()
        .map_err(|_| "An installation or game is already running")?;
    set_repair(&app, &state, repair::Run { profile_id: profile_id.clone(), ..Default::default() });
    let mut tried = repair::Tried::default();
    loop {
        let code = launch_once(&app, &state, &profile_id, chat.as_ref(), chats.as_deref().unwrap_or(&[]), &mut tried).await?;
        if code == Some(0) {
            return Ok("Minecraft beendet / Minecraft exited".into());
        }
        // A crash while the game was starting: repair one thing and start again, a few times at most.
        let again = !state.loaded.load(std::sync::atomic::Ordering::Relaxed)
            && repair_round(&app, &state, &profile_id, &mut tried, true).await.unwrap_or_else(|e| {
                append_log(&app, &format!("Repair: {e}"));
                false
            });
        if !again {
            return Err(format!("Minecraft stopped with exit code {code:?}. See launcher logs."));
        }
    }
}

fn set_repair(app: &tauri::AppHandle, state: &State, run: repair::Run) {
    if let Ok(mut r) = state.repair.lock() {
        *r = run.clone();
    }
    let _ = app.emit("repair", run);
}

/// Looks for the cause of the last crash and changes one thing. Returns whether something was changed.
/// `auto`: right after a start crash, the game starts again afterwards.
async fn repair_round(app: &tauri::AppHandle, state: &State, profile_id: &str, tried: &mut repair::Tried, auto: bool) -> Result<bool, String> {
    let config = {
        let _guard = state.config_lock.lock().await;
        read(app)?.ok_or("Save a profile first")?
    };
    let profile = config.profiles.iter().find(|p| p.id == profile_id).ok_or("Profile not found")?.clone();
    let (_, game) = game_paths(app, &config, &profile)?;
    let mut run = state.repair.lock().map(|r| r.clone()).unwrap_or_default();
    if auto && !profile.game_directory.is_empty() {
        return Ok(false); // a folder of another launcher: only when the player asks
    }
    run.state = "working".into();
    set_repair(app, state, run.clone());
    let (since, mut lines) = state.last_run.lock().map(|r| r.clone()).unwrap_or_default();
    let (ram, dir) = (profile.ram, game.clone());
    let findings = tokio::task::spawn_blocking(move || {
        lines.extend(repair::crash_report(&dir, since));
        repair::diagnose(&lines, &repair::mod_files(&dir.join("mods")), ram, repair::system_mb())
    })
    .await
    .map_err(|_| "Diagnosis failed".to_string())?;
    append_log(app, &format!("Repair: {} known cause(s) found", findings.len()));
    let official = data(app)?.join(JAVA_OFFICIAL_DIR).join(&profile.id).is_file();
    let updates = profile.loader != "vanilla" && (!auto || (config.settings.mod_updates && !mod_updates::state(&game).paused));
    let mut changed = false;
    // an update that finds nothing to change makes room for the next idea in the same round
    while run.rounds.len() < repair::MAX_ROUNDS {
        let Some((finding, fixes)) = repair::plan(&findings, &game, tried, updates, official) else { break };
        let mut round = repair::Round { cause: finding.cause, evidence: finding.evidence, name: finding.name, ..Default::default() };
        for fix in fixes {
            let done = if fix == repair::Fix::UpdateMods {
                tried.update = true;
                match update_mods(app, &game, &profile).await {
                    Ok(r) if r.changed() => { round.report = Some(r); true }
                    Ok(_) => false,
                    Err(e) => { append_log(app, &format!("Mods not updated: {e}")); false }
                }
            } else {
                tried.disabled |= matches!(fix, repair::Fix::DisableMod { .. });
                tried.undone |= fix == repair::Fix::UndoUpdate;
                match change(app, state, profile_id, &fix, false).await {
                    Ok(()) => true,
                    Err(e) => { append_log(app, &format!("Repair failed: {e}")); false }
                }
            };
            if done {
                round.fixes.push(fix);
            }
        }
        if !round.fixes.is_empty() {
            run.rounds.push(round);
            changed = true;
            break;
        }
        if !tried.update || tried.disabled || tried.undone {
            break;
        }
    }
    run.left = if changed { None } else { findings.into_iter().next() };
    run.state = match (changed, auto) {
        (true, true) => "restarting",
        (true, false) => "ready",
        _ if run.rounds.is_empty() => "unknown",
        _ => "stuck",
    }
    .into();
    set_repair(app, state, run);
    Ok(changed)
}

use onyx_game_launcher::mod_updates;
async fn update_mods(app: &tauri::AppHandle, game: &std::path::Path, profile: &Profile) -> Result<mod_updates::Report, String> {
    let r = mod_updates::run(game, &profile.version, &profile.loader, |p| {
        let _ = app.emit("install-progress", p);
    })
    .await?;
    let names = |l: &[mod_updates::Change]| l.iter().map(|c| c.file.clone()).collect::<Vec<_>>().join(", ");
    append_log(app, &format!("Mods checked for Minecraft {}: {} updated, {} added, {} switched off", profile.version, r.updated.len(), r.added.len(), r.switched_off.len()));
    for (what, list) in [("updated", &r.updated), ("added", &r.added), ("switched off", &r.switched_off), ("switched on", &r.switched_on)] {
        if !list.is_empty() {
            append_log(app, &format!("Mods {what}: {}", names(list)));
        }
    }
    let _ = app.emit("mods-updated", &r);
    Ok(r)
}

/// One start of the game, from the mod check to its exit code.
async fn launch_once(
    app: &tauri::AppHandle,
    state: &State,
    profile_id: &str,
    chat: Option<&cosmetics::ChatSession>,
    chats: &[cosmetics::ChatSession],
    tried: &mut repair::Tried,
) -> Result<Option<i32>, String> {
    let config = {
        let _guard = state.config_lock.lock().await;
        read(app)?.ok_or("Save a profile first")?
    };
    let profile = config
        .profiles
        .iter()
        .find(|p| p.id == profile_id)
        .ok_or("Profile not found")?;
    let session = {
        let _auth = state
            .auth_lock
            .try_lock()
            .map_err(|_| "Wait for sign-in to finish")?;
        let mut stored = state.session.lock().await;
        if stored.as_ref().is_none_or(|s| {
            s.expires <= std::time::Instant::now() + std::time::Duration::from_secs(60)
        }) {
            *stored = onyx_authentication::restore().await?;
        }
        let s = stored
            .as_ref()
            .ok_or("Sign in with a Minecraft Java account first")?;
        onyx_game_launcher::VerifiedSession {
            name: s.account.name.clone(),
            uuid: s.account.uuid.clone(),
            access_token: s.access_token.to_string(),
            client_id: s.client_id.clone(),
            xuid: s.xuid.clone(),
        }
    };
    let (root, game) = game_paths(app, &config, profile)?;
    std::fs::create_dir_all(&game).map_err(|e| e.to_string())?;
    // mods switched in the OBI menu in the game
    for m in items::take_mod_switches(&game) {
        append_log(app, &format!("OBI menu: {m}"));
    }
    // Studio designs (held-sword models, sky) are written into this profile just before start.
    // A vanilla profile on the mod version plays with a bare Fabric loader, so Studio designs ("Im Spiel nutzen")
    // really show up in game. Only when its mods folder holds no foreign mods: those would start along with Fabric.
    let own_loader = profile.loader != "vanilla";
    let upgraded;
    let profile = if profile.loader == "vanilla"
        && cosmetics::mod_jar(&profile.version).is_some()
        && cosmetics::only_obi_mods(&game)
    {
        upgraded = Profile { loader: "fabric".into(), ..profile.clone() };
        append_log(app, "OBI designs: vanilla profile starts with Fabric so the designs work in game");
        &upgraded
    } else {
        profile
    };
    let jar = cosmetics::mod_jar(&profile.version).filter(|_| profile.loader == "fabric");
    let fabric_ok = jar.is_some();
    // OBI's designs come first: mods that would cover them are switched off once (never in a folder of another launcher)
    if fabric_ok && profile.game_directory.is_empty() {
        match import::tidy_once(&game) {
            Ok(off) => for m in off { append_log(app, &format!("OBI designs first: {m} switched off")); },
            Err(e) => append_log(app, &format!("OBI designs first: {e}")),
        }
    }
    // The mods of this profile: newest fitting versions, missing ones added. Never in a folder of another launcher,
    // not again after a repair, and a failure (offline) does not keep the game from starting.
    let first = !tried.update && !tried.disabled && !tried.undone && state.repair.lock().is_ok_and(|r| r.rounds.is_empty());
    if first && config.settings.mod_updates && own_loader && profile.game_directory.is_empty()
        && mod_updates::due(&game, &profile.version, &profile.loader)
    {
        match update_mods(app, &game, profile).await {
            Ok(r) => { tried.update = true; tried.fresh_update = r.changed(); }
            Err(e) => append_log(app, &format!("Mods not updated, starting with the ones that are there: {e}")),
        }
    }
    match cosmetics::apply(&data(app)?, &game, jar) {
        Ok(notes) if !notes.is_empty() => append_log(app, &format!("OBI designs applied: {}", notes.join(", "))),
        Ok(_) => {}
        Err(e) => append_log(app, &format!("OBI designs not applied: {e}")),
    }
    // friends and party: on or off in the game as chosen in the launcher
    if fabric_ok {
        if let Err(e) = social::apply(&data(app)?, &game.join(cosmetics::CONFIG_DIR)) {
            append_log(app, &format!("OBI friends setting not written: {e}"));
        }
    }
    // the surface and colour of the launcher for the menus in the game
    if let Err(e) = cosmetics::style_save(&game, fabric_ok, &config.settings.ui_style, &config.settings.accent) {
        append_log(app, &format!("OBI surface for the game menus not written: {e}"));
    }
    // the film of your OBI world behind the in-game main menu (bundled with the launcher)
    let films = app.path().resource_dir().ok().map(|d| d.join("resources").join("films"));
    if let Err(e) = cosmetics::film_apply(&data(app)?, &game, films.as_deref()) {
        append_log(app, &format!("OBI world film not copied: {e}"));
    }
    // the live scene of your OBI world (camera path, your player's path, a small copy of the world)
    let scenes = app.path().resource_dir().ok().map(|d| d.join("resources").join("scenes"));
    if let Err(e) = cosmetics::scene_apply(&game, scenes.as_deref()) {
        append_log(app, &format!("OBI live scene not copied: {e}"));
    }
    // OBI chat in the in-game main menu: your chat session from the launcher (or none: read only)
    if let Err(e) = cosmetics::chat_save(&game, fabric_ok, chat, chats) {
        append_log(app, &format!("OBI chat for the game menu not written: {e}"));
    }
    // graphics preset from the Studio (vanilla video settings, works with or without Fabric)
    match preset::apply(&data(app)?, &game) {
        Ok(Some(n)) => append_log(app, &format!("OBI graphics preset: {n}")),
        Ok(None) => {}
        Err(e) => append_log(app, &format!("OBI graphics preset not applied: {e}")),
    }
    let mut installed = install_profile(profile, &root, app).await?;
    // OBI's mod needs Java 16 or newer; on 1.16.5 (Java 8 by Mojang) the game starts with Mojang's Java 17
    if fabric_ok && onyx_game_launcher::runtime::java17_below_16(&mut installed) {
        append_log(app, "OBI designs: this version starts with Java 17 (the OBI mod needs Java 16 or newer)");
    }
    // after a Java crash the repair can switch this profile to Mojang's own runtime (checked file by file)
    let official = data(app)?.join(JAVA_OFFICIAL_DIR).join(&profile.id).is_file();
    let java = if official {
        append_log(app, "Java: Mojang's official runtime (set by the repair)");
        onyx_game_launcher::runtime::install_official(&installed, &root, |p| {
            let _ = app.emit("install-progress", p);
        })
        .await?
    } else {
        onyx_game_launcher::runtime::ensure(&installed, &root, |p| {
            let _ = app.emit("install-progress", p);
        })
        .await?
    };
    if let Ok(mut r) = state.last_run.lock() {
        *r = (now_secs().saturating_sub(5), vec![]);
    }
    state.loaded.store(false, std::sync::atomic::Ordering::Relaxed);
    let started = std::time::Instant::now();
    // Fabric's own error window would keep a failed start waiting; OBI reads the same text from the log
    let mut jvm_args = profile.jvm_args.clone();
    if profile.loader == "fabric" {
        jvm_args.push("-Dfabric.noGui=true".into());
    }
    let window = app.get_webview_window("main");
    let result = onyx_game_launcher::process::run(
        &installed,
        &root,
        &game,
        &java,
        profile.ram,
        &jvm_args,
        &session,
        |event| match event {
            onyx_game_launcher::process::ProcessEvent::Started(_) => {
                if config.settings.launch_behavior == "hide" {
                    if let Some(w) = &window {
                        let _ = w.hide();
                    }
                }
                let _ = app.emit("game-status", "running");
            }
            onyx_game_launcher::process::ProcessEvent::Output(line) => {
                if let Ok(mut r) = state.last_run.lock() {
                    if r.1.len() >= 6000 {
                        r.1.drain(..1000);
                    }
                    r.1.push(line.clone());
                }
                if (repair::loaded(&line) || started.elapsed().as_secs() > 300)
                    && !state.loaded.swap(true, std::sync::atomic::Ordering::Relaxed)
                {
                    let run = state.repair.lock().map(|r| r.clone()).unwrap_or_default();
                    if !run.rounds.is_empty() {
                        set_repair(app, state, repair::Run { state: "fixed".into(), ..run });
                    }
                }
                append_log(app, &line)
            }
            onyx_game_launcher::process::ProcessEvent::Exited(code) => {
                append_log(app, &format!("Minecraft exited: {code:?}"));
                let _ = app.emit("game-status", "stopped");
            }
        },
    )
    .await;
    if let Some(w) = window {
        let _ = w.show();
    }
    result
}

const JAVA_OFFICIAL_DIR: &str = "repair-java-official";

/// "Automatisch reparieren" for a crash that was not repaired by itself (in the middle of the game).
#[tauri::command]
async fn repair_now(app: tauri::AppHandle, state: tauri::State<'_, State>, profile_id: String) -> Result<(), String> {
    let _guard = state.install_lock.try_lock().map_err(|_| "An installation or game is already running")?;
    if !state.repair.lock().is_ok_and(|r| r.profile_id == profile_id) {
        return Err("There is no crash to repair".into());
    }
    let result = repair_round(&app, &state, &profile_id, &mut repair::Tried::default(), false).await;
    if result.is_err() {
        set_repair(&app, &state, repair::Run { profile_id, ..Default::default() });
    }
    result.map(|_| ())
}

/// Takes one round of the repair back.
#[tauri::command]
async fn repair_undo(app: tauri::AppHandle, state: tauri::State<'_, State>, profile_id: String, round: usize) -> Result<(), String> {
    let _guard = state.install_lock.try_lock().map_err(|_| "An installation or game is already running")?;
    let mut run = state.repair.lock().map(|r| r.clone()).unwrap_or_default();
    if run.profile_id != profile_id || round >= run.rounds.len() {
        return Err("There is nothing to take back".into());
    }
    for fix in run.rounds[round].fixes.clone().iter().rev() {
        change(&app, &state, &profile_id, fix, true).await?;
    }
    run.rounds.remove(round);
    if run.rounds.is_empty() {
        run.state = String::new();
    }
    set_repair(&app, &state, run);
    Ok(())
}

/// Applies one fix, or takes it back.
async fn change(app: &tauri::AppHandle, state: &State, profile_id: &str, fix: &repair::Fix, undo: bool) -> Result<(), String> {
    let _cfg = state.config_lock.lock().await;
    let mut config = read(app)?.ok_or("Save a profile first")?;
    let idx = config.profiles.iter().position(|p| p.id == profile_id).ok_or("Profile not found")?;
    let (_, game) = game_paths(app, &config, &config.profiles[idx])?;
    match fix {
        repair::Fix::Ram { from, to } => {
            config.profiles[idx].ram = if undo { *from } else { *to };
            persist_config(&data(app)?, &config)?;
        }
        repair::Fix::OfficialJava => {
            // the id was checked with the config: letters, digits and dashes only
            let flag = data(app)?.join(JAVA_OFFICIAL_DIR).join(profile_id);
            if undo {
                let _ = std::fs::remove_file(&flag);
            } else {
                std::fs::create_dir_all(flag.parent().ok_or("bad path")?).map_err(|e| e.to_string())?;
                std::fs::write(&flag, b"1").map_err(|e| e.to_string())?;
            }
        }
        _ => repair::apply_mod_fix(&game, fix, undo)?,
    }
    append_log(app, &format!("Repair {}: {fix:?}", if undo { "undone" } else { "applied" }));
    Ok(())
}

/// When the mods of a profile were last checked and what changed.
#[tauri::command]
async fn mods_update_state(app: tauri::AppHandle, state: tauri::State<'_, State>, profile_id: String) -> Result<mod_updates::State, String> {
    let (_, mods) = mods_dir(&app, &state, &profile_id, Kind::Mod).await?;
    Ok(mod_updates::state(mods.parent().ok_or("Invalid game directory")?))
}
/// "Jetzt aktualisieren": also in a game folder the player chose.
#[tauri::command]
async fn mods_update(app: tauri::AppHandle, state: tauri::State<'_, State>, profile_id: String) -> Result<mod_updates::Report, String> {
    let _guard = state.install_lock.try_lock().map_err(|_| "An installation or game is already running")?;
    let (profile, mods) = mods_dir(&app, &state, &profile_id, Kind::Mod).await?;
    require_loader(&profile, Kind::Mod)?;
    update_mods(&app, mods.parent().ok_or("Invalid game directory")?, &profile).await
}
/// The last update back.
#[tauri::command]
async fn mods_update_undo(app: tauri::AppHandle, state: tauri::State<'_, State>, profile_id: String) -> Result<(), String> {
    let _guard = state.install_lock.try_lock().map_err(|_| "An installation or game is already running")?;
    let (_, mods) = mods_dir(&app, &state, &profile_id, Kind::Mod).await?;
    mod_updates::undo(mods.parent().ok_or("Invalid game directory")?)?;
    append_log(&app, "Mod update taken back");
    Ok(())
}

/// Profile plus its mods folder. Mods need a Fabric profile with a version.
async fn mods_dir(
    app: &tauri::AppHandle,
    state: &State,
    profile_id: &str,
    kind: Kind,
) -> Result<(Profile, PathBuf), String> {
    let config = {
        let _guard = state.config_lock.lock().await;
        read(app)?.ok_or("Save a profile first")?
    };
    let profile = config
        .profiles
        .iter()
        .find(|p| p.id == profile_id)
        .ok_or("Profile not found")?
        .clone();
    let (_, game) = game_paths(app, &config, &profile)?;
    Ok((profile, game.join(kind.folder())))
}
use onyx_game_launcher::mods::Kind;
/// Installs a Modrinth modpack into a profile's game directory (meant for a new,
/// empty profile). The caller then sets the profile's version and loader from the result.
#[tauri::command]
async fn modpack_install(
    app: tauri::AppHandle,
    state: tauri::State<'_, State>,
    profile_id: String,
    project_id: String,
) -> Result<onyx_game_launcher::modpack::PackInfo, String> {
    let _guard = state
        .install_lock
        .try_lock()
        .map_err(|_| "An installation or game is already running")?;
    let (_, mods) = mods_dir(&app, &state, &profile_id, Kind::Mod).await?;
    let game = mods.parent().ok_or("Invalid game directory")?.to_path_buf();
    onyx_game_launcher::modpack::install(&project_id, &game).await
}
/// Mods need a mod loader, shaders need Iris (not on Forge), packs only a version.
fn require_loader(profile: &Profile, kind: Kind) -> Result<(), String> {
    if profile.version.is_empty() {
        return Err("Choose a Minecraft version for this profile first".into());
    }
    match kind {
        Kind::Mod if profile.loader == "vanilla" => Err("Mods require a mod loader profile".into()),
        Kind::Shader if matches!(profile.loader.as_str(), "vanilla" | "forge") => {
            Err("Shaders require Iris (Fabric, Quilt or NeoForge profile)".into())
        }
        _ => Ok(()),
    }
}
#[tauri::command]
async fn mod_search(
    query: onyx_game_launcher::mods::SearchQuery,
) -> Result<onyx_game_launcher::mods::SearchPage, String> {
    onyx_game_launcher::mods::search(&query).await
}
#[tauri::command]
async fn mod_essentials(
    game_version: String,
    loader: String,
) -> Result<Vec<onyx_game_launcher::mods::ModHit>, String> {
    onyx_game_launcher::mods::essentials(&game_version, &loader).await
}
/// Details for a ready-made pack ("Paket"): the listed Modrinth slugs, in order.
#[tauri::command]
async fn mod_projects(
    slugs: Vec<String>,
    game_version: String,
    loader: String,
) -> Result<Vec<onyx_game_launcher::mods::ModHit>, String> {
    onyx_game_launcher::mods::projects(&slugs, &game_version, &loader).await
}
#[tauri::command]
async fn mod_list(
    app: tauri::AppHandle,
    state: tauri::State<'_, State>,
    profile_id: String,
    kind: Kind,
) -> Result<Vec<onyx_game_launcher::mods::InstalledMod>, String> {
    let (_, dir) = mods_dir(&app, &state, &profile_id, kind).await?;
    // what was switched in the OBI menu in the game
    if let (Kind::Mod, Some(game)) = (kind, dir.parent()) {
        items::take_mod_switches(game);
    }
    Ok(onyx_game_launcher::mods::installed(&dir))
}
#[tauri::command]
async fn mod_install(
    app: tauri::AppHandle,
    state: tauri::State<'_, State>,
    profile_id: String,
    project_id: String,
    kind: Kind,
) -> Result<Vec<onyx_game_launcher::mods::InstalledMod>, String> {
    let _guard = state
        .install_lock
        .try_lock()
        .map_err(|_| "An installation or game is already running")?;
    if kind == Kind::Modpack {
        return Err("Modpacks are installed as a new profile".into());
    }
    let (profile, dir) = mods_dir(&app, &state, &profile_id, kind).await?;
    require_loader(&profile, kind)?;
    let mut result =
        onyx_game_launcher::mods::install(&project_id, &profile.version, &profile.loader, kind, &dir).await;
    // Shader packs only work with Iris: bring it (and Sodium via its dependencies) along.
    if kind == Kind::Shader {
        if let Ok(list) = result.as_mut() {
            let (_, mods) = mods_dir(&app, &state, &profile_id, Kind::Mod).await?;
            let has_iris = onyx_game_launcher::mods::installed(&mods)
                .iter()
                .any(|m| m.project_id == onyx_game_launcher::mods::IRIS);
            if !has_iris {
                let extra = onyx_game_launcher::mods::install(
                    onyx_game_launcher::mods::IRIS,
                    &profile.version,
                    &profile.loader,
                    Kind::Mod,
                    &mods,
                )
                .await?;
                list.extend(extra.into_iter().map(|mut m| {
                    m.required_by.get_or_insert_with(|| "Shader".into());
                    m
                }));
            }
        }
    }
    match &result {
        Ok(list) => append_log(
            &app,
            &format!(
                "Mods installed (Modrinth, SHA-1 verified): {}",
                list.iter().map(|m| m.file_name.as_str()).collect::<Vec<_>>().join(", ")
            ),
        ),
        Err(e) => append_log(&app, &format!("Mod install failed: {e}")),
    }
    result
}
#[tauri::command]
async fn mod_remove(
    app: tauri::AppHandle,
    state: tauri::State<'_, State>,
    profile_id: String,
    kind: Kind,
    file_name: String,
) -> Result<(), String> {
    let _guard = state
        .install_lock
        .try_lock()
        .map_err(|_| "An installation or game is already running")?;
    let (_, dir) = mods_dir(&app, &state, &profile_id, kind).await?;
    onyx_game_launcher::mods::remove(&dir, &file_name)?;
    append_log(&app, &format!("Mod removed: {file_name}"));
    Ok(())
}
/// Switches a mod or pack on or off (renamed to ".disabled", nothing deleted).
#[tauri::command]
async fn mod_toggle(
    app: tauri::AppHandle,
    state: tauri::State<'_, State>,
    profile_id: String,
    kind: Kind,
    file_name: String,
    enabled: bool,
) -> Result<(), String> {
    let _guard = state
        .install_lock
        .try_lock()
        .map_err(|_| "An installation or game is already running")?;
    let (_, dir) = mods_dir(&app, &state, &profile_id, kind).await?;
    onyx_game_launcher::mods::set_enabled(&dir, &file_name, enabled)?;
    append_log(&app, &format!("Mod {}: {file_name}", if enabled { "switched on" } else { "switched off" }));
    Ok(())
}
fn percent_decode(value: &str) -> Option<String> {
    let bytes = value.as_bytes();
    let mut out = Vec::with_capacity(bytes.len());
    let mut i = 0;
    while i < bytes.len() {
        if bytes[i] == b'%' {
            let hex = std::str::from_utf8(bytes.get(i + 1..i + 3)?).ok()?;
            out.push(u8::from_str_radix(hex, 16).ok()?);
            i += 3;
        } else {
            out.push(bytes[i]);
            i += 1;
        }
    }
    String::from_utf8(out).ok()
}
/// Raw .jar bytes in the body; profile id and URI-encoded file name in headers.
#[tauri::command]
async fn mod_import(
    app: tauri::AppHandle,
    state: tauri::State<'_, State>,
    request: tauri::ipc::Request<'_>,
) -> Result<String, String> {
    let header = |name: &str| {
        request
            .headers()
            .get(name)
            .and_then(|v| v.to_str().ok())
            .and_then(percent_decode)
            .ok_or_else(|| format!("Missing {name}"))
    };
    let (profile_id, file_name) = (header("onyx-profile")?, header("onyx-file")?);
    let tauri::ipc::InvokeBody::Raw(bytes) = request.body() else {
        return Err("Expected file bytes".into());
    };
    let _guard = state
        .install_lock
        .try_lock()
        .map_err(|_| "An installation or game is already running")?;
    let (profile, dir) = mods_dir(&app, &state, &profile_id, Kind::Mod).await?;
    require_loader(&profile, Kind::Mod)?;
    onyx_game_launcher::mods::import_jar(&dir, &file_name, bytes)?;
    append_log(&app, &format!("Mod imported: {file_name}"));
    Ok(file_name)
}
#[tauri::command]
fn read_logs(app: tauri::AppHandle) -> Result<String, String> {
    let path = data(&app)?.join("launcher.log");
    if !path.exists() {
        return Ok("No installation logs yet / Noch keine Installationslogs.".into());
    }
    std::fs::read_to_string(path).map_err(|e| e.to_string())
}
#[tauri::command]
async fn ai_status() -> Result<ai::AiStatus, String> {
    Ok(ai::status().await)
}
#[tauri::command]
async fn ai_quota(app: tauri::AppHandle, state: tauri::State<'_, State>) -> Result<serde_json::Value, String> {
    ai::quota(&data(&app)?, &ai_pay(&app, &state).await).await
}
/// How the AI may be paid: only after the player's own switch his Minecraft account is connected to the OBI server.
async fn ai_pay(app: &tauri::AppHandle, state: &State) -> ai::Pay {
    if !data(app).is_ok_and(|d| ai::pay_on(&d)) {
        return ai::Pay::default();
    }
    let account = match account_session(state).await {
        Ok((me, access)) => state.friends.lock().await.pass(&me, &access).await.ok(),
        Err(_) => None,
    };
    ai::Pay { account, on: true }
}
#[tauri::command]
fn ai_pay_set(app: tauri::AppHandle, on: bool) -> Result<(), String> {
    ai::set_pay(&data(&app)?, on)
}
/// Every profile's game folder (item designs picked in the game).
fn all_games(app: &tauri::AppHandle) -> Vec<PathBuf> {
    let Ok(Some(config)) = read(app) else { return vec![] };
    config.profiles.iter().filter_map(|p| game_paths(app, &config, p).ok().map(|(_, g)| g)).collect()
}
/// What was picked in the game since its last start, from every profile.
fn take_choices(app: &tauri::AppHandle, data: &std::path::Path) {
    for g in all_games(app) {
        cosmetics::take_game_choice(data, &g);
    }
}
#[tauri::command]
fn items_get(app: tauri::AppHandle) -> Result<serde_json::Value, String> {
    let d = data(&app)?;
    take_choices(&app, &d);
    Ok(serde_json::json!({ "items": items::get(&d) }))
}
#[tauri::command]
fn items_save(app: tauri::AppHandle, items: serde_json::Value) -> Result<(), String> {
    items::save(&data(&app)?, &items)
}
#[tauri::command]
fn item_textures(app: tauri::AppHandle, paths: Vec<String>) -> Result<std::collections::BTreeMap<String, String>, String> {
    let root = match read(&app)? {
        Some(c) if !c.settings.game_directory.is_empty() => PathBuf::from(&c.settings.game_directory),
        _ => data(&app)?.join("games"),
    };
    // 1.21.11 first, otherwise any installed version the OBI mod knows
    let dir = root.join("versions");
    let jar = |v: &str| dir.join(v).join(format!("{v}.jar"));
    let mut v = "1.21.11".to_string();
    if !jar(&v).is_file() {
        let mut other: Vec<String> = std::fs::read_dir(&dir).into_iter().flatten().flatten().filter_map(|e| e.file_name().into_string().ok())
            .filter(|n| cosmetics::mod_jar(n).is_some() && jar(n).is_file()).collect();
        other.sort();
        v = other.pop().unwrap_or(v);
    }
    items::textures(&jar(&v), &paths)
}
/// The OBI website (shop, updates, reviews). Only these pages may be opened from the launcher.
const SITE: &str = "https://obi-client.obiclient.workers.dev";
const SITE_PAGES: [&str; 5] = ["", "credits.html", "updates.html", "bewertungen.html", "danke.html?beispiel"];
fn site_url(page: &str) -> Result<String, String> {
    if SITE_PAGES.contains(&page) { Ok(format!("{SITE}/{page}")) } else { Err("Unknown page".into()) }
}
/// Opens a page of the OBI website in the normal browser.
#[tauri::command]
fn open_site(page: String) -> Result<(), String> {
    let url = site_url(&page)?;
    std::process::Command::new("rundll32").args(["url.dll,FileProtocolHandler", &url]).spawn().map(|_| ()).map_err(|e| e.to_string())
}
/// Redeems a code. OBI and Gumroad codes put credits on the signed-in Minecraft account; anything else is a key with its
/// own AI requests. Codes from the time of OBI Premium are both. An empty text forgets the key.
#[tauri::command]
async fn credits_redeem(app: tauri::AppHandle, state: tauri::State<'_, State>, code: String) -> Result<serde_json::Value, String> {
    let (d, code) = (data(&app)?, code.trim());
    let (mut credits, mut try_key) = (serde_json::Value::Null, true);
    if shop_code(code) {
        let (me, access) = account_session(&state).await?;
        let shop = state.friends.lock().await.redeem(&me, &access, code).await?;
        credits = shop["tokens"].clone();
        try_key = shop["premium"] == true;
    }
    if !try_key {
        return Ok(serde_json::json!({ "credits": credits, "key": false }));
    }
    let before = ai::saved_key(&d);
    ai::set_key(&d, code)?;
    if code.is_empty() {
        return Ok(serde_json::json!({ "credits": null, "key": true }));
    }
    let good = ai::quota(&d, &ai::Pay::default()).await.map(|q| q["premium"] == true);
    if !matches!(good, Ok(true)) {
        ai::set_key(&d, before.as_deref().unwrap_or(""))?;
    }
    // the credits are on the account already, whatever the AI server says
    if credits.is_null() { good.map(|key| serde_json::json!({ "credits": null, "key": key })) } else { Ok(serde_json::json!({ "credits": credits, "key": false })) }
}
/// OBI-XXXX-XXXX-XXXX-XXXX or a Gumroad key (32 hex characters), as somebody types it.
fn shop_code(s: &str) -> bool {
    let c: String = s.chars().filter(|c| c.is_ascii_alphanumeric()).collect::<String>().to_ascii_uppercase();
    c.strip_prefix("OBI").is_some_and(|r| r.len() == 16 && s.to_ascii_uppercase().starts_with("OBI")) && !s.contains('_') || (c.len() == 32 && c.bytes().all(|b| b.is_ascii_hexdigit()))
}
#[tauri::command]
async fn ai_plan(
    app: tauri::AppHandle,
    state: tauri::State<'_, State>,
    area: String,
    text: String,
) -> Result<serde_json::Value, String> {
    if !ai_enabled(&app, &state).await {
        return Err("Studio AI is turned off in the settings".into());
    }
    ai::plan(&data(&app)?, &ai_pay(&app, &state).await, &area, &text).await
}
#[tauri::command]
async fn ai_design(
    app: tauri::AppHandle,
    state: tauri::State<'_, State>,
    kind: String,
    text: String,
    current: serde_json::Value,
    talk: Option<ai::Talk>,
) -> Result<serde_json::Value, String> {
    if !ai_enabled(&app, &state).await {
        return Err("Studio AI is turned off in the settings".into());
    }
    ai::design(&data(&app)?, &ai_pay(&app, &state).await, &kind, &text, &current, &talk.unwrap_or_default()).await
}

/// Changes the picture of the conversation or paints a new one (costs credits).
#[tauri::command]
async fn ai_picture(app: tauri::AppHandle, state: tauri::State<'_, State>, text: String, image: Option<String>, cutout: bool, ratio: f64, part: Option<String>) -> Result<serde_json::Value, String> {
    if !ai_enabled(&app, &state).await {
        return Err("Studio AI is turned off in the settings".into());
    }
    ai::picture(&data(&app)?, &ai_pay(&app, &state).await, &text, image.as_deref(), cutout, ratio, part.as_deref()).await
}
#[tauri::command]
fn design_list(app: tauri::AppHandle) -> Result<Vec<serde_json::Value>, String> {
    cosmetics::list(&data(&app)?)
}
#[tauri::command]
fn design_save(app: tauri::AppHandle, design: serde_json::Value, png: Option<Vec<u8>>, glow: Option<Vec<u8>>, mesh: Option<String>) -> Result<(), String> {
    cosmetics::save(&data(&app)?, &design, &cosmetics::Files { png: png.as_deref(), glow: glow.as_deref(), mesh: mesh.as_deref() })
}
#[tauri::command]
fn design_delete(app: tauri::AppHandle, id: String) -> Result<(), String> {
    cosmetics::delete(&data(&app)?, &id)
}
#[tauri::command]
fn visuals_get(app: tauri::AppHandle) -> Result<serde_json::Value, String> {
    Ok(cosmetics::visuals_get(&data(&app)?))
}
#[tauri::command]
fn visuals_save(app: tauri::AppHandle, settings: serde_json::Value, game: serde_json::Value, cape: Option<Vec<u8>>, glint: Option<Vec<u8>>) -> Result<(), String> {
    cosmetics::visuals_save(&data(&app)?, &settings, &game, cape.as_deref(), glint.as_deref())
}
#[tauri::command]
fn preset_get(app: tauri::AppHandle) -> Result<serde_json::Value, String> {
    Ok(preset::get(&data(&app)?))
}
#[tauri::command]
fn preset_save(app: tauri::AppHandle, settings: serde_json::Value) -> Result<(), String> {
    preset::save(&data(&app)?, &settings)
}
#[tauri::command]
fn skin_get(app: tauri::AppHandle) -> Result<serde_json::Value, String> {
    Ok(cosmetics::skin_get(&data(&app)?))
}
#[tauri::command]
fn skin_save(app: tauri::AppHandle, settings: serde_json::Value, png: Option<Vec<u8>>, slim: bool) -> Result<(), String> {
    cosmetics::skin_save(&data(&app)?, &settings, png.as_deref(), slim)
}
#[tauri::command]
fn title_art_save(app: tauri::AppHandle, png: Vec<u8>, actor: Option<Vec<u8>>, actor_meta: Option<serde_json::Value>, front: Option<Vec<u8>>) -> Result<(), String> {
    let meta = actor_meta.unwrap_or(serde_json::Value::Null);
    cosmetics::title_save(&data(&app)?, &png, actor.as_deref().map(|a| (a, &meta)), front.as_deref())
}
/// The OBI skin you wear (Skin editor), for the title picture; null when none is worn.
#[tauri::command]
fn skin_worn(app: tauri::AppHandle) -> Result<Option<serde_json::Value>, String> {
    Ok(cosmetics::skin_worn(&data(&app)?))
}
#[tauri::command]
fn design_active(app: tauri::AppHandle) -> Result<cosmetics::Active, String> {
    let d = data(&app)?;
    take_choices(&app, &d);
    Ok(cosmetics::active(&d))
}
#[tauri::command]
fn design_set_active(app: tauri::AppHandle, active: cosmetics::Active) -> Result<(), String> {
    let d = data(&app)?;
    // older picks from the game must not win over this one at the next start
    take_choices(&app, &d);
    cosmetics::set_active(&d, &active)
}
async fn ai_enabled(app: &tauri::AppHandle, state: &State) -> bool {
    let _guard = state.config_lock.lock().await;
    read(app).ok().flatten().map(|c| c.settings.ai_enabled).unwrap_or(true)
}
/// Windows 11 draws a 1 px accent-coloured line around frameless windows (red with a red accent): turn
/// it off, the launcher draws its own edge and shadow.
#[cfg(windows)]
fn plain_border(w: &tauri::WebviewWindow) {
    #[link(name = "dwmapi")]
    extern "system" {
        fn DwmSetWindowAttribute(hwnd: *mut std::ffi::c_void, attr: u32, value: *const std::ffi::c_void, size: u32) -> i32;
    }
    const DWMWA_BORDER_COLOR: u32 = 34;
    const DWMWA_COLOR_NONE: u32 = 0xFFFF_FFFE;
    if let Ok(h) = w.hwnd() {
        let color = DWMWA_COLOR_NONE;
        // SAFETY: valid window handle from Tauri, pointer to a 4-byte value that outlives the call;
        // on Windows 10 the attribute is unknown and the call just fails.
        unsafe {
            DwmSetWindowAttribute(h.0 as _, DWMWA_BORDER_COLOR, &color as *const u32 as _, 4);
        }
    }
}

#[cfg(not(windows))]
fn plain_border(_w: &tauri::WebviewWindow) {}

fn main() {
    tauri::Builder::default()
        .plugin(tauri_plugin_updater::Builder::new().build())
        .plugin(tauri_plugin_process::init())
        .manage(State::default())
        .setup(|app| {
            if let Some(w) = app.get_webview_window("main") {
                plain_border(&w);
            }
            let handle = app.handle().clone();
            // Free the space of the old local model (earlier versions), off the UI thread.
            tauri::async_runtime::spawn_blocking(move || {
                if let Ok(dir) = data(&handle) {
                    ai::remove_old_local_ai(&dir);
                }
            });
            Ok(())
        })
        .invoke_handler(tauri::generate_handler![
            ai_design,
            ai_picture,
            design_list,
            design_save,
            design_delete,
            design_active,
            design_set_active,
            visuals_get,
            visuals_save,
            skin_get,
            skin_save,
            preset_get,
            preset_save,
            load_config,
            save_config,
            versions,
            install,
            diagnostics,
            read_logs,
            news,
            friends_on,
            friends_set,
            friends_state,
            friends_act,
            chat_link,
            roles,
            portable,
            update_alert,
            mod_search,
            mod_essentials,
            mod_projects,
            mod_list,
            mod_install,
            mod_remove,
            mod_toggle,
            repair_now,
            repair_undo,
            mods_update,
            mods_update_state,
            mods_update_undo,
            modpack_install,
            mod_import,
            account_status,
            sign_in,
            cancel_sign_in,
            restore_account,
            scan_import_profiles,
            import_profile_content,
            tidy_imported_profile,
            title_art_save,
            skin_worn,
            sign_out,
            launch,
            ai_status,
            ai_quota,
            ai_pay_set,
            credits_redeem,
            open_site,
            items_get,
            items_save,
            item_textures,
            ai_plan,
            community_request
        ])
        .run(tauri::generate_context!())
        .expect("Failed to start OBI Client");
}

#[cfg(test)]
mod tests {
    #[test]
    fn update_message_takes_only_version_numbers() {
        assert_eq!(super::update_words("1.0.6", true).unwrap()[0], "OBI 1.0.6 is here");
        assert_eq!(super::update_words("1.0.6", false).unwrap()[0], "OBI 1.0.6 ist da");
        for bad in ["", "1.0 <b>", "x", "1.0.6-rc\n"] {
            assert!(super::update_words(bad, true).is_none());
        }
    }

    #[test]
    fn tells_codes_from_keys() {
        for s in ["OBI-2345-6789-ABCD-EFGH", "obi 2345 6789 abcd efgh", "85DB562A-C11D4B06-A2335A6B-8C079166"] {
            assert!(super::shop_code(s), "{s}");
        }
        for s in ["", "obi-own-0123456789abcdef", "obi-PREMIUM_1234", "OBI-1234"] {
            assert!(!super::shop_code(s), "{s}");
        }
    }

    #[test]
    fn only_obi_pages_open() {
        assert_eq!(super::site_url("credits.html").unwrap(), "https://obi-client.obiclient.workers.dev/credits.html");
        assert!(super::site_url("https://evil.test").is_err());
        assert!(super::site_url("../x").is_err());
    }

    use super::*;
    fn config() -> Config {
        serde_json::from_value(serde_json::json!({"schemaVersion":1,"activeProfile":"test","profiles":[{"id":"test","name":"Default","version":"1.21.11","loader":"vanilla","ram":4096,"jvmArgs":[]}],"settings":{"language":"de","accent":"#8B5CF6","animations":true,"blur":false,"gameDirectory":"","ram":4096,"launchBehavior":"keep"}})).unwrap()
    }
    #[test]
    fn rejects_unsafe_config() {
        let mut c = config();
        assert!(c.validate().is_ok());
        c.profiles[0].id = "../bad".into();
        assert!(c.validate().is_err());
        let mut c = config();
        c.settings.game_directory = "relative/path".into();
        assert!(c.validate().is_err());
        let mut c = config();
        c.profiles[0].jvm_args.push("-javaagent:evil.jar".into());
        assert!(c.validate().is_err());
        let mut c = config();
        c.profiles[0].game_directory = "C:\\Games\\..\\Windows".into();
        assert!(c.validate().is_err());
        let mut c = config();
        c.profiles[0].game_directory = "\\\\server\\share".into();
        assert!(c.validate().is_err());
    }
    #[test]
    fn ui_style_defaults_for_old_configs_and_rejects_unknown() {
        let mut c = config();
        assert_eq!(c.settings.ui_style, "obsidian");
        for s in UI_STYLES {
            c.settings.ui_style = s.into();
            assert!(c.validate().is_ok());
        }
        c.settings.ui_style = "../x".into();
        assert!(c.validate().is_err());
    }
    #[test]
    fn profile_game_directory_is_optional_and_persisted() {
        // Configs written before per-profile directories existed still load.
        assert!(config().profiles[0].game_directory.is_empty());
        let dir = tempfile::tempdir().unwrap();
        let mut c = config();
        c.profiles[0].game_directory = dir.path().join("survival").display().to_string();
        assert!(c.validate().is_ok());
        persist_config(dir.path(), &c).unwrap();
        let loaded = read_config_path(&dir.path().join("config.json"))
            .unwrap()
            .unwrap();
        assert_eq!(loaded.profiles[0].game_directory, c.profiles[0].game_directory);
    }
    #[test]
    fn persisted_settings_survive_reload() {
        let dir = tempfile::tempdir().unwrap();
        let mut c = config();
        persist_config(dir.path(), &c).unwrap();
        c.settings.language = "en".into();
        c.settings.animations = false;
        c.profiles[0].name = "Survival".into();
        persist_config(dir.path(), &c).unwrap();
        let loaded = read_config_path(&dir.path().join("config.json"))
            .unwrap()
            .unwrap();
        assert_eq!(loaded.settings.language, "en");
        assert!(!loaded.settings.animations);
        assert_eq!(loaded.profiles[0].name, "Survival");
    }
    #[test]
    fn community_server_is_optional_and_validated() {
        assert!(config().settings.community_server.is_empty());
        let mut c = config();
        c.settings.community_server = "http://192.168.1.20:8787".into();
        assert!(c.validate().is_ok());
        c.settings.community_server = "http://user:pw@evil".into();
        assert!(c.validate().is_err());
        c.settings.community_server = "file:///C:/Windows".into();
        assert!(c.validate().is_err());
        c.settings.community_server = "https://obi-lobby.obiclient.workers.dev/r/abcd2345".into();
        assert!(c.validate().is_ok());
        c.settings.community_server = "https://obi-lobby.obiclient.workers.dev/api/x".into();
        assert!(c.validate().is_err());
    }
    #[test]
    fn corrupt_config_is_preserved() {
        let dir = tempfile::tempdir().unwrap();
        let path = dir.path().join("config.json");
        std::fs::write(&path, b"corrupt").unwrap();
        assert!(read_config_path(&path).is_err());
        assert_eq!(std::fs::read(path).unwrap(), b"corrupt");
    }
    #[test]
    fn invalid_save_keeps_previous_config() {
        let dir = tempfile::tempdir().unwrap();
        let mut c = config();
        persist_config(dir.path(), &c).unwrap();
        c.profiles.clear();
        assert!(persist_config(dir.path(), &c).is_err());
        assert_eq!(
            read_config_path(&dir.path().join("config.json"))
                .unwrap()
                .unwrap()
                .profiles
                .len(),
            1
        );
    }
}
