# Sicherheit

Keine Passworteingabe in ONYX, keine Fremd-Client-ID, kein Client-Secret im Desktop-Programm. OAuth-Systembrowser mit PKCE/S256 und zufälligem State. Loopback-Callback ausschließlich lokal, zeitlich und in der Größe begrenzt; doppelte Parameter/falscher State abgelehnt. Keine Authentifizierungsumgehung.

Refresh-Tokens ausschließlich im Windows Credential Manager, Access-Tokens im nativen Speicher. Sensitive langlebige String-/Byte-Puffer werden soweit möglich mit zeroize behandelt. Keine Tokens in Konfiguration, Frontend, Portable-ZIP oder Logs. JSON-Parsing/HTTP-Bibliotheken können vorübergehende Kopien im Prozessspeicher erzeugen; vollständige Memory-Zeroization wird nicht behauptet. Test-Vault verwendet nur synthetische Werte und entfernt sie nach dem Test.

Downloads ausschließlich HTTPS von explizit zugelassenen Mojang-/Minecraft-/Fabric-Hosts, Redirects abgewiesen. Hash und Größe vor Übernahme prüfen. SHA-1 ist Publisher-Kompatibilitätsprüfung, keine Signatur; Vertrauen in TLS/Publisher bleibt notwendig. Größenlimits für Metadaten/Streams und maximal sechs parallele Downloads.

Pfad-/ZIP-Prüfungen verhindern Parent-Traversal, absolute Artefaktpfade, ADS, unsichere Windows-Namen und vorhandene Reparse Points/Symlinks. Native-Archive haben ein Entpacklimit. Atomare Downloads erhalten vorherige Dateien bei Fehlern. Installationen in benutzereigene Verzeichnisse; adversariale lokale TOCTOU-Manipulationen sind nicht vollständig ausgeschlossen.

Keine Shell-Ausführung von Spielargumenten. Java-Version vor Start prüfen, unbekannte Argumentplatzhalter ablehnen. Experten-JVM-Argumente sind auf -D/-XX: eingeschränkt, aber keine Sandbox. Prozessausgabe schwärzt Session-Tokens; übergroße Logzeilen werden verworfen. Das Spiel selbst läuft mit den Rechten des angemeldeten Windows-Nutzers.

Native Schutztests einschließlich Credential-Manager-Roundtrip bestehen. Echte OAuth-/Ownership-Abnahme steht mangels eigener zugelassener App aus. Windows-Builds sind unsigniert; kein Auto-Updater und keine Zertifizierung behauptet. Keine Windows-Sicherheitseinstellungen geändert, keine UAC-Abfrage umgangen.
