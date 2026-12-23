# Projektplan: Flügel, Rüstung, Item-Größe, Zoom, Item-Schutz

Stand: 22.12.2026. Status je Projekt: offen, in Arbeit, im Test, fertig.
Entwürfe der Menüseiten: `docs/menue/`. Ausgeliefert ist davon noch nichts.

| Nr. | Projekt | Status |
|---|---|---|
| 1 | Flügel-Bugfix | fertig (in 1.21.11 und 26.4 im Spiel gemessen, alle 25 gebaut) |
| 2 | Eigene Rüstung unsichtbar machen | im Menü von 1.21 bis 26.4, geprüft; 1.20.6 und älter im zweiten Update |
| 3 | Item-Größe | im Menü von 1.21 bis 26.4, geprüft; 1.20.6 und älter im zweiten Update |
| 4 | Zoom | im Menü von 1.21 bis 26.4, geprüft; 1.20.6 und älter im zweiten Update |
| 5 | Item-Schutz | im Menü von 1.21 bis 26.4, geprüft; 1.20.6 und älter im zweiten Update |
| 6 | Neues Menü im Spiel (Liquid Glass) | vom Nutzer abgenommen (22.12.), in 1.21 bis 26.4 fertig und geprüft; 1.20.6 bis 1.15 im zweiten Update |

## Vom Nutzer entschieden (21.12.2026)

1. **ArmorHUD:** OBI hat keins. Die Schalter kommen zu "Rüstung & Hand". Ein eigenes ArmorHUD wäre ein sechstes Projekt.
2. **Versionen:** Der Flügel-Fix geht in alle Versionen. Die vier Features kommen zuerst in 1.21.11 und 26.1 bis 26.4, nach dem Test des Nutzers in die älteren.
3. **Arbeitskopie:** `.worktrees/projekte` im Projektordner, Branch `claude/project-thread-8ql55y`. Danach mit "Client aufräumen und Designs überall testen" zusammenführen.
4. **Ohne Rückfragen weiterarbeiten.** Veröffentlichen bleibt ausgenommen.

**Nutzer, 22.12.2026, nachmittags:** Das Menü ist abgenommen ("kann so bleiben"). Es soll mit Rüstung, Item-Größe, Zoom und Item-Schutz in alle angebotenen Versionen: erst 26.1 bis 26.4, dann 1.21.10 bis 1.15 von neu nach alt. Der große Test kommt danach einmal für alles. Was in einer alten Version technisch nicht geht, wird mit Version genannt.

## Reihenfolge (22.12.2026)

1. Projekt 1 abschließen. Gleichzeitig werden "Client aufräumen und Designs überall testen" und "Client auf Credits statt Premium umstellen" fertig und sichern ihren Stand auf eigenen Branches.
2. Unterschiede-Liste zum restlichen Client und Glas vorbereiten.
3. Aufräumen, Credits und Flügel-Fix zu einem gemeinsamen Stand zusammenführen, sobald beide Branches gemeldet sind.
4. Projekt 6a im neuen Menü, dann anhalten und auf das OK des Nutzers warten.
5. Projekte 2 bis 5, Einstellungen direkt im neuen Menü. Danach 6b.
6. Ganz am Ende der große Test aller Versionen im Aufräum-Thread. Bis dahin wird nur gezielt getestet, was gerade geändert wurde.

Neue Features kommen zuerst in 1.21.11, dann in 26.1 bis 26.4, ältere erst nach dem Test des Nutzers. Ältere behalten bis dahin das alte Menü.

## Grundlagen

| Ordner | Minecraft | Mappings | Java |
|---|---|---|---|
| `mods/onyx-cosmetics` | 1.21.11 (Hauptquelle) | Yarn | 21 |
| `mods/obi-old` | 1.15 bis 1.21.10, 20 Dateien | Yarn | 16, 17 oder 21 |
| `mods/obi-26` | 26.1 bis 26.4, 4 Dateien | Mojang-Namen | 25 |

- **Mod-Loader:** Fabric. Bauen mit `scripts/build-mods.ps1`, einzeln z. B. `build-mods.ps1 26.4`.
- **Schichten:** Eine Datei in `src/<version>` ersetzt die der Hauptquelle. `obi-old/build.gradle` schreibt Quelltext beim Bauen zusätzlich um.
- **Modul-System:** kein Framework, sondern die Feature-Liste in `ObiMenu.java` (7 Fassungen). Menü öffnet mit Rechter Umschalttaste.
- **Einstellungen im Spiel:** Schalter und Regler nach Vorbild `SelfPage.java`, Suche nur auf der Übersicht, kein Feld zum Belegen von Tasten.
- **Keybinds:** nicht in Minecrafts Steuerung registriert, sondern direkt abgefragt (Rechte Umschalttaste, G fürs Inspizieren).
- **Config:** `<Profil>/config/obi-cosmetics/`. Der Launcher schreibt `sky.json` und `visuals.json`, die Mod `ingame.json` und `selfview.json`. Fehlende Felder behalten Standardwerte.
- **Sprache:** `Ui.tr(deutsch, englisch)`.

### Gilt für alle neuen Features

- `ObiMenu` merkt sich bisher nur Ausgeschaltetes, Features sind also von selbst an. Neue Features bekommen einen eigenen gespeicherten Schalter, der standardmäßig aus ist (Zoom an).
- Neue Einstellungen liegen in eigenen Dateien in `config/obi-cosmetics/`. Alte Configs bleiben unberührt.
- Neue Karten im OBI-Menü, keine neuen Fenster oder Tabs. Launcher-Code muss dafür voraussichtlich nicht geändert werden.
- Ein falscher Mixin-Name verhindert den Spielstart. Jede angefasste Version wird gebaut und wirklich gestartet.
- Der Launcher entfernt die Mod, wenn kein OBI-Design aktiv und das OBI-Menü aus ist. Dann fehlen auch diese Features.
- Veröffentlicht wird nur nach ausdrücklichem Ja.

### Überschneidungen mit "Client aufräumen und Designs überall testen"

- Ungespeichert geändert sind dort gerade `mods/obi-old/build.gradle`, mehrere `VersionTest.java` und `fabric.mod.json` der Spieltests.
- Wahrscheinlich beide: `ObiMenu.java`, falls der andere Thread auch das Menü im Spiel aufräumt.
- Regel: In dessen Arbeitskopie ändert dieses Team keinen Mod- oder Launcher-Code. Nur `.claude/agents/` und diese Datei liegen dort.

## 1. Flügel-Bugfix

**Ursache (im Code belegt, noch nicht im Spiel nachgestellt).** Es gibt zwei Flügel-Systeme, beide mit eigenem Fehler:

- **Garderoben-Flügel** (`wear/Wings.java:31`): Der Winkel ist Spielzeit mal Geschwindigkeit. Ändert sich die Geschwindigkeit beim Loslaufen oder Springen, springt der Winkel um die ganze bisherige Zeit. Nach 30 Minuten sind das beim Absprung rechnerisch rund 170 Flügelschläge in einem Bild.
- **Studio-Flügel** (`AccessoryFeature.java:64`): Der Code hält die Kopfneigung für die Laufstärke. Beim Blick nach oben dreht jedes Grad die Flügel um 12 Grad. Betrifft Versionen ab etwa 1.21.2.
- **FPS-Abhängigkeit** (`Outfit.java:258-261`): Der Übergang Boden/Luft läuft pro Bild statt pro Zeit und in der Inventar-Vorschau doppelt.

**Entscheidung:** Flügelschlag je Spieler über die Zeit aufsummieren, Übergang zeitbasiert machen, echte Laufstärke verwenden. Rechenlogik auslagern und mit 30 und 240 FPS testen.

**Dateien:** `wear/Wings.java`, `wear/Wear.java`, `Outfit.java`, `ObiPeers.java`, `AccessoryFeature.java` samt Fassungen in `obi-old` (1.21.10, 1.21.8) und `obi-26` (26.1 bis 26.4), eventuell `obi-old/build.gradle`.

**Nebenwirkung:** Umhänge, Schuhe und Rückenteile nutzen denselben Übergang und ändern sich bei anderen FPS als 60 leicht mit.

## 2. Eigene Rüstung unsichtbar machen

**Schon da:** Seite "Rüstung & Hand" (`SelfView.java`, `SelfPage.java`) mit je einem Regler 0 bis 100 % für Helm, Brustplatte, Hose und Schuhe. 0 % ist unsichtbar, nur optisch und nur bei dir.

**Fehlt:** Elytra, Köpfe und Kürbisse im Helm-Slot, einfache An/Aus-Schalter.

**Entscheidungen:**
- Regler bleiben, dazu je Teil ein Schalter und ein eigener für die Elytra. Standard: alles sichtbar.
- Der Helm-Schalter versteckt auch Köpfe und Kürbisse.
- Bei versteckter Elytra bleiben OBI-Flügel und Umhang vorerst weg wie bisher.
- "Auch bei anderen" bleibt, wie es ist (standardmäßig aus).

**Dateien:** `SelfView.java`, `SelfPage.java`, zwei neue Mixins (Elytra, Kopf-Items), Mixin-Listen, `SelfViewTest`.

## 3. Item-Größe

**Schon da:** Handgröße 40 bis 160 % in "Rüstung & Hand", skaliert aber Arm und Item zusammen. Boden und Inventar: nichts.

**Entscheidungen:**
- Drei Regler mit eigenem Schalter und Reset, 25 bis 200 %, Standard 100 %.
- Hand: nur das Item, eigene First und Third Person. Der alte Regler bleibt und heißt dann klar "Hand und Arm".
- Inventar: auch Hotbar und Item am Mauszeiger. Zahlen und Haltbarkeitsbalken werden nach allen Items gezeichnet, weil große Items sonst die Zahlen im Nachbar-Slot verdecken.
- OBI-Menüs werden vom Boden-Regler ausgenommen, sie nutzen denselben Zeichenweg.

**Dateien:** neue Einstellungsklasse und Menüseite, `ObiMenu.java`, neue Mixins für Hand, Boden, Slots und Hotbar, Mixin-Listen. Ab 26.3 und 26.4 teils andere Einbaustellen.

**Einschränkung:** Ab 1.21.6 wirken stark vergrößerte Inventar-Items pixelig.

## 4. Zoom

**Schon da:** nichts in OBI. Die Launcher-Pakete "Entspannt" und "SMP" bringen Zoomify mit.

**Entscheidungen:**
- Taste C, frei belegbar. C ist in OBI frei; Minecraft nutzt C nur im Kreativmodus zum Speichern der Werkzeugleiste.
- **Taste in den Minecraft-Einstellungen (Wunsch vom 22.12.2026):** Die Zoom-Taste steht unter Optionen, Steuerung, Tastenbelegung in der Gruppe "OBI Client" und wird von Minecraft gespeichert. Das OBI-Menü zeigt dieselbe Belegung, es gibt keinen zweiten Speicherort.
- Sichtfeld und Maus werden nur beim Zeichnen und Drehen umgerechnet, nie die Minecraft-Einstellung selbst. Dadurch ist das Zurücksetzen exakt.
- Der Zoom endet auch bei offenem Fenster, Fokusverlust, Tod und Verlassen der Welt.
- Ist Zoomify installiert, ruht der OBI-Zoom mit einem Hinweis im Menü, sonst zoomt es doppelt.

**Dateien:** neue Zoom-Klasse, Rechenlogik mit Tests, Menüseite, `ObiMenu.java`, `StageFovMixin`, neue Maus-Mixins, Mixin-Listen.

## 5. Item-Schutz

**Schon da:** nichts.

**Entscheidungen:**
- Sperre in drei Wegen, jeweils bevor lokal etwas passiert oder gesendet wird: Drop-Taste in der Welt, Klicks in Fenstern, eigener Weg im Kreativ-Inventar.
- Verteilen per Ziehen, Verschieben, Ausrüsten und Kisten bleiben unberührt. Das Löschfeld im Kreativmodus bleibt frei, es droppt nichts.
- Hinweis über der Hotbar, bei offenem Inventar als Meldung oben rechts, weil das Inventar den Text sonst verdeckt.
- Karte "Item-Schutz" mit Item-Liste, Suche und Filter "Geschützt". Hauptschalter aus, Elytra vorausgewählt.
- Gespeichert werden Item-Namen in `itemguard.json`. Namen, die eine Version nicht kennt, bleiben erhalten.

**Grenzen:** Schließt du ein Fenster mit einem Item am Mauszeiger und dein Inventar ist voll, droppt der Server es. Das lässt sich ohne zusätzliches Paket nicht verhindern. Das Auswerfen aus Bündeln steht nicht im Auftrag und bleibt vorerst möglich.

**Dateien:** neue Klassen für Schutz und Menüseite, drei neue Mixins, `ObiMenu.java`, `OnyxCosmetics.java`, Mixin-Listen. In 26.3 und 26.4 andere Einbaustellen.

## 6. Neues Menü im Spiel (Rechte Umschalttaste) in Liquid Glass

Auftrag vom 22.12.2026. Beginnt erst, wenn das laufende Projekt fertig ist, danach gilt die Reihenfolge aus dem Auftrag.

**Auftrag:** `OBI-Menue-Auftrag/AUFTRAG.md` mit zehn Bildern im Hauptordner (nicht in git). Dort stehen Maße, Seiten, Technik und die Fertig-Liste.

**Vom Nutzer festgelegt:**
- Die Bilder zeigen nur Aufbau, Glas und Verhalten. Symbole, Items, Schwerter, Figur und Welt darauf sind Platzhalter und kommen nicht in den Client. Dort stehen echte Items, der echte Skin und die echte Welt.
- Launcher, Hauptmenü, Pausenmenü und dieses Menü wirken wie ein Produkt. Das Glas ist ein gemeinsamer Baustein und überall lila. Nur kleine Akzente im Hauptmenü dürfen sich nach der Welt richten.
- Änderungen in den Einstellungen sind sofort live im Spiel zu sehen.
- Alles aus dem alten Menü bleibt erreichbar, alte Einstellungen gelten weiter. Keine Regler oder Knöpfe ohne Funktion.
- Namen überall "Designs" und "Outfit", nicht "Loadout" und "Garderobe".
- Hauptmenü, Pausenmenü und Launcher werden jetzt nicht umgebaut. Was dort zu ändern wäre, samt neuer Namen, kommt als Vorschlag für Projekt 7 hierher.

**Halt nach Schritt 6a:** Dem Nutzer zeigen: Screenshots aus dem echten Spiel, Liste der unpassenden Stellen im restlichen Client, FPS mit offenem und geschlossenem Menü, was getestet ist und was nicht. Weiter erst nach seinem OK.

**Überschneidungen:** "Client aufräumen und Designs überall testen" und "Client auf Credits statt Premium umstellen" arbeiten auch an Menüs. Letzterer entfernt Premium aus Ingame-Menü und Shop, deshalb wird hier kein Premium eingeplant.

**Folge für 2 bis 5:** Einstellungslogik und Oberfläche getrennt halten, damit die Karten ins neue Menü umziehen können.

**Analyse:** `docs/menue-projekt6-analyse.md` (Glas-Technik, Rückfall, Live-Ansicht, Klassen, Kachelbilder).

**Stand 22.12.2026:** `LiquidGlass` und `GlassUi` sind fertig und in 1.21.11 im Spiel geprüft (Commit 2379bfe, Test `ONYX_ONLY=glass`), Review steht noch aus. Nächste Schritte:
1. Credits-Branch ist zusammengeführt (22.12.2026).
2. 6a Teil 2: `Features`, Rahmen, Leiste, Seite Funktionen, Einstellungen Rüstung & Hand mit Live-Ansicht.
3. Test und Review, dann anhalten und dem Nutzer zeigen.

**Entscheidungen für 6a:**
- **Menü-Taste in den Minecraft-Einstellungen (Wunsch vom 22.12.2026):** änderbar unter Optionen, Steuerung, Tastenbelegung in der Gruppe "OBI Client", Standard Rechte Umschalttaste. Dieselbe Gruppe nimmt später die Zoom-Taste auf. Ältere Versionen folgen mit dem neuen Menü.
- Der Bildschirm heißt im Code weiter `ObiMenu`. Neu daneben: `Features`, `LiquidGlass`, `GlassUi`, Leiste, je eine Klasse pro Seite und Einstellungsleiste.
- `LiquidGlass` ist der eine Glas-Baustein. Er kopiert das Weltbild verkleinert und weich, nur solange Glas zu sehen ist.
- Glas und Schalter nehmen festes OBI-Lila `#8B5CF6`, nicht die Akzentfarbe aus dem Launcher.
- Bei offenem Menü ist das HUD ausgeblendet, weil die Hotbar sonst in die Leiste ragt.
- Bis 6b zeigen die fünf übrigen Leistenplätze die alten Inhalte im neuen Rahmen.
- Kacheln für Zoom, Item-Größe und Item-Schutz kommen erst mit den Projekten 3 bis 5, damit keine Kachel ohne Funktion erscheint.
- Die Live-Ansicht wechselt nur die eigene Kamera und stellt sie beim Schließen zurück. Es geht nichts an den Server.

## 7. Vorschlag: restlichen Client angleichen (noch nicht beauftragt)

Die ganze Liste mit 25 Unterschieden steht in `docs/menue-projekt6-analyse.md`, Teil A. Offen für den Nutzer:

1. Die Launcher-Seite "Designs" meint Farben und Oberfläche, im Spiel sind "Designs" Waffen-Designs. Vorschlag: Launcher-Seite in "Aussehen" umbenennen.
2. Der Launcher bietet sechs Oberflächen-Stile an, das neue Glas ist aber überall gleich lila. Vorschlag: Die Stile entfallen im Spiel.

## Ablauf je Projekt

Analyse, Design (nur Projekte 2 bis 5), Coding, Test und Review, bei Fehlern zurück ans Coding. Danach Update an den Nutzer mit Testliste. Das nächste Projekt beginnt erst, wenn das aktuelle fertig ist und der Build läuft.

Die Agenten liegen in `.claude/agents/`: `analyse`, `design`, `coding`, `test-review`.
