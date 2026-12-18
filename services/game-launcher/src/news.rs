//! Official Minecraft Java patch notes (Mojang launcher content feed).
use crate::{bounded_body, client, response, Result};
use base64::Engine;
use serde::Serialize;
use serde_json::Value;

pub const FEED: &str = "https://launchercontent.mojang.com/v2/javaPatchNotes.json";
const BASE: &str = "https://launchercontent.mojang.com";

#[derive(Serialize, Clone, Debug, PartialEq)]
pub struct NewsItem {
    pub title: String,
    pub version: String,
    pub kind: String,
    pub date: String,
    pub summary: String,
    /// JPEG/PNG as data URL so the UI needs no extra network permission.
    pub image: Option<String>,
}

fn text(v: &Value, key: &str, max: usize) -> String {
    v[key]
        .as_str()
        .unwrap_or("")
        .chars()
        .filter(|c| !c.is_control() || *c == '\n')
        .take(max)
        .collect::<String>()
        .trim()
        .to_owned()
}

/// Parses the feed and keeps the newest `limit` entries with a title and version.
pub fn parse(body: &[u8], limit: usize) -> Result<Vec<(NewsItem, Option<String>)>> {
    let v: Value = serde_json::from_slice(body).map_err(|_| "Invalid news feed")?;
    let mut items: Vec<(NewsItem, Option<String>)> = v["entries"]
        .as_array()
        .ok_or("Invalid news feed")?
        .iter()
        .filter_map(|e| {
            let item = NewsItem {
                title: text(e, "title", 120),
                version: text(e, "version", 60),
                kind: text(e, "type", 20),
                date: text(e, "date", 40),
                summary: text(e, "shortText", 320).replace("\r\n", " ").replace('\n', " "),
                image: None,
            };
            if item.title.is_empty() || item.version.is_empty() {
                return None;
            }
            let path = e.pointer("/image/url").and_then(Value::as_str).filter(|p| {
                p.starts_with('/') && !p.contains("..") && p.len() < 200
            });
            Some((item, path.map(|p| format!("{BASE}{p}"))))
        })
        .collect();
    items.sort_by(|a, b| b.0.date.cmp(&a.0.date));
    items.truncate(limit);
    Ok(items)
}

pub async fn latest(limit: usize) -> Result<Vec<NewsItem>> {
    let c = client()?;
    let body = bounded_body(response(&c, FEED).await?, 4 * 1024 * 1024).await?;
    let mut out = Vec::new();
    for (mut item, image) in parse(&body, limit)? {
        if let Some(url) = image {
            if let Ok(r) = response(&c, &url).await {
                if let Ok(bytes) = bounded_body(r, 2 * 1024 * 1024).await {
                    let mime = if bytes.starts_with(b"\x89PNG") {
                        Some("image/png")
                    } else if bytes.starts_with(&[0xFF, 0xD8, 0xFF]) {
                        Some("image/jpeg")
                    } else {
                        None
                    };
                    item.image = mime.map(|m| {
                        format!("data:{m};base64,{}", base64::engine::general_purpose::STANDARD.encode(&bytes))
                    });
                }
            }
        }
        out.push(item);
    }
    Ok(out)
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn parses_feed_newest_first_and_rejects_bad_image_paths() {
        let body = br#"{"version":1,"entries":[
          {"title":"Minecraft 1.0","version":"1.0","type":"release","date":"2011-11-18T00:00:00Z","shortText":"Old\r\nnews","image":{"url":"/v2/images/a.jpg"}},
          {"title":"Minecraft 26.4","version":"26.4","type":"release","date":"2026-12-01T00:00:00Z","shortText":"New","image":{"url":"https://evil.example/x.jpg"}},
          {"title":"","version":"x","type":"snapshot","date":"2026-12-02T00:00:00Z"}
        ]}"#;
        let items = parse(body, 5).unwrap();
        assert_eq!(items.len(), 2);
        assert_eq!(items[0].0.version, "26.4");
        assert_eq!(items[0].1, None);
        assert_eq!(items[1].0.summary, "Old news");
        assert_eq!(items[1].1.as_deref(), Some("https://launchercontent.mojang.com/v2/images/a.jpg"));
        assert!(parse(b"{}", 3).is_err());
    }
}
