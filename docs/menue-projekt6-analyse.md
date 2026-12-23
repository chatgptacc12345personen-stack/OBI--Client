# Projekt 6a: Analyse (1.21.11)

Stand 22.12.2026, vor dem Zusammenführen mit dem Credits-Branch. Zeilennummern können gewandert sein. [B] = belegt (Code oder javap), [V] = Vermutung. Mod-Pfade relativ zu `mods/onyx-cosmetics/src/main/java/de/onyx/cosmetics/`, Launcher relativ zu `apps/launcher/src/`.

## Teil A: Unterschiede, Vorschlag für Projekt 7

| # | Thema | Heute | Vorschlag |
|---|---|---|---|
| 1 | "Loadout", Hauptmenü | ObiHome:425; Kit:529 ("Loadout ändern"/"Change loadout"), Kit:575 ("DEIN/YOUR LOADOUT") | "Designs", "Designs ändern", "DEINE DESIGNS" |
| 2 | "Loadout", Pause und Ladebild | ObiPause:185; ObiSplash:343 (de+en) | "Designs" |
| 3 | "Garderobe"/"Wardrobe" | ObiHome:426, ObiPause:188, ObiWardrobe:118 | "Outfit" |
| 4 | Dasselbe im alten Menü | ObiMenu:178, 620, 652 | fällt in 6a/6b weg; Text zu "OBI-Spieler" (178) gleich neu |
| 5 | Website | apps/website/site/index.html:117-118, updates.html:72 (Garderobe), updates.html:80 und cosmetics.html:38 (en: loadout, wardrobe) | mit Projekt 7 umbenennen |
| 6 | **"Designs" ist doppelt belegt** | Launcher-Seite "Designs" (prototype/App.jsx:132) enthält Farbschema und Oberfläche, Lobby hat "DESIGN · HINTERGRUND" (ObiHome:537); im Spiel sind es Waffen-Designs | Launcher-Seite "Aussehen", Lobby-Karte "Hintergrund". **Nutzer fragen** |
| 7 | "Outfits" im Outfit | Slot SET heißt "Outfits" (wear/Wear:16) | "Sets" |
| 8 | Waffen | Launcher "Waffen" (prototype/Studio.jsx:17), Spiel "Designs" | im Launcher "Waffen-Designs" |
| 9 | Messer/Schwert | Kit:422 "Messer", Weapons:30 "Messer & Schwerter" | überall `Weapons.slotName` |
| 10 | Umrandung | ObiMenu:49 "Blockumrandung", Auftrag "Umrandung", Launcher unter "Fadenkreuz" | "Umrandung" |
| 11 | Mods | "OBI-Mods", "Deine Mods", "Mods" (ObiMenu:620); Knopf "Mods" in Lobby/Pause öffnet die Funktionen (ObiHome:432, ObiPause:187, 211) | "Funktionen" und "Mods", Knöpfe entsprechend trennen |
| 12 | Verweis "AI Studio, Effekte" | ObiMenu:175-180; die Studio-Bereiche sind Waffen, Items, Himmel, Skin, Umhang, Fadenkreuz, Grafik (Studio.jsx:16-24), "Effekte" sehe ich dort nicht | Ziel prüfen, Text ändern |
| 13 | Akzent | `Ui.accent()` = Launcher-Farbe aus style.json, sonst actor.json, sonst 8B5CF6 (Ui:44-52). Eine Farbe je Welt gibt es nur im Launcher (prototype/scenes.js:8-13) | neue Konstante `OBI_VIOLET = 8B5CF6` für Glas und Schalter; `Ui.accent()` nur für kleine Lobby-Akzente |
| 14 | Oberflächen-Stile | sechs Stile verändern Flächen und Ecken (Kit:37, 55-64, 187-226); "block" macht Ecken eckig | neues Glas ignoriert den Stil. Was wird aus der Launcher-Auswahl? **Nutzer fragen** |
| 15 | Glas-Varianten im Mod | `Glass.panel` (keinen Aufruf gefunden), `Kit.panel` (Titelbild unscharf oder dunkel), `Kit.field` | ein Baustein `LiquidGlass`; `Glass` behält Himmelbild und Linien |
| 16 | Glas im Launcher | backdrop-filter mit 6, 8, 10, 14, 16, 20, 22, 26 px (theme/onyx.css, styles.css, window.css) | gemeinsame CSS-Werte mit demselben Lila-Verlauf und Lichtrand, ohne Brechung |
| 17 | Bilder | Mod: einfarbige PNG-Symbole; Launcher: Lucide-Symbole | Kachelbilder aus Projekt 6 exportieren und überall nutzen |
| 18 | Gleiches Bild für zwei Funktionen | "user" für 3D-Skin und OBI-Spieler (ObiMenu:57-58), "backpack" für Waffe am Rücken und Items (53, 620) | je Funktion ein eigenes Bild |
| 19 | Schalter | 74x38 (ObiMenu:915), 58x30 (SelfPage:125), 54x30 (ObiPause:339), Punkt auf der Karte (ObiMenu:853); Launcher 40x24 und 34x20 (onyx.css:1071, window.css:579) | ein `GlassUi.toggle`, im Launcher eine Klasse |
| 20 | Regler | nur in SelfPage:83-104 selbst gezeichnet, Launcher Browser-Regler (onyx.css:1029) | Baustein `GlassUi.slider`, CSS angleichen |
| 21 | Knöpfe | GlassButton (alte Pille), Tap, Zonen in ObiMenu | GlassButton nur noch für die Vanilla-Bildschirme, sonst gemeinsamer Glasknopf |
| 22 | Suche und Schließen | ObiMenu: lostippen, X 46 px (659); Garderobe: Eingabefeld (ObiWardrobe:56); `Kit.closeTap` 36 px | ein Suchfeld, das auch Lostippen annimmt; ein X |
| 23 | Doppelte Wege | Designs: Kit.picker und ObiMenu Seite 2; Garderobe: ObiWardrobe und Seite 3; Himmel: ObiHome:670 ff. und Seite 1 | Logik ist schon gemeinsam (Weapons, Outfit, pickSky), nur Oberfläche doppelt: Seiten des neuen Menüs einbetten |
| 24 | Speicherung | Waffe: library/designs.json plus choice.json; Items: items.json plus choice.json; Outfit: nur wardrobe.json. choice.json ist Rückmeldung an den Launcher, kein zweiter Stand | so lassen |
| 25 | **Himmel überschreibt den Launcher-Stand** | `ObiHome.pickSky` schreibt oder **löscht** sky.json (ObiHome:314-317) | verletzt die neue Regel; in 6b auf eigene Datei umstellen, auch für die Lobby |

## Teil B

### 1. Altes Menü [B]
- **Bleibt als Logik:** FEATURES (46-61), off/setUp/isOn/set (75-144), about (166). Diese Statics rufen auch Kit:551-567, ObiHome:321, ObiPeers:76, OnyxCosmetics:42, SelfView und Visuals:159 auf. In eine Klasse `Features` ziehen, `ingame.json` unverändert.
- `off()` vergisst Schalter, wenn der Launcher neue Visuals liefert, außer sky, peers, selfview (83). Neue Funktionen (Zoom usw.) müssen in diese Ausnahme.
- **Wird ersetzt:** Fenster 1560x904, Seitenleiste (605), Kopf (655), Tabs (730), Karten (790-866), Detailseite (892).
- **Weiter erreichbar halten:** Optionen (629), Mod-Liste (630, nur wenn vorhanden), Einstellungen fremder Mods (965), Outfit-Zufall/Ablegen/Anprobieren (566), Sortierung.
- **Geöffnet von:** Tick (MinecraftClientMixin:27 → ObiMenu:151), Pause-Knopf (GameMenuScreenMixin:36), Lobby (ObiHome:432, 554), OBI-Pause (185, 187, 188, 211). Aus der Lobby gibt es **keine Welt**: dort muss das Glas das Titelbild oder den Rückfall zeigen.
- **Fehlt:** Rechte Umschalttaste schließt heute nicht (tick öffnet nur bei `currentScreen == null`). In `keyPressed` ergänzen; `keyWasDown` verhindert sofortiges Wiederöffnen.
- **Kit:** `U = min(w/1920, h/1080)`, `WM/HM = Fenster/U`, also mindestens 1920x1080 (Kit:66-72). Maße deshalb verankern: große Fläche `(WM-1400)/2`, Leiste `(WM-912)/2`, Einstellungen `WM-650`. Feste x-Werte wären auf breiten Bildschirmen falsch.
- `Weapons.tick` prüft `sc instanceof ObiMenu` (Weapons, tick): bei neuem Klassennamen anpassen. Am einfachsten heißt der neue Bildschirm weiter `ObiMenu`.
- Kein Schalter für reduzierte Bewegung im Mod gefunden.

### 2. Glas
**Heute [B]:** `Glass` malt Streifen mit Titelbild. `Soft` hängt je Form ein Quad mit eigener Pipeline in den GuiRenderState (Soft:34-51, 89-101); `soft.fsh` rechnet nur Rundung, Ring und Schein, ohne Bild. GuiRendererMixin gibt nur jedem Modell und jeder Partyfigur einen eigenen Renderer. `renderBackground` nutzt den Vanilla-Blur (ObiMenu:450).

**Reihenfolge in 1.21.11 [B, javap]:** `GameRenderer.render` → `renderWorld` (Welt, dann Tiefe löschen, dann **Hand** und Overlays) → Entity-Umrisse und Post-Effekte → HUD und Screen **sammeln** nur Zeichenbefehle → `GuiRenderer.render` zeichnet alles. Beim Start von `GuiRenderer.render` enthält der Haupt-Framebuffer also Welt und Hand, aber weder HUD noch Fadenkreuz noch Menü.

**Empfohlener Weg:**
1. Inject an HEAD von `GuiRenderer.render(GpuBufferSlice)` im vorhandenen GuiRendererMixin, nur wenn in diesem Bild Glas angefordert wurde (Merker). Menü zu heißt: ein Boolean-Vergleich.
2. Haupt-Framebuffer in eine eigene Textur mit halber Kantenlänge zeichnen (lineares Filtern), dann zwei kleine Blur-Durchgänge (waagrecht, senkrecht, je etwa 5 Abfragen). Bausteine: `SimpleFramebuffer`, `CommandEncoder.createRenderPass`, Vanilla `core/screenquad.vsh`, als Muster `Framebuffer.drawBlit`. `copyTextureToTexture` hat nur ein Breite/Höhe-Paar, kann also nicht verkleinern.
3. Glasflächen als Quad über `Soft.add` mit neuer Pipeline `glass` (soft.vsh weiterverwenden, neues glass.fsh) und `TextureSetup.of(view, sampler)`; `SamplerCache.get(LINEAR)` klemmt am Rand.
4. Die Zieltextur muss schon beim Sammeln existieren: beim Rendern des Screens anlegen, bei Fenstergröße neu, bei `removed()` freigeben.

**Shader:** Abstand zur Rundung `d` wie in `box()`. Bildposition aus `gl_FragCoord.xy / Bildschirmgröße`, das stimmt auch beim Öffnen-Zoom. Versatz entlang der Kantennormale, `(1 + d/60px)²` innerhalb der 60 px, drei Abfragen mit etwa 0,94/1,0/1,06 für R/G/B. Danach lila Verlauf (Eckfarben des Quads), Lichtrand nach Normalenrichtung, feine Linie bei 10 px, Alpha fest aus Form und Einblendung (nicht aus dem Bild). Schatten vorher mit `Soft.glow`. Kacheln nur `Kit.fill` + `Kit.ring`.
- Platz für Werte: `Normal` trägt drei Zahlen bis 127 (soft.vsh). Randbreite reicht bis 4K (120 px), darüber klemmen.

**Warum nicht anders:** Der Vanilla-Blur verwischt den ganzen Bildschirm samt HUD, folgt der Unschärfe-Option und geht nur einmal je Bild [letzteres V]; für Glas müsste man `renderBackground` ohnehin leer lassen. `renderWorld` TAIL (wie WorldShotMixin) läge vor Entity-Umrissen und Post-Effekten.

**Folge:** Das HUD erscheint hinter dem Glas nicht, die Fläche deckt es sauber ab. Die Hotbar sitzt am unteren Rand und ragt bei großer GUI-Größe in die Leiste (894 bis 1022). Vorschlag: HUD bei offenem Menü ausblenden, außer dem Fadenkreuz in dessen Einstellung.
**Kosten [V]:** etwa 1 bis 2 Bildschirmflächen an einfachen Abfragen, auf einer Grafikkarte wohl deutlich unter 1 ms. Messen nach dem Muster von FpsBenchmarkTest.

**26.x [B]:** Hauptquelle dort ist `mods/obi-26/src/26.1`, mit eigenen Fassungen von ObiMenu und Soft in 26.2, 26.3 und 26.4; ObiMenu existiert also viermal. 26.1.2: gleiches Prinzip, `GuiRenderer.render(GpuBufferSlice)` und `CommandEncoder` fast gleich. 26.4: neue Grafik-API `com.mojang.renderpearl`, `GuiRenderer.render()` ohne Parameter, RenderPass mit Layout, Pipelines über BindGroupLayouts (26.4 Soft:34-51). Der Kopierteil muss dort neu geschrieben werden, der Shader wohl kaum [V]. Neue Klassen möglichst versionsfrei halten, alles Grafische in eine Datei. 26.2/26.3 nicht per javap geprüft.

**Iris/Sodium:** [B] Iris 1.10.8 mischt sich in GameRenderer, GlCommandEncoder, RenderPass, RenderPipeline, RenderTarget und ShaderManager ein. Sodium 0.8.14 zeigt keine gui- oder GameRenderer-Mixins. [V] Zum Zeitpunkt des GUI ist das Shaderpaket fertig und das Bild liegt im Haupt-Framebuffer. Warnung aus dem eigenen Code: Der zweite Himmel-Durchgang machte mit Paket den HUD-Text kaputt (ShaderSky, Kommentar in `remember`). Also testen, `ShaderSkyTest` lädt schon Pakete.

### 3. Rückfall [B]
- `RenderSystem.getDevice().precompilePipeline(p).isValid()` meldet fehlende Quelle, Compile- und Link-Fehler ohne Absturz, nur mit Log.
- **Wichtig:** Zeichnet man trotzdem mit ungültiger Pipeline, wird sie im normalen Spiel übersprungen (**Fläche unsichtbar**), in der Entwicklungsumgebung wirft `setupRenderPass` "Pipeline contains invalid shader program". Darum vor dem ersten Zeichnen prüfen.
- `Soft.usable()` prüft nur, ob Dateien da sind, und merkt sich das für immer. Resource-Reload leert den Pipeline-Cache: Prüfung danach wiederholen.
- Kopierteil in try/catch; beim ersten Fehler `ok = false`, einmal loggen.
- **Zwei Stufen:** a) Glas ungültig → `Soft`-Verlauf in Lila mit Rand. b) auch `Soft` ungültig → `DrawContext.fill`. Ohne b wäre das Menü leer, denn alle Kit-Teile hängen an `Soft`.
- **Test:** Testweg `OBI_GLASS=broken` lässt die Pipeline auf eine absichtlich kaputte .fsh zeigen (nur im Gametest-Ressourcenordner), `OBI_GLASS=nocopy` wirft im Kopierteil. Dann Screenshot, Klicktest, Resource-Reload. So läuft der echte Fehlerweg, nicht nur ein Schalter.

### 4. "Rüstung & Hand" live
- `GameOptions.setPerspective` setzt nur ein Feld, ohne Paket [B]; in `GameOptions.accept` (Speichern) taucht es nicht auf [B]. Vanilla ruft nach dem Wechsel `onCameraEntitySet` und `scheduleTerrainUpdate` auf [B], das mitmachen.
- **Ablauf:** beim Öffnen Perspektive merken, `THIRD_PERSON_FRONT` setzen; zurücksetzen bei Zurück, `removed()`, Tod, Weltwechsel. Nur zurücksetzen, wenn sie noch unser Wert ist (F5).
- **Figur in den freien Bereich:** Mitte liegt bei etwa 33 % statt 50 %. Kamera an TAIL von `Camera.update` seitlich schieben (Muster StageCameraMixin; `moveBy` ist da). Bei 4 Blöcken Abstand, FOV 70 und 16:9 etwa 1,7 Blöcke, aus FOV, Seitenverhältnis und Abstand berechnen.
- **Drehen mit der Maus:** Kamera um den Spieler kreisen lassen. Nie Spieler-Yaw ändern, das ginge an den Server.
- **Enge Räume:** Kamera stößt an Wände. Unter etwa 2 Blöcken Platz stattdessen `InventoryScreen.drawEntity` groß links (läuft schon in SelfPage:55).
- **Handregler brauchen First Person:** beim Anfassen eines Handreglers auf `FIRST_PERSON` wechseln, bei Rüstungsreglern zurück. Die rechte Hand liegt sonst hinter der Glasfläche [V]: solange die Leiste offen ist, in `SelfView.place` zusätzlich etwa 0,3 Blöcke nach links. `place` bricht bei Normalwerten vorher ab (SelfView:97), dort beachten.
- **Inhalt:** vier Rüstungs- und vier Handregler, "auch bei anderen", Zurücksetzen, Hauptschalter. Acht Regler passen nicht ohne Weiteres in 920 px: scrollen oder zwei Reiter "Rüstung"/"Hand". Schalter je Teil und Elytra kommen mit Projekt 2.
- Speichern beim Loslassen und beim Schließen (heute `SelfPage.release`).

### 5. Klassen und Kachelbilder
`Features` (Liste, Schalter, Texte) · `LiquidGlass` (Kopie, Pipeline, Rückfall; auch für Lobby und Pause) · `GlassUi` (Kachel, Schalter, Regler, Knopf, Suche, X) · `ObiMenu` (Rahmen, Eingabe, Animation, gemerkte Seite) · `MenuDock` (Leiste, Blase) · `MenuPage` (Schnittstelle) · `FeaturesPage` · `SettingsPanel` und `SelfSettings` · `LiveView` (Perspektive, Kamera). In 6b `ItemsPage`, `SkyPage`, `DesignsPage`, `OutfitPage`, `ModsPage`. Bis dahin zeigen die fünf anderen Leistenplätze die alten Inhalte im neuen Rahmen, sonst fehlt etwas.

| Funktion | Bild |
|---|---|
| Himmel | kleines Bild des eigenen Himmels (`ObiMenu.sky`) |
| Fadenkreuz | das eigene (`Crosshair`), groß |
| Umrandung | Grasblock mit Rand in eigener Farbe |
| Schlag-Animation | Schwert des Spielers mit eigenem Design (`Weapons.preview`) |
| Inspizieren | Item in der Hand, langsam drehend nur beim Darüberfahren |
| Rüstung & Hand | getragene, sonst Diamant-Brustplatte |
| Waffe am Rücken | Bogen oder eigene Waffe |
| Umhang, Flügel, Krone | eigenes Teil (`Outfit.picture`), sonst Standardteil |
| 3D-Skin | eigener Kopf in 3D |
| OBI-Spieler | zwei Köpfe |
| Sprungkreise, Schrittspuren | **neues Bild nötig** (Spuren ersatzweise Lederstiefel) |
| Hauptmenü | Titelbild im Rahmen, sonst Gemälde-Item |
| Zoom / Item-Größe / Item-Schutz | Fernrohr / drei Blöcke / Schild-Item; Kacheln erst mit Projekt 3 bis 5 zeigen |

Leiste: Grasblock, Totem, Himmelbild, eigenes Schwert, eigener Kopf, ein Mod-Bild.
`Kit.model` braucht je Modell eine eigene `number` (Kit:604), sonst teilen sich Kacheln einen Renderer. Etwa 20 Modelle je Bild kosten FPS [V]; nur beim Darüberfahren drehen, sonst möglichst zwischenspeichern.

## Risiken
1. **Zusammenführen:** Hauptordner und Worktree unterscheiden sich in vielen Mod-Dateien (u. a. ItemDesigns, Outfit, ShaderSky). Erst den gemeinsamen Stand, dann ObiMenu zerlegen.
2. **Premium-Reste** in ObiMenu:570, 774 und `ItemDesigns.allowed()` nicht ins neue Menü übernehmen, auf Credits-Branch abstimmen.
3. **Tests:** IngameMenuTest, PartyTest und SelfViewTest nutzen `testPage/testDetail/testItem/testMod`; Einstiege behalten.
4. **Himmel-Regel** wird heute verletzt (Zeile 25). In 6a nicht verschlimmern, in 6b beheben.
5. Lesbarkeit auf Schnee: Tönung 0,40 oben könnte für weiße Schrift zu hell sein [V]; mit Schnee und Höhle prüfen.
6. Perspektive bleibt hängen, wenn ein Ausstieg vergessen wird: eine zentrale Rücksetzstelle plus Tick-Prüfung "kein ObiMenu offen".
7. Iris, FPS und 26.x sind ungetestet.

**Für den Nutzer:** Zeile 6 (Name der Launcher-Seite "Designs"), Zeile 14 (Oberflächen-Stile), HUD bei offenem Menü ausblenden?
