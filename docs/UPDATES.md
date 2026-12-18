# Automatische Updates

ONYX nutzt den offiziellen Tauri-Updater. Beim Start prüft die App still, ob es eine neuere Version gibt. Wenn ja, erscheint unten in der Seitenleiste „Update x.y.z installieren“. Unter Einstellungen gibt es „Nach Updates suchen“. Ein Klick lädt das Update, prüft die Signatur, installiert und startet ONYX neu. Portable Kopien (mit `portable.flag`) aktualisieren sich nicht selbst.

## Sicherheit

- Jedes Update ist mit dem ONYX-Schlüssel signiert. Die App enthält nur den öffentlichen Schlüssel (`tauri.conf.json` → `plugins.updater.pubkey`) und installiert nichts mit falscher Signatur.
- Der **private Schlüssel** liegt nur auf dem Build-PC unter `%USERPROFILE%\.onyx-signing\updater.key` (nur für den eigenen Windows-Benutzer lesbar), niemals im Repository.
- **Sichern!** Kopiere `%USERPROFILE%\.onyx-signing` auf einen USB-Stick oder in einen Passwort-Manager. Geht der Schlüssel verloren, können bestehende Installationen keine Updates mehr annehmen und müssen einmal neu installiert werden.

## Hosting (einmalig)

Updates werden über GitHub Releases verteilt. Der Code muss dafür nicht öffentlich sein: Es reicht ein eigenes, öffentliches Repository nur für die Installer.

1. Auf github.com mit dem Konto `chatgptacc12345personen-stack` ein neues Repository **`onyx-releases`** anlegen, Sichtbarkeit **Public**, sonst leer.
2. Fertig. Die App fragt `https://github.com/chatgptacc12345personen-stack/onyx-releases/releases/latest/download/latest.json` ab.

Anderer Ort gewünscht? Dann `endpoints` in `apps/launcher/src-tauri/tauri.conf.json` und `$onyxReleaseBase` in `scripts/package-windows.ps1` anpassen.

## Neue Version veröffentlichen

1. Versionsnummer erhöhen in `apps/launcher/src-tauri/tauri.conf.json`, `apps/launcher/src-tauri/Cargo.toml`, `package.json` und `apps/launcher/package.json` (z. B. 0.0.2 → 0.0.3).
2. `scripts/build-windows.ps1` ausführen. Es entsteht `artifacts/update-<version>/` mit `ONYX-<version>-Setup.exe` und `latest.json`.
3. Auf GitHub in `onyx-releases` → **Releases** → **Draft a new release** → Tag **`v<version>`** (z. B. `v0.0.3`) → beide Dateien aus `artifacts/update-<version>/` hochladen → **Publish release**.

Ab dann bieten alle installierten ONYX-Versionen das Update an. Die Version, die die Updatefunktion zum ersten Mal enthält (0.0.2), muss einmal von Hand installiert werden.
