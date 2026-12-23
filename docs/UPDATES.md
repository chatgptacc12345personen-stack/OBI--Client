# Automatische Updates

OBI nutzt den offiziellen Tauri-Updater. Beim Start prüft die App still, ob es eine neuere Version gibt. Wenn ja, erscheint unten in der Seitenleiste „Update x.y.z installieren“. Unter Einstellungen gibt es „Nach Updates suchen“. Ein Klick lädt das Update, prüft die Signatur, installiert und startet ONYX neu. Portable Kopien (mit `portable.flag`) aktualisieren sich nicht selbst.

## Sicherheit

- Jedes Update ist mit dem OBI-Schlüssel signiert. Die App enthält nur den öffentlichen Schlüssel (`tauri.conf.json` → `plugins.updater.pubkey`) und installiert nichts mit falscher Signatur.
- Der **private Schlüssel** liegt nur auf dem Build-PC unter `%USERPROFILE%\.onyx-signing\updater.key` (nur für den eigenen Windows-Benutzer lesbar), niemals im Repository.
- **Sichern!** Kopiere `%USERPROFILE%\.onyx-signing` auf einen USB-Stick oder in einen Passwort-Manager. Geht der Schlüssel verloren, können bestehende Installationen keine Updates mehr annehmen und müssen einmal neu installiert werden.

## Hosting

Installer und `latest.json` liegen im öffentlichen Repository `obi-releases` (Zweig main, je Version ein Ordner `v<version>`). Die Adressen stehen in `apps/launcher/src-tauri/tauri.conf.json` (`endpoints`) und `scripts/package-windows.ps1` (`$onyxReleaseBase`).

## Neue Version veröffentlichen

Nur mit einem Ja des Projektinhabers, und nur aus einem Ordner, in dem alles zusammengeführt ist (Client, Server, Webseite).

1. Versionsnummer erhöhen: `apps/launcher/src-tauri/tauri.conf.json`, `apps/launcher/src-tauri/Cargo.toml`, `package.json`, `apps/launcher/package.json`, `mods/onyx-cosmetics/build.gradle`.
2. Eintrag in `CHANGELOG.md` und in `mods/onyx-cosmetics/src/main/resources/assets/obi/news.json`.
3. `scripts/build-mods.ps1` baut alle Mod-JARs. Danach eine Stichprobe mit `scripts/test-versions.ps1`.
4. `scripts/build-windows.ps1` in einem eigenen `powershell.exe`-Prozess: alle Tests, Installer, Signatur, `artifacts/update-<version>/`.
5. Geänderte Server hochladen, je im Ordner mit `npx wrangler deploy`: `services/social-worker`, dann `services/ai-worker`, dann `services/discord-worker`. Vorher die laufende Version notieren (`npx wrangler deployments list`), zurück geht es mit `npx wrangler rollback <Version>`.
6. `scripts/publish-update.ps1`: lädt den Installer hoch und danach die Webseite. Der Launcher sucht beim Start und alle 30 Minuten nach Updates.
7. Online prüfen (latest.json, Prüfsumme, Webseite, Kasse ohne Kauf), Stand committen, Discord-Neuigkeiten.
