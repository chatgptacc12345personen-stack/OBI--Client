# Integrationen

Aktuell: Mojang-Versionsmanifest und offizielle Artefaktquellen, Tauri/WebView2, Java-Erkennung per `java -version`. Keine weiteren Dienste verbunden.

Geplant: Fabric, später Forge/NeoForge/Quilt, Modrinth, zulässiger CurseForge-Zugriff, lokaler Import mit Abhängigkeits- und Kompatibilitätsprüfung. Keine automatischen Mod-Downloads aus nicht geprüften Quellen.

Connect: Quick Search, optionaler Ingame-Browser, App Dock, 2D/3D-Fenster, Windows-Mediensteuerung, Spotify-Metadaten, Lyrics, YouTube, Discord Rich Presence, Notizen und Rechner. Vor Umsetzung jedes Dienstes offizielle Schnittstellen, Rechte, Datenschutz und Lizenzbedingungen prüfen. Keine Browser-Cookies oder fremden App-Tokens auslesen.

Minecraft 1.21.11 / Fabric: Fabric bietet die Version an; die offizielle Fabric-Dokumentation nennt JDK 21. Damit ist Verfügbarkeit belegt, nicht ONYX-Laufzeitkompatibilität.

Quellen: https://fabricmc.net/use/?version=1.21.11 und https://github.com/FabricMC/fabric-docs/blob/main/versions/1.21.11/develop/getting-started/setting-up.md .

Stand 30.11.2026: Fabric-Meta/Maven und offizielle Mojang-Java-Runtime-Installation sind inzwischen implementiert und durch echte Downloads geprüft. Microsoft-/Xbox-/Minecraft-Authentifizierung ist implementiert; echter Kontozugriff und Spielstart bleiben bis zur eigenen App-Freigabe ungeprüft. Die oben genannte Fabric-Planung ist damit überholt.
