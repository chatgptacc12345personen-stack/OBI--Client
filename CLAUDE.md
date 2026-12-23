# OBI Client · Agent-Kontext

Windows-Launcher (später eigener Client) für Minecraft Java. Ziel: hohe FPS und starke Anpassbarkeit. Antworten und UI-Texte auf Deutsch, UI zusätzlich Englisch.

## Stack und Struktur

- `apps/launcher` – Tauri 2 Desktop-App. `src-tauri/src/main.rs`: Tauri-Commands (Config, Install, Launch, Auth, Logs). Web-UI in `src/` (React 19, Vite 8).
  - `src/main.tsx` Zustand und Bridge, `src/prototype/*` Oberflächen (App = Shell + Home, Areas = Unterseiten, NativeAreas = Profile/Einstellungen).
  - `src/theme/onyx.css` – einziges Designsystem („Obsidian-Facette“), Tokens oben in der Datei.
  - `src/errors.ts` – Backend-Fehler → verständliche DE/EN-Meldung, Fortschrittsphasen übersetzt.
- `services/authentication` – Microsoft OAuth (PKCE, Loopback) → Xbox → XSTS → Minecraft; Refresh-Token nur im Windows Credential Manager.
- `services/game-launcher` – Versionsliste, verifizierte Downloads (SHA-1/Größe, Host-Allowlist), Assets, Natives, Fabric, Java-Erkennung/-Download, Argumentbau, Prozessstart.
- `packages/shared-types`, `packages/configuration` – Config-Schema und Validierung (muss mit `Config::validate` in main.rs übereinstimmen).
- Tests: `tests/*.test.ts` (Vitest), `tests/browser` (Playwright), Rust-Tests in jedem Crate.

## Befehle

```powershell
npm run dev                      # Browser-Vorschau http://127.0.0.1:1420
npm test; npm run build          # Unit-Tests, TS + Vite
npx playwright test --trace off  # Browser-Tests (startet Dev-Server selbst)
. .\scripts\use-local-toolchain.ps1; cargo test --manifest-path <crate>/Cargo.toml
.\scripts\test-versions.ps1 1.20.1,26.4  # echtes Spiel mit OBI-Designs je Version (ohne Angabe: alle)
.\scripts\build-windows.ps1      # alle Tests + Release-EXE + NSIS + ZIP nach artifacts/
```

Build-Skript in einem eigenen `powershell.exe`-Prozess starten; Umleiten von stderr im selben Prozess bricht es ab (`ErrorActionPreference=Stop`).
Live-Downloadprüfung: `cargo run --release --manifest-path services/game-launcher/Cargo.toml --example verify -- 1.21.11 <dir> fabric`.

## Regeln

- Kein Neuanfang funktionierender Teile; bestehendes Design erweitern.
- Keine Fake-Funktionen: Unfertiges deaktivieren oder ehrlich als „noch nicht angebunden“ kennzeichnen.
- Keine erfundenen Zugangsdaten, kein Offline-/Auth-Bypass, keine Telemetrie, keine Cheats.
- Neue Config-Felder: in TS-Typ, TS-Validierung **und** Rust-Struct (`#[serde(default)]` für Migration) ergänzen.
- Downloads nur von offiziellen Hosts mit Hash-Prüfung; Pfade über `safe_join`.
- Keine Dauer-Animationen (Launcher läuft neben dem Spiel); „Bewegte Szenen“ und reduced-motion respektieren.
- Nach Änderungen: Tests der betroffenen Schicht ausführen, `PROJECT_STATUS.md` und `CHANGELOG.md` aktualisieren.
- Nie Minecraft-Kompatibilität behaupten ohne echten Spielstart.

- Arbeit immer auf einem eigenen Zweig committen, nie nur im Ordner liegen lassen. Veröffentlichen nur nach `docs/UPDATES.md`.

Siehe `PROJECT_STATUS.md` (Ist-Stand), `ROADMAP.md`, `CHANGELOG.md`, Details in `docs/`. `docs/archiv` ist abgeschlossen.
