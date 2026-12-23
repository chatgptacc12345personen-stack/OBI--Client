> Archiv, nicht mehr gepflegt. Aktuell: [../../PROJECT_STATUS.md](../../PROJECT_STATUS.md)

# Entwicklungsbericht · 30.11.2026

**ONYX 0.0.1 ist als native Windows-Anwendung gebaut und gestartet. Ein tatsächlicher Minecraft-Spielstart ist noch nicht abgenommen.**

## Behobene Probleme

- Fehlender MSVC-Linker: Die manuell installierten Visual Studio 2022 Build Tools sind über vswhere und erfolgreiche native Kompilierung bestätigt. Keine erneute Installation erforderlich. Der frühere Setup-Abbruch 1602 war durch die abgebrochene Administratorbestätigung verursacht; Details in WINDOWS_BUILD.md.
- Stack-Überlauf beim echten Minecraft-Download: 64-KiB-Prüfpuffer auf den Heap verschoben. Vollständiger Wiederholungslauf erfolgreich.
- Windows-Pfadvalidierung und Profil-Isolation verbessert; vorhandene Profile und UI-Funktionen erhalten.

## Implementiert

- Vanilla-Versionen, Client, Assets, Bibliotheken, Native Libraries und Logging-Dateien; Hash-/Größenprüfung, atomarer Downloadcache, begrenzte Parallelität, sichere Pfade und Fehlerbehandlung.
- Fabric-Installation über offizielle Quellen, Maven-Pfadprüfung und Integritätsprüfung.
- Java-Erkennung und Installation offizieller Mojang-Runtimes; Major-Version wird mit dem tatsächlichen Java-Prozess geprüft.
- JVM-/Minecraft-Argumente, Konto-/Besitzprüfung vor Spielstart, Prozessüberwachung und Token-Redaktion an native Oberfläche angebunden.
- Microsoft Authorization Code mit PKCE, Loopback-Callback, State-Prüfung, Timeout/Abbruch, Xbox/XSTS/Minecraft-Austausch, Refresh und Logout vorbereitet. Refresh-Tokens ausschließlich im Windows Credential Manager; kein fremder Client-ID-Fallback.
- Portable Datenablage mit portable.flag, reproduzierbare Build-/Packaging-Skripte und SHA256SUMS.txt.

## Tests und praktische Prüfung

**39 automatisierte Tests bestanden:** 8 TypeScript, 3 Browser, 18 Game Launcher, 6 Authentication, 4 Desktop. Darunter echte sichere Speicherung eines synthetischen Testwertes im Windows Credential Manager und natives Speichern/Wiederherstellen der Konfiguration. Details und Wiederholungsbefehle: TESTING.md.

Echte Installation von Minecraft 1.21.11: 4.670 Dateien geprüft, 76 Classpath-Einträge. Offizielle Java-Runtime mit 484 Manifest-Einträgen installiert und Java 21 ausgeführt. Anschließend Cache erneut geprüft und Fabric 0.20.1 mit 8 zusätzlichen Bibliotheken installiert; 84 Classpath-Einträge. Testdaten liegen unter %LOCALAPPDATA%/ONYX-install-test.

Frontend-Build und optimierter Windows-Build einschließlich NSIS erfolgreich. Die finale EXE wurde als identische Kopie unter .build-tools/smoke mit isolierter portabler Datenablage tatsächlich gestartet. Das native Home-Fenster wurde visuell geprüft; WebView2 und die Oberfläche wurden geladen, der Prozess reagierte. Die zusätzliche manuelle Einstellungs-/Neustartprüfung wurde nicht abgeschlossen; Persistenz ist durch die automatisierten Browser- und nativen Tests belegt. Keine Behauptung einer vollständigen manuellen Prüfung aller nativen Dialoge.

## Build-Ergebnisse

Projektwurzel: Repository-Ordner

- EXE: artifacts/ONYX.exe (13.450.752 Bytes).
- Installer: artifacts/ONYX-0.0.1-Setup.exe (NSIS, Windows x64).
- Portable: artifacts/ONYX-0.0.1-portable.zip; benötigt installiertes WebView2. Tokens werden absichtlich nicht portabel übertragen.
- Prüfsummen: artifacts/SHA256SUMS.txt.
- EXE SHA-256: 8F93FB5F913254D8EBF5019375DC384741FE60CF496B8DE96786842239FB1CE9.

Die Installer-Erstellung ist geprüft; Installation/Deinstallation auf einem frischen Windows-System noch nicht. Artefakte sind unsignierte Entwicklungsbuilds, keine fertige Veröffentlichung.

## Verbleibende Blocker und notwendige Benutzeraktionen

1. Eigene Microsoft-App und zulässiger Minecraft-Java-API-Zugang fehlen. Der Projektinhaber muss die App registrieren, erforderliche Freigaben klären und sich selbst anmelden. Genaue Schritte und Quellen stehen in AUTHENTICATION.md. Keine Anmeldung wurde vorgetäuscht.
2. Danach echte Anmeldung, Refresh, Kontowechsel, Logout und Vanilla-/Fabric-Spielstart prüfen. Downloadnachweise ersetzen keinen Kompatibilitäts- oder Mehrspielertest.
3. Vollständige manuelle native Dialogprüfung, Installer auf sauberem Windows und Verhalten beim Schließen des Launchers während des Spiels stehen aus.
4. Legacy-Asset-Layouts werden weiterhin bewusst abgewiesen; kein Download-Abbruch, kein Byte-Fortschritt, kein signierter Updater. Einzelne Backend-Fehlertexte sind Englisch. Keine FPS-Verbesserung oder hardwarebasierte RAM-Empfehlung nachgewiesen.

## Nächste Schritte

Zuerst eigene OAuth-App freigeben und die reale Authentifizierungs-/Spielstartkette abnehmen. Anschließend gezielt dabei auftretende Fehler beheben und Installer/portable Version auf einem sauberen Windows-System prüfen. Keine weiteren großen Features vor dieser Abnahme.

## Designkorrektur nach Nutzerfeedback · 30.11.2026

Die bisherige Foundation-Oberfläche entsprach der Bildreferenz nicht ausreichend. Hero ersetzt durch eine lokale, generierte nächtliche Minecraft-Blocklandschaft; Originalreferenz unverändert. Glasflächen erhalten abgestufte Transparenz, helle Randreflexe und violette Schatten. Navigation, Karten, Kontoanzeige und Dialoge überarbeitet. Seiteneinblendung 340 ms, Dialog 260 ms, einmalige Landschaftseinblendung 1100 ms; keine dauerhafte Animationsschleife. Hover-/Druckzustände und Schalter animiert. Einstellungen und prefers-reduced-motion schalten Bewegung ab, Blur bleibt optional.

Anmeldung weiterhin NICHT funktionsfähig ohne eigene Microsoft-App/Freigabe. Der Nutzer hat bestätigt, dass noch keine eigene App registriert wurde. Der Dialog unterscheidet nun Browser-Vorschau und fehlende Desktop-Konfiguration und nennt nutzbare Funktionen. Kein persönlicher Skin vorgetäuscht; echte Skin-Anzeige noch offen. Die App-Registrierung ist Entwickleraufgabe, nicht Aufgabe jedes späteren Nutzers.

Aktuell erneut bestanden: 8 Unit-Tests, 4 Browser-Tests und TypeScript-/Produktionsbuild. Neuer Browser-Test prüft Motion-Abschaltung, Blur-Abschaltung samt Speicherung sowie blockierte Anmeldung. Native Rust-Implementierung unverändert; die 28 Rust-Tests des vorigen Berichts wurden für diese reine UI-Änderung nicht erneut ausgeführt. Screenshots home.png und account.png visuell geprüft. Aktuelle Artefaktgrößen und Prüfsummen nach dem Neubuild siehe artifacts/SHA256SUMS.txt; ältere Größen/Hashwerte oben beziehen sich auf den vorherigen Build.

Neubuild der Designkorrektur erfolgreich: optimierte ONYX.exe, NSIS-Installer (5,24 MiB) und portable ZIP neu erzeugt und nach artifacts kopiert. Für diesen UI-Neubuild erfolgte keine zusätzliche native Fensterprüfung; die oben dokumentierte native Startprüfung gilt für den vorherigen Build. Aktuelle Oberfläche in Chromium geprüft.

## Eigene Client-ID integriert · 30.11.2026

Eigentümerregistrierung aa50b5af-1c39-493e-b932-8ce8518dd09f im nativen Code als öffentliche Standard-ID hinterlegt. Kein fremder App-Zugang, kein Secret, kein Sicherheits-Bypass. Benutzer müssen keine Umgebungsvariable mehr setzen. Der bestehende vollständige OAuth-/Xbox-/Minecraft-Prozess ist dadurch erreichbar. Backendfehler enthalten Dienstname und HTTP-Status zur konkreten Diagnose. API-Freigabe, echter Login und tatsächlicher Spielstart bleiben ausdrücklich offen bis zum persönlichen Test.

## Design-Handoff als Startmenü · 01.12.2026

Quelle: ONYX-Design-Handoff.zip und design-preview (Originale unverändert). Startseite aus dem gelieferten Layout mit originalem Amethyst-Bild, Glasflächen, Sidebar und CSS-Szenenbewegung übernommen. Implementierung: apps/launcher/src/design/DesignHome.tsx, handoff.css und lokale Assets. Shadow DOM isoliert das gelieferte CSS von den erhaltenen Profil-/Einstellungsseiten. Externe Google-Font-Abfrage entfernt; keine neue Abhängigkeit.

Anstelle des Demo-Kontos wird nur der echte Kontostatus angezeigt. Profilwahl, Sprache, Bewegung, Diagnose, Installation und Start sind an bestehende native Funktionen angeschlossen. Unfertige Mods-/AI-/Community-Einträge sind deaktiviert. Designs öffnet bestehende Designeinstellungen. Keine simulierte Anmeldung oder Spieleausführung. Vorhandene eigene Client-ID bleibt erhalten.

TypeScript-/Vite-Build, 8 Unit-Tests und 4 Browser-Tests bestanden. Screenshot docs/screenshots/home.png visuell geprüft; kompaktes Layout und persistierte Einstellungen getestet. Echter Minecraft-Login/Spielstart weiterhin nicht durch diese UI-Prüfung nachgewiesen.

Windows-Release-Build erfolgreich (2 Minuten). EXE, NSIS-Installer (5,74 MiB) und portable ZIP in artifacts aktualisiert. Aktuelle Hashwerte in artifacts/SHA256SUMS.txt. Native Fenster-/Spielstartprüfung dieses Builds noch offen.

## Komplettes Redesign „Obsidian-Facette“ · 02.12.2026

Oberfläche und Motion neu aufgebaut. Das 3.500-Zeilen-Stylesheet des Handoffs (prototype/style.css, native.css) wurde durch ein einziges Designsystem ersetzt: apps/launcher/src/theme/onyx.css (CSS-Bundle 54,8 → 37,6 kB). Die Designreferenz bleibt erhalten: Obsidian-Basis, violetter Akzent, Glasflächen, Welt-Szenen.

- Shell: Titelleiste entfernt, schmalere Seitenleiste mit Marke, gleitendem Aktiv-Indikator, Sprachwahl und Build-Status unten. Ab 860 px nur Icons.
- Home: Welt als randlose Szene hinter dem ganzen Inhalt, große Wortmarke, Welt-Umschalter direkt auf Home (persistiert), Dock mit Profil (Version, Loader, RAM) und facettiertem Start-Button mit Fortschrittsfüllung während Installation/Start. Karten durch eine ruhige Schnellzugriffsleiste ersetzt.
- Akzent folgt der gewählten Welt und blendet über @property --accent weich um (700 ms).
- Schriften lokal gebündelt (OFL, @fontsource-variable): Unbounded für Wortmarke/Titel/Start, Instrument Sans für UI. Keine Netzabfrage.
- Motion: eine orchestrierte Ankunft auf Home (Szene fokussiert sich, Buchstaben steigen gestaffelt auf, Dock folgt), Weltwechsel als Crossfade, Seitenwechsel per Web-Animation ohne Remount (Entwürfe bleiben erhalten), Popover/Dialog/Toast-Einblendungen, Schalter und Hover. Keine Dauerschleifen: der Launcher läuft neben dem Spiel ohne Animationslast. Einstellung „Bewegte Szenen“ und prefers-reduced-motion schalten alles ab.
- Texte: Großbuchstaben-Eyebrows und „Design Preview“-Hinweise entfernt; unfertige Funktionen sagen ehrlich „noch nicht angebunden“. Ungenutzte Startup-Intro-Komponente entfernt.

Geprüft: TypeScript-/Vite-Build, 8 Unit-Tests, 4 Browser-Tests (neu: Welt-Umschalter auf Home inkl. Persistenz), 28 Rust-Tests (6 Authentication, 18 Game Launcher, 4 Desktop). Windows-Release-Build erfolgreich, EXE 15.864.832 Bytes, Installer 5,58 MiB, Hashes in artifacts/SHA256SUMS.txt (EXE E6849DDC…AE7). Die EXE wurde isoliert portabel gestartet: Fenster „ONYX Client“ geöffnet, Prozess reagierte. Keine visuelle Prüfung des nativen Fensters in dieser Runde; Screenshots stammen aus Chromium.

Unverändert offen: echter Microsoft-Login, Minecraft-API-Freigabe der eigenen App (Client-ID aa50b5af-… ist hinterlegt) und ein tatsächlicher Vanilla-/Fabric-Spielstart.

## 03.12.2026 – isolierte KI-Vorbereitung
Auf Nutzerwunsch ONYX 0.0.4 (package.json) und Studio-Bereiche gelesen. Keine Launcher-/Backend-Änderung. Externes Labor: eigener Ordner außerhalb des Repos. Qwen3.5-2B Q4_K_M (1.270.808.032 Bytes) und llama.cpp b12966 CPU installiert, SHA256 jeweils gegen Anbieter-Metadaten geprüft; Lizenzen beigelegt. 50 synthetische Seed-Beispiele, 6 separate Smoke-Evals, Vorschlagsschema, Start-/Eval-Skript und Claude-Prompt vorbereitet. Unverändertes Modell: 2/6 semantisch bestanden; nicht produktionsreif. Kein Fine-Tuning, kein natives Build; Server nach Test gestoppt. Ergebnisse/Hashes im Labor. Weitere Datenprüfung, größere unabhängige Evaluation und gegebenenfalls QLoRA fehlen.

## 07.12.2026 – isolierte Trailer-Schnittfassung
In launch-trailer/ eine eigenständige Remotion-Produktion erstellt: Original-Sound aus dem bereitgestellten Chat-Anhang, originale Marke/Schriften/Welt-Assets und echte Studio-Aufnahme. Export 1080 × 1920, 60 FPS, 22,2333 s; vollständiger Dekodiertest erfolgreich und originale AAC-Pakete per SHA-256 nachgewiesen. Kontaktbogen und ausgewählte Detailbilder visuell geprüft, Logo-Beschnitt korrigiert. Live-Vorschau localhost:3035. Launcher und Backend unverändert. Offen: Higgsfield verbinden und Hero-Shots integrieren. Keine vollständig fertige Higgsfield-Endfassung behauptet; Details launch-trailer/analysis/QA.md.


## 07.12.2026 – OBI Client TikTok-Neugestaltung
Auf ausdrücklichen Nutzerwunsch Trailer auf OBI Client umgestellt und vertikal neu komponiert. Aktiver Quelltext launch-trailer/src/ObiTrailer.tsx; Export OBI-Client-TikTok-1080x1920-60fps.mp4. 1080 × 1920/60 FPS, Dekodiertest und Audio-Hash erfolgreich, Kontaktbogen geprüft. Produktcode unverändert; Higgsfield bleibt offen.


## OBI Client · Website und Credits

Die HTML-Seiten in apps/website/site sind die Quelle für das Layout. scripts/website-pages.mjs aktualisiert Download, Prüfsumme und Meldungen. Lokaler Shop mit Credit-Paketen und Einzelkäufen für bisher gesperrte Cosmetics. Vor Veröffentlichung KI-Abrechnung und Launcher auf Credits abstimmen. 260 Tests bestanden. Website veröffentlicht auf https://obi-client.obiclient.workers.dev (69dbb1bf-6047-4a13-9d84-39b6fd14c663). Live-Test für Startseite, Weiterleitung, Credits und Cosmetics bestanden. Keine echte Zahlung. Shop-Server unverändert, gesperrte Einzelartikel bleiben als Vorschau gekennzeichnet.

## OBI Verkäufe

Privater Bereich /zahlen mit getrenntem Lesezugang für Bestellungen (scripts/verkaeufe.ps1). Statistikzugang bleibt eingeschränkt. Worker 51ca63c8-3931-44b6-8fdb-713ce30f0a38, ohne die lokalen Shop- und Store-Änderungen. Testmodus aktiv. Bestätigter und abgelaufener Stripe-Testvorgang live geprüft.
