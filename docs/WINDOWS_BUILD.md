# Windows-Build und Umgebung

Das ursprüngliche Bootstrapper-Log meldete `User may have declined UAC prompt`, anschließend `0x80070642`. Winget gab 1602 zurück: Installation abgebrochen, MSVC und Windows SDK noch nicht installiert. Der unbeaufsichtigte Wiederholungsversuch endete genauso. Keine Sicherheitsabfrage wurde umgangen.

Die anschließende manuelle Installation wurde durch vswhere am 30.11.2026 bestätigt: `C:\Program Files (x86)\Microsoft Visual Studio\2022\BuildTools`. Native Tests kompilieren damit. Rust stable MSVC, Node 24 und WebView2 sind vorhanden. Kein erneuter Toolchain-Download erforderlich.

## Reproduzieren

Im Projektordner `./scripts/build-windows.ps1` ausführen. Das Skript verwendet vorhandene Werkzeuge, einen gemeinsamen `target`-Cache und maximal vier Compilerjobs. `npm ci` läuft nur bei fehlendem `node_modules`. Es testet die nativen Bibliotheken/App, baut Frontend und NSIS und paketiert die Artefakte.

- `artifacts/ONYX.exe`: reguläre Daten unter `%APPDATA%/de.onyx.client`.
- `artifacts/ONYX-0.0.1-Setup.exe`: NSIS-Installation für das aktuelle Windows-Konto.
- `artifacts/ONYX-0.0.1-portable.zip`: `portable.flag` aktiviert Daten neben der EXE in `ONYX-data`.
- `artifacts/SHA256SUMS.txt`: Prüfsummen.

Tatsächliche aktuelle Build-Ergebnisse stehen in ../PROJECT_STATUS.md. WebView2 bleibt Voraussetzung. Refresh-Tokens bleiben auch im Portable-Modus im Credential Manager; kein Tokenexport.

## Vorbereitete Alternative

Vor der manuellen Installation wurden LLVM 23.1.6 und xwin 0.10.0 lokal unter `.build-tools` mit festgehaltenen SHA-256-Werten bereitgestellt. xwin extrahierte Microsoft CRT/SDK ohne Elevation im `winsysroot`-Layout. Ein erster Layoutversuch scheiterte an einer Symlink-Berechtigung; das dokumentierte Windows-Layout ohne Symlinks funktionierte. Diese Alternative wird jetzt nicht benötigt und nicht als geprüfter Release-Build-Weg beworben. `use-local-toolchain.ps1` verändert nur den aufrufenden Prozess, nicht System-PATH oder Registry. Build-Hilfsmittel werden nicht mit der Anwendung verteilt.

Quellen: [Microsoft Installer-Exitcodes](https://learn.microsoft.com/en-us/visualstudio/install/use-command-line-parameters-to-install-visual-studio), [Tauri Windows-Build](https://v2.tauri.app/distribute/windows-installer/), [xwin](https://github.com/Jake-Shadle/xwin).
