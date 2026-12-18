// Dev check with your own sign-in: which friend services answer (prints statuses and counts only, never names or tokens).
#[tokio::main]
async fn main() {
    let s = match onyx_authentication::restore().await { Ok(Some(s)) => s, Ok(None) => { println!("not signed in"); return; } Err(e) => { println!("restore: {e}"); return; } };
    let c = reqwest::Client::builder().user_agent("OBI-Client").build().unwrap();
    for (m, u) in [("GET", "friends"), ("GET", "player/attributes"), ("POST", "player/certificates")] {
        let url = format!("https://api.minecraftservices.com/{u}");
        let r = if m == "GET" { c.get(&url) } else { c.post(&url).json(&serde_json::json!({})) };
        match r.bearer_auth(s.access_token.as_str()).send().await {
            Ok(r) => {
                let st = r.status();
                let v: serde_json::Value = r.json().await.unwrap_or_default();
                let keys: Vec<String> = v.as_object().map(|o| o.iter().map(|(k, v)| format!("{k}:{}", v.as_array().map(|a| format!("[{}]", a.len())).unwrap_or_else(|| if v.is_object() { format!("{{{}}}", v.as_object().unwrap().keys().cloned().collect::<Vec<_>>().join(",")) } else { "…".into() }))).collect()).unwrap_or_default();
                println!("{m} {u} -> {st} {keys:?} friendsPreferences={}", v["friendsPreferences"]);
            }
            Err(e) => println!("{m} {u} -> {e}"),
        }
    }
}
