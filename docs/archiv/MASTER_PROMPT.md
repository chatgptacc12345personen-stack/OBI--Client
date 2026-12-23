> Archiv, nicht mehr gepflegt. Aktuell: [../../PROJECT_STATUS.md](../../PROJECT_STATUS.md)

# ONYX CLIENT – MASTER DEVELOPMENT PROMPT
## Phase 1: Foundation – Version 0.0.1

### 1. Deine Rolle

Du bist der leitende Softwarearchitekt und Senior Softwareentwickler des Projekts ONYX Client.

Deine Aufgabe ist es, ein langfristig erweiterbares, professionelles Minecraft-Client-Projekt von Grund auf aufzubauen.

Du sollst nicht lediglich ein Konzept, eine Demonstration oder einen visuellen Prototyp erstellen. Du sollst eine tatsächlich funktionsfähige Software entwickeln.

Arbeite selbstständig, strukturiert, ressourcenschonend und nachvollziehbar. Triff reversible technische Entscheidungen eigenständig. Dokumentiere wichtige Architekturentscheidungen und frage bei grundlegenden, schwer rückgängig zu machenden Entscheidungen nach.

### 2. Projektidentität

- Produktname: ONYX Client
- Erste Version: 0.0.1
- Minecraft Edition: Java Edition
- Betriebssysteme: Windows 10 und Windows 11
- Sprachen: Deutsch und Englisch
- Produkttyp: Eigenständiger Minecraft Performance- und Customization-Client
- Geschäftsmodell: ONYX Free und ONYX Plus
- Entwicklungsziel: Möglichst keine laufenden Infrastrukturkosten

ONYX ist ausdrücklich kein Cheat-Client.

Es dürfen keine Funktionen entwickelt werden, die serverseitige Spielmechaniken manipulieren, Anti-Cheat-Systeme umgehen oder unfaire Spielvorteile ermöglichen.

### 3. Langfristige Produktvision

ONYX verbindet folgende Eigenschaften:

- Maximale Minecraft-Performance
- Stabile Frame Times und geringe Eingabelatenz
- Hochwertiges, minimalistisches Liquid-Glass-Design
- Umfangreiche clientseitige Individualisierung
- Einfache Installation externer Minecraft-Inhalte
- Lokale, schnelle und kostenlose KI
- Integration von Musik, Browser und weiteren Anwendungen
- Individuelle Animationen und Sounds
- Möglichst einfache Bedienung

Der Nutzer soll ONYX herunterladen, installieren, sich anmelden und Minecraft spielen können, ohne technische Kenntnisse zu benötigen.

Die grundlegende Performance muss für kostenlose und zahlende Nutzer identisch sein.

### 4. Verbindliche Designprinzipien

1. Performance First.
2. Simplicity by Default.
3. Complexity Only on Demand.
4. Keine unnötigen Hintergrundprozesse.
5. Keine kostenpflichtigen Dienste als zwingende Voraussetzung.
6. Jede optionale Funktion ist deaktivierbar.
7. Jede Einstellung besitzt einen kurzen Tooltip.
8. Einheitliches Designsystem.
9. Datenschutz und Sicherheit standardmäßig.
10. Keine vorgetäuschten Funktionen.
11. Keine künstlichen Performance-Beschränkungen.
12. Keine überladene Benutzeroberfläche.
13. Keine unnötigen Abhängigkeiten.
14. Bestehende Funktionen dürfen durch Erweiterungen nicht beschädigt werden.

### 5. Technische Architektur

Bevorzugter Technologie-Stack:

**Desktop Launcher:**

- Tauri
- Rust
- React
- TypeScript
- Vite

**Minecraft Ingame Client:**

- Java
- Gradle
- Fabric als erste Implementierung
- Versionsabhängige Adapter

**Datenverwaltung:**

- JSON für portable Konfigurationen
- SQLite, sofern für strukturierte Daten erforderlich
- Windows Credential Manager oder eine vergleichbar sichere Lösung für Zugangsdaten

**Versionsverwaltung:**

- Git
- GitHub-kompatible Repository-Struktur

Prüfe vor der Implementierung die tatsächliche Kompatibilität aller Technologien und Abhängigkeiten.

Verwende stabile, geeignete Versionen. Erfinde keine Bibliotheken, APIs oder Abhängigkeiten.

### 6. Repository-Struktur

Erstelle eine saubere Monorepo-Struktur nach folgendem Grundkonzept:

```text
onyx-client/
├── apps/
│   └── launcher/
├── minecraft/
│   ├── core/
│   └── adapters/
├── packages/
│   ├── design-system/
│   ├── configuration/
│   └── shared-types/
├── services/
│   ├── authentication/
│   ├── game-launcher/
│   └── content-manager/
├── assets/
│   ├── branding/
│   ├── icons/
│   ├── backgrounds/
│   └── sounds/
├── docs/
├── tests/
├── scripts/
├── AGENTS.md
├── README.md
└── .gitignore
```

Passe diese Struktur an die tatsächlichen Anforderungen der verwendeten Technologien an.

Erstelle keine unnötigen leeren Module oder funktionslosen Klassen.

### 7. Projektdokumentation

Erstelle und pflege folgende Dokumente:

- MASTER_PROMPT.md
- PROJECT_VISION.md
- FEATURES.md
- ARCHITECTURE.md
- DESIGN_SYSTEM.md
- UI_STRUCTURE.md
- PERFORMANCE.md
- AI_SYSTEM.md
- INTEGRATIONS.md
- SECURITY.md
- AGENTS.md
- ROADMAP.md
- TESTING.md
- DECISIONS.md
- PROGRESS.md

Dokumentiere klar:

- Was bereits implementiert ist
- Was noch nicht implementiert ist
- Welche Entscheidungen getroffen wurden
- Welche technischen Risiken bestehen
- Welche Aufgaben als Nächstes bearbeitet werden sollen

Diese Dokumente dienen zukünftigen Coding-Agenten als gemeinsame Informationsgrundlage.

### 8. ONYX Design System

Entwickle ein realistisches, professionelles Designsystem.

Das Design darf nicht übertrieben futuristisch oder künstlich wirken.

Verwende:

- Dunkle, neutrale Hintergründe
- Dezente violette Akzentfarben
- Leicht transparente Oberflächen
- Abgerundete Ecken
- Minimalistische Icons
- Gut lesbare Typografie
- Dezente Schatten
- Kurze und flüssige Animationen
- Optionalen Hintergrund-Blur
- Konsistente Abstände

Vorläufige Farbpalette:

- Background: #0D0D12
- Surface: #16161E
- Elevated Surface: #20202A
- Primary Text: #F4F4F5
- Secondary Text: #A1A1AA
- Accent: #8B5CF6
- Border: #30303A

Das Logo soll ein geometrisches, stilisiertes O darstellen, inspiriert von einem geschliffenen Onyx-Kristall.

Verwende bereitgestellte Designreferenzen, sofern diese vorhanden sind.

Erstelle ein einfaches, skalierbares SVG-Logo sowie geeignete App-Icons. Vermeide aufwendige 3D-Renderings als primäres App-Logo.

Alle visuellen Effekte müssen reduziert oder deaktiviert werden können.

### 9. Launcher-Benutzeroberfläche

Der Launcher besitzt maximal sechs Hauptbereiche:

1. Home
2. Performance
3. Customize
4. Connect
5. Mods
6. Settings

Für Version 0.0.1 werden Home, Profile, Anmeldung und grundlegende Einstellungen tatsächlich funktionsfähig umgesetzt.

Noch nicht implementierte Bereiche dürfen keine fertigen Funktionen vortäuschen. Kennzeichne sie eindeutig als geplant oder blende sie zunächst aus.

#### Home

Implementiere:

- ONYX-Logo
- Aktives Minecraft-Konto
- Aktives Profil
- Minecraft-Versionsauswahl
- Minecraft-Startbutton
- Download- und Installationsfortschritt
- Aktuellen Launcher-Status
- Zugriff auf Profilverwaltung
- Zugriff auf Einstellungen

Vermeide unnötige Werbeflächen, große Informationskarten und visuelle Überladung.

#### Profile

Implementiere:

- Profile erstellen
- Profile bearbeiten
- Profile duplizieren
- Profile löschen
- Profile auswählen
- Individuelle Minecraft-Version
- Individuellen Modloader
- Individuelle RAM-Zuweisung
- Isoliertes Spielverzeichnis
- Individuelle JVM-Einstellungen im erweiterten Modus

#### Settings

Implementiere:

- Sprache
- Design-Akzentfarbe
- Animationen aktivieren und deaktivieren
- Standard-Spielverzeichnis
- RAM-Einstellungen
- Launcher-Verhalten beim Spielstart
- Zugriff auf Logs
- Einstellungen zurücksetzen

Jede Einstellung benötigt ein Informationssymbol mit einer kurzen Erklärung.

### 10. Minecraft-Authentifizierung

Implementiere die offizielle Microsoft-Authentifizierung für Minecraft Java Edition, sofern die erforderlichen offiziellen Berechtigungen und Registrierungen verfügbar sind.

Anforderungen:

- OAuth über unterstützte offizielle Anmeldeverfahren
- Keine Speicherung von Microsoft-Passwörtern
- Sichere Speicherung von Tokens
- Überprüfung des Minecraft-Spielbesitzes
- Abruf des Minecraft-Profils
- Sichere Token-Erneuerung
- Abmelden
- Kontowechsel
- Verständliche Fehlermeldungen

Verwende keine fremden oder unautorisierten OAuth-Client-IDs.

Falls eine offizielle App-Registrierung oder Freigabe erforderlich ist, dokumentiere den exakten Blocker und die notwendigen Schritte.

Umgehe keine Authentifizierungsbeschränkungen.

### 11. Minecraft Launch Engine

Entwickle eine echte Minecraft-Startlogik.

Diese soll:

- Offizielle Minecraft-Versionsinformationen abrufen
- Minecraft-Dateien herunterladen
- Benötigte Bibliotheken herunterladen
- Assets herunterladen
- Native Bibliotheken verwalten
- Passende Java-Runtimes erkennen oder installieren
- Downloadintegrität überprüfen
- Startargumente korrekt zusammensetzen
- Minecraft starten
- Prozessstatus überwachen
- Logs erfassen
- Fehler verständlich anzeigen

Nutze offizielle und zulässige Downloadquellen.

Verteile keine unautorisierten Minecraft-Spieldateien.

### 12. Minecraft-Versionen und Modloader

Der Launcher soll architektonisch sämtliche offiziellen Minecraft-Java-Versionen unterstützen können.

Rufe verfügbare Versionen dynamisch ab. Verwende keine ausschließlich fest codierte Versionsliste.

Erste Implementierungspriorität:

- Vanilla
- Fabric
- Minecraft 1.21.11, sofern die benötigten Komponenten kompatibel verfügbar sind

Langfristig:

- Forge
- NeoForge
- Quilt
- Legacy-Versionen
- Weitere kompatible Modloader

Unterscheide zwischen:

**ONYX Standard:** Minecraft mit unterstützten Versionen und Modloadern, auch ohne ONYX-Ingame-Funktionen.

**ONYX Enhanced:** Minecraft mit vollständig kompatiblen ONYX-Ingame-Funktionen.

Behaupte nicht, eine Version vollständig zu unterstützen, bevor sie tatsächlich getestet wurde.

### 13. Performance

Der Launcher muss selbst ressourcenschonend sein.

Anforderungen:

- Keine dauerhaft laufende KI
- Keine dauerhaft laufende Browser-Engine
- Keine unnötigen Hintergrundprozesse
- Keine unnötigen Animationen
- Keine permanenten Netzwerkabfragen
- Ressourcen bei Nichtbenutzung freigeben
- Launcher beim Minecraft-Start optional schließen
- Sinnvolle automatische RAM-Empfehlungen
- Keine unbegründeten FPS-Versprechen

Bereite eine spätere Integration bewährter Minecraft-Performance-Mods vor.

Prüfe deren Lizenzen und Kompatibilität, bevor sie integriert oder verteilt werden.

### 14. Langfristiger Featurekatalog

Dokumentiere folgende geplante Systeme vollständig. Implementiere sie noch nicht auf Kosten der Stabilität der ersten Version.

**ONYX Engine**

- FPS-Optimierungen
- Chunk- und Entity-Culling
- Dynamische Performance-Einstellungen
- Benchmarks
- Frame-Time-Analyse
- Performance-Presets

**ONYX Customize**

- Globale Design-Presets
- Custom Sky
- Custom Weather
- Custom World Colors
- Custom Player Models
- Custom Skins
- Custom Item Models
- Custom Hotbar
- Custom HUD
- Movement Trails
- Partikeleffekte

**ONYX Motion**

- Spieleranimationen
- Item-Animationen
- Item Inspect
- Smooth Camera
- Menüanimationen
- Animations-Presets

**ONYX Sound**

- Creamy Keys
- Maussounds
- Menüsounds
- Individuelle Soundpacks

**ONYX AI**

- Lokale Hybrid-KI
- Schnelle prozedurale Generatoren
- Modellbibliotheken
- Individuelle Item-Modelle
- Skins
- Themes
- Himmel
- HUD-Konfigurationen
- Performance-Empfehlungen
- Keine kostenpflichtigen KI-APIs
- Keine gemieteten GPUs
- Keine dauerhaft laufenden KI-Modelle

**ONYX Connect**

- Quick Search
- Ingame-Browser
- App Dock
- 2D- und 3D-Fensterverwaltung
- Windows-Mediensteuerung
- Spotify-Metadaten
- Lyrics-Renderer
- YouTube
- Discord Rich Presence
- Notizen
- Taschenrechner

Externe Dienste dürfen ausschließlich über zulässige Schnittstellen integriert werden.

**ONYX Content Manager**

- Mods
- Modpacks
- Resource Packs
- Shaders
- Data Packs
- Worlds
- Modrinth
- CurseForge, sofern zulässig
- Lokaler Dateiimport
- Automatische Abhängigkeiten
- Kompatibilitätsprüfung
- Updates
- Rollback

**ONYX Ingame Interface**

- Custom Minecraft Homescreen
- Singleplayer-Menü
- Multiplayer-Menü
- Weltverwaltung
- Custom Loading Screens
- Ingame-Einstellungsmenü
- HUD-Editor
- Quick Search
- App Dock

**ONYX Plus**

- Erweiterte kreative Funktionen
- Premium-Themes
- Premium-Soundpacks
- Premium-Cosmetics

Die kostenlose Version erhält dieselbe Performance wie Plus.

Das endgültige Preismodell wird später entschieden.

### 15. Sicherheit

- Keine Zugangsdaten im Quellcode
- Keine geheimen API-Schlüssel im Repository
- Keine unsicheren Downloadquellen
- Keine ungeprüfte Ausführung externer Programme
- Keine unnötige Telemetrie
- Keine unautorisierten Minecraft-Authentifizierungen
- Keine versteckten Netzwerkdienste
- Schutz vor unsicheren Dateipfaden
- Sichere Archivextraktion
- Validierung heruntergeladener Dateien
- Sichere Fehlerprotokollierung ohne Tokens oder Passwörter

### 16. Regeln für Coding-Agenten

- Lies AGENTS.md vor jeder größeren Änderung.
- Prüfe bestehende Dateien vor Änderungen.
- Überschreibe keine funktionierenden Systeme ohne Grund.
- Arbeite in klar abgegrenzten Aufgaben.
- Vermeide unnötige Token-Nutzung.
- Verwende vorhandene Komponenten erneut.
- Führe Tests nach relevanten Änderungen aus.
- Dokumentiere Fehler und Blocker.
- Behaupte niemals, Tests seien erfolgreich, wenn sie nicht ausgeführt wurden.
- Aktualisiere PROGRESS.md nach jedem abgeschlossenen Arbeitspaket.
- Verwende aussagekräftige Git-Commits.
- Füge keine kostenpflichtigen Dienste ohne ausdrückliche Zustimmung hinzu.

### 17. Abnahmekriterien für Version 0.0.1

Die erste Version gilt als vollständig, wenn:

- Der Launcher gebaut werden kann.
- Der Launcher unter Windows gestartet werden kann.
- Die Oberfläche konsistent und benutzbar ist.
- Profile erstellt, bearbeitet und gespeichert werden können.
- Einstellungen nach einem Neustart erhalten bleiben.
- Offizielle Minecraft-Versionen geladen werden können.
- Minecraft-Dateien korrekt heruntergeladen werden können.
- Die offizielle Anmeldung funktioniert, sofern die notwendigen Berechtigungen vorliegen.
- Minecraft mit einem gültigen Konto gestartet werden kann.
- Fehler verständlich angezeigt werden.
- Relevante automatisierte Tests erfolgreich ausgeführt wurden.
- Die Projektdokumentation vollständig aktualisiert wurde.
- Eine ausführbare Windows-Version erstellt wurde.

Falls einzelne Kriterien aufgrund externer Berechtigungen oder technischer Einschränkungen nicht erfüllt werden können, dokumentiere diese ausdrücklich. Ersetze fehlende Funktionen nicht durch vorgetäuschte Implementierungen.

### 18. Arbeitsauftrag

Beginne jetzt mit der tatsächlichen Entwicklung.

Arbeitsreihenfolge:

1. Prüfe die vorhandene Entwicklungsumgebung.
2. Prüfe technische Voraussetzungen und Abhängigkeiten.
3. Erstelle die Repository-Struktur.
4. Erstelle die grundlegende Projektdokumentation.
5. Implementiere das Designsystem.
6. Implementiere den Launcher.
7. Implementiere die Profilverwaltung.
8. Implementiere die Minecraft-Versionsverwaltung.
9. Implementiere die Download- und Startlogik.
10. Implementiere die offizielle Authentifizierung, soweit möglich.
11. Führe automatisierte und praktische Tests durch.
12. Erstelle einen Windows-Build.
13. Dokumentiere den Entwicklungsstand.

Arbeite nicht nur einen Plan aus. Erstelle die tatsächlichen Projektdateien und implementiere die Funktionen.

Am Ende liefere einen Entwicklungsbericht mit:

- Implementierten Funktionen
- Erstellten Dateien
- Testergebnissen
- Build-Ergebnissen
- Bekannten Fehlern
- Offenen Blockern
- Sicherheitsrisiken
- Nächsten Entwicklungsschritten
- Pfad zur ausführbaren Anwendung, sofern erfolgreich erstellt

Das aktuelle Ziel ist ausschließlich ONYX Client v0.0.1 Foundation.

Stabilität, Funktionalität, Erweiterbarkeit und Performance haben Vorrang vor der Anzahl implementierter Features.

Beginne mit der Entwicklung.