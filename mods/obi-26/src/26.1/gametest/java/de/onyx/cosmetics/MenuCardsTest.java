package de.onyx.cosmetics;

import static de.onyx.cosmetics.MenuTest.*;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;

/**
 * Dev-only check (run with ONYX_ONLY=obicards) of the settings for armour, item size, zoom and item guard in the OBI menu:
 * everything is clicked like a player does, has to work at once and has to be there after reading the files again. German, 1920 x 1080.
 */
public class MenuCardsTest implements FabricClientGameTest {
    private static final int V = code("keyboard.v"), C = code("keyboard.c");
    private static final String SWORD = "minecraft:diamond_sword";

    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"obicards".equals(System.getenv("ONYX_ONLY"))) return;
        ctx.runOnClient(c -> { c.options.framerateLimit().set(60); c.options.pauseOnLostFocus = false; });
        size(ctx, 1920, 1080);
        String was = ctx.computeOnClient(c -> c.getLanguageManager().getSelected());
        language(ctx, "de_de");
        setUp(ctx);
        ctx.runOnClient(c -> { library(); VersionTest.screen(c, ObiMenu.page(VersionTest.open(c), ObiMenu.SKY)); });
        pictures(ctx);
        shot(ctx, "sky-lobby");
        press(ctx, code("keyboard.escape"));
        // without a world
        for (String id : new String[]{ItemScale.ID, Zoom.ID, Features.GUARD}) {
            ctx.runOnClient(c -> { VersionTest.screen(c, ObiMenu.page(VersionTest.open(c), ObiMenu.FUNCTIONS)); menu(c).settings(SettingsPanel.of(menu(c), Features.of(id))); });
            cursor(ctx, 5, 5);
            shot(ctx, "cards-lobby-" + id);
            press(ctx, code("keyboard.escape"));
        }
        try (var world = ctx.worldBuilder().setUseConsistentSettings(false).adjustSettings(s -> { s.setSeed("obi"); s.setGameMode(net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode.CREATIVE); }).create()) {
            var s = world.getServer();
            for (String k : new String[]{"gamerule advance_time false", "gamerule advance_weather false", "gamerule spawn_mobs false", "gamerule send_command_feedback false", "weather clear", "time set 4000", "kill @e[type=!player]", "gamemode survival @a",
                "item replace entity @p armor.head with minecraft:diamond_helmet", "item replace entity @p armor.chest with minecraft:diamond_chestplate", "item replace entity @p armor.legs with minecraft:diamond_leggings", "item replace entity @p armor.feet with minecraft:diamond_boots",
                "item replace entity @p hotbar.0 with minecraft:diamond_sword[minecraft:damage=300]", "item replace entity @p hotbar.1 with minecraft:torch 32", "item replace entity @p hotbar.2 with minecraft:golden_apple 5",
                "item replace entity @p inventory.4 with minecraft:elytra", "item replace entity @p inventory.12 with minecraft:cobblestone 64", "item replace entity @p weapon.offhand with minecraft:shield"}) s.runCommand(k);
            stage(s);
            ctx.waitTicks(200);
            ctx.runOnClient(c -> { ZoomTest.focus(c.getWindow()); SelfView.reset(); ItemScale.reset(); Zoom.reset(); ItemGuard.reset(); });
            armour(ctx, s);
            scale(ctx);
            zoom(ctx);
            guard(ctx);
            helmet(ctx, s);
            items(ctx);
            sky(ctx, s);
            show(ctx, ObiMenu.FUNCTIONS);
            for (String id : new String[]{ItemScale.ID, Features.GUARD}) if (!on(ctx, id)) clickSwitch(ctx, id);
            cursor(ctx, 5, 5);
            shot(ctx, "cards-functions");
            ctx.runOnClient(c -> { VersionTest.screen(c, null); SelfView.reset(); ItemScale.reset(); Zoom.reset(); ItemGuard.reset(); });
        }
        lobbySky(ctx);
        language(ctx, was);
        System.out.println("[OBI-TEST] cards ok");
    }

    private static boolean on(ClientGameTestContext ctx, String id) {
        return ctx.computeOnClient(c -> Features.isOn(id));
    }

    /** Clicks a slider where its value is v (0..1). */
    private static void slide(ClientGameTestContext ctx, float[] s, float v) {
        click(ctx, s[0] + 24 + 23 + (s[2] - 48 - 46) * v, s[1] + 57);
    }

    private static void cell(ClientGameTestContext ctx, float[] s) {
        click(ctx, s[0] + s[2] + 10 + 29, s[1] + 43);
    }

    private static void line(ClientGameTestContext ctx, float[] l) {
        click(ctx, l[0] + 400, l[1] + 31);
    }

    private static EntityRenderState me(Minecraft c) {
        return c.getEntityRenderDispatcher().getRenderer(c.player).createRenderState(c.player, 1f);
    }

    /** The tile on the page of features opens the settings. */
    private static void open(ClientGameTestContext ctx, String id, Class<?> what) {
        show(ctx, ObiMenu.FUNCTIONS);
        clickTile(ctx, id);
        check(ctx.computeOnClient(c -> what.isInstance(menu(c).panel())), "the tile " + id + " does not open its settings");
        ctx.waitTicks(10);
    }

    private static void armour(ClientGameTestContext ctx, TestServerContext s) {
        open(ctx, SelfView.ID, SelfSettings.class);
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int i = 0; i < 4; i++) {
            int k = i;
            float[] at = ctx.computeOnClient(c -> SelfSettings.slider(k));
            cell(ctx, at);
            check(ctx.computeOnClient(c -> SelfView.hide[k] && SelfView.armor[k] == 1f && SelfView.armor(me(c), slots[k]) == 0f), "piece " + i + " is not hidden");
        }
        line(ctx, ctx.computeOnClient(c -> SelfSettings.elytra()));
        ctx.runOnClient(c -> { java.util.Arrays.fill(SelfView.hide, false); SelfView.load(); });
        check(ctx.computeOnClient(c -> { for (boolean b : SelfView.hide) if (!b) return false; return SelfView.elytraHidden(me(c)); }), "the five switches are not kept in selfview.json");
        cursor(ctx, 5, 5);
        shot(ctx, "cards-armour-hidden");
        // on again: by its switch, and by its slider
        cell(ctx, ctx.computeOnClient(c -> SelfSettings.slider(0)));
        slide(ctx, ctx.computeOnClient(c -> SelfSettings.slider(3)), 0.5f);
        check(ctx.computeOnClient(c -> !SelfView.hide[0] && !SelfView.hide[3] && Math.abs(SelfView.armor(me(c), EquipmentSlot.FEET) - 0.5f) < 0.06f && SelfView.armor(me(c), EquipmentSlot.HEAD) == 1f), "helmet and boots are not back");
        cursor(ctx, 5, 5);
        shot(ctx, "cards-armour");
        // the elytra on the back: gone in the picture, and back
        s.runCommand("item replace entity @p armor.chest with minecraft:elytra");
        ctx.runOnClient(c -> LiveView.drag(520, 0));
        ctx.waitTicks(10);
        shot(ctx, "cards-elytra-off");
        line(ctx, ctx.computeOnClient(c -> SelfSettings.elytra()));
        check(!ctx.computeOnClient(c -> SelfView.elytraHidden(me(c))), "the elytra is not back");
        cursor(ctx, 5, 5);
        shot(ctx, "cards-elytra-on");
        s.runCommand("item replace entity @p armor.chest with minecraft:diamond_chestplate");
        ctx.runOnClient(c -> ((SelfSettings) menu(c).panel()).hand(true));
        cursor(ctx, 5, 5);
        shot(ctx, "cards-hand");
        ctx.runOnClient(c -> { ((SelfSettings) menu(c).panel()).hand(false); SelfView.reset(); VersionTest.screen(c, null); });
        ctx.waitTicks(3);
    }

    private static void scale(ClientGameTestContext ctx) {
        check(!on(ctx, ItemScale.ID), "item size is on from the start");
        show(ctx, ObiMenu.FUNCTIONS);
        clickSwitch(ctx, ItemScale.ID);
        check(ctx.computeOnClient(c -> ItemScale.on && ItemScale.hand.on && ItemScale.ground.on && ItemScale.inventory.on), "switching it on switches on nothing");
        open(ctx, ItemScale.ID, ScaleSettings.class);
        cursor(ctx, 5, 5);
        shot(ctx, "cards-scale-100");
        float[] v = {1f, 0.1429f, 0.7143f}; // 200, 50, 150 %
        for (int i = 0; i < 3; i++) {
            int k = i;
            slide(ctx, ctx.computeOnClient(c -> ScaleSettings.slider(k)), v[i]);
        }
        ctx.runOnClient(c -> ItemScale.load());
        float[] f = ctx.computeOnClient(c -> new float[]{ItemScale.hand.factor(), ItemScale.ground.factor(), ItemScale.inventory.factor()});
        check(f[0] == 2f && f[1] == 0.5f && f[2] == 1.5f, "sizes after reading the file: " + java.util.Arrays.toString(f));
        check(ctx.computeOnClient(c -> c.options.getCameraType() == CameraType.FIRST_PERSON), "the hand is not to be seen");
        cursor(ctx, 5, 5);
        shot(ctx, "cards-scale");
        float[] at = ctx.computeOnClient(c -> ScaleSettings.slider(1));
        cell(ctx, at);
        check(ctx.computeOnClient(c -> !ItemScale.ground.on && ItemScale.ground.factor() == 1f && ItemScale.ground.size() == 0.5f), "the switch of the ground");
        click(ctx, at[0] + at[2] + 78 + 25, at[1] + 43);
        check(ctx.computeOnClient(c -> ItemScale.ground.size() == 1f && ItemScale.hand.size() == 2f), "its own reset");
        float[] all = ctx.computeOnClient(c -> ScaleSettings.slider(3));
        click(ctx, all[0] + 250, all[1] + 8 + 31);
        ctx.runOnClient(c -> ItemScale.load());
        check(ctx.computeOnClient(c -> ItemScale.on && ItemScale.hand.on && ItemScale.hand.size() == 1f && ItemScale.inventory.size() == 1f), "all to 100 %");
        ctx.runOnClient(c -> menu(c).panel().flip());
        slide(ctx, ctx.computeOnClient(c -> ScaleSettings.slider(0)), 0f);
        check(ctx.computeOnClient(c -> !ItemScale.on && ItemScale.hand.size() == 1f), "a slider moves although the feature is off");
        cursor(ctx, 5, 5);
        shot(ctx, "cards-scale-off");
        ctx.runOnClient(c -> VersionTest.screen(c, null));
        ctx.waitTicks(3);
    }

    private static float now(ClientGameTestContext ctx) {
        return ctx.computeOnClient(c -> Zoom.now());
    }

    private static void zoom(ClientGameTestContext ctx) {
        check(on(ctx, Zoom.ID), "the zoom is off from the start");
        open(ctx, Zoom.ID, ZoomSettings.class);
        check(!ctx.computeOnClient(ZoomSettings::twice), "C counts as used twice");
        float[] s = ctx.computeOnClient(c -> ZoomSettings.slider(0));
        cursor(ctx, 5, 5);
        shot(ctx, "cards-zoom");
        // seen while it is dragged, and gone a moment later
        cursor(ctx, s[0] + 47 + (s[2] - 94) * 0.76f, s[1] + 57);
        ctx.getInput().holdMouse(code("mouse.left"));
        ctx.waitTicks(20);
        check(ctx.computeOnClient(c -> Zoom.strength() == 8f && Zoom.now() == 8f), "no live zoom while dragging: " + now(ctx));
        shot(ctx, "cards-zoom-live");
        ctx.getInput().releaseMouse(code("mouse.left"));
        ctx.waitTicks(40);
        check(now(ctx) == 1f, "the live zoom stays: " + now(ctx));
        // the key works beside the settings too
        ctx.getInput().holdKey(C);
        ctx.waitTicks(20);
        check(now(ctx) == 8f, "the key does nothing beside the settings");
        ctx.getInput().releaseKey(C);
        line(ctx, ctx.computeOnClient(c -> ZoomSettings.line(0)));
        line(ctx, ctx.computeOnClient(c -> ZoomSettings.line(1)));
        slide(ctx, ctx.computeOnClient(c -> ZoomSettings.slider(1)), 0.5f);
        ctx.runOnClient(c -> { Zoom.smooth = Zoom.wheel = true; Zoom.strength(2f); Zoom.slow(1f); Zoom.load(); });
        check(ctx.computeOnClient(c -> !Zoom.smooth && !Zoom.wheel && Zoom.strength() == 8f && Math.abs(Zoom.slow() - 0.5f) < 0.03f), "the zoom settings are not kept in zoom.json");
        // the key: into Minecraft's settings and back here
        line(ctx, ctx.computeOnClient(c -> ZoomSettings.line(2)));
        check(ctx.computeOnClient(c -> VersionTest.open(c) instanceof KeyBindsScreen), "the line of the key does not open Minecraft's settings");
        press(ctx, code("keyboard.escape"));
        check(ctx.computeOnClient(c -> VersionTest.open(c) instanceof ObiMenu m && m.panel() instanceof ZoomSettings), "back from the key");
        to(ctx, InputConstants.getKey("key.keyboard.v"));
        ctx.runOnClient(c -> c.options.save());
        to(ctx, Keys.ZOOM.getDefaultKey());
        ctx.runOnClient(c -> { c.options.load(); KeyMapping.resetMapping(); });
        check(ctx.computeOnClient(c -> Keys.ZOOM.saveString()).equals("key.keyboard.v"), "options.txt did not keep the zoom key");
        check(ctx.computeOnClient(c -> java.util.Arrays.stream(c.options.keyMappings).filter(k -> k == Keys.ZOOM).count()) == 1, "the zoom key is in the list once");
        cursor(ctx, 5, 5);
        shot(ctx, "cards-zoom-key-v");
        ctx.runOnClient(c -> VersionTest.screen(c, null));
        ctx.waitTicks(5);
        held(ctx, V, 8f, "V zooms");
        held(ctx, C, 1f, "C does nothing any more");
        check(ctx.computeOnClient(c -> !ZoomGame.keyIsSaveToolbar()), "V does not save hotbars");
        to(ctx, InputConstants.getKey("key.mouse.5"));
        ctx.getInput().holdMouse(code("mouse.5"));
        ctx.waitTicks(10);
        check(now(ctx) == 8f, "a mouse button does not zoom");
        ctx.getInput().releaseMouse(code("mouse.5"));
        ctx.waitTicks(10);
        check(now(ctx) == 1f, "the mouse button does not let go");
        open(ctx, Zoom.ID, ZoomSettings.class);
        ctx.getInput().holdMouse(code("mouse.5"));
        ctx.waitTicks(10);
        check(now(ctx) == 8f, "a mouse button shows nothing beside the settings");
        ctx.getInput().releaseMouse(code("mouse.5"));
        ctx.waitTicks(10);
        check(now(ctx) == 1f, "the mouse button stays beside the settings");
        ctx.runOnClient(c -> VersionTest.screen(c, null));
        ctx.waitTicks(3);
        to(ctx, InputConstants.UNKNOWN);
        held(ctx, C, 1f, "no key, no zoom");
        to(ctx, Keys.ZOOM.getDefaultKey());
        check(ctx.computeOnClient(c -> ZoomGame.keyIsSaveToolbar()), "C saves hotbars as well");
        held(ctx, C, 8f, "C again");
        // the switch on the tile
        show(ctx, ObiMenu.FUNCTIONS);
        clickSwitch(ctx, Zoom.ID);
        ctx.runOnClient(c -> { Zoom.load(); VersionTest.screen(c, null); });
        ctx.waitTicks(3);
        held(ctx, C, 1f, "switched off");
        ctx.runOnClient(c -> { Zoom.reset(); c.options.save(); });
    }

    private static void to(ClientGameTestContext ctx, InputConstants.Key key) {
        ctx.runOnClient(c -> { Keys.ZOOM.setKey(key); KeyMapping.resetMapping(); });
        ctx.waitTick();
    }

    private static void held(ClientGameTestContext ctx, int key, float want, String what) {
        ctx.getInput().holdKey(key);
        ctx.waitTicks(20);
        float is = now(ctx);
        ctx.getInput().releaseKey(key);
        ctx.waitTicks(20);
        check(is == want && now(ctx) == 1f, what + ": zoom " + is + ", after it " + now(ctx));
    }

    private static boolean has(ClientGameTestContext ctx, String id) {
        return ctx.computeOnClient(c -> { ItemGuard.load(); return ItemGuard.has(id); });
    }

    private static List<String> ids(ClientGameTestContext ctx) {
        return ctx.computeOnClient(c -> ((GuardSettings) menu(c).panel()).ids());
    }

    // ------------------------------------------------------------------ items

    private static ItemDesigns.Design design(ClientGameTestContext ctx, String id) {
        return ctx.computeOnClient(c -> ItemDesigns.of(id));
    }

    private static void choice(ClientGameTestContext ctx, int i) {
        float[] at = ctx.computeOnClient(c -> ((ItemsPage) menu(c).page()).choice(i));
        ctx.waitTicks(2);
        click(ctx, at[0], at[1]);
    }

    /** Clicks in the open item, counted from its corner. */
    private static void detail(ClientGameTestContext ctx, float x, float y) {
        float[] at = ctx.computeOnClient(c -> ((ItemsPage) menu(c).page()).corner());
        click(ctx, at[0] + x, at[1] + y);
    }

    private static void part(ClientGameTestContext ctx, int p) {
        ctx.runOnClient(c -> ((ItemsPage) menu(c).page()).part(p));
        ctx.waitTicks(3);
    }

    private static void items(ClientGameTestContext ctx) {
        ctx.runOnClient(c -> { ItemGuard.reset(); for (ItemDesigns.Slot s : ItemDesigns.SLOTS) ItemDesigns.choose(s, null); ObiMenu.testItem("sword"); });
        ctx.waitTicks(20);
        cursor(ctx, 5, 5);
        ctx.waitTicks(40);
        shot(ctx, "items-plain");
        clickTile(ctx, "itemsword");
        part(ctx, 0);
        choice(ctx, 1);
        String style = ctx.computeOnClient(c -> ItemDesigns.styles(ItemDesigns.slot("sword")).get(1).id());
        check(design(ctx, "sword") != null && design(ctx, "sword").style().equals(style), "a click on a style uses it");
        part(ctx, 1);
        choice(ctx, 7);
        int c1 = ItemDesigns.PALETTES.get(7).c1();
        check(design(ctx, "sword").c1() == c1 && design(ctx, "sword").style().equals(style), "a click on a palette keeps the style");
        cursor(ctx, 5, 5);
        ctx.waitTicks(60);
        shot(ctx, "items-colours");
        part(ctx, 2);
        float[] k = ctx.computeOnClient(c -> ((ItemsPage) menu(c).page()).corner());
        float x = ColourSliders.at(k[0] + 16, ItemsPage.IN, 0.3f), y = k[1] + 246 + 56 + ColourSliders.ROW / 2f;
        cursor(ctx, x - 60, y);
        ctx.getInput().holdMouse(code("mouse.left"));
        ctx.waitTicks(2);
        cursor(ctx, x, y);
        check(design(ctx, "sword").c1() == c1, "while dragging nothing is written");
        ctx.getInput().releaseMouse(code("mouse.left"));
        ctx.waitTicks(3);
        int c2 = design(ctx, "sword").c1();
        check(c2 != c1, "letting go uses the colour");
        cursor(ctx, 5, 5);
        ctx.waitTicks(20);
        shot(ctx, "items-own");
        // kept: the same after reading the files again
        ctx.runOnClient(c -> ItemDesigns.boot());
        check(design(ctx, "sword").c1() == c2 && design(ctx, "sword").style().equals(style), "style and colour are kept");
        // dropping: all swords at once, and the guard goes on
        List<String> swords = ctx.computeOnClient(c -> ObiItems.ids(ItemDesigns.slot("sword")));
        check(swords.size() >= 7 && swords.contains(SWORD), "all swords belong to it: " + swords);
        detail(ctx, 340, 527);
        check(ctx.computeOnClient(c -> ItemGuard.isOn() && ItemGuard.state(swords) == ItemGuard.Share.ON), "the switch protects all swords");
        ctx.runOnClient(c -> { ItemGuard.load(); ItemGuard.remove(SWORD); });
        check(ctx.computeOnClient(c -> ItemGuard.state(swords)) == ItemGuard.Share.PART, "one less: partly");
        cursor(ctx, 5, 5);
        shot(ctx, "items-partly");
        detail(ctx, 340, 527);
        check(ctx.computeOnClient(c -> ItemGuard.state(swords)) == ItemGuard.Share.ON, "partly: a click protects all");
        detail(ctx, 340, 527);
        check(ctx.computeOnClient(c -> ItemGuard.state(swords)) == ItemGuard.Share.OFF, "and off again");
        // back to Minecraft
        detail(ctx, 200, 587);
        check(design(ctx, "sword") == null, "the button brings the Minecraft look back");
        // painted by hand: only the second click may replace it
        ctx.runOnClient(c -> {
            ItemDesigns.Slot s = ItemDesigns.slot("sword");
            int[] px = new int[256];
            for (int i = 0; i < 256; i++) px[i] = (i / 16 + i % 16) % 3 == 0 ? 0xFFFF40A0 : 0;
            ItemDesigns.choose(s, new ItemDesigns.Design("own", 0, 0, false, java.util.Map.of(s.tex().get(0).path(), new ItemPaint.Img(16, 16, px))));
            ItemDesigns.boot();
            ObiMenu.testItem("sword");
        });
        ctx.waitTicks(20);
        check(design(ctx, "sword").own() != null, "the painted item is read again");
        part(ctx, 0);
        choice(ctx, 1);
        check(design(ctx, "sword").own() != null, "one click leaves the painted item alone");
        cursor(ctx, 5, 5);
        shot(ctx, "items-painted");
        ctx.waitTicks(90);
        choice(ctx, 1);
        check(design(ctx, "sword").own() != null, "after four seconds it asks again");
        ctx.waitTicks(12);
        choice(ctx, 2);
        check(design(ctx, "sword").own() != null, "another style asks anew");
        ctx.waitTicks(12);
        choice(ctx, 1);
        check(design(ctx, "sword").own() != null, "and back again as well");
        ctx.waitTicks(12);
        choice(ctx, 1);
        check(design(ctx, "sword") != null && design(ctx, "sword").own() == null, "the second click replaces it");
        size(ctx, 1280, 720);
        cursor(ctx, 5, 5);
        ctx.waitTicks(40);
        shot(ctx, "items-1280");
        size(ctx, 1920, 1080);
        ctx.runOnClient(c -> { ItemDesigns.choose(ItemDesigns.slot("sword"), null); ItemGuard.reset(); VersionTest.screen(c, null); });
        ctx.waitTicks(100); // the textures load again
    }

    // ------------------------------------------------------------------ sky

    private static final String ONE = "{\"version\":2,\"zenith\":\"050a1f\",\"mid\":\"0d1b45\",\"horizon\":\"1e3a6e\",\"fog\":\"142847\",\"dark\":true,\"aurora\":0.8,\"stars\":0.9,\"moon\":true,\"sun\":false,\"clouds\":false}",
        TWO = "{\"version\":2,\"zenith\":\"3466d9\",\"mid\":\"7aa5f0\",\"horizon\":\"ffd9b0\",\"fog\":\"ffe8d0\",\"dark\":false,\"stars\":0,\"sun\":true,\"clouds\":true,\"planets\":true}";

    /** Files as the launcher writes them before a start. */
    static void library() {
        try {
            java.nio.file.Path f = OnyxCosmetics.skyFile();
            java.nio.file.Files.createDirectories(f.resolveSibling("library"));
            java.nio.file.Files.writeString(f.resolveSibling("library").resolve("skies.json"), "[{\"id\":\"a1\",\"name\":\"Winternacht\",\"sky\":" + ONE + "},{\"id\":\"b2\",\"name\":\"Morgenlicht\",\"sky\":" + TWO + "}]");
            java.nio.file.Files.writeString(f, ONE);
            java.nio.file.Files.deleteIfExists(f.resolveSibling("sky-ingame.json"));
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
        ObiMenu.off().remove("sky");
        SkyStore.start();
    }

    private static String file(String name) {
        try {
            return java.nio.file.Files.readString(OnyxCosmetics.skyFile().resolveSibling(name));
        } catch (java.io.IOException e) {
            throw new AssertionError("a file of the launcher is gone: " + e);
        }
    }

    private static void untouched(String what) {
        check(file("sky.json").equals(ONE), "sky.json was changed by: " + what);
        check(file("library/skies.json").contains("Winternacht") && file("library/skies.json").contains(TWO), "skies.json was changed by: " + what);
        java.nio.file.Path choice = OnyxCosmetics.skyFile().resolveSibling("choice.json");
        check(!java.nio.file.Files.exists(choice) || !file("choice.json").contains("\"sky\""), "the launcher is told a sky by: " + what);
    }

    private static void pictures(ClientGameTestContext ctx) {
        cursor(ctx, 5, 5);
        ctx.waitTicks(10);
        ctx.waitFor(c -> SkyPictures.ready(), 600);
    }

    private static void clickSky(ClientGameTestContext ctx, String what) {
        float[] at = ctx.computeOnClient(c -> ((SkyPage) menu(c).page()).at(what));
        ctx.waitTicks(2);
        click(ctx, at[0], at[1]);
    }

    private static String picked(ClientGameTestContext ctx) {
        return ctx.computeOnClient(c -> SkyStore.picked());
    }

    private static SkyConfig now(ClientGameTestContext ctx, String what) {
        SkyConfig s = ctx.computeOnClient(c -> SkyConfig.current);
        check(s != null, "no sky: " + what);
        return s;
    }

    private static void sky(ClientGameTestContext ctx, TestServerContext s) {
        ctx.runOnClient(c -> library());
        s.runCommand("time set 18000");
        s.runCommand("tp @p 0.5 120 0.5 180 -22");
        show(ctx, ObiMenu.SKY);
        check(picked(ctx).equals("sky:a1") && now(ctx, "launcher").stars() == 0.9f, "the sky of the launcher is the first");
        pictures(ctx);
        shot(ctx, "sky-page");
        // looking around turns only the picture
        float yaw = ctx.computeOnClient(c -> c.player.getYRot());
        cursor(ctx, 500, 500);
        ctx.getInput().holdMouse(code("mouse.left"));
        ctx.waitTicks(2);
        cursor(ctx, 800, 560);
        ctx.waitTicks(3);
        ctx.getInput().releaseMouse(code("mouse.left"));
        ctx.waitTicks(3);
        check(ctx.computeOnClient(c -> c.player.getYRot()) == yaw, "the player stays as he is");
        check(ctx.computeOnClient(c -> Math.abs(net.minecraft.util.Mth.wrapDegrees(VersionTest.camera(c).yRot() - c.player.getYRot())) > 15f), "the view turns");
        // parts
        clickSky(ctx, "stars");
        check(now(ctx, "stars").stars() == 0f, "the stars are off");
        clickSky(ctx, "planets");
        check(now(ctx, "planets").planets(), "the planets are on");
        untouched("parts");
        clickSky(ctx, "stars");
        check(now(ctx, "stars").stars() == 0.9f, "the stars are back as they were");
        // colours
        clickSky(ctx, "col1");
        clickSky(ctx, "dot3");
        check(now(ctx, "colour").mid() == 0xEC4899, "a click on a colour uses it");
        clickSky(ctx, "col2");
        clickSky(ctx, "dot8");
        float[] at = ctx.computeOnClient(c -> ((SkyPage) menu(c).page()).slider(0, 0.05f)), to = ctx.computeOnClient(c -> ((SkyPage) menu(c).page()).slider(0, 0.5f));
        cursor(ctx, at[0], at[1]);
        ctx.getInput().holdMouse(code("mouse.left"));
        ctx.waitTicks(4);
        cursor(ctx, to[0], to[1]);
        ctx.waitTicks(4);
        check(now(ctx, "dragging").horizon() != 0x1E3A6E, "the sky changes while dragging");
        cursor(ctx, to[0], to[1] + 3);
        shot(ctx, "sky-own-colour");
        ctx.getInput().releaseMouse(code("mouse.left"));
        ctx.waitTicks(3);
        int low = now(ctx, "own colour").horizon();
        check(now(ctx, "fog").fog() == SkyConfig.mix(0x142847, low, 0.6f), "the fog follows");
        clickSky(ctx, "done");
        pictures(ctx);
        shot(ctx, "sky-changed");
        untouched("colours");
        ctx.runOnClient(c -> SkyStore.start());
        check(now(ctx, "restart").horizon() == low && now(ctx, "restart").mid() == 0xEC4899 && now(ctx, "restart").planets(), "the changes are kept");
        // another sky, Minecraft's own, and back
        clickSky(ctx, "preset:galaxy");
        check(picked(ctx).equals("preset:galaxy") && now(ctx, "galaxy").milkyway(), "a preset");
        pictures(ctx);
        shot(ctx, "sky-galaxy");
        ctx.runOnClient(c -> { Features.forget(); SkyStore.start(); });
        check(picked(ctx).equals("preset:galaxy"), "the choice is kept");
        clickSky(ctx, "");
        check(picked(ctx).isEmpty() && ctx.computeOnClient(c -> SkyConfig.current) == null, "Minecraft's sky");
        untouched("Minecraft's sky");
        clickSky(ctx, "stars");
        check(ctx.computeOnClient(c -> SkyConfig.current) == null, "without a sky the parts do nothing");
        pictures(ctx);
        shot(ctx, "sky-minecraft");
        ctx.runOnClient(c -> { Features.forget(); SkyStore.start(); });
        check(picked(ctx).isEmpty(), "Minecraft's sky is kept");
        ctx.runOnClient(c -> Features.set("sky", true));
        check(picked(ctx).equals("preset:galaxy"), "switched on again: the same sky");
        // reset: first the way to the launcher's sky, then its changes
        clickSky(ctx, "reset");
        check(picked(ctx).equals("sky:a1") && now(ctx, "launcher").mid() == 0xEC4899, "back to the sky of the launcher");
        clickSky(ctx, "reset");
        check(now(ctx, "reset").mid() == 0x0D1B45 && !now(ctx, "reset").planets(), "without the changes");
        check(ctx.computeOnClient(c -> SkyStore.reset()) == SkyStore.Reset.NOTHING, "nothing left to reset");
        untouched("reset");
        // by day
        s.runCommand("time set 6000");
        clickSky(ctx, "sky:b2");
        clickSky(ctx, "stars");
        pictures(ctx);
        shot(ctx, "sky-day");
        size(ctx, 1280, 720);
        pictures(ctx);
        shot(ctx, "sky-1280");
        size(ctx, 1920, 1080);
        untouched("all of it");
        // a new sky from the launcher wins, also over "Minecraft's sky"
        ctx.runOnClient(c -> {
            SkyStore.pick("");
            try {
                java.nio.file.Files.writeString(OnyxCosmetics.skyFile(), TWO);
            } catch (java.io.IOException e) {
                throw new AssertionError(e);
            }
            SkyStore.start();
        });
        check(picked(ctx).equals("sky:b2") && now(ctx, "new").planets(), "the new sky of the launcher is taken");
        // a sky the launcher deleted, and a damaged file
        ctx.runOnClient(c -> {
            SkyStore.pick("sky:a1");
            try {
                java.nio.file.Files.writeString(OnyxCosmetics.skyFile().resolveSibling("library/skies.json"), "[]");
                SkyStore.start();
                check(SkyStore.picked().equals("launcher"), "a deleted sky: the one of the launcher");
                java.nio.file.Files.writeString(OnyxCosmetics.skyFile().resolveSibling("sky-ingame.json"), "{\"pick\":");
                SkyStore.start();
                check(SkyStore.picked().equals("launcher") && file("sky-ingame.json.broken").equals("{\"pick\":"), "a damaged file");
                java.nio.file.Files.delete(OnyxCosmetics.skyFile().resolveSibling("sky-ingame.json.broken"));
            } catch (java.io.IOException e) {
                throw new AssertionError(e);
            }
            VersionTest.screen(c, null);
        });
        ctx.waitTicks(5);
    }

    /** The list in the lobby: the same choice, and the launcher's files stay. */
    private static void lobbySky(ClientGameTestContext ctx) {
        ctx.runOnClient(c -> { library(); ObiHome.testTab(0); VersionTest.screen(c, new net.minecraft.client.gui.screens.TitleScreen()); });
        ctx.waitTicks(60);
        tap(ctx, "Blutmond");
        check(picked(ctx).equals("preset:blood"), "the lobby chooses a preset");
        untouched("the lobby");
        ctx.takeScreenshot("menu-sky-lobby-list");
        tap(ctx, "Normaler Himmel");
        check(picked(ctx).isEmpty(), "the lobby chooses Minecraft's sky");
        untouched("the lobby, Minecraft's sky");
        ctx.runOnClient(c -> {
            SkyStore.pick("preset:dream");
            check(SkyStore.lobby().size() == 7 && SkyStore.lobby().stream().anyMatch(l -> l.key().equals("preset:dream")), "the chosen sky is always in the lobby");
            SkyStore.pick("sky:a1");
            ObiHome.testTab(1);
        });
    }

    private static void tap(ClientGameTestContext ctx, String name) {
        check(ctx.computeOnClient(c -> {
            for (var e : List.copyOf(VersionTest.open(c).children())) if (e instanceof Tap t && t.getMessage().getString().equals(name)) {
                t.onClick(null, false);
                return true;
            }
            return false;
        }), "not in the lobby: " + name);
        ctx.waitTicks(30);
    }

    private static void clickItem(ClientGameTestContext ctx, String id) {
        float[] at = ctx.computeOnClient(c -> ((GuardSettings) menu(c).panel()).at(id));
        check(at != null, id + " is not in the list");
        click(ctx, at[0] + 80, at[1] + 70);
    }

    /** Pumpkins on a protected helmet with a full inventory: nothing may fall; with room the helmet comes off as always. */
    private static void helmet(ClientGameTestContext ctx, TestServerContext s) {
        String helmet = "minecraft:diamond_helmet";
        ctx.runOnClient(c -> { ItemGuard.add(helmet); ItemGuard.setOn(true); });
        s.runCommand("clear @p");
        s.runCommand("kill @e[type=item]");
        for (int i = 0; i < 36; i++) s.runCommand("item replace entity @p " + (i < 9 ? "hotbar." + i : "inventory." + (i - 9)) + " with minecraft:" + (i == 0 ? "carved_pumpkin 5" : "cobblestone 64"));
        s.runCommand("item replace entity @p armor.head with " + helmet);
        ctx.waitTicks(10);
        for (boolean room : new boolean[]{false, true}) {
            if (room) s.runCommand("item replace entity @p inventory.0 with minecraft:air");
            ctx.waitTicks(5);
            ctx.runOnClient(c -> c.gameMode.handleContainerInput(c.player.inventoryMenu.containerId, 5, 0, net.minecraft.world.inventory.ContainerInput.SWAP, c.player));
            ctx.waitTicks(10);
            boolean on = ctx.computeOnClient(c -> c.player.getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET));
            int ground = ctx.computeOnClient(c -> c.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, c.player.getBoundingBox().inflate(20), e -> e.getItem().is(Items.DIAMOND_HELMET)).size());
            check(on != room && ground == 0, "the helmet with" + (room ? "" : "out") + " room: worn " + on + ", on the ground " + ground);
        }
        s.runCommand("clear @p");
        // a damaged file: normal list, and the old one is kept
        ctx.runOnClient(c -> {
            var dir = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics");
            try {
                java.nio.file.Files.writeString(dir.resolve("itemguard.json"), "{\"on\":true,\"items\":[\"mine");
                ItemGuard.load();
                ItemGuard.save();
                check(java.nio.file.Files.readString(dir.resolve("itemguard.json.broken")).endsWith("mine") && !ItemGuard.isOn(), "the damaged file is lost");
                java.nio.file.Files.delete(dir.resolve("itemguard.json.broken"));
            } catch (java.io.IOException e) {
                throw new AssertionError(e);
            }
        });
    }

    private static void guard(ClientGameTestContext ctx) {
        check(!on(ctx, Features.GUARD), "the item guard is on from the start");
        open(ctx, Features.GUARD, GuardSettings.class);
        cursor(ctx, 5, 5);
        shot(ctx, "cards-guard-off");
        float[] sw = ctx.computeOnClient(c -> new float[]{SettingsPanel.left() + SettingsPanel.IN - 40, ObiMenu.top() + 80 + 34 + 25});
        click(ctx, sw[0], sw[1]);
        check(on(ctx, Features.GUARD), "the switch in the head");
        List<String> all = ids(ctx);
        check(all.size() > 1000 && all.get(0).equals("minecraft:elytra") && all.subList(1, 14).contains(SWORD), "protected first, then your own: " + all.subList(0, 14));
        // search by typing, protect with a click
        ctx.getInput().typeChars("diamantschw");
        ctx.waitTicks(3);
        check(ids(ctx).equals(List.of(SWORD)), "search finds " + ids(ctx));
        clickItem(ctx, SWORD);
        check(has(ctx, SWORD), "the sword is not protected");
        shot(ctx, "cards-guard-search");
        press(ctx, code("keyboard.escape"));
        check(ctx.computeOnClient(c -> VersionTest.open(c) instanceof ObiMenu m && m.panel().query().isEmpty()), "Esc empties the search first");
        check(ids(ctx).subList(0, 2).contains(SWORD), "the protected ones are not first");
        // your inventory beside it: the torches
        float[] torch = {180.5f + 119 + 86 + 39, 297 + 24 + 95 + 3 * 86 + 6 + 39};
        click(ctx, torch[0], torch[1]);
        check(has(ctx, "minecraft:torch"), "a click on your inventory protects nothing");
        cursor(ctx, 5, 5);
        shot(ctx, "cards-guard");
        click(ctx, torch[0], torch[1]);
        check(!has(ctx, "minecraft:torch"), "the second click does not let it go");
        // only the protected ones, and scrolling
        ctx.runOnClient(c -> ((GuardSettings) menu(c).panel()).only(true));
        check(ids(ctx).size() == 2, "the filter shows " + ids(ctx));
        ctx.waitTicks(10);
        shot(ctx, "cards-guard-only");
        ctx.runOnClient(c -> ((GuardSettings) menu(c).panel()).only(false));
        float y = ctx.computeOnClient(c -> ((GuardSettings) menu(c).panel()).at("minecraft:elytra")[1]);
        cursor(ctx, 1500, 800);
        ctx.getInput().scroll(-5);
        ctx.waitTicks(30);
        check(Math.abs(y - ctx.computeOnClient(c -> ((GuardSettings) menu(c).panel()).at("minecraft:elytra")[1]) - 550) < 2, "the list does not scroll");
        shot(ctx, "cards-guard-scrolled");
        // it works: the sword stays, the torches fall
        ctx.runOnClient(c -> { VersionTest.screen(c, null); c.player.getInventory().setSelectedSlot(0); });
        ctx.waitTicks(5);
        ctx.getInput().pressKey(o -> o.keyDrop);
        ctx.waitTicks(10);
        check(ctx.computeOnClient(c -> c.player.getMainHandItem().is(Items.DIAMOND_SWORD)), "the sword was dropped");
        ctx.runOnClient(c -> c.player.getInventory().setSelectedSlot(1));
        ctx.waitTicks(5);
        ctx.getInput().pressKey(o -> o.keyDrop);
        ctx.waitTicks(10);
        check(ctx.computeOnClient(c -> c.player.getMainHandItem().getCount()) == 31, "the torch was not dropped");
        // the reset asks first
        ctx.runOnClient(c -> c.player.getInventory().setSelectedSlot(0));
        open(ctx, Features.GUARD, GuardSettings.class);
        float[] r = ctx.computeOnClient(c -> new float[]{SettingsPanel.left() + SettingsPanel.IN - 60, ObiMenu.top() + 80 + 273 + 24});
        click(ctx, r[0], r[1]);
        check(has(ctx, SWORD), "the reset does not ask");
        click(ctx, r[0], r[1]);
        check(!has(ctx, SWORD) && has(ctx, "minecraft:elytra") && on(ctx, Features.GUARD), "after the reset only the elytra, and still on");
        clickItem(ctx, "minecraft:elytra");
        check(!has(ctx, "minecraft:elytra"), "the elytra cannot be let go");
        press(ctx, code("keyboard.escape"));
        check(!MenuTest.open(ctx), "Esc closes the menu");
    }
}
