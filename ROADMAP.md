# Roadmap

## v0.1.0 · Functional Launcher (fast fertig)
- [ ] Eigentümer meldet sich in der Desktop-App an (Konto › Mit Microsoft anmelden).
- [ ] Bei HTTP 403: Minecraft-API-Freigabe für die ONYX-App beantragen und abwarten.
- [ ] Echter Vanilla-Start 1.21.x, dann Fabric-Start; Exit/Crash und „Launcher ausblenden“ prüfen.
- [ ] Danach Version auf 0.1.0 heben (package.json, Cargo.toml, tauri.conf.json).

## v0.2.0 · Mods
- Modrinth-API: Suche, Versionen passend zu Minecraft/Loader, Abhängigkeiten, SHA-512-Prüfung, Installation in den Profilordner.
- Ersetzt den Beispiel-Katalog in `ModLibrary.jsx`; Import echter .jar-Dateien.
- Download-Abbruch und Byte-Fortschritt.

## v0.3.0 · Inhalte
- [x] Resource Packs und Shader (Iris automatisch).
- [x] Modpacks (Modrinth `.mrpack`) als neues Profil.
- [x] Weitere Loader: Quilt, NeoForge, Forge.
- [ ] Exakte Loader-Version aus Modpacks übernehmen; Modpack-Updates.
- [ ] CurseForge (wartet auf API-Schlüssel).

## v0.4.0 · Plattform
- Signierte Releases, automatischer Updater.
- Ältere Minecraft-Versionen (Legacy-Assets).

## Später
- Eigene Ingame-GUI und Client-Module (eigener Fabric-Mod), Community-Funktionen, AI Studio mit echter Generierung.
