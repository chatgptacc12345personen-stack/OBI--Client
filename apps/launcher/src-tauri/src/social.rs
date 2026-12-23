//! Friends in the launcher (Community, Friends): the friends of your Microsoft account, the same list the
//! OBI menu shows in the game. Adding and removing happens in Minecraft's own friends list.
//! Off until switched on. You prove who you are with the player certificate Mojang issues; the Minecraft
//! sign-in itself only ever goes to Mojang. Asks the server only while the friends page is open.
use base64::{engine::general_purpose::STANDARD, Engine};
use serde_json::{json, Value};
use std::collections::HashMap;
use std::path::Path;

pub const SERVER: &str = "https://obi-social.obiclient.workers.dev";
const MOJANG: &str = "https://api.minecraftservices.com";
const MAX: usize = 512 * 1024;

#[derive(Default)]
pub struct Friends {
    token: String,
    me: String,
    /// Microsoft friends as last sent to the server
    sent: Option<Vec<String>>,
    people: HashMap<String, (String, Option<String>)>,
}

pub fn is_id(s: &str) -> bool {
    s.len() == 32 && s.bytes().all(|b| b.is_ascii_digit() || (b'a'..=b'f').contains(&b))
}
pub fn is_name(s: &str) -> bool {
    (2..=16).contains(&s.len()) && s.bytes().all(|b| b.is_ascii_alphanumeric() || b == b'_')
}
fn plain(id: &str) -> String {
    id.replace('-', "").to_ascii_lowercase()
}
fn dashed(id: &str) -> String {
    format!("{}-{}-{}-{}-{}", &id[..8], &id[8..12], &id[12..16], &id[16..20], &id[20..])
}

// ---- on and off

/// None = never chosen.
pub fn chosen(data: &Path) -> Option<bool> {
    serde_json::from_slice::<Value>(&std::fs::read(data.join("friends.json")).ok()?).ok()?["on"].as_bool()
}
pub fn choose(data: &Path, on: bool) -> Result<(), String> {
    std::fs::create_dir_all(data).map_err(|e| e.to_string())?;
    std::fs::write(data.join("friends.json"), json!({ "on": on }).to_string()).map_err(|e| e.to_string())
}
/// Hands the choice to the game (config/obi-cosmetics/social.json); what the mod keeps there stays.
pub fn apply(data: &Path, config: &Path) -> Result<(), String> {
    let Some(on) = chosen(data) else { return Ok(()) };
    let file = config.join("social.json");
    let mut v = std::fs::read(&file)
        .ok()
        .and_then(|b| serde_json::from_slice::<Value>(&b).ok())
        .filter(Value::is_object)
        .unwrap_or_else(|| json!({}));
    v["on"] = json!(on);
    std::fs::create_dir_all(config).map_err(|e| e.to_string())?;
    std::fs::write(file, v.to_string()).map_err(|e| e.to_string())
}

// ---- network

pub(crate) fn client() -> Result<reqwest::Client, String> {
    reqwest::Client::builder()
        .https_only(!cfg!(debug_assertions))
        .redirect(reqwest::redirect::Policy::none())
        .timeout(std::time::Duration::from_secs(10))
        .user_agent("OBI-Client")
        .build()
        .map_err(|e| e.to_string())
}
async fn bytes(mut r: reqwest::Response) -> Result<Vec<u8>, String> {
    let mut out = Vec::new();
    while let Some(c) = r.chunk().await.map_err(|_| "Friends: offline")? {
        out.extend_from_slice(&c);
        if out.len() > MAX {
            return Err("Friends: answer too large".into());
        }
    }
    Ok(out)
}
pub(crate) async fn call(c: &reqwest::Client, post: bool, url: &str, token: &str, body: Option<Value>) -> Result<(u16, Value), String> {
    let mut r = if post { c.post(url) } else { c.get(url) };
    if !token.is_empty() {
        r = r.bearer_auth(token);
    }
    if let Some(b) = body {
        r = r.json(&b);
    } else if post {
        r = r.header("content-length", "0");
    }
    let r = r.send().await.map_err(|_| "Friends: offline")?;
    let status = r.status().as_u16();
    Ok((status, serde_json::from_slice(&bytes(r).await?).unwrap_or(Value::Null)))
}

/// "-----BEGIN …-----" text to its bytes.
fn pem(s: &str) -> Result<Vec<u8>, String> {
    let b: String = s.lines().filter(|l| !l.starts_with("-----")).flat_map(|l| l.chars()).filter(|c| !c.is_whitespace()).collect();
    STANDARD.decode(b).map_err(|_| "Friends: player certificate unreadable".into())
}

/// The login message for the OBI server, from Mojang's certificate answer.
fn proof(cert: &Value, me: &str, nonce: &str) -> Result<Value, String> {
    let bad = || "Friends: player certificate unreadable".to_string();
    let key = pem(cert["keyPair"]["publicKey"].as_str().ok_or_else(bad)?)?;
    let private = pem(cert["keyPair"]["privateKey"].as_str().ok_or_else(bad)?)?;
    let sig = cert["publicKeySignatureV2"].as_str().ok_or_else(bad)?;
    let expires = chrono::DateTime::parse_from_rfc3339(cert["expiresAt"].as_str().ok_or_else(bad)?)
        .map_err(|_| bad())?
        .timestamp_millis();
    let pair = ring::signature::RsaKeyPair::from_pkcs8(&private).map_err(|_| bad())?;
    let mut out = vec![0; pair.public().modulus_len()];
    pair.sign(
        &ring::signature::RSA_PKCS1_SHA256,
        &ring::rand::SystemRandom::new(),
        format!("obi-social|{me}|{nonce}").as_bytes(),
        &mut out,
    )
    .map_err(|_| bad())?;
    Ok(json!({ "id": me, "expires": expires, "key": STANDARD.encode(key), "sig": sig, "nonce": nonce, "proof": STANDARD.encode(out) }))
}

async fn login(c: &reqwest::Client, me: &str, access: &str) -> Result<String, String> {
    let (s, nonce) = call(c, false, &format!("{SERVER}/api/nonce"), "", None).await?;
    let nonce = nonce["nonce"].as_str().filter(|_| s == 200).ok_or("Friends: server")?.to_owned();
    let (s, cert) = call(c, true, &format!("{MOJANG}/player/certificates"), access, None).await?;
    if s != 200 {
        return Err("Friends: no player certificate".into());
    }
    let (s, r) = call(c, true, &format!("{SERVER}/api/login"), "", Some(proof(&cert, me, &nonce)?)).await?;
    match r["token"].as_str() {
        Some(t) if s == 200 && t.len() == 64 => Ok(t.to_owned()),
        _ => Err("Friends: server".into()),
    }
}

impl Friends {
    /// A request to the OBI server; signs in first (and once more when the token ran out).
    async fn ask(&mut self, c: &reqwest::Client, access: &str, act: Option<Value>) -> Result<Value, String> {
        self.send(c, access, if act.is_some() { "act" } else { "state" }, act).await
    }
    async fn send(&mut self, c: &reqwest::Client, access: &str, path: &str, act: Option<Value>) -> Result<Value, String> {
        for _ in 0..2 {
            if self.token.is_empty() {
                let me = self.me.clone();
                self.token = login(c, &me, access).await?;
            }
            let (s, v) = call(c, act.is_some(), &format!("{SERVER}/api/{path}"), &self.token, act.clone()).await?;
            match s {
                200 => return Ok(v),
                401 => self.token.clear(),
                _ => return Err(format!("Friends: {}", v["error"].as_str().unwrap_or("server"))),
            }
        }
        Err("Friends: server".into())
    }

    /// Name and skin from Mojang, remembered while the launcher runs.
    async fn person(&mut self, c: &reqwest::Client, id: &str) -> Option<(String, Option<String>)> {
        if let Some(p) = self.people.get(id) {
            return Some(p.clone());
        }
        let (s, v) = call(c, false, &format!("https://sessionserver.mojang.com/session/minecraft/profile/{id}"), "", None).await.ok()?;
        let name = v["name"].as_str().filter(|n| s == 200 && is_name(n))?.to_owned();
        let skin = match skin_url(&v) {
            Some(u) => skin(c, &u).await,
            None => None,
        };
        self.people.insert(id.to_owned(), (name.clone(), skin.clone()));
        Some((name, skin))
    }

    fn be(&mut self, me: &str) {
        if self.me != me {
            self.forget();
            self.me = me.to_owned();
        }
    }

    /// A working sign-in at the OBI server: the OBI chat asks that server which Minecraft account it belongs to.
    pub async fn pass(&mut self, me: &str, access: &str) -> Result<String, String> {
        let c = client()?;
        self.be(me);
        self.ask(&c, access, None).await?;
        Ok(self.token.clone())
    }

    /// Redeems a code for credits on this account; the answer is the shop state ({tokens, premium, …}).
    pub async fn redeem(&mut self, me: &str, access: &str, code: &str) -> Result<Value, String> {
        let token = self.pass(me, access).await?;
        let (s, v) = call(&client()?, true, &format!("{SERVER}/shop/redeem"), &token, Some(json!({ "code": code }))).await?;
        if s == 200 { Ok(v) } else { Err(format!("Shop: {}", v["error"].as_str().unwrap_or("server"))) }
    }

    /// Your name and id as Mojang signed them. The chat server can't ask Mojang itself (blocked there), so it checks this.
    pub async fn signed_profile(me: &str) -> Result<Value, String> {
        let (s, v) = call(&client()?, false, &format!("https://sessionserver.mojang.com/session/minecraft/profile/{me}?unsigned=false"), "", None).await?;
        signed(&v).filter(|_| s == 200).ok_or("Friends: no signed profile".into())
    }

    /// Who has a role (only the inventor may ask). `set`: first gives this player (name or id) the role, "" takes it away.
    pub async fn roles(&mut self, me: &str, access: &str, set: Option<(&str, &str)>) -> Result<Value, String> {
        let c = client()?;
        self.be(me);
        let body = match set {
            Some((who, role)) => Some(json!({ "id": find(&c, who).await?, "role": role })),
            None => None,
        };
        let v = self.send(&c, access, if body.is_some() { "role" } else { "roles" }, body).await?;
        let mut out = vec![];
        for (id, role) in v["roles"].as_object().into_iter().flatten().filter(|(i, _)| is_id(i)).take(100) {
            let (name, skin) = self.person(&c, id).await.unwrap_or_default();
            out.push(json!({ "id": id, "role": role, "name": name, "skin": skin }));
        }
        Ok(json!(out))
    }

    pub fn forget(&mut self) {
        let people = std::mem::take(&mut self.people);
        *self = Friends { people, ..Default::default() };
    }

    /// Everything the friends page shows. `playing`: the game runs and tells Microsoft itself where you are.
    pub async fn state(&mut self, me: &str, access: &str, playing: bool) -> Result<Value, String> {
        let c = client()?;
        self.be(me);
        let mut st = self.ask(&c, access, None).await?;
        // friends of the Microsoft account, when they are switched on there
        let on = match call(&c, false, &format!("{MOJANG}/player/attributes"), access, None).await {
            Ok((200, v)) => Some(v["friendsPreferences"]["friends"] == "ENABLED"),
            _ => None,
        };
        let (mut ms, mut asked, mut pending) = (vec![], vec![], vec![]);
        if on == Some(true) {
            if let Ok((200, v)) = call(&c, false, &format!("{MOJANG}/friends"), access, None).await {
                ms = ids(&v["friends"]);
                asked = ids(&v["incomingRequests"]);
                pending = ids(&v["outgoingRequests"]);
                if self.sent.as_ref() != Some(&ms) {
                    st = self.ask(&c, access, Some(json!({ "t": "ms", "ids": ms }))).await?;
                    self.sent = Some(ms.clone());
                }
            }
        }
        let mut friends = vec![];
        if !ms.is_empty() {
            let mut presence = HashMap::new();
            if !playing {
                if let Ok((200, v)) = call(&c, true, &format!("{MOJANG}/presence"), access, Some(json!({ "status": "ONLINE" }))).await {
                    for x in v["presence"].as_array().into_iter().flatten() {
                        if let (Some(i), Some(s)) = (x["profileId"].as_str(), x["status"].as_str()) {
                            presence.insert(plain(i), s.to_owned());
                        }
                    }
                }
            }
            for id in &ms {
                // what OBI knows is more exact, unless the friend plays without OBI right now
                let known = st["friends"].as_array().into_iter().flatten().find(|f| f["id"] == id.as_str());
                if let Some(f) = known.filter(|f| f["online"] == true || !presence.contains_key(id)) {
                    friends.push(f.clone());
                    continue;
                }
                let s = presence.get(id).map(String::as_str).unwrap_or("OFFLINE");
                friends.push(json!({ "id": id, "obi": false, "online": s != "OFFLINE", "game": false, "server": "", "mode": ms_mode(s) }));
            }
        }
        let mut out = json!({ "on": true, "me": me, "ms": on, "friends": friends, "playing": playing, "party": st["party"] });
        for (k, list) in [("pending", pending), ("requests", asked)] {
            out[k] = list.into_iter().map(|id| json!({ "id": id })).collect();
        }
        // a few new names each time, so a long list does not hold the page up
        let mut fresh = 0;
        for k in ["requests", "friends", "pending"] {
            for p in out[k].as_array_mut().into_iter().flatten() {
                let Some(id) = p["id"].as_str().filter(|i| is_id(i)).map(str::to_owned) else { continue };
                if !self.people.contains_key(&id) {
                    fresh += 1;
                    if fresh > 12 {
                        continue;
                    }
                }
                if let Some((name, skin)) = self.person(&c, &id).await {
                    p["name"] = json!(name);
                    p["skin"] = json!(skin);
                }
            }
        }
        Ok(out)
    }

    /// add (by name or id, also accepts a request), remove (also refuses one), msOn.
    pub async fn act(&mut self, me: &str, access: &str, action: &str, who: &str) -> Result<(), String> {
        let c = client()?;
        self.me = me.to_owned();
        let mut id = who.to_owned();
        if action == "add" && !is_id(who) {
            id = find(&c, who).await?;
        }
        if action == "msOn" {
            let want = json!({ "friendsPreferences": { "friends": "ENABLED", "acceptInvites": "ENABLED" } });
            return match call(&c, true, &format!("{MOJANG}/player/attributes"), access, Some(want)).await? {
                (s, _) if s / 100 == 2 => Ok(()),
                _ => Err("Friends: microsoft".into()),
            };
        }
        if !is_id(&id) || id == me {
            return Err("Friends: self".into());
        }
        match action {
            "add" | "remove" => {
                let kind = if action == "add" { "ADD" } else { "REMOVE" };
                if action == "remove" {
                    // also forgets a friend added in 0.0.31, which kept its own list
                    let _ = self.ask(&c, access, Some(json!({ "t": "remove", "id": id }))).await;
                }
                let r = c
                    .put(format!("{MOJANG}/friends"))
                    .bearer_auth(access)
                    .json(&json!({ "profileId": dashed(&id), "updateType": kind }))
                    .send()
                    .await
                    .map_err(|_| "Friends: offline")?;
                if r.status().is_success() { Ok(()) } else { Err("Friends: microsoft".into()) }
            }
            // into the party: only while your own game runs (the server checks that)
            "invite" => {
                self.be(me);
                self.ask(&c, access, Some(json!({ "t": "invite", "id": id }))).await.map(|_| ())
            }
            _ => Err("Friends: bad_request".into()),
        }
    }
}

fn signed(profile: &Value) -> Option<Value> {
    let t = profile["properties"].as_array()?.iter().find(|p| p["name"] == "textures")?;
    Some(json!({ "value": t["value"].as_str()?, "signature": t["signature"].as_str()? }))
}

/// The Minecraft id of a player, by name (an id stays as it is).
async fn find(c: &reqwest::Client, who: &str) -> Result<String, String> {
    if is_id(who) {
        return Ok(who.to_owned());
    }
    if !is_name(who) {
        return Err("Friends: bad_name".into());
    }
    let (s, v) = call(c, false, &format!("{MOJANG}/minecraft/profile/lookup/name/{who}"), "", None).await?;
    v["id"].as_str().filter(|_| s == 200).map(plain).filter(|i| is_id(i)).ok_or("Friends: no_player".into())
}

fn ms_mode(s: &str) -> &'static str {
    match s {
        "PLAYING_OFFLINE" => "single",
        "PLAYING_SERVER" | "PLAYING_HOSTED_SERVER" => "multi",
        "PLAYING_REALMS" => "realm",
        _ => "online",
    }
}
fn ids(v: &Value) -> Vec<String> {
    v.as_array().into_iter().flatten().filter_map(|x| x["profileId"].as_str()).map(plain).filter(|i| is_id(i)).take(300).collect()
}

/// The skin address in a Mojang profile: only Mojang's own texture host.
fn skin_url(profile: &Value) -> Option<String> {
    let t = profile["properties"].as_array()?.iter().find(|p| p["name"] == "textures")?["value"].as_str()?;
    let v: Value = serde_json::from_slice(&STANDARD.decode(t).ok()?).ok()?;
    let u = v["textures"]["SKIN"]["url"].as_str()?;
    let hash = u.strip_prefix("http://textures.minecraft.net/texture/").or_else(|| u.strip_prefix("https://textures.minecraft.net/texture/"))?;
    (hash.len() <= 64 && hash.bytes().all(|b| b.is_ascii_hexdigit())).then(|| format!("https://textures.minecraft.net/texture/{hash}"))
}
async fn skin(c: &reqwest::Client, url: &str) -> Option<String> {
    let b = bytes(c.get(url).send().await.ok()?).await.ok()?;
    (b.starts_with(b"\x89PNG") && b.len() < 64 * 1024).then(|| format!("data:image/png;base64,{}", STANDARD.encode(b)))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn the_choice_reaches_the_game_and_keeps_its_sign_in() {
        let d = tempfile::tempdir().unwrap();
        let cfg = d.path().join("config/obi-cosmetics");
        apply(d.path(), &cfg).unwrap();
        assert!(!cfg.join("social.json").exists()); // never chosen: nothing written
        choose(d.path(), true).unwrap();
        assert_eq!(chosen(d.path()), Some(true));
        std::fs::create_dir_all(&cfg).unwrap();
        std::fs::write(cfg.join("social.json"), r#"{"on":false,"id":"x","token":"t"}"#).unwrap();
        apply(d.path(), &cfg).unwrap();
        let v: Value = serde_json::from_slice(&std::fs::read(cfg.join("social.json")).unwrap()).unwrap();
        assert_eq!(v, json!({ "on": true, "id": "x", "token": "t" }));
    }

    #[test]
    fn ids_names_and_skins_are_checked() {
        let id = "853c80ef3c3749fdaa49938b674adae6";
        assert!(is_id(id) && !is_id("853C80EF3C3749FDAA49938B674ADAE6") && !is_id("../x"));
        assert_eq!(dashed(id), "853c80ef-3c37-49fd-aa49-938b674adae6");
        assert_eq!(plain(&dashed(id)), id);
        assert!(is_name("jeb_") && !is_name("a/b") && !is_name("x"));
        let prof = |url: &str| json!({ "properties": [{ "name": "textures", "value": STANDARD.encode(json!({ "textures": { "SKIN": { "url": url } } }).to_string()) }] });
        assert_eq!(skin_url(&prof("http://textures.minecraft.net/texture/ab12")).as_deref(), Some("https://textures.minecraft.net/texture/ab12"));
        assert_eq!(skin_url(&prof("https://evil.example/texture/ab12")), None);
    }

    #[test]
    fn only_a_signed_profile_counts() {
        assert_eq!(signed(&json!({ "properties": [{ "name": "textures", "value": "a", "signature": "b" }] })), Some(json!({ "value": "a", "signature": "b" })));
        assert_eq!(signed(&json!({ "properties": [{ "name": "textures", "value": "a" }] })), None);
        assert_eq!(signed(&Value::Null), None);
    }

    #[test]
    fn a_broken_certificate_is_refused() {
        assert!(proof(&json!({}), "x", "y").is_err());
        let c = json!({ "keyPair": { "publicKey": "-----BEGIN-----\nAAAA\n-----END-----", "privateKey": "AAAA" }, "publicKeySignatureV2": "AA", "expiresAt": "2026-12-11T00:00:00.123456789Z" });
        assert!(proof(&c, "x", "y").is_err());
    }

    /// Dev check against the server's own verification (scratch files, see OBI_PROOF_DIR).
    #[test]
    #[ignore]
    fn proof_for_the_server() {
        let d = std::path::PathBuf::from(std::env::var("OBI_PROOF_DIR").unwrap());
        let cert: Value = serde_json::from_slice(&std::fs::read(d.join("cert.json")).unwrap()).unwrap();
        std::fs::write(d.join("proof.json"), proof(&cert, "853c80ef3c3749fdaa49938b674adae6", "1.ab").unwrap().to_string()).unwrap();
    }
}