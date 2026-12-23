package de.onyx.cosmetics;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;

import net.minecraft.item.Items;
import org.lwjgl.glfw.GLFW;

/**
 * Dev-only check of the glass menu in the versions before 1.21.11 (ONYX_ONLY=glassmenu): the key opens and closes it, all six
 * pages, the camera comes back. ONYX_FULL=1 also: switches are kept, armour, item size, zoom and item guard work, another sky
 * leaves the files of the launcher alone, a double click buys nothing and trying on ends with the page.
 * The short form of MenuTest, MenuCardsTest and MenuPagesTest of 1.21.11, with calls that LegacyTest knows as well.
 */
public class GlassMenuTest implements FabricClientGameTest {
    private static final String ONE = "{\"version\":2,\"zenith\":\"050a1f\",\"mid\":\"0d1b45\",\"horizon\":\"1e3a6e\",\"fog\":\"142847\",\"dark\":true,\"aurora\":0.8,\"stars\":0.9,\"moon\":true,\"sun\":false}";
    private static final String SWORD = "minecraft:diamond_sword";

    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"glassmenu".equals(System.getenv("ONYX_ONLY"))) return;
        library();
        ctx.runOnClient(c -> {
            c.options.getMaxFps().setValue(60);
            c.getLanguageManager().setLanguage("de_de");
            c.options.language = "de_de";
            c.reloadResources();
            SkyStore.start();
            Visuals.raw = com.google.gson.JsonParser.parseString("{\"version\":1,\"crosshair\":{\"style\":\"circle\",\"smooth\":true},\"outline\":{\"on\":true},\"wings\":{\"on\":true},\"cape\":{\"on\":true},\"jump\":{\"on\":true},\"steps\":{\"on\":true},\"menu\":{\"on\":true}}").getAsJsonObject();
            Visuals.current = Visuals.withSwitches();
            for (Features.Feature f : Features.ALL) if (Features.off().contains(f.id())) Features.set(f.id(), true);
            SelfView.reset();
            ItemScale.reset();
            Zoom.reset();
            ItemGuard.reset();
        });
        ctx.waitTicks(3);
        ctx.waitFor(c -> c.getOverlay() == null, 2400);
        size(ctx);
        ctx.runOnClient(c -> c.setScreen(ObiMenu.page(c.currentScreen, ObiMenu.FUNCTIONS)));
        shot(ctx, 40, "lobby-functions");
        press(ctx, GLFW.GLFW_KEY_ESCAPE);
        check(!open(ctx), "Esc closes the menu without a world");
        try (var world = ctx.worldBuilder().create()) {
            var s = world.getServer();
            for (String k : new String[]{"time set 4000", "gamerule sendCommandFeedback false", "gamemode creative @a", "fill -9 119 -9 9 119 9 minecraft:grass_block", "fill 4 120 4 7 124 7 minecraft:snow_block", "fill -7 120 4 -5 122 7 minecraft:oak_leaves", "tp @p 0.5 120 0.5 0 8",
                "item replace entity @p armor.head with minecraft:diamond_helmet", "item replace entity @p armor.chest with minecraft:diamond_chestplate", "item replace entity @p armor.legs with minecraft:diamond_leggings",
                "item replace entity @p armor.feet with minecraft:diamond_boots", "item replace entity @p hotbar.0 with minecraft:diamond_sword[minecraft:damage=300]", "item replace entity @p hotbar.1 with minecraft:torch 32",
                "item replace entity @p hotbar.2 with minecraft:elytra"}) s.runCommand(k);
            ctx.waitTicks(100);
            ways(ctx);
            pages(ctx);
            camera(ctx);
            if ("1".equals(System.getenv("ONYX_FULL"))) {
                switches(ctx);
                scale(ctx, s::runCommand);
                zoom(ctx);
                guard(ctx);
                sky(ctx, s::runCommand);
                buying(ctx);
            }
            ctx.runOnClient(c -> { c.setScreen(null); c.options.setPerspective(Perspective.THIRD_PERSON_BACK); ObiMenu.testDetail(SelfView.ID); });
            ctx.waitTicks(10);
        }
        check(ctx.computeOnClient(c -> !LiveView.active() && c.options.getPerspective() == Perspective.THIRD_PERSON_BACK), "the camera was left behind with the world");
        ctx.runOnClient(c -> { c.options.setPerspective(Perspective.FIRST_PERSON); SelfView.reset(); });
        System.out.println("[OBI-TEST] glassmenu ok");
    }

    // ------------------------------------------------------------------ helpers

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("glassmenu: " + what);
    }

    private static void size(ClientGameTestContext ctx) {
        ctx.getInput().resizeWindow(1920, 1080);
        String pos = System.getenv("ONYX_WINPOS");
        if (pos != null && pos.contains(",")) ctx.runOnClient(c -> GLFW.glfwSetWindowPos(c.getWindow().getHandle(), Integer.parseInt(pos.split(",")[0].trim()), Integer.parseInt(pos.split(",")[1].trim())));
        ctx.waitTicks(3);
        ctx.runOnClient(MinecraftClient::onResolutionChanged);
        ctx.waitTicks(3);
    }

    private static void shot(ClientGameTestContext ctx, int ticks, String name) {
        ctx.waitTicks(ticks);
        ctx.takeScreenshot("glass-" + name);
        System.out.println("[OBI-TEST] " + name);
    }

    private static boolean open(ClientGameTestContext ctx) {
        return ctx.computeOnClient(c -> c.currentScreen instanceof ObiMenu);
    }

    private static ObiMenu menu(MinecraftClient c) {
        return (ObiMenu) c.currentScreen;
    }

    private static void press(ClientGameTestContext ctx, int key) {
        ctx.getInput().holdKey(key);
        ctx.waitTicks(2);
        ctx.getInput().releaseKey(key);
        ctx.waitTicks(8);
    }

    private static void cursor(ClientGameTestContext ctx, float x, float y) {
        double k = ctx.computeOnClient(c -> (double) Kit.U * c.getWindow().getScaleFactor());
        ctx.getInput().setCursorPos(x * k, y * k);
        ctx.waitTicks(2);
    }

    private static void click(ClientGameTestContext ctx, float x, float y) {
        cursor(ctx, x, y);
        ctx.getInput().pressMouse(0);
        ctx.waitTicks(3);
    }

    private static float[] tile(ClientGameTestContext ctx, String key) {
        float[] at = ctx.computeOnClient(c -> ((CardPage) menu(c).page()).at(key));
        check(at != null, "no tile " + key);
        return at;
    }

    private static void show(ClientGameTestContext ctx, int page) {
        ctx.runOnClient(c -> ObiMenu.testPage(page));
        ctx.waitTicks(10);
    }

    private static void slide(ClientGameTestContext ctx, float[] s, float v) {
        click(ctx, s[0] + 24 + 23 + (s[2] - 48 - 46) * v, s[1] + 57);
    }

    private static Perspective view(ClientGameTestContext ctx) {
        return ctx.computeOnClient(c -> c.options.getPerspective());
    }

    private static Path sky() {
        return OnyxCosmetics.skyFile();
    }

    private static void library() {
        try {
            Files.createDirectories(sky().resolveSibling("library"));
            Files.writeString(sky().resolveSibling("library").resolve("skies.json"), "[{\"id\":\"a1\",\"name\":\"Winternacht\",\"sky\":" + ONE + "}]");
            Files.writeString(sky(), ONE);
            Files.deleteIfExists(sky().resolveSibling("sky-ingame.json"));
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
    }

    private static String hash() {
        try {
            var d = MessageDigest.getInstance("SHA-256");
            d.update(Files.readAllBytes(sky()));
            d.update(Files.readAllBytes(sky().resolveSibling("library").resolve("skies.json")));
            return HexFormat.of().formatHex(d.digest());
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    // ------------------------------------------------------------------ checks

    private static void ways(ClientGameTestContext ctx) {
        int key = GLFW.GLFW_KEY_RIGHT_SHIFT;
        check(ctx.computeOnClient(c -> Arrays.stream(c.options.allKeys).filter(k -> k == Keys.MENU || k == Keys.ZOOM).count()) == 2, "the keys are in Minecraft's list once");
        check(net.minecraft.client.resource.language.I18n.translate("key.obi.menu").equals("OBI-Menü öffnen"), "the name of the key");
        check(ctx.computeOnClient(c -> {
            // Minecraft's own key on the same key: both have to work
            var sneak = c.options.sneakKey;
            var code = net.minecraft.client.util.InputUtil.Type.KEYSYM.createFromCode(key);
            sneak.setBoundKey(code);
            net.minecraft.client.option.KeyBinding.updateKeysByCode();
            net.minecraft.client.option.KeyBinding.setKeyPressed(code, true);
            net.minecraft.client.option.KeyBinding.onKeyPressed(code);
            boolean both = sneak.isPressed() && Keys.MENU.isPressed() && sneak.wasPressed() && Keys.MENU.wasPressed();
            net.minecraft.client.option.KeyBinding.setKeyPressed(code, false);
            sneak.setBoundKey(sneak.getDefaultKey());
            net.minecraft.client.option.KeyBinding.updateKeysByCode();
            return both;
        }), "sneaking and the OBI menu on the same key");
        press(ctx, key);
        check(open(ctx), "the key opens the menu");
        System.out.println("[OBI-TEST] glass level " + ctx.computeOnClient(c -> LiquidGlass.level()) + " (0 rectangles, 1 gradient, 2 glass)");
        press(ctx, key);
        check(!open(ctx), "the key closes the menu");
        press(ctx, key);
        press(ctx, GLFW.GLFW_KEY_BACKSPACE);
        check(open(ctx), "backspace closes the menu");
        press(ctx, GLFW.GLFW_KEY_ESCAPE);
        check(!open(ctx), "Esc closes the menu");
        press(ctx, key);
        float[] x = ctx.computeOnClient(c -> new float[]{ObiMenu.left() + ObiMenu.W - ObiMenu.PAD - 26, ObiMenu.top() + 132});
        click(ctx, x[0], x[1]);
        ctx.waitTicks(8);
        check(!open(ctx), "X closes the menu");
    }

    private static void pages(ClientGameTestContext ctx) {
        show(ctx, ObiMenu.FUNCTIONS);
        String[] names = {"items", "sky", "designs", "outfit", "mods", "functions"};
        int[] order = {ObiMenu.ITEMS, ObiMenu.SKY, ObiMenu.DESIGNS, ObiMenu.OUTFIT, ObiMenu.MODS, ObiMenu.FUNCTIONS};
        for (int i = 0; i < order.length; i++) {
            int page = order[i];
            float[] at = ctx.computeOnClient(c -> MenuDock.middle(page));
            click(ctx, at[0], at[1]);
            ctx.waitTicks(8);
            check(ctx.computeOnClient(c -> menu(c).number()) == page, "the dock did not open " + names[i]);
            cursor(ctx, 5, 5);
            if (page == ObiMenu.SKY) ctx.waitFor(c -> SkyPictures.ready(), 600);
            shot(ctx, 40, "page-" + names[i]);
        }
        ctx.runOnClient(c -> ObiMenu.testItem("sword"));
        cursor(ctx, 5, 5);
        shot(ctx, 40, "page-item");
        ctx.runOnClient(c -> { ObiMenu.testPage(ObiMenu.OUTFIT); ((OutfitPage) menu(c).page()).place(de.onyx.cosmetics.wear.Wear.Slot.WINGS); });
        shot(ctx, 60, "page-wings");
        ctx.runOnClient(c -> c.setScreen(null));
        ctx.waitTicks(3);
        check(view(ctx) == Perspective.FIRST_PERSON, "the camera is back after the pages");
    }

    /** Armour with the camera beside it, and back again. */
    private static void camera(ClientGameTestContext ctx) {
        show(ctx, ObiMenu.FUNCTIONS);
        float[] at = tile(ctx, SelfView.ID);
        click(ctx, at[0] + at[2] / 2f, at[1] + 100);
        ctx.waitTicks(10);
        check(view(ctx) == Perspective.THIRD_PERSON_FRONT && ctx.computeOnClient(c -> LiveView.active()), "you see yourself");
        float[] sl = ctx.computeOnClient(c -> SelfSettings.slider(1));
        click(ctx, sl[0] + sl[2] / 2f, sl[1] + GlassUi.SLIDER_H - 24);
        float v = ctx.computeOnClient(c -> SelfView.armor[1]);
        check(Math.abs(v - 0.5f) < 0.06f, "the chestplate is at " + v);
        ctx.runOnClient(c -> SelfView.armor[0] = 0f);
        cursor(ctx, 5, 5);
        shot(ctx, 30, "armour");
        ctx.runOnClient(c -> { SelfView.reset(); ((SelfSettings) menu(c).panel()).hand(true); });
        ctx.waitTicks(6);
        check(view(ctx) == Perspective.FIRST_PERSON, "the hand is seen through your own eyes");
        shot(ctx, 20, "hand");
        ctx.runOnClient(c -> ((SelfSettings) menu(c).panel()).hand(false));
        press(ctx, GLFW.GLFW_KEY_BACKSPACE);
        check(ctx.computeOnClient(c -> menu(c).panel() == null), "backspace leads back from the settings");
        press(ctx, GLFW.GLFW_KEY_ESCAPE);
        check(!open(ctx) && view(ctx) == Perspective.FIRST_PERSON && !ctx.computeOnClient(c -> LiveView.active()), "the camera is back");
    }

    private static void switches(ClientGameTestContext ctx) {
        show(ctx, ObiMenu.FUNCTIONS);
        for (int i = 0; i < 2; i++) {
            float[] at = tile(ctx, "outline");
            click(ctx, at[0] + at[2] - 37, at[1] + 26);
            boolean on = i == 1;
            ctx.runOnClient(c -> Features.forget());
            check(ctx.computeOnClient(c -> Visuals.current.outline == on && Features.isOn("outline") == on && menu(c).panel() == null), "the switch " + on + " is not kept");
        }
        ctx.getInput().typeChars("fl");
        ctx.waitTicks(3);
        int n = ctx.computeOnClient(c -> ((CardPage) menu(c).page()).keys().size());
        check(n > 0 && n < 4, "the search finds " + n);
        press(ctx, GLFW.GLFW_KEY_ESCAPE);
        // armour and elytra seen from outside
        ctx.runOnClient(c -> { c.setScreen(null); Features.set(SelfView.ID, true); SelfView.armor[0] = SelfView.armor[1] = 0f; SelfView.save(); Arrays.fill(SelfView.armor, 1f); SelfView.load(); c.options.setPerspective(Perspective.THIRD_PERSON_FRONT); });
        check(ctx.computeOnClient(c -> SelfView.armor[0] == 0f && SelfView.armor[1] == 0f && SelfView.armor[2] == 1f), "the armour is not kept");
        shot(ctx, 20, "armour-hidden");
        ctx.runOnClient(c -> { SelfView.reset(); c.options.setPerspective(Perspective.FIRST_PERSON); });
    }

    private static void scale(ClientGameTestContext ctx, java.util.function.Consumer<String> run) {
        run.accept("summon item 0.5 120 3.5 {PickupDelay:32767,Age:-32768,Item:{id:\"minecraft:diamond_axe\",count:1}}");
        show(ctx, ObiMenu.FUNCTIONS);
        float[] at = tile(ctx, ItemScale.ID);
        click(ctx, at[0] + at[2] - 37, at[1] + 26);
        check(ctx.computeOnClient(c -> ItemScale.on && ItemScale.hand.on && ItemScale.ground.on && ItemScale.inventory.on), "switching item size on switches on nothing");
        ctx.runOnClient(c -> c.setScreen(null));
        shot(ctx, 20, "size-100");
        ctx.runOnClient(c -> ObiMenu.testDetail(ItemScale.ID));
        ctx.waitTicks(10);
        float[] v = {1f, 1f, 0.7143f}; // 200, 200, 150 %
        for (int i = 0; i < 3; i++) {
            int k = i;
            slide(ctx, ctx.computeOnClient(c -> ScaleSettings.slider(k)), v[i]);
        }
        ctx.runOnClient(c -> ItemScale.load());
        float[] f = ctx.computeOnClient(c -> new float[]{ItemScale.hand.factor(), ItemScale.ground.factor(), ItemScale.inventory.factor()});
        check(f[0] == 2f && f[1] == 2f && f[2] == 1.5f, "sizes after reading the file: " + Arrays.toString(f));
        cursor(ctx, 5, 5);
        shot(ctx, 20, "size-settings");
        ctx.runOnClient(c -> c.setScreen(null));
        shot(ctx, 20, "size-200");
        ctx.runOnClient(c -> c.setScreen(new net.minecraft.client.gui.screen.ingame.InventoryScreen(c.player)));
        shot(ctx, 20, "size-inventory");
        ctx.runOnClient(c -> { c.player.closeHandledScreen(); c.options.setPerspective(Perspective.THIRD_PERSON_BACK); });
        shot(ctx, 20, "size-third");
        ctx.runOnClient(c -> { ItemScale.reset(); c.options.setPerspective(Perspective.FIRST_PERSON); });
        run.accept("kill @e[type=item]");
    }

    private static void zoom(ClientGameTestContext ctx) {
        ctx.runOnClient(c -> c.onWindowFocusChanged(true));
        ctx.getInput().holdKey(GLFW.GLFW_KEY_C);
        ctx.waitTicks(20);
        float is = ctx.computeOnClient(c -> Zoom.now());
        shot(ctx, 2, "zoom");
        ctx.getInput().releaseKey(GLFW.GLFW_KEY_C);
        ctx.waitTicks(20);
        check(is > 1.5f && ctx.computeOnClient(c -> Zoom.now()) == 1f, "zoom " + is + ", after it " + ctx.computeOnClient(c -> Zoom.now()));
        ctx.runOnClient(c -> ObiMenu.testDetail(Zoom.ID));
        cursor(ctx, 5, 5);
        shot(ctx, 20, "zoom-settings");
        ctx.runOnClient(c -> { Zoom.strength(6f); Zoom.save(); Zoom.load(); });
        check(ctx.computeOnClient(c -> Zoom.strength() == 6f), "the strength is not kept");
        ctx.runOnClient(c -> { Zoom.reset(); c.setScreen(null); });
        ctx.waitTicks(3);
    }

    private static void guard(ClientGameTestContext ctx) {
        ctx.runOnClient(c -> ObiMenu.testDetail(Features.GUARD));
        ctx.waitTicks(10);
        float[] sw = ctx.computeOnClient(c -> new float[]{SettingsPanel.left() + SettingsPanel.IN - 40, ObiMenu.top() + 80 + 34 + 25});
        click(ctx, sw[0], sw[1]);
        check(ctx.computeOnClient(c -> Features.isOn(Features.GUARD)), "the switch of the item guard");
        ctx.getInput().typeChars("diamantschw");
        ctx.waitTicks(3);
        float[] at = ctx.computeOnClient(c -> ((GuardSettings) menu(c).panel()).at(SWORD));
        check(at != null, "the search does not find the sword");
        ctx.waitTicks(3);
        click(ctx, at[0], at[1]);
        check(ctx.computeOnClient(c -> { ItemGuard.load(); return ItemGuard.has(SWORD); }), "the sword is not protected");
        press(ctx, GLFW.GLFW_KEY_ESCAPE);
        cursor(ctx, 5, 5);
        shot(ctx, 20, "guard");
        ctx.runOnClient(c -> c.setScreen(null));
        ctx.waitTicks(5);
        ctx.getInput().pressKey(o -> o.dropKey);
        ctx.waitTicks(10);
        check(ctx.computeOnClient(c -> c.player.getMainHandStack().isOf(Items.DIAMOND_SWORD)), "the protected sword was dropped");
        shot(ctx, 0, "guard-hint");
        // with the mouse out of the inventory
        ctx.runOnClient(c -> {
            var h = c.player.playerScreenHandler;
            c.interactionManager.clickSlot(h.syncId, 36, 1, net.minecraft.screen.slot.SlotActionType.THROW, c.player);
        });
        ctx.waitTicks(5);
        check(ctx.computeOnClient(c -> c.player.getMainHandStack().isOf(Items.DIAMOND_SWORD)), "the protected sword was thrown out of a window");
        ctx.getInput().pressKey(o -> o.hotbarKeys[1]);
        ctx.waitTicks(3);
        ctx.getInput().pressKey(o -> o.dropKey);
        ctx.waitTicks(10);
        check(ctx.computeOnClient(c -> c.player.getMainHandStack().getCount()) == 31, "the torch was not dropped");
        ctx.getInput().pressKey(o -> o.hotbarKeys[0]);
        ctx.runOnClient(c -> ItemGuard.reset());
        ctx.waitTicks(3);
    }

    private static void sky(ClientGameTestContext ctx, java.util.function.Consumer<String> run) {
        run.accept("time set 18000");
        String was = hash();
        show(ctx, ObiMenu.SKY);
        for (String what : new String[]{"stars", "planets", "col1", "dot3", "preset:galaxy"}) {
            float[] at = ctx.computeOnClient(c -> ((SkyPage) menu(c).page()).at(what));
            ctx.waitTicks(2);
            click(ctx, at[0], at[1]);
            if (what.equals("dot3")) check(ctx.computeOnClient(c -> SkyConfig.current.mid()) == 0xEC4899, "the colour of the sky");
        }
        check(ctx.computeOnClient(c -> SkyStore.picked().equals("preset:galaxy") && SkyConfig.current.milkyway()), "the other sky");
        cursor(ctx, 5, 5);
        ctx.waitFor(c -> SkyPictures.ready(), 600);
        shot(ctx, 30, "sky-galaxy");
        ctx.runOnClient(c -> { Features.forget(); SkyStore.start(); });
        check(ctx.computeOnClient(c -> SkyStore.picked()).equals("preset:galaxy"), "the sky is not kept");
        check(hash().equals(was), "sky.json or skies.json was changed");
        System.out.println("[OBI-TEST] sky.json and skies.json unchanged " + was);
        ctx.runOnClient(c -> { SkyStore.pick("sky:a1"); c.setScreen(null); });
        run.accept("time set 4000");
        check(view(ctx) == Perspective.FIRST_PERSON && !ctx.computeOnClient(c -> LiveView.active()), "the camera after the sky");
    }

    /** Nothing is bought here: no request leaves. */
    private static void buying(ClientGameTestContext ctx) {
        var dear = ctx.computeOnClient(c -> de.onyx.cosmetics.wear.Wardrobe.of(de.onyx.cosmetics.wear.Wear.Slot.WINGS).stream().filter(w -> !ObiShop.may(w)).findFirst().orElseThrow());
        for (int way = 0; way < 2; way++) {
            int k = way;
            // in the list of a place: on the page with all places nothing stays tried on
            ctx.runOnClient(c -> { ObiMenu.testPage(ObiMenu.OUTFIT); ((OutfitPage) menu(c).page()).place(dear.slot); Outfit.wear(dear.slot, dear); });
            ctx.waitTicks(10);
            check(ctx.computeOnClient(c -> Outfit.trying) == dear, "trying on");
            if (k == 0) {
                shot(ctx, 40, "trying");
                check(ctx.computeOnClient(c -> Outfit.trying) == dear, "still trying on before closing");
            }
            ctx.runOnClient(c -> { if (k == 0) c.setScreen(null); else menu(c).show(ObiMenu.MODS); });
            check(ctx.computeOnClient(c -> Outfit.trying) == null, "still tried on: " + k);
        }
        ctx.runOnClient(c -> {
            ObiShop.known = true;
            ObiShop.tokens = 1_000_000;
            ObiShop.calm();
            ObiShop.press(dear, () -> {});
            ObiShop.press(dear, () -> {});
            check(!ObiShop.busy && ObiShop.verb(dear).equals("Ja, kaufen"), "a double click buys");
            ObiShop.calm();
            ObiShop.known = false;
            ObiShop.tokens = 0;
            c.setScreen(null);
        });
    }
}
