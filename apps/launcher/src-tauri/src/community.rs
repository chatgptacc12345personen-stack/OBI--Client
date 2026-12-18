//! Community chat bridge: the webview talks to the configured chat server
//! only through this module (fixed /api/ paths, size and time limits, no redirects).
use serde::Serialize;

const MAX_RESPONSE: usize = 512 * 1024;
/// The public OBI Lobby (Cloudflare Worker, services/community-worker); used when no own server is set.
pub const LOBBY: &str = "https://obi-lobby.obiclient.workers.dev";

#[derive(Serialize, Debug)]
pub struct Reply {
    pub status: u16,
    pub body: serde_json::Value,
}

/// "" or "http(s)://host[:port]" without user info, path or query.
pub fn valid_server_url(url: &str) -> bool {
    if url.is_empty() {
        return true;
    }
    let rest = match url.strip_prefix("http://").or_else(|| url.strip_prefix("https://")) {
        Some(r) => r,
        None => return false,
    };
    // optional private room of the OBI Lobby: host/r/<code>
    let rest = match rest.split_once('/') {
        Some((h, room)) => match room.strip_prefix("r/") {
            Some(code) if (4..=24).contains(&code.len()) && code.bytes().all(|b| b.is_ascii_lowercase() || b.is_ascii_digit()) => h,
            _ => return false,
        },
        None => rest,
    };
    let (host, port) = match rest.split_once(':') {
        Some((h, p)) => (h, Some(p)),
        None => (rest, None),
    };
    url.len() <= 200
        && !host.is_empty()
        && !host.contains("..")
        && host.bytes().all(|b| b.is_ascii_alphanumeric() || b == b'.' || b == b'-')
        && port.map_or(true, |p| !p.is_empty() && p.len() <= 5 && p.bytes().all(|b| b.is_ascii_digit()))
}

/// Only API paths of the OBI community server, with a plain query string.
pub fn valid_path(path: &str) -> bool {
    path.len() <= 200
        && path.starts_with("/api/")
        && !path.contains("..")
        && path
            .bytes()
            .all(|b| b.is_ascii_alphanumeric() || b"/-_?=&.".contains(&b))
}

pub async fn request(
    server: &str,
    method: &str,
    path: &str,
    token: Option<&str>,
    body: Option<serde_json::Value>,
) -> Result<Reply, String> {
    let server = if server.is_empty() { LOBBY } else { server };
    if !valid_server_url(server) || !valid_path(path) || !matches!(method, "GET" | "POST") {
        return Err("Community: invalid request".into());
    }
    let client = reqwest::Client::builder()
        .redirect(reqwest::redirect::Policy::none())
        .timeout(std::time::Duration::from_secs(10))
        .user_agent("OBI-Client")
        .build()
        .map_err(|e| e.to_string())?;
    let url = format!("{server}{path}");
    let mut req = if method == "POST" {
        client
            .post(&url)
            .json(&body.unwrap_or(serde_json::json!({})))
    } else {
        client.get(&url)
    };
    if let Some(t) = token {
        if t.len() > 100 || !t.bytes().all(|b| b.is_ascii_alphanumeric() || b == b'-' || b == b'_') {
            return Err("Community: invalid request".into());
        }
        req = req.bearer_auth(t);
    }
    let mut res = req
        .send()
        .await
        .map_err(|e| format!("Community server unreachable: {e}"))?;
    let status = res.status().as_u16();
    let mut bytes = Vec::new();
    while let Some(chunk) = res.chunk().await.map_err(|e| e.to_string())? {
        bytes.extend_from_slice(&chunk);
        if bytes.len() > MAX_RESPONSE {
            return Err("Community: response too large".into());
        }
    }
    let body = serde_json::from_slice(&bytes)
        .map_err(|_| format!("Community: no OBI server at this address (HTTP {status})"))?;
    Ok(Reply { status, body })
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn server_urls_are_strict() {
        for ok in ["", "http://127.0.0.1:8787", "https://chat.example.org", "http://my-pc:80"] {
            assert!(valid_server_url(ok), "{ok}");
        }
        for bad in [
            "ftp://x",
            "http://",
            "http://a:b@c",
            "http://host/path",
            "http://host:",
            "http://host:123456",
            "http://host?x=1",
            "javascript:alert(1)",
        ] {
            assert!(!valid_server_url(bad), "{bad}");
        }
    }
    #[test]
    fn only_api_paths_pass() {
        assert!(valid_path("/api/messages?channel=allgemein&after=12"));
        assert!(valid_path("/api/info"));
        assert!(!valid_path("/admin"));
        assert!(!valid_path("/api/../secret"));
        assert!(!valid_path("/api/x#frag"));
        assert!(!valid_path("/api/x y"));
    }
    #[test]
    fn refuses_without_server_or_with_bad_method() {
        tauri::async_runtime::block_on(async {
            assert!(request("", "DELETE", "/api/info", None, None).await.is_err()); // empty = OBI Lobby, bad method still refused
            assert!(request("http://127.0.0.1:1", "DELETE", "/api/info", None, None).await.is_err());
            assert!(request("http://127.0.0.1:1", "GET", "/api/info", Some("bad token"), None).await.is_err());
        });
    }
}
