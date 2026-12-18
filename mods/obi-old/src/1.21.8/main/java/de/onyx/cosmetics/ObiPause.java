package de.onyx.cosmetics;

import de.onyx.cosmetics.mixin.LevelPropertiesAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.OpenToLanScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.StatsScreen;
import net.minecraft.client.gui.screen.advancement.AdvancementsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.NetworkUtils;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameMode;
import net.minecraft.world.level.LevelInfo;

/**
 * The OBI pause menu (Esc while you play), with the same rail, account and loadout as the lobby, your
 * player in the middle, and a page for the settings of your own world: game mode, difficulty, commands,
 * LAN. Those are Minecraft's own settings, changed on your own server; on somebody else's server the
 * page is locked. The screen stays Minecraft's GameMenuScreen, so the game pauses exactly as before.
 */
public final class ObiPause {
    private ObiPause() {}

    private static Screen screen;
    /** 0 pause, 1 world settings. */
    private static int page;
    private static long openedAt, pageAt;
    private static float lookYaw, lookPitch;
    private static long waveAt = -10000L;

    // the world settings as they are set on the page, not applied yet
    private static int mode, difficulty;
    private static boolean commands, locked, lan, wasCommands, wasLocked, wasLan, hardcore;
    private static int wasMode, wasDifficulty;

    private static final GameMode[] MODES = {GameMode.SURVIVAL, GameMode.CREATIVE, GameMode.ADVENTURE, GameMode.SPECTATOR};
    private static final Difficulty[] DIFFS = {Difficulty.PEACEFUL, Difficulty.EASY, Difficulty.NORMAL, Difficulty.HARD};

    public static boolean active(boolean showMenu) {
        return showMenu && MenuStyle.on() && Soft.usable() && MinecraftClient.getInstance().player != null;
    }

    /** Game tests: the page the open menu shows. */
    static void testPage(int p) {
        page = p;
        pageAt = Kit.ms() - 5000;
    }

    private static Supplier<float[]> in(int delay, float dx, float dy, boolean paged) {
        return () -> {
            float p = Kit.easeOut((Kit.ms() - (paged ? Math.max(openedAt, pageAt) : openedAt) - delay) / 420f);
            return new float[]{p, dx * (1f - p), dy * (1f - p)};
        };
    }

    private static final Supplier<float[]> RAIL = in(0, -60, 0, false), CHIP = in(80, 0, -40, false), LOAD = in(120, 70, 0, false), PERF = in(200, 70, 0, false), HEAD = in(40, -40, 0, true),
        MID = in(100, 0, 40, true), PAGE = in(0, 0, 40, true);

    private static long pickAt = -100000L;
    private static final Supplier<float[]> PICK = () -> {
        float p = Kit.easeOut((Kit.ms() - pickAt) / 300f);
        return new float[]{p, 30f * (1f - p), 0f};
    };

    private static boolean friends;

    private static void friends(Runnable reinit) {
        friends = !friends;
        Kit.picking = false;
        pickAt = Kit.ms();
        page = 0;
        if (friends) ObiSocial.wake();
        reinit.run();
    }

    private static Runnable again;

    private static void pick(boolean on, Runnable reinit) {
        Kit.picking = on;
        friends = false;
        pickAt = Kit.ms();
        reinit.run();
    }

    private static IntegratedServer own() {
        return MinecraftClient.getInstance().getServer();
    }

    private static String world() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (own() != null) return own().getSaveProperties().getLevelName();
        var e = mc.getCurrentServerEntry();
        return e != null && e.name != null && !e.name.isBlank() ? e.name : "Server";
    }

    private static void show(int p, Runnable reinit) {
        if (p == page) return;
        page = p;
        pageAt = Kit.ms();
        if (p == 1) readWorld();
        reinit.run();
    }

    private static void readWorld() {
        IntegratedServer sv = own();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (sv == null) return;
        GameMode gm = mc.interactionManager == null ? GameMode.SURVIVAL : mc.interactionManager.getCurrentGameMode();
        for (int i = 0; i < MODES.length; i++) if (MODES[i] == gm) mode = i;
        for (int i = 0; i < DIFFS.length; i++) if (DIFFS[i] == sv.getSaveProperties().getDifficulty()) difficulty = i;
        commands = sv.getSaveProperties().areCommandsAllowed();
        locked = sv.getSaveProperties().isDifficultyLocked();
        hardcore = sv.getSaveProperties().isHardcore();
        lan = sv.isRemote();
        wasMode = mode;
        wasDifficulty = difficulty;
        wasCommands = commands;
        wasLocked = locked;
        wasLan = lan;
    }

    private static boolean changed() {
        return mode != wasMode || difficulty != wasDifficulty || commands != wasCommands || locked != wasLocked || lan != wasLan;
    }

    /** Everything on your own server, the same calls Minecraft's own screens make. */
    private static void apply() {
        IntegratedServer sv = own();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (sv == null || mc.player == null) return;
        int m = mode, d = difficulty;
        boolean cmd = commands, lock = locked, doMode = mode != wasMode, doDiff = difficulty != wasDifficulty, doCmd = commands != wasCommands, doLock = locked && !wasLocked;
        var id = mc.player.getUuid();
        sv.execute(() -> {
            if (doDiff) sv.setDifficulty(DIFFS[d], true);
            if (doLock) sv.setDifficultyLocked(lock);
            ServerPlayerEntity p = sv.getPlayerManager().getPlayer(id);
            if (doCmd && sv.getSaveProperties() instanceof LevelPropertiesAccessor a) {
                LevelInfo i = a.obi$info();
                a.obi$info(new LevelInfo(i.getLevelName(), i.getGameMode(), i.isHardcore(), i.getDifficulty(), cmd, i.getGameRules(), i.getDataConfiguration()));
                if (p != null) sv.getPlayerManager().sendCommandTree(p);
            }
            if (doMode && p != null) p.changeGameMode(MODES[m]);
        });
        if (lan && !wasLan && !sv.isRemote()) {
            int port = NetworkUtils.findLocalPort();
            boolean ok = sv.openToLan(MODES[m], cmd, port);
            mc.inGameHud.getChatHud().addMessage(ok ? net.minecraft.server.command.PublishCommand.getStartedText(port) : Text.translatable("commands.publish.failed"));
            mc.updateWindowTitle();
        }
    }

    // ------------------------------------------------------------------ build

    public static void build(Screen sc, int w, int h, Consumer<ClickableWidget> add, Runnable reinit) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Kit.fit(w, h);
        Kit.refresh();
        if (sc != screen) {
            screen = sc;
            page = 0;
            Kit.picking = false;
            friends = false;
            openedAt = Kit.ms();
            pageAt = openedAt - 5000;
            WorldShot.want();
        }
        boolean mine = own() != null;
        if (!mine) page = 0;
        Runnable none = () -> {};
        Kit.rail(add, List.of(
                new Kit.Item("Pause", "pause", false, () -> show(0, reinit)),
                new Kit.Item("Loadout", "loadout", false, () -> mc.setScreen(ObiMenu.page(sc, 2))),
                new Kit.Item(Ui.tr("Welt", "World"), "globe", !mine, () -> show(1, reinit)),
                new Kit.Item("Mods", "mods", false, () -> mc.setScreen(ObiMenu.page(sc, 0))),
                new Kit.Item(Ui.tr("Garderobe", "Wardrobe"), "shirt", false, () -> mc.setScreen(ObiMenu.page(sc, 3))),
                new Kit.Item(Ui.tr("Freunde", "Friends"), "friends", false, () -> friends(reinit))),
            List.of(new Kit.Item(Ui.tr("Optionen", "Options"), "options", false, () -> mc.setScreen(new OptionsScreen(sc, mc.options)))),
            rail(), RAIL);
        if (page == 1) {
            worldPage(add, sc, reinit);
            return;
        }
        again = reinit;
        if (friends) ObiFriends.build(add, sc, 116, Kit.HM - 160, PICK, () -> friends(reinit), reinit, () -> {
            // out of here, then the lobby takes you along
            leaveWorld(mc);
            mc.setScreen(new net.minecraft.client.gui.screen.TitleScreen());
            ObiSocial.joinAt = Kit.ms() + 1500;
        });
        else if (Kit.picking) Kit.picker(add, 116, Kit.HM - 160, PICK, () -> pick(false, reinit), reinit);
        else Kit.loadout(add, sc, LOAD, () -> pick(true, reinit));

        // back into the game, big
        add.accept(new Tap(170, 318, 520, 104, Ui.tr("Weiterspielen", "Resume"), in(80, -40, 0, true), ObiPause::resume, () -> mc.setScreen(null)));
        record T(String name, String icon, boolean locked, Runnable act) {}
        List<T> tiles = new ArrayList<>();
        tiles.add(new T(Ui.tr("Welt-Einstellungen", "World settings"), "globe", !mine, () -> show(1, reinit)));
        tiles.add(new T("Mods", "mods", false, () -> mc.setScreen(ObiMenu.page(sc, 0))));
        tiles.add(new T(Ui.tr("Fortschritte", "Advancements"), "star", false, () -> mc.setScreen(new AdvancementsScreen(mc.player.networkHandler.getAdvancementHandler(), sc))));
        tiles.add(new T(Ui.tr("Statistiken", "Statistics"), "stats", false, () -> mc.setScreen(new StatsScreen(sc, mc.player.getStatHandler()))));
        boolean lanOpen = mine && own().isRemote() && !ObiTunnel.partyOnly;
        tiles.add(new T(lanOpen ? Ui.tr("Im LAN offen", "Open to LAN") : Ui.tr("Im LAN öffnen", "Open to LAN"), "wifi", !mine || lanOpen, () -> mc.setScreen(new OpenToLanScreen(sc))));
        tiles.add(new T(Ui.tr("Optionen", "Options"), "options", false, () -> mc.setScreen(new OptionsScreen(sc, mc.options))));
        for (int i = 0; i < tiles.size(); i++) {
            T t = tiles.get(i);
            Tap b = new Tap(170 + (i % 2) * 267f, 438 + (i / 2) * 102f, 253, 88, t.name(), in(130 + i * 45, -40, 0, true), (g, bt, x, y, bw, bh, a) -> {
                float hv = bt.locked ? bt.hover * 0.3f : bt.hover;
                y -= 3f * hv;
                Kit.panel(g, x, y, bw, bh, 26, a);
                Kit.field(g, x, y, bw, bh, 26, a, hv, 0f);
                int c = bt.locked ? Soft.mix(0xFF5F5A70, 0xFF8F89A3, bt.hover) : 0xFFECE8F5;
                int acc = bt.locked ? c : 0xFF000000 | Ui.light(Ui.accent(), 0.25f + 0.4f * hv);
                Kit.fill(g, x + 16, y + 21, 46, 46, 16, Kit.al(bt.locked ? 0x10FFFFFF : Kit.acc(0x28), a));
                Kit.icon(g, t.icon(), x + 39, y + 44, 22 * (1f + 0.14f * hv), Kit.al(acc, a));
                Kit.text(g, Kit.fit(t.name(), 168, 16, true), x + 76 + 3 * hv, y + 44, 16, Kit.al(c, a));
                if (bt.locked) Kit.icon(g, "lock", x + bw - 24, y + 24, 12, Kit.al(c, a));
            }, t.act());
            if (t.locked()) b.lock();
            add.accept(b);
        }
        String leave = mine ? Ui.tr("Speichern und zum Hauptmenü", "Save and quit to title") : Ui.tr("Verbindung trennen", "Disconnect");
        boolean[] gone = {false};
        add.accept(new Tap(170, 746, 520, 72, leave, in(420, -40, 0, true), (g, b, x, y, bw, bh, a) -> {
            y -= 2f * b.hover;
            Kit.glow(g, x + 8, y + 12, bw - 16, bh - 8, 26, 26, Kit.al(0x50000000, a));
            Kit.fillV(g, x, y, bw, bh, 26, Kit.al(Soft.mix(0xC83A1620, 0xF0702334, b.hover), a), Kit.al(Soft.mix(0xC82A1018, 0xF0531A28, b.hover), a));
            Kit.ring(g, x, y, bw, bh, 26, 1f, Kit.al(Soft.mix(0x60FF8A9C, 0xC0FF8A9C, b.hover), a), Kit.al(0x30FF8A9C, a));
            Kit.icon(g, "exit", x + 38 + 3 * b.hover, y + bh / 2f, 22, Kit.al(0xFFFFB3BF, a));
            Kit.text(g, Ui.b(leave), x + 66 + 3 * b.hover, y + bh / 2f, 18, Kit.al(0xFFFFD6DC, a));
        }, () -> {
            if (gone[0]) return;
            gone[0] = true;
            mc.getAbuseReportContext().tryShowDraftScreen(mc, sc, () -> leaveWorld(mc), true);
            if (mc.currentScreen == sc) gone[0] = false;
        }));
        // click yourself: you wave
        add.accept(new Tap(960, 300, 240, 520, Kit.name(), () -> new float[]{1f, 0f, 0f}, (g, b, x, y, bw, bh, a) -> {}, () -> waveAt = Kit.ms()).plain());
    }

    private static int rail() {
        return page == 1 ? 2 : 0;
    }

    private static void resume(DrawContext g, Tap b, float x, float y, float w, float h, float a) {
        float t = Kit.ms() / 1000f, pulse = 0.5f + 0.5f * (float) Math.sin(t * 1.9), hv = b.hover;
        y -= 3f * hv;
        int acc = Ui.accent(), hi = Ui.light(acc, 0.52f), mid = Ui.light(acc, 0.2f), lo = Ui.dark(acc, 0.12f);
        Kit.glow(g, x + 10, y + 10, w - 20, h - 8, 26, 24 + 12 * hv, Kit.al(0xFF000000 | acc, a * (0.28f + 0.12f * pulse + 0.2f * hv)));
        Kit.fillD(g, x, y, w, h, 28, Kit.al(0xFF000000 | Ui.light(hi, 0.18f * hv), a), Kit.al(0xFF000000 | Ui.light(mid, 0.15f * hv), a), Kit.al(0xFF000000 | lo, a));
        Kit.ring(g, x, y, w, h, 28, 1.5f, Kit.al(0x90FFFFFF, a), Kit.al(0x10FFFFFF, a));
        int ink = Kit.al(0xFF1A0F2E, a);
        Kit.icon(g, "triangle", x + 66 + 5 * hv, y + h / 2f, 44 * (1f + 0.05f * pulse), ink);
        Kit.text(g, Ui.d(Ui.tr("WEITERSPIELEN", "RESUME")), x + 108, y + 42, 26, ink);
        Kit.text(g, Ui.t(Ui.tr("Zurück ins Spiel", "Back to the game")), x + 109, y + 72, 14, Kit.al(0xC01A0F2E, a));
    }

    // ------------------------------------------------------------------ world settings

    private static final float PX = 500, PY = 130, PW = 920, PH = 715;

    private static void worldPage(Consumer<ClickableWidget> add, Screen sc, Runnable reinit) {
        MinecraftClient mc = MinecraftClient.getInstance();
        boolean hard = hardcore;
        segments(add, PY + 168, new String[]{Ui.tr("Überleben", "Survival"), Ui.tr("Kreativ", "Creative"), Ui.tr("Abenteuer", "Adventure"), Ui.tr("Zuschauer", "Spectator")}, () -> mode, i -> mode = i, hard);
        segments(add, PY + 284, new String[]{Ui.tr("Friedlich", "Peaceful"), Ui.tr("Einfach", "Easy"), "Normal", Ui.tr("Schwer", "Hard")}, () -> difficulty, i -> difficulty = i, hard || wasLocked);
        toggle(add, 0, Ui.tr("Befehle erlauben", "Allow commands"), Ui.tr("Cheats wie /gamemode und /time", "Cheats like /gamemode and /time"), () -> commands, () -> commands = !commands, hard);
        toggle(add, 1, Ui.tr("Schwierigkeit sperren", "Lock difficulty"), Ui.tr("Lässt sich danach nicht mehr ändern", "Cannot be changed afterwards"), () -> locked, () -> locked = !locked, hard || wasLocked);
        toggle(add, 2, Ui.tr("Im LAN öffnen", "Open to LAN"), Ui.tr("Freunde im selben WLAN können beitreten", "Friends in the same Wi-Fi can join"), () -> lan, () -> lan = !lan, wasLan);
        toggle(add, 3, Ui.tr("Für deine Party offen", "Open for your party"), Ui.tr("Geht von selbst an, wenn du eine Party leitest", "Turns on by itself when you lead a party"), ObiTunnel::hosting, () -> {}, true);
        add.accept(new Tap(PX + PW - 36 - 440, PY + PH - 92, 210, 60, Ui.tr("Zurück", "Back"), PAGE, (g, b, x, y, w, h, a) -> {
            Kit.field(g, x, y, w, h, 24, a, b.hover, 0f);
            Kit.textC(g, Ui.b(Ui.tr("Zurück", "Back")), x + w / 2f, y + h / 2f, 17, Kit.al(0xFFECE8F5, a));
        }, () -> show(0, reinit)));
        add.accept(new Tap(PX + PW - 36 - 216, PY + PH - 92, 216, 60, Ui.tr("Übernehmen", "Apply"), PAGE, (g, b, x, y, w, h, a) -> {
            b.on = changed();
            int acc = Ui.accent();
            float k = 0.35f + 0.65f * b.sel;
            if (b.sel > 0.02f) Kit.glow(g, x + 8, y + 8, w - 16, h - 6, 24, 20, Kit.al(Kit.acc(0x80), a * b.sel));
            Kit.fillD(g, x, y, w, h, 24, Kit.al(0xFF000000 | Ui.light(acc, 0.5f + 0.15f * b.hover), a * k), Kit.al(0xFF000000 | Ui.light(acc, 0.2f + 0.15f * b.hover), a * k), Kit.al(0xFF000000 | Ui.dark(acc, 0.1f), a * k));
            Kit.textC(g, Ui.b(Ui.tr("Übernehmen", "Apply")), x + w / 2f, y + h / 2f, 17, Kit.al(0xFF1A0F2E, a * (0.6f + 0.4f * b.sel)));
        }, () -> {
            if (!changed()) return;
            apply();
            show(0, reinit);
        }));
    }

    /** Four choices in a row, the light glides to the chosen one. */
    private static void segments(Consumer<ClickableWidget> add, float y, String[] names, Supplier<Integer> get, IntConsumer set, boolean lockedRow) {
        float x = PX + 36, w = (PW - 72) / 4f;
        float[] pos = {-1f};
        long[] last = {Kit.ms()};
        for (int i = 0; i < 4; i++) {
            int k = i;
            Tap t = new Tap(x + i * w, y, w, 60, names[i], PAGE, (g, b, bx, by, bw, bh, a) -> {
                if (k == 0) { // the first one also draws the row
                    Kit.fill(g, bx, by, PW - 72, bh, 24, Kit.al(0x50000000, a));
                    Kit.ring(g, bx, by, PW - 72, bh, 24, 1f, Kit.al(0x20E8E0FF, a), Kit.al(0x14E8E0FF, a));
                    long now = Kit.ms();
                    float want = get.get();
                    pos[0] = pos[0] < 0 ? want : pos[0] + (want - pos[0]) * Math.min(1f, (now - last[0]) / 85f);
                    last[0] = now;
                    float gx = bx + pos[0] * w + 5, la = lockedRow ? 0.4f : 1f;
                    Kit.glow(g, gx + 6, by + 10, w - 22, bh - 18, 18, 14, Kit.al(Kit.acc(0x60), a * la));
                    Kit.fillD(g, gx, by + 5, w - 10, bh - 10, 20, Kit.al(0xFF000000 | Ui.light(Ui.accent(), 0.4f), a * la), Kit.al(0xFF000000 | Ui.light(Ui.accent(), 0.15f), a * la), Kit.al(0xFF000000 | Ui.dark(Ui.accent(), 0.1f), a * la));
                }
                b.on = get.get() == k;
                int c = Soft.mix(lockedRow ? 0xFF5F5A70 : Soft.mix(0xFFA59FB9, 0xFFFFFFFF, b.hover), 0xFF1A0F2E, b.sel);
                Kit.textC(g, b.on ? Ui.b(names[k]) : Ui.t(names[k]), bx + w / 2f, by + bh / 2f, 17, Kit.al(c, a));
            }, () -> set.accept(k)).plain();
            if (lockedRow) t.lock();
            add.accept(t);
        }
    }

    private static void toggle(Consumer<ClickableWidget> add, int i, String name, String sub, Supplier<Boolean> get, Runnable act, boolean off) {
        Tap t = new Tap(PX + 36, PY + 370 + i * 62f, PW - 72, 56, name, in(40 + i * 45, 0, 30, true), (g, b, x, y, w, h, a) -> {
            b.on = get.get();
            float hv = off ? 0f : b.hover;
            Kit.field(g, x, y, w, h, 22, a, hv, 0f);
            int c = off ? 0xFF8F89A3 : 0xFFECE8F5;
            Kit.text(g, Ui.b(name), x + 22 + 3 * hv, y + 21, 16, Kit.al(c, a));
            Kit.text(g, Ui.t(sub), x + 22 + 3 * hv, y + 39, 12.5f, Kit.al(0xFF8F89A3, a));
            float tx = x + w - 78, ty = y + h / 2f - 15, k = b.sel, la = off ? 0.45f : 1f;
            if (k > 0.02f) Kit.glow(g, tx + 4, ty + 4, 46, 22, 11, 10, Kit.al(Kit.acc(0x80), a * k * la));
            Kit.fill(g, tx, ty, 54, 30, 15, Kit.al(Soft.mix(0xFF3A3546, 0xFF000000 | Ui.accent(), k), a * la));
            float stretch = 6f * (float) Math.sin(Math.PI * k);
            Kit.fill(g, tx + 4 + (24 - stretch) * k, ty + 4, 22 + stretch, 22, 11, Kit.al(0xFFFFFFFF, a * la));
            if (off) Kit.icon(g, "lock", tx - 24, y + h / 2f, 14, Kit.al(0xFF8F89A3, a));
        }, act);
        if (off) t.lock();
        add.accept(t);
    }

    // ------------------------------------------------------------------ render

    public static void render(DrawContext g, int w, int h, int mx, int my) {
        Kit.fit(w, h);
        Kit.frost = false;
        Kit.icons = false;
        float sh = Kit.easeOut((Kit.ms() - openedAt) / 400f);
        Kit.fillH(g, 0, 0, 760, Kit.HM, 0, Kit.al(0xB0050409, sh), Kit.al(0x30050409, sh));
        Kit.fillH(g, 760, 0, Kit.WM - 760, Kit.HM, 0, Kit.al(0x30050409, sh), Kit.al(0x70050409, sh));
        // a few motes in your colour, so the pause is not dead
        Soft.lobby(g, w, h, 6, Kit.ms() % 3_600_000L / 1000f, Ui.light(Ui.accent(), 0.4f), 0.35f * sh);
        Kit.drawRail(g, rail(), RAIL.get());
        Kit.drawAccount(g, CHIP.get());
        if (page == 1) {
            drawWorld(g);
            return;
        }
        if (friends && again != null && ObiFriends.built != ObiSocial.version) {
            ObiFriends.built = ObiSocial.version;
            Runnable r = again;
            Screen sc = screen;
            MinecraftClient.getInstance().send(() -> {
                if (MinecraftClient.getInstance().currentScreen == sc) r.run();
            });
        }
        if (friends) ObiFriends.draw(g, 116, Kit.HM - 160, PICK.get());
        else if (Kit.picking) Kit.drawPicker(g, 116, Kit.HM - 160, PICK.get());
        else {
            Kit.drawLoadout(g, LOAD.get());
            perf(g, PERF.get());
        }
        header(g);

        // you
        float[] m = MID.get();
        float s = 240f * Kit.U, fx = 1080f, fy = 820f + m[2];
        Kit.glow(g, fx - 150, 470 + m[2], 300, 260, 130, 110, Kit.al(Kit.acc(0x50), m[0]));
        Kit.glow(g, fx - 80, fy - 8, 160, 18, 9, 18, Kit.al(0xA0000000, m[0]));
        if (m[0] > 0.3f) ObiActor.draw(g, fx * Kit.U, fy * Kit.U, s, pose(mx, my, fx * Kit.U, fy * Kit.U, s));
        Kit.tag(g, fx, 270 - (Outfit.has(de.onyx.cosmetics.wear.Wear.Slot.HAT) || Outfit.has(de.onyx.cosmetics.wear.Wear.Slot.HALO) ? 72 : 0) + m[2], m[0]);
    }

    private static ObiActor.Pose pose(float mx, float my, float fx, float fy, float s) {
        ObiActor.Pose p = new ObiActor.Pose();
        long t = Kit.ms();
        float tx = MathHelper.clamp((mx - fx) / (s * 4f), -1f, 1f), ty = MathHelper.clamp((my - (fy - 1.7f * s)) / (s * 3f), -1f, 1f);
        lookYaw += (tx - lookYaw) * 0.08f;
        lookPitch += (ty - lookPitch) * 0.08f;
        p.bodyYaw = lookYaw * 22f;
        p.headYaw = -lookYaw * 0.55f;
        p.headPitch = lookPitch * 0.45f;
        float br = (float) Math.sin(t / 900.0);
        p.rightArmRoll = 0.06f + br * 0.03f;
        p.leftArmRoll = -0.06f - br * 0.03f;
        p.rightArm = 0.05f * (float) Math.sin(t / 1300.0);
        p.leftArm = -p.rightArm;
        // turns in when the menu opens, and waves when clicked
        float in = Kit.easeOut((t - openedAt - 100) / 700f);
        p.bodyYaw += 80f * (1f - in);
        float q = (t - waveAt) / 1500f;
        if (q >= 0f && q < 1f) {
            float a = (float) Math.sin(Math.PI * q);
            a = Math.min(1f, a * 2f);
            p.rightArm = -2.7f * a;
            p.rightArmRoll = 0.45f * a * (float) Math.sin((t - waveAt) / 95.0);
            p.bob = 0.16f * (float) Math.sin(Math.PI * Kit.clamp01(q * 4f));
        }
        return p;
    }

    private static void header(DrawContext g) {
        float[] m = HEAD.get();
        float a = m[0], x = 172 + m[1];
        IntegratedServer sv = own();
        MinecraftClient mc = MinecraftClient.getInstance();
        String kind = sv == null ? Ui.tr("MEHRSPIELER · PAUSE", "MULTIPLAYER · PAUSE") : sv.isRemote() ? Ui.tr("LAN-WELT · PAUSE", "LAN WORLD · PAUSE") : Ui.tr("EINZELSPIELER · PAUSE", "SINGLEPLAYER · PAUSE");
        float pu = 0.5f + 0.5f * (float) Math.sin(Kit.ms() / 500.0);
        Kit.glow(g, x, 153, 9, 9, 4.5f, 8, Kit.al(Kit.acc(0xC0), a * pu));
        Kit.fill(g, x, 153, 9, 9, 4.5f, Kit.al(0xFF000000 | Ui.light(Ui.accent(), 0.25f), a));
        Kit.spaced(g, kind, x + 20, 158, 13, 2.4f, Kit.al(0xFFC9C3DA, a));
        Text n = Ui.d(world());
        float px = Math.min(52f, 52f * 700f / Math.max(1f, Kit.width(n, 52)));
        Kit.text(g, n, x - 2, 213, px, Kit.al(0xFFFFFFFF, a));
        String sub = mc.interactionManager == null ? "" : mc.interactionManager.getCurrentGameMode().getSimpleTranslatableName().getString();
        if (mc.world != null) sub += " · " + mc.world.getDifficulty().getTranslatableName().getString();
        Kit.text(g, Ui.t(sub), x, 268, 18, Kit.al(0xFFB6B0C9, a));
    }

    // ------------------------------------------------------------------ performance

    private static final float[] fps = new float[60];
    private static int fpsN;
    private static long fpsAt;
    private static float shownFps = -1;

    private static void perf(DrawContext g, float[] m) {
        MinecraftClient mc = MinecraftClient.getInstance();
        float a = m[0], x = Kit.WM - 410 + m[1], y = 563;
        int now = mc.getCurrentFps();
        if (Kit.ms() - fpsAt > 250) {
            fpsAt = Kit.ms();
            fps[fpsN++ % fps.length] = now;
        }
        shownFps = shownFps < 0 ? 0 : shownFps + (now - shownFps) * 0.1f; // counts up
        Kit.panel(g, x, y, 380, 150, 30, a);
        Kit.spaced(g, Ui.tr("LEISTUNG", "PERFORMANCE"), x + 21, y + 26, 12.5f, 2.2f, Kit.al(0xFF9A94AD, a));
        int n = Math.min(fpsN, fps.length);
        float max = 30;
        for (int i = 0; i < n; i++) max = Math.max(max, fps[i]);
        for (int i = 0; i < n; i++) {
            float v = fps[(fpsN - n + i) % fps.length] / max, bh = Math.max(3, 34 * v);
            Kit.fill(g, x + 21 + (fps.length - n + i) * 5.63f, y + 78 - bh, 4, bh, 2, Kit.al(Soft.mix(Kit.acc(0x50), Kit.acc(0xFF), v), a * (0.3f + 0.7f * i / Math.max(1f, n))));
        }
        Runtime rt = Runtime.getRuntime();
        double used = (rt.totalMemory() - rt.freeMemory()) / 1073741824.0, all = rt.maxMemory() / 1073741824.0;
        cell(g, x + 21, y + 90, String.valueOf(Math.round(shownFps)), "FPS", a);
        cell(g, x + 130, y + 90, Kit.num(1000.0 / Math.max(1, now), 1) + " ms", Ui.tr("pro Bild", "per frame"), a);
        cell(g, x + 248, y + 90, Kit.num(used, 1) + " / " + Kit.num(all, 0) + " GB", Ui.tr("Speicher", "Memory"), a);
    }

    private static void cell(DrawContext g, float x, float y, String v, String label, float a) {
        Kit.text(g, Ui.b(v), x, y + 14, 18, Kit.al(0xFFECE8F5, a));
        Kit.text(g, Ui.t(label), x, y + 37, 12.5f, Kit.al(0xFFA59FB9, a));
    }

    private static void drawWorld(DrawContext g) {
        float[] m = PAGE.get();
        float a = m[0], y = PY + m[2];
        Kit.panel(g, PX, y, PW, PH, 38, a);
        Kit.fill(g, PX + 36, y + 34, 58, 58, 20, Kit.al(Kit.acc(0x30), a));
        Kit.icon(g, "globe", PX + 65, y + 63, 28, Kit.al(0xFF000000 | Ui.light(Ui.accent(), 0.3f), a));
        Kit.text(g, Ui.d(Ui.tr("Welt-Einstellungen", "World settings")), PX + 114, y + 52, 32, Kit.al(0xFFFFFFFF, a));
        Kit.text(g, Kit.fit(world() + (hardcore ? " · Hardcore" : ""), 700, 17, false), PX + 115, y + 86, 17, Kit.al(0xFFA59FB9, a));
        Kit.spaced(g, Ui.tr("DEIN SPIELMODUS", "YOUR GAME MODE"), PX + 40, y + 146, 12.5f, 2.2f, Kit.al(0xFF9A94AD, a));
        Kit.spaced(g, Ui.tr("SCHWIERIGKEIT", "DIFFICULTY"), PX + 40, y + 262, 12.5f, 2.2f, Kit.al(0xFF9A94AD, a));
    }

    private static void leaveWorld(MinecraftClient mc) {
        boolean own = mc.isInSingleplayer();
        if (mc.world != null) mc.world.disconnect(ClientWorld.QUITTING_MULTIPLAYER_TEXT);
        if (own) mc.disconnectWithSavingScreen();
        else mc.disconnectWithProgressScreen();
    }
}
