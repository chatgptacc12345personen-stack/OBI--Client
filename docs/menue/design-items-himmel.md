# Design: Seiten "Items" und "Himmel" (Kit-Pixel, x/y relativ zur jeweiligen Fläche)

Nur gelesen (1.21.11), nichts gebaut oder im Spiel geprüft. `ItemGuard` gibt es noch nicht (Projekt 5).

## 1. Items (große Fläche 1400x780, links `(WM-1400)/2`, oben 70)
**Raster:** Rand 38. Kopfzeile y 32-84, Inhalt y 114-742. Liste x 38-938: 4 Spalten à 213, Abstand 16, Kachel 192 hoch (`TILE_H`), 3 Reihen sichtbar, Rest scrollt. Detailfeld x 962, y 114, 400x628, Radius 34.

**Kopf**
| Element | Ort | DE / EN | Wirkung |
|---|---|---|---|
| Titel | x 38, 28 px | Items / Items | - |
| Filter `pill` | ab x 190, y 34, Abstand 8 | Alle, PvP, Ausrüstung, Waffen, Welt, Anzeige / All, PvP, Gear, Weapons, World, HUD | `Slot.group`, heute `ObiMenu.items`; Standard Alle |
| Filter | dahinter | Geschützt / Protected | `ItemGuard`, **Logik fehlt**, erst ab Projekt 5 zeigen |
| Suche `search` | x 1046, y 33, b 248 | Suchen / Search | `ObiMenu.query`, lostippen |
| X `close` | x 1310, y 32 | | |

**Kachel:** Bild 96 mittig (y 22-118, Hover 104), Name 17 px bei y 142, zweite Zeile 15 px bei y 166: Geschützt / Droppbar (Protected / Droppable). Vor Projekt 5, und immer bei Slots ohne Item, steht dort der Stil ("Neon") oder "Minecraft". Klick wählt nur aus.
- 38 Slots aus `ItemDesigns.SLOTS`. Ohne Design: echtes Item per `DrawContext.drawItem` (mit Resource Pack). Mit Design: `ItemDesigns.picture(slot, of(slot))`, weil das Spiel neue Texturen erst später lädt. `picture` malt auf Basis der Vanilla-Textur, nicht des Packs.
- Herzen, Goldherzen, Hunger, Schnellleiste und Feuer haben kein Item: immer `picture`.

**Detailfeld** (innen 16 Rand, b 368)
| y | Element | DE / EN | Bereich, Standard | Logik |
|---|---|---|---|---|
| 14-126 | Bild 112 | | | `picture(slot, Entwurf)`; solange null, letztes Bild halten (`ObiItems.last`) |
| 146 / 168 | Name 20 px / Stand 15 px | "Edelstein · Amethyst", "Minecraft-Look / Minecraft look", "Selbst gemalt / Hand-painted" | | `ItemDesigns.of` |
| 186-234 | 3 `pill` | Stil, Farben, Eigene / Style, Colours, Custom | Standard Stil | nur Ansicht |
| 246-430 | Stil: 3 Spalten 114x84, scrollt | Namen aus items.json | `styles(slot)`, Motive nur bei `tile()` | `ObiItems.style` |
| | Farben: gleich, 44 Paletten | aus items.json | | `ObiItems.c1/c2` |
| | Eigene: 2 Knöpfe b 178 h 44, darunter 3 Farbregler je 40 | Farbe 1, Farbe 2; Farbton, Kraft, Licht / Colour 1, 2; Hue, Strength, Light | 0-1 stufenlos, Farbton bis 0,999 | `ObiItems.hsv[colour][0..2]` |
| 442-492 | Schalterzeile | Bewegt sich / It moves | Standard an | `Design.move`; nur wenn Stil `move` und Textur `atlas`, sonst weglassen und Auswahl bis y 490 |
| 502-552 | Schalterzeile mit Schild-Item | Droppen sperren / Lock dropping | Standard aus, Elytren an | `ItemGuard`, **Logik fehlt** |
| 562-612 | `button` = Reset | Minecraft-Look / Minecraft look | grau, wenn schon aktiv | `ItemDesigns.choose(slot, null)` |

Der eine Farbregler im Bild reicht nicht: Heute gibt es Stil, 44 Paletten und zwei Farben mit je drei Reglern. Alles bleibt.

**Verhalten**
- "Benutzen" entfällt. Klick auf Stil oder Palette und Loslassen eines Reglers rufen `choose` auf. Während des Ziehens nur das Bild ändern, denn `choose` schreibt PNGs, `items.json` und `choice.json`.
- **Live:** Bild und Kachel sofort. In der Welt erst nach dem Schließen, weil `ItemDesigns.tick` dann die Ressourcen neu lädt. Nach der ersten Änderung einmal melden: "Im Spiel zu sehen, sobald du das Menü schließt / Visible in game once you close the menu". Echtes Live-Austauschen im Atlas: Logik fehlt, eigener Punkt.
- **Selbst gemalte Items:** `ObiItems.open` zeigt heute stattdessen "classic", und jede Wahl löscht die Pixel, auch im Launcher (`items.rs take`). Neu: das gemalte Bild zeigen. Die erste Änderung fragt nach, der Reset-Knopf heißt dann 4 s lang "Eigenes Bild löschen? / Delete own picture?". Erst der zweite Klick ändert.
- **Droppen sperren:** dieselbe Liste wie Item-Schutz (`itemguard.json`), keine zweite Datei. Ein Slot kann mehrere Items sein:
  - Schwerter, Äxte, Spitzhacken, Schaufeln, Speere: Registry-Endung. Rüstungen: 4 Teile. Amboss: 3 Zustände. Pfeil: 3 Arten. Goldapfel: mit verzaubertem.
  - Nötig: `ItemGuard.ids(slot)`, `state(slot)` = aus / teilweise / an, `set(slot, an)`. Bei "Teilweise / Partly" sperrt ein Klick alle.
  - Slots ohne Item: Zeile weglassen.
  - Hauptschalter aus: alle Kacheln "Droppbar", Schalter aus. Einschalten schaltet auch den Hauptschalter an und meldet "Item-Schutz ist jetzt an / Item protection is now on" (die vorgemerkten Elytren gelten dann mit).
- **Leer:** "Nichts gefunden / Nothing found" mittig. Beim Öffnen ist das zuletzt gewählte Item offen, sonst Totem. Filter, Item und Reiter bleiben gemerkt.

## 2. Himmel (Fläche 580x780, links `WM-630`, oben 70)
**Raster:** Rand 28, innen b 524, 3 Spalten à 166, Abstand 13.
| y | Element | DE / EN | Logik |
|---|---|---|---|
| 20-72 | Titel 28 px, X bei x 500 | Himmel / Sky | |
| 88-296 | Himmelkacheln 166x98, 2 Reihen sichtbar, eigener Scrollbereich | siehe unten | `SkyStore.pick` |
| 318 | Zeile 16 px, rechts Hinweis 15 px | Was soll am Himmel sein? / What should be in the sky? | |
| 336-536 | 3x3 Teile 166x60, Abstand 10 | siehe unten | Felder von `SkyConfig` |
| 548-680 | Farbfeld, Radius 30 | siehe unten | |
| 692-742 | `button` | Zurücksetzen / Reset | `SkyStore.reset` |

**Himmelkacheln**, Reihenfolge: "Minecraft-Himmel / Minecraft sky", eigene aus `library/skies.json` (max. 60), dann Vorlagen. Bild `Glass.sky` mit den Änderungen des Spielers, Name unten links, gewählt = heller Rand. Geänderte tragen einen Punkt oben rechts. Nur sichtbare zeichnen. Ohne eigene Himmel stehen dort nur Minecraft und die Vorlagen.

**Vorlagen** (Farben aus `sky.ts`; oben/mitte/unten/nebel). Nicht genannte Teile sind aus, Nordlichtfarben sonst Standard:
- Polarnacht / Polar night: 04060e 0a122d 1b2850 18213c; Nordlicht 1,0, Sterne 1, Mond, Schnuppen 0,5
- Galaxie / Galaxy: 07041a 1d0f45 3f1f6e 1a0f33; Sterne 1, Milchstraße, Nebel, Planeten, Schnuppen 0,5; auroraA/B 8b5cf6 / ec4899
- Sonnenuntergang / Sunset: 272c66 80488a ee8448 f4ae78; Sonne, Mond, Wolken, Sterne 0,5
- Blutmond / Blood moon: 120203 3a0709 8a1a14 4a0e0c; Mond, Sterne 0,5
- Traum / Dream: 97b5ee c4b2ec f4c3da f9dfe8; Sonne, Mond, Wolken, Planeten, Sterne 0,5

**Teile** (ganze Kachel schaltet; an = Rand hell, aus = Bild auf 45 %):
| DE / EN | Feld | Einschaltwert, wenn das Original 0 hat |
|---|---|---|
| Sterne / Stars | `stars` | 0,5 |
| Nordlicht / Aurora | `aurora` | 0,55 |
| Planeten / Planets | `planets` | |
| Mond / Moon, Sonne / Sun, Wolken / Clouds | `moon`, `sun`, `clouds` | |
| Milchstraße / Milky Way, Nebel / Nebula | `milkyway`, `nebula` | |
| Schnuppen / Meteors | `meteors` | 0,5 |

Hat das Original einen Wert, kommt beim Einschalten genau dieser zurück. "Nebel" ist `nebula`, nicht `fog`. Mit Milchstraße bleibt auch bei "Sterne aus" ein Sternenfeld, weil `SkyDome` es mitzeichnet.

**Farbfeld:** oben 4 `pill`: Oben, Mitte, Unten, Nordlicht / Top, Middle, Bottom, Aurora = `zenith`, `mid`, `horizon`, `auroraA/B`. Bei Nordlicht stehen rechts zwei Punkte für A und B.
- Darunter 9 Kreise à 46: 0b1030, 2a1a5e, 7c3aed, ec4899, c2321f, ffb347, 22e6a0, 38bdf8 und "+" für eine eigene Farbe.
- "+" ersetzt das 3x3-Feld durch drei Farbregler (Farbton, Kraft, Licht) und "Fertig / Done".
- `fog = mix(Original-fog, neues horizon, 0.6)` wie im Launcher, immer vom Original aus. `dark` = Luminanz(`zenith`) < 0,12, nur bei geändertem `zenith` neu rechnen.
- Die Nordlichtfarben färben auch den Nebel. Pill nur aktiv, wenn eines von beiden an ist.
- **Foto-Himmel** (`photo != null`): Oben, Mitte und Unten wirken kaum, also sperren: "Foto-Himmel: Farben sind fest / Photo sky: colours are fixed".
- **Minecraft-Himmel gewählt:** Teile und Farben grau, "Wähle zuerst einen Himmel / Pick a sky first".

**Live:** neues `SkyConfig.current`, `SkyDome` baut im nächsten Bild neu. Jede Änderung baut alle Netze neu, beim Ziehen deshalb höchstens 10-mal je Sekunde.
Hinweis in Zeile y 318, der erste zutreffende:
1. Keine Welt: links große Vorschau 900x506 mit `Glass.sky`.
2. Nicht Oberwelt: "Nur in der Oberwelt / Overworld only".
3. `ShaderSky.packInUse()`: "Mit Shader-Paket nicht sichtbar / Hidden by shader pack".
4. Wolken an, aber in Minecraft aus: "Wolken sind in den Optionen aus / Clouds are off in options".
5. Heller Himmel am Tag und Nachtteil geklickt: "Nachts zu sehen / Visible at night". Sterne, Milchstraße, Nebel, Schnuppen und Nordlicht erscheinen bei `dark = false` nur nachts.

## 3. Speicherkonzept Himmel (neue Klasse `SkyStore`)
**Datei** `config/obi-cosmetics/sky-ingame.json`, nur die Mod schreibt sie:
`{"version":1,"base":"<Hash sky.json oder leer>","pick":"launcher | sky:<id> | preset:<id>","edits":{"<pick>":{"of":"<Hash Original>","set":{"stars":0,"zenith":"2a1a5e"}}}}`
- **Original** ist je nach `pick`: `sky.json`, der Eintrag in `skies.json` oder die Vorlage. Ergebnis = Original-JSON plus `set`, dann `SkyConfig.parse`. Foto, Figur, Objekte und Muster bleiben so erhalten.
- **sky.json und skies.json** fasst das Spiel nie an. `pickSky` verliert `writeString` und `deleteIfExists`.
- **Minecraft-Himmel** = nur `off("sky")` in `ingame.json`. Wahl und Änderungen bleiben, Wiedereinschalten zeigt denselben Himmel.
- **`choice("sky", …)` entfällt.** Sonst macht der Launcher die Wahl aus dem Spiel zu seiner aktiven und ersetzt oder löscht beim nächsten Start selbst `sky.json` (`take_game_choice`, `apply`). Alte Einträge liest er weiter.
- **Zurücksetzen**, zwei Stufen: Himmel geändert → seine `edits` löschen. Ungeändert und nicht `launcher` → Knopf "Himmel aus dem Launcher / Sky from launcher", setzt `pick=launcher`. Sonst grau.
- **Neuer Himmel vom Launcher:** Beim Start ist der Hash anders als `base` → `pick=launcher`, `base` neu, `off("sky")` aufheben, falls `sky.json` da ist. Andere `edits` bleiben. Passt `of` nicht mehr zum Original, verfallen diese Änderungen.
- **Launcher liefert keinen Himmel mehr:** Hash leer, also ebenfalls neu: `pick=launcher` zeigt Minecraft. Danach im Spiel Gewähltes bleibt.
- **Gleicher Himmel wie zuvor:** Die Spielwahl bleibt über Neustarts.
- **Gelöschter Himmel** (`id` fehlt in `skies.json`): zurück auf `launcher`.
- **Erster Start ohne Datei:** `pick=launcher`, `base` = aktueller Hash, `off` unverändert.
- **Schreiben:** nach jedem Klick, Regler beim Loslassen, über Temp-Datei und Umbenennen. Defekte Datei: Launcher-Himmel und Log, kein Absturz.

**Lobby:** `ObiHome.skyPanel` nutzt dieselbe Logik (`SkyStore.list/pick/current`), sieht gleich aus und zeigt Änderungen in den Bildern. Auswahl per Schlüssel statt `sky.equals(cur)`. Sie zeigt höchstens 7 Zeilen: der aktive Himmel muss dabei sein, auch eine Vorlage. Bearbeiten nur im neuen Menü. Der Lobby-Hintergrund hängt nicht am Himmel.

**Weitere Stellen:** `OnyxCosmetics.onInitializeClient` und `Features.set("sky")` laden über `SkyStore`. `setUp("sky")` ist immer true, `isOn("sky")` = nicht aus und ein Himmel vorhanden. Einschalten ohne Himmel öffnet diese Seite. 26.x hat eigene `ObiHome`-Fassungen und überschreibt `sky.json` bis zum Nachziehen weiter.

## 4. Fenstergrößen
- **1280x720:** Kit skaliert auf 0,667. 15 px werden 10 px, Farbkreise 31 px. Kleinere Schrift nicht verwenden.
- **Breit:** Items mittig, Himmel rechts verankert, Leiste ohne Überschneidung. Raster bleibt fest.

## 5. Klassen und fehlende Bausteine
- **Neu:** `ItemsPage`, `SkyPage`, `SkyStore`, Vorlagenliste; mit Projekt 5 `ItemGuard`.
- **Ändern:** `ObiItems` (Zeichnen raus, Zustand bleibt), `ObiHome` (pickSky, currentSky, skyPanel), `Features`/`ObiMenu`, `OnyxCosmetics`. `ItemDesigns.tick` prüft `instanceof ObiMenu`, der Name bleibt also.
- **Fehlt in `GlassUi`:** Farbregler mit Verlauf, Farbkreis, Bildkachel mit Name, Schalterzeile (Bild, Text, Schalter), Scrollbalken.
- **Fehlt als Bild:** `Glass.sky` malt keine Planeten, Milchstraße, Nebel, Schnuppen und Wolken. Dafür kleine Bilder, am besten aus `SkyMath`.
- **Tests:** Hash von `sky.json` vor und nach Wählen, Ändern, Zurücksetzen und Lobby-Wahl gleich; neuer Launcher-Himmel; Neustart; gemaltes Item bleibt ohne zweiten Klick.

## 6. Offene Fragen mit Vorschlag
1. Items erst nach dem Schließen in der Welt sichtbar, in Ordnung? Vorschlag: ja, mit Meldung.
2. Launcher zeigt die Himmelwahl aus dem Spiel nicht mehr als aktiv. Vorschlag: so lassen, in Projekt 7 dort "Im Spiel geändert" anzeigen.
3. Tagsüber Nachtteile kurz als Nacht vorführen? Vorschlag: erst nur Hinweis, später Vorschauwert in `SkyDome`.
4. Umsehen bei offenem Menü? Vorschlag: Ziehen im freien Bereich dreht nur die lokale Kamera (`LiveView`), nie den Spieler.
