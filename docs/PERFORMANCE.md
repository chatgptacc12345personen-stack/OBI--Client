# Performance

Tauri verwendet den vorhandenen Windows-WebView2-Runtime; keine mitgelieferte Chromium-Installation für die fertige App. Während das Fenster offen ist, existieren WebView-Prozesse. Das absolute Ziel „keine Browser-Engine“ ist mit Tauri nicht vereinbar; gemeint ist hier keine dauerhafte Engine nach Beenden des Launchers.

Keine Polling-Schleifen, Telemetrie, KI, Autostart oder Hintergrunddienste. Manifest einmal beim Öffnen und manuell aktualisieren. Installer maximal sechs parallele Downloads; existierende Dateien nur bei korrekter Größe und SHA-1 wiederverwenden. Streaming statt vollständiger JAR-Dateien im Speicher.

Default-RAM 4 GiB ist momentan ein fester konservativer Startwert, **keine** hardwarebasierte Empfehlung. Automatische RAM-Ermittlung und passender Java-Installer fehlen. Optionale Animationen und Blur abschaltbar.

Web-Bundle im ersten erfolgreichen Build: etwa 247 kB JavaScript (78 kB gzip), 12 kB CSS. Keine belastbaren Messungen für nativen RAM-Verbrauch, Startzeit, FPS oder Frame Times. Keine Optimierungsversprechen vor Benchmarks. Performance-Mods erst nach Lizenz- und Versionsprüfung.

Aktualisierung: Java-Erkennung und offizieller Runtime-Download sind implementiert und praktisch geprüft. Hardwarebasierte RAM-Empfehlungen fehlen weiterhin. Prozessstart kann das Launcher-Fenster ausblenden, beendet dabei aber die WebView-Prozesse nicht; keine vollständige Ressourcenfreigabe durch bloßes Ausblenden behaupten.
