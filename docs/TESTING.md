# Testnachweise · 30.11.2026

## Automatisiert bestanden

| Bereich | Anzahl | Inhalt |
|---|---:|---|
| TypeScript/Vitest | 8 | Config-Roundtrip, Profile, Duplikat-Isolation, Löschung, RAM/JVM, Schema, Windows-Pfade |
| Playwright/Chromium | 3 | Profil-CRUD/Reload/Sprachwechsel, Startblocker, kompakte Darstellung, sichtbarer Netzwerkfehler |
| Rust Game Launcher | 18 | SHA-1/Größe, beschädigte Downloads, atomarer Cache-Austausch, Streamlimit, Netzfehler, Manifest, Pfade, ZIP-Slip, Regeln, Argumente, Java, Log-Redaktion, Maven-Pfade |
| Rust Authentication | 6 | PKCE RFC7636, Callback-State/Duplikate, Ownership, Client-ID, Vault-Namensraum, echter Windows-Credential-Manager-Roundtrip mit synthetischem Testwert |
| Rust Desktop | 4 | Native Config-Validierung, Reload gespeicherter Einstellungen, Erhalt beschädigter Dateien, Erhalt alter Daten bei ungültigem Save |

Gesamt: **39 Tests bestanden**, keine übersprungenen Tests. Zusätzlich TypeScript-Prüfung/Vite-Build und nativer optimierter Windows-Build erfolgreich.

## Echte Installationsprüfungen

`target/debug/examples/verify.exe 1.21.11 <Testverzeichnis> vanilla --runtime`:

- 4.670 Minecraft-Dateien geprüft, 76 Classpath-Einträge.
- Offizielle Java-Runtime mit 484 Manifest-Einträgen installiert; `java -version` bestätigt Major 21.
- Testdaten ausschließlich unter `%LOCALAPPDATA%/ONYX-install-test`.

Danach `verify.exe 1.21.11 <gleiches Testverzeichnis> fabric`:

- Vanilla-Cache erneut auf Integrität geprüft und wiederverwendet.
- Fabric 0.20.1, 8 zusätzliche Bibliotheken, 84 Classpath-Einträge.
- Vorhandenes Temurin Java 21 erkannt.

Ein initialer Debug-Downloadlauf scheiterte an einem Windows-Stack-Überlauf. Ursache war der 64-KiB-Puffer im verschachtelten Async-Future; Heap-Puffer behebt ihn. Der vollständige Wiederholungslauf bestand. Kein größerer Stack als bloße Symptombehandlung konfiguriert.

## Reproduzieren

```powershell
$env:Path = "$env:USERPROFILE/.cargo/bin;" + $env:Path
$env:CARGO_TARGET_DIR = Join-Path $PWD 'target'
npm test
npx playwright test
cargo test --manifest-path services/game-launcher/Cargo.toml
cargo test --manifest-path services/authentication/Cargo.toml
cargo test --manifest-path apps/launcher/src-tauri/Cargo.toml
```

Native Fensterprüfung/aktueller Build-Pfad: siehe ../PROJECT_STATUS.md. Kein echter Microsoft-Login, Minecraft-Spielstart, Mehrspielertest oder FPS-Benchmark erfolgt. Dafür ist die eigene zugelassene OAuth-App und ein rechtmäßig berechtigtes Konto notwendig. Synthetische Sessions werden ausschließlich in reinen Unit-Tests benutzt, niemals zum Spielstart.

UI-Nachprüfung: 8 Unit- und jetzt 4 Browser-Tests bestanden. Der zusätzliche Test prüft Reduced Motion, gespeicherte Motion-/Blur-Abschaltung sowie den sichtbaren Anmeldeblocker. Die unveränderten Rust-Tests behalten den oben dokumentierten letzten Prüfstand. Screenshots wurden nach Abschalten der Bewegung aufgenommen, damit keine Zwischenbilder der Einblendung bewertet werden.
