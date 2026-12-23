# Design: Seiten "Designs", "Outfit", "Mods" (1.21.11)

Gelesen, nichts geändert. [V] = Vermutung. Maße sind Kit-Pixel bei WM = 1920. Im Code alles an `px = (WM-1400)/2` (= 260) hängen, y fest.

## 0. Gemeinsam
- **Fläche:** 260/70/1400x780. **Innen:** x 298 bis 1622 (1324 breit), y 184 bis 816 (632 hoch).
- **Kopf (Mitte y 132):** Seitenbild 302, Titel x 366 (28 px), Untertitel 17 px dahinter, X 1570/106 (`GlassUi.close`).
- **Links vom X, auf allen sechs Seiten (Sache des Rahmens):** Knöpfe "Mod-Liste/Mod list" und "Optionen/Options", H 50, Abstand 12. Ziele: `ObiHome.modsScreen(this)` (Knopf fehlt bei null) und `OptionsScreen(this, client.options)`. Dort liegt auch die Tastenbelegung.
- **Suche:** Lostippen wie heute (32 Zeichen, Esc leert). Sortierung "Standard" / "A bis Z" (heute `ObiMenu.sorted`), gemerkt bis Spielende.
- **Meldungen:** `ObiShop.say/saying` als Glas-Pille, Mitte Fläche, y 786, 5 s.
- **Listen:** nur sichtbare Zeilen zeichnen, Scissor auf Innenbereich, Mausrad 110 px, Balken 5 px. Klickzonen am Scissor kappen wie `ObiMenu.card`.
- **Fehlt in GlassUi:** `round(..., sel)` (gewählt), `scrollbar`, `toast`, Preis-Marke in Lila (`ObiMarket.tag` nutzt `Ui.accent()` und 10,5 px, hier 15 px), Akzent-Knopf in `LiquidGlass.VIOLET` (Ersatz für `ObiMarket.accent`), `toggle` mit "gesperrt".

## 1. Designs (Bild 04)
**Untertitel:** "Dein Look für Werkzeuge und Waffen" / "Your look for tools and weapons".

| Element | Ort | Inhalt | Wirkung |
|---|---|---|---|
| Werkzeug-Pillen | x 298, y 184, H 48, Abstand 12 | `ObiHome.slots()` plus `Kit.SHOWN`, Name `Weapons.slotName` + `Weapons.count`; Standard "blade" | gemerktes Werkzeug |
| Sortierung | rechtsbündig 1622, y 184 | Standard / A bis Z | nur Anzeige |
| Kacheln | ab y 248, 4 Spalten 319x276, Abstand 16 (2 Reihen = Bild) | erste immer "Minecraft-Look" / "Minecraft look", dann `Weapons.list(slot)` | `Weapons.choose(slot, w)`, danach `Weapons.forget()` |

- **Pillen:** alle sieben passen rechnerisch in etwa 1010 px. Wird es mit Sortierung zu eng, Zahl weglassen.
- **Kachel:** echtes Item über `Kit.model(g, Weapons.preview(slot, w), Mitte, y+118, 130, yaw, i)`, jede sichtbare mit eigener Nummer. Name y+238, 17 px, mit `Kit.fit`.
- **Zustände:** gewählt = `tile(sel 1)` (über `Weapons.currentCached`) plus "Aktiv/Active" 15 px oben rechts. Hover: Modell 1,08-fach und dreht, sonst still (yaw 0,5).
- **Reset:** Kachel "Minecraft-Look" (`choose(slot, null)`), je Werkzeug.
- **Leer:** "Eigene Designs machst du im Launcher unter AI Studio." / "Make your own designs in the launcher under AI Studio." bei y 590. Suche leer: "Nichts gefunden" / "Nothing found".
- **Live:** Heute lädt das Design erst beim Verlassen der Liste (`Weapons.tick`, `Kit.picking`), mit Ressourcen-Neuladen. Das sichtbare Vorschaumodell stimmt sofort, die Hand nicht.
  - 6b: so lassen und unten bei y 800 zeigen, wenn etwas offen ist: "Wird geladen, sobald du die Seite verlässt" / "Loads when you leave this page". Dafür fehlt `Weapons.pending()` (liest `dirty`).
  - Besser, eigener Schritt: Modell-ID beim Auflösen des Item-Modells auf `onyx:d_<id>` umlenken. Diese Definitionen nutzt schon `Weapons.preview`, ein Neuladen entfiele [V, Einbaustelle prüfen].

## 2. Outfit (Bild 05)
**Untertitel:** "Zieh an deiner Figur, um sie zu drehen" / "Drag your figure to turn it".
**Umfang (gezählt in shop.json):** 818 Teile: Flügel 161, Kopf 104, Heiligenschein 90, Umhang 82, Aura 73, Begleiter 54, Sets 44, Gesicht 42, Hals 40, Rücken 40, Schuhe 35, Hände 31, Schultern 22.

### Ansicht A: Übersicht
**Links, Plätze** (x 298, B 380, Zeilen H 74, Abstand 10, y 184 bis 816, scrollt, 7,5 Zeilen sichtbar):
- Bild 72x57 links (`Outfit.picture`, sonst `Outfit.icon`), Name 18 px, darunter getragenes Teil 15 px oder "Nichts/Nothing", Schalter 44x26 rechts.
- **Reihenfolge:** Sets, Flügel, Umhang, Kopf, Heiligenschein, Gesicht, Hals, Rücken, Schultern, Hände, Schuhe, Begleiter, Aura. Danach "Waffe am Rücken/Weapon on back" und "3D-Skin/3D skin".
- **Klick auf Zeile:** Ansicht B. Die beiden letzten öffnen ihre Einstellungsleiste.
- **Schalter eines Platzes:** aus = `Outfit.wear(slot, null)`; an = letztes Teil. **Logik fehlt:** `Outfit.last` (EnumMap, nur im Speicher). Ohne letztes Teil öffnet er Ansicht B. "Sets" bekommt einen Pfeil statt Schalter, weil Aus alles ablegen würde.
- **Schalter der letzten zwei:** `isOn/set` mit "back" und "skin" (ingame.json). Nicht eingerichtet: gesperrt, Text "Im Launcher einrichten" / "Set up in the launcher".
- **Slot-Name SET** überall "Sets" (`Wear.Slot`), sonst steht "Outfits" im "Outfit".

**Mitte, Figur** (x 694 bis 1236, y 184 bis 750): Ziehen dreht 0,5 Grad je Pixel (wie `spin`), Doppelklick stellt die Drehung zurück.
- Darunter y 766, H 50, je 200 breit bei x 755 und 975: "Zufall/Surprise me" (`Outfit.random`), "Alles ablegen/Take all off" (`Outfit.clear`).
- **In der Welt:** echter Spieler mit Rüstung. `ObiActor` zeigt keine Rüstung, `InventoryScreen.drawEntity` dreht nur mit dem Mausblick. **Baustein fehlt:** `LiveFigure.draw(x, y, w, h, yaw)`, holt den Render-Zustand des Spielers, setzt nur dort die Körperdrehung und zeichnet mit `g.addEntity` (Muster `Kit.model`). Nie den Spieler selbst drehen.
- **Ohne Welt (Lobby):** `ObiActor.draw` wie heute.
- Elytra an: Hinweis 15 px "Mit Elytra sind Flügel und Umhang ausgeblendet" / "Wings and cape are hidden while you wear an elytra" (so in `Outfit.world`; Projekt 2 kann das ändern).

**Rechts, Rüstung** (x 1252, B 370):

| y | Element | Bereich, Schritt, Standard | Feld |
|---|---|---|---|
| 184, H 64 | "Rüstung/Armour" + Schalter | Standard an | `set(SelfView.ID, …)` |
| 264, 363, 462, 561 (je 87) | Helm/Helmet, Brustplatte/Chestplate, Hose/Leggings, Schuhe/Boots | 0 bis 100 %, 5 %, 100 %; unter 2 % "Unsichtbar/Hidden" | `SelfView.armor[0..3]` |
| 660, H 56 | "Auch bei anderen/Other players too" | aus | `SelfView.everyone` |
| 734 | "Nur du siehst das. Die Rüstung schützt weiter wie immer." / "Only you see this. Armour protects as always." (15 px, 2 Zeilen) | | |
| 766, H 50, je 177 | "Zurücksetzen/Reset", "Hand …/Hand …" | | siehe unten |

- Speichern beim Loslassen und Schließen (`SelfView.save`). Der Schalter wirkt auch auf die Hand, daher in der Leiste derselbe Zustand.
- Ist der Schalter aus: Regler halb sichtbar, Ziehen schaltet ein.
- **Logik fehlt:** `SelfView.resetArmor()`, denn `reset()` setzt auch die Handwerte zurück. "Hand …" öffnet die Leiste "Rüstung & Hand".

### Ansicht B: Teile eines Platzes
**Links** x 298 bis 1146 (848 breit):
1. y 184, H 50: "Zurück/Back" (120 breit), Platzname 22 px x 434, Zahl der Teile, Suche x 826, B 320.
2. y 246: 13 runde Platz-Knöpfe à 52, Abstand 14 (`Outfit.icon`), gewählt hell, Punkt bei belegt (`Outfit.has`). Hover zeigt den Namen anstelle des Platznamens. Wechsel ohne Umweg über Ansicht A.
3. y 314, H 48: "Alle/All", "Gehört dir/Yours" (`ObiShop.may`), "Zu kaufen/To buy". Rechts Sortierung, zusätzlich "Preis/Price" (`ObiShop.price`).
4. y 376 bis 816: 6 Spalten 128x136, Abstand 16, also 18 Teile sichtbar. Balken x 1156. Bild-auf/ab blättert 3 Reihen, Pos1/Ende springt.

- **Kachel:** Bild 108x86 (`Outfit.picture`), Name 15 px mit `fit`, voller Name beim Darüberfahren in Zeile 1. Erste Kachel "Nichts/Nothing" (`wear(slot, null)`), bei Sets heißt sie "Alles ablegen".
- **Klick:** `Outfit.wear(slot, w)`, Klick auf Getragenes zieht aus. Gesperrt: Preis-Marke oben rechts, Klick probiert nur an (`Outfit.trying`).
- **Tempo:** Es entsteht höchstens ein Bild je 12 ms und 140 bleiben gespeichert. Darum nur für sichtbare Zeilen anfordern, beim schnellen Scrollen nicht. Bis dahin Platz-Symbol 40 % sichtbar.
- **Suche geht durch alle 13 Plätze** (wie `ObiWardrobe`), auch aus Ansicht A. Unter dem Namen steht dann der Platz.

**Rechts** x 1186, B 436: Figur y 184 bis 670, dreht bei Rücken, Flügeln und Umhang auf 157 Grad, sonst -20 (`ObiWardrobe.back`). Rüstungsregler sind hier ausgeblendet.
- **Normal:** Zufall und Alles ablegen bei y 766.
- **Anprobe:** Name y 690, `ObiShop.line` y 718 (Preis und Guthaben, 15 px), Knöpfe y 766: "Zurück" (`stopTrying`), `ObiShop.verb` (`ObiShop.press`). "Kaufen" fragt 5 s lang nach ("Ja, kaufen"), während der Anfrage "…". Preis und Rückfrage bleiben, wie sie sind.
- **Zu wenig oder nicht verbunden:** Meldung wie heute "Credits gibt es im Markt in der Lobby" / "Find credits in the lobby's market". Kein Kauf mit Geld in diesem Menü.
- Seitenwechsel und Schließen rufen `Outfit.stopTrying()`.

**Live:** Getragenes erscheint sofort an der Weltfigur, im Inventar und bei anderen OBI-Spielern. Anprobiertes zeigt heute nur `Outfit.figure`, nicht `Outfit.world`. **Logik fehlt:** `world()` und `cape()` müssen für den eigenen Spieler `trying` mitnehmen, auch am `may`-Filter vorbei. `look()` bleibt unverändert, so sehen andere nur Gekauftes.

## 3. Mods (Bild 06)
**Untertitel:** "Änderungen gelten ab dem nächsten Start" / "Changes apply from the next start". Bei Änderungen: "3 geändert, gilt ab dem nächsten Start" (`ProfileMods.changes()`).

- **Zeile y 184, H 48:** Pillen "Alle/All", "An/On", "Aus/Off", "Geändert/Changed" mit Zahl. Rechts Sortierung und Suche (B 280).
- **Reset:** Knopf "Änderungen verwerfen/Discard changes" in derselben Zeile, nur bei Änderungen. **Logik fehlt:** `ProfileMods.discard()` (`next` leeren, speichern).
- **Kacheln ab y 248:** 2 Spalten 654x130, Abstand 16, 4 Reihen (wie Bild). Bild 72 (`ProfileMods.picture`, sonst Würfel), Name 19 px y+52, Status 15 px y+80, Schalter x+582, y+52. Aus: Bild 45 % sichtbar.
- **Schalter:** `ObiShop.say(ProfileMods.set(m, !ProfileMods.on(m)))`. Die Meldung sagt auch, wenn ein anderer Mod ihn braucht oder welche mit angehen.
- **Status:** "Läuft/Running", "Aus/Off", "Ab nächstem Start an/On from next start", "Läuft noch, ab nächstem Start aus/Still running, off next start", "An, aber nicht geladen/On, but not loaded" (`changed`, `running`, `on`).
- **Klick auf Kachel:** Leiste 1270/190/580x700 (an `WM-650`). Oben Zurück und Schalter, dann Bild 128, Name, Version und Autor, Beschreibung (höchstens 5 Zeilen, sonst "Dieser Mod hat keine Beschreibung."), "Wird gebraucht von/Needed by" (`users`), Knopf "Einstellungen dieses Mods/This mod's settings" (`ProfileMods.settings(m, this)`; bei null Meldung "… hat keine eigenen Einstellungen").
  - Knopf nur bei `running()` und `settingsKnown()`. Ohne Mod Menu stattdessen: "Dafür brauchst du den Mod „Mod Menu“" / "You need the mod “Mod Menu” for this".
- **Zustände:** "Deine Mods werden gelesen/Reading your mods" (`!ready()`), keine Mods und "Nichts gefunden" wie heute. OBI selbst steht absichtlich nicht in der Liste.
- **Live:** nichts, das Spiel kann Mods nicht im Lauf wechseln. Kein Neustart-Knopf, dafür fehlt die Logik.

## 4. Eine Logik für Hauptmenü und Spielmenü

| Sache | Einzige Logik | Einziger Speicherort |
|---|---|---|
| Designs | `Weapons` | library/designs.json ("current") und die Item-Dateien im Paket OBI-Designs; choice.json nur Rückmeldung an den Launcher |
| Outfit | `Outfit`, `Wardrobe` | wardrobe.json |
| Kauf | `ObiShop` | Server; shop.json hält nur die Verbindung |
| Rüstung, Hand | `SelfView` | selfview.json |
| Mods | `ProfileMods` | mods-next.json |

- **Regel:** Seiten halten nur Ansicht (Scroll, Suche, Filter). Sie schreiben nie selbst Dateien und kopieren keine Werte, sondern fragen jedes Bild die Logikklasse.
- **Jetzt:** Lobby-Leisten (`Kit.picker`, `ObiWardrobe.build`) bleiben und rufen schon dieselben Methoden auf. Neu gemeinsam: gewähltes Werkzeug als `Weapons.slot` statt `Kit.slot` und `ObiMenu.slot`; der Platz liegt schon in `ObiWardrobe.slot`. Beide nur im Speicher.
- **Nach jeder Wahl** `Kit.refresh()` rufen (leert auch `Weapons.forget()`), damit die Lobby-Vorschau stimmt.
- **Projekt 7:** Lobby und Pause öffnen `ObiMenu.page(this, DESIGNS | OUTFIT | MODS)`. Schließen führt zu `parent` zurück. Danach entfallen `Kit.picker` und `ObiWardrobe.build`. Ohne Welt: Glas über dem Titelbild, `ObiActor`, Handregler mit Hinweis "In einer Welt siehst du dich hier".

## 5. Fenstergrößen
- **1280x720:** U = 0,667, gleiche Aufteilung. 15 px werden 10 echte Pixel, daher Namen mindestens 17 px, nur Outfit-Kacheln und Nebentexte 15.
- **Breit (21:9):** Fläche bleibt 1400 und mittig, keine Extraspalten. Mod-Leiste rechts an `WM-650`.
- **Schmal oder hoch:** `Kit.fit` garantiert mindestens 1920x1080, nichts bricht um.

## 6. Klassen
**Neu:** `DesignsPage`, `OutfitPage`, `ModsPage`, `ModPanel`, `LiveFigure`. **Kleine Ergänzungen:** `Weapons` (pending, slot), `Outfit` (last, Anprobe in der Welt), `SelfView` (resetArmor), `ProfileMods` (discard), `GlassUi`, `Wear.Slot`. Testeinstiege `testPage/testSlot/testMod` behalten; Spieltests für Anprobe in der Welt, Kauf-Rückfrage und Scrollen durch 161 Flügel ergänzen.

## 7. Offene Fragen mit Vorschlag
1. **Doppelte Flügel, Umhang, Krone:** Es gibt Launcher-Funktionen und Outfit-Teile. Ein Outfit-Teil verdeckt Launcher-Flügel und -Krone schon (`AccessoryFeature`). Vorschlag: Outfit-Seite schaltet nur Outfit-Teile, Launcher-Fassungen bleiben unter "Funktionen". Ist der Platz leer und die Launcher-Fassung an, steht in der Zeile "Aus dem Launcher/From the launcher".
2. **Design sofort in der Hand** (Abschnitt 1): in 6b oder später? Vorschlag: früh in 6b prüfen, weil "sofort sichtbar" der wichtigste Punkt des Auftrags ist.
3. **Letztes Teil nach Neustart merken?** Vorschlag: nein, sonst entsteht ein zweiter Speicherort.
4. **"Alles ablegen" und "Zufall" löschen das Outfit ohne Rückfrage.** Vorschlag: Meldung mit "Rückgängig/Undo" (5 s, aus dem Speicher; Logik fehlt).
