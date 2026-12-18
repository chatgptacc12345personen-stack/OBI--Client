//! Native public-client OAuth. No client secret, no foreign application IDs.
use base64::{engine::general_purpose::URL_SAFE_NO_PAD, Engine};
use serde::{Deserialize, Serialize};
use serde_json::{json, Value};
use sha2::{Digest, Sha256};
use std::time::{Duration, Instant};
use tokio::{
    io::{AsyncReadExt, AsyncWriteExt},
    net::TcpListener,
};
use zeroize::Zeroizing;
pub mod vault;
pub type Result<T> = std::result::Result<T, String>;
const AUTHORIZE: &str = "https://login.microsoftonline.com/consumers/oauth2/v2.0/authorize";
const TOKEN: &str = "https://login.microsoftonline.com/consumers/oauth2/v2.0/token";
const SCOPES: &str = "XboxLive.signin XboxLive.offline_access";

#[derive(Clone, Serialize)]
pub struct Account {
    pub name: String,
    pub uuid: String,
    pub skin_data_url: Option<String>,
}
pub struct Session {
    pub account: Account,
    pub access_token: Zeroizing<String>,
    pub xuid: String,
    pub client_id: String,
    pub expires: Instant,
}
// Public application ID registered by the ONYX project owner. Not a secret.
const ONYX_CLIENT_ID: &str = "aa50b5af-1c39-493e-b932-8ce8518dd09f";
pub fn client_id() -> Result<String> {
    let id = std::env::var("ONYX_MICROSOFT_CLIENT_ID")
        .ok()
        .or_else(|| option_env!("ONYX_MICROSOFT_CLIENT_ID").map(str::to_owned))
        .unwrap_or_else(|| ONYX_CLIENT_ID.to_owned());
    validate_id(&id)?;
    Ok(id)
}
fn validate_id(id: &str) -> Result<()> {
    if id.len() != 36
        || id.bytes().enumerate().any(|(i, b)| {
            if [8, 13, 18, 23].contains(&i) {
                b != b'-'
            } else {
                !b.is_ascii_hexdigit()
            }
        })
        || id.bytes().all(|b| b == b'0' || b == b'-')
    {
        return Err("Invalid Microsoft application ID".into());
    }
    Ok(())
}
fn target(id: &str) -> String {
    format!("ONYX/{id}/microsoft-refresh")
}
fn random() -> Result<Zeroizing<String>> {
    let mut bytes = [0u8; 32];
    getrandom::fill(&mut bytes).map_err(|_| "Secure random generator unavailable")?;
    Ok(Zeroizing::new(URL_SAFE_NO_PAD.encode(bytes)))
}
pub fn challenge(verifier: &str) -> String {
    URL_SAFE_NO_PAD.encode(Sha256::digest(verifier.as_bytes()))
}
fn client() -> Result<reqwest::Client> {
    reqwest::Client::builder()
        .https_only(true)
        .timeout(Duration::from_secs(30))
        .redirect(reqwest::redirect::Policy::none())
        .user_agent("ONYX-Client/0.0.1")
        .build()
        .map_err(|_| "Authentication network setup failed".into())
}
async fn json_response(mut response: reqwest::Response) -> Result<Value> {
    let status = response.status();
    let stage = match response.url().host_str().unwrap_or("") {
        "login.microsoftonline.com" => "Microsoft OAuth",
        "user.auth.xboxlive.com" => "Xbox Live",
        "xsts.auth.xboxlive.com" => "Xbox XSTS",
        "api.minecraftservices.com" => "Minecraft Services",
        _ => "Authentication",
    };
    let mut body = Zeroizing::new(Vec::new());
    while let Some(chunk) = response
        .chunk()
        .await
        .map_err(|_| "Authentication connection interrupted")?
    {
        if body.len() + chunk.len() > 1024 * 1024 {
            return Err("Authentication response too large".into());
        }
        body.extend_from_slice(&chunk);
    }
    if !status.is_success() {
        let reason = match status.as_u16(){401=>"Sign-in expired or invalid. Please sign in again.",403=>"Access denied. Check app approval, Xbox account eligibility and Minecraft ownership.",429=>"Too many sign-in attempts. Please wait.",_=>"Authentication service failed. Please retry later."};
        let detail = service_detail(&body);
        return Err(format!(
            "{stage}: HTTP {} — {reason}{}",
            status.as_u16(),
            detail.map(|d| format!(" [{d}]")).unwrap_or_default()
        ));
    }
    serde_json::from_slice(&body).map_err(|_| "Invalid authentication response".into())
}
/// Extracts the non-secret diagnostic field of a failed auth response:
/// Minecraft `errorMessage`, Xbox `XErr` code, or Microsoft `error` code.
/// Never returns tokens; output is length-limited and single-line.
pub fn service_detail(body: &[u8]) -> Option<String> {
    let v: Value = serde_json::from_slice(body).ok()?;
    let text = if let Some(m) = v["errorMessage"].as_str() {
        m.to_owned()
    } else if let Some(x) = v["XErr"].as_u64() {
        let hint = match x {
            2148916233 => "no Xbox profile for this account",
            2148916235 => "Xbox Live not available in this country",
            2148916236 | 2148916237 => "adult verification required (South Korea)",
            2148916238 => "child account must be added to a family",
            _ => "Xbox account restriction",
        };
        format!("XErr {x}: {hint}")
    } else if let Some(e) = v["error"].as_str() {
        e.to_owned()
    } else {
        return None;
    };
    let clean: String = text
        .chars()
        .filter(|c| !c.is_control())
        .take(200)
        .collect();
    (!clean.is_empty()).then_some(clean)
}
async fn post_json(c: &reqwest::Client, url: &str, body: Value) -> Result<Value> {
    json_response(
        c.post(url)
            .json(&body)
            .send()
            .await
            .map_err(|_| "Authentication network request failed")?,
    )
    .await
}
#[derive(Deserialize)]
struct Tokens {
    access_token: String,
    #[serde(default)]
    refresh_token: Option<String>,
}
async fn token_request(c: &reqwest::Client, params: &[(&str, &str)]) -> Result<Tokens> {
    let v = json_response(
        c.post(TOKEN)
            .form(params)
            .send()
            .await
            .map_err(|_| "Microsoft sign-in connection failed")?,
    )
    .await?;
    serde_json::from_value(v).map_err(|_| "Microsoft did not return an access token".into())
}
pub struct Pending {
    pub url: String,
    listener: TcpListener,
    /// The same port on [::1]: some computers look up "localhost" there first.
    listener6: Option<TcpListener>,
    state: Zeroizing<String>,
    verifier: Zeroizing<String>,
    redirect: String,
    id: String,
}
/// Opens the callback on both local addresses, on a port where nobody else answers for "localhost".
async fn listen() -> Result<(TcpListener, Option<TcpListener>, u16)> {
    let mut last = None;
    for _ in 0..8 {
        let v4 = TcpListener::bind("127.0.0.1:0")
            .await
            .map_err(|_| "Cannot open local sign-in callback")?;
        let port = v4
            .local_addr()
            .map_err(|_| "Cannot read callback address")?
            .port();
        match TcpListener::bind(("::1", port)).await {
            Ok(v6) => return Ok((v4, Some(v6), port)),
            // the port is taken on [::1]: another one. No IPv6 here: IPv4 alone.
            Err(_) => last = Some((v4, None, port)),
        }
    }
    last.ok_or_else(|| "Cannot open local sign-in callback".into())
}
pub async fn begin() -> Result<Pending> {
    let id = client_id()?;
    let (listener, listener6, port) = listen().await?;
    let redirect = format!("http://localhost:{port}/");
    let state = random()?;
    let verifier = random()?;
    let mut url = reqwest::Url::parse(AUTHORIZE).map_err(|_| "Invalid authorization endpoint")?;
    url.query_pairs_mut().extend_pairs([
        ("client_id", id.as_str()),
        ("response_type", "code"),
        ("redirect_uri", redirect.as_str()),
        ("scope", SCOPES),
        ("state", state.as_str()),
        ("code_challenge", challenge(&verifier).as_str()),
        ("code_challenge_method", "S256"),
        ("prompt", "select_account"),
    ]);
    Ok(Pending {
        url: url.to_string(),
        listener,
        listener6,
        state,
        verifier,
        redirect,
        id,
    })
}
pub fn callback_code(request: &str, expected_state: &str) -> Result<Zeroizing<String>> {
    let line = request.lines().next().ok_or("Empty callback")?;
    let mut parts = line.split_whitespace();
    if parts.next() != Some("GET") {
        return Err("Invalid callback method".into());
    }
    let path = parts.next().ok_or("Invalid callback path")?;
    if !path.starts_with("/?") {
        return Err("Invalid callback path".into());
    }
    let url = reqwest::Url::parse(&format!("http://localhost{path}"))
        .map_err(|_| "Invalid callback URL")?;
    let pairs: Vec<_> = url.query_pairs().collect();
    let states: Vec<_> = pairs.iter().filter(|(k, _)| k == "state").collect();
    if states.len() != 1 || states[0].1 != expected_state {
        return Err("Sign-in state mismatch; callback rejected".into());
    }
    if pairs.iter().any(|(k, _)| k == "error") {
        return Err("Microsoft sign-in was cancelled or denied".into());
    }
    let codes: Vec<_> = pairs.iter().filter(|(k, _)| k == "code").collect();
    if codes.len() != 1 || codes[0].1.is_empty() {
        return Err("Missing or duplicate authorization code".into());
    }
    Ok(Zeroizing::new(codes[0].1.to_string()))
}
/// Sign-in progress stages reported to the UI (never contain secrets).
pub const STAGES: [&str; 6] = ["browser", "microsoft", "xbox", "xsts", "minecraft", "profile"];

#[derive(Clone, Copy, PartialEq)]
enum Page {
    Done,
    Denied,
    Old,
}

fn callback_page(page: Page) -> String {
    let ok = page == Page::Done;
    let (title, text) = match page {
        Page::Done => ("Angemeldet · Signed in", "Du kannst dieses Fenster schließen und zu OBI zurückkehren.<br>You can close this tab and return to OBI."),
        Page::Denied => ("Nicht angemeldet · Not signed in", "Microsoft hat die Anmeldung abgebrochen. Klicke in OBI noch einmal auf Anmelden.<br>Microsoft cancelled the sign-in. Click sign in again in OBI."),
        Page::Old => ("Alter Link · Old link", "Dieser Tab gehört zu einer früheren Anmeldung. Schließe ihn und nimm den neuesten Tab aus OBI.<br>This tab belongs to an earlier sign-in. Close it and use the newest one from OBI."),
    };
    format!(
        "<!doctype html><html lang=de><meta charset=utf-8><meta name=viewport content='width=device-width'><title>OBI</title>\
<style>html{{background:#050409;color:#ece8f5;font:15px/1.6 'Segoe UI',system-ui,sans-serif;height:100%}}\
body{{margin:0;height:100%;display:grid;place-items:center}}main{{text-align:center;padding:40px}}\
b{{display:inline-grid;place-items:center;width:56px;height:56px;border-radius:16px;margin-bottom:18px;background:#b99ae722;color:#b99ae7;font-size:26px}}\
h1{{font-size:22px;margin:0 0 6px;font-weight:600}}p{{margin:0;color:#9a94ad}}</style>\
<main><b>{}</b><h1>{title}</h1><p>{text}</p></main></html>",
        if ok { "✓" } else { "!" }
    )
}

/// Waits for the browser redirect. Ignores empty pre-connections and unrelated
/// requests (e.g. /favicon.ico) instead of failing on the first socket.
async fn await_code(pending: &Pending) -> Result<Zeroizing<String>> {
    loop {
        let accepted = match &pending.listener6 {
            Some(v6) => tokio::select! {
                a = pending.listener.accept() => a,
                b = v6.accept() => b,
            },
            None => pending.listener.accept().await,
        };
        // a browser that hangs up early must not end the sign-in
        let Ok((mut socket, _)) = accepted else {
            tokio::time::sleep(Duration::from_millis(50)).await;
            continue;
        };
        let mut bytes = Zeroizing::new(Vec::new());
        let mut buf = [0u8; 2048];
        let read = tokio::time::timeout(Duration::from_secs(10), async {
            loop {
                let n = socket.read(&mut buf).await.map_err(|_| "Cannot read sign-in callback")?;
                if n == 0 {
                    break;
                }
                bytes.extend_from_slice(&buf[..n]);
                if bytes.len() > 16384 {
                    return Err::<(), String>("Callback exceeds size limit".into());
                }
                if bytes.windows(4).any(|b| b == b"\r\n\r\n") {
                    break;
                }
            }
            Ok(())
        })
        .await;
        if !matches!(read, Ok(Ok(()))) || bytes.is_empty() {
            continue; // speculative/empty browser connection
        }
        let Ok(request) = std::str::from_utf8(&bytes) else { continue };
        let first = request.lines().next().unwrap_or("");
        if !first.starts_with("GET /?") {
            let _ = socket
                .write_all(b"HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n")
                .await;
            continue;
        }
        let result = callback_code(request, &pending.state);
        // a tab from an earlier try (or a foreign page) must not end this sign-in either: it is told so, we go on waiting
        let kind = match &result {
            Ok(_) => Page::Done,
            Err(e) if e.starts_with("Microsoft sign-in was cancelled") => Page::Denied,
            Err(_) => Page::Old,
        };
        let page = callback_page(kind);
        let reply = format!("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nCache-Control: no-store\r\nContent-Security-Policy: default-src 'none'; style-src 'unsafe-inline'\r\nConnection: close\r\nContent-Length: {}\r\n\r\n{page}", page.len());
        let _ = socket.write_all(reply.as_bytes()).await;
        let _ = socket.shutdown().await;
        if kind != Page::Old {
            return result;
        }
    }
}

pub async fn finish(pending: Pending, stage: impl Fn(&str) + Send + Sync) -> Result<Session> {
    let code = tokio::time::timeout(Duration::from_secs(300), await_code(&pending))
        .await
        .map_err(|_| "Sign-in timed out after 5 minutes")??;
    stage("microsoft");
    let c = client()?;
    let tokens = token_request(
        &c,
        &[
            ("client_id", &pending.id),
            ("grant_type", "authorization_code"),
            ("code", code.as_str()),
            ("redirect_uri", &pending.redirect),
            ("code_verifier", pending.verifier.as_str()),
            ("scope", SCOPES),
        ],
    )
    .await?;
    let access = Zeroizing::new(tokens.access_token);
    let refresh = tokens.refresh_token.map(Zeroizing::new);
    let session = minecraft_session(&c, &access, &pending.id, &stage).await?;
    let refresh = refresh.ok_or("No refresh token returned; sign-in was not stored")?;
    vault::put(&target(&pending.id), &refresh)?;
    Ok(session)
}
pub async fn restore() -> Result<Option<Session>> {
    let id = client_id()?;
    let Some(refresh) = vault::get(&target(&id))? else {
        return Ok(None);
    };
    let c = client()?;
    let tokens = token_request(
        &c,
        &[
            ("client_id", &id),
            ("grant_type", "refresh_token"),
            ("refresh_token", refresh.as_str()),
            ("scope", SCOPES),
        ],
    )
    .await?;
    if let Some(new) = tokens.refresh_token {
        let new = Zeroizing::new(new);
        vault::put(&target(&id), &new)?;
    }
    let access = Zeroizing::new(tokens.access_token);
    Ok(Some(minecraft_session(&c, &access, &id, &|_| {}).await?))
}
pub fn logout() -> Result<()> {
    vault::delete(&target(&client_id()?))
}
pub fn require_ownership(v: &Value) -> Result<()> {
    if !v["items"].as_array().is_some_and(|items| {
        items.iter().any(|i| {
            matches!(
                i["name"].as_str(),
                Some("game_minecraft" | "product_minecraft")
            )
        })
    }) {
        return Err("Minecraft Java ownership could not be verified".into());
    }
    Ok(())
}
// Optional avatar is obtained only from the authenticated Minecraft profile.
async fn load_skin(c: &reqwest::Client, profile: &Value) -> Option<String> {
    let raw = profile["skins"]
        .as_array()?
        .iter()
        .find(|s| s["state"] == "ACTIVE")?["url"]
        .as_str()?;
    let mut url = reqwest::Url::parse(raw).ok()?;
    if url.host_str() != Some("textures.minecraft.net")
        || !url.path().starts_with("/texture/")
        || !matches!(url.scheme(), "http" | "https")
    {
        return None;
    }
    url.set_scheme("https").ok()?;
    let mut response = c
        .get(url)
        .timeout(Duration::from_secs(8))
        .send()
        .await
        .ok()?;
    if !response.status().is_success() {
        return None;
    }
    let mut bytes = Vec::new();
    while let Some(chunk) = response.chunk().await.ok()? {
        if bytes.len() + chunk.len() > 1024 * 1024 {
            return None;
        }
        bytes.extend_from_slice(&chunk);
    }
    if !bytes.starts_with(b"\x89PNG\r\n\x1a\n") {
        return None;
    }
    Some(format!(
        "data:image/png;base64,{}",
        base64::engine::general_purpose::STANDARD.encode(bytes)
    ))
}
async fn minecraft_session(
    c: &reqwest::Client,
    access: &str,
    id: &str,
    stage: &(dyn Fn(&str) + Sync),
) -> Result<Session> {
    stage("xbox");
    let xbox=post_json(c,"https://user.auth.xboxlive.com/user/authenticate",json!({"Properties":{"AuthMethod":"RPS","SiteName":"user.auth.xboxlive.com","RpsTicket":format!("d={access}")},"RelyingParty":"http://auth.xboxlive.com","TokenType":"JWT"})).await?;
    let token = xbox["Token"]
        .as_str()
        .ok_or("Xbox sign-in returned no token")?;
    stage("xsts");
    let xsts=post_json(c,"https://xsts.auth.xboxlive.com/xsts/authorize",json!({"Properties":{"SandboxId":"RETAIL","UserTokens":[token]},"RelyingParty":"rp://api.minecraftservices.com/","TokenType":"JWT"})).await?;
    let hash = xsts
        .pointer("/DisplayClaims/xui/0/uhs")
        .and_then(Value::as_str)
        .ok_or("Xbox user hash missing")?;
    let token = xsts["Token"]
        .as_str()
        .ok_or("Xbox authorization returned no token")?;
    stage("minecraft");
    let mc = post_json(
        c,
        "https://api.minecraftservices.com/authentication/login_with_xbox",
        json!({"identityToken":format!("XBL3.0 x={hash};{token}")}),
    )
    .await?;
    let access = Zeroizing::new(
        mc["access_token"]
            .as_str()
            .ok_or("Minecraft token missing")?
            .to_owned(),
    );
    let ownership = json_response(
        c.get("https://api.minecraftservices.com/entitlements/mcstore")
            .bearer_auth(access.as_str())
            .send()
            .await
            .map_err(|_| "Cannot verify Minecraft ownership")?,
    )
    .await?;
    require_ownership(&ownership)?;
    stage("profile");
    let profile = json_response(
        c.get("https://api.minecraftservices.com/minecraft/profile")
            .bearer_auth(access.as_str())
            .send()
            .await
            .map_err(|_| "Cannot load Minecraft profile")?,
    )
    .await?;
    let uuid = profile["id"]
        .as_str()
        .filter(|s| s.len() == 32 && s.bytes().all(|b| b.is_ascii_hexdigit()))
        .ok_or("Invalid Minecraft profile UUID")?
        .to_owned();
    let name = profile["name"]
        .as_str()
        .filter(|s| !s.is_empty())
        .ok_or("Minecraft profile name missing")?
        .to_owned();
    let skin_data_url = load_skin(c, &profile).await;
    Ok(Session {
        account: Account {
            name,
            uuid,
            skin_data_url,
        },
        access_token: access,
        xuid: xsts
            .pointer("/DisplayClaims/xui/0/xid")
            .and_then(Value::as_str)
            .unwrap_or("")
            .into(),
        client_id: id.into(),
        expires: Instant::now()
            + Duration::from_secs(mc["expires_in"].as_u64().unwrap_or(0).min(86400)),
    })
}
#[cfg(windows)]
pub fn open_browser(url: &str) -> Result<()> {
    if !url.starts_with(&format!("{AUTHORIZE}?")) {
        return Err("Invalid browser destination".into());
    }
    let url: Vec<u16> = url.encode_utf16().chain(Some(0)).collect();
    let verb: Vec<u16> = "open".encode_utf16().chain(Some(0)).collect();
    let result = unsafe {
        windows_sys::Win32::UI::Shell::ShellExecuteW(
            std::ptr::null_mut(),
            verb.as_ptr(),
            url.as_ptr(),
            std::ptr::null(),
            std::ptr::null(),
            1,
        )
    };
    if result as isize <= 32 {
        return Err("Could not open the system browser".into());
    }
    Ok(())
}
#[cfg(not(windows))]
pub fn open_browser(_: &str) -> Result<()> {
    Err("Windows desktop required".into())
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn service_detail_explains_without_secrets() {
        assert_eq!(
            service_detail(br#"{"path":"/authentication/login_with_xbox","errorMessage":"Invalid app registration, see https://aka.ms/AppRegInfo for more information"}"#).as_deref(),
            Some("Invalid app registration, see https://aka.ms/AppRegInfo for more information")
        );
        assert_eq!(
            service_detail(br#"{"Identity":"0","XErr":2148916233,"Message":""}"#).as_deref(),
            Some("XErr 2148916233: no Xbox profile for this account")
        );
        assert_eq!(service_detail(br#"{"error":"invalid_grant","error_description":"AADSTS..."}"#).as_deref(), Some("invalid_grant"));
        assert_eq!(service_detail(br#"{"access_token":"secret"}"#), None);
        assert_eq!(service_detail(b"not json"), None);
    }
    #[tokio::test]
    async fn callback_survives_preconnect_and_favicon() {
        let pending = Pending {
            url: String::new(),
            listener: TcpListener::bind("127.0.0.1:0").await.unwrap(),
            listener6: None,
            state: Zeroizing::new("s1".into()),
            verifier: Zeroizing::new("v".into()),
            redirect: String::new(),
            id: String::new(),
        };
        let addr = pending.listener.local_addr().unwrap();
        let browser = tokio::spawn(async move {
            // Chrome-style empty speculative connection
            drop(tokio::net::TcpStream::connect(addr).await.unwrap());
            let mut s = tokio::net::TcpStream::connect(addr).await.unwrap();
            s.write_all(b"GET /favicon.ico HTTP/1.1\r\nHost: localhost\r\n\r\n").await.unwrap();
            drop(s);
            // a tab from an earlier try is told so and does not end this one
            let mut s = tokio::net::TcpStream::connect(addr).await.unwrap();
            s.write_all(b"GET /?code=old&state=s0 HTTP/1.1\r\nHost: localhost\r\n\r\n").await.unwrap();
            let mut page = Vec::new();
            s.read_to_end(&mut page).await.unwrap();
            assert!(String::from_utf8(page).unwrap().contains("Old link"));
            let mut s = tokio::net::TcpStream::connect(addr).await.unwrap();
            s.write_all(b"GET /?code=abc&state=s1 HTTP/1.1\r\nHost: localhost\r\n\r\n").await.unwrap();
            let mut page = Vec::new();
            s.read_to_end(&mut page).await.unwrap();
            String::from_utf8(page).unwrap()
        });
        let code = await_code(&pending).await.unwrap();
        assert_eq!(code.as_str(), "abc");
        assert!(browser.await.unwrap().contains("200 OK"));
    }
    #[test]
    fn pkce_rfc7636() {
        assert_eq!(
            challenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"),
            "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"
        );
    }
    #[test]
    fn callback_rejects_csrf_and_duplicates() {
        assert!(callback_code("GET /?code=a&state=wrong HTTP/1.1", "right").is_err());
        assert!(callback_code("GET /?code=a&code=b&state=right HTTP/1.1", "right").is_err());
        assert!(callback_code("GET /?code=a&state=right&state=right HTTP/1.1", "right").is_err());
        assert_eq!(
            callback_code("GET /?code=a%2Bb&state=right HTTP/1.1", "right")
                .unwrap()
                .as_str(),
            "a+b"
        );
    }
    #[test]
    fn no_fake_ownership() {
        assert!(require_ownership(&json!({"items":[]})).is_err());
        assert!(require_ownership(&json!({"items":[{"name":"unrelated"}]})).is_err());
        assert!(require_ownership(&json!({"items":[{"name":"game_minecraft"}]})).is_ok());
    }
    #[test]
    fn registered_owner_client_id_is_valid() {
        assert!(validate_id(ONYX_CLIENT_ID).is_ok());
        assert!(validate_id("").is_err());
        assert!(validate_id("00000000-0000-0000-0000-000000000000").is_err());
    }
}
