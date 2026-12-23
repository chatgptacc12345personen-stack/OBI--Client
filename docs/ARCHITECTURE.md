# Architektur · Foundation 0.0.1

- `apps/launcher/src`: React/TypeScript-GUI; schmale native IPC-Aufrufe über api.ts, keine Tokens im WebView.
- `apps/launcher/src-tauri`: Konfigurationsvalidierung und atomare Speicherung, Profile, Konto-/Installationssperren, Startkoordination und Logs.
- `services/game-launcher`: Mojang-Metadaten, Vanilla/Fabric-Installer, sechs parallele Datei-Downloads, SHA-1/Größenprüfung, Natives, Java-Erkennung/-Download, Argumentbau und Prozessüberwachung.
- `services/authentication`: OAuth/PKCE im Systembrowser, Xbox/XSTS/Minecraft-Session, Ownership-Prüfung und Windows Credential Manager.
- `packages/configuration`, `shared-types`, `design-system`: gemeinsame Frontend-Verträge, Validierung und Gestaltung.

## Daten und Isolation

Normale App: Tauri app_data_dir für `de.onyx.client`, auf Windows `%APPDATA%/de.onyx.client`. Mit portable.flag neben der EXE: `ONYX-data` neben der EXE. JSON-Schema 1 enthält ausschließlich Einstellungen/Profilinformationen. Schreiben atomar über tempfile; beschädigte Konfiguration wird erhalten und als Fehler gemeldet.

Gemeinsame Dateien: `games/versions`, `libraries`, `assets`, `runtimes`. Individuelle Spielstände/Mods: `games/profiles/<id>`. Löschen eines Profils löscht keine Welten. Verzeichniswechsel verschiebt keine Dateien. Browser-Vorschau hat getrennten localStorage und keine nativen Downloads/Anmeldung.

## Anmeldung und Start

Die öffentliche eigene Client-ID stammt aus ONYX_MICROSOFT_CLIENT_ID (Laufzeit oder Build). Ohne ID kein Login. Refresh-Token ausschließlich im Windows Credential Manager, Access-Token nur nativ. Kontoinformationen im Frontend beschränken sich auf Name/UUID.

Start: gültige Session ermitteln/erneuern → offizielle Dateien verifizieren/installieren → passenden Java-Major bestimmen → Argumentliste ohne Shell erstellen → Prozess starten/überwachen → Ausgabe redigieren → Exitstatus melden. Optionales Ausblenden erst bei tatsächlichem Prozessstart, Wiederanzeigen bei Ende. Beenden des Launchers während eines laufenden Spiels ist noch kein separat abgenommener Lebenszyklus; Prozess hat kill_on_drop, daher Launcher beim Spielen geöffnet oder ausgeblendet lassen.

## Kompatibilität

Windows x64, Vanilla 1.21.11 und Fabric 0.20.1 mit Java 21: Installation tatsächlich geprüft, Gameplay noch nicht. Modernes Mojang-arguments-Format erforderlich; Legacy-Asset-Layouts werden ausdrücklich abgewiesen. Windows-Regeln berücksichtigen Windows/Architektur und NT 10.0 für Windows 10/11; buildnummernspezifische Regeln sind nicht vollständig zertifiziert. Keine ungetesteten Versionen als Enhanced-kompatibel deklarieren.

Noch kein Ingame-Core/Gradle-Adapter, keine kostenpflichtigen Dienste und keine Telemetrie. Siehe ../PROJECT_STATUS.md und AUTHENTICATION.md für verbleibende Abnahmeblocker.
