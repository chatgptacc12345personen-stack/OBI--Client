//! OBI Studio AI over the OBI AI server (services/ai-proxy). The server holds the OpenAI key and the
//! prompts; the launcher only sends the player's words and the current design, together with a random
//! install id for the fair-use limits. The AI only PROPOSES: the frontend validates and normalizes the
//! answer (src/ai/planner.ts, studio/*.ts) and OBI code builds the models.
use serde::Serialize;
use std::path::Path;
use std::time::Duration;

/// Server address, written by scripts/deploy-ai-worker.ps1 (the Cloudflare Worker URL) and built into
/// the launcher; OBI_AI_URL overrides it (e.g. the local server of scripts/start-ai-server.ps1).
pub const DEFAULT_URL: &str = include_str!("../ai-server.url");

fn base_url() -> String {
    std::env::var("OBI_AI_URL").ok().filter(|u| u.starts_with("http")).unwrap_or_else(|| DEFAULT_URL.trim().into()).trim_end_matches('/').to_string()
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
pub struct AiStatus {
    /// server reachable and budget left
    ready: bool,
    /// what this server can design (empty: a server from before 0.0.40)
    kinds: Vec<String>,
    /// the server can look at a picture sent with the wish (since 1.0.0)
    images: bool,
    /// the server can change a picture or paint a new one (since 1.0.2)
    paints: bool,
    model: String,
    error: String,
}

/// Random id of this installation (no account or PC data), stored in the OBI data folder. It is not a
/// secret, it only lets the server count requests per player.
fn client_id(app_data: &Path) -> String {
    let f = app_data.join("ai-client-id");
    if let Ok(s) = std::fs::read_to_string(&f) {
        let s = s.trim().to_string();
        if s.len() >= 16 && s.chars().all(|c| c.is_ascii_hexdigit() || c == '-') {
            return s;
        }
    }
    use sha2::{Digest, Sha256};
    let mut h = Sha256::new();
    h.update(format!("{:?}{:?}{}{:p}", std::time::SystemTime::now(), std::time::Instant::now(), std::process::id(), &f));
    h.update(app_data.to_string_lossy().as_bytes());
    let id: String = h.finalize()[..16].iter().map(|x| format!("{x:02x}")).collect();
    let _ = std::fs::create_dir_all(app_data);
    let _ = std::fs::write(&f, &id);
    id
}

/// How a wish is paid when no free request is left: the player's sign-in at the OBI server and the most one wish may
/// cost. The server takes the credits; without the player's switch nothing of this is sent.
#[derive(Default)]
pub struct Pay {
    pub account: Option<String>,
    pub on: bool,
}
/// A changed or painted picture, the dearest wish (CREDITS in services/ai-proxy/core.mjs).
const MOST: u32 = 40;
impl Pay {
    fn head(&self, r: reqwest::RequestBuilder) -> reqwest::RequestBuilder {
        let r = r.header("X-OBI-Pay", if self.on { MOST } else { 0 });
        match self.account.as_deref().filter(|_| self.on) {
            Some(a) => r.header("X-OBI-Account", a),
            None => r,
        }
    }
}
/// Did the player switch on that the AI may use credits? Off until then.
pub fn pay_on(app_data: &Path) -> bool {
    std::fs::read_to_string(app_data.join("ai-credits")).is_ok_and(|s| s.trim() == "on")
}
pub fn set_pay(app_data: &Path, on: bool) -> Result<(), String> {
    std::fs::create_dir_all(app_data).map_err(|e| e.to_string())?;
    std::fs::write(app_data.join("ai-credits"), if on { "on" } else { "off" }).map_err(|e| e.to_string())
}

/// A key with its own AI requests (from the OBI team, or from the time of OBI Premium), stored in the OBI data
/// folder. Nobody needs one: everybody has free requests, and credits after that.
pub fn saved_key(app_data: &Path) -> Option<String> {
    let s = std::fs::read_to_string(app_data.join("premium-key")).ok()?;
    let s = s.trim().to_string();
    valid_key(&s).then_some(s)
}

fn valid_key(s: &str) -> bool {
    (8..=128).contains(&s.len()) && s.chars().all(|c| c.is_ascii_alphanumeric() || c == '-' || c == '_')
}

/// Saves (or with an empty text removes) the key.
pub fn set_key(app_data: &Path, key: &str) -> Result<(), String> {
    let f = app_data.join("premium-key");
    let key = key.trim();
    if key.is_empty() {
        let _ = std::fs::remove_file(f);
        return Ok(());
    }
    if !valid_key(key) {
        return Err("bad_code".into());
    }
    std::fs::create_dir_all(app_data).map_err(|e| e.to_string())?;
    std::fs::write(f, key).map_err(|e| e.to_string())
}

/// Requests left and the credits of the player, as the servers count them.
pub async fn quota(app_data: &Path, pay: &Pay) -> Result<serde_json::Value, String> {
    let mut r = pay.head(reqwest::Client::new().get(format!("{}/v1/quota", base_url())).timeout(Duration::from_secs(5)).header("X-OBI-Client", client_id(app_data)));
    if let Some(k) = saved_key(app_data) {
        r = r.bearer_auth(k);
    }
    let r = r.send().await.map_err(|_| "AI server not reachable".to_string())?;
    if !r.status().is_success() {
        return Err("AI server not reachable".into());
    }
    let mut j: serde_json::Value = r.json().await.map_err(|_| "AI answer was not valid JSON".to_string())?;
    j["hasKey"] = serde_json::json!(saved_key(app_data).is_some());
    j["payOn"] = serde_json::json!(pay.on);
    Ok(j)
}

pub async fn status() -> AiStatus {
    let r = reqwest::Client::new().get(format!("{}/health", base_url())).timeout(Duration::from_secs(3)).send().await;
    match r {
        Ok(r) if r.status().is_success() => {
            let j: serde_json::Value = r.json().await.unwrap_or_default();
            let open = j["open"].as_bool().unwrap_or(true);
            AiStatus {
                ready: open,
                kinds: j["kinds"].as_array().into_iter().flatten().filter_map(|k| k.as_str().map(String::from)).collect(),
                images: j["images"] == true,
                paints: j["paints"] == true,
                model: j["model"].as_str().unwrap_or("").into(),
                error: if open { String::new() } else { "Daily AI budget used up".into() },
            }
        }
        _ => AiStatus { ready: false, kinds: vec![], images: false, paints: false, model: String::new(), error: "AI server not reachable".into() },
    }
}

async fn post(app_data: &Path, pay: &Pay, path: &str, body: serde_json::Value) -> Result<serde_json::Value, String> {
    let mut req = reqwest::Client::new()
        .post(format!("{}{path}", base_url()))
        // one web lookup can mean three model calls
        .timeout(Duration::from_secs(120))
        .header("X-OBI-Client", client_id(app_data))
        .json(&body);
    req = pay.head(req);
    if let Some(k) = saved_key(app_data) {
        req = req.bearer_auth(k);
    }
    let r = req.send().await.map_err(|_| "AI server not reachable".to_string())?;
    let ok = r.status().is_success();
    let j: serde_json::Value = r.json().await.map_err(|_| "AI answer was not valid JSON".to_string())?;
    if !ok {
        // "free-used": the free requests of this period are used up (the launcher offers credits)
        return Err(j["code"].as_str().or(j["error"].as_str()).unwrap_or("AI request failed").to_string());
    }
    Ok(j)
}

fn check_text(text: &str) -> Result<(), String> {
    check_text_max(text, 500)
}

fn check_text_max(text: &str, max: usize) -> Result<(), String> {
    if text.trim().is_empty() || text.chars().count() > max {
        return Err("Invalid AI request".into());
    }
    Ok(())
}

/// Ask the planner for ONE proposal. Returns the raw JSON object (validated in the frontend).
pub async fn plan(app_data: &Path, pay: &Pay, area: &str, text: &str) -> Result<serde_json::Value, String> {
    const AREAS: [&str; 6] = ["Client Preset", "HUD", "Skin", "Sky", "Item", "Sound"];
    if !AREAS.contains(&area) {
        return Err("Invalid AI request".into());
    }
    check_text(text)?;
    post(app_data, pay, "/v1/plan", serde_json::json!({"area": area, "text": text.trim()})).await
}

/// A small picture as data URL (the launcher shrinks it); same limit as MAX_IMAGE in services/ai-proxy/core.mjs.
fn image_ok(s: &str) -> bool {
    let data = ["jpeg", "png", "webp"].iter().find_map(|t| s.strip_prefix(&format!("data:image/{t};base64,")));
    s.len() <= 260_000 && data.is_some_and(|d| !d.is_empty() && d.bytes().all(|b| b.is_ascii_alphanumeric() || b == b'+' || b == b'/' || b == b'='))
}

/// What belongs to the conversation of a wish: the picture the player attached (nothing is sent unless they
/// attached one), whether it is remembered from an earlier wish, and the last few wishes with their answers.
#[derive(serde::Deserialize, Default)]
#[serde(rename_all = "camelCase", default)]
pub struct Talk {
    image: Option<String>,
    remembered: bool,
    earlier: Vec<Said>,
}
#[derive(serde::Deserialize, Serialize)]
pub struct Said {
    you: String,
    did: String,
}

fn cut(s: &str, max: usize) -> String {
    s.chars().take(max).collect()
}

/// Ask the design builder for a complete design plan (sword, sky, skin or tool).
pub async fn design(app_data: &Path, pay: &Pay, kind: &str, text: &str, current: &serde_json::Value, talk: &Talk) -> Result<serde_json::Value, String> {
    if !["sword", "sky", "skin", "tool", "crosshair", "cape", "sound", "preset", "effects", "anim", "outline", "items"].contains(&kind) {
        return Err("Invalid AI request".into());
    }
    // "Himmel aus Foto" sends a small color grid of the photo as text ("PHOTO\n…"), never the image
    check_text_max(text, if kind == "sky" && text.starts_with("PHOTO\n") { 2000 } else { 500 })?;
    // own AI shapes ("Banane als Schwert") carry their parts list in the current design
    if serde_json::to_string(current).map_err(|e| e.to_string())?.len() > 16000 {
        return Err("Invalid AI request".into());
    }
    let text = if text.starts_with("PHOTO\n") { text } else { text.trim() };
    let mut body = serde_json::json!({"kind": kind, "text": text, "current": current, "v": 2, "remembered": talk.remembered});
    // the server counts UTF-16 units; 140 characters never go over its limit
    let last = talk.earlier.len().saturating_sub(6);
    body["earlier"] = talk.earlier[last..].iter().map(|s| serde_json::json!({"you": cut(&s.you, 140), "did": cut(&s.did, 200)})).collect();
    if let Some(i) = talk.image.as_deref() {
        if !image_ok(i) {
            return Err("Invalid AI request".into());
        }
        body["image"] = i.into();
    }
    post(app_data, pay, "/v1/design", body).await
}

/// Change a picture (or, without one, paint a new one). Returns { image: data URL }.
/// part: the paid wish that led to it, so both together cost the price of a picture.
pub async fn picture(app_data: &Path, pay: &Pay, text: &str, image: Option<&str>, cutout: bool, ratio: f64, part: Option<&str>) -> Result<serde_json::Value, String> {
    check_text_max(text, 700)?;
    if image.is_some_and(|i| !image_ok(i)) || !(ratio.is_finite() && ratio > 0.0) {
        return Err("Invalid AI request".into());
    }
    post(app_data, pay, "/v1/picture", serde_json::json!({"text": text.trim(), "image": image, "cutout": cutout, "ratio": ratio, "part": part})).await
}

/// Old versions downloaded a local model (about 1.3 GB) into <data>/ai: free that space once.
pub fn remove_old_local_ai(app_data: &Path) {
    let dir = app_data.join("ai");
    if dir.join("Qwen3.5-2B-Q4_K_M.gguf").exists() || dir.join("runtime").exists() || dir.join("llama-b12966-cpu.zip").exists() {
        let _ = std::fs::remove_dir_all(dir);
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn client_id_is_stable_and_hex() {
        let d = tempfile::tempdir().unwrap();
        let a = client_id(d.path());
        assert_eq!(a.len(), 32);
        assert!(a.chars().all(|c| c.is_ascii_hexdigit()));
        assert_eq!(client_id(d.path()), a);
        let e = tempfile::tempdir().unwrap();
        assert_ne!(client_id(e.path()), a);
    }

    #[test]
    fn key_is_checked_and_removable() {
        let d = tempfile::tempdir().unwrap();
        assert!(saved_key(d.path()).is_none());
        assert!(set_key(d.path(), "bad key with spaces").is_err());
        set_key(d.path(), " obi-PREMIUM_1234 ").unwrap();
        assert_eq!(saved_key(d.path()).as_deref(), Some("obi-PREMIUM_1234"));
        set_key(d.path(), "").unwrap();
        assert!(saved_key(d.path()).is_none());
    }

    #[test]
    fn credits_are_only_used_after_the_switch() {
        let d = tempfile::tempdir().unwrap();
        assert!(!pay_on(d.path()));
        set_pay(d.path(), true).unwrap();
        assert!(pay_on(d.path()));
        set_pay(d.path(), false).unwrap();
        assert!(!pay_on(d.path()));
        let head = |p: Pay| p.head(reqwest::Client::new().get("https://example.com")).build().unwrap().headers().clone();
        let off = head(Pay { account: Some("a".into()), on: false });
        assert!(off["X-OBI-Pay"] == "0" && !off.contains_key("X-OBI-Account"));
        let on = head(Pay { account: Some("a".into()), on: true });
        assert!(on["X-OBI-Pay"] == "40" && on["X-OBI-Account"] == "a");
    }

    #[test]
    fn rejects_bad_requests_without_network() {
        let d = tempfile::tempdir().unwrap();
        tauri::async_runtime::block_on(async {
            assert!(design(d.path(), &Pay::default(), "rocket", "x", &serde_json::json!({}), &Talk::default()).await.is_err());
            assert!(design(d.path(), &Pay::default(), "tool", "  ", &serde_json::json!({}), &Talk::default()).await.is_err());
            assert!(design(d.path(), &Pay::default(), "items", "x", &serde_json::json!({}), &Talk { image: Some("https://example.com/a.png".into()), ..Talk::default() }).await.is_err());
            assert!(picture(d.path(), &Pay::default(), " ", None, true, 1.0, None).await.is_err());
            assert!(picture(d.path(), &Pay::default(), "x", Some("file:///c"), true, 1.0, None).await.is_err());
            assert!(picture(d.path(), &Pay::default(), "x", None, true, f64::NAN, None).await.is_err());
            assert!(image_ok("data:image/jpeg;base64,/9j/4AAQ==") && !image_ok("data:image/svg+xml;base64,AAAA"));
            assert!(plan(d.path(), &Pay::default(), "Nope", "x").await.is_err());
            assert!(plan(d.path(), &Pay::default(), "HUD", &"a".repeat(501)).await.is_err());
        });
    }

    #[test]
    fn removes_only_the_old_model_folder() {
        let d = tempfile::tempdir().unwrap();
        std::fs::create_dir_all(d.path().join("ai")).unwrap();
        std::fs::write(d.path().join("ai/notes.txt"), "keep").unwrap();
        remove_old_local_ai(d.path());
        assert!(d.path().join("ai/notes.txt").exists());
        std::fs::write(d.path().join("ai/Qwen3.5-2B-Q4_K_M.gguf"), "x").unwrap();
        remove_old_local_ai(d.path());
        assert!(!d.path().join("ai").exists());
    }
}
