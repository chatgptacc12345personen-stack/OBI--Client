package de.onyx.cosmetics;

import com.mojang.blaze3d.platform.InputConstants;
import de.onyx.cosmetics.wear.Wear;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsList;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;

/**
 * Dev-only check of the OBI menu (run with ONYX_ONLY=obimenu, or menubench for the measuring alone): every way to open and close
 * it, pages, filters, search, switches that are kept, armour and hand with the camera beside it and back again, its key in
 * Minecraft's own settings, the menu without a world; pictures in several window and GUI sizes; and FPS.
 */
public class MenuTest implements FabricClientGameTest {
    private static final int RSHIFT = code("keyboard.right.shift");

    @Override
    public void runTest(ClientGameTestContext ctx) {
        String only = System.getenv("ONYX_ONLY");
        if (!"obimenu".equals(only) && !"menubench".equals(only)) return;
        MenuTest.modFile();
        MenuTest.plainModFile();
        ctx.runOnClient(c -> c.options.framerateLimit().set(60));
        size(ctx, 1920, 1080);
        if ("obimenu".equals(only)) lobby(ctx);
        try (var world = ctx.worldBuilder().setUseConsistentSettings(false).adjustSettings(s -> { s.setSeed("obi"); s.setGameMode(net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode.CREATIVE); }).create()) {
            var s = world.getServer();
            for (String k : new String[]{"gamerule advance_time false", "gamerule advance_weather false", "gamerule spawn_mobs false", "gamerule send_command_feedback false", "weather clear", "time set 4000", "kill @e[type=!player]",
                "item replace entity @p armor.head with minecraft:diamond_helmet", "item replace entity @p armor.chest with minecraft:diamond_chestplate[minecraft:trim={pattern:\"minecraft:silence\",material:\"minecraft:gold\"}]",
                "item replace entity @p armor.legs with minecraft:diamond_leggings", "item replace entity @p armor.feet with minecraft:diamond_boots", "item replace entity @p weapon.mainhand with minecraft:diamond_sword"}) s.runCommand(k);
            setUp(ctx);
            stage(s);
            ctx.waitTicks(200); // chunks are made and drawn
            if ("menubench".equals(only)) {
                bench(ctx);
                return;
            }
            ways(ctx);
            pages(ctx);
            features(ctx);
            armour(ctx, s);
            key(ctx);
            sizes(ctx);
            german(ctx);
            left(ctx, s);
        }
        check(ctx.computeOnClient(c -> !LiveView.active() && c.options.getCameraType() == CameraType.THIRD_PERSON_BACK), "the camera was left behind with the world");
        ctx.runOnClient(c -> c.options.setCameraType(CameraType.FIRST_PERSON));
    }

    /** A place with room around it, over the trees. */
    static void stage(TestServerContext s) {
        s.runCommand("fill -9 119 -9 9 119 9 minecraft:grass_block");
        s.runCommand("tp @p 0.5 120 0.5 200 8");
    }

    /** As if the launcher had handed over a design. */
    static void setUp(ClientGameTestContext ctx) {
        ctx.runOnClient(c -> {
            Visuals.raw = com.google.gson.JsonParser.parseString("{\"version\":1,\"crosshair\":{\"style\":\"circle\",\"smooth\":true},\"outline\":{\"on\":true},\"wings\":{\"on\":true},\"cape\":{\"on\":true},\"jump\":{\"on\":true},\"steps\":{\"on\":true},\"menu\":{\"on\":true}}").getAsJsonObject();
            Visuals.current = Visuals.withSwitches();
            for (Features.Feature f : Features.ALL) if (Features.off().contains(f.id())) Features.set(f.id(), true);
            SelfView.reset();
        });
    }

    // ------------------------------------------------------------------ helpers

    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("menu: " + what);
    }

    /** A key or mouse button by its name in options.txt; the numbers are others since 26.3. */
    static int code(String name) {
        return InputConstants.getKey("key." + name).getValue();
    }

    /** 26.4 also says whether the key is being repeated. */
    private static net.minecraft.client.input.KeyEvent event(int key) {
        try {
            var k = net.minecraft.client.input.KeyEvent.class.getConstructors()[0];
            return (net.minecraft.client.input.KeyEvent) (k.getParameterCount() == 3 ? k.newInstance(key, 0, 0) : k.newInstance(key, 0, 0, true));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    static void size(ClientGameTestContext ctx, int w, int h) {
        // resizing by the test tool loses the graphics card with Vulkan, also on Minecraft's own title screen: there the window keeps the size it was opened with
        if (System.getenv("ONYX_SIZE") == null) ctx.getInput().resizeWindow(w, h);
        ctx.waitTicks(3);
    }

    static void shot(ClientGameTestContext ctx, String name) {
        ctx.waitTicks(16);
        ctx.takeScreenshot("menu-" + name);
    }

    static boolean open(ClientGameTestContext ctx) {
        return ctx.computeOnClient(c -> VersionTest.open(c) instanceof ObiMenu);
    }

    static ObiMenu menu(Minecraft c) {
        return (ObiMenu) VersionTest.open(c);
    }

    static void press(ClientGameTestContext ctx, int key) {
        ctx.getInput().pressKey(key);
        ctx.waitTicks(8);
    }

    static void cursor(ClientGameTestContext ctx, float x, float y) {
        double k = ctx.computeOnClient(c -> (double) Kit.U * c.getWindow().getGuiScale());
        ctx.getInput().setCursorPos(x * k, y * k);
        ctx.waitTick();
    }

    /** Clicks at Kit pixels, like a player. */
    static void click(ClientGameTestContext ctx, float x, float y) {
        cursor(ctx, x, y);
        ctx.getInput().pressMouse(code("mouse.left"));
        ctx.waitTicks(3);
    }

    static float[] tile(ClientGameTestContext ctx, String key) {
        float[] at = ctx.computeOnClient(c -> ((CardPage) menu(c).page()).at(key));
        check(at != null, "no tile " + key);
        return at;
    }

    static void clickTile(ClientGameTestContext ctx, String key) {
        float[] at = tile(ctx, key);
        click(ctx, at[0] + at[2] / 2f, at[1] + 100);
    }

    static void clickSwitch(ClientGameTestContext ctx, String key) {
        float[] at = tile(ctx, key);
        click(ctx, at[0] + at[2] - 37, at[1] + 26);
    }

    private static void dock(ClientGameTestContext ctx, int page) {
        float[] at = ctx.computeOnClient(c -> MenuDock.middle(page));
        click(ctx, at[0], at[1]);
        ctx.waitTicks(8);
        check(ctx.computeOnClient(c -> menu(c).number()) == page, "the dock did not open page " + page);
    }

    static List<String> keys(ClientGameTestContext ctx) {
        ctx.waitTicks(2);
        return ctx.computeOnClient(c -> ((CardPage) menu(c).page()).keys());
    }

    static void show(ClientGameTestContext ctx, int page) {
        ctx.runOnClient(c -> ObiMenu.testPage(page));
        ctx.waitTicks(10);
    }

    private static CameraType view(ClientGameTestContext ctx) {
        return ctx.computeOnClient(c -> c.options.getCameraType());
    }

    // ------------------------------------------------------------------ checks

    /** Without a world: everything works, a drawn figure stands in for the game. */
    private static void lobby(ClientGameTestContext ctx) {
        setUp(ctx);
        ctx.runOnClient(c -> VersionTest.screen(c, ObiMenu.page(VersionTest.open(c), ObiMenu.FUNCTIONS)));
        shot(ctx, "lobby-features");
        for (int p : new int[]{ObiMenu.ITEMS, ObiMenu.SKY, ObiMenu.DESIGNS, ObiMenu.OUTFIT, ObiMenu.MODS, ObiMenu.FUNCTIONS}) dock(ctx, p);
        clickTile(ctx, SelfView.ID);
        check(ctx.computeOnClient(c -> menu(c).panel() instanceof SelfSettings && LiveView.figure() && !LiveView.active()), "without a world a figure stands in");
        shot(ctx, "lobby-armour");
        press(ctx, code("keyboard.escape"));
        check(!open(ctx), "Esc closes the menu without a world");
        check(ctx.computeOnClient(c -> VersionTest.open(c) != null), "back to the screen before");
    }

    /** Every way in and out. */
    private static void ways(ClientGameTestContext ctx) {
        press(ctx, RSHIFT);
        check(open(ctx), "the key opens the menu");
        check(!ctx.computeOnClient(c -> VersionTest.hudHidden(c)), "the F1 setting stays");
        press(ctx, RSHIFT);
        check(!open(ctx), "the key closes the menu");
        press(ctx, RSHIFT);
        press(ctx, code("keyboard.escape"));
        check(!open(ctx), "Esc closes the menu");
        press(ctx, RSHIFT);
        float[] x = ctx.computeOnClient(c -> new float[]{ObiMenu.left() + ObiMenu.W - ObiMenu.PAD - 26, ObiMenu.top() + 132});
        click(ctx, x[0], x[1]);
        ctx.waitTicks(8);
        check(!open(ctx), "X closes the menu");
        // held down: opens once and stays open; closing with it held does not open it again
        ctx.getInput().holdKey(RSHIFT);
        ctx.waitTicks(20);
        check(open(ctx), "the held key opened the menu");
        ctx.getInput().releaseKey(RSHIFT);
        ctx.waitTicks(2);
        ctx.getInput().holdKey(RSHIFT);
        ctx.waitTicks(20);
        check(!open(ctx), "the held key closed the menu for good");
        ctx.getInput().releaseKey(RSHIFT);
        ctx.waitTicks(3);
        check(!open(ctx), "letting go does not open it");
        // from the pause menu and back there
        ctx.runOnClient(c -> { ObiMenu.set("menu", false); VersionTest.screen(c, new PauseScreen(true)); });
        ctx.waitTicks(5);
        double gui = ctx.computeOnClient(c -> (double) c.getWindow().getGuiScale());
        ctx.getInput().setCursorPos(39 * gui, 16 * gui); // the button at the top left
        ctx.waitTick();
        ctx.getInput().pressMouse(code("mouse.left"));
        ctx.waitTicks(8);
        check(open(ctx), "the button in the pause menu");
        press(ctx, code("keyboard.escape"));
        check(ctx.computeOnClient(c -> VersionTest.open(c) instanceof PauseScreen), "back to the pause menu");
        ctx.runOnClient(c -> { ObiMenu.set("menu", true); VersionTest.screen(c, null); });
        ctx.waitTicks(2);
    }

    /** All six pages through the dock, and the page is remembered. */
    private static void pages(ClientGameTestContext ctx) {
        show(ctx, ObiMenu.FUNCTIONS);
        String[] names = {"items", "sky", "designs", "outfit", "mods", "features"};
        int[] order = {ObiMenu.ITEMS, ObiMenu.SKY, ObiMenu.DESIGNS, ObiMenu.OUTFIT, ObiMenu.MODS, ObiMenu.FUNCTIONS};
        for (int i = 0; i < order.length; i++) {
            dock(ctx, order[i]);
            cursor(ctx, 5, 5);
            ctx.waitTicks(30);
            shot(ctx, "page-" + names[i]);
        }
        dock(ctx, ObiMenu.ITEMS);
        clickTile(ctx, "item" + ItemDesigns.SLOTS.get(0).id());
        check(ctx.computeOnClient(c -> ObiItems.open == ItemDesigns.SLOTS.get(0)), "the item is chosen");
        cursor(ctx, 5, 5);
        ctx.waitTicks(30);
        shot(ctx, "page-item");
        // outfit: put on, take off
        dock(ctx, ObiMenu.OUTFIT);
        ctx.runOnClient(c -> menu(c).page().tab(Wear.Slot.HAT.name()));
        press(ctx, code("keyboard.escape"));
        press(ctx, RSHIFT);
        check(ctx.computeOnClient(c -> menu(c).number() == ObiMenu.OUTFIT && menu(c).page().tab().equals("HAT")), "page and filter are remembered");
        // the Minecraft options open and lead back
        float[] o = ctx.computeOnClient(c -> new float[]{ObiMenu.left() + ObiMenu.W - ObiMenu.PAD - GlassUi.CLOSE - 14 - 210 - 14 - 25, ObiMenu.top() + 132});
        click(ctx, o[0], o[1]);
        check(ctx.computeOnClient(c -> VersionTest.open(c) instanceof OptionsScreen), "the Minecraft options");
        press(ctx, code("keyboard.escape"));
        check(open(ctx), "back from the options");
        ctx.runOnClient(c -> VersionTest.screen(c, null));
        ctx.waitTicks(2);
    }

    /** Filters, search and switches of the features. */
    private static void features(ClientGameTestContext ctx) {
        show(ctx, ObiMenu.FUNCTIONS);
        List<String> tabs = ctx.computeOnClient(c -> menu(c).page().tabs().stream().map(MenuPage.Tab::id).toList());
        check(tabs.equals(List.of("all", "look", "player", "fx", "hud")), "filters " + tabs);
        check(keys(ctx).size() == Features.ALL.size(), "all features are there");
        for (String t : tabs) {
            ctx.runOnClient(c -> { menu(c).page().tab(t); menu(c).fresh(); });
            List<String> k = keys(ctx);
            check(!k.isEmpty() && k.stream().allMatch(id -> Features.in(Features.of(id), t)), "filter " + t + " shows " + k);
        }
        ctx.runOnClient(c -> { menu(c).page().tab("all"); menu(c).fresh(); });
        ctx.getInput().typeChars(ctx.computeOnClient(c -> Ui.tr("fl", "wi")));
        check(!keys(ctx).isEmpty() && keys(ctx).size() < 4, "search finds " + keys(ctx));
        shot(ctx, "search");
        press(ctx, code("keyboard.escape"));
        check(open(ctx) && keys(ctx).size() == Features.ALL.size(), "Esc empties the search first");
        ctx.getInput().typeChars("zzz");
        check(keys(ctx).isEmpty(), "nothing is called zzz");
        shot(ctx, "search-nothing");
        for (int i = 0; i < 3; i++) press(ctx, code("keyboard.backspace"));
        check(keys(ctx).size() == Features.ALL.size(), "backspace empties the search");
        // held down in the settings: it empties the search and stops there, the next press leads back
        ctx.runOnClient(c -> { ObiMenu.testDetail(Features.GUARD); menu(c).panel().query("ab"); });
        ctx.waitTicks(3);
        ctx.runOnClient(c -> { for (int i = 0; i < 6; i++) VersionTest.open(c).keyPressed(event(code("keyboard.backspace"))); });
        check(ctx.computeOnClient(c -> menu(c).panel() != null && menu(c).panel().query().isEmpty()), "held backspace closes the settings");
        ctx.runOnClient(c -> VersionTest.open(c).keyReleased(event(code("keyboard.backspace"))));
        press(ctx, code("keyboard.backspace"));
        check(ctx.computeOnClient(c -> menu(c).panel() == null), "the next backspace leads back");
        // the switch works at once and is kept
        clickSwitch(ctx, "outline");
        check(ctx.computeOnClient(c -> !Visuals.current.outline && menu(c).panel() == null), "the switch turns the outline off, without opening it");
        ctx.runOnClient(c -> Features.forget());
        check(!ctx.computeOnClient(c -> Features.isOn("outline")), "the switch is kept in ingame.json");
        clickSwitch(ctx, "outline");
        check(ctx.computeOnClient(c -> Visuals.current.outline), "and on again");
        // scrolled down, into settings and back: still there
        cursor(ctx, 900, 500);
        ctx.getInput().scroll(-3);
        ctx.waitTicks(20);
        float was = ctx.computeOnClient(c -> menu(c).scroll());
        // what is not set up opens too and says where
        clickTile(ctx, "skin");
        check(ctx.computeOnClient(c -> menu(c).panel() != null && menu(c).panel().on() == null), "a feature that is not set up has no switch");
        shot(ctx, "not-set-up");
        press(ctx, code("keyboard.backspace"));
        check(ctx.computeOnClient(c -> menu(c).panel() == null && menu(c).number() == ObiMenu.FUNCTIONS && menu(c).scroll() == was), "back to the same place");
        for (String id : new String[]{"crosshair", "wings", "sky"}) {
            ctx.runOnClient(c -> ObiMenu.testDetail(id));
            cursor(ctx, 5, 5);
            ctx.waitTicks(10);
            shot(ctx, "settings-" + id);
        }
        ctx.runOnClient(c -> VersionTest.screen(c, null));
        ctx.waitTicks(2);
        check(view(ctx) == CameraType.FIRST_PERSON, "the camera is back after looking at features");
    }

    /** Armour and hand: at once in the game, and the camera is put back however the menu goes away. */
    private static void armour(ClientGameTestContext ctx, TestServerContext s) {
        for (CameraType was : new CameraType[]{CameraType.FIRST_PERSON, CameraType.THIRD_PERSON_BACK, CameraType.THIRD_PERSON_FRONT}) {
            ctx.runOnClient(c -> c.options.setCameraType(was));
            float[] turned = ctx.computeOnClient(c -> new float[]{c.player.getYRot(), c.player.getXRot()});
            show(ctx, ObiMenu.FUNCTIONS);
            clickTile(ctx, SelfView.ID);
            ctx.waitTicks(10);
            check(view(ctx) == CameraType.THIRD_PERSON_FRONT && ctx.computeOnClient(c -> LiveView.active()), "you see yourself");
            float[] sl = ctx.computeOnClient(c -> SelfSettings.slider(1));
            click(ctx, sl[0] + sl[2] / 2f, sl[1] + GlassUi.SLIDER_H - 24);
            float v = ctx.computeOnClient(c -> SelfView.armor[1]);
            check(Math.abs(v - 0.5f) < 0.06f, "the chestplate is at " + v);
            if (was == CameraType.FIRST_PERSON) {
                cursor(ctx, 5, 5);
                shot(ctx, "armour-live");
                // dragged beside the panel: the camera walks around, the player does not turn
                double[] a = ctx.computeOnClient(c -> { var p = VersionTest.camera(c).position(); return new double[]{p.x, p.z}; });
                cursor(ctx, 300, 500);
                ctx.getInput().holdMouse(code("mouse.left"));
                ctx.waitTick();
                cursor(ctx, 600, 520);
                ctx.getInput().releaseMouse(code("mouse.left"));
                ctx.waitTicks(2);
                double[] b = ctx.computeOnClient(c -> { var p = VersionTest.camera(c).position(); return new double[]{p.x, p.z}; });
                check(Math.hypot(a[0] - b[0], a[1] - b[1]) > 0.5, "the camera walks around you");
                shot(ctx, "armour-turned");
                float[] f = ctx.computeOnClient(c -> new float[]{SettingsPanel.left() + 170, ObiMenu.top() + 80 + 244});
                click(ctx, f[0], f[1]);
                ctx.waitTicks(8);
                check(view(ctx) == CameraType.FIRST_PERSON, "the hand is seen through your own eyes");
                shot(ctx, "hand-live");
                ctx.runOnClient(c -> ((SelfSettings) menu(c).panel()).hand(false));
                ctx.waitTicks(3);
                check(view(ctx) == CameraType.THIRD_PERSON_FRONT, "and the armour from outside again");
            }
            float[] now = ctx.computeOnClient(c -> new float[]{c.player.getYRot(), c.player.getXRot()});
            check(turned[0] == now[0] && turned[1] == now[1], "the player turned");
            if (was == CameraType.FIRST_PERSON) {
                // switched off: the sliders are locked
                ctx.runOnClient(c -> menu(c).panel().flip());
                click(ctx, sl[0] + sl[2] * 0.8f, sl[1] + GlassUi.SLIDER_H - 24);
                check(ctx.computeOnClient(c -> SelfView.armor[1]) == v, "a slider moves although the feature is off");
                cursor(ctx, 5, 5);
                shot(ctx, "armour-off");
                ctx.runOnClient(c -> menu(c).panel().flip());
            }
            // on the way out the camera is put back at once, but no figure may appear for it
            check(!ctx.computeOnClient(c -> {
                SettingsPanel p = menu(c).panel();
                boolean before = p.standsIn();
                menu(c).back();
                boolean after = p.standsIn() || !LiveView.figure();
                ObiMenu.testDetail(SelfView.ID);
                p = menu(c).panel();
                before |= p.standsIn();
                menu(c).onClose();
                return before || after || p.standsIn();
            }), "a figure flashes up while the settings go away");
            ctx.runOnClient(c -> ObiMenu.testDetail(SelfView.ID));
            ctx.waitTicks(3);
            press(ctx, was == CameraType.THIRD_PERSON_BACK ? code("keyboard.backspace") : code("keyboard.escape"));
            check(view(ctx) == was && !ctx.computeOnClient(c -> LiveView.active()), "the camera is back at " + was);
            ctx.runOnClient(c -> { SelfView.armor[1] = 1f; SelfView.load(); });
            check(Math.abs(ctx.computeOnClient(c -> SelfView.armor[1]) - v) < 0.001f, "the chestplate is kept in selfview.json");
            ctx.runOnClient(c -> { SelfView.reset(); VersionTest.screen(c, null); });
            ctx.waitTicks(2);
        }
        // no room: a figure instead of a camera in the wall
        ctx.runOnClient(c -> c.options.setCameraType(CameraType.FIRST_PERSON));
        s.runCommand("execute at @p run fill ~-1 ~-1 ~-1 ~1 ~2 ~1 minecraft:stone");
        s.runCommand("execute at @p run fill ~ ~ ~ ~ ~1 ~ minecraft:air");
        ctx.waitTicks(10);
        ctx.runOnClient(c -> ObiMenu.testDetail(SelfView.ID));
        ctx.waitTicks(10);
        check(view(ctx) == CameraType.FIRST_PERSON && ctx.computeOnClient(c -> LiveView.figure()), "between walls a figure stands in");
        shot(ctx, "armour-tight");
        ctx.runOnClient(c -> VersionTest.screen(c, null));
        s.runCommand("execute at @p run fill ~-1 ~ ~-1 ~1 ~2 ~1 minecraft:air");
        ctx.waitTicks(5);
        // death takes the menu away: the camera is the player's again
        ctx.runOnClient(c -> ObiMenu.testDetail(SelfView.ID));
        ctx.waitTicks(10);
        check(view(ctx) == CameraType.THIRD_PERSON_FRONT, "outside again");
        s.runCommand("gamerule keep_inventory true");
        s.runCommand("kill @p");
        ctx.waitTicks(10);
        check(ctx.computeOnClient(c -> VersionTest.open(c) instanceof DeathScreen), "dead");
        check(view(ctx) == CameraType.FIRST_PERSON && !ctx.computeOnClient(c -> LiveView.active()), "the camera is back after dying");
        ctx.runOnClient(c -> { c.player.respawn(); VersionTest.screen(c, null); });
        ctx.waitTicks(20);
        stage(s);
        ctx.waitTicks(40);
    }

    static void bind(ClientGameTestContext ctx, InputConstants.Key key) {
        ctx.runOnClient(c -> {
            Keys.MENU.setKey(key);
            KeyMapping.resetMapping();
        });
        ctx.waitTick();
    }

    /** The key in Minecraft's own settings: another key, a mouse button, none; and it is kept. */
    private static void key(ClientGameTestContext ctx) {
        check(ctx.computeOnClient(c -> java.util.Arrays.stream(c.options.keyMappings).filter(k -> k == Keys.MENU).count()) == 1, "the key is in the list once");
        ctx.runOnClient(c -> VersionTest.screen(c, new KeyBindsScreen(null, c.options)));
        ctx.waitTicks(3);
        ctx.runOnClient(c -> {
            var list = VersionTest.open(c).children().stream().filter(e -> e instanceof KeyBindsList).map(e -> (KeyBindsList) e).findFirst().orElseThrow();
            list.setScrollAmount(list.maxScrollAmount());
        });
        shot(ctx, "keybinds");
        ctx.runOnClient(c -> VersionTest.screen(c, null));
        // K: written to options.txt, read again as after a restart
        bind(ctx, InputConstants.getKey("key.keyboard.k"));
        ctx.runOnClient(c -> c.options.save());
        bind(ctx, Keys.MENU.getDefaultKey());
        ctx.runOnClient(c -> c.options.load());
        check(ctx.computeOnClient(c -> Keys.MENU.saveString()).equals("key.keyboard.k"), "options.txt kept the key");
        check(ctx.computeOnClient(c -> java.util.Arrays.stream(c.options.keyMappings).filter(k -> k == Keys.MENU).count()) == 1, "still in the list once");
        press(ctx, RSHIFT);
        check(!open(ctx), "the old key does nothing");
        press(ctx, code("keyboard.k"));
        check(open(ctx), "K opens the menu");
        ctx.runOnClient(c -> { menu(c).show(ObiMenu.FUNCTIONS); });
        ctx.getInput().typeChars("s");
        press(ctx, code("keyboard.k"));
        check(open(ctx), "K belongs to the search while you type");
        press(ctx, code("keyboard.escape"));
        press(ctx, code("keyboard.k"));
        check(!open(ctx), "K closes the menu");
        bind(ctx, InputConstants.getKey("key.mouse.5"));
        ctx.getInput().pressMouse(code("mouse.5"));
        ctx.waitTicks(8);
        check(open(ctx), "a mouse button opens the menu");
        ctx.getInput().pressMouse(code("mouse.5"));
        ctx.waitTicks(8);
        check(!open(ctx), "and closes it");
        bind(ctx, InputConstants.UNKNOWN);
        press(ctx, RSHIFT);
        press(ctx, code("keyboard.k"));
        check(!open(ctx), "no key, no menu");
        show(ctx, ObiMenu.FUNCTIONS);
        press(ctx, code("keyboard.escape"));
        check(!open(ctx), "Esc works without a key");
        bind(ctx, Keys.MENU.getDefaultKey());
        ctx.runOnClient(c -> c.options.save());
    }

    /** Other windows and GUI sizes. */
    private static void sizes(ClientGameTestContext ctx) {
        int gui = ctx.computeOnClient(c -> c.options.guiScale().get());
        for (int[] wh : new int[][]{{1280, 720, 0}, {2560, 1080, 0}, {1920, 1080, 2}, {1920, 1080, 4}}) {
            ctx.runOnClient(c -> { c.options.guiScale().set(wh[2]); });
            size(ctx, wh[0], wh[1]);
            ctx.runOnClient(Minecraft::resizeGui);
            String n = wh[0] + "x" + wh[1] + (wh[2] > 0 ? "-gui" + wh[2] : "");
            show(ctx, ObiMenu.FUNCTIONS);
            cursor(ctx, 5, 5);
            shot(ctx, "size-features-" + n);
            clickTile(ctx, SelfView.ID);
            check(ctx.computeOnClient(c -> menu(c).panel() instanceof SelfSettings), "the tile is where it is drawn in " + n);
            cursor(ctx, 5, 5);
            shot(ctx, "size-armour-" + n);
            ctx.runOnClient(c -> ObiMenu.testPage(ObiMenu.OUTFIT));
            shot(ctx, "size-outfit-" + n);
            ctx.runOnClient(c -> VersionTest.screen(c, null));
        }
        ctx.runOnClient(c -> c.options.guiScale().set(gui));
        size(ctx, 1920, 1080);
        ctx.runOnClient(Minecraft::resizeGui);
        // without the shaders everything is still there
        System.setProperty("obi.glass", "nocopy");
        show(ctx, ObiMenu.FUNCTIONS);
        shot(ctx, "without-glass");
        System.clearProperty("obi.glass");
        ctx.runOnClient(c -> { VersionTest.screen(c, null); c.reloadResourcePacks(); });
        ctx.waitFor(c -> !VersionTest.loading(c), 1200);
        ctx.waitTicks(10);
    }

    static void language(ClientGameTestContext ctx, String code) {
        ctx.runOnClient(c -> {
            c.getLanguageManager().setSelected(code);
            c.options.languageCode = code;
            c.reloadResourcePacks();
        });
        ctx.waitFor(c -> !VersionTest.loading(c), 1200);
        ctx.waitTicks(10);
    }

    /** The German texts, which are longer. */
    private static void german(ClientGameTestContext ctx) {
        String was = ctx.computeOnClient(c -> c.getLanguageManager().getSelected());
        language(ctx, "de_de");
        check(net.minecraft.client.resources.language.I18n.get("key.obi.menu").equals("OBI-Menü öffnen"), "the German name of the key");
        for (int p : new int[]{ObiMenu.FUNCTIONS, ObiMenu.ITEMS, ObiMenu.OUTFIT, ObiMenu.DESIGNS, ObiMenu.MODS}) {
            show(ctx, p);
            cursor(ctx, 5, 5);
            shot(ctx, "de-page-" + p);
        }
        clickTile(ctx, ctx.computeOnClient(c -> ((CardPage) menu(c).page()).keys().get(0)));
        cursor(ctx, 5, 5);
        shot(ctx, "de-mod");
        for (String id : new String[]{SelfView.ID, "back", ObiPeers.ID, "menu", "sky", "outline"}) {
            ctx.runOnClient(c -> ObiMenu.testDetail(id));
            shot(ctx, "de-settings-" + id);
        }
        ctx.runOnClient(c -> { ObiMenu.testDetail(SelfView.ID); ((SelfSettings) menu(c).panel()).hand(true); });
        shot(ctx, "de-hand");
        ctx.runOnClient(c -> { ((SelfSettings) menu(c).panel()).hand(false); VersionTest.screen(c, new KeyBindsScreen(null, c.options)); });
        ctx.waitTicks(3);
        ctx.runOnClient(c -> {
            var list = VersionTest.open(c).children().stream().filter(e -> e instanceof KeyBindsList).map(e -> (KeyBindsList) e).findFirst().orElseThrow();
            list.setScrollAmount(list.maxScrollAmount());
        });
        shot(ctx, "de-keybinds");
        ctx.runOnClient(c -> VersionTest.screen(c, null));
        language(ctx, was);
    }

    /** The world goes away while the settings are open (checked after it is closed). */
    private static void left(ClientGameTestContext ctx, TestServerContext s) {
        ctx.runOnClient(c -> { c.options.setCameraType(CameraType.THIRD_PERSON_BACK); ObiMenu.testDetail(SelfView.ID); });
        ctx.waitTicks(10);
        check(view(ctx) == CameraType.THIRD_PERSON_FRONT, "from the front before leaving");
    }

    // ------------------------------------------------------------------ FPS

    private static void bench(ClientGameTestContext ctx) {
        ctx.runOnClient(VersionTest::unlimited);
        StringBuilder out = new StringBuilder();
        String[] names = {"no menu", "features", "outfit", "designs", "armour live"};
        List<List<Double>> all = new ArrayList<>();
        for (String n : names) all.add(new ArrayList<>());
        for (int r = 0; r < 3; r++) for (int i = 0; i < names.length; i++) {
            int k = i;
            ctx.runOnClient(c -> {
                if (k == 0) VersionTest.screen(c, null);
                else if (k == 4) ObiMenu.testDetail(SelfView.ID);
                else ObiMenu.testPage(new int[]{0, ObiMenu.FUNCTIONS, ObiMenu.OUTFIT, ObiMenu.DESIGNS}[k]);
            });
            ctx.waitTicks(40);
            int drawn = Still.drawn;
            double sum = 0;
            for (int n = 0; n < 4; n++) {
                ctx.waitTicks(20);
                sum += ctx.computeOnClient(Minecraft::getFps);
            }
            if (k > 0) check(Still.drawn == drawn, names[k] + ": pictures are drawn again while nothing changes (" + (Still.drawn - drawn) + ")");
            all.get(i).add(sum / 4);
        }
        for (int i = 0; i < names.length; i++) {
            List<Double> l = all.get(i);
            l.sort(Double::compare);
            double fps = l.get(l.size() / 2);
            out.append(String.format(Locale.ROOT, "%-14s %6.0f fps  %6.3f ms  all=%s%n", names[i], fps, 1000 / fps, l.stream().map(Math::round).toList()));
        }
        ctx.runOnClient(c -> { VersionTest.screen(c, null); c.options.setCameraType(CameraType.THIRD_PERSON_BACK); });
        System.out.println("[OBI-BENCH]\n" + out);
        try {
            Files.writeString(FabricLoader.getInstance().getGameDir().resolve("obi-menu-bench.txt"), out.toString());
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
    }

    /** A second switched-off mod, without a picture. */
    static void plainModFile() {
        var f = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("mods").resolve("obi-test-plain.jar.disabled");
        try {
            java.nio.file.Files.createDirectories(f.getParent());
            try (var z = new java.util.zip.ZipOutputStream(java.nio.file.Files.newOutputStream(f))) {
                z.putNextEntry(new java.util.zip.ZipEntry("fabric.mod.json"));
                z.write("{\"schemaVersion\":1,\"id\":\"obi-test-plain\",\"name\":\"Testmod ohne Bild\",\"version\":\"1.0\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
    }

    /** A switched-off mod with a picture in the mods folder. */
    static void modFile() {
        var f = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("mods").resolve("obi-test.jar.disabled");
        try {
            java.nio.file.Files.createDirectories(f.getParent());
            try (var z = new java.util.zip.ZipOutputStream(java.nio.file.Files.newOutputStream(f)); var in = MenuTest.class.getResourceAsStream("/assets/obi/textures/gui/icon/crown.png")) {
                z.putNextEntry(new java.util.zip.ZipEntry("fabric.mod.json"));
                z.write("{\"schemaVersion\":1,\"id\":\"obi-test\",\"name\":\"Testmod\",\"version\":\"1.0\",\"description\":\"Nur für den Test des Menüs.\",\"authors\":[\"OBI\",\"Zweite Autorin\",\"Dritter mit langem Namen\"],\"icon\":\"icon.png\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
                z.putNextEntry(new java.util.zip.ZipEntry("icon.png"));
                z.write(in.readAllBytes());
            }
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
    }
}
