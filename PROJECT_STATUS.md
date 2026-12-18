# OBI ohne Fabric API und 1.15.2 (18.12.2026)

Fabric Loader lädt keine Mod-Dateien; das macht Fabrics Ressourcen-Lader (fabric-resource-loader-v0, ab 1.21.10 auch -v1). Ohne Fabric API im Mods-Ordner fehlten deshalb alle OBI-Schriften, Symbole und Shader (Text nur Pünktchen, im Spieltest nachgestellt). Jetzt steckt der Ressourcen-Lader samt fabric-api-base in jedem OBI-Jar (jar-in-jar, `mods/fabric-modules.gradle`, Versionen aus dem POM der Fabric API des jeweiligen Jars). Der Rust-Test every_version_gets_its_own_mod prüft das für jedes Jar. Spieltests laufen jetzt wie bei einem Spieler ohne Fabric API: runLegacyTest (bis 1.21.3) immer, runClientGameTest mit `-Pnested`. Alle Versionen von 1.15.2 bis 26.4 so gestartet (lokal, xvfb + Mesa).

1.15.2 (src/1.15.2, Regeln `pre116`, eigenes Jar ~1.15.2): Bildschirme zeichnen mit (mouseX, mouseY, delta), Text ist noch kein Style-Baum mit Schriften: compat.FText trägt Schrift und Farbe und zeichnet Teil für Teil, eigenes compat.DrawContext, Toasts, Saves (Welt-Einstellungen), Rüstung über method_4169 und getEntityCutoutNoCull, renderDirtBackground, Testwelt über LevelInfo + method_1559. Die ganze Fabric API für 1.15 startet mit heutigem Loader nicht (fabric-object-builder), der Test braucht sie nicht. MixinCheck 0, Spieltest 18/18, Bilder geprüft, im Launcher (Java 17 wie 1.16). 1.15 und 1.15.1 laufen mit demselben Jar (>=1.15 <1.16): die drei Aufrufe, die dort anders sind (registerTexture gibt boolean zurück, kein updateWindowTitle, kein MultiplayerWarningScreen), gehen per Reflexion über compat.Ver (Namen über Fabrics MappingResolver); die glatten OBI-Schriften setzt GlyphAtlasMixin dort im Konstruktor des Atlas. MixinCheck 0 gegen 1.15, 1.15.1, 1.15.2, Spieltests -Pgame=1.15/1.15.1 bestanden, Bilder geprüft.

# Ältere Versionen und Prüfwerkzeuge (18.12.2026)

Mod jetzt auch für 1.21.5 (Schicht mods/obi-old/src/1.21.5) und 1.21.4 (src/1.21.4). Bis 1.21.5 zeichnet die GUI sofort mit MatrixStack und RenderLayer: build.gradle schreibt den gemeinsamen Quelltext beim Zusammenführen um (`stackGui`, für 1.21.4 zusätzlich `old4`: ItemDisplayContext -> ModelTransformationMode, applyTransform -> rotate usw.). 1.21.4 hat noch keine RenderPipelines: Soft, SkyDome und ObiFx nutzen dort Core-Shader-Programme (assets/obi/shaders/core/*.json) mit RenderLayer bzw. VertexBuffer. Prüfen ohne Spiel: `mods/tools/MixinCheck.java` (alle Mixins gegen das Minecraft-Jar, Shadow und Inject-Argumente genau) und ein Bau ohne Fabric API (zeigt, ob die Mod heimlich Fabrics Access Widener braucht; bis 18.12. war das in 1.21.5 bis 1.21.11 so, jetzt hat jede Version eigene Einträge in obi.accesswidener). Spieltest per `.github/workflows/gametest.yml` (Bilder als Draft-Release gametest-<lauf>). 1.21.3/1.21.4/1.21.5 starten im CI-Spieltest (xvfb, Software-GL) und zeigen alle Designs; ein Test am echten PC fehlt noch.

1.21.3 (src/1.21.3, Regeln `old3`): keine Item-Modell-Definitionen und kein ItemModelManager. `LegacyItems` liest assets/*/items/*.json selbst (model, onyx:mesh, select display_context, condition using_item, range_dispatch use_duration) und `LegacyItemRendererMixin` tauscht das Modell im ItemRenderer. Fabric hat dort kein Client-Gametest-API (erst ab 1.21.4): `LegacyTest` (gametest-Quellen von src/1.21.3) fährt dieselbe VersionTest mit gleichen Aufrufen (`gradlew runLegacyTest -Pmc=1.21.3`, CI-Matrix `task: runLegacyTest`). 1.21.2 baut mit (-Pgame=1.21.2), ist aber noch nicht getestet und deshalb nicht im Launcher.

1.21.1 (src/1.21.1, Regeln `old1`): keine Render-States (Ersatzklassen `compat.state.*`, aus der Entity gefüllt), keine item_model-Komponente (Vorschau-Designs per custom_data `obi_model` markiert), keine ShaderProgramKeys (eigene Core-Shader `assets/minecraft/shaders/core/obi_*`, geladen von `compat.Programs` per Mixin in GameRenderer.loadPrograms), Himmel in WorldRenderer.renderSky, Umrandung/Bodeneffekte in WorldRenderer.render. CI-Spieltest (LegacyTest) mit allen 17 Bildern bestanden, im Launcher; dasselbe Jar auch in 1.21 (Spieltest mit -Pgame=1.21 bestanden). Bis 1.21.1 wirkt der Model-View-Stack erst nach RenderSystem.applyModelViewMatrix (Regel `old1`).

1.20.6 (src/1.20.6, Regeln `old0`): jeder Vertex braucht `.next()`, Puffer kommen vom Tessellator, Signaturen mit float tickDelta. Core-Shader-JSONs brauchen dort einen `blend`-Eintrag (ohne ihn schaltet das Binden des Shaders das Mischen aus: weiche Schatten wurden harte Flächen, der Himmel weiß). Spieltest bestanden (Bilder geprüft: weiche Kanten, Knöpfe, Lobby, Himmel), seit diesem Stand im Launcher (obi-1.20.6.jar, verlangt ~1.20.6). MixinCheck prüft jetzt auch `CallbackInfoReturnable<X>` gegen den Rückgabetyp (fand in 1.21.1 getSkyColor=Vec3d und getFov=double). Modell-Vorschauen bis 1.21.4 leeren vorher den Tiefenpuffer (sonst schnitt die 3D-Szene hinter dem Menü Teile ab).
1.20.4 (src/1.20.4, Regeln `nbt` in build.gradle): vor 1.20.5 gibt es keine Data Components, die Design-Markierung liegt im Item-NBT; Klassen für Java 17 (Mixin-Level JAVA_17), Modelview-Stack ist ein MatrixStack, Vertex-Aufrufe nehmen Matrix4f/Matrix3f, kein Streitkolben. Menü-Hintergrund ersetzt renderBackgroundTexture, Warte-Bildschirm ersetzt MessageScreen.render. Spieltest bestanden (Bilder geprüft), im Launcher (obi-1.20.4.jar, ~1.20.4). Nur mit Java 21 im Test gestartet, Spieler bekommen Java 17.
1.20.3 läuft mit dem 1.20.4-Jar (verlangt >=1.20.3 <1.20.5), Spieltest bestanden. 1.20.2 (src/1.20.2, Regeln `pre3`): renderButton statt renderWidget, ältere Pakete (LevelLoadingScreen, ConnectScreen, NetworkUtils), IntegratedServerLoader.start(Eltern, Name), Textfarben über styled. Spieltest bestanden (Bilder geprüft), im Launcher (obi-1.20.2.jar, ~1.20.2). 1.20.1 (src/1.20.1, Regeln `pre2`): eigenes compat.SkinTextures, authlib 4, Fadenkreuz/Knöpfe aus icons.png/widgets.png, GameMenuAccessor, das OBI-Menü ruft renderBackground selbst. Spieltests 1.20.1 und 1.20 bestanden (Bilder geprüft), im Launcher (obi-1.20.1.jar, >=1.20 <1.20.2). 1.19.4 (src/1.19.4, Regeln `pre20`): noch kein DrawContext, eigenes compat.DrawContext über MatrixStack/DrawableHelper, eigener Access Widener (ITEM_TARGET); Spieltest bestanden, Bilder geprüft, im Launcher (Jar ~1.19.4, Java 17). 1.19.3 (src/1.19.3, Regeln `pre19`): ModelTransformation.Mode, eigene Quads-Ebene (compat.QuadLayer), Knöpfe über ClickableWidget.renderButton, keine Rüstungsbesätze; Testwelt direkt über den IntegratedServerLoader; Spieltest bestanden, Bilder geprüft, im Launcher (Jar ~1.19.3). 1.19 bis 1.19.2 (src/1.19.2, Regeln `nojoml`, ein Jar >=1.19 <1.19.3): JOML 1.10.5 im Jar (compat.J wandelt Matrizen, direkte Puffer), alte Registry-/Shader-Namen; Spieltests für 1.19, 1.19.1 und 1.19.2 bestanden, im Launcher. Vor 1.20 kennt Minecraft den Schrift-Typ "reference" nicht: src/1.19.4 und src/1.18.2 tragen die Vanilla-Schriften direkt ein. 1.18.2 (src/1.18.2, Regeln `pre119`): LiteralText, eigener Leerzeichen-Abstand (FontSpaceMixin), OBI-Login-Signatur über player/certificates; Spieltest bestanden (Bilder geprüft), im Launcher (Jar ~1.18.2). 1.18 und 1.18.1 (src/1.18.1, Regeln `pre1182`, ein Jar >=1.18 <1.18.2): renderSky ohne Kamera, Screen.onClose, Toasts ohne Zeittyp; Spieltests für 1.18 (Fabric API 0.45.0) und 1.18.1 bestanden, im Launcher. 1.17.1 (src/1.17.1, Regeln `pre118`, Java 16): Gson 2.8 ohne statische JsonParser-Methoden, color(int) als vier Kanäle, Sichtweite als Feld (StageViewMixin/StageViewGameMixin); Spieltest bestanden (Bilder geprüft), im Launcher (Jar ~1.17.1, Java 16). 1.17 (src/1.17, Regeln `pre1171`, eigenes Jar "1.17"): 1.17 hat viele andere Yarn-Namen (openScreen, getTag, SkyProperties, method_23777) und ältere Screenshot-Aufrufe; Fabric API 0.36.0 im Test; Spieltest bestanden (Bilder geprüft), im Launcher. Spieltests laufen seit 18.12. auch direkt in der Cloud (xvfb + Mesa), weil die GitHub-Actions-Minuten aufgebraucht sind. 1.16.5 (src/1.16.5, Regeln `pre117`): feste GL-Pipeline ohne Core-Shader. compat.Prog übersetzt die obi_*-Shader beim Laden nach GLSL 130 (Attribute gl_Vertex/gl_Color/gl_MultiTexCoord, gl_ModelViewProjectionMatrix), compat.Programs hängt sie als RenderPhase.Texturing an die RenderLayer, Modelview über RenderSystem.push/multMatrix. Wichtig: Matrix4f.writeRowFirst schreibt trotz Namen spaltenweise (Index col*4+row); Scissor nur über RenderSystem (GlStateManager merkt sich den Zustand); nach den eigenen Himmel-Schichten den GL-Zustand von renderSky wiederherstellen (compat.J.skyBack/skyFront: additives Mischen, depthMask aus). Im Test /replaceitem statt /item replace. MixinCheck 0, ohne Fabric API baubar, lokaler Spieltest bestanden (Bilder geprüft: Lobby, Menüs, Flügel, durchsichtige Rüstung, Himmel), im Launcher (obi-1.16.5.jar, >=1.16.2 <1.16.6, Java >=16). 1.16.2 bis 1.16.4 laufen mit demselben Jar: im Test per -Pgame mit den yarn-Namen von 1.16.5 (build.gradle: volle yarn-Version mit "+" in versions), je Spieltest bestanden und Bilder geprüft. Dafür Scissor per GL11 an und aus (RenderSystem.enableScissor gibt es erst ab 1.16.4) und YggdrasilAuthenticationService(Proxy, clientToken) für authlib 1.6. 1.16 und 1.16.1 (src/1.16.1, Regeln `pre1162`, eigenes Jar >=1.16 <1.16.2, Fabric API im Test 0.18.0+build.387-1.16.1 bzw. 0.14.0+build.371-1.16): noch kein OrderedText (Text ist StringVisitable, Zeichnen über method_27517/27528 ohne yarn-Namen), Himmelswinkel method_8400, Test-Welt über class_5318/method_29607, Perspektive als int. Spieltests 1.16.1 und 1.16 bestanden, Bilder geprüft. Blockumrandung am 18.12. nachgeprüft (1.15.2, 1.16, 1.16.2, 1.17, 1.17.1 nebeneinander): gleich breit; nur ab 1.17 ist auch die untere Kante auf Bodenhöhe sichtbar, davor verdeckt sie der Boden wie in Vanilla. Mojang nennt für 1.16.x Java 8: mit OBI startet der Launcher diese Versionen deshalb mit Mojangs Java 17 (runtime::java17_below_16). macOS-Altprofil GL 2.1 hat kein GLSL 130 (nur Windows wird ausgeliefert).

Modellgrenzen (compat/V.box): ab 1.21.5 steckt das -0.5 in Transformation.apply, davor zieht die Mod es selbst ab, sonst sitzt die Waffe im Loadout-Kasten schief.

# 1.0.6 ohne PC gebaut (17.12.2026)

Der Nutzer war mehrere Tage nicht am PC. `.github/workflows/release-windows.yml` baut alle Mod-JARs (Linux, Java 21/25) und den Windows-Installer auf GitHub; die Menüszenen (resources/scenes, nicht in git) kommen aus dem 1.0.5-Installer. Ergebnis ist ein Draft-Release `build-<version>-<lauf>` in obi-client. Signiert wird nur mit dem Repo-Secret `TAURI_SIGNING_PRIVATE_KEY` (der Schlüssel liegt nur auf dem PC). 1.0.6 ging deshalb unsigniert als Download raus (obi-releases, Pre-Release v1.0.6), latest.json blieb auf 1.0.5: kein Auto-Update, Spieler installieren einmal selbst. Ungetestet im Spiel: Himmel mit Mustern/Shadern, Spieleinstellungen bleiben, AI-Studio-Aufräumen (Stand 16.12.). Am PC: Spieltest, dann mit Schlüssel signiert neu bauen und `publish-update.ps1`, Webseite neu hochladen.

# Discord-Bot läuft auf dem neuen Server (15.12.2026)

TikTok-Tokens (Stufen in texts.mjs STEPS, Codes über obi-social Entrypoint `Rewards`), Partner-Bewerbung und Rolle OG sind live. Feste Nachrichten stehen in services/discord-worker/src/pages.mjs und werden mit /setup neu geschrieben; Titelbilder: scripts/discord-titelbilder.cjs. Mit echten Klicks noch nicht getestet: Ticket, TikTok, Partner, Giveaway. Die Bot-Rolle liegt seit 15.12. über Partner. Alles auf dem Server und im Bot ist Englisch (auch Befehle und Logs). Boosts: Stufe 1 (2 Boosts); Bilder aus scripts/discord-boost-bilder.cjs (assets/branding/discord), hochgeladen über `/admin/look`. Rollen-Icons und Server-Banner sind noch nicht freigeschaltet.

Worker obi-discord, Server 1582412630297944146, Besitzer ist ungew1ssheit (Übertragung an den Nutzer offen). Der Bot hat die Rolle "Bots" (Administrator), weil er sonst in reinen Lesekanälen nicht schreiben darf. Verwaltung über `/admin/state|setup|call` mit dem Schlüssel %USERPROFILE%\.obi-admin\discord-admin.txt; Löschen geht darüber absichtlich nicht. 16 leere Kanäle liegen versteckt im ARCHIV. Dauerhafte Einladung: discord.gg/fTryNxRzvh. Gelöschte oder bearbeitete Nachrichten von Mitgliedern selbst sieht der Bot nicht (kein Gateway). Offen: Ticket und Giveaway einmal echt durchklicken, Partnerprogramm.

# Discord-Schutz (16.12.2026)

Nach einem Raid: services/discord-worker/src/guard.mjs (AutoMod-Regeln, Grenzen) und in index.mjs `protect` (`/admin/protect` schaltet alles ein), `punish`, `flood`, `blocks`. 10 s Slowmode, schlimme Inhalte 1 h Timeout, Spam 1 h und innerhalb von 30 Tagen danach Bann, ab 10 Beitritten pro Minute Einladungen 30 min aus. Team und Bots ausgenommen. Bildfilter und Verifizierungsstufe hat ein Teammitglied danach wieder ausgeschaltet. Pausiert: OBI-Mod für alle Minecraft-Versionen (mods/obi-mojmap-tmp baut für 1.21.11 mit Mojang-Namen, mods/obi-26-tmp ist der Versuch für 26.4, braucht Gradle 9.9 und .build-tools/jdk25).

# 1.0.6 gebaut, noch nicht veröffentlicht (16.12.2026)

OBI-Mod für sieben Versionsgruppen: 1.21.8 (auch 1.21.6, 1.21.7), 1.21.10 (auch 1.21.9), 1.21.11, 26.1, 26.2, 26.3, 26.4. Quelltext in Schichten: mods/onyx-cosmetics (1.21.11, die Grundlage), mods/obi-old (Schritt für Schritt zurück, yarn, Java 21), mods/obi-26 (nach vorn, Mojang-Namen, Java 25). Nach jeder Änderung an der Mod `scripts/build-mods.ps1` laufen lassen, das schreibt alle JARs nach resources/mods. Welche Version welche JAR bekommt: `mod_jar` in cosmetics.rs und `obiMod` in obiVersions.ts (Test vergleicht beide).

Geprüft mit echtem Spielstart und Bildern (VersionTest: Start, Laden, Fadenkreuz, Umrandung, Schwert, Flügel, durchsichtige Rüstung, alle Menüseiten, Pause, Himmel): 1.21.6 bis 1.21.10, 26.1.2, 26.2, 26.3, 26.4. Die fertige JAR in einem normalen Spiel: 1.21.6, 1.21.9 und mit Sodium + Iris (ohne Shaderpack) 1.21.8, 1.21.10; mit Sodium + Iris auch 26.4. Nicht geprüft: Start über den Launcher selbst in diesen Versionen, Party/LAN, lebende Menüszene (ohnehin aus), Inspizieren. 1.21.5 und älter fehlen (anderes Zeichensystem).

Vorrang: `import::tidy_once` schaltet vor dem Start Mods aus, die OBI-Designs verdecken, jede nur einmal (config/obi-cosmetics/mods-tidied.json), nie in fremden Spielordnern.

# 1.0.5 veröffentlicht (15.12.2026)

Update-Meldung: `firstTime` und Suche alle 30 Minuten in updates.ts, Fenster in UpdateNews.jsx, Windows-Meldung `update_alert` in main.rs (tauri-winrt-notification, Bild assets/branding/update.jpg). Geprüft mit einem Testbuild (Version 1.0.3, eigene App-Id), der das echte 1.0.4 fand. Nicht geprüft: Klick auf die Windows-Meldung. Nutzer sehen sie erst ab dem Update nach 1.0.5; bei geschlossenem Launcher kommt nichts.

Import: `is_client_own`, `OVERLAPS` und `tidy()` in import.rs. Mod-Ids von Modrinth und aus den öffentlichen Quelltexten; am echten OneClient-Ordner geprüft (35 weggelassen, 4 ausgeschaltet). Bei den anderen Clients nur mit nachgebauten Mods geprüft. Das OBI-Resourcepack steht ohnehin immer oben (cosmetics.rs).

# 1.0.4 veröffentlicht (15.12.2026)

Himmel-Auswahl aufgeräumt (22 Himmel mit echten Bildern) und einfacher einzustellen, Details im CHANGELOG. Am Himmel-Rendering hat sich nichts geändert.

„Rüstung & Hand“ im Ingame-Menü: SelfView (Werte, config/obi-cosmetics/selfview.json), SelfPage (Seite), ArmorFeatureMixin + EquipmentRendererMixin (durchsichtige Rüstung; der Verzauberungs-Glanz entfällt dabei), HeldItemRendererMixin. Im echten Spiel 1.21.11 geprüft mit `run-gametest.ps1 -Only selfview`, nicht zusammen mit anderen Rüstungs-Mods oder Shadern.

Import: `plan()` in import.rs liest fabric.mod.json jeder Mod; client-eigene Mods und alles, was ohne sie nicht startet, bleiben weg. An einem echten OneClient-Ordner geprüft: 35 von 149 Mods erkannt, Sodium Extra ausgeschaltet. Schon importierte Profile: siehe 1.0.5.

Profilbilder: profilePictures.ts, verkleinert auf 960 Pixel im localStorage (nicht in der Config).

# 1.0.3: Profil-Import repariert (15.12.2026)

import.rs liest NoRisk Client V3 (Pfade und Tabellen aus dessen öffentlichem Quelltext), ATLauncher, Store-Launcher und die Modrinth-Datenbank (rusqlite, immer aus einer Kopie). Geprüft mit nachgebauten Ordnern, nicht mit einer echten NoRisk-Installation. Nicht unterstützt: Feather (Ordner nicht belegt), GDLauncher.

# Private Übersicht (seit 15.12.2026 live)

https://obi-social.obiclient.workers.dev/zahlen, Schlüssel nur lesend, aus SHOP_ADMIN abgeleitet; `scripts/zahlen.ps1` legt die Desktop-Verknüpfung an. Server: stats.mjs (Tabellen tally, active; nur Tagessummen), stats-page.mjs, GET /api/stats, POST /api/get (Klick auf Herunterladen auf der Webseite). Automatische Updates werden nicht gezählt. Testkäufe (cs_test_) stehen getrennt; Stripe läuft noch im Testmodus.

# Projektstatus · Stand 15.12.2026 (1.0.2, Mod 1.0.2, veröffentlicht am 15.12.2026)

Himmelsmuster: sky_patterns.glsl im Mod ist die einzige Quelle (Spiel: SkyDome.drawPattern, Vorschau: skyPattern.ts importiert dieselbe Datei), Config-Feld layers. KI: Anfragen mit : 2 bekommen in core.mjs extend() (seen, wish, layers, redraw, EARLIER), ältere Launcher das alte Schema. Bildgedächtnis: studio/aiTalk.ts (nur im Arbeitsspeicher). Bild ändern: POST /v1/picture, gpt-image-2.5-flare, nur Premium, bis 80 % des Tagesbudgets. Geprüft: echte KI-Anfragen im Launcher (Himmel mit Bildänderung ganz, Items nur der Ausschnitt-Schritt), Spieltest pattern (alle 18 Muster, FPS wie ohne Muster auf diesem PC; schwächere Grafikkarten nicht gemessen).

# Projektstatus · Stand 15.12.2026 (1.0.1, Mod 1.0.1, veröffentlicht am 15.12.2026)

Rollen und Namen: `verifyProfile` in social-worker/src/identity.mjs prüft das von Mojang unterschriebene Profil (PROFILE_KEYS in mojang-keys.mjs), weil Mojang Cloudflare mit 403 abweist; genutzt von POST /api/link (obi-lobby) und POST /api/players (Tabelle `name`, Spieler mit Offline-IDs). Hilfe bei "ich sehe ihn nicht": POST /api/admin/look {id} mit dem Shop-Admin-Secret. Party-Einladung auch aus dem Launcher (friends_act "invite"). Server seit 15.12.2026 live. Geprüft: Spieltests peers und party gegen einen lokalen Server; offen: zwei echte Konten auf einem echten Server und das Verknüpfen im echten Chat.

# Projektstatus · Stand 15.12.2026 (1.0.0, Mod 1.0.0, veröffentlicht am 15.12.2026)

KI-Grenze seit 15.12.2026: 25 Anfragen pro Premium-Schlüssel in 14 Tagen (`OBI_PREMIUM_PER_PERIOD`), eigene Grenzen nur kleiner, außer bewusst mit „!“ (premium-keys.ps1 -Limit 100/14 -More). Neu: KI mit Bild. Server services/ai-proxy/core.mjs (PICTURE, CUT, gpt-6.1-terra; obi-ai seit 15.12.2026 live, `/health` meldet `images: true`), Launcher studio/picture.ts (Ausschneiden), PictureAttach.tsx, Figur am Himmel: figureMesh in skyMath.ts und SkyMath.java (Fingerabdruck-Test). Eigene Pixel: PixelEditor.tsx, `own` in items.json. Andere OBI-Spieler: ObiPeers.java, POST /api/players in social-worker; Rollen dort in der Tabelle role. Geprüft: echte KI-Anfragen mit einem gezeichneten Testbild (Totem, Block, Himmel, Skin, Messer) und echtes 1.21.11 mit ONYX_ONLY=picture und ONYX_ONLY=peers (Mitspieler nachgestellt). Nicht geprüft: zwei echte Konten auf einem echten Server, echte Fotos von Personen, Rollen-Seite mit echtem Konto. Grenze: ein 3D-Waffendesign aus dem AI Studio hat in der Hand Vorrang vor eigenen Pixeln.

# Projektstatus · Stand 11.12.2026 (0.0.41 veroeffentlicht am 13.12.2026, Mod 0.13.1: 44 Item-Stile, 44 Farbpaare, Server unter obiclient.workers.dev, Kasse mit Stripe)

Neu: Item-Designs. Katalog assets/obi/items.json (gilt für Mod und Launcher), gemalt in ItemPaint.java und gleich in studio/itemPaint.ts; Auswahl in item-designs.json (Launcher, src-tauri/src/items.rs) und config/obi-cosmetics/items.json (Spiel). Premium-Sperre: Launcher merkt den Tarif des KI-Servers eine Woche, das Spiel den aus dem Shop. "Deine Mods" im Spiel: ProfileMods.java, Schalter in mods-next.json, angewendet vom Launcher beim nächsten Start. Geprüft in echtem 1.21.11 (ONYX_ONLY=menu, wear, lobby). Nicht geprüft: Spielstart über den fertigen Launcher mit echtem Konto und Premium. Der KI-Server obi-ai ist seit 11.12.2026 auf diesem Stand.

# Projektstatus · Stand 11.12.2026 (0.0.39, Mod 0.12.6, veröffentlicht)

Neu: OBI Pass. Server services/social-worker/src/pass.mjs (POST /shop/play alle fünf gespielte Minuten, zählt nur nach der Uhr und höchstens 120 Punkte Spielzeit am Tag; tests/pass.test.ts), Mod ObiPass + ObiShop.beat. Die Minuten meldet das Spiel selbst; ein Betrüger kann also höchstens so viel bekommen wie jemand, der wirklich so lange spielt. Anmeldung: Rückruf auf 127.0.0.1 und [::1], immer Antwort 200. Ob das die Meldung „bad request“ des Freundes war, ist nicht bestätigt. Am 11.12.2026 veröffentlicht: GitHub obi-releases v0.0.39, obi-social, obi-ai und die Webseite https://obi-client.obiclient.workers.dev (Impressum fehlt, Bezahlen geschlossen). Offen: ein volles Outfit senkt die FPS im Test von 1552 auf 580.

# Projektstatus · Stand 11.12.2026 (0.0.38, Mod 0.12.5, nur lokal)

Neu: Cosmetics kosten 100 bis 1000 Tokens, Outfits bis 3000 (meist ab 1000), Premium 4,99 €. Kauf über PayPal in services/social-worker/src/store.mjs, mit nachgebautem PayPal getestet, mit echtem noch nicht. Einrichten: scripts/paypal-einrichten.ps1. Bewertungen freigeben: scripts/bewertungen.ps1. Gekaufte Schlüssel gelten im AI Studio erst nach dem nächsten Hochladen von obi-ai (noch nicht erlaubt).

## Davor (0.0.35)

Neu: Webseite in apps/website (statisch, ohne Build; Seiten aus scripts/website-pages.mjs, Bilder und 3D-Modelle aus scripts/website-assets.mjs, Vorschau mit `node scripts/website-serve.mjs`). Noch nicht online; Impressum fehlt, Bezahlen gesperrt. Premium: 236 Cosmetics, davon 17 Flügel.

# Projektstatus · Stand 11.12.2026 (0.0.34, Mod 0.12.1, nur lokal)

Neu: Preise auf Nutzerwunsch gesenkt, einzelne Cosmetics höchstens 800 Tokens (etwa 7,99 €), Aufteilung unverändert.

# Projektstatus · Stand 11.12.2026 (0.0.33, Mod 0.12.0, nur lokal)

Neu: Shop. Preisliste `assets/obi/shop.json` (gemacht von scripts/shop-catalog.mjs, gilt für Mod und Server), Server `services/social-worker/src/shop.mjs` + `shop-object.mjs` (Durable Object SHOP: Tokens, Premium, Käufe, Codes, Buch mit einmaligen Belegen; Admin-Wege nur mit Secret SHOP_ADMIN), Mod `ObiShop` (was gehört dir), `ObiMarket` (Markt), `Outfit.trying` (Anprobe). Geprüft: tests/shop.test.ts und Spieltest ShopTest (ONYX_ONLY=shop) in echtem 1.21.11 gegen wrangler dev mit Testschlüssel. Server seit 11.12.2026 live (Nutzer-OK), Codes lassen sich dort erstellen (Admin-Schlüssel liegt außerhalb des Projekts unter %USERPROFILE%\.obi-admin). NICHT geprüft oder offen: Einlösen und Kaufen mit echtem Konto, kein Zahlungsanbieter (Tokens nur per Code oder Admin), Premium-Schlüssel-Abfrage beim KI-Server (Service-Binding) nur gegen fehlenden Server geprüft, Premium aus dem Shop schaltet die KI im Launcher noch nicht frei. Die Minecraft Usage Guidelines (gelesen 11.12.2026) verbieten Mods, die prüfen, ob jemand etwas außerhalb des Spiels gekauft hat, und den Verkauf von Umhängen; der Nutzer entscheidet vor der Veröffentlichung. obi.gg ist vergeben.

# Projektstatus · Stand 11.12.2026 (0.0.32, Mod 0.11.0, nur lokal; 0.0.31 veröffentlicht am 11.12.)

Neu: Garderobe. `wear/*` enthält alle Teile als Voxel-Modelle im Code (Wings, Heads, Things, Capes, Limbs, More, Extra, Sets; gezeichnet über `Outfit` in Welt, Inventar und Menüs, Auswahl in `ObiWardrobe` und `ObiMenu`, gespeichert in config/obi-cosmetics/wardrobe.json). Geprüft: `WardrobeTest` (JUnit: Namen eindeutig, jedes Teil zeichnet, Outfits gültig) und Spieltest ONYX_ONLY=wear in echtem 1.21.11. Freunde laufen nur noch über Microsoft (`social.rs`); der Party-Spieltest läuft gegen wrangler dev mit simulierten Freunden, ein echter Microsoft-Freund wurde NICHT hinzugefügt. KI je Studio-Bereich: ai-proxy/prompts, real gegen OpenAI geprüft; der Worker obi-ai ist NICHT neu hochgeladen und muss vor oder mit 0.0.32 hochgeladen werden (neue Arten „anim“ und „outline“).

# Projektstatus · Stand 11.12.2026 (0.0.31, Mod 0.10.0, nur lokal; 0.0.30 veröffentlicht am 10.12.)

Neu: `ObiMenu` (Karten), `Kit.style`/`Kit.rad` (Oberfläche aus config/obi-cosmetics/style.json, geschrieben von `cosmetics::style_save`), `Input` (Textfeld), `ObiModel` (mehrere 3D-Vorschauen je Bild), Freunde/Party (`ObiSocial`, `ObiParty`, `ObiFriends`, `ObiTunnel`, services/social-worker), News (`ObiNews`, assets/obi/news.json), Launcher `social.rs` + `Friends.jsx`. Geprüft mit echtem Spielstart 1.21.11: PartyTest (ONYX_ONLY=party gegen wrangler dev mit simulierten Freunden, Server-Status durch den Tunnel; ONYX_ONLY=look für Oberflächen und Menü). Anmeldenachweis des Launchers gegen die Prüfung des Servers mit Testschlüsseln geprüft. NICHT geprüft: Server noch nicht hochgeladen, Beitritt mit zwei echten Konten, echte Mojang-Zertifikate, Microsoft-Freunde. Der Tunnel zählt auf das Gratis-Kontingent von Cloudflare.

# Projektstatus · Stand 10.12.2026 (0.0.30, Mod 0.9.0, nur lokal)

Neue Lobby (`ObiHome`), Escape-Menü + Welt-Einstellungen (`ObiPause`), Ladebildschirm (`ObiSplash.wait`), gemeinsame Bausteine `Kit`/`Soft`/`Tap`/`Worlds`/`WorldShot`. Geprüft mit echtem Spielstart 1.21.11 (`LobbyTest`, ONYX_ONLY=lobby): alle Designs, Panels, Spielmodus/Schwierigkeit/Befehle übernehmen, Weltbild, Spielen-Knopf, Minecraft-Menü. Zusammen mit Sodium 0.8.14, Iris 1.10.8 (ohne Shaderpack), ImmediatelyFast, Essential, MoreCulling, Mod Menu gestartet und ohne Fehler. Nicht geprüft: Mehrspieler-Server, LAN mit zweitem PC, Shaderpacks. Live-Szene (`ObiStage`) und Videos sind abgeschaltet (nur mit -Dobi.scene=true).

# Projektstatus · Stand 07.12.2026 (0.0.17 veröffentlicht)

0.0.16 (Mod 0.6.9): Designs greifen mit Vanilla-1.21.11-Profilen (Auto-Fabric), vollständiger Profil-Import, Tool-Animationen mit Vorschau/KI/Video, 16 Himmel, OBI-Ladebildschirm und Titelbild mit Skin, Profilbilder, einfacher Sound-Bereich. 

0.0.17: Community nutzt die öffentliche OBI Lobby (Cloudflare-Worker services/community-worker, Slow-Mode 15 s); „Eigenen Community-Server erstellen“ legt private Räume an. Testversion 0.0.18 (Mod 0.7.0, nur lokal, nicht veröffentlicht): neue Start-Animation und Welt-Ladebildschirm, Titelbild mit deinem Skin im Boot / schwimmend / laufend, eigenes Hauptmenü links, ein Design pro Werkzeug, exaktes Fadenkreuz in Bildschirmpixeln, Video-Ablage repariert, lesbare Import-Namen. Testversion 0.0.19 (Mod 0.7.1, nur lokal): OBI-Hauptmenü im Liquid-Glass-Stil ersetzt den Titelbildschirm (ObiHome, Glass, GlassButton; TitleScreen behält seine Klasse) mit Weiterspielen-Karte. Testversion 0.0.20 (Mod 0.7.2): Menü in Instrument Sans (Bitmap-Schrift, scripts/make-ui-font.mjs), 3D-Spieler (ObiActor) zieht das OBI-Panel herunter (Himmel umschalten über library/skies.json und choice.json, OBI-Chat über chat.json vom Launcher). Testversion 0.0.21 (Mod 0.7.3): ObiLife (Fische, Vögel, Funken je Welt), Akzentfarbe aus actor.json, eigener Klick-Sound, Schwert-Auswahl im Panel (library/weapons.json, Pack-Umschaltung mit Reload, choice.json "weapon"), OBI-Wartebildschirm für MessageScreen/ProgressScreen/Reload, Menü-FPS bis 240, G1-Startflags und -Xms. Testversion 0.0.22: Studio-Werkzeugleiste (DesignEditor tool-strip), Mods an/aus (mods::set_enabled, .disabled, mod_toggle), Import mit Welten und OneClient (import::copy_content with_worlds), Reparatur nach Absturz (repair.rs, repair_diagnose/repair_apply, Flag repair-java-official/<profil>). Testversion 0.0.23 (Mod 0.8.0): Absturz beim Start behoben (LoaderCircle-Import, Guard in main.tsx), Skin-3D-Layer (voxelPart in SkinPreview3D, Mod 3dskinlayers per mod_install), Hauptmenü mit DESIGN/CHAT/SKY-Kästen (ObiHome, library/designs.json mit fertigen Item-Definitionen, choice.json design.<slot>), Stuhl-Leerlauf, mehrere Chats im Menü (chat.json chats[]), Community mit allgemeinem Chat, 6-stelligen Codes (POST /api/create), Slow-Mode pro Chat und Mod-Bot (Worker nicht deployt). Testversion 0.0.24 (Mod 0.8.1): Schnur und Laufweg beim Aufziehen (ObiHome.actorX/walk/cordX, GO), Klappstuhl, Himmel-Thumbnails (Glass.sky aus SkyConfig), Slur-Stämme im Filter (moderation.mjs SLUR_STEMS), Studio-Leiste umbrechend, Toast-Fix. Testversion 0.0.25 (Mod 0.8.2): OBI-Menü im Spiel (ObiMenu, Rechts-Shift und Pausemenü-Knopf GameMenuScreenMixin; Schalter in config/obi-cosmetics/ingame.json über Visuals.raw/withSwitches, nur Ausschalten von Launcher-Einstellungen), Essential-Seitenleisten auf dem OBI-Hauptmenü aus (EssentialCompat: setzt per Reflection Essentials eigenes Menü-Layout OFF nur solange das OBI-Hauptmenü offen ist, Rückstellung beim Verlassen und notfalls beim nächsten Start über config/obi-cosmetics/essential.txt; im Spieltest mit Essential 1.5.2.1 geprüft, Mixin ging nicht, da Essential seine Klassen erst nach den Mixin-Configs lädt), Mojang-Ladebild ersetzt (LoadingScreenMixin-Redirects, SplashOverlayInvoker), Fall-Auftritt (ObiHome.drop), glattes Fadenkreuz (Smooth.java, crosshair.smooth, Stile ring/none). Testversion 0.0.26 (Mod 0.8.3): Ingame-Menü flüssig wie OneClient (ObiMenu: Ein-/Ausblenden, gleitende Seitenleisten- und Tab-Markierung, Karten nacheinander, weiches Scrollen, Detailseite mit animiertem Schalter, eigener Glas-Hinweis statt Vanilla-Tooltip), Kamerafahrt ins Titelbild (MenuStyle.frame/intro: 3,2 s Schub mit Tiefenunschärfe über ObiImages.titleBlur und Abblende aus Schwarz; Higgsfield-Videos nicht gemacht, zu wenig Credits). Testversion 0.0.27 (Mod 0.8.4): Umhang als Stoff (CapeCloth: 16 Streifen mit Verzögerung und Welle aus den Vanilla-Umhangwinkeln field_53536-38, CapeFeatureMixin überspringt das Vanilla-Brett nur für den eigenen Spieler mit OBI-Umhang ohne Elytra; Spieltest CapeTest, ONYX_ONLY=cape). Testversion 0.0.28 (Mod 0.8.5): Welt-Filme aus den Greenscreen-Aufnahmen des Nutzers hinter dem OBI-Hauptmenü (scripts/green-films.mjs: findet den grünen Spieler je Bild, Viterbi-Pfad durch die Grün-Flecken, Kamera-Anteil über Boden-Blockvergleich, Laufrichtung in 8 Stufen, rechnet ihn heraus und schreibt resources/films/<welt>.obif (JPEG 1280x720, 30 fps, 1 s Überblendung, nicht im Git), studio/tracks/<welt>.json und Standbild hold-<welt>.jpg; Ocean mit eigener Unterwasser-Grünregel). Skin-Szene: studio/worldActor.ts rendert 8 Laufrichtungen plus Stehen, meta.track trägt den Weg Bild für Bild, ObiScene.drawTrack spielt ihn synchron zum Film ab, danach steht der Skin am letzten Punkt; cosmetics::scene_meta prüft track, cosmetics::film_apply kopiert den Film. Dev-Prüfung: scripts/scene-lab.mjs, Spieltest FilmTest (ONYX_ONLY=film). Testversion 0.0.29 (Mod 0.8.6): Live-Szene statt Film (ObiStage): scripts/scenes/build-scenes.mjs liest die Flashback-Replays (flashback.mjs: Segmentformat, move_entities, Spielpakete 774 für Boot/Pose/Paddel/Zeit) und Editor-States (Kamera-Keyframes, Flashback-SMOOTH-Spline je Tick vorberechnet), schneidet aus der Welt „Neue Welt“ 13 Chunks um Kamera- und Spielerweg aus (nbt.mjs, level.dat: nur Vanilla-Datapack, Zuschauer, Spielregeln aus) und schreibt resources/scenes/<welt>.zip (nicht im Git). cosmetics::scene_apply kopiert sie nach config/obi-cosmetics/scene.zip; Schalter menu.scene. Im Spiel: IntegratedServerLoader auf <gameDir>/obi-scene, Lade-/Speicherbildschirme unterdrückt (MinecraftClientMixin.setScreen), TitleScreen pausiert nicht (TitleStageMixin), Kamera per StageCameraMixin (Catmull-Rom durch die Tick-Kamera), FOV 100 (StageFovMixin), max. 12 Chunks (StageViewMixin), Darsteller ObiStage.Actor (OtherClientPlayerEntity, Position vor dem Vanilla-Tick für Gliedmaßen), Boot als Client-Entity, Kopf folgt am Ende der Maus. Spieltest StageTest (ONYX_ONLY=stage, ONYX_SCENES, ONYX_WORLDS). Arbeitsplan danach: Studio-Waffen aufräumen, Mods per Klick, Import mit Welten, Startfenster mit Auto-Reparatur, Skin-3D-Layer.

# Projektstatus · Stand 06.12.2026 (0.0.10 + Unveröffentlicht)

## 0.0.12 (unveröffentlicht, PR #7)

- Tarif-Knopf unten links (`PlanButton` in `studio/premium.tsx`), Premium-Monatslimit + Owner-Schlüssel im Worker und Node-Server (`planOf`, `PREMIUM` in `core.mjs`), Planeten mit weichem Rand und nach den Vanilla-Sternen gezeichnet (`SkyDome.renderFront`, Mixin TAIL von `renderCelestialBodies`), neue Inspects toss/edge/heft (`InspectAnim` ↔ `animPose.ts`).
- Getestet: Vitest 156, Rust 31, Java-fx 30, Playwright 11/12 (der 12. schlägt in der Cloud schon vorher fehl), Vorschau-Screenshots.
- Offen am PC: Worker neu hochladen, Owner-Schlüssel mit `scripts\premium-keys.ps1 -Owner -Key …` eintragen, Mod bauen, im Spiel prüfen (Planeten vor Sternen, neue Inspects; Mixin-TAIL nicht in der Cloud kompilierbar).

## Echte Studio-KI, Premium, Animationen, Himmel-Objekte (unveröffentlicht, PR #7)

- Fertig und getestet (Vitest 154, Rust 31, Java-fx-Tests, Playwright Studio-Tests, Screenshots): KI-only-Chat mit Antworttext, Web-Nachschlagen (`designWithLookup`), Freikontingent 3 Anfragen/14 Tage (`Quota` in `services/ai-proxy/core.mjs`, Worker-Tabelle `free`), Premium-Sperre der Regler (`studio/premium.tsx`), Skin-Malschicht, Tool-Animationen cleave/scoop/smash + Keyframes (`animPose.ts` ↔ `AnimKeys.java`), Blockumrandungs-Stile (`OutlineFx.java`), Himmel-Objekte (`skyMath.objectsMesh` ↔ `SkyMath.objectsMesh`).
- Offen am PC: Worker neu hochladen, `OBI_PREMIUM_TOKENS` setzen, prüfen ob gpt-6-luna die Websuche (Responses API) und die neuen Schemas annimmt; Mod bauen (SkyConfig/SkyDome, Visuals, ToolSwing, InspectAnim geändert) und im Spiel prüfen.
- Grenze: Freikontingent hängt an Installations-ID und IP, lässt sich mit Aufwand umgehen (kein Konto-System).

## Studio-Ausbau: eigene KI-Modelle, Capes, Fadenkreuz, Sound, Client Preset (unveröffentlicht)

- Fertig im Launcher und getestet (Vitest, Rust-Tests, Browser-Vorschau mit simulierten KI-Antworten): eigene KI-Modelle aus Formen (`studio/freeModel.ts`), Himmel mit exakten Farben und Polarlicht links→rechts, Foto-Himmel per KI (`photoGridText`), neue Bereiche Capes (`CapeEditor.tsx`), Fadenkreuz (`CrosshairEditor.tsx`), Sound (`sound.ts`, `SoundEditor.tsx`), Client Preset (`preset.ts`, `PresetEditor.tsx`, `src-tauri/src/preset.rs`), 12 eigene Skin-Looks.
- KI-Server: Aufgaben `crosshair`, `cape`, `sound`, `preset`; eigene Modelle bis 16 000 Zeichen, Foto-Raster bis 2000 Zeichen. Noch nicht gegen die echte gpt-6-luna-API geprüft (Worker neu hochladen und am PC testen).
- Offen am PC: Mod bauen (SkyConfig/SkyDome/SkyMath, Visuals/Crosshair geändert), Spieltest von Polarlicht links→rechts, Pixel-Fadenkreuz, Cape-Motiv, Preset in options.txt (Schlüssel nach Wiki-Stand 1.21.10).
- Sounds sind im Spiel noch nicht angebunden (braucht OGG-Encoder und Mod-Update), im Studio als „noch nicht angebunden“ gekennzeichnet.

## Launcher-Stile und Skin-Editor (unveröffentlicht)

| Teil | Stand | Nachweis |
|---|---|---|
| 6 Launcher-Stile (`uiStyle` in TS-Typ, TS-Validierung, Rust-Struct mit `serde(default)`) | ✅ Browser | Vitest `older configs get the Obsidian launcher style…`, Rust `ui_style_defaults_for_old_configs_and_rejects_unknown`, Playwright „launcher style is picked…“, Screenshots aller Stile auf Home/Studio/Einstellungen |
| Skin-Editor: 7 Grundmodelle, Farben, Muster, Zeichen, Oberfläche, 3D-Vorschau, Satz-Eingabe | ✅ Browser | Vitest `tests/skin.test.ts` (8), Playwright „skin editor builds a skin…“ |
| Skin speichern + ins Spiel bringen (Launcher: `skin_get`/`skin_save`, PNG 64×64 geprüft, Paket + `visuals.json`) | ✅ Rust-Test | `own_skin_is_checked_written_and_switched_off` |
| Mod 0.4.0: eigener Skin + Arm-Typ über `PlayerCapeMixin` | ⚠️ nicht gebaut | Cloud kann die Mod nicht bauen (maven.fabricmc.net gesperrt). Auf dem PC bauen, JAR nach `apps/launcher/src-tauri/resources/obi-cosmetics.jar` kopieren, im Spiel prüfen |
| KI-Schema für Skins (`ai/design/skin.schema.json`) | ⚠️ ungetestet mit Modell | Schema = Editor-Auswahl (Vitest); Adapter nicht auf Skins trainiert |

## Community-Chat (unveröffentlicht)

| Teil | Stand | Nachweis |
|---|---|---|
| Selbst-hostbarer Chat-Server (Kanäle, Regeln mit Version, Wortfilter, Links/Caps/Spam, Ratenlimit, Melden mit Auto-Ausblenden, Admin: stummschalten/ausschließen/ausblenden, Speicherung) | ✅ | Vitest `community-server.test.ts` 10/10 |
| Community-Seite im Launcher (Server-Adresse, Beitreten mit Regeln, Chat, Melden, eigenes Stummschalten) | ✅ Browser-Vorschau | Playwright „two players chat …“ (zwei Nutzer, echter Server) |
| Rust-Brücke `community_request` + Config-Feld `communityServer` | ✅ unit-getestet | Rust `community::tests` 3/3, `community_server_is_optional_and_validated` |
| Chat in der echten Windows-App gegen einen Server im LAN | ○ ungeprüft | auf dem PC des Eigentümers testen |
| Öffentlicher Server, Namen mit Minecraft-Konto verknüpft, Freundesliste, Direktnachrichten | ○ offen | Server ist bewusst nicht öffentlich eingerichtet |
# Projektstatus · Stand 05.12.2026 (0.0.9, Branch claude/project-thread-9hprfw)

## Fake-Hand + 3D-Waffen & Tools (0.0.9)

| Teil | Stand | Nachweis |
|---|---|---|
| 24 eigene, glatte Grundmodelle: Klinge (Messer, Karambit, Butterfly, Katana, Schwert, Dolch, Machete), Spitzhacke ×3, Axt ×3, Schaufel ×2, Streitkolben ×3, Speer ×3, Bogen ×3 | ✅ Vorschau | Vitest `tests/tools.test.ts` (alle 24 bauen sauber, < 40.000 Dreiecke mit Hand), Kontaktbogen-Screenshots |
| Fake-Hand (Handschuh, fingerlos, taktisch, Panzer, bloße Hand, aus) + Ego-Sicht-Vorschau mit Vanilla-Kameramathe | ✅ Vorschau | Vitest „first-person math“, Playwright „studio tool kit …“ |
| 12 Lackierungen, 4 Glanzstufen, Leuchten, Idle-Animation (schweben, pulsieren), rückwärts halten | ✅ Vorschau | Vitest |
| Mod 0.5.0: Mesh v2 (Hand nur in Ego-Sicht, links gespiegelt, Idle, 3 Bogen-Spannstufen) | ⚠️ geschrieben, nicht kompiliert | `MeshDataTest` 4/4 (JUnit standalone); Mod-Build in der Cloud gesperrt (maven.fabricmc.net) |
| Launcher schreibt Tools ins Ressourcenpaket (`cosmetics.rs`, `Active.tools`) | ✅ | Rust-Tests cosmetics 8/8 |
| KI: Regeln, Schema, Trainingsdaten-Generator | ✅ / Training ❌ offen | Rust `tool_schema_keeps_the_trained_field_order`; Training auf dem PC |
| Im echten Spiel geprüft | ❌ offen | Mod auf dem PC bauen, Jar nach `resources/` kopieren, Spielstart |

## Himmel-Presets (unveröffentlicht)

- 8 fertige Himmel im Himmel-Bereich (`SKY_PRESETS` in `studio/sky.ts`), Bereich kompakter (`.sky-mode` in `onyx.css`). Getestet: Vitest + tsc. Offen: Blick im Spiel, Browser-Screenshot.

## Himmel in echtem 3D (unveröffentlicht)

| Teil | Stand | Nachweis |
|---|---|---|
| Gemeinsame Himmelsgeometrie Launcher ↔ Mod (`skyMath.ts` ↔ `fx/SkyMath.java`) | ✅ | Vitest `skyMath.test.ts`: javac baut die Java-Seite, beide liefern dieselben Punkte und Farben |
| Vorschau: Tageszeit, Sonne/Mond-Bahn und -Größe, Sichtfeld 70°, 3D-Polarlicht, Planeten mit Ring-Schatten | ✅ im Browser | Playwright-Screenshots (Cloud) |
| Realistische Planeten (5 Typen), hohes Polarlicht, Milchstraße mit Staubband + Sternfeld | ✅ im Browser | Java-Zwilling per Test gleich; Referenzen in `docs/design-references/himmel/` |
| 8 neue Stimmungen, Gasnebel | ✅ | Vitest „more sky variety“ |
| Himmel aus Foto (Boden-Erkennung, nahtloses Panorama, Regler) | ✅ im Browser | Vitest „sky from a photo“, Rust `sky_photo_and_nebula_are_passed_and_checked` |
| Mod `SkyDome`/`SkyConfig` mit SkyMath, Foto-Kuppel | ⚠️ geschrieben, nicht kompiliert | Mod-Build und Spieltest nur am PC (Fabric-Maven in der Cloud gesperrt) |
| Design-KI kennt neue Stimmungen/Gasnebel nur über das Schema | ⚠️ | beim nächsten LoRA-Training Beispiele ergänzen |

## OBI Client: Effekte (0.0.8)

| Teil | Stand | Nachweis |
|---|---|---|
| Umbenennung ONYX → OBI Client (sichtbare Namen; interne IDs wie `de.onyx.client` bleiben für Datenkompatibilität) | ✅ | Playwright 7/7, Aufräumen alter Dateien im Rust-Test |
| Fadenkreuz, Block-Umrandung, Schlag-Animation, Umhang, Glanz (Mod 0.3.0) | ✅ im Fabric-Testclient | Client-Gametest-Screenshots visuals-01 … 03 |
| Studio-Bereich „Effekte“ mit Satz-Eingabe und Vorschau | ✅ | Vitest 48/48, Playwright „effects tab …“, Rust `visuals_are_clamped_written_and_cleaned_up` |
| Name „OBI“ vor Veröffentlichung prüfen (Baumarktkette) | ⚠️ offen | |
| Sprung-Kreise, Schritt-Kacheln, Inspect (Karambit/Hochwerfen/Drehen), Flügel, Krone/Heiligenschein: Launcher-Teil | ✅ | Vitest 50/50 (neue Chat- und Clamp-Tests), Playwright „effects tab turns on wings …“, Rust `new_effects_alone_install_the_mod` + erweiterter Visuals-Test (desktop 14/14) |
| Dieselben Effekte im Mod (0.4.0): Logik | ✅ unit-getestet | JUnit `FxTest` 13/13 (Konfig, Sprung/Schritt-Erkennung, Limit 48, Inspect-Posen, Flügel/Krone-Geometrie) |
| Dieselben Effekte im Mod (0.4.0): Spiel-Anbindung (Mixins, Zeichnen) | ⚠️ geschrieben, nicht kompiliert | In der Cloud war maven.fabricmc.net gesperrt. Mixin-Ziele gegen Yarn 1.21.11 abgeglichen. Auf dem PC: `gradlew build test runClientGameTest` (Screenshots fx-01 … fx-04), dann JAR nach `apps/launcher/src-tauri/resources/obi-cosmetics.jar` kopieren |

## KI-Editor Schwert + Himmel (0.0.7)

| Teil | Stand | Nachweis |
|---|---|---|
| Chat + 3D-Vorschau (three.js), glatte 3D-Schwerter, 3D-Import (.glb/.obj/.fbx/.stl) | ✅ | Vitest 46/46, Playwright 6/6 (inkl. OBJ-Import) |
| Design-KI (Qwen3.5-2B + eigener LoRA „design4“) | ✅ deutlich besser | ONYX-AI-Lab/v4-design/eval_bad.py, 79 frische schlechte/vage Sätze, KI allein ohne Stichwort-Schicht: ohne LoRA 55/79 (70 %), mit LoRA 75/79 (95 %). Die 9 Sätze des Eigentümers (mit Tippfehlern) KI allein 6/9; in der App mit Tippfehler-Korrektur + Stichwort-Schicht 9/9 (Vitest) |
| Tippfehler-Korrektur vor KI und Stichwörtern | ✅ | `typos.ts`, Tests „sloppy sentences from the owner“ |
| Schwert im Spiel (Mod 0.2.0, `onyx:mesh`) | ✅ im Fabric-Testclient | Client-Gametest-Screenshots Ego + Third Person |
| Himmel im Spiel (Verlauf, Milchstraße, Polarlichter, Planeten, Lichtstreifen) | ✅ im Fabric-Testclient | Client-Gametest-Screenshots sky-00 … sky-06 |
| Karambit ist kein Wert im KI-Schema | ⚠️ | wird von der Stichwort-Schicht gesetzt; beim nächsten Training ins Schema aufnehmen |
| Echter Spielstart über ONYX mit Konto | ❌ offen | wie jeder Spielstart: wartet auf Login-Freigabe |
| Fake-Arme mit Inspect-Animation | ○ geplant (Schritt 2) | |
| Spitzhacke, weitere Items, Skins | ○ geplant | |


Version im Build: 0.0.7 (mit Auto-Update). Meilenstein v0.1.0 „Functional Launcher“ ist bis auf den echten Login- und Spielstart-Nachweis umgesetzt.

## Meilenstein v0.1.0

| # | Funktion | Stand | Nachweis |
|---|---|---|---|
| 1 | Nativer Windows-Build | ✅ funktioniert | `build-windows.ps1` grün, EXE startet und reagiert (isolierter portabler Start) |
| 2 | Microsoft-/Minecraft-Auth | ⚠️ implementiert, nicht abgenommen | PKCE + Loopback, Xbox/XSTS/Minecraft, Ownership-Check, Credential Manager; eigene Client-ID hinterlegt. Kein echter Login durchgeführt |
| 3 | Java erkennen/installieren | ✅ | Live: Java 21 erkannt bzw. offizielle Mojang-Runtime installiert |
| 4 | Download inkl. Libraries, Assets, Natives | ✅ | Live 02.12.: 1.21.11, 4.670 Dateien geprüft |
| 5 | Startlogik JVM-/Spielargumente | ⚠️ implementiert + unit-getestet | echter Spielstart braucht gültige Sitzung |
| 6 | Profile: Version, RAM, Spielverzeichnis | ✅ | Spielverzeichnis pro Profil neu (optional), Tests TS + Rust |
| 7 | Fortschritt + verständliche Fehler | ✅ | Fortschritt im Start-Button, DE/EN-Fehlerhilfe (`errors.ts`) |
| 8 | Persistenz Profile/Einstellungen | ✅ | atomare JSON-Speicherung, Korruptionsschutz, Tests |
| 9 | Fabric | ⚠️ Installation ✅, Spielstart ungeprüft | Live: Fabric 0.20.1, 84 Classpath-Einträge |
| 10 | Ausführbare Windows-Version | ✅ | `artifacts/ONYX.exe`, `ONYX-0.0.1-Setup.exe`, portable ZIP |

## Tests (letzter Lauf 02.12.2026, Runde 3)

- Vitest 15/15, Playwright 4/4, Rust: game-launcher 19/19, authentication 8/8, desktop 5/5. TS-/Vite-Build und Release-Build grün.

## Login-Diagnose

Nutzer sah nach Browser-Anmeldung keine Reaktion. Ursachen behoben: Dialog-Schließen brach Anmeldung ab, Fehler waren unsichtbar, Callback brach bei leerer Vorverbindung ab. Installierte Version unter %LOCALAPPDATA%\ONYX Client war vom 30.11. und muss durch den neuen Installer ersetzt werden. Jeder Schritt steht jetzt in launcher.log (Einstellungen › Logs anzeigen).

## Mods (neu, Runde 4)

Modrinth-API (öffentlich, ohne Schlüssel): Suche, Installation inkl. Pflicht-Abhängigkeiten, Entfernen, .jar-Import. Live geprüft am 02.12.: „Sodium Extra“ für 1.21.11 installiert, „Sodium“ automatisch als Abhängigkeit. Manifest pro Profil: `<Spielverzeichnis>/mods/.onyx-mods.json`. Ein echter Spielstart mit Mods steht wie jeder Spielstart noch aus (Login-Freigabe).

**Runde 6 (0.0.3):** Ressourcenpakete, Shader (Iris automatisch), Modpacks (.mrpack → neues Profil) und die Loader Quilt, NeoForge, Forge. Live geprüft am 02.12. für 1.21.1: Quilt 0.24.0, NeoForge 21.1.268 und Forge 52.1.20 installiert (Versions-JSON zusammengeführt, Java 21); Modpack „Fabulously Optimized“ 14.1.2 mit 51 Dateien installiert. Bekannte Einschränkung: ONYX installiert die aktuelle stabile Loader-Version, nicht exakt die im Modpack genannte. Spielstart mit diesen Loadern ist wie jeder Spielstart noch ungetestet (Login-Freigabe).

**Pakete (05.12.):** fünf kuratierte Mod-Pakete in `apps/launcher/src/prototype/modPacks.js` (Basis, Max FPS, Entspannt, SMP, Schöne Grafik), Details live über `mod_projects`. Slugs am 05.12. per Modrinth-API auf Fabric-Build für 1.21.11 geprüft (ModernFix bewusst nicht drin: kein 1.21.11-Build). Installation eines ganzen Pakets in der Desktop-App noch nicht auf dem PC getestet; ein Spielstart mit allen Paket-Mods zusammen ebenfalls nicht.

**CurseForge:** nicht angebunden. Die CurseForge Core API verlangt einen API-Schlüssel, der über die CurseForge-Konsole (console.curseforge.com) beantragt und von CurseForge freigegeben wird; zusätzlich dürfen Mods mit gesperrter Drittanbieter-Verteilung nicht automatisch heruntergeladen werden. Ohne Schlüssel wird nichts eingebaut. Sobald ein Schlüssel vorliegt: im Credential Manager speichern, nicht im Code.

## Updates

Tauri-Updater eingebaut, Signaturschlüssel unter %USERPROFILE%\.onyx-signing (nicht im Repo, muss gesichert werden). Offen: öffentliches GitHub-Repository `onyx-releases` anlegen und ersten Release hochladen (docs/UPDATES.md). Der eigentliche Update-Vorgang ist erst mit Version 0.0.3 gegen 0.0.2 testbar.

## Blocker (extern)

1. **Echte Anmeldung durch den Eigentümer.** Client-ID `aa50b5af-1c39-493e-b932-8ce8518dd09f` ist registriert (Personal Microsoft Accounts, Redirect `http://localhost`).
2. **Minecraft-API-Freigabe (beantragt am 02.12.2026, Antwort ausstehend):** Neue Azure-Apps werden von `api.minecraftservices.com` (`login_with_xbox`) abgelehnt, bis Mojang/Microsoft die App für die Minecraft Java API freigibt (Antrag über das offizielle Formular für Drittanbieter-Launcher). Ohne Freigabe zeigt ONYX „Minecraft hat die Anmeldung abgelehnt …“ (HTTP 403). Nicht umgehbar und wird nicht umgangen.

## Platzhalter (bewusst deaktiviert/gekennzeichnet)

AI Studio (Entwürfe nur in der Sitzung; optionaler lokaler KI-Vorschlag im Test, siehe docs/AI_SYSTEM.md, Paket noch nicht ausgeliefert), Community-Freundesliste, Designs-Tabs Skins/HUD/Sounds. Funktional sind Welt-/Akzent-Presets.
AI Studio (Entwürfe nur in der Sitzung; optionaler lokaler KI-Vorschlag im Test, siehe docs/AI_SYSTEM.md, Paket noch nicht ausgeliefert), Community, Designs-Tabs HUD/Sounds. Funktional sind Welt-/Akzent-Presets.

## Bekannte Lücken

Kein Download-Abbruch, kein Byte-Fortschritt, Versionen vor 1.13 (Legacy-Assets) abgewiesen, Builds unsigniert, Installer nicht auf frischem Windows geprüft, natives Fenster des neuen Designs nur per Start-Smoke-Test geprüft.

## 07.12.2026 – separate Werbeproduktion
launch-trailer/: geprüfte lokale Schnittfassung mit Original-Audio, 1080 × 1920/60 FPS. Keine Änderung des Produktstands. Higgsfield-Integration wartet auf die Kontoverbindung. Prüfbericht: launch-trailer/analysis/QA.md.


Trailer aktuell: OBI Client, neu gestaltete TikTok-Fassung unter launch-trailer/out/OBI-Client-TikTok-1080x1920-60fps.mp4 (1080 × 1920, 60 FPS).

