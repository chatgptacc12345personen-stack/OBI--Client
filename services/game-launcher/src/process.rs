//! Native-only process execution behind verified authentication and ownership.
use crate::{launch_arguments, Installed, Result, VerifiedSession};
use std::{path::Path, process::Stdio};
use tokio::io::{AsyncBufReadExt, AsyncRead, BufReader};

#[derive(Clone, Debug)]
pub enum ProcessEvent {
    Started(u32),
    Output(String),
    Exited(Option<i32>),
}

pub fn java_major(output: &str) -> Option<u64> {
    let version = output.split('"').nth(1)?;
    let mut components = version.split('.');
    let first = components.next()?.parse().ok()?;
    if first == 1 {
        components.next()?.parse().ok()
    } else {
        Some(first)
    }
}
async fn capture(
    stream: impl AsyncRead + Unpin,
    token: &str,
    notify: &(impl Fn(ProcessEvent) + Send + Sync),
) -> Result<()> {
    let mut reader = BufReader::new(stream);
    let mut line = Vec::new();
    let mut discarded = false;
    loop {
        let buf = reader
            .fill_buf()
            .await
            .map_err(|_| "Cannot read game output")?;
        if buf.is_empty() {
            break;
        }
        let count = buf
            .iter()
            .position(|b| *b == b'\n')
            .map(|n| n + 1)
            .unwrap_or(buf.len());
        let newline = buf[count - 1] == b'\n';
        if !discarded && line.len() + count <= 65536 {
            line.extend_from_slice(&buf[..count]);
        } else {
            line.clear();
            discarded = true;
        }
        reader.consume(count);
        if newline {
            if discarded {
                notify(ProcessEvent::Output("[Oversized log line omitted]".into()));
            } else {
                notify(ProcessEvent::Output(
                    String::from_utf8_lossy(&line).replace(token, "[REDACTED]"),
                ));
            }
            line.clear();
            discarded = false;
        }
    }
    if !line.is_empty() && !discarded {
        notify(ProcessEvent::Output(
            String::from_utf8_lossy(&line).replace(token, "[REDACTED]"),
        ));
    }
    Ok(())
}

/// Caller chooses a trusted, installed Java binary, verifies ownership/session,
/// and persists redacted output. No shell is used, arguments are never logged.
pub async fn run(
    installed: &Installed,
    root: &Path,
    game_dir: &Path,
    java: &Path,
    ram: u32,
    extra: &[String],
    session: &VerifiedSession,
    notify: impl Fn(ProcessEvent) + Send + Sync,
) -> Result<Option<i32>> {
    if !java.is_absolute()
        || !java.is_file()
        || !matches!(
            java.file_name().and_then(|s| s.to_str()),
            Some("java.exe" | "javaw.exe")
        )
    {
        return Err("Select a trusted installed Java executable".into());
    }
    if crate::runtime::probe(java).await? != installed.java_major {
        return Err(format!(
            "Java {} is required for this version",
            installed.java_major
        ));
    }
    let args = launch_arguments(installed, root, game_dir, ram, extra, session)?;
    tokio::fs::create_dir_all(game_dir)
        .await
        .map_err(|_| "Cannot create game directory")?;
    let mut command = tokio::process::Command::new(java);
    #[cfg(windows)]
    command.creation_flags(0x08000000);
    let mut child = command
        .args(args)
        .current_dir(game_dir)
        .stdin(Stdio::null())
        .stdout(Stdio::piped())
        .stderr(Stdio::piped())
        .kill_on_drop(true)
        .spawn()
        .map_err(|_| "Minecraft process could not start")?;
    notify(ProcessEvent::Started(child.id().unwrap_or(0)));
    let stdout = child.stdout.take().ok_or("Missing process stdout")?;
    let stderr = child.stderr.take().ok_or("Missing process stderr")?;
    let (out, err, status) = tokio::join!(
        capture(stdout, &session.access_token, &notify),
        capture(stderr, &session.access_token, &notify),
        child.wait()
    );
    let status = status.map_err(|_| "Cannot monitor Minecraft process")?;
    notify(ProcessEvent::Exited(status.code()));
    out?;
    err?;
    Ok(status.code())
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn recognizes_runtime_versions() {
        assert_eq!(java_major("openjdk version \"21.0.13\""), Some(21));
        assert_eq!(java_major("java version \"1.8.0_202\""), Some(8));
        assert_eq!(java_major("untrusted output"), None);
    }
    #[tokio::test]
    async fn redacts_process_output() {
        let messages = std::sync::Mutex::new(Vec::new());
        capture(&b"hello SECRET world\n"[..], "SECRET", &|event| {
            if let ProcessEvent::Output(s) = event {
                messages.lock().unwrap().push(s);
            }
        })
        .await
        .unwrap();
        assert_eq!(
            messages.into_inner().unwrap(),
            vec!["hello [REDACTED] world\n"]
        );
    }
}
