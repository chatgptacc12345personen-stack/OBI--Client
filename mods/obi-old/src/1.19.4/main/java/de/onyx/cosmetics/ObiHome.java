package de.onyx.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerWarningScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.level.storage.LevelStorage;
import net.minecraft.world.level.storage.LevelSummary;

/**
 * The OBI lobby, replacing the Minecraft title screen: a rail on the left, your loadout and the six designs
 * on the right, the dock with your last world and the big play button at the bottom, and your player (real
 * 3D model, your skin) who drops in, lands on the friends card, looks at the mouse, waves when clicked and
 * after a while unfolds his chair. Behind it the live scene, the world film, or the design's picture with
 * its own moving light. What OBI cannot do yet (friends, market, ...) is locked and says so. Laid out in
 * Kit pixels (1920 x 1080). Off with the menu switch, or for the moment with "Minecraft-Menü".
 */
public final class ObiHome {
    private ObiHome() {}

    /** Minecraft's own title screen until you switch back (not remembered for the next start). */
    static boolean vanilla;

    private static Screen screen;
    private static float openedAt, now;
    private static List<LevelSummary> worlds;
    private static boolean loading;
    private static String chosen;
    /** Open side panel: -1 none, 0 chat, 1 sky, 2 designs, 3 friends, 4 news, 5 wardrobe, 6 market, 7 pass. */
    private static int panel = -1;
    private static float panelAt = -1e9f, swapAt = -1e9f, waveAt = -1e9f;
    private static float sitAt = -1f, standAt = -1f, calmSince;
    private static float turned;
    private static float lookYaw, lookPitch, parX, parY;
    private static int mouseX, mouseY;
    private static float launchAt = -1f;
    private static Runnable launch;

    // his place (GUI units) and size (GUI units per block)
    private static float feetX, feetY, s;

    // timeline (ms after opening)
    // how he comes in: 0 walks in from the right, 1 drops from the sky and lands on his feet; then he waves
    private static int entrance;
    private static float walkEnd = 1700, turnEnd = 2000;
    private static final float FALL = 650, WAVE = 1300;

    /** Game tests: the next menu uses this entrance (-1 = random again). */
    static int testEntrance = -1;

    private static void pickEntrance() {
        // 2 (face plant) stays off: the GUI skin renderer ignores the roll, he would only lean
        entrance = testEntrance >= 0 ? testEntrance : 1;
        walkEnd = entrance == 0 ? 1700 : entrance == 1 ? FALL + 700 : FALL + 1900;
        turnEnd = entrance == 0 ? 2000 : walkEnd + WAVE;
    }

    /** Falling in from above the screen, landing, (face plant), waving. */
    private static ObiActor.Pose drop(float t) {
        ObiActor.Pose p = new ObiActor.Pose();
        if (t < FALL) {
            float k = t / FALL, fl = t / 45f;
            p.bob = (feetY / s + 2.4f) * (1f - k * k); // gravity: slow at the top, fast at the end
            p.rightArm = -2.6f + 0.5f * (float) Math.sin(fl);
            p.leftArm = -2.4f + 0.5f * (float) Math.sin(fl + 1.3f);
            p.rightArmRoll = 0.35f;
            p.leftArmRoll = -0.35f;
            p.rightLeg = 0.5f * (float) Math.sin(fl * 0.8f);
            p.leftLeg = -0.5f * (float) Math.sin(fl * 0.8f);
            p.headPitch = 0.35f;
            return p;
        }
        float q = t - FALL;
        if (q < walkEnd - FALL) {
            if (entrance == 1) {
                // lands on his feet: knees give way, arms swing forward for balance, back up
                float d = q / 700f, dip = (float) Math.sin(Math.PI * clamp01(d * 1.5f));
                p.bob = -0.24f * dip;
                p.rightArm = lerp(lerp(-2.6f, -1.1f, ease(d * 4f)), 0f, ease((d - 0.45f) / 0.55f));
                p.leftArm = p.rightArm * 0.9f;
                p.rightLeg = -0.4f * dip;
                p.leftLeg = 0.25f * dip;
                p.headPitch = 0.35f * dip;
                return p;
            }
            // face plant: tips over to the left, lies there kicking, pushes himself up, shakes his head
            p.bodyYaw = WALK_YAW;
            if (q < 250) {
                float d = ease(q / 250f);
                p.roll = -88f * d;
                p.rightArm = lerp(-2.6f, -2.9f, d);
                p.leftArm = lerp(-2.4f, -2.9f, d);
            } else if (q < 900) {
                float d = (q - 250) / 650f, kick = (float) Math.sin(d * Math.PI * 5) * (1f - d);
                p.roll = -88f;
                p.rightArm = -2.9f;
                p.leftArm = -2.9f;
                p.rightLeg = 0.45f * kick;
                p.leftLeg = -0.45f * kick;
            } else if (q < 1600) {
                float d = ease((q - 900) / 700f);
                p.roll = -88f * (1f - d);
                p.rightArm = lerp(-1.4f, 0f, d);
                p.leftArm = lerp(-1.4f, 0f, d);
                p.headPitch = 0.3f * (1f - d);
            } else {
                float d = (q - 1600) / 300f;
                p.bodyYaw = WALK_YAW * (1f - ease(d));
                p.headYaw = 0.45f * (float) Math.sin(d * Math.PI * 3) * (1f - d);
            }
            return p;
        }
        // waves at you
        float d = (q - (walkEnd - FALL)) / WAVE, a = (float) Math.sin(Math.PI * clamp01(d));
        p.bodyYaw = -10f * a;
        p.rightArm = -2.7f * a;
        p.rightArmRoll = 0.4f * a * (float) Math.sin(q / 110.0);
        p.headPitch = -0.1f * a;
        return p;
    }

    // standing up from the chair, unfolding it, sitting down
    private static final float STAND = 450, CHAIR = 1300, SIT = 600, IDLE_SIT = 9000;
    /** Body yaw while walking to the left (facing where he goes). */
    private static final float WALK_YAW = 90f;
    private static final float LAUNCH = 520f;

    /** Game tests: which side panel the next menu opens with (0 sky, 2 chat, others none). */
    static void testTab(int t) {
        panel = t == 0 ? 1 : t == 2 ? 0 : -1;
        panelAt = -1e9f;
    }

    /** Game tests: the chair as it looks ms after he started to unfold it. */
    static void testChair(float ms) {
        sitAt = now - ms;
        standAt = -1f;
    }

    public static boolean active() {
        return MenuStyle.on() && !MinecraftClient.getInstance().isDemo();
    }

    /** Minecraft's own title screen shows although the OBI menu is on: it gets a button back. */
    public static boolean away() {
        Visuals v = Visuals.current;
        return vanilla && v != null && v.menu;
    }

    /** The way back from Minecraft's title screen. */
    public static ClickableWidget backButton() {
        return new GlassButton(8, 8, 70, 18, Ui.tr("OBI-Menü", "OBI menu"), null, GlassButton.Kind.PRIMARY, () -> new float[]{1f, 0f, 0f}, () -> {
            vanilla = false;
            MinecraftClient.getInstance().setScreen(new TitleScreen());
        });
    }

    static int mouseX() {
        return mouseX;
    }

    static int mouseY() {
        return mouseY;
    }

    private static float time() {
        return now - openedAt;
    }

    private static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    private static float ease(float t) {
        t = clamp01(t);
        return t * t * (3f - 2f * t);
    }

    private static float easeOut(float t) {
        return Kit.easeOut(t);
    }

    /** 0..1: everything slides out of the way while a world starts. */
    private static float out() {
        return launchAt < 0 ? 0f : ease((now - launchAt) / (LAUNCH * 0.8f));
    }

    /** Comes in from a side (dx, dy = where from), a little later than the last one; goes out that way too. */
    private static Supplier<float[]> in(int delay, float dx, float dy) {
        return () -> {
            float p = easeOut((time() - delay) / 620f), o = out();
            return new float[]{p * (1f - o), dx * (1f - p) + dx * 1.6f * o, dy * (1f - p) + dy * 1.6f * o};
        };
    }

    private static final Supplier<float[]> RAIL = in(60, -60, 0), HEAD = in(160, -50, 0), CHIP = in(220, 0, -40), LOAD = in(300, 70, 0),
        STRIP = in(400, 70, 0), DOCK = in(260, 0, 70), FRIENDS = in(340, 0, 70), FOOT = in(600, 0, 10);

    private static final Supplier<float[]> PANEL = () -> {
        float p = easeOut((now - panelAt) / 300f), o = out();
        return new float[]{p * (1f - o), 30f * (1f - p) + 100f * o, 0f};
    };

    /** The cards under the account chip come back when a side panel closes. */
    private static Supplier<float[]> side(Supplier<float[]> m) {
        return () -> {
            float[] r = m.get();
            float p = easeOut((now - swapAt) / 320f);
            return new float[]{r[0] * p, r[1] + 30f * (1f - p), r[2]};
        };
    }

    /** Plays the way out, then runs the action (which leaves the menu for a world or a server). */
    private static void go(Runnable action) {
        if (launchAt >= 0) return;
        launchAt = now;
        launch = () -> {
            // a design chosen just now loads first
            if (Weapons.flush()) MinecraftClient.getInstance().reloadResources().thenRunAsync(() -> ObiStage.leaveThen(action), MinecraftClient.getInstance());
            else ObiStage.leaveThen(action);
        };
    }

    // ------------------------------------------------------------------ worlds

    static Screen modsScreen(Screen parent) {
        try {
            return (Screen) Class.forName("com.terraformersmc.modmenu.gui.ModsScreen").getConstructor(Screen.class).newInstance(parent);
        } catch (Throwable e) {
            return null;
        }
    }

    private static boolean safeToJoin(LevelSummary s) {
        return s.isSelectable() && !s.isLocked() && !s.isUnavailable() && !s.requiresConversion()
            && !s.shouldPromptBackup() && !s.wouldBeDowngraded() && s.isVersionAvailable();
    }

    private static void loadWorlds(MinecraftClient mc, Screen s, Runnable reinit) {
        loading = true;
        try {
            LevelStorage storage = mc.getLevelStorage();
            storage.loadSummaries(storage.getLevelList()).thenAcceptAsync(list -> {
                List<LevelSummary> sorted = new ArrayList<>(list);
                sorted.sort(Comparator.comparingLong(LevelSummary::getLastPlayed).reversed());
                worlds = sorted.subList(0, Math.min(5, sorted.size()));
                if (mc.currentScreen == s) reinit.run();
            }, mc).exceptionally(e -> {
                worlds = List.of();
                return null;
            });
        } catch (Exception e) {
            worlds = List.of();
        }
    }

    // ------------------------------------------------------------------ skies

    record Sky(String id, String name, JsonElement sky) {}

    private static Path cfg() {
        return FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics");
    }

    static List<Sky> skies() {
        List<Sky> out = new ArrayList<>();
        try {
            JsonArray a = JsonParser.parseString(Files.readString(cfg().resolve("library").resolve("skies.json"))).getAsJsonArray();
            for (JsonElement e : a) {
                JsonObject o = e.getAsJsonObject();
                out.add(new Sky(o.get("id").getAsString(), o.get("name").getAsString(), o.get("sky")));
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    static JsonElement currentSky() {
        try {
            return JsonParser.parseString(Files.readString(OnyxCosmetics.skyFile()));
        } catch (Exception e) {
            return null;
        }
    }

    static void pickSky(Sky sky) {
        try {
            Files.createDirectories(cfg());
            if (sky == null) Files.deleteIfExists(OnyxCosmetics.skyFile());
            else Files.writeString(OnyxCosmetics.skyFile(), sky.sky().toString());
            choice("sky", sky == null ? "none" : sky.id());
            SkyConfig.current = sky == null ? null : SkyConfig.load(OnyxCosmetics.skyFile());
            if (sky != null && ObiMenu.off().contains("sky")) ObiMenu.set("sky", true); // picking a sky switches the sky back on
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI: could not switch sky: {}", e.toString());
        }
    }

    /** Remembers a pick for the launcher (config/obi-cosmetics/choice.json), next to earlier picks. */
    static void choice(String key, String value) {
        Path f = cfg().resolve("choice.json");
        JsonObject o;
        try {
            o = JsonParser.parseString(Files.readString(f)).getAsJsonObject();
        } catch (Exception e) {
            o = new JsonObject();
        }
        o.addProperty(key, value);
        try {
            Files.createDirectories(cfg());
            Files.writeString(f, o.toString());
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI: could not save choice: {}", e.toString());
        }
    }
    /** Tool types that have designs (knives & swords always). */
    static List<String> slots() {
        List<String> out = new ArrayList<>();
        for (String sl : Weapons.SLOTS) if (sl.equals("blade") || !Weapons.list(sl).isEmpty()) out.add(sl);
        return out;
    }

    // ------------------------------------------------------------------ build

    /** Chat input: Enter sends. */
    private static final class ChatField extends TextFieldWidget {
        ChatField(TextRenderer tr, int x, int y, int w, int h) {
            super(tr, x, y, w, h, Text.empty());
        }

        @Override
        public boolean keyPressed(int key, int scan, int modifiers) {
        KeyInput input = new KeyInput(key, scan, modifiers);
            if (isFocused() && input.isEnter()) {
                ObiChat.send(getText());
                setText("");
                return true;
            }
            return super.keyPressed(key, scan, modifiers);
        }
    }

    private static LevelSummary chosen() {
        if (worlds == null || worlds.isEmpty()) return null;
        for (LevelSummary w : worlds) if (w.getName().equals(chosen)) return w;
        return worlds.get(0);
    }

    private static String played(long at) {
        LocalDate d = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDate();
        long n = ChronoUnit.DAYS.between(d, LocalDate.now());
        if (n <= 0) return Ui.tr("heute gespielt", "played today");
        if (n == 1) return Ui.tr("gestern gespielt", "played yesterday");
        if (n < 30) return Ui.tr("vor " + n + " Tagen gespielt", "played " + n + " days ago");
        return Ui.tr("zuletzt am ", "last on ") + d.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"));
    }

    // ------------------------------------------------------------------ build

    private static List<Float> skyY = new ArrayList<>();
    private static float pillX;

    /** Builds the menu (TitleScreen.init). add puts a widget on the screen, reinit builds again. */
    public static void build(Screen sc, int w, int h, Consumer<ClickableWidget> add, Runnable reinit) {
        MinecraftClient mc = MinecraftClient.getInstance();
        now = ObiTitle.tick();
        Kit.fit(w, h);
        Kit.refresh();
        Kit.icons = true;
        launchAt = -1f;
        launch = null;
        if (sc != screen) {
            boolean test = panelAt < -1e8f;
            screen = sc;
            openedAt = now;
            pickEntrance();
            worlds = null;
            loading = false;
            ObiActor.reset();
            sitAt = -1f;
            standAt = -1f;
            calmSince = now;
            ObiParty.opened();
            if (!test) panel = -1;
            Outfit.stopTrying();
        }
        if (worlds == null && !loading) loadWorlds(mc, sc, reinit);

        // he stands on the friends card
        s = 168f * Kit.U;
        feetX = 1281f * Kit.U;
        feetY = (Kit.HM - 168f) * Kit.U;

        // rail
        Runnable none = () -> {};
        Kit.rail(add, List.of(
                new Kit.Item(Ui.tr("Spielen", "Play"), "play", false, none),
                new Kit.Item("Loadout", "loadout", false, () -> flip(2, reinit)),
                new Kit.Item(Ui.tr("Garderobe", "Wardrobe"), "shirt", false, () -> flip(5, reinit)),
                new Kit.Item(Ui.tr("Markt", "Market"), "market", false, () -> flip(6, reinit)),
                new Kit.Item(Ui.tr("Freunde", "Friends"), "friends", false, () -> flip(3, reinit)),
                new Kit.Item("Pass", "star", false, () -> flip(7, reinit)),
                new Kit.Item("News", "news", false, () -> flip(4, reinit))),
            List.of(
                new Kit.Item("Mods", "mods", false, () -> mc.setScreen(ObiMenu.page(sc, 0))),
                new Kit.Item(Ui.tr("Optionen", "Options"), "options", false, () -> mc.setScreen(new OptionsScreen(sc, mc.options))),
                new Kit.Item(Ui.tr("Beenden", "Quit"), "quit", false, () -> go(mc::scheduleStop))),
            0, RAIL);

        // the way to Minecraft's own menu, beside the name
        pillX = 240 + Kit.width(Ui.d("OBI"), 56) + 18 + Kit.width(Ui.dl("CLIENT"), 40) + 34;
        Text pill = Ui.b(Ui.tr("Minecraft-Menü", "Minecraft menu"));
        add.accept(new Tap(pillX, 84, 56 + Kit.width(pill, 15) + 26, 52, pill.getString(), HEAD, (g, b, x, y, bw, bh, a) -> {
            Kit.glow(g, x + 4, y + 10, bw - 8, bh - 8, 26, 16, Kit.al(0x60000000, a));
            Kit.fill(g, x, y, bw, bh, 26, Kit.al(Soft.mix(0xB014111C, 0xD0241F33, b.hover), a));
            Kit.ring(g, x, y, bw, bh, 26, 1f, Kit.al(Soft.mix(0x30E8E0FF, 0x80E8E0FF, b.hover), a), Kit.al(Soft.mix(0x18E8E0FF, 0x50E8E0FF, b.hover), a));
            Kit.icon(g, "grass", x + 33, y + bh / 2f - 1.5f * b.hover, 26 * (1f + 0.1f * b.hover), Kit.al(0xFFFFFFFF, a));
            Kit.text(g, pill, x + 56, y + bh / 2f, 15, Kit.al(0xFFECE8F5, a));
        }, () -> ObiStage.leaveThen(() -> {
            vanilla = true;
            mc.setScreen(new TitleScreen());
        })));

        // account, side panels
        Kit.account(add, CHIP, () -> flip(0, reinit), () -> flip(1, reinit), panel);
        if (panel < 0) {
            Kit.loadout(add, sc, side(LOAD), () -> flip(2, reinit));
            strip(add, side(STRIP));
        } else if (panel == 0) chatPanel(add, reinit);
        else if (panel == 1) skyPanel(add, reinit);
        else if (panel == 3) ObiFriends.build(add, sc, PY, Kit.HM - PY - 44, PANEL, () -> flip(3, reinit), reinit, () -> go(() -> ObiSocial.joinWorld(sc)));
        else if (panel == 4) ObiNews.build(add, PY, Kit.HM - PY - 44, PANEL, () -> flip(4, reinit), () -> {
            if (panel == 4 && mc.currentScreen == sc) reinit.run();
        });
        else if (panel == 5) ObiWardrobe.build(add, PY, Kit.HM - PY - 44, PANEL, () -> flip(5, reinit), reinit, () -> flip(6, reinit));
        else if (panel == 6) ObiMarket.build(add, PY, Kit.HM - PY - 44, PANEL, () -> flip(6, reinit));
        else if (panel == 7) ObiPass.build(add, PY, Kit.HM - PY - 44, PANEL, () -> flip(7, reinit), () -> flip(6, reinit));
        else Kit.picker(add, PY, Kit.HM - PY - 44, PANEL, () -> flip(2, reinit), reinit);
        Kit.picking = panel == 2;

        dock(add, mc, sc, reinit);

        // who is online; he stands on it
        add.accept(new Tap(1064, Kit.HM - 168, 434, 124, Ui.tr("Freunde", "Friends"), FRIENDS, ObiFriends::card, () -> flip(3, reinit)).plain());

        // the leader's world is open: off we go in a moment
        again = reinit;
        joining = ObiSocial.joinAt > 0;
        if (joining) {
            ObiSocial.Party p = ObiSocial.party;
            String who = p == null || p.host() == null ? "" : ObiSocial.person(p.host().id()).name;
            add.accept(new Tap(Kit.WM - 960, 30, 540, 66, Ui.tr("Nicht beitreten", "Do not join"), HEAD, (g, b, x, y, bw, bh, a) -> {
                Kit.panel(g, x, y, bw, bh, 33, a);
                Kit.ring(g, x, y, bw, bh, 33, 1f, Kit.al(Kit.acc(0x90), a), Kit.al(Kit.acc(0x50), a));
                Kit.text(g, Kit.fit(Ui.tr("Die Welt von " + who + " ist offen", who + "'s world is open"), 330, 17, true), x + 30, y + 25, 17, Kit.al(0xFFECE8F5, a));
                Kit.text(g, Ui.t(Ui.tr("Du kommst in ", "You join in ") + Math.max(1, (ObiSocial.joinAt - Kit.ms() + 999) / 1000) + " s" + Ui.tr(" dazu", "")), x + 30, y + 46, 13.5f, Kit.al(0xFFB4AEC6, a));
                Kit.textR(g, Ui.b(b.getMessage().getString()), x + bw - 30, y + bh / 2f, 14, Kit.al(Soft.mix(0xFF000000 | Ui.light(Ui.accent(), 0.3f), 0xFFFFFFFF, b.hover), a));
            }, () -> {
                ObiSocial.joinAt = 0;
                reinit.run();
            }));
        }

        // click him: he waves and hops
        if (host()) add.accept(new Tap(1281 - 80, Kit.HM - 168 - 340, 160, 338, Kit.name(), () -> new float[]{1f, 0f, 0f}, (g, b, x, y, bw, bh, a) -> {}, () -> {
            calmSince = now;
            if (sitAt >= 0 && standAt < sitAt) standAt = now;
            waveAt = now;
        }).plain());
    }

    private static Runnable again;
    private static boolean joining;

    private static void flip(int p, Runnable reinit) {
        Outfit.stopTrying();
        if (p >= 6 && panel != p) ObiShop.refresh();
        panel = panel == p ? -1 : p;
        if (panel == 3) ObiSocial.wake();
        panelAt = now;
        swapAt = now;
        reinit.run();
    }

    // ------------------------------------------------------------------ designs

    private static final float STRIP_Y = 563;

    private static void strip(Consumer<ClickableWidget> add, Supplier<float[]> motion) {
        float x = Kit.WM - 410;
        for (int i = 0; i < Worlds.ALL.size(); i++) {
            Worlds.D d = Worlds.ALL.get(i);
            add.accept(new Tap(x + 21 + i * 57f, STRIP_Y + 44, 52, 58, d.name(), motion, (g, b, bx, by, bw, bh, a) -> {
                b.on = d.name().equals(Worlds.current());
                float up = 4f * b.hover + 2f * b.sel;
                by -= up;
                if (b.sel > 0.01f) Kit.glow(g, bx + 3, by + 6, bw - 6, bh - 6, 18, 12, Kit.al(Kit.acc(0x90), a * b.sel));
                ObiImages.Image t = Worlds.thumb(d);
                if (t != null) Kit.picture(g, t, bx, by, bw, bh, 18, 1f + 0.12f * b.hover, Kit.al(Soft.mix(0xFFB4B4BC, 0xFFFFFFFF, Math.max(b.sel, b.hover)), a));
                else Kit.fill(g, bx, by, bw, bh, 18, Kit.al(0x20FFFFFF, a));
                int e = Soft.mix(Soft.mix(0x30FFFFFF, 0x90FFFFFF, b.hover), 0xFF000000 | Ui.light(Ui.accent(), 0.2f), b.sel);
                Kit.ring(g, bx, by, bw, bh, 18, 1f + 1.6f * b.sel, Kit.al(e, a), Kit.al(e, a));
            }, () -> Worlds.pick(d)));
        }
    }

    private static void drawStrip(DrawContext g, float[] m) {
        float x = Kit.WM - 410 + m[1], y = STRIP_Y + m[2], a = m[0];
        Kit.panel(g, x, y, 380, 150, 30, a);
        Kit.spaced(g, Ui.tr("DESIGN · HINTERGRUND", "DESIGN · BACKGROUND"), x + 21, y + 26, 12.5f, 2.2f, Kit.al(0xFF9A94AD, a));
        int i = Worlds.index(Worlds.current());
        Worlds.D d = i < 0 ? null : Worlds.ALL.get(i);
        Text n = Ui.b(d == null ? Ui.tr("Eigenes Bild", "Your picture") : d.name());
        Kit.text(g, n, x + 21, y + 126, 15, Kit.al(0xFFECE8F5, a));
        if (d != null) Kit.text(g, Ui.t(Ui.tr(d.de(), d.en())), x + 21 + Kit.width(n, 15) + 12, y + 126, 13, Kit.al(0xFFA59FB9, a));
    }

    // ------------------------------------------------------------------ dock

    private static void dock(Consumer<ClickableWidget> add, MinecraftClient mc, Screen sc, Runnable reinit) {
        float y = Kit.HM - 44 - 147;
        Runnable all = () -> go(() -> mc.setScreen(new SelectWorldScreen(sc)));
        Runnable multi = () -> go(() -> mc.setScreen(mc.options.skipMultiplayerWarning ? new MultiplayerScreen(sc) : new MultiplayerWarningScreen(sc)));
        mode(add, 0, y, Ui.tr("Einzelspieler", "Singleplayer"), "user", all).on(true);
        Tap mp = mode(add, 1, y, Ui.tr("Mehrspieler", "Multiplayer"), "globe", multi);
        mp.active = mc.isMultiplayerEnabled();
        mode(add, 2, y, "Items", "backpack", () -> go(() -> mc.setScreen(ObiMenu.page(sc, 4))));

        // your other worlds (over the card, so they are asked first)
        if (worlds != null && worlds.size() > 1) {
            int n = Math.min(5, worlds.size());
            for (int i = 0; i < n; i++) {
                LevelSummary ws = worlds.get(i);
                add.accept(new Tap(498 + i * 36f, y + 89, 30, 30, ws.getDisplayName(), DOCK, (g, b, x, yy, w, h, a) -> {
                    LevelSummary c = chosen();
                    b.on = c != null && c.getName().equals(ws.getName());
                    float k = 1.5f * b.hover;
                    worldPic(g, ws, x - k, yy - k, w + 2 * k, (w + 2 * k) / 2f, 1f, a);
                    int e = Soft.mix(Soft.mix(0x40FFFFFF, 0xB0FFFFFF, b.hover), 0xFF000000 | Ui.light(Ui.accent(), 0.3f), b.sel);
                    Kit.ring(g, x - k, yy - k, w + 2 * k, w + 2 * k, (w + 2 * k) / 2f, 1f + 1.2f * b.sel, Kit.al(e, a), Kit.al(e, a));
                }, () -> {
                    chosen = ws.getName();
                    worldAt = now;
                }));
            }
        }
        add.accept(new Tap(380, y + 16, 330, 115, Ui.tr("Alle Welten", "All worlds"), DOCK, ObiHome::worldCard, all));
        add.accept(new Tap(724, y + 16, 300, 115, Ui.tr("Spielen", "Play"), DOCK, ObiHome::playButton, () -> {
            if (worlds == null) return;
            LevelSummary c = chosen();
            go(() -> {
                if (c != null && safeToJoin(c)) mc.createIntegratedServerLoader().start(c.getName(), () -> mc.setScreen(sc));
                else mc.setScreen(new SelectWorldScreen(sc));
            });
        }));
    }

    private static float worldAt = -1e9f;

    private static Tap mode(Consumer<ClickableWidget> add, int i, float y, String label, String icon, Runnable act) {
        Tap t = new Tap(176, y + 16 + i * 39.5f, 190, 36, label, DOCK, (g, b, x, yy, w, h, a) -> {
            int acc = Ui.accent();
            float hv = b.locked || !b.active ? b.hover * 0.4f : b.hover;
            if (b.sel > 0.01f) {
                Kit.fill(g, x, yy, w, h, 18, Kit.al(0x30000000 | acc, a * b.sel));
                Kit.ring(g, x, yy, w, h, 18, 1f, Kit.al(0x70000000 | acc, a * b.sel), Kit.al(0x50000000 | acc, a * b.sel));
            }
            if (hv > 0.01f) Kit.fill(g, x, yy, w, h, 18, Kit.al(0x14FFFFFF, a * hv));
            int c = b.locked || !b.active ? Soft.mix(0xFF5F5A70, 0xFF8F89A3, b.hover) : Soft.mix(0xFFA59FB9, 0xFFFFFFFF, Math.max(hv, b.sel));
            Kit.icon(g, icon, x + 24 + 2 * hv, yy + h / 2f, 18, Kit.al(c, a));
            Kit.text(g, b.on ? Ui.b(label) : Ui.t(label), x + 44 + 2 * hv, yy + h / 2f, 15, Kit.al(c, a));
            if (b.locked) {
                if (b.press > 0.02f || b.hover > 0.5f) Kit.textR(g, Ui.t(Ui.tr("kommt später", "later")), x + w - 30, yy + h / 2f, 11, Kit.al(0xFF8F89A3, a * b.hover));
                Kit.icon(g, "lock", x + w - 19, yy + h / 2f, 12, Kit.al(c, a));
            }
        }, act);
        add.accept(t);
        return t;
    }

    private static void worldPic(DrawContext g, LevelSummary ws, float x, float y, float sz, float r, float zoom, float a) {
        ObiImages.Image p = WorldShot.of(ws.getName(), ws.getIconPath());
        if (p != null) Kit.picture(g, p, x, y, sz, sz, r, zoom, Kit.al(0xFFFFFFFF, a));
        else {
            Kit.fillD(g, x, y, sz, sz, r, Kit.al(Kit.acc(0xB0), a), Kit.al(0xFF2A2140, a), Kit.al(0xFF17111F, a));
            Kit.icon(g, "grass", x + sz / 2f, y + sz / 2f, sz * 0.5f, Kit.al(0xFFFFFFFF, a));
        }
    }

    private static void worldCard(DrawContext g, Tap b, float x, float y, float w, float h, float a) {
        Kit.field(g, x, y, w, h, 26, a, b.hover, 0f);
        LevelSummary c = chosen();
        float in = easeOut((now - worldAt) / 350f), wa = a * in;
        if (c == null) {
            boolean busy = worlds == null;
            Kit.fill(g, x + 12, y + 11.5f, 92, 92, 20, Kit.al(0x18FFFFFF, a));
            Kit.icon(g, busy ? "clock" : "plus", x + 58, y + 57.5f, 34, Kit.al(0xFFA59FB9, a));
            Kit.text(g, Ui.b(busy ? Ui.tr("Welten laden …", "Loading worlds …") : Ui.tr("Neue Welt", "New world")), x + 120, y + 46, 21, Kit.al(0xFFECE8F5, a));
            Kit.text(g, Ui.t(busy ? "" : Ui.tr("Du hast noch keine Welt", "You have no world yet")), x + 120, y + 72, 13.5f, Kit.al(0xFFA59FB9, a));
            return;
        }
        // its picture breathes slowly
        worldPic(g, c, x + 12, y + 11.5f, 92, 20, 1.08f + 0.06f * (float) Math.sin(now / 2600.0) + 0.06f * b.hover, wa);
        Kit.ring(g, x + 12, y + 11.5f, 92, 92, 20, 1f, Kit.al(0x40FFFFFF, a), Kit.al(0x18FFFFFF, a));
        boolean many = worlds.size() > 1;
        float dy = many ? 0 : 13, dx = -12f * (1f - in);
        Kit.text(g, Kit.fit(c.getDisplayName(), 168, 21, true), x + 119 + dx, y + 29 + dy, 21, Kit.al(0xFFECE8F5, wa));
        Kit.text(g, Kit.fit(c.getGameMode().getSimpleTranslatableName().getString() + " · " + played(c.getLastPlayed()), 198, 13.5f, false), x + 119 + dx, y + 55 + dy, 13.5f, Kit.al(0xFFA59FB9, wa));
        Kit.icon(g, "chevron", x + w - 25 + 3 * b.hover, y + 29, 18, Kit.al(Soft.mix(0xFF8F89A3, 0xFFFFFFFF, b.hover), a));
    }

    private static void playButton(DrawContext g, Tap b, float x, float y, float w, float h, float a) {
        float t = now / 1000f, pulse = 0.5f + 0.5f * (float) Math.sin(t * 1.9), hv = b.hover;
        y -= 3f * hv;
        int acc = Ui.accent();
        int hi = Ui.light(acc, 0.52f), mid = Ui.light(acc, 0.2f), lo = Ui.dark(acc, 0.12f);
        Kit.glow(g, x + 8, y + 10, w - 16, h - 8, 26, 24 + 12 * hv, Kit.al(0xFF000000 | acc, a * (0.30f + 0.14f * pulse + 0.2f * hv)));
        Kit.fillD(g, x, y, w, h, 26, Kit.al(0xFF000000 | Ui.light(hi, 0.18f * hv), a), Kit.al(0xFF000000 | Ui.light(mid, 0.15f * hv), a), Kit.al(0xFF000000 | Ui.light(lo, 0.12f * hv), a));
        Kit.ring(g, x, y, w, h, 26, 1.5f, Kit.al(0x90FFFFFF, a), Kit.al(0x10FFFFFF, a));
        // a sweep of light every few seconds, faster under the mouse
        float q = (t % 4.2f) / 1.1f;
        if (q < 1f) {
            float sx = x - 60 + (w + 60) * ease(q), l = Math.max(sx, x + 8), r = Math.min(sx + 60, x + w - 8), m = Math.min(Math.max(sx + 30, l), r);
            int c = Kit.al(0x38FFFFFF, a * (float) Math.sin(q * Math.PI));
            if (m > l) Kit.fillH(g, l, y + 3, m - l, h - 6, 0, 0x00FFFFFF, c);
            if (r > m) Kit.fillH(g, m, y + 3, r - m, h - 6, 0, c, 0x00FFFFFF);
        }
        int ink = Kit.al(0xFF1A0F2E, a);
        float nudge = 5f * hv + 2f * hv * (float) Math.sin(t * 6);
        Kit.icon(g, "triangle", x + 64 + nudge, y + h / 2f, 46 * (1f + 0.05f * pulse + 0.06f * hv), ink);
        Kit.text(g, Ui.d(Ui.tr("SPIELEN", "PLAY")), x + 104, y + 48, 26, ink);
        Kit.text(g, Ui.t(chosen() == null ? Ui.tr("Welt erstellen", "Create a world") : Ui.tr("Welt laden", "Load world")), x + 105, y + 77, 14, Kit.al(0xC01A0F2E, a));
    }

    // ------------------------------------------------------------------ side panels

    private static final float PY = 104, PH = 609;

    private static void skyPanel(Consumer<ClickableWidget> add, Runnable reinit) {
        float x = Kit.WM - 410;
        List<Sky> list = skies();
        JsonElement cur = currentSky();
        int n = Math.min(list.size() + 1, 7);
        for (int i = 0; i < n; i++) {
            Sky sk = i == 0 ? null : list.get(i - 1);
            SkyConfig look;
            try {
                look = SkyConfig.parse(sk == null ? "{}" : sk.sky().toString());
            } catch (RuntimeException e) {
                look = SkyConfig.parse("{}");
            }
            SkyConfig l = look;
            String name = sk == null ? Ui.tr("Normaler Himmel", "Normal sky") : sk.name();
            boolean sel = sk == null ? cur == null : sk.sky().equals(cur);
            add.accept(new Tap(x + 21, PY + 62 + i * 74f, 338, 66, name, PANEL, (g, b, bx, by, w, h, a) -> {
                Kit.field(g, bx, by, w, h, 22, a, b.hover, b.sel);
                Glass.begin(g);
                Glass.sky((bx + 12) * Kit.U, (by + 11) * Kit.U, 74 * Kit.U, 44 * Kit.U, l, a);
                Glass.end();
                Kit.text(g, Kit.fit(name, 200, 16, true), bx + 102 + 3 * b.hover, by + h / 2f, 16, Kit.al(0xFFECE8F5, a));
                if (b.sel > 0.02f) Kit.fill(g, bx + w - 28, by + h / 2f - 5, 10, 10, 5, Kit.al(0xFF000000 | Ui.light(Ui.accent(), 0.2f), a * b.sel));
            }, () -> {
                pickSky(sk);
                reinit.run();
            }).on(sel));
        }
    }

    private static void chatPanel(Consumer<ClickableWidget> add, Runnable reinit) {
        float x = Kit.WM - 410;
        if (ObiChat.available() && ObiChat.chats.size() > 1) {
            for (int d = -1; d <= 1; d += 2) {
                int dir = d;
                add.accept(new Tap(d < 0 ? x + 262 : x + 314, PY + 14, 46, 36, d < 0 ? "<" : ">", PANEL, (g, b, bx, by, w, h, a) -> {
                    Kit.field(g, bx, by, w, h, 18, a, b.hover, 0f);
                    Kit.textC(g, Ui.b(dir < 0 ? "‹" : "›"), bx + w / 2f, by + h / 2f, 18, Kit.al(0xFFECE8F5, a));
                }, () -> {
                    ObiChat.select(Math.floorMod(ObiChat.cur + dir, ObiChat.chats.size()));
                    reinit.run();
                }));
            }
        }
        if (ObiChat.canWrite()) {
            ChatField f = new ChatField(Ui.font(), Math.round((x + 40) * Kit.U), Math.round((PY + PH - 52) * Kit.U), Math.round(300 * Kit.U), 10);
            f.setDrawsBackground(false);
            f.setMaxLength(240);
            f.setPlaceholder(Ui.t(Ui.tr("Nachricht…", "Message…")).withColor(0x8C8A96));
            add.accept(f);
        }
    }

    private static void drawPanel(DrawContext g) {
        float[] m = PANEL.get();
        if (panel >= 2) {
            if (panel == 2) Kit.drawPicker(g, PY, Kit.HM - PY - 44, m);
            else if (panel == 3) ObiFriends.draw(g, PY, Kit.HM - PY - 44, m);
            else if (panel == 5) ObiWardrobe.draw(g, PY, Kit.HM - PY - 44, m);
            else if (panel == 6) ObiMarket.draw(g, PY, Kit.HM - PY - 44, m);
            else if (panel == 7) ObiPass.draw(g, PY, Kit.HM - PY - 44, m);
            else ObiNews.draw(g, PY, Kit.HM - PY - 44, m);
            return;
        }
        float x = Kit.WM - 410 + m[1], a = m[0];
        Kit.panel(g, x, PY, 380, PH, 30, a);
        if (panel == 1) {
            Kit.spaced(g, Ui.tr("HIMMEL", "SKY"), x + 24, PY + 33, 13, 2.2f, Kit.al(0xFF9A94AD, a));
            if (skies().isEmpty()) Kit.text(g, Ui.t(Ui.tr("Eigene Himmel machst du im Launcher (AI Studio).", "Make your own skies in the launcher (AI Studio).")), x + 24, PY + 160, 13, Kit.al(0xFFA59FB9, a));
            return;
        }
        ObiChat.tick();
        String title = ObiChat.available() ? ObiChat.chats.get(ObiChat.cur).name() : "OBI Chat";
        Kit.text(g, Kit.fit(title, 220, 17, true), x + 24, PY + 33, 17, Kit.al(0xFFECE8F5, a));
        TextRenderer tr = Ui.font();
        float px = 14f, k = px * Kit.U / 7f * Ui.K, top = PY + 64, bottom = PY + PH - 76, lh = 21;
        List<OrderedText> lines = new ArrayList<>();
        for (ObiChat.Msg msg : ObiChat.messages) {
            Text tx = Ui.b(ObiPeers.title(msg.role())).withColor(ObiPeers.color(msg.role())).append(Ui.b(msg.name() + ": ").withColor(Ui.light(Ui.accent(), 0.5f))).append(Ui.t(msg.text()).withColor(0xECE8F5));
            lines.addAll(tr.wrapLines(tx, Math.round(332 * Kit.U / k)));
        }
        int from = Math.max(0, lines.size() - (int) ((bottom - top) / lh));
        float y = top;
        if (!ObiChat.available()) Kit.text(g, Ui.t(Ui.tr("Chat erst nach Start über OBI", "Chat after starting from OBI")), x + 24, y + 8, 14, Kit.al(0xFF8F89A3, a));
        else if (lines.isEmpty()) Kit.text(g, Ui.t(Ui.tr("Lädt den Chat …", "Loading the chat …")), x + 24, y + 8, 14, Kit.al(0xFF8F89A3, a));
        for (int i = from; i < lines.size(); i++, y += lh) {
            var mt = g.getMatrices();
            mt.pushMatrix();
            mt.translate((x + 24) * Kit.U, y * Kit.U);
            mt.scale(k, k);
            int c = Kit.al(0xFFFFFFFF, a);
            if ((c >>> 24) > 8) g.drawText(tr, lines.get(i), 0, 0, c, false);
            mt.popMatrix();
        }
        String st = ObiChat.status();
        if (ObiChat.canWrite()) {
            Kit.fill(g, x + 20, PY + PH - 66, 340, 46, 23, Kit.al(0x80000000, a));
            Kit.ring(g, x + 20, PY + PH - 66, 340, 46, 23, 1f, Kit.al(0x28E8E0FF, a), Kit.al(0x18E8E0FF, a));
            if (!st.isEmpty()) Kit.text(g, Ui.t(st), x + 28, PY + PH - 80, 12, Kit.al(0xFFFCD34D, a));
        } else if (ObiChat.available()) {
            Kit.text(g, Ui.t(st.isEmpty() ? Ui.tr("Zum Schreiben im Launcher dem Chat beitreten", "Join the chat in the launcher to write") : st), x + 24, PY + PH - 34, 13, Kit.al(0xFF8F89A3, a));
        }
    }

    // ------------------------------------------------------------------ actor

    private static float lerp(float a, float b, float k) {
        return a + (b - a) * k;
    }

    /** 0 standing .. 1 seated on the chair. */
    private static float seated() {
        if (sitAt < 0) return 0f;
        float k = ease((now - sitAt - CHAIR) / SIT);
        if (standAt >= sitAt) k *= 1f - ease((now - standAt) / STAND);
        return k;
    }

    /** 0 folded .. 1 open chair beside / under him (folds away after standing up). */
    private static float chairOpen() {
        if (sitAt < 0) return 0f;
        float k = ease((now - sitAt) / CHAIR);
        if (standAt >= sitAt) k *= 1f - ease((now - standAt - STAND) / 400f);
        return k;
    }

    private static ObiActor.Pose pose(float t, float mx, float my) {
        ObiActor.Pose p = new ObiActor.Pose();
        if (entrance > 0 && t < turnEnd) return drop(t);
        if (t < walkEnd) {
            float k = clamp01(t / walkEnd);
            float dist = (1f - (1f - k) * (1f - k)) * 2.6f; // blocks walked, slowing down at the end
            float ph = dist / 0.55f * (float) Math.PI;
            float amp = 1f - ease((k - 0.85f) / 0.15f);
            float sw = (float) Math.sin(ph) * amp;
            p.bodyYaw = WALK_YAW;
            p.rightArm = sw * 0.75f;
            p.leftArm = -sw * 0.75f;
            p.rightLeg = -sw * 0.85f;
            p.leftLeg = sw * 0.85f;
            p.bob = Math.abs((float) Math.sin(ph)) * 0.035f * amp;
            p.headPitch = 0.05f;
            return p;
        }
        if (t < turnEnd) {
            p.bodyYaw = WALK_YAW * (1f - ease((t - walkEnd) / (turnEnd - walkEnd)));
            p.headPitch = -0.15f * ease((t - walkEnd) / (turnEnd - walkEnd));
            return p;
        }
        // waiting: turned a little towards the menu, eyes on the mouse, breathing
        float k = ease((t - turnEnd) / 400f);
        p.bodyYaw = -18f * k;
        float tx = MathHelper.clamp((mx - feetX) / (s * 4.5f), -1f, 1f) * 0.8f;
        float ty = MathHelper.clamp((my - (feetY - 1.7f * s)) / (s * 5f), -1f, 1f) * 0.45f;
        lookYaw += (tx - lookYaw) * 0.14f;
        lookPitch += (ty - lookPitch) * 0.14f;
        // a positive head yaw looks to the left of the screen, like the body turned by -18 degrees
        p.headYaw = -lookYaw * k - (float) Math.toRadians(18f) * k;
        p.headPitch = -0.15f * (1f - k) + lookPitch * k;
        float breath = (float) Math.sin(t / 900.0);
        p.rightArmRoll = 0.05f + breath * 0.02f;
        p.leftArmRoll = -0.05f - breath * 0.02f;

        // left alone for a while: unfold the chair and sit down
        if (sitAt < 0 && now - Math.max(calmSince, openedAt + turnEnd) > IDLE_SIT) {
            sitAt = now;
            standAt = -1f;
        }
        if (sitAt >= 0 && standAt >= sitAt && now - standAt > STAND + 400) sitAt = -1f; // chair folded away
        float c = chairOpen();
        if (sitAt >= 0 && now - sitAt < CHAIR && standAt < sitAt) {
            // unfolding the chair at his side: bends, both hands down to it
            float b = (float) Math.sin(clamp01((now - sitAt) / CHAIR) * Math.PI);
            p.rightArm = -0.9f * b;
            p.leftArm = -0.9f * b;
            p.headPitch = lerp(p.headPitch, 0.45f, b);
            p.bodyYaw = lerp(p.bodyYaw, 35f, b);
        }
        float st = seated();
        if (st > 0f) {
            p.rightLeg = -1.45f * st;
            p.leftLeg = -1.35f * st;
            p.bob = -0.3f * st; // hips on the seat (legs straight forward, like sitting in a boat)
            p.bodyYaw = lerp(p.bodyYaw, -28f, st);
            p.rightArm = lerp(p.rightArm, -0.55f, st);
            p.leftArm = lerp(p.leftArm, -0.5f, st);
            // now and then something else: stretch, wave at you, look around
            float since = now - (sitAt + CHAIR + SIT);
            if (standAt < sitAt && since > 0) {
                int cycle = (int) (since / 9000f) % 3;
                float a = (float) Math.sin(clamp01((since % 9000f - 5200f) / 1800f) * Math.PI);
                if (a > 0f) {
                    switch (cycle) {
                        case 0 -> { p.rightArm = lerp(p.rightArm, -2.9f, a); p.leftArm = lerp(p.leftArm, -2.9f, a); p.headPitch = lerp(p.headPitch, -0.3f, a); }
                        case 1 -> { p.rightArm = lerp(p.rightArm, -2.5f, a); p.rightArmRoll = lerp(p.rightArmRoll, 0.35f * (float) Math.sin(since / 110.0), a); p.headYaw = lerp(p.headYaw, 0.2f, a); }
                        default -> { p.headYaw = lerp(p.headYaw, 0.8f * (float) Math.sin((since % 9000f - 5200f) / 1800f * Math.PI * 2), a); }
                    }
                }
            }
        }
        // clicked: a hop and a wave
        float wv = (now - waveAt) / 1500f;
        if (wv >= 0f && wv < 1f) {
            float a = (float) Math.sin(Math.PI * Math.min(1f, wv * 1.6f) * 0.5f) * (wv > 0.75f ? 1f - ease((wv - 0.75f) / 0.25f) : 1f);
            p.rightArm = lerp(p.rightArm, -2.7f, a);
            p.rightArmRoll = lerp(p.rightArmRoll, 0.45f * (float) Math.sin((now - waveAt) / 95.0), a);
            p.bob += 0.22f * (float) Math.sin(Math.PI * clamp01(wv * 4f));
            p.headYaw = lerp(p.headYaw, 0.1f, a);
        }
        return p;
    }

    // ------------------------------------------------------------------ render

    /** Background, panels and player (before the widgets are drawn). */
    public static void render(DrawContext g, int w, int h, int mx, int my) {
        now = ObiTitle.tick();
        if (launch != null && now - launchAt > LAUNCH) {
            Runnable r = launch;
            launch = null;
            MinecraftClient.getInstance().send(r);
        }
        if (launchAt >= 0 && launch == null && now - launchAt > 6000) launchAt = -1f; // it did not leave: the menu comes back
        // news from the friends server: build the list again (after this frame)
        boolean soon = ObiSocial.joinAt > 0;
        if (again != null && launchAt < 0 && (soon != joining || panel == 3 && ObiFriends.built != ObiSocial.version || panel >= 5 && ObiShop.built != ObiShop.version)) {
            joining = soon;
            ObiFriends.built = ObiSocial.version;
            ObiShop.built = ObiShop.version;
            Runnable r = again;
            Screen sc = screen;
            MinecraftClient.getInstance().send(() -> {
                if (MinecraftClient.getInstance().currentScreen == sc) r.run();
            });
        }
        if (soon && Kit.ms() >= ObiSocial.joinAt) {
            ObiSocial.joinAt = 0;
            Screen sc = screen;
            go(() -> ObiSocial.joinWorld(sc));
        }
        Kit.fit(w, h);
        if (mx != mouseX || my != mouseY) calmSince = Math.max(calmSince, sitAt < 0 ? now - IDLE_SIT * 0.5f : calmSince);
        mouseX = mx;
        mouseY = my;
        boolean still = ObiStage.cover() >= 1f, film = ObiFilm.image() != null;
        Kit.frost = still && !film && ObiImages.title() != null;

        // the background follows the mouse a little, and comes closer while a world starts
        parX += ((mx / (float) w - 0.5f) - parX) * 0.06f;
        parY += ((my / (float) h - 0.5f) - parY) * 0.06f;
        float o = out(), zoom = 1f + 0.16f * o + (still && !film ? 0.02f : 0f);
        var m = g.getMatrices();
        m.pushMatrix();
        m.translate(w / 2f, h / 2f);
        m.scale(zoom, zoom);
        m.translate(-w / 2f, -h / 2f);
        if (still && !film) m.translate(-parX * w * 0.018f, -parY * h * 0.018f);
        MenuStyle.background(g, w, h);
        if (!film) Worlds.fade(g, w, h);
        m.popMatrix();
        int design = Worlds.index(Worlds.current());
        if (still) Soft.lobby(g, w, h, design < 0 ? 6 : design, now / 1000f, Ui.accent(), film ? 0.35f : 0.85f);
        ObiScene.draw(g, w, h);

        // shades, so everything reads on any picture
        float sh = easeOut(time() / 700f) * (1f - o);
        Kit.fillH(g, 0, 0, 150, Kit.HM, 0, Kit.al(0xD8050409, sh), Kit.al(0x80050409, sh));
        Kit.fillH(g, 150, 0, 420, Kit.HM, 0, Kit.al(0x80050409, sh), 0x00050409);
        Kit.fillV(g, 0, Kit.HM - 330, Kit.WM, 330, 0, 0x00050409, Kit.al(0xD0050409, sh));
        Kit.fillV(g, 0, 0, Kit.WM, 180, 0, Kit.al(0x80050409, sh), 0x00050409);

        float t = time();
        boolean host = host() && Soft.usable();
        float[] rm = RAIL.get();
        Kit.drawRail(g, 0, rm);
        float[] dm = DOCK.get();
        Kit.panel(g, 160, Kit.HM - 191 + dm[2], 880, 147, 38, dm[0]);
        Kit.drawAccount(g, CHIP.get());
        if (host) {
            float fa = 1f - o;
            ObiActor.Pose p = pose(t, mx, my);
            if (ObiParty.busy() && sitAt >= 0 && standAt < sitAt) standAt = now; // gets up to greet
            if (seated() < 0.05f) ObiParty.own(p);
            // in the wardrobe he stays on his feet and shows his back for wings and backpacks
            if (panel == 5) {
                calmSince = now;
                if (sitAt >= 0 && standAt < sitAt) standAt = now;
            }
            turned += ((panel == 5 && ObiWardrobe.back() && t > turnEnd ? 1f : 0f) - turned) * 0.12f;
            if (turned > 0.01f) {
                p.bodyYaw += 178f * turned;
                p.headYaw *= 1f - turned;
                p.headPitch *= 1f - turned;
            }
            if (o < 0.95f) ObiParty.draw(g, feetX, feetY, s, mx, my, o);
            if (o < 0.02f) {
                // his shadow on the card
                float air = clamp01(p.bob / 1.2f);
                Kit.glow(g, 1281 - 46, Kit.HM - 170, 92, 8, 4, 10, Kit.al(0x90000000, fa * (1f - air)));
                chair(g);
                float walkX = feetX;
                if (entrance == 0 && t < walkEnd) {
                    float k = clamp01(t / walkEnd);
                    walkX = feetX + (w + 1.4f * s - feetX) * (1f - k) * (1f - k);
                }
                ObiActor.draw(g, walkX, feetY, s, p);
                float ta = ease((t - turnEnd + 500f) / 500f);
                Kit.tag(g, 1281, Kit.HM - 168 - (2.0f + (Outfit.has(de.onyx.cosmetics.wear.Wear.Slot.HALO) || Outfit.has(de.onyx.cosmetics.wear.Wear.Slot.HAT) ? 0.4f : 0f) + Math.max(-0.5f, p.bob)) * 168f - 34 + 8 * (1f - ta), ta);
            } else if (o < 0.95f) {
                // a world starts: he jumps out of the picture
                p.bob += o * o * 4.5f;
                p.rightArm = p.leftArm = -2.9f * Math.min(1f, o * 3f);
                ObiActor.draw(g, feetX, feetY, s, p);
            }
        }
        // the panels lie over his wings
        if (panel < 0) {
            Kit.drawLoadout(g, side(LOAD).get());
            drawStrip(g, side(STRIP).get());
        } else drawPanel(g);
        header(g);
    }

    private static void header(DrawContext g) {
        float[] m = HEAD.get();
        float x = 160 + m[1], a = m[0];
        int acc = Ui.accent();
        String name = Worlds.current();
        Kit.glow(g, 150, 40, 420, 130, 60, 110, Kit.al(0x78050409, a));
        float dotP = 0.5f + 0.5f * (float) Math.sin(now / 500.0);
        boolean live = ObiStage.live();
        String what = (name.isEmpty() ? "OBI" : name.toUpperCase()) + " · " + (live ? Ui.tr("LIVE-SZENE", "LIVE SCENE") : Ui.tr("ANIMIERT", "ANIMATED"));
        Kit.glow(g, x + 1, 55, 9, 9, 4.5f, 8, Kit.al(Kit.acc(0xC0), a * dotP));
        Kit.fill(g, x + 1, 55, 9, 9, 4.5f, Kit.al(0xFF000000 | Ui.light(acc, 0.25f), a));
        Kit.spaced(g, what, x + 20, 60, 13, 2.4f, Kit.al(0xFFC9C3DA, a));
        ObiImages.Image logo = ObiImages.logo();
        if (logo != null) Kit.picture(g, logo, x, 81, 62, 62, 0, 1f, Kit.al(0xFFFFFFFF, a));
        // the letters come in one after another
        String obi = "OBI", cl = "CLIENT";
        float cx = x + 80;
        for (int i = 0; i < 3; i++) {
            float k = easeOut((time() - 260 - i * 70) / 520f);
            Text c = Ui.d(obi.substring(i, i + 1));
            Kit.text(g, c, cx, 112 + 18 * (1f - k), 56, Kit.al(0xFFFFFFFF, a * k));
            cx += Kit.width(c, 56);
        }
        cx = x + 80 + Kit.width(Ui.d(obi), 56) + 18;
        for (int i = 0; i < cl.length(); i++) {
            float k = easeOut((time() - 480 - i * 45) / 520f);
            Text c = Ui.dl(cl.substring(i, i + 1));
            Kit.text(g, c, cx, 116 + 14 * (1f - k), 40, Kit.al(0xFF000000 | Ui.light(acc, 0.6f), a * k));
            cx += Kit.width(c, 40);
        }
        Kit.text(g, Ui.t(Ui.tr("Willkommen zurück. Deine Welt wartet.", "Welcome back. Your world is waiting.")), x + 2, 172, 18, Kit.al(0xFFE4DFF0, a));
    }

    private static void chair(DrawContext g) {
        float c = chairOpen();
        if (c > 0.01f) {
            boolean closing = standAt >= sitAt;
            float u = closing ? 1f : clamp01((now - sitAt) / CHAIR);
            float lift = closing ? 0f : 1f - ease(u / 0.3f); // still in his hands, being set down
            float spread = closing ? c : ease((u - 0.28f) / 0.42f); // legs swing apart like scissors
            float back = closing ? c : ease((u - 0.5f) / 0.3f); // backrest flips up
            float fade = closing ? c : clamp01(u / 0.12f);
            float cx = lerp(feetX + 0.75f * s, feetX + 0.12f * s, ease((u - 0.7f) / 0.3f)); // pushed under him
            float L = 0.6f * s, th = (float) Math.toRadians(40f) * spread;
            float hx = 0.5f * L * (float) Math.sin(th), hy = 0.5f * L * (float) Math.cos(th);
            float settle = closing ? 0f : (float) Math.sin(clamp01((u - 0.7f) / 0.12f) * Math.PI) * 0.025f * s; // tiny bump as it lands open
            float py = feetY - hy - lift * 0.35f * s - settle, topY = py - hy;
            float lw = Math.max(1.2f, 0.07f * s);
            int metal = Glass.alpha(0xF0C4BED4, fade), shade = Glass.alpha(0xF08C869C, fade);
            int fabric = Glass.alpha(0xF0000000 | Ui.dark(Ui.accent(), 0.35f), fade);
            Glass.begin(g);
            Glass.line(cx + hx, py + hy, cx - hx, topY, lw, shade); // rear leg pair, a little darker
            Glass.line(cx - hx, py + hy, cx + hx, topY, lw, metal); // front leg pair
            Glass.pill(cx - lw * 0.8f, py - lw * 0.8f, lw * 1.6f, lw * 1.6f, lw * 0.8f, Glass.alpha(0xFF6E6880, fade)); // the bolt they turn on
            // seat fabric between the two top bars, sagging a little once open
            float sag = 0.05f * s * spread, sw = Math.max(hx, lw);
            for (int i = 0; i < 6; i++) {
                float k0 = i / 6f, k1 = (i + 1) / 6f;
                float y0 = topY + sag * (float) Math.sin(k0 * Math.PI), y1 = topY + sag * (float) Math.sin(k1 * Math.PI);
                Glass.pill(cx - sw + 2 * sw * k0, Math.min(y0, y1) - lw * 0.6f, 2 * sw / 6f + 0.5f, Math.abs(y1 - y0) + lw * 1.4f, lw * 0.5f, fabric);
            }
            // backrest: two posts from the rear top bar with a fabric band, folded flat against the legs at first
            float bl = 0.5f * s, lean = 0.06f * s * back;
            float bxTop = cx + hx + lean, byTop = topY - bl * (0.35f + 0.65f * back);
            Glass.line(cx + hx, topY, bxTop, byTop, lw, metal);
            Glass.pill(Math.min(cx + hx, bxTop) - lw, byTop + bl * 0.08f, Math.abs(bxTop - cx - hx) + 2.2f * lw, bl * 0.42f * (0.35f + 0.65f * back), lw * 0.8f, fabric);
            Glass.end();
        }
    }

    /** The menu's own player only when no player plays inside the world film or the live scene. */
    private static boolean host() {
        return !ObiScene.active() && !ObiStage.planned();
    }

    /** Version line, and the dark before a world starts (after the widgets). */
    public static void overlay(DrawContext g, int w, int h) {
        float f = FOOT.get()[0];
        Kit.text(g, Ui.t("OBI Client · Minecraft " + net.minecraft.SharedConstants.getGameVersion().name()), 162, Kit.HM - 21, 12.5f, Kit.al(0xA0FFFFFF, f));
        Kit.textR(g, Ui.t("Copyright Mojang AB. Do not distribute!"), Kit.WM - 30, Kit.HM - 21, 12.5f, Kit.al(0xA0FFFFFF, f));
        float o = launchAt < 0 ? 0f : ease((now - launchAt - LAUNCH * 0.45f) / (LAUNCH * 0.55f));
        if (o > 0.01f) g.fill(0, 0, w, h, Kit.al(0xFF07050C, o));
    }
}
