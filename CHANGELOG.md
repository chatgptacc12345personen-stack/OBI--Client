# Changelog

## 1.0.8 (Mod 1.0.8)

### Launcher: übersichtlicher

- Neu: OBI hält alle Mods aktuell, auch importierte. Vor dem Start holt es für jede Mod die neueste Version, die zu deiner Minecraft-Version passt, und ergänzt Mods, die fehlen. Was nicht passt, wird ausgeschaltet statt das Spiel abstürzen zu lassen. Unter Mods › Installiert siehst du, was sich geändert hat, und kannst es zurücknehmen oder die Automatik ausschalten.
- Neu: Stürzt Minecraft beim Start ab, sucht OBI die Ursache im Log, behebt sie und startet neu (höchstens dreimal). In klaren Worten steht da, was kaputt war und was OBI geändert hat, jede Änderung mit „Rückgängig“.
- Behoben: „Automatisch reparieren“ hielt harmlose Warnungen im Log für die Ursache und hätte gesunde Mods ausgeschaltet.
- Neu: kurze Tour nach dem Anmelden. Kleine Textfelder zeigen direkt an der richtigen Stelle, wo was ist. Ein Mauszeiger zeigt, wo man klickt. Die Sprache wählt man gleich am Anfang. Man kann sie ablehnen, jederzeit beenden und in den Einstellungen wieder starten. Deutsch und Englisch.
- Einfacher: jeder Bereich im AI Studio hat dieselben drei Schritte: beschreiben oder auswählen, ansehen, „Im Spiel nutzen“. Der Knopf heißt überall gleich und steht direkt unter der Vorschau. Waffen: Animationen und Materialien sind eingeklappt.
- Einfacher: Welt, Stil und Farbe stehen zusammen auf der Seite „Designs“, ohne Reiter. Die Welt lässt sich weiter auf Home wechseln.
- Einfacher: eine Profilkarte zeigt nur noch Version und „Bearbeiten“. Bild, Ordner, Duplizieren und Löschen liegen im Bearbeiten-Feld unter „Mehr“. Der Knopf neben dem Profil auf Home öffnet es direkt.
- Einfacher: Einstellungen in zwei Kästen, Seltenes unter „Erweitert“. Die Sprache wechselt man unten links oder dort.
- Klarer: der Knopf unten links heißt „Schlüssel einlösen“, die Credits stehen darunter.
- Behoben: Datum und Seitenzahl in den Neuigkeiten lagen übereinander, OBI-Meldungen hatten kein Bild.
- Behoben: der Knopf „Beitreten“ im Chat ragte aus seinem Kasten.

## 1.0.7 (Mod 1.0.7)

Im Spiel geprüft am Windows-PC: 1.15.2, 1.16.5, 1.17.1, 1.18.2, 1.19.2, 1.20.1, 1.20.4, 1.21.1, 1.21.8, 1.21.11, 26.1.2 und 26.4 (1.21.11 und 26.4 auch mit Sodium und Iris). Die übrigen Versionen sind gebaut, aber mit diesem Stand nicht einzeln gestartet.

### Launcher und OBI-Designs

- Einfacher: AI Studio hat sieben klare Bereiche (Waffen, Items, Himmel, Skin, Umhang, Fadenkreuz, Grafik & FPS) mit einem Satz dazu, drei Beispielen und einer Vorschau. Seltene Optionen stecken in „Mehr Einstellungen“.
- Einfacher: im Launcher gibt es jede Funktion nur noch an einer Stelle. Items und Skin liegen im AI Studio, Designs hat die Reiter Welt, Stil und Farbe (mit eigener Farbe), die Einstellungen sind kürzer.
- Schneller: das AI Studio lädt erst, wenn man es öffnet. Alter, nicht mehr erreichbarer Code ist entfernt.
- Behoben (vor 1.21): Minecraft hat das Paket mit den OBI-Designs beim Start als „für eine andere Version“ abgeschaltet. Es trägt jetzt die passende Nummer.
- Behoben (ab 26.1): Schild und Dreizack hatten im Item-Menü kein Bild und bekamen kein Design, weil Minecraft die Texturen verschoben hat.
- Behoben (vor 1.21.2): Elytren und Rüstung bekamen kein Item-Design.
- Behoben (vor 1.21.2): deine Figur in den OBI-Menüs war nur halb so groß, mit zu großem Kopf.
- Behoben: Flügel und Krone waren mit einem Shader-Paket unsichtbar.
- Behoben (Hauptursache): ohne Fabric API im Mods-Ordner (zum Beispiel nur Sodium und Iris, oder ein Vanilla-Profil, das der Launcher für OBI mit Fabric startet) hat Minecraft die eigenen Dateien der OBI-Mod nie geladen: Schriften, Symbole, Shader. Jede OBI-Schrift wurde zu Pünktchen (gemeldet in 26.4.1). Fabric Loader allein lädt keine Mod-Dateien, das macht Fabrics Ressourcen-Lader. Den trägt die OBI-Mod jetzt in jeder Version selbst in sich (fabric-api-base und fabric-resource-loader, passend zur Version); eine neuere Fabric API im Mods-Ordner ersetzt ihn. Im Spieltest ohne Fabric API nachgestellt (1.16.5: Text nur Pünktchen) und mit dem Fix in allen Versionen von 1.15.2 bis 26.4 ohne Fabric API gestartet.
- Geändert: der zweite Himmel-Durchgang für Shader-Pakete ist wieder aus; mit Shader-Paket zeigt das Paket seinen eigenen Himmel.
- Neu: OBI-Designs auch in Minecraft 1.15, 1.15.1, 1.15.2, 1.16, 1.16.1, 1.16.2, 1.16.3, 1.16.4, 1.16.5, 1.17, 1.17.1, 1.18, 1.18.1, 1.18.2, 1.19, 1.19.1, 1.19.2, 1.19.3, 1.19.4, 1.20, 1.20.1, 1.20.2, 1.20.3, 1.20.4, 1.20.6, 1.21, 1.21.1, 1.21.3, 1.21.4 und 1.21.5.
- Behoben (1.21.3 bis 1.21.5): die Waffe im Loadout-Kasten stand nicht in der Mitte.
- Behoben (1.21.4): Teile der Waffe im Loadout-Kasten wurden von der 3D-Szene dahinter abgeschnitten.
- Behoben: ohne Fabric API konnten die OBI-Menüs und die breite Blockumrandung abstürzen. Die Mod braucht jetzt in jeder Version wirklich nur Fabric Loader.

### OBI-Menü und Spiel

- Behoben (1.15 bis 1.15.2): Das Spiel startet mit dem OBI-Mod wieder.
- Behoben (1.15 bis 1.19.3): Flügel scheinen nicht mehr durch den Körper.
- Behoben (1.20.2 bis 1.21.5): Das OBI-Pausenmenü ist wieder scharf. Weltname, Figur und Leistungskasten waren unscharf oder abgedunkelt.
- Behoben (1.21 bis 1.21.8): Die Tasten von OBI (rechte Umschalttaste, C) nehmen keiner anderen Belegung mehr die Taste weg. Vorher konnte zum Beispiel Schleichen auf derselben Taste ausfallen.
- Behoben (1.21 bis 1.21.5): Bei großen Items im Inventar bleiben Anzahl und Haltbarkeit sichtbar.
- Behoben (26.3 und 26.4): In die Textfelder der OBI-Lobby (Code einlösen, Freund hinzufügen, Suche im Outfit) kann man wieder Buchstaben tippen. Gebaut, mit echter Tastatur noch nicht geprüft.
- Neu in 1.21.1, 1.21.3, 1.21.4, 1.21.5, 1.21.8 und 1.21.10: das OBI-Menü aus lila Glas mit allen sechs Seiten, „Rüstung & Hand“, „Item-Größe“, „Zoom“, „Item-Schutz“ und den änderbaren Tasten, gleich wie in 1.21.11. Alles, was unten mit „nur 1.21.11“ zum OBI-Menü steht, gilt damit auch dort. Diese Versionen schreiben den Himmel des Launchers ebenfalls nicht mehr. 1.19.4 und älter behalten vorerst das alte Menü.
- Neu in 1.20.1, 1.20.2, 1.20.4 und 1.20.6: dasselbe OBI-Menü aus lila Glas mit denselben Funktionen und Tasten. Alle vier sind im Spiel gestartet. Auch hier schreibt das Spiel den Himmel des Launchers nicht mehr.
- Behoben (1.20.1 bis 1.20.6): die OBI-Shader haben Minecrafts Mischart verstellt; dadurch konnten Items mit Glanz und der Bildrand zu dunkel werden.
- Behoben (1.21.4): Flache Items in den OBI-Seiten waren gespiegelt.
- Neu in 26.1 bis 26.4: das OBI-Menü aus lila Glas mit allen sechs Seiten, Einstellungen und änderbaren Tasten, gleich wie in 1.21.11. Alles, was unten mit „nur 1.21.11“ zum OBI-Menü steht, gilt damit auch dort. Die feste Zoom-Taste C ist dort jetzt eine normale Taste unter Tastenbelegung, „OBI Client“.
- Neu im OBI-Menü (die Karten gibt es ab 1.20.1, 1.19.4 und älter zeigen sie noch nicht):
  - „Rüstung & Hand“: eigene Schalter für Helm, Brustplatte, Hose, Schuhe und Elytra.
  - „Item-Größe“: Items in der Hand, auf dem Boden und im Inventar von 25 bis 200 %, je mit Schalter und Zurücksetzen. Standard aus.
  - „Zoom“: Taste halten zum Heranholen, 1,5- bis 10-fach, mit Mausrad und Vorschau. Standard an, Taste C, änderbar in Minecraft unter Tastenbelegung, „OBI Client“. Ist Zoomify installiert, ruht der OBI-Zoom.
  - „Item-Schutz“: ausgewählte Items kann man nicht aus Versehen droppen, mit Suche und deinem Inventar zum Anklicken. Standard aus, die Elytra ist vorgemerkt.
- Neu (nur 1.21.11): Seiten „Designs“, „Outfit“ und „Mods“ überarbeitet.
  - „Designs“: große Kacheln mit dem echten Item, Anzahl je Werkzeug, „Aktiv“ am gewählten Design.
  - „Outfit“: alle Plätze mit Schalter, in der Mitte du selbst mit Rüstung zum Drehen, rechts die Rüstungsregler. Jeder Platz öffnet seine Teile, mit Filtern „Gehört dir“ und „Zu kaufen“, Sortierung nach Preis und Suche durch alle Plätze. Anprobiertes siehst du auch in der Welt, andere sehen es nicht. „Zufall“ und „Alles ablegen“ lassen sich 5 Sekunden lang rückgängig machen.
  - „Mods“: breite Kacheln mit Zustand, Filter „Geändert“ und „Änderungen verwerfen“.
- Behoben (nur 1.21.11): Lange Farbnamen auf der Seite „Items“ sind nicht mehr abgeschnitten. Das Glas bleibt auch vor Nordlicht und türkisem Himmel lila.
- Behoben (nur 1.21.11): Anprobiertes verschwindet beim Schließen des Menüs von deiner Figur. Die Rückfrage bei selbst gemalten Items gilt nur für dieselbe Auswahl. Die Plätze über den Outfit-Teilen haben jetzt Namen. Optionen und Mod-Liste gibt es auch auf „Items“ und „Himmel“.
- Behoben (1.21.11 und älter): Ein Doppelklick auf „Kaufen“ kauft nicht mehr sofort.
- Neu (nur 1.21.11): Seite „Himmel“ als schmale Fläche neben dem echten Himmel. Eigene Himmel und fünf Vorlagen (Polarnacht, Galaxie, Sonnenuntergang, Blutmond, Traum), neun Teile zum An- und Ausschalten, Farben für oben, Mitte, unten und Nordlicht. Alles ist sofort zu sehen, Ziehen neben dem Menü dreht nur den Blick.
- Neu (nur 1.21.11): Seite „Items“ mit Detailfeld: Stil, 44 Farbpaare, zwei eigene Farben, „Bewegt sich“, „Droppen sperren“ (Item-Schutz für alle Items einer Kachel) und zurück zum Minecraft-Look. Filter „Geschützt“. Selbst gemalte Items ersetzt erst ein zweiter Klick.
- Geändert (nur 1.21.11): Das Spiel schreibt und löscht den Himmel des Launchers nicht mehr. Deine Wahl im Spiel steht in `sky-ingame.json` und bleibt, bis der Launcher einen neuen Himmel übergibt. Der Launcher zeigt die Wahl aus dem Spiel deshalb nicht mehr als aktiv.
- Behoben (nur 1.21.11): Gehaltene Rücktaste schließt die Einstellungen nicht mehr. Eine kaputte `itemguard.json` wird als `itemguard.json.broken` aufgehoben. Eine Zahlentaste auf dem Helmplatz wirft bei vollem Inventar keinen geschützten Helm mehr weg. Die Zoom-Vorschau geht auch mit einer Maustaste.
- Neu (nur 1.21.11): das OBI-Menü aus lila Glas über dem laufenden Spiel, mit sechs Seiten (Funktionen, Items, Himmel, Designs, Outfit, Mods) in einer Leiste. Funktionen sind Kacheln mit echten Items, Schalter, Filtern und Suche (einfach lostippen).
- Neu (nur 1.21.11): „Rüstung & Hand“ zeigt dich beim Einstellen live im Spiel. Mit der Maus gehst du um dich herum, bei den Handreglern siehst du deine Hand. Danach ist die Kamera wieder wie vorher.
- Neu (nur 1.21.11): Die Taste für das OBI-Menü kann man in Minecraft ändern: Optionen, Steuerung, Tastenbelegung, Gruppe „OBI Client“. Standard bleibt die rechte Umschalttaste, auch eine Maustaste oder keine Taste geht.
- Geändert (nur 1.21.11): Bei offenem OBI-Menü sind Leiste, Herzen und Fadenkreuz ausgeblendet, deine F1-Einstellung bleibt.
- Verbessert (nur 1.21.11): Jedes Symbol im OBI-Menü zeigt jetzt klar seine Funktion (Hebel, Truhe, lila Schwert, lila Jacke, Puzzleteil, Zahnrad und mehr), das Glas ist immer lila, und lange Texte werden nicht mehr abgeschnitten.
- Behoben: Flügel flatterten wild, wenn man loslief, absprang oder nach oben sah. Garderoben-Flügel zählen ihren Flügelschlag jetzt je Spieler über die Zeit weiter, statt bei jedem Tempowechsel zu springen; Studio-Flügel (ab 1.21.2) nehmen die Laufstärke statt der Kopfneigung. Der Übergang zwischen Boden und Luft ist bei jeder FPS-Zahl gleich schnell, auch neben der Inventar-Vorschau (gilt auch für Umhänge und Schuhe). In allen 25 Versionen gebaut und mit Unit-Tests bei 30 und 240 FPS geprüft, in 1.21.11 und 26.4 im Spiel gemessen, andere Versionen nur gebaut.

### Credits statt Premium

- Geändert: Premium gibt es im Launcher und im Spiel nicht mehr. Alles läuft über Credits (vorher Tokens, 1 zu 1 übernommen).
- Geändert: alle 236 früheren Premium-Cosmetics kann man für Credits kaufen, 40 bis 600. 157 davon (67 %) kosten höchstens 150, also so viel wie ein ganzer OBI Pass bringt. Kein anderes Cosmetic wurde teurer.
- Geändert: Item-Designs und alle Regler im AI Studio sind für alle offen.
- Neu: Credits-Knopf unten links im Launcher mit Guthaben, KI-Preisen, Code einlösen und einem Schalter, ob die KI Credits benutzen darf (aus, bis man ihn einschaltet).
- Neu: 20 kostenlose KI-Anfragen in 30 Tagen. Danach 10 Credits, mit Websuche 25, mit Bild 40. Klappt eine Anfrage nicht, kommen die Credits zurück. Gezählt wird nur auf dem Server.
- Geändert: OBI Pass bringt 150 Credits in 30 Tagen. Discord-Partner bekommen 1.500 Credits statt 90 Tage Premium.
- Wer noch laufendes Premium hat, behält dessen Cosmetics, bis es abläuft.

## Webseite (ohne Update, geht live mit dem Credits-Server)

- Geändert: Premium entfällt auf der Webseite, es gibt nur noch Credits (vorher Tokens). Seite „Premium und Tokens“ heißt jetzt „Credits“: OBI kostenlos mit 20 KI-Anfragen im Monat, KI-Anfrage 10 / mit Websuche 25 / mit Bild 40 Credits, OBI Pass 150 Credits in 30 Tagen. Bisherige Premium-Cosmetics zeigt die Seite mit ihrem Credit-Preis.
- Neu: Hinweis „Open Source“ mit Link zum Code, Bereich „Offen für alle“, Fragen und Antworten auf der Startseite, Lizenz und Quellcode im Fuß jeder Seite.
- Geändert: „Malware?“ heißt im Menü „Sicherheit“, 3 statt 12 leere Bewertungsfelder, Download-Knopf und Versionsnummer lesen die aktuelle Version selbst aus obi-releases/latest.json.
- Neu: .github/workflows/website.yml veröffentlicht die Webseite per GitHub Actions (Secret CLOUDFLARE_API_TOKEN nötig).

## Discord (Server, kein Update nötig)

- Neu: OBI-Bot (services/discord-worker) mit Willkommen, Tickets, Bug-Reports, FAQ, Giveaways und Logs.
- Neu im Bot: Tokens für TikTok-Aufrufe (80 bis 2000 pro Video, Team prüft, Code nur für den Einsender), Partner-Bewerbung (Rolle und 90 Tage Premium, Admins entscheiden), Rolle OG für die ersten 100 Mitglieder, feste Nachrichten mit Titelbildern.
- Neu durch 2 Boosts: Einladungsbild, bewegtes Server-Icon, 29 Emojis, 4 Sticker, 128 kbit/s in den Sprachkanälen, farbige Booster-Rolle.
- Geändert: Bot, Nachrichten, Titelbilder und Befehle auf Englisch (/setup statt /einrichten). Partner brauchen jetzt 1.000 Follower, ein Video mit 5.000 Aufrufen, 250 Follower auf Twitch oder einen Server mit 100 Mitgliedern.
- Neu: Schutz vor Raids und Spam (AutoMod, Slowmode, Auszeit, Bann, Bildfilter, Verifizierung).
- Geändert: die Webseite verlinkt den neuen Discord.
- Geändert: Premium hat 25 KI-Anfragen pro Schlüssel in zwei Wochen (vorher 300 in 30 Tagen). Websuche und gemaltes Bild zählen je 3. Der Server gilt sofort für alle.

## 1.0.6 (Mod 1.0.6)

- Hinweis: 1.0.6 kommt als einmaliger Download ohne automatisches Update. Himmel mit Mustern und Shadern, gespeicherte Spieleinstellungen und das aufgeräumte AI Studio sind noch nicht im echten Spiel getestet.
- Neu: bewegte Himmel-Muster auch mit Shader-Paketen.
- Behoben: Spieleinstellungen (z. B. FOV) bleiben erhalten.
- Einfacher: AI Studio aufgeräumt.
- Neu: die OBI-Designs (Startbildschirm, Menüs, Himmel, Waffen, Outfits, Rüstung & Hand) laufen in Minecraft 1.21.6 bis 1.21.11 und 26.1 bis 26.4. Vorher gab es die Mod nur für 1.21.11, in jeder anderen Version blieb alles wie in Minecraft. Jede Version wurde im echten Spiel getestet. Noch nicht dabei: 1.21.5 und älter.
- Neu: OBI hat bei jedem Start Vorrang. Mods, die OBI-Designs verdecken, werden einmal pro Mod ausgeschaltet (nie gelöscht) und lassen sich unter Mods wieder einschalten. Profile mit eigenem Spielordner bleiben unangetastet.
- Besser: die Update-Meldung füllt fast das ganze Fenster und kommt einmal mit Animation. Die ZIP-Version zeigt sie jetzt auch und führt zur Webseite.
- Behoben: das Design-Paket galt in älteren Versionen als unpassend.
- Server: Schlüssel mit eigener, größerer Anfragenzahl (scripts/premium-keys.ps1 -Limit 100/14 -More).

## 1.0.5 (Mod 1.0.5)

- Neu: große Meldung, wenn es ein Update gibt: Fenster im Launcher und Windows-Benachrichtigung mit Bild, beides nur einmal pro Version. OBI sucht jetzt auch alle 30 Minuten, solange es offen ist.
- Besser: der Profil-Import erkennt eigene Mods aller bekannten Clients (OneClient, NoRisk, Lunar, Feather, Badlion, LabyMod, AxolotlClient, Saturn) und lässt sie weg.
- Neu: das OBI-Design hat Vorrang. Mods, die Menüs, Himmel, Fadenkreuz, Blockumrandung, Umhänge, Hand oder Rüstung selbst zeichnen, kommen beim Import ausgeschaltet mit und lassen sich unter Mods einschalten.
- Neu: „Mods ans OBI-Design anpassen“ im Import-Fenster räumt schon importierte Profile auf. Gelöscht wird nichts.
- Behoben: der Schließen-Knopf im Import-Fenster ging quer über die ganze Breite.

## 1.0.4 (Mod 1.0.4)

- Neu im Ingame-Menü: „Rüstung & Hand“. Jedes Rüstungsteil stufenlos ausblenden (nur für dich, auf Wunsch auch bei anderen Spielern), Hand und Waffe in Größe, Abstand, Seite und Höhe verschieben. Beim Ziehen tritt das Menü zurück, damit man die Hand sieht.
- Neu: eigenes Hintergrundbild für jedes Profil (Bildknopf auf der Profilkarte, bleibt auf dem PC).
- Besser: der Profil-Import erkennt Mods, die zum alten Client gehören (z. B. alle Polyfrost-Mods von OneClient) oder ohne ihn nicht starten, und lässt sie weg.
- Entfernt: Sodium Extra ist in keinem Mod-Paket mehr, weil es oft abstürzt. Beim Import kommt es ausgeschaltet mit.
- Einfacher: beim Himmel gibt es nur noch Tag oder Nacht und eine Zeile fürs Muster (welches, Farbe, Stärke). Feineres geht weiter im Chat.
- Besser: fertige Himmel ausgemistet (30 auf 22), was sich zu ähnlich sah, ist weg. Schwarzloch, Galaxie und Meteore sind gleich im Blick.
- Besser: jeder Himmel-Knopf zeigt ein Bild aus der echten Vorschau (scripts/sky-thumbs.mjs), kurze Namen auf einer Zeile, Tageszeit- und Muster-Knöpfe gleich breit.
- Neon-Zellen und Wellenringe stehen nicht mehr zur Auswahl; gespeicherte Himmel damit bleiben unverändert.
- Behoben: die Farbfelder der Himmelsmuster waren schwarz und zeigten ihre Farbe nicht.

## 1.0.3 (Mod 1.0.3)

- Neu: Profil-Import findet den NoRisk Client (Launcher V3: Datenbank, ältere profiles.json, eigener Spielordner, fertige NoRisk-Versionen), den ATLauncher und den Minecraft Launcher aus dem Microsoft Store.
- Besser: Profile der Modrinth App kommen mit Namen, Version und Loader; CurseForge auch unter Dokumente und bei sehr großen Packs.
- Behoben: OBI fragte nur ein einziges Mal nach alten Profilen, auch nach einer Neuinstallation nie wieder. Jetzt wird jedes neu gefundene Profil einmal angeboten.
- Bekannt: NoRisk-eigene Mods und Cosmetics lassen sich nicht übernehmen.

## 1.0.2 (Mod 1.0.2)

- Neu: 18 bewegte Himmelsmuster (Energienetz, Lichtfäden, Neon-Zellen, Waben, Neon-Gitter, Seide, Blitze, Wirbel, Rauch, Zeichenregen, Lichtpunkte, Kristall, Wellenringe, Mandala, Schaltkreis, Funkenflug, Lichtsäulen, Lichttunnel), bis zu zwei übereinander, mit Farben, Dichte, Tempo und Stärke. 14 neue fertige Himmel.
- Besser: die Himmel-KI nutzt die Muster und baut bei offenen Wünschen nicht mehr immer dasselbe.
- Neu: das Bild im KI-Chat bleibt, bis man es entfernt, auch beim Wechsel zu Items, Skin und Himmel. Die KI kennt die letzten Wünsche und versteht "den anderen", "größer" oder "ohne Hut". Bilder lassen sich auch mit Strg+V einfügen.
- Neu (Premium): die KI verändert das Bild selbst oder malt ein neues Motiv; die letzte Änderung lässt sich zurücknehmen. Zählt zusätzlich als 5 Anfragen.
- Besser: mehrere Figuren aus einem Bild auf verschiedene Items; die KI bekommt das Bild schärfer.
- Behoben: zweizeilige Namen bei den fertigen Himmeln waren abgeschnitten.

## 1.0.1 (Mod 1.0.1)

- Behoben: "Mit Minecraft-Konto verknüpfen" im OBI-Chat schlug immer fehl, darum fehlten die Rollen. Mojang beantwortet keine Anfragen von Cloudflare; der Launcher bringt jetzt das von Mojang unterschriebene Profil mit, der Server prüft die Unterschrift.
- Neu: Klick auf einen Freund zeigt "In Party einladen" (Lobby, Pausenmenü und Launcher) oder den Grund, warum es gerade nicht geht. Aus dem Launcher geht es, während das eigene Spiel läuft.
- Besser: Cosmetics anderer OBI-Spieler kommen nach einer Begegnung in etwa 10 statt bis zu 45 Sekunden und auch auf Servern mit eigenen Spieler-Nummern (Suche über den von Mojang unterschriebenen Namen). Nach einem Fehler wird schneller wieder gefragt, Ergebnis und Fehler stehen im Protokoll.
- Neu: bei Freunden mit einem älteren OBI steht "Braucht noch das Update".

## 1.0.0 (Mod 1.0.0)

- Neu: Bild an die KI geben ("Bild dazu" bei Items, Skin, Himmel und den anderen KI-Bereichen). Die KI sagt, wo die Figur steht, der Launcher schneidet sie aus den echten Pixeln aus: als Totem und andere flache Items (64x64), als Blockseite, als Figur am Himmel (Groesse, in jede Richtung) oder als Vorlage fuer Skin und Waffen. Das Bild wird verkleinert und geht nur beim Anhaengen an OpenAI.
- Neu: "Selbst pixeln" fuer Items, Waffen und Skin mit Stift, Radierer, Fuellen, Pipette und "Bild uebernehmen".
- Neu: Waffen und Werkzeuge bei den Items (Schwerter, Aexte, Spitzhacken, Schaufeln, Speere, Streitkolben, Dreizack, Armbrust).
- Neu: Spieler mit OBI sehen gegenseitig ihre Cosmetics; in der Tab-Liste steht OBI vor ihrem Namen.
- Neu: Rollen Erfinder und Beta-Tester im OBI-Chat und in der Tab-Liste. Der Erfinder ernennt Beta-Tester im Launcher unter Community, Rollen.
- Behoben: die Beschriftung "Farbe 2" bei den Items stand neben dem Kasten.
## 0.0.41 (Mod 0.13.1)

- Launcher und Spiel verbinden zur Webseite: im Tarif-Fenster "Premium holen" und "Was ist Premium?", im Markt im Spiel oeffnen Premium und Token-Pakete die Kaufseite (nur Seiten der OBI-Webseite).

- Webseite: Stripe-Zahlung direkt auf der Kaufseite (Embedded Checkout, Managed Payments); Bewertungen sofort sichtbar; neue Seite "Neu" mit allen Updates; Download-Knopf und Pruefsumme folgen automatisch der neuesten Version (publish-update.ps1 laedt die Webseite mit hoch).

- Webseite: neue Kasse im Zwei-Spalten-Stil; Bezahlen ueber Stripe Checkout (Karte, PayPal, Apple/Google Pay), sobald der Schluessel mit scripts/stripe-einrichten.ps1 hinterlegt ist. Server und Webseite laufen unter obiclient.workers.dev.

- Neu: 15 eigene Item-Stile (Klar, Glas, Glühen, Carbon, Waben, Marmor, Tarnung, Punkte, Schuppen, Nordlicht, Plasma, Zweiteilig, Glut, Chrom, Retro) und 12 Farbpaare. Fremde Texture-Packs werden nicht kopiert; frei lizenzierte Packs mit passenden Items gab es nicht.

- Behoben: riesige Häkchen im Fenster "Alte Profile mitnehmen" (Checkboxen bekamen die Größe von Textfeldern).

## 0.0.40 (Mod 0.13.0)

- Neu: Item-Designs (OBI Premium). 30 Items (Kristall, Totem, Anker, Obsidian, Glowstone, Rüstungen, Herzen …) mit 29 Stilen, 32 Farbpaaren und eigenen Farben, einstellbar im Launcher unter "Items" und im Spiel. Ohne Premium darf man alles ansehen. Gemalt wird aus den eigenen Minecraft-Texturen des Spielers; es wird nichts von Mojang mitgeliefert.
- Neu: "Deine Mods" im OBI-Menü zeigt die Mods des Profils mit Bild, Beschreibung und Schalter (gilt ab dem nächsten Start) und öffnet ihre Einstellungen.
- KI: plant zuerst alle Wünsche und eine Idee, bevor sie baut. Dazu eine KI für die Items. Beides braucht den neuen Stand des KI-Servers.
- Behoben: ein volles Outfit kostet rund ein Drittel weniger FPS (Test: 584 auf 762), Meldungen des Markts erscheinen im OBI-Menü, gesperrtes "Replays" und leere Design-Reiter "HUD"/"Sounds" sind weg.

## 0.0.39 (Mod 0.12.6)

- Neu: OBI Pass in der Lobby (ersetzt die gesperrte „Statistik“). Spielzeit und Aufgaben bringen Punkte, 30 Level je 30 Tage geben zusammen 270 Tokens. Nur nach „Konto verbinden“.
- Behoben: Anmeldung im Browser zeigte „400 Bad Request“, wenn ein alter Anmelde-Tab antwortete oder der Computer localhost über IPv6 auflöst. Alte Tabs brechen die Anmeldung nicht mehr ab.
- Behoben: 3D-Modelle wurden für jedes Item neu gelesen, jetzt einmal. Das spart Speicher und Ladezeit.

## 0.0.38 (Mod 0.12.5) · Testversion, nur lokal gebaut

- Neue Preise: Cosmetics 100 bis 1000 Tokens (etwa 1 bis 9,99 €), ganze Outfits 1000 bis 3000, kleine Outfits nie teurer als ihre Teile.

## 0.0.37 (Mod 0.12.4) · Testversion, nur lokal gebaut

- Neue Preise: Cosmetics 140 bis 790 Tokens, ganze Outfits höchstens 990 (9,90 €), Premium 4,99 € für 30 Tage.

## 0.0.36 (Mod 0.12.3) · Testversion, nur lokal gebaut

- Deutlich billiger: ein Cosmetic kostet höchstens 300 Tokens (2,99 €), Outfits sind 40 % billiger als einzeln, Premium kostet 2,99 € für 30 Tage.
- Webseite: Scroll-Geschichte, Sprünge, fliegende Cosmetics, Seiten für Bewertungen, Malware-Prüfung, Kauf und Einlösen.
- Server: Schlüsselkauf mit PayPal (geschlossen, bis PAYPAL_ID und PAYPAL_SECRET hinterlegt sind) und Bewertungen mit Freigabe.

## Webseite (apps/website), noch nicht online

- Startseite, Cosmetics-Shop und Premium-Seite auf Deutsch und Englisch. Alle 818 Cosmetics lassen sich in 3D an einer drehbaren Figur kombinieren, auch mit dem eigenen Skin. Bezahlen ist als „Bald verfügbar“ gesperrt.

## 0.0.35 (Mod 0.12.2) · Testversion, nur lokal gebaut

- OBI Premium umfasst jetzt 236 Cosmetics statt 300, davon 17 Flügel. Der Rest kostet Tokens.

## 0.0.34 (Mod 0.12.1) · Testversion, nur lokal gebaut

- Cosmetics sind viel billiger: ein einzelnes kostet jetzt 100 bis 800 Tokens, also höchstens etwa 7,99 € (vorher bis 22 €).

## 0.0.33 (Mod 0.12.0) · Testversion, nur lokal gebaut

- Bezahlsystem für die Garderobe: 23 Cosmetics sind gratis, 300 gehören zu OBI Premium, 451 kosten Tokens (300 bis 2.200, 100 Tokens sind etwa 1 €). Ganze Outfits kosten 25 % weniger als ihre Teile einzeln.
- Alles lässt sich in der Lobby und im OBI-Menü anprobieren, bevor man kauft. Kaufen fragt einmal nach.
- „Markt“ in der Seitenleiste: Token-Stand, OBI Premium, Token-Pakete (Bezahlen noch gesperrt, kommt mit der Webseite) und Codes einlösen. Auch der Premium-Schlüssel aus dem Launcher gilt dort.
- Käufe liegen auf dem OBI-Server (services/social-worker, seit 11.12.2026 online) und gehören zum Minecraft-Konto.

## 0.0.32 (Mod 0.11.0) · Testversion, nur lokal gebaut

- Garderobe in der Seitenleiste ist freigeschaltet: 818 Cosmetics in 13 Bereichen (Outfits, Flügel, Heiligenscheine, Kopf, Gesicht, Hals, Umhänge, Rücken, Schultern, Hände, Schuhe, Begleiter, Auren). Alles ist animiert, liegt auf deinem Spieler, im Inventar, in der Lobby und im Escape-Menü. Nur du siehst es.
- Suchfeld über alle Bereiche, „Zufall“, ganze Outfits mit einem Klick, auch im OBI-Menü im Spiel.
- Freunde sind jetzt deine Microsoft-Freunde: Wer in OBI hinzugefügt wird, wird auch dein Microsoft-Freund. Eine eigene OBI-Liste gibt es nicht mehr.
- AI Studio: Jeder Bereich hat seine passende KI mit eigenen Regeln und eigenem Modell, neu sind Tool-Animationen und Blockumrandungen per KI. Braucht den neuen KI-Server (noch nicht hochgeladen).

## 0.0.31 (Mod 0.10.0) · Testversion, nur lokal gebaut

- OBI-Menü im Spiel neu: Seitenleiste, Reiter mit Anzahl, Suche durch Tippen, Sortierung, große Karten mit Symbolen und farbigem Streifen, Himmel als kleine Bilder, Designs als 3D-Vorschau mit deinem Namen.
- Die Oberfläche aus dem Launcher (Obsidian, Carbon, Nebula, Crystal, Block, Kontrast) und die Akzentfarbe gelten jetzt auch in Minecraft: Startbildschirm, Escape-Menü und OBI-Menü.
- Freunde: Liste in der Lobby, im Escape-Menü und im Launcher (Community, Freunde) mit Status und Server, hinzufügen per Name, Microsoft-Freunde auf Wunsch. Standardmäßig aus.
- Party bis vier Spieler: Skins fallen in die Lobby und klatschen ab, die Einzelspielerwelt des Leiters öffnet für die Party (Tunnel über services/social-worker).
- News in der Lobby und im Launcher: Minecraft-Versionen, Snapshots und OBI-Updates.
- Neuer Ladebildschirm beim Spielstart, ruhiger Zoom in die Lobby, der Kopf schaut richtig zum Mauszeiger, Loadout mit deinen Namen und Vorschau.

## 0.0.30 (Mod 0.9.0) · Testversion, nur lokal gebaut

### Neue Lobby, neues Escape-Menü, neuer Ladebildschirm
- Lobby statt altem Hauptmenü: Leiste links, dein Skin, Loadout mit drehender Waffe, Umhang und Fadenkreuz, Spielen-Knopf mit der zuletzt gespielten Welt. Alles weich gerundet (eigene Shader) und animiert, in deiner Launcher-Farbe.
- Sechs Designs mit lebendem Licht: Polarlicht (Amethyst), Sonnenstrahlen und Sand (Dunes), Schnee (Alpine), Glühwürmchen (Golden Hour), Luftblasen (Ocean), Glut (Obsidian). Wechseln per Klick in der Lobby. Videos und Live-Szene sind dafür aus; der Schalter im Studio ist weg.
- Knopf „Minecraft-Menü“ neben dem Namen, von dort führt „OBI-Menü“ zurück. Chat und Himmel sitzen oben rechts.
- Escape-Menü mit derselben Leiste, deiner Figur und einer Leistungsanzeige. Neu: Seite „Welt-Einstellungen“ (Spielmodus, Schwierigkeit, Befehle, Schwierigkeit sperren, LAN) für deine eigene Welt.
- Das Bild auf der Welt-Karte wird bei jeder Pause neu aufgenommen.
- Ladebildschirm beim Betreten einer Welt: unscharfes Design, OBI-Logo im drehenden Lichtring, echter Fortschritt, Tipps.
- Noch gesperrt und so gekennzeichnet: Garderobe, Markt, Freunde, Statistik, News, Replays, online hosten.

## 0.0.29 (Mod 0.8.6) · Testversion, nur lokal gebaut

### Live-Szene statt Video im OBI-Hauptmenü (zuerst Amethyst)
- Hinter dem Hauptmenü läuft jetzt eine echte kleine Kopie deiner OBI-Welt im Spiel, kein Video mehr. Die Kamera fliegt genau den Weg, den du in Flashback gesetzt hast, mit derselben weichen Kurve.
- Dein Spieler ist die echte 3D-Figur mit deinem OBI-Skin (oder deinem Minecraft-Skin) und macht genau, was du in der Aufnahme gemacht hast: laufen, mit der Elytra gleiten, schwimmen, schleichen, im Boot paddeln. Arme und Beine bewegen sich wie im Spiel, der Blick ist leicht geglättet.
- Am Ende bleibt er stehen und dreht den Kopf zur Maus. Zeigst du auf ihn, schaut er dich an.
- Während die Welt lädt (etwa 3 Sekunden), steht das bisherige Standbild da und blendet weich in die Live-Szene über. Kein Ladebildschirm, das Menü bleibt bedienbar. Einzelspieler, Mehrspieler, Realms und Beenden schließen die Szenen-Welt vorher still.
- Mit Shader (Iris) sieht die Szene aus wie in deinen Aufnahmen. In der Szene zeigt das Spiel höchstens 12 Chunks weit, deine Sichtweite bleibt unverändert.
- Neuer Schalter im Studio unter „Menüs im Spiel“: „Live-Szene im Hauptmenü“. Aus: ruhiges Standbild. OBI-Look aus: normales Minecraft-Menü.
- Die Szenen (zusammen etwa 22 MB) ersetzen die Videos (196 MB). Gebaut aus deinen Flashback-Aufnahmen und der Welt „Neue Welt“ mit scripts/scenes/build-scenes.mjs.

## 0.0.28 (Mod 0.8.5) · Testversion, nur lokal gebaut

### Deine Videos als Hintergrund im OBI-Hauptmenü
- Jede OBI-Welt hat jetzt dein eigenes Video als Hintergrund: Amethyst, Dunes, Alpine, Golden Hour, Ocean und Obsidian. Erst fliegt die Kamera in die Szene, dann bleibt sie stehen und die Szene läuft ohne sichtbare Naht in Schleife weiter.
- Dein aktueller Skin ersetzt den grünen Spieler aus deinen Aufnahmen: Er läuft genau seinen Weg, Bild für Bild, schon während der Kamerafahrt, in die Richtung, in die er läuft, und bleibt am Ende an derselben Stelle stehen. Wechselst du den Skin im Launcher, spielt beim nächsten Start der neue Skin mit.
- Der grüne Spieler wird aus jedem Bild herausgerechnet, sein echter Schatten bleibt in der Szene. Unter Wasser (Ocean) wird er trotz der blauen Färbung erkannt.
- Namensschilder waren in keinem der Videos zu sehen.
- Das Video kommt mit dem Launcher und wird beim Spielstart nur kopiert, wenn das OBI-Hauptmenü an ist und das Profil Fabric 1.21.11 nutzt.

## 0.0.27 (Mod 0.8.4) · Testversion, nur lokal gebaut

### Umhang aus Stoff
- Dein OBI-Umhang ist kein steifes Brett mehr, sondern weicher Stoff aus 16 Streifen. Er folgt Minecrafts eigener Umhang-Bewegung beim Laufen, Fallen und Drehen, der untere Teil schwingt etwas verzögert nach und beim Laufen läuft eine leichte Welle durch den Stoff.
- Gilt nur für deinen eigenen Spieler mit OBI-Umhang. Mit Elytra bleibt alles wie bei Minecraft.

## 0.0.26 (Mod 0.8.3) · Testversion, nur lokal gebaut

### OBI-Menü im Spiel, jetzt flüssig
- Das Fenster blendet weich ein und aus und wächst dabei leicht auf, statt hart zu erscheinen.
- Die Markierung in der Seitenleiste und unter den Reitern gleitet zur neuen Auswahl. Die Reiter zeigen, wie viele Mods darin sind.
- Die Karten kommen nacheinander herein, heben sich beim Überfahren an und zeigen oben links ein Zahnrad. Die Farbleiste unten wechselt weich zwischen An und Aus. Scrollen läuft weich nach.
- Zahnrad oder eine noch nicht eingerichtete Karte öffnet eine Detailseite: großes Symbol, Beschreibung, Schalter „Aktiv“ und wo du die Funktion im Launcher gestaltest.
- Suche oben rechts, Schließen mit ✕, Hinweise erscheinen als kleines dunkles Glasschild statt als Minecraft-Tooltip.

### Hauptmenü
- Beim ersten Öffnen fährt die Kamera in das Titelbild: Es blendet aus Schwarz auf, ist erst unscharf wie bei einer Kamera und wird beim Heranfahren scharf.
## 0.0.25 (Mod 0.8.2) · Testversion, nur lokal gebaut

### OBI-Menü im Spiel (neu)
- Rechts-Shift (oder der neue Knopf „OBI-Menü“ oben links im Pausemenü) öffnet ein OBI-Fenster nach OneClient-Vorbild: links eine Seitenleiste mit Suche, Mods, Himmel, Designs, Optionen und deinem Namen, rechts die Seite.
- „Mods“ zeigt jede OBI-Funktion als Karte (Himmel, Fadenkreuz, Blockumrandung, Schlag-Animation, Inspizieren, Waffe am Rücken, Umhang, Flügel, Krone, 3D-Skin, Sprungkreise, Schrittspuren, OBI-Hauptmenü). Ein Klick schaltet sie sofort an oder aus, auch beim nächsten Start. Was du im Launcher noch nicht eingerichtet hast, ist ausgegraut und sagt, wo du es erstellst.
- „Himmel“ und „Designs“ wechseln zwischen deinen gespeicherten Himmeln und Waffen-Designs direkt im Spiel.

### Essential
- Ist die Mod Essential installiert, liegen ihre Seitenleisten (Spielerfigur, Garderobe, Social) nicht mehr über dem OBI-Hauptmenü. Dafür nutzt OBI Essentials eigene Einstellung „Menü aus“, aber nur solange das OBI-Hauptmenü offen ist. Im Pausemenü und überall sonst ist Essential wie gewohnt da, deine Essential-Einstellung bleibt unverändert.

### Start und Hauptmenü
- Beim Laden von Minecraft erscheint kein Mojang-Bild mehr: Logo, roter Hintergrund und Mojang-Balken sind abgeschaltet. Stattdessen füllt sich unter dem OBI-Logo ein Ladebalken von links nach rechts.
- Dein Charakter kommt jetzt manchmal anders ins Menü: Er fällt vom Himmel, landet in der Hocke auf den Füßen und winkt. Sonst läuft er wie bisher von rechts herein.

### Fadenkreuz
- Neuer Schalter „Glatt“: echte Rundungen und weiche Kanten statt Pixel-Treppen. Neue Formen „Ring“ und „Keins“ (Fadenkreuz ganz weg).
- Die KI versteht „ohne Pixel“, „rund“, „Kreis mit Punkt“ und „ganz weg“. (Gilt für die KI erst, wenn der KI-Server neu hochgeladen ist.)

## 0.0.24 (Mod 0.8.1) · Testversion, nur lokal gebaut

### Hauptmenü im Spiel
- Klickst du auf DESIGN, CHAT oder SKY, fällt zuerst eine Schnur aus dem Griff des Kastens. Dein Charakter läuft darunter, greift sie und zieht den Kasten gerade nach unten auf. Danach geht er zurück an seinen Platz.
- Der Stuhl ist jetzt ein echter Klappstuhl: Er wird zusammengeklappt abgestellt, die Beine schwenken wie eine Schere auseinander, Sitz und Lehne klappen auf, dann schiebt er ihn unter sich.
- Die Himmel-Vorschaubilder im SKY-Kasten sind größer und scharf: Farbverlauf bis zum Horizont, Sterne und Mond bei Nacht, Sonne am Tag, Nordlichter als Band und eine Hügelkette.

### Launcher
- Die Leiste im AI Studio bricht bei kleinen Fenstern in eine zweite Zeile um, statt abgeschnitten zu werden.
- Meldungen wie „Minecraft beendet“ werden nicht mehr halb abgeschnitten.
- „Allgemein“ steht in der Community nur noch einmal in der Liste.
- Die Community-Seitenleiste und die Regeln bleiben in ihren Karten, auch bei kleinen Fenstern. Meldungen erscheinen unten rechts und verdecken keine Überschrift mehr.
- Die Studio-Leiste bleibt in einer Zeile (bei kleinen Fenstern kompakter). Der farbige 1-Pixel-Rand, den Windows 11 um das Fenster zeichnet, ist weg.

### Community
- Der Wortfilter erkennt rassistische Beleidigungen jetzt auch abgekürzt, mit Zahlen, mit Leerzeichen oder Punkten dazwischen. „Nigeria“, „night“ oder „negative“ bleiben erlaubt. Gilt live erst, wenn der Community-Server hochgeladen ist.
- Chatnamen mit „s“ werden nicht mehr verstümmelt, und beim Beitreten werden nur 6-stellige Codes angenommen.

## 0.0.23 (Mod 0.8.0) · Testversion, nur lokal gebaut

### Behoben
- Lila Bildschirm beim Spielstart: Ein fehlendes Symbol im Startknopf ließ die ganze Oberfläche abstürzen, sobald gestartet wurde. Behoben, und ab jetzt zeigt OBI bei so einem Fehler eine Meldung mit „OBI neu laden“ statt eines leeren Fensters.
- Tool-Animationen: Die Beispielwaffe saß außerhalb der Vorschau. Jetzt ist sie ganz zu sehen, und die Vorschau füllt den Kasten.
- Bilder aus dem Studio (blob-Vorschauen) werden in der Desktop-App nicht mehr blockiert.

### Skins in 3D
- Die zweite Skin-Schicht steht in der Vorschau als echte 3D-Pixel ab (Knopf „3D-Layer an/aus“).
- „3D-Layer im Spiel“ installiert die freie Mod „3D Skin Layers“ (Modrinth, mit Hash-Prüfung) in dein aktives Fabric-Profil. Dann stehen die Pixel auch im Spiel ab.

### Hauptmenü im Spiel
- Rechts hängen drei eingeklappte Glaskästen: DESIGN, CHAT und SKY. Klickst du einen an, greift dein Spieler hoch, zieht ihn herunter und er klappt auf.
- DESIGN: alle deine 3D-Designs, sortiert nach Werkzeug (Messer & Schwerter, Spitzhacke, Axt, Schaufel, Streitkolben, Speer, Bogen). Ein Klick setzt das Design für alle Stufen dieses Werkzeugs.
- SKY: jeder gespeicherte Himmel mit kleinem Vorschaubild seiner Farben.
- CHAT: zwischen dem allgemeinen Chat und deinen eigenen Chats wechseln und schreiben.
- Lässt du ihn eine Weile in Ruhe, klappt er einen Stuhl aus, setzt sich und streckt sich, winkt oder schaut sich ab und zu um.
- Der eigene Klick-Sound ist weg, es klingt wieder wie Minecraft.

### Community
- Ein allgemeiner Chat für alle (kann man nicht verlassen, Slow-Mode 15 Sekunden nur dort).
- „Erstellen“: eigener Chat mit Name und Slow-Mode (0 bis 30 Sekunden), du bekommst einen kurzen Code mit 6 Zeichen für deine Freunde. „Beitreten“: Code eingeben.
- OBI-Bot: Wer Schimpfwörter, Links oder Spam schickt oder von mehreren Spielern gemeldet wird, wird stummgeschaltet: erst 30 Minuten, dann 2 Stunden, 12 Stunden, 3 Tage, 7 Tage, danach dauerhaft. Verstöße verfallen nach 30 Tagen.
- Der Server-Teil (Cloudflare) ist fertig, aber noch nicht hochgeladen: bis dahin zeigt der Chat das alte Verhalten.

### AI Studio
- Effekte, Sound und HUD sind aus dem Studio entfernt.

## 0.0.22 (Mod 0.7.3) · Testversion, nur lokal gebaut

### Studio: Waffen & Tools aufgeräumt
- Oben eine Leiste mit allen sieben Werkzeugen (Messer & Schwerter, Spitzhacke, Axt, Schaufel, Streitkolben, Speer, Bogen), jeweils mit deinem Design im Spiel. Darunter nur noch die Grundmodelle und gespeicherten Designs dieses Werkzeugs.
- Die doppelte Werkzeug-Leiste ist weg, es gibt ein einziges KI-Eingabefeld. An der Vorschau steht „Im Spiel aktiv“, wenn das Design gerade genutzt wird.

### Mods per Klick an und aus
- Aktive Mods haben einen farbigen Rand. Ein Klick auf die Zeile oder den Schalter schaltet die Mod aus: Der Rand verschwindet, der Schalter wird klein und grau. Ein weiterer Klick schaltet sie wieder ein.
- Technisch wird die Datei nur zu „.disabled“ umbenannt, nichts wird gelöscht. Gilt auch für Resourcepacks und Shader.

### Import mit Welten
- Der Import kopiert auf Wunsch auch deine Einzelspielerwelten. Vorher siehst du, wie viele es sind und wie groß sie zusammen sind. Die Originale bleiben unverändert, gleichnamige Welten werden nie vermischt („Name (2)“).
- Neu erkannt: OneClient-Profile. Ausgeschaltete Mods bleiben beim Import aus.

### Absturz? Automatisch reparieren
- Stürzt Minecraft ab, zeigt das Startfeld „Abgestürzt“ und den Knopf „Automatisch reparieren“. OBI liest die Ausgabe des letzten Starts und den neuesten Crash-Report und erkennt bekannte Ursachen: fehlende oder unpassende Mods, Mods für eine andere Version, kaputte Mod-Dateien, zu wenig Arbeitsspeicher und kaputtes oder falsches Java.
- Jede Reparatur ist ein eigener Knopf mit „Rückgängig“: Mod ausschalten, Arbeitsspeicher anpassen (nie über 60 % deines PCs) oder Mojangs eigenes Java nutzen. Was OBI nicht erkennt, sagt es ehrlich und ändert nichts.

## 0.0.21 (Mod 0.7.3) · Testversion, nur lokal gebaut

### Hauptmenü lebendiger und eigener
- Leben im Titelbild, passend zur Welt und im Bild verankert (treibt mit): Bei Golden Hour, Dünen und Alpen springen Fische aus dem Wasser, mit Spritzern und Wellenringen, ab und zu zieht ein Vogelschwarm vorbei. Im Ozean schwimmen Fischschwärme und Blasen steigen auf, bei Amethyst funkeln Kristalle, bei Obsidian steigen Funken auf. Nichts davon liegt hinter dem Menü links.
- Knöpfe, Häkchen, Logo-Schrift, Chat-Namen und Ladebalken nehmen die Farbe deiner Welt aus dem Launcher an.
- Eigener, weicher Klick-Sound statt des Minecraft-Klicks (im OBI-Menü).
- Panel mit drei Bereichen: Himmel, Schwert, Chat. Unter „Schwert“ wählst du eines deiner 3D-Schwerter aus dem Studio (oder das Minecraft-Schwert). Es gilt sofort für alle Schwerter, nur in deiner Hand, und der Launcher übernimmt die Wahl beim nächsten Start.
- Laden überblendet: „Welt wird gespeichert“, Fortschrittsanzeigen und das Nachladen der Designs zeigen den OBI-Ladebildschirm statt der Minecraft-Ansicht.
- Menü bis 240 FPS statt der festen 60 von Minecraft (deine FPS-Grenze gilt weiterhin).

### Schnellerer Start
- Standard-Startoptionen für Java: Der Speicher startet mit der halben Größe statt klein (weniger Pausen beim Laden), G1 ist auf kurze Pausen eingestellt. Wer im Profil einen eigenen Garbage Collector setzt, behält volle Kontrolle. Den Gewinn habe ich noch nicht an einem echten Spielstart gemessen.

### Intern
- Spieltests laufen auf dem Zweitmonitor, ohne Fokus zu nehmen und mit niedriger Priorität (scripts/run-gametest.ps1).

## 0.0.20 (Mod 0.7.2) · Testversion, nur lokal gebaut

### Hauptmenü überarbeitet (dein Feedback zu 0.0.19)
- Neue Schrift: Instrument Sans, dieselbe wie im Launcher (eigene Bitmap-Schrift im Mod, SIL Open Font License), normal und halbfett, mit engem Buchstabenabstand.
- Alles kleiner: schmale Knöpfe ohne Glasrahmen (Einzelspieler violett, Mehrspieler und Realms dunkel), Optionen, Sprache, Bedienhilfen und Beenden als kleine Textlinks unten links. Logo klein oben links.
- „Weiterspielen“ zeigt nur noch deine letzten Einzelspielerwelten (bis zu drei), keine Server.
- Version und Copyright als winzige Zeile in der Ecke.
- Bewegter Hintergrund: Dein Titelbild treibt langsam (sub-pixelgenau, ohne Ruckeln), das Milchglas des Panels bewegt sich mit.
- Dein echter Spieler als 3D-Modell mit deinem aktuellen Skin (OBI-Skin, sonst Minecraft-Skin): Er läuft von rechts herein und schaut dabei in Laufrichtung, dreht sich um, greift die Schnur und zieht das OBI-Panel herunter, lässt los, dreht sich zu dir und folgt danach mit dem Kopf deiner Maus.
- OBI-Panel rechts mit zwei Bereichen: „Designs“ schaltet deine gespeicherten Himmel um (wirkt sofort im Spiel und bleibt beim nächsten Start aus dem Launcher), „Chat“ zeigt den OBI-Chat live. Schreiben geht, wenn du im Launcher dem Chat beigetreten bist (Slow-Mode wie im Launcher). Waffen, Cape und Skin folgen im nächsten Update und sind so gekennzeichnet.
- Spieltests öffnen sich auf dem Zweitmonitor.

## 0.0.19 (Mod 0.7.1) · Testversion, nur lokal gebaut

### Neues Hauptmenü im Spiel (Liquid Glass)
- Das OBI-Hauptmenü ersetzt den Minecraft-Titelbildschirm komplett: eine Milchglas-Leiste links mit OBI-Logo, Einzelspieler (hervorgehoben), Mehrspieler, Realms, Mods (falls Mod Menu installiert ist), Sprache, Bedienhilfen, Optionen und Beenden.
- Echtes Milchglas: Hinter jeder Fläche liegt eine weichgezeichnete, etwas farbkräftigere Kopie deines Titelbilds, dazu Lichtkante, Glanz oben, weicher Schatten und runde Ecken in echter Bildschirmauflösung.
- „Weiterspielen“-Karte oben rechts: deine zuletzt gespielte Welt und deine ersten zwei Server, ein Klick und du bist drin. Welten mit Warnungen (Backup, ältere Version) öffnen sicherheitshalber die Weltauswahl.
- Beim Öffnen gleiten Leiste, Knöpfe und Karte nacheinander herein, unter der Maus hebt sich ein Knopf leicht an. Danach steht alles still, das Menü kostet neben dem Spiel nichts.
- Dein Skin im Boot (oder schwimmend, laufend) bleibt im Bild, die Versionszeile sitzt jetzt unten neben der Leiste und verdeckt ihn nicht.
- Mit dem Menü-Schalter im Studio (Effekte) kommt der normale Minecraft-Bildschirm zurück.

## 0.0.18 (Mod 0.7.0) · Testversion, nur lokal gebaut

### Im Spiel
- Neue Start-Animation: Das OBI-Logo landet mit leichtem Schwung, ein Facetten-Ring blitzt auf, „OBI CLIENT“ erscheint Buchstabe für Buchstabe, darunter wächst eine Ladelinie von der Mitte aus. Im Hintergrund ziehen Obsidian-Facetten und Funken. Am Ende gleitet das Logo nach oben, und das Titelbild kommt durch. Eigene Gestaltung; die Poly-Mods dienten nur als Anschauung.
- Beim Betreten einer Welt erscheint statt des Erdbodens das OBI-Logo mit Ladelinie über deinem Titelbild (Portale bleiben normal).
- Die Start-Animation springt nicht mehr, wenn das Spiel beim Laden kurz hängt: Sie wird in dem Moment nur langsamer.
- Titelbild mit Leben: Dein aktueller Skin (der OBI-Skin, den du trägst, sonst dein Minecraft-Skin) kommt passend zur Welt herein. Auf Wasser rudert er im Boot heran, mit Kielwasser und Spiegelung; im Ozean schwimmt er, in Amethyst und Obsidian läuft er. Danach bleibt er da und schaukelt leicht.
- Eigenes Hauptmenü: OBI-Logo und alle Knöpfe in einer Spalte links (Einzelspieler, Mehrspieler, Realms, Knöpfe anderer Mods, Optionen, Beenden), kleine Symbol-Knöpfe darunter. Minecraft-Logo und Spruch sind weg. Jeder Knopf macht weiter dasselbe.

### AI Studio
- „Dein Set im Spiel“: Für jedes Werkzeug (Messer & Schwerter, Spitzhacke, Axt, Schaufel, Streitkolben, Speer, Bogen) gibt es ein eigenes Design. Die Kacheln zeigen, welches gerade aktiv ist, ein Klick öffnet es oder startet ein neues.
- Fadenkreuz „Exakt“: Größe, Abstand und Dicke in echten Bildschirmpixeln, bis hinunter zum 1-Pixel-Punkt; ab Dicke 4 ist der Punkt rund. Die KI versteht „minimaler Punkt“, „winzig“ und „präzise“.
- Tool-Animationen: Video ablegen funktioniert jetzt im Launcher (das Fenster hatte abgelegte Dateien abgefangen). Videos ohne Dateityp werden an der Endung erkannt, hängende Videos brechen nicht mehr ab.

### Profile
- Importierte Profile heißen jetzt lesbar, zum Beispiel „Lunar · 3 World“ statt „Lunar · 3-world“.

## 0.0.17 · veröffentlicht 07.12.2026

### Community
- Neue öffentliche OBI Lobby für alle OBI-Spieler (Cloudflare, kostenlos): ohne eigenen Server landest du automatisch dort. Slow-Mode 15 Sekunden, Wortfilter, Melden und Stummschalten wie gehabt.
- „Eigenen Community-Server erstellen“: legt einen privaten Raum mit eigener Adresse an (Slow-Mode 3 Sekunden). Adresse kopieren, Freunde tragen sie ein und ihr chattet unter euch.

## 0.0.16 (Mod 0.6.9) · veröffentlicht 07.12.2026

### Designs wirken im Spiel
- „Im Spiel nutzen“ greift jetzt auch mit einem Vanilla-Profil auf 1.21.11: OBI startet es automatisch mit Fabric (nur wenn keine fremden Mods im Ordner liegen), damit Waffen, Himmel, Skin und Effekte wirklich im Spiel erscheinen. Bei anderen Versionen zeigt das AI Studio einen ehrlichen Hinweis.
- Die KI wechselt sauber das Thema: Nennst du ein neues Modell oder eine Lackierung („Butterfly Regenbogen“ nach „Karambit lila“), gewinnen deine Worte.

### Profile importieren, Profilbilder
- Import kopiert jetzt Mods, Shader, Resourcepacks, Einstellungen (options.txt), Serverliste und Mod-Configs in ein eigenes OBI-Profil. Version wird aus den Mods erkannt, Cheat-Clients (z. B. Wurst) bleiben draußen, Welten bleiben im alten Ordner.
- Jedes Profil bekommt ein eigenes echtes Minecraft-Bild, die Version lässt sich direkt an der Profilkarte wechseln.

### AI Studio
- „Tool-Animationen“ (vorher Animationen): Vorschau mit Beispielwaffe (Katana, Axt, Karambit, Schwert, Hammer), Inspect und Schlag abspielbar, neue Inspects Hochhalten und Wirbeln, KI baut eigene Inspect-Spuren, Video ablegen baut die Bewegung grob nach (lokal).
- Effekte und Blockumrandung haben jeweils ein eigenes Vorschaubild.
- 16 fertige Himmel, neu u. a. Silber-Wischpalette, Kirschblüten-Dämmerung, Blutmond, Tiefsee-Leuchten, Smaragd-Galaxie.
- Katana und Äxte werden beim Inspect hochgeworfen und gedreht.
- Sound-Bereich einfacher: Schnell-Knöpfe (tiefer, höher, kürzer, länger, härter, weicher, lauter, leiser), Klang-Schichten nur noch im Profi-Teil.

### Im Spiel
- OBI-Ladebildschirm beim Spielstart: Logo dreht sich dreimal, Ladebalken darunter.
- Titelbildschirm zeigt deine gewählte OBI-Welt (Amethyst, Dunes, Alpine, Golden Hour, Ocean, Obsidian) mit deinem Skin, der dort auf einem Block sitzt. Im Spieltest (Round7) geprüft.

## 0.0.15 (Mod 0.6.8) · veröffentlicht 06.12.2026

### Menüs im Spiel
- Neuer OBI-Look für Titelbildschirm und Menüs ohne Welt: ruhiger dunkler Verlauf statt Panorama, flache dunkle Knöpfe mit violettem Rand beim Drüberfahren (alle Knöpfe, auch Pausenmenü). Reine Optik, standardmäßig an, abschaltbar im Studio unter Effekte. Im Spieltest (Round6) geprüft.

### Start und Anmeldung
- Die Microsoft-Anmeldung wird beim Öffnen von OBI automatisch wiederhergestellt (Refresh-Token im Windows-Anmeldeinformationsspeicher), du musst dich nicht jedes Mal neu anmelden.
- Beim Spielstart erscheint auf dem Home-Bildschirm ein Startfeld mit Phase und Live-Logs von Launcher und Spiel (geheime Tokens geschwärzt), mit Kopieren-Knopf.

### Profile importieren
- Neuer Dialog „Profile aus anderen Clients importieren“ (Einstellungen und Profile): findet Profile aus Minecraft Launcher, Lunar Client, Prism, MultiMC, CurseForge und Modrinth App und übernimmt sie mit einem Klick. OBI liest dort nur und spielt im alten Ordner, Welten und Einstellungen bleiben, wo sie sind. Beim ersten Login fragt OBI einmal nach.

### Himmel
- Fertige Himmel stehen jetzt rechts neben der Vorschau als große, lesbare Karten (2 Spalten, Sterne bei Nachthimmeln).

## 0.0.14 (Mod 0.6.7) · veröffentlicht 06.12.2026

### Waffe auf dem Rücken
- Neuer Effekt: Dein bestes Schwert (sonst Streitkolben, Dreizack, Axt) aus der Hotbar hängt schräg auf dem Rücken, solange du etwas anderes hältst. Third Person, nur du siehst es. Im Studio unter Effekte, die KI versteht „Schwert auf dem Rücken“. Im Spieltest (Round5) von hinten und vorne geprüft.

### Coolere Inspects
- Hochwerfen, Hochhalten, Wirbeln und Klinge entlang schauen überarbeitet: kurzes Ausholen vor dem Wurf, höherer Wurf mit drei Drehungen, Nachfedern beim Fangen, Hochhalten endet mit einem Dreher. Im Spieltest geprüft, Launcher-Vorschau spielt dieselbe Spur.

## 0.0.13 (Mod 0.6.6) · veröffentlicht 06.12.2026


### Waffen-Fenster
- Übersichtlicher: oben nur Lackierung, Leuchten, Schlag- und Inspect-Animation. Form, Glanz, Griff, Größe, Haltung, Abnutzung, Details, Hand und Farben stecken unter „Mehr Einstellungen“ (eingeklappt). Feinheiten gehen weiter am schnellsten über den KI-Chat.

### Waffen-Animationen
- Zwei neue Inspect-Animationen nach den Referenzvideos (eigene Keyframes, nicht kopiert): „Hochhalten“ (Klinge aufrecht vor dir, beide Seiten zeigen) und „Wirbeln“ (zwei schnelle Drehungen mit ausgedrehtem Arm, Fangen mit Nachfedern). Launcher-Vorschau und Mod spielen dieselbe Spur (Java-Zwilling im Vitest geprüft), Rust-Prüfung, KI-Schema und Wunscherkennung („hochhalten“, „wirbeln“) ergänzt.
- Getestet: Vitest, Rust `cosmetics`, Mod-Tests. Winkel sind ein erster Entwurf, noch nicht im Spiel angesehen.

### Fadenkreuz
- Neuer Stil „T-Form“ (Kreuz ohne oberen Arm) in Launcher-Vorschau, Mod (`Crosshair.java`), Rust-Prüfung und KI-Schema.
- Fadenkreuz als Code teilen: „Code kopieren“ erzeugt `OBI-X1-…`, „Laden“ übernimmt einen eingefügten Code (geprüft und begrenzt wie jede Einstellung).
- Fix: Die Zusammenfassung stürzte bei einem eigenen Pixel-Fadenkreuz ab (fehlender Name).
- Getestet: Vitest 160, Rust `cosmetics`, Mod kompiliert. Im Spiel erst mit der nächsten Mod-Version; KI-Schema muss mit dem Worker neu ausgerollt werden.
### Himmel
- 8 fertige Himmel zum Anklicken (Polarlicht, Milchstraße, Kosmischer Nebel, Planetenhorizont, Silberstrom, Sonnenuntergang, Schwarzes Loch, Sternschnuppen), jeweils mit Farbvorschau. Der Himmel-Bereich ist dafür etwas kompakter (kleinere Vorschau, engerer Chat). Die Presets nutzen nur vorhandene Himmel-Bausteine, laufen also im Mod ohne Änderung. Vitest `skyPresets.test.ts`. Noch nicht im Spiel angesehen.

## 0.0.12 (Mod 0.6.5)

### Tarif und Premium
- Unten links über der Sprache steht jetzt dein Tarif (Free mit restlichen Anfragen, Premium oder unbegrenzt). Ein Klick öffnet ein kleines Fenster zum Einlösen oder Entfernen des Premium-Schlüssels. Im Studio steht statt der großen Premium-Karte nur noch eine schmale Zeile.
- KI-Server: Premium hat 300 KI-Anfragen pro 30 Tage und Schlüssel (`OBI_PREMIUM_PER_MONTH`), eine Websuche zählt als 10. Websuche nur noch mit Premium. Neue Owner-Schlüssel (`OBI_OWNER_TOKENS`) ohne Anfragelimit, nur das Tagesbudget gilt. Tagesbudget im Worker auf 0,18 $ (≈ 5 € im Monat).
- `scripts\premium-keys.ps1` erzeugt Premium- oder Owner-Schlüssel auf dem PC und lädt sie als Worker-Secret hoch.

### Planeten
- Glatter Rand statt Treppenkante (zusätzlicher Ausblend-Ring), mehr Auflösung am Planetenrand.
- Sterne, Sonne und Mond scheinen nicht mehr durch die Planeten und Himmelsobjekte: der Mod zeichnet Planeten, Objekte, Polarlicht und Sternschnuppen jetzt nach den Vanilla-Sternen (Vorschau gleich).

### Inspect-Animationen
- Neu: Doppel-Flip (Messer und Dolch werden hochgeworfen und mit kleinem Nachfedern gefangen), Klinge zeigen (Katana, Machete: den Blick die Schneide entlang, dann die andere Seite), Schulter (Äxte, Spitzhacken, Schaufeln, Streitkolben: auf die Schulter, Kopf zeigen, einmal im Griff drehen). Karambit-Fingerspin peitscht am Ende eine Drehung zurück.
- Werden automatisch passend zum Modell gewählt, auch für die KI und im Bereich Animationen.

## 0.0.11

### Echte Studio-KI und Premium
- Der Stichwort-Chat ist raus: jede Wunsch-Eingabe im Studio geht an die OBI-KI (gpt-6-luna über den OBI-KI-Server). Die Antwort der KI gilt, sie darf Grundmodell, freie Formen, exakte Farben (Hex) und eigene Animationen setzen. Ohne KI ändert das Studio nichts und sagt das ehrlich.
- Die KI antwortet jetzt auch in eigenen Worten und schlägt Unbekanntes im Web nach (z. B. „schwarzes Loch“), bevor sie baut. Abschaltbar am Server mit `OBI_AI_WEB=off`.
- Premium: ohne Premium 3 KI-Anfragen pro 2 Wochen (pro Installation, zusätzlich pro IP begrenzt), alle Regler und Handeinstellungen nur mit Premium. Fertige Skin-Looks bleiben frei. Premium-Schlüssel im Studio eintragen; der Server prüft ihn gegen `OBI_PREMIUM_TOKENS`.
- Skins: die KI malt jetzt eigene Muster (bis 16 Farben) auf Kopf, Körper, Arme und Beine statt nur Farben zu tauschen.

### Animationen
- Eigene Schlag-Animation pro Werkzeug: Äxte hacken (cleave), Schaufeln schaufeln (scoop), Streitkolben schmettern (smash); Messer, Karambit, Butterfly, Spitzhacke behalten ihre eigenen.
- Die KI kann komplett eigene Schlag- und Inspect-Animationen als Keyframes bauen (Vorschau und Mod).
- Vorschau: Knöpfe „Schlag“ und „Inspect“ mit Zeitlupe.
- Katana war falsch herum: Schneide und Krümmung zeigen jetzt nach vorn. Alle Modelle auf Ausrichtung geprüft.

### Effekte aufgeteilt
- Neue Studio-Bereiche „Animationen“ (Schlag, Inspect, Item-Position) und „Blockumrandung“ (neu: Verlauf, Herzschlag, Fackel-Flackern). Fadenkreuz und Cape haben eigene Bereiche, Effekte behält Flügel, Krone, Glanz, Sprung-Kreise, Schritt-Kacheln.

### Himmel
- Die KI kann echte Objekte an den Himmel setzen: schwarzes Loch (mit Schatten, Photonenring und Akkretionsscheibe), Galaxie, Komet, heller Stern. Bis 6, in Vorschau und Mod (gleiche Geometrie, per Test geprüft).
- Polarlicht links→rechts wurde vom Launcher bisher nicht an den Mod weitergegeben, jetzt schon.

### Im Spiel geprüft (Mod 0.6.3)
- Eigenes Pixel-Fadenkreuz, Polarlicht von links nach rechts, Cape mit eigenem Motiv und die KI-Banane als Schwert im echten Spiel getestet (Client-Gametest mit ONYX_ONLY=studio, Screenshots).
- Grafik-Preset repariert: Minecraft 1.21.11 speichert die Grafikstufe als `graphicsPreset:"fast"` statt der alten Zahl `graphicsMode`; dazu schreibt das Preset jetzt Blätter, Transparenz und Regenradius wie Minecrafts eigene Stufen.

### KI baut eigene Modelle
- „Banane als Schwert“, „Fisch als Axt“: die OBI-KI baut jetzt eigene 3D-Modelle aus bis zu 48 Formen (Kasten, Kugel, Zylinder, Kegel, Kapsel, Ring, gebogene Röhre) mit bis zu 5 Materialien in exakten Farben. Gehalten wird das Modell wie das gewählte Grundmodell; Vorschau, Export und Mod brauchen nichts Neues. Grenze 24.000 Dreiecke für die FPS.
- Das klassische Schwert ist aus „Waffen & Tools“ raus (alte gespeicherte Designs laden weiter).

### Himmel
- Die KI darf exakte Farben wählen: eigener Farbverlauf und exakte Polarlicht-Farben.
- Polarlicht-Farbverlauf jetzt auch von links nach rechts („pink zu grün von links nach rechts“), in Vorschau und Mod.
- „Himmel aus Foto“ neu: die KI baut den Himmel aus dem Foto nach (Verlauf, Polarlicht, Sterne …). Sie bekommt nur ein Raster aus 72 Durchschnittsfarben, nie das Foto. Das alte Panorama aus den echten Pixeln gibt es weiter per Knopf „Foto als Panorama“.

### Neue Studio-Bereiche
- Capes: eigener Bereich mit 3D-Spieler (dein Skin), der das Cape trägt. Hintergrund-Stile, zwei Farben und ein eigenes Pixel-Motiv (10 × 16), von der KI gemalt oder per Hand.
- Fadenkreuz: eigener Bereich mit großer Vorschau auf vier Hintergründen und echter Größe. Neu: eigenes Pixel-Fadenkreuz (15 × 15), von der KI gezeichnet („Herz in Rot“) oder per Hand. Mod zeichnet es (nur Optik, keine Zielhilfe).
- Sound: Soundeffekte per KI oder per Hand aus OBIs eigenem Synthesizer (bis 4 Schichten, Filter, Crunch, Echo), sofort anhören, speichern, als WAV exportieren. Im Spiel noch nicht angebunden (braucht OGG und ein Mod-Update).
- Client Preset: Minecraft-Video-Einstellungen per Wunsch („mehr FPS auf meinem Laptop“, „PvP mit FOV 90“) oder per Hand. Wird beim Spielstart in die options.txt des Profils geschrieben (neues Profil: ab dem zweiten Start). Nur Werte aus dem normalen Spielmenü.
- Skin: 12 fertige Looks (Neon-Runner, Frostmagier, Lavaritter …), alle von OBI selbst gemalt, keine fremden Skins.
- KI-Server: neue Aufgaben crosshair, cape, sound, preset; größere Antworten für eigene Modelle und Foto-Himmel. Der Worker muss neu hochgeladen werden.
- Mod-Quellcode angepasst (Polarlicht links→rechts, Pixel-Fadenkreuz), noch nicht am PC gebaut und im Spiel geprüft.

## 0.0.10

- Mod 0.6.2: Polarlicht ohne Speicher-Müll (weniger Ruckler), der OBI-Himmel kostet rund 30 % weniger Zeit pro Bild.
- Waffen-Schwung springt beim Abbauen und schnellen Klicken nicht mehr zurück; ein abgebrochenes Inspect gleitet weich zurück.
- Neues Mod-Paket „Weitsicht“ mit Distant Horizons.
- FPS-Messung im Spiel (Client-Gametest mit ONYX_ONLY=bench).
- Studio-KI läuft jetzt über den OBI-KI-Server (OpenAI gpt-6-luna) mit großem OBI-Fachwissen: schneller, klüger, kein Download mehr. Der Schlüssel liegt nur auf dem Server; Limits pro Spieler und ein Tagesbudget schützen das Guthaben.
- Die alte lokale KI (Qwen, ca. 1,3 GB) ist entfernt; ihre Dateien werden beim Start gelöscht.
- Sternschnuppen neu animiert: länger sichtbar, erscheinen in Blickrichtung, wachsender Schweif, Aufblitzen vor dem Verglühen, nachglühende Spur.
- Spitzhacke und Axt zeigen jetzt richtig herum: Spitze und Klinge nach vorne, weg vom Spieler.

### Waffen & Tools realistischer
- Messer und Schwerter: echter Schliff mit Schliff-Linie, Daumenrillen auf dem Rücken, auf Wunsch Sägezahn an der Schneide. Katana mit Härtelinie (Hamon).
- Karambit mit gebogenem Griff (Klinge und Griff bilden eine Sichel), Ring am Griffende.
- Klassische Spitzhacke wie geschmiedet: Spitze auf der einen, Meißel auf der anderen Seite, eckiges Auge mit Keil und Nieten, Hammerschlag-Spuren.
- Neue Optionen im Bauplan, per Knopf oder Satz und für die KI: Schneide (glatt/Sägezahn), Abnutzung (neu/gebraucht/Kampfspuren), Details (Hohlkehle, Gravur, Runen, die mitleuchten), Schlag-Animation und Inspect-Animation pro Waffe.
- „Schwert (klassisch)“ entfernt, Schwerter gibt es unter „Waffen & Tools“.

### Eigene Animationen im Spiel
- Jede Waffe bringt ihren eigenen Inspect mit (Taste G): Karambit dreht sich um den Finger im Ring (Fingerspin), Butterfly wird hochgeworfen und gefangen, Messer drehen sich einmal, Tools werden gezeigt. Nur das Item dreht sich, der Arm bleibt.
- Schlag-Animation pro Waffe wählbar (zustechen, schlitzen, Haken, Dreh-Schnitt, hacken, Stoß oder normal).

### Himmel
- Ab und zu Sternschnuppen in der Nacht (wenige, viele oder aus, per Satz: „viele sternschnuppen“, „ohne sternschnuppen“).

- Mod „OBI Cosmetics“ 0.6.0. Alles im echten Minecraft 1.21.11 mit Screenshots geprüft. Reine Optik, keine Cheat-Funktionen.

## 0.0.9 · 05.12.2026

### Zusammengeführt und im Spiel geprüft
- Effekte, Mod-Pakete, Community-Chat, Launcher-Stile mit Skin-Editor und Fake-Hand mit Tools in einer Version.
- Mod „OBI Cosmetics“ 0.5.0 gebaut und im Launcher enthalten (ersetzt 0.3.0). Ein Kompilierfehler (privates Render-Layer in 1.21.11) behoben.
- Im echten Minecraft 1.21.11 mit Fabric geprüft (automatischer Client-Test mit Screenshots): Karambit, Spitzhacke und Bogen mit Fake-Hand in der Ego-Sicht, eigener Skin vorne, hinten und an der leeren Hand, Flügel und Krone, Sprung-Kreise und Schritt-Kacheln, Inspect, Himmel, Fadenkreuz, Umriss, Umhang.

### Neue Effekte: Sprung-Kreise, Schritt-Kacheln, Inspect, Flügel, Krone
- Im Bereich „Effekte“ neu, per Satz („sprungkreise lila doppelt“, „kristall flügel blau weiß“, „karambit inspect taste h“) oder per Knöpfe, mit Vorschau:
  - Sprung-Kreise: leuchtender Ring am Boden, wenn du springst. Farbe, Größe, doppelter Ring, Regenbogen.
  - Schritt-Kacheln: der Block unter dir leuchtet kurz auf und verblasst. Farbe, Dauer, Regenbogen.
  - Inspect-Animation: auf Tastendruck (Standard G) dreht und wirbelt das Item in der Hand, Stile Karambit, Hochwerfen, Drehen. Eigene Bewegungsabläufe. Endet sofort bei Schlag oder Item-Wechsel.
  - Flügel (Federn oder Kristall, zwei Farben, Größe) und Krone oder Heiligenschein, nur am eigenen Spieler in der Third-Person-Ansicht.
- Mod „OBI Cosmetics“ 0.4.0 (Quellcode): alles selbst gezeichnet aus wenigen farbigen Flächen, keine Texturen oder Logos anderer Clients. Höchstens 48 Boden-Effekte gleichzeitig in einem einzigen Zeichenaufruf, damit es keine FPS kostet.
- Reine Optik, nur bei dir sichtbar, keine Cheat-Funktionen.

### Mods geordnet, fertige Pakete
- Neuer Bereich **Pakete** auf der Mod-Seite: Basis, Max FPS (für schwache PCs), Entspannt, SMP und Schöne Grafik. Ein Klick installiert alle fehlenden Mods des Pakets von Modrinth, mit Hash-Prüfung und Abhängigkeiten. Was es für die Version des Profils noch nicht gibt, wird übersprungen und genannt; ein Fehler bei einem Mod hält die anderen nicht auf.
- Alle Paket-Mods am 05.12. auf Modrinth geprüft: Fabric-Build für 1.21.11 vorhanden. Keine Cheat-Mods; SMP bewusst ohne Minikarte, weil viele Server sie verbieten.
- Mod-Kategorien in fünf Gruppen (Leistung, Komfort, Spielwelt, Bauen & Technik, Spielinhalt) statt einer langen Reihe.
- „Installiert“ in Abschnitte geteilt: von dir installiert, automatisch mitinstalliert, eigene Dateien; ab sieben Mods mit Filterfeld.
- Neuer Tauri-Befehl `mod_projects` (Liste von Modrinth-Slugs, höchstens 40, streng geprüft).

### Community-Chat
- Der Bereich „Community“ ist jetzt ein echter Chat statt eines Platzhalters: Kanäle (Allgemein, Hilfe, Designs, Mitspieler suchen), Nachrichten von allen, die denselben Server eintragen.
- Eigener kleiner Chat-Server zum Selbststarten (`services/community-server`, Anleitung in `docs/COMMUNITY.md`). Server-Adresse im Launcher einstellbar.
- Regeln, die man vor dem ersten Schreiben bestätigt (bei neuen Regeln erneut). Wortfilter gegen Beleidigungen, auch mit Tricks wie „w1chs3r“ oder „h u r e“. Keine Links, kein Spam, Ratenlimit.
- Melden (ab 3 Meldungen automatisch ausgeblendet), Stummschalten für sich selbst, Admin-Befehle zum Stummschalten, Ausschließen und Ausblenden.
- Die Attrappe „Freund hinzufügen“ ist entfernt; die Freundesliste ist ehrlich als „noch nicht angebunden“ markiert.

### Neue Launcher-Stile und eigener Skin-Editor
- Designs → **Oberfläche**: sechs ganze Launcher-Stile statt nur Farben: **Obsidian** (Standard), **Carbon** (flach und kantig), **Nebula** (weich und rund mit Schimmer in der Akzentfarbe), **Kristall** (Milchglas mit hellen Kanten), **Block** (eckig, Pixel-Schatten, Mono-Schrift) und **Kontrast** (Schwarz/Weiß, am besten lesbar). Auch unter Einstellungen → Oberfläche → Stil. Farbe und Welt bleiben unabhängig. Neues Config-Feld `uiStyle`, alte Configs bekommen automatisch „Obsidian“.
- Neuer **Skin-Editor** (Designs → Skins und AI Studio → Skin), aufgebaut wie der Item-Editor: 7 eigene Grundmodelle (Abenteurer, Hoodie, Ritter, Ninja, Astronaut, Cyber, Magier), breite oder schmale Arme, 6 Hauttöne, 4 Frisuren, Farben für Oberteil, Hose, Akzent, Schuhe, Haare und Augen, 8 Muster, 6 Brust-Zeichen und 3 Oberflächen (matt, Glanz, Leuchtlinien). Drehbare 3D-Vorschau mit beiden Skin-Schichten und die echte 64×64-Datei daneben.
- Per Satz steuerbar („ritter rot gold“, „hoodie schwarz mit blitz“, „was mit feuer“, „blaue haare, hose weiß“). Mit installierter Studio-KI wählt sie Modell und Farben über ein festes Schema (für Skins noch nicht extra trainiert); getippte Wörter haben immer Vorrang. Ohne KI greifen Stichwörter und 7 Themen. Dazu „Überrasch mich“, Rückgängig und eine Liste „Meine Skins“.
- „Im Spiel tragen“: Der Launcher legt den Skin ins OBI-Designs-Paket, die Mod **OBI Cosmetics 0.4.0** zeigt ihn an deinem eigenen Spieler (auch an der Hand in der Ich-Ansicht). Nur du siehst ihn, der Server bekommt nichts. „PNG“ speichert die Datei, die du offiziell auf minecraft.net hochladen kannst, dann sehen ihn alle.
- Minecraft-Skins sind Standbilder: „Glanz“ und „Leuchtlinien“ sind helle Farben, keine Animation und kein echtes Leuchten.

### Normale Minecraft-Hand mit 3D-Waffen und Tools
- Auf Wunsch: statt der eigenen 3D-Hand (sah aus wie ein Roboterarm) hält jetzt der normale eckige Minecraft-Arm mit deinem eigenen Skin die Waffe (OBI-Skin, Mojang-Skin oder Standard; schmale Arme werden erkannt). Alte Designs mit Handschuh-Stil zeigen automatisch die Minecraft-Hand, „ohne Hand“ bleibt möglich.
- Neuer Studio-Bereich „Waffen & Tools“ (jetzt Standard): Statt Vanilla-Hand und Pixel-Schwert hält eine eigene 3D-Hand ein glattes 3D-Modell. 24 selbst gebaute Grundmodelle: Messer, Karambit, Butterfly, Katana, Schwert, Dolch, Machete, drei Spitzhacken, drei Äxte, zwei Schaufeln, Streitkolben, Morgenstern, Hammer, drei Speere und drei Bögen (mit Spannstufen und Pfeil).
- Pro Modell: 12 Lackierungen (u. a. Fade, Regenbogen, Damast, Marmor, Tiger, Carbon, Camo, Galaxie), Glanz von matt bis Spiegel, Leuchten, Griffe, Größe, rückwärts halten, Idle-Animation (schweben, pulsieren) und 6 Hand-Stile.
- Vorschau in der echten Ego-Sicht (so wie im Spiel) oder frei drehbar. Ein Design kann für einzelne oder alle Stufen gelten (Holz bis Netherit).
- Per Satz steuerbar („lila zu türkis fade karambit rückwärts“), auch ohne KI. Neue KI-Regeln und Trainingsdaten-Generator; das neue Training folgt auf dem PC.
- Mod „OBI Cosmetics“ 0.5.0 zeichnet Hand und Tool nur in deiner Ego-Sicht. Reine Optik, andere sehen das normale Item.
- Bisheriger Schwert-Editor bleibt unter „Schwert (klassisch)“.

### Himmel: genauer, mehr Vielfalt, Himmel aus Foto
- Vorschau und Spiel zeichnen jetzt dieselbe Geometrie: `skyMath.ts` im Launcher und `fx/SkyMath.java` in der Mod sind Zwillinge, ein Test baut beide und vergleicht die Zahlen.
- Polarlichter als echte Vorhänge in ~100–300 km Höhe mit Entfernung und Erdkrümmung: weiter entfernte Teile stehen tiefer am Himmel, die Unterkante ist scharf, nach oben laufen sie weich aus.
- Planeten als echte Kugeln (pro Punkt durchgerechnet), Ring als flache Scheibe im Raum: vordere Ringhälfte vor dem Planeten, hintere dahinter, der Planet wirft Schatten auf den Ring und der Ring auf den Planeten.
- Milchstraße und neue Gasnebel drehen sich mit den Sternen wie im Spiel.
- Vorschau mit Tageszeit (Morgen, Mittag, Abend, Nacht): Sonne und Mond in Original-Größe auf ihrer echten Bahn (Osten → oben → Westen), Helligkeit, Sterne, Polarlicht und Milchstraße wie im Spiel. Sichtfeld 70° wie Minecraft. Saubere Grenzen: Boden verdeckt Sterne unter dem Horizont, Polarlicht und Milchstraße laufen an den Enden weich aus.
- 8 neue Stimmungen: Morgenrot, kosmische Nacht, Blutmond, Minze, Zuckerwatte, Schwarz-Weiß, Smaragd-Nacht, Königlich (Lila-Gold). Neu: Gasnebel in zwei Wunschfarben („gasnebel lila und türkis“). KI-Schema und Regeln ergänzt.
- Himmel aus Foto: Knopf „Himmel aus Foto“ im Sky-Editor. Der Boden im Foto wird automatisch erkannt (Regler zum Verschieben), der Himmelsteil wird nahtlos rundherum gelegt, oben weich in die Zenit-Farbe und unten in die Nebel-Farbe übergeblendet. Farben für Nebel und Horizont kommen aus dem Foto. Alles lokal, das Foto verlässt den PC nicht; keine KI-Bilderkennung, sondern Bildanalyse. Im Spiel als 256 × 96-Punkte-Panorama (weich, kostet keine FPS).
- Realistischer nach den Referenzbildern (liegen in `docs/design-references/himmel/`): fünf detaillierte Planeten (Ringplanet mit vielen feinen Ringen, Lücke und Schatten; Gasriese mit Bändern und rotem Sturm; Erde mit Kontinenten, Wolken und Polkappen; Mars; blauer Eisriese), jeweils mit Schattengrenze, Randabdunklung und Atmosphäre. Polarlicht als zwei hohe Vorhänge mit feinen Strahlen, unten hell, oben in der zweiten Farbe. Milchstraße breit mit Sternwolken, warmem Kern, dunklem Staubband und einem dichten Sternfeld. Leuchtende Ebenen werden wie Licht addiert.
- Mod: `SkyDome` nutzt `SkyMath` für Polarlicht, Planeten, Milchstraße, Gasnebel und Foto-Kuppel. **Noch nicht im Spiel geprüft**: die Mod muss am PC gebaut und getestet werden.

## 0.0.8 · 05.12.2026

### Neuer Name OBI Client und neuer Studio-Bereich „Effekte“
- Der Launcher heißt jetzt **OBI Client** (Fenster, Installer, Startmenü, Mod „OBI Cosmetics“ 0.3.0). Profile, Einstellungen, Login und Designs bleiben erhalten. Alte ONYX-Dateien im Spielordner werden beim nächsten Start automatisch aufgeräumt. Einmalig: den alten „ONYX Client“ deinstallieren, weil der Installationsordner neu heißt.
- Neuer Bereich „Effekte“ im AI Studio, per Satz („fadenkreuz pink mit punkt“) oder per Knöpfe, mit Live-Vorschau:
  - Fadenkreuz: Kreuz, Punkt, Kreis, Kreuz + Punkt, Klammern; Farbe, Größe, Abstand, Dicke, schwarzer Rand.
  - Block-Umrandung: eigene Farbe, Breite, Pulsieren, Regenbogen.
  - Schlag-Animation: sanft, langsam, Punch; Tempo, Größe und Position des Items in der Hand; kein Wackeln beim Item-Wechsel.
  - Umhang: eigene Designs (Verlauf, Sterne, Wellen, zweifarbig) mit dem OBI-Zeichen, komplett selbst gezeichnet, keine Logos anderer Clients.
  - Verzauberungs-Glanz in eigener Farbe, Tempo und Stärke.
- Alles ist reine Optik und nur bei dir sichtbar: keine Vorteile im Spiel, keine Cheat-Funktionen. Fadenkreuz, Umrandung, Schlag und Umhang brauchen ein Fabric-Profil mit 1.21.11; der Glanz geht auch ohne Mods.

## 0.0.7 · 04.12.2026

### Echte 3D-Schwerter, schönere Himmel, neu trainierte Design-KI
- Schwerter sind jetzt glatte 3D-Modelle statt Pixel-Blöcke: 13 Klingenformen (u. a. Katana, Säbel, Krummschwert, gewellt, gezackt, Blatt, Dolch), 4 Längen, 3 Breiten, 14 Klingen-Materialien (Stahl, Diamant, Kristall, Eis, Lava, Energie, Knochen …), 8 Parierstangen, 5 Griffe, 7 Knäufe, 8 Gravuren und Leuchten. Vorschau mit echten Spiegelungen, Glas und Glow.
- Eigene 3D-Modelle laden: Knopf „3D-Modell laden“ nimmt .glb, .gltf, .obj, .fbx und .stl (z. B. aus dem Internet). ONYX stellt das Modell aufrecht, skaliert es auf Schwertgröße und packt alle Texturen in eine. Knöpfe zum Ausrichten. Höchstens 30.000 Dreiecke, damit es keine FPS kostet.
- Im Spiel zeichnet die Mod „ONYX Cosmetics“ 0.2.0 (Fabric 1.21.11) das 3D-Modell in der Hand, mit Leuchten und Verzauberungs-Glanz. Inventar und andere Spieler bleiben normal. Alte Block-Schwerter aus 0.0.6 funktionieren weiter.
- Himmel neu: 16 handabgestimmte Stimmungen (z. B. Sonnenuntergang, Sternennacht, Weltall, Kirschblüte, Inferno, Ozean) mit weichem 4-Farben-Verlauf, Milchstraße, weichen Wolken und neuen, sich bewegenden Polarlichtern. Im Spiel derselbe Verlauf wie in der Vorschau, nachts abgedunkelt.
- Design-KI neu trainiert (eigener LoRA-Adapter, ca. 22 MB, im Installer enthalten, kein Download): über 4.000 Übungsbeispiele mit kurzen, schlampigen Wünschen, Tippfehlern, Slang und Emojis („feuerding“, „so wie bei piraten halt“, „⚡⚡⚡“). Aus vagen Wünschen entsteht ein komplettes, passendes Design. Ohne KI greifen 40 Themen-Stichwörter.
- Tippfehler werden vor dem Lesen korrigiert („schwazr“ → schwarz, „gelbennn“ → gelben, „lecuhten“ → leuchten, „geld“ → gelb). Normale Wörter wie „doch“ oder „Stil“ bleiben unangetastet.
- Neu: Karambit (Krallenmesser mit Ring-Knauf), „Stiel“ und „Schaft“ zählen als Griff, „gold leuchtende Klinge“ färbt Klinge und Leuchten.
- Himmel neu: Planeten (ein großer mit Ring, zwei kleinere), Lichtstreifen auf schwarzem Grund in den gewünschten Farben, Sternenhimmel auch beim Sonnenuntergang. Planeten auch im Spiel (Mod 0.2.0).

## 0.0.6 · 04.12.2026

### AI Studio wird zum KI-Editor (Schwert und Himmel)
- Neuer Editor in AI Studio unter „Item“ und „Sky“: links ein Chat, rechts eine drehbare 3D-Vorschau (Maus ziehen). Standard ist ein Diamantschwert; Holz, Stein, Eisen, Gold, Diamant und Netherit sind wählbar.
- Die lokale KI schreibt nur einen Bauplan (Form, Länge, Breite, Parierstange, Griff, Knauf, Muster, Farben bzw. Himmelsfarben, Polarlichter, Sterne, Sonne, Mond, Wolken). Ein fester ONYX-Baukasten baut daraus das Modell. Ausdrücklich genannte Farben und Formen gelten immer. Ohne KI funktioniert eine einfache Stichwort-Erkennung (so gekennzeichnet).
- Schrittweises Ändern im Chat („Klinge länger“, „Griff schwarz“), Zurück, Neu, Speichern, gespeicherte Designs öffnen und löschen.
- „Im Spiel nutzen“: Beim nächsten Spielstart schreibt ONYX ein Ressourcenpaket „ONYX-Designs“ in das Profil. Es ersetzt nur das Schwert in der Hand (Ego- und Third-Person); Inventar-Symbol und andere Spieler bleiben normal, alles rein clientseitig.
- Himmel im Spiel über die neue kleine Mod „ONYX Cosmetics“ (nur Fabric Loader, Minecraft 1.21.11): Himmels- und Nebelfarbe, Polarlichter, Sterne, Sonne/Mond/Wolken aus. ONYX legt die Mod nur in Fabric-1.21.11-Profile und entfernt sie wieder, wenn kein Himmel gewählt ist.
- three.js lädt nur, wenn der Editor geöffnet wird.

## 0.0.5 · 03.12.2026

### Studio-KI (lokal)
- AI Studio: KI-Vorschlag für Farbe, Name, kompaktes Layout und Konzepttext mit Übernehmen, Verwerfen und Rückgängig. Ein deterministischer Prüfschritt lässt nur Änderungen durch, die wirklich im Wunsch stehen.
- Qwen3.5-2B (Apache-2.0) mit ONYX-Anpassung (LoRA) über llama.cpp (MIT), läuft nur auf dem eigenen PC. Lädt nur in Studio, entlädt sich nach 60 s ohne Nutzung und sofort beim Spielstart.
- Automatischer Download im Hintergrund (ca. 1,4 GB, Prüfsummen, fortsetzbar, pausiert beim Spielen). Hardware-Stufe: Grafikkarte ab 4 GB VRAM, sonst CPU mit niedriger Priorität, unter 8 GB RAM aus.
- Neuer Bereich „Studio-KI (lokal)“ in den Einstellungen: ein/aus, Fortschritt, Pausieren, Dateien löschen.

## 0.0.4 · 02.12.2026

### Startseite und Buttons (Runde 7)
- Startseite neu geordnet: ONYX-Logo, Spruch und Welt-Auswahl bilden links eine Gruppe, Profil und Spielen-Button sitzen rechts in einer gemeinsamen Karte. Gleiche Anordnung im Fenster und im Vollbild, ohne schwebende Einzelteile.
- Neuer Spielen-/Anmelden-Button: massive, beleuchtete Fläche mit Play-Sockel statt schräg abgeschnittener Kanten; Fortschritt und Status bleiben im Button.
- Alle Hauptbuttons (z. B. „Entwurf merken“, „Profil speichern“, „Spieldateien installieren“) und die Studio-Vorschau nutzen denselben Stil.
- 3 neue Farbdesigns: Lapis, Crimson, Lime. Neuer Tab „Farben“ unter Designs zeigt alle Farbschemata mit Vorschau; die Auswahl gilt sofort für die ganze App.

## 0.0.3 · 02.12.2026

### Alle Inhalte von Modrinth (Runde 6)
- Mods-Seite mit Umschalter **Mods · Ressourcenpakete · Shader · Modpacks**, jeweils mit eigenen Kategorien, Suche, Sortierung und „Installiert“-Liste.
- Neue Modloader: **Quilt, NeoForge und Forge** zusätzlich zu Fabric. NeoForge und Forge laufen über ihre offiziellen Installer (Prüfsumme geprüft), Quilt über die Quilt-Meta. Live für Minecraft 1.21.1 installiert: Quilt 0.24.0, NeoForge 21.1.268, Forge 52.1.20. Profil-Editor bietet alle fünf Loader an.
- Der Mod-Browser zeigt Mods passend zum Loader des Profils (Fabric-, Quilt-, NeoForge- oder Forge-Mods). Eigene .jar-Dateien werden für alle vier Loader erkannt.
- Ressourcenpakete landen in `resourcepacks/`, Shader in `shaderpacks/`. Beim ersten Shader installiert ONYX Iris (und Sodium) automatisch mit; auf Forge gibt es kein Iris, das sagt die App offen.
- Modpacks (`.mrpack`) werden als neues Profil mit eigenem Ordner angelegt; Minecraft-Version und Loader kommen aus dem Pack. Jede Datei wird per SHA-1 und Größe geprüft, Pfade bleiben im Spielordner, Dateien außerhalb von Modrinth werden abgelehnt. Live geprüft: Fabulously Optimized 14.1.2 (51 Dateien).
- Verständliche Fehlermeldungen für Loader-Installer, Shader ohne Iris, ungültige Modpacks.

## 0.0.2 · 02.12.2026

### Automatische Updates (Runde 5)
- Offizieller Tauri-Updater mit signierten Paketen: stille Prüfung beim Start, „Update x.y.z installieren“ in der Seitenleiste, „Nach Updates suchen“ in den Einstellungen, Fortschritt in %, automatischer Neustart. Portable Kopien sind ausgenommen.
- Build-Skript lädt die lokale Compiler-Toolchain selbst, signiert den Installer und erzeugt `artifacts/update-<version>/` (Setup + latest.json). Ablauf und Hosting: docs/UPDATES.md.
- Versionsanzeige und Diagnose zeigen die echte App-Version.

### Mod-Browser und Vollbild-Layout (Runde 4)
- Mods-Seite zeigt sofort „Empfohlen für jedes Profil“ (Fabric API, Sodium, Lithium, FerriteCore, Entity Culling, ImmediatelyFast, Iris, Mod Menu) mit „Alle installieren“ und darunter den ganzen Modrinth-Katalog, auch bevor ein Profil auf Fabric steht. Das erste Installieren richtet das Profil automatisch mit Fabric ein.
- Mod-Browser mit Modrinth: alle Fabric-Mods passend zur Profilversion durchsuchen, 19 Kategorien, Sortierung, „Mehr laden“. Installation mit SHA-1- und Größenprüfung, benötigte Abhängigkeiten (z. B. Fabric API) werden automatisch mitinstalliert, Updates ersetzen die alte Datei. Tab „Installiert“ mit Entfernen, Tab „Eigene Mods“ importiert echte .jar-Dateien (nur gültige Fabric-Archive). Mods liegen im Spielverzeichnis des Profils und werden von Fabric beim Start geladen.
- Profile ohne Version oder mit Vanilla lassen sich direkt im Mod-Browser „Mit Fabric einrichten“.
- Konto-Chip sitzt oben rechts in der Titelleiste (alle Seiten, auch im Vollbild). Home nutzt die volle Fensterbreite; Profil und Start-Button sind unten rechts verankert, die Welt-Auswahl unten links.
- Ersetzt: Beispiel-Mod-Katalog und vorgemerkte Links/Dateinamen.

### Login-Fix und App-Fenster (Runde 3)
- Login: Callback ignoriert leere Browser-Vorverbindungen und /favicon.ico statt abzubrechen; Schließen des Dialogs bricht eine laufende Anmeldung nicht mehr versehentlich ab; Fortschritt in 6 Schritten (Browser, Microsoft, Xbox, XSTS, Minecraft, Profil); ONYX-Fenster kommt nach der Browser-Anmeldung nach vorn; Fehler nennen den genauen Dienstgrund (Minecraft errorMessage, Xbox XErr, Microsoft error) und sind im Log; gestaltete Erfolgsseite im Browser.
- Rahmenloses App-Fenster mit eigener Titelleiste (Minimieren, Maximieren, Vollbild/F11, Schließen), ziehbar, Windows-Schatten; Installer mit Startmenü-Ordner ONYX und Icon.
- Start-Animation beim Öffnen (Obsidian-Edelstein wird geschliffen, Wortmarke), einmal pro Start, abschaltbar.
- Farbschemata (Obsidian als Marke, Glacier, Jade, Ember, Rose, Graphite) und frei wählbare Akzentfarbe; Welt-Hintergrund unabhängig (neues Setting world, migriert).
- Start-Button mit Live-Status (Anmelden & spielen, Version wählen, Fortschritt in %, Minecraft läuft).
- Minecraft-News-Karte aus dem offiziellen Mojang-Feed (launchercontent.mojang.com), Bilder nativ geladen.
- Layout skaliert für große Fenster/Vollbild.

### Neu
- Spielverzeichnis pro Profil (optional; leer = eigener ONYX-Ordner). Bibliotheken/Assets bleiben geteilt. Alte Konfigurationen werden automatisch migriert.
- Verständliche Fehlermeldungen DE/EN mit Lösungshinweis (Netzwerk, beschädigte Downloads, fehlende Minecraft-API-Freigabe, Xbox-Konto, Java, Speicherplatz, Zugriff); Originaldetails bleiben sichtbar.
- Fortschrittsphasen übersetzt und als Füllstand im Start-Button.
- Welt-Umschalter direkt auf Home; der Akzent des ganzen UI folgt der Welt.

### Geändert
- Komplettes Redesign „Obsidian-Facette“: neues Designsystem `src/theme/onyx.css` ersetzt das Handoff-Stylesheet (CSS 54,8 → 37,6 kB), lokale Schriften Unbounded + Instrument Sans, neue Shell, Home mit Wortmarke, Dock und facettiertem Start-Button.
- Motion neu: eine orchestrierte Home-Ankunft, Welt-Crossfade, Seitenübergänge ohne Remount, gleitender Navigationsindikator. Keine Dauerschleifen.
- Unfertige Funktionen sagen „noch nicht angebunden“ statt „Design Preview“.

### Entfernt
- Startup-Intro-Komponente und altes `prototype/style.css`/`native.css`.

## 0.0.1 · Foundation (30.11.–01.12.2026)
- Tauri-Launcher mit Profilen, Einstellungen, offizieller Versionsliste, verifizierten Vanilla-/Fabric-Downloads, Java-Erkennung/-Download, Microsoft-Auth-Kette, Logs, Diagnose, NSIS-Installer und portabler Version.

## 07.12.2026 – Werbeproduktion, keine Client-Version
Separates Remotion-Trailerprojekt unter launch-trailer/ mit Live-Vorschau und technisch geprüftem MP4-Export hinzugefügt. Higgsfield-Shots noch offen; Client-Code unverändert.


Werbeproduktion: neue OBI-Client-Marke und vertikales TikTok-Layout; Original-Audio erhalten, Export geprüft.

