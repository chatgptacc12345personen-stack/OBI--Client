# Entscheidungen · 30.11.2026

1. Monorepo direkt im vom Nutzer gewählten ONYX-Ordner, kein zusätzlicher verschachtelter Projektordner. Vorhandenes Referenzbild bleibt unverändert.
2. Tauri 2 + React 19 + TypeScript + Vite 8. Node 24.19 erfüllt die installierten Vite-Anforderungen. Rust stable MSVC installiert; C++-Setup scheiterte mit 1602. Versionsstände über Lockfiles reproduzierbar.
3. JSON statt SQLite: kleine Profil-/Einstellungsdaten brauchen keine Datenbank. Schema-Version 1, Validierung auf beiden Seiten, atomare native Speicherung.
4. Browser-Vorschau für UI-Entwicklung mit separatem localStorage. Kein Ersatz für native Tests; Downloads dort gesperrt.
5. Authentifizierung bis zur eigenen freigegebenen App gesperrt. Kein fremder Client-Key und kein Offline-Bypass.
6. Vanilla-Installer zuerst. Fabric bleibt sichtbar deaktiviert, Enhanced-Ingame-Client und Gradle folgen nach nachgewiesenem nativen Start. Keine funktionslosen Adapter-Dateien.
7. Dynamische vollständige Versionsliste; Release-Auswahl für die erste UI. Legacy-Formate werden ausdrücklich abgelehnt. Noch keine Version als vollständig unterstützt deklarieren.
8. Referenz als Gestaltungsrichtung; effiziente CSS-Grafik und eigenes SVG statt großer Bildflächen oder laufender Effekte.
9. Keine automatische Veröffentlichung, kein Remote-Repository und keine kostenpflichtigen Dienste angelegt.

Tauri-Voraussetzungen: https://v2.tauri.app/start/prerequisites/ . Native IPC: https://v2.tauri.app/develop/calling-rust/ .

## Fortsetzung: geprüfter nativer Build

- MSVC/Windows SDK nach manueller Installation mit vswhere nachgewiesen; der Release verwendet die Microsoft-Toolchain. Die zuvor heruntergeladene lokale LLVM-Alternative bleibt optional und ungenutzt.
- Gemeinsamer Cargo-Cache `target`, vier Compilerjobs, vorhandene npm-Pakete weiterverwenden. Keine erneute Toolchain-Installation.
- Windows-Ausgaben heißen ONYX.exe; NSIS currentUser plus portable ZIP. Portable-Dateien enthalten keine Tokens. Credential Manager bleibt kontogebunden.
- Fabric wird über offizielle Fabric Meta/Maven-Endpunkte installiert, mit Maven-Pfadprüfung und Publisher-Checksummen. Die jeweils stabile Loader-Version wird bei der ausdrücklich angeforderten Installation aufgelöst; automatische Hintergrundupdates gibt es nicht.
- Java wird zunächst lokal erkannt. Falls nötig, offizielle Mojang-Runtime-Dateien mit Hash/Größe installieren. Vollständigkeitsmarker erst nach erfolgreicher Java-Probe. Kein systemweites JAVA_HOME/PATH-Update.
- Native Public-Client-Anmeldung mit PKCE und Xbox-Scopes vorbereitet; keine Default-/Fremd-Client-ID. Session erst nach Entitlement- und Profilprüfung. Fehlende eigene App-Freigabe bleibt ein echter Blocker.
- Debug-Stack-Überlauf durch Heap-Allokation des Hash-Puffers behoben. Kein unnötiges Erhöhen aller Thread-Stacks.
- Keine neue Ingame-Mod, kein Plus/AI/Connect-Ausbau in dieser Phase.

## Referenznäheres UI

Lokales Hintergrundbild statt dauerhaft laufender Canvas-/WebGL-Szene. CSS-Glas und zeitlich begrenzte Transform-/Opacity-Animationen ohne neue JS-Abhängigkeit. Benutzerwahl und OS-Reduced-Motion haben Vorrang. Eigener Minecraft-Skin bleibt offen bis zur echten Kontoanbindung; kein künstlicher Account-/Skinzustand.

Eigene registrierte ONYX-App-ID darf im nativen Binary ausgeliefert werden: öffentliche Kennung, kein Geheimnis. Overrides bleiben für autorisierte Entwicklerregistrierungen erhalten. Registrierung allein ist kein Nachweis einer Minecraft-API-Freigabe.

01.12.2026: Geliefertes ONYX-Design als isolierte Startseiten-Komponente übernommen; Shadow DOM schützt vorhandene Verwaltungsseiten vor globalem Handoff-CSS. Originaldateien bleiben erhalten. Nur lokale Bilder/Systemschrift, keine Vorschau-Demokonten oder Fake-Startaktionen übernommen.
