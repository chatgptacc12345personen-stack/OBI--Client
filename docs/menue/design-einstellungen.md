# Design: Einstellungsleisten Rüstung & Hand, Item-Größe, Zoom, Item-Schutz

**Stand:** `ItemScale`, `Zoom`, `ItemGuard`, `LiveView` und `Features` gibt es in den Worktrees noch nicht. In `ruestung` ist `SelfView` noch unverändert. Mit (neu) markierte Felder sind Namensvorschläge. [B] = im Code oder per javap gesehen, [V] = Vermutung. Nichts wurde gebaut oder im Spiel geprüft.

## 1. Gemeinsamer Rahmen (Klasse `SettingsPanel`)
Kit-Pixel, `rel` = Abstand zur Oberkante der Leiste.
- **Fläche:** `LiquidGlass.pane`, x = `WM-650`, w 580, r 56, y = `(HM-h)/2`. Normal h 700 (y 190), lang h 920 (y 80). Frei bleibt links `F = WM-650`, Mitte `F/2` (635 bei 16:9).
- **Inhalt:** x0 = x+34, Breite 512.
- **Kopf rel 33, h 50:** links `button` "Zurück / Back", rechts bündig `switchButton` "An / On" oder "Aus / Off".
- **Bild:** 104 breit, Mitte x0+52, rel 148. Rechts ab x0+140: Name 25 px (Display) rel 132, Satz 16 px rel 162, höchstens 2 Zeilen zu 372 px.
- **Inhalt ab rel 248**, Fuß-Knöpfe rel 837 (lang) oder 617 (normal), h 50.
- **Aus:** Inhalt mit a 0,5, bleibt bedienbar und speichert. Live-Ansicht zeigt dann den Minecraft-Zustand.
- **Hover:** Werte aus GlassUi. **Speichern:** beim Loslassen und in `removed()`. Esc, X und Menü-Taste schließen, Zurück geht zur Herkunftsseite.
- **Fehlt in GlassUi:**
  1. `row(x,y,w,h,Name,Wert)`: Zeile h 68, r 30, Name links 18 px, rechts Schalter oder Text.
  2. `switchCell`: Feld 58x87 mit `toggle` 44x26 mittig.
  3. Bild `reset` für `round`: unter den Icons gibt es keins.
  4. Umbruch für zweizeilige Sätze und ein Scrollbereich mit weicher Kante.
- **Fenster:** 1280x720 hat U = 0,667 und dieselben Kit-Maße; 16 px Text sind dort nur etwa 11 echte Pixel, also nichts kleiner setzen. Breit: Leiste bleibt rechts, `F` wächst. Hoch (4:3): Leiste mittig.

## 2. Rüstung & Hand (lang)
**Kachel:** "Rüstung & Hand / Armour & hand", Gruppe Spieler, Bild: getragene, sonst Diamant-Brustplatte. Schalter `ObiMenu.set(SelfView.ID)`.
**Satz:** "Blende deine Rüstung aus. Nur du siehst das. / Hide your armour. Only you see it."
**Reiter rel 206:** zwei `pill` "Rüstung / Armour" und "Hand / Hand". Inhalt ab rel 270.

| rel | Rüstung | Feld | Bereich, Schritt, Standard |
|---|---|---|---|
| 270, 369, 468, 567 | `slider` w 444 + `switchCell` bei x0+454: Helm/Helmet, Brustplatte/Chestplate, Hose/Leggings, Schuhe/Boots | `SelfView.armor[0..3]`; Schalter `shown[0..3]` (neu) | 0 bis 100 %, 5 %, 100 %; an |
| 666 | `row` "Elytra / Elytra" | `elytra` (neu) | an |
| 744 | `row` "Auch bei anderen / Other players too" | `everyone` | aus |
| 837 | `button` je 250: "Zum ganzen Outfit / Full outfit", "Zurücksetzen / Reset" | Seite Outfit; `reset()` | |

- **Regel:** wirksam ist `shown[i] ? armor[i] : 0`. Der Schalter merkt sich den Reglerwert. Ziehen über 0 schaltet das Teil wieder an. Wert bei aus oder unter 2 %: "Unsichtbar / Hidden".
- `reset()` setzt heute auch Hand und `everyone` zurück [B]. Vorschlag: je Reiter nur dessen Werte, dafür `resetArmor()` und `resetHand()`.
- Elytra braucht einen neuen Mixin an `ElytraFeatureRenderer`, Köpfe und Kürbisse einen an `HeadFeatureRenderer`. Die Elytra hat nur an/aus. Neue Felder in `selfview.json`, fehlend = sichtbar.
- Versteckte Elytra: OBI-Flügel und Umhang bleiben weg (`Outfit`, Abfrage auf `Items.ELYTRA`), wie im Plan entschieden.

**Reiter Hand**, vier `slider` w 512 an denselben Stellen, Feld `SelfView.hand[0..3]`, Schritt 1 %, rastet bei Normal ein (Logik aus `SelfPage.drag`):
- "Hand und Arm / Hand and arm" 40 bis 160 %, Standard 100 %
- "Abstand / Distance" -30 bis 70, "Seite / Sideways" -40 bis 40, "Höhe / Height" -40 bis 40, Standard Normal. Worte wie in `SelfPage.value`.
- rel 666 `row` "Nur das Item ändern / Change only the item", Wert "Item-Größe / Item size", öffnet diese Leiste.

**Live:** Reiter Rüstung zeigt den eigenen Spieler von vorn, Reiter Hand die First Person (Abschnitt 6).

## 3. Item-Größe (normal)
**Kachel:** "Item-Größe / Item size", Gruppe Optik, Bild: drei gleiche Blöcke in drei Größen. Hauptschalter `ItemScale.on` (neu), Standard aus.
**Satz:** "Mach Items kleiner oder größer. Nur für dich. / Make items smaller or bigger. Only for you."

| rel | Text | Felder (neu) |
|---|---|---|
| 248 | In der Hand / In your hand | `ItemScale.hand`, `handOn` |
| 356 | Auf dem Boden / On the ground | `ground`, `groundOn` |
| 464 | Im Inventar / In the inventory | `inventory`, `inventoryOn` |
| 617 | `button` 512: Alles auf 100 % / All to 100 % | `reset()` |

- **Zeile:** `slider` w 384, `switchCell` bei x0+394, `round` 50 (Reset) bei x0+462. Reset nur sichtbar, wenn der Wert nicht 100 % ist.
- 25 bis 200 %, Schritt 5 %, Standard 100 % (Knopf bei 0,43). Einzelschalter Standard an, der Hauptschalter entscheidet. Datei `itemscale.json`.

**Live (First Person):**
- **Hand:** das echte gehaltene Item in der Welt. Bei leerer Hand nur in der Ansicht ein Beispiel-Schwert, dazu "Beispiel, deine Hand ist leer / Example, your hand is empty".
- **Boden:** ein Item mit `Kit.model` (eigene `number`) bei x `0,22*F`, y `0,60*HM`, 120 px bei 100 %, mit `LiquidGlass.glow` als Schatten. Die Vorschau multipliziert selbst mit `ItemScale.ground`, weil OBI-Menüs vom Boden-Regler ausgenommen sind.
- **Inventar:** Glasleiste x 100, y `HM-162`, w 545, h 105, r 36, sechs Felder 78x78, Abstand 10. Inhalt: Kopien der ersten belegten Hotbar-Items, mit Beispielen aufgefüllt. Item bei 100 % 69 px, erst alle Items, dann alle Zahlen. Greift der Inventar-Mixin schon in `DrawContext.drawItem`, hier nicht noch einmal multiplizieren.

## 4. Zoom (lang)
**Kachel:** "Zoom / Zoom", Gruppe Optik, Bild Fernrohr. Schalter `Zoom.on` (neu), Standard an.
**Satz:** "Taste halten und heranholen. / Hold the key to look closer."

| rel | Element | Feld (neu) | Bereich, Standard |
|---|---|---|---|
| 248 | `slider` Zoom-Stärke / Zoom strength | `strength` | 2- bis 10-fach, Schritt 0,5, Standard 4-fach ("4-fach / 4x") |
| 349 | `row` Weicher Übergang / Smooth zoom | `smooth` | an |
| 431 | `row` Stufe mit dem Mausrad / Change with mouse wheel | `wheel` | an |
| 513 | `slider` Mausempfindlichkeit / Mouse sensitivity | `sensitivity` | 10 bis 100 %, Schritt 5 %, Standard: siehe Frage 3 |
| 614 | `row` Taste / Key, Wert = Belegung + "Ändern / Change" | `Zoom.key` (`KeyBinding`) | C |
| 696 | nur bei Hinweis: Tile h 100 | | |
| 837 | `button` Zurücksetzen / Reset | `reset()`, ohne Taste | |

- **Taste:** Anzeige `getBoundKeyLocalizedText()`, unbelegt "Keine / None". Klick öffnet `KeybindsScreen(dieses Menü, options)` [B: Konstruktor vorhanden], danach zurück in diese Leiste. Gruppe über `KeyBinding.Category.create(Identifier)` [B], Name "OBI Client" in den Sprachdateien. Die Menü-Taste steht in derselben Gruppe. Kein eigenes Speichern der Taste.
- **Hinweis Zoomify** (`FabricLoader.isModLoaded("zoomify")`): "Zoomify ist installiert. Der OBI-Zoom ruht, damit es nicht doppelt zoomt. / Zoomify is installed. OBI zoom rests so it does not zoom twice." Regler gedimmt und ohne Wirkung, Kopfschalter zeigt Aus, `Zoom.on` bleibt unverändert, Kachel sagt "Ruht / Resting".
- **Hinweis Taste doppelt belegt:** "Diese Taste ist doppelt belegt. / This key is used twice."

**Live:** Die Welt zoomt beim Ziehen an der Stärke und bis 800 ms danach, mit oder ohne weichen Übergang. Halten der Zoom-Taste in der Leiste zoomt ebenfalls. Mausrad über dem freien Bereich ändert dabei nur die Vorschau-Stufe. Eigenes Fadenkreuz in der Bildschirmmitte (`WM/2`), weil dorthin gezoomt wird. Die Empfindlichkeit ist im Menü nicht sichtbar; Satz unter dem Regler weglassen, nichts vortäuschen.
**Technik:** eigener Weg `Zoom.preview(stufe)` am `getFov`-Mixin, denn der normale Zoom endet bei offenem Fenster. Nie `options.fov` ändern.

## 5. Item-Schutz (lang)
**Kachel:** "Item-Schutz / Item guard", Gruppe Spieler, Bild Schild-Item. Schalter `ItemGuard.on` (neu), Standard aus.
**Satz:** "Diese Items kannst du nicht aus Versehen droppen. / You can't drop these items by accident."
- **rel 214:** `search` w 512, "Item suchen / Search item", Lostippen genügt, sucht in Name und Id.
- **rel 274:** `pill` "Alle / All", "Geschützt (n) / Protected (n)"; rechts `button` h 48 "Zurücksetzen / Reset" (nur Elytra), fragt bei mehr als einem Eintrag nach: "Wirklich? / Sure?".
- **rel 336 bis 887:** Raster, 3 Spalten, Kachel 163x162, Abstand 11,5, r 30, scrollt. Item 64 px (`drawItem`), Name 15 px, darunter "Geschützt / Protected" oder "Droppbar / Can be dropped". Geschützt: `sel` 1 und Schloss (`Kit.lockBadge`) oben rechts.
- **Daten:** `ItemGuard.items` (Ids) in `itemguard.json`, Klick ruft `toggle(id)` und speichert. Dieselbe Liste nutzt "Droppen sperren" auf der Seite Items.
- **Reihenfolge:** geschützt, dann eigenes Inventar, dann Registry. Nur beim Öffnen und Filterwechsel sortieren, damit nichts unter der Maus springt. Nur sichtbare Zeilen zeichnen.
- **Leer:** "Nichts gefunden / Nothing found"; "Noch nichts geschützt / Nothing protected yet". Unbekannte Ids stehen unter "Geschützt" mit ihrer Id und bleiben gespeichert.

**Live:** Nachbau des eigenen Inventars, Glasfläche mittig um `F/2`, etwa 909x383, 9x4 Felder 78 px plus links eine Spalte mit vier Rüstungsplätzen, darüber der Nebenhand-Platz. Geschützte Items tragen Schloss und lila Ring (`LiquidGlass.VIOLET`), bei "Aus" ohne Markierung. Klick auf ein Feld schützt oder löst dieses Item in der Liste, das Inventar bleibt unberührt.

## 6. Live-Ansicht ohne Eingriff (`LiveView`, neu)
- **Grundsatz:** keine Pakete, keine Entity in der Welt, kein Schreiben in `PlayerInventory`. Items werden nur gelesen und mit `stack.copy()` gezeichnet. Klicks im freien Bereich erreichen das Spiel nicht.
- **HUD ausblenden:** im `InGameHud`-Rendern abbrechen. Nicht `options.hudHidden` setzen: `renderHand` fragt das Feld ab [B], die Hand verschwände wohl mit [V].
- **Rüstung:** Perspektive merken, `THIRD_PERSON_FRONT`, Kamera am TAIL von `Camera.update` seitlich schieben, bis die Figur bei `F/2` steht. Ziehen mit der Maus kreist die Kamera, der Spieler-Yaw bleibt. Unter 2 Blöcken Platz: `InventoryScreen.drawEntity`.
- **Fehlende Teile:** Nur im Render-Zustand des eigenen Spielers `equippedHeadStack`, `ChestStack`, `LegsStack`, `FeetStack` [B: Felder vorhanden] mit Diamantteilen füllen, solange der Reiter offen ist. Hinweis unten links: "Beispielteile, du trägst sie nicht / Example pieces, you are not wearing them". Beim Schalten der Elytra dort 2 s lang eine Elytra zeigen.
- **Hand und Item-Größe:** `FIRST_PERSON`. Das Beispiel-Item nur als Argument in `HeldItemRendererMixin` tauschen. Hand etwa 0,3 Blöcke nach links; `SelfView.place` bricht bei Normalwerten vorher ab [B], dort beachten.
- **Zurückstellen:** eine Methode `LiveView.end()`, gerufen bei Zurück, `removed()`, Tod und Weltwechsel, dazu die Tick-Prüfung "kein ObiMenu offen". Perspektive nur zurücksetzen, wenn sie noch unser Wert ist. Nach dem `KeybindsScreen` neu starten.
- **Ohne Welt (Lobby):** Rüstung, Hand und Zoom zeigen "In einer Welt siehst du es hier / In a world you see it here". Boden- und Inventar-Vorschau laufen mit Beispielen, Item-Schutz zeigt nur die Liste.

**Betroffen:** neu `SettingsPanel`, `LiveView`, `SelfSettings`, `ScaleSettings`, `ZoomSettings`, `GuardSettings`; geändert `SelfView`, `GlassUi`, `Features`, `HeldItemRendererMixin`, `InGameHudMixin`, Kamera-Mixin, Mixin-Listen. `SelfPage` entfällt danach. Neue Funktionen brauchen eigene Schalter, denn die `off`-Liste macht alles von selbst an.

## Offene Fragen mit Vorschlag
1. Beispielteile, wenn keine Rüstung getragen wird? Vorschlag: ja, mit Hinweis.
2. Schloss auch im echten Inventar? Steht nicht im Plan, Logik fehlt. Vorschlag: erst nur im Menü.
3. Empfindlichkeit: Das Bild zeigt den Schalter "Maus langsamer beim Zoomen", der Auftrag nennt Empfindlichkeit. Vorschlag: nur der Regler, Standard 40 %, 100 % = normale Maus.
4. Zoom-Leiste ist auf dem Bild normal hoch, mit Empfindlichkeit und Taste passt das nicht. Vorschlag: lang.

