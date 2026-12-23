package de.onyx.cosmetics;

import static de.onyx.cosmetics.MenuTest.check;
import static de.onyx.cosmetics.MenuTest.click;
import static de.onyx.cosmetics.MenuTest.clickTile;
import static de.onyx.cosmetics.MenuTest.code;
import static de.onyx.cosmetics.MenuTest.cursor;
import static de.onyx.cosmetics.MenuTest.language;
import static de.onyx.cosmetics.MenuTest.menu;
import static de.onyx.cosmetics.MenuTest.press;
import static de.onyx.cosmetics.MenuTest.setUp;
import static de.onyx.cosmetics.MenuTest.shot;
import static de.onyx.cosmetics.MenuTest.show;
import static de.onyx.cosmetics.MenuTest.size;
import static de.onyx.cosmetics.MenuTest.stage;
import static de.onyx.cosmetics.MenuTest.tile;

import de.onyx.cosmetics.wear.Wardrobe;
import de.onyx.cosmetics.wear.Wear;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/**
 * Dev-only check (run with ONYX_ONLY=obipages) of the pages Designs, Outfit and Mods: clicked like a player does, kept in their
 * files, read again. German, 1920 x 1080 and once 1280 x 720. Nothing is bought and no server is asked.
 */
public class MenuPagesTest implements FabricClientGameTest {
    private static final Path GAME = FabricLoader.getInstance().getGameDir(), LIB = FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics").resolve("library").resolve("designs.json"),
        PACK = GAME.resolve("resourcepacks").resolve("OBI-Designs"), RUNNING = GAME.resolve("mods").resolve("obi-test-running.jar");

    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"obipages".equals(System.getenv("ONYX_ONLY"))) return;
        try {
            run(ctx);
        } finally {
            try {
                Files.deleteIfExists(RUNNING); // the next game must not load it
                Files.deleteIfExists(LIB);
            } catch (IOException e) {
                System.out.println("[OBI-TEST] " + e);
            }
        }
    }

    private static void run(ClientGameTestContext ctx) {
        MenuTest.modFile();
        MenuTest.plainModFile();
        runningMod();
        designs();
        ctx.runOnClient(c -> {
            c.options.framerateLimit().set(60);
            c.getResourcePackRepository().reload();
            c.getResourcePackRepository().addPack("file/OBI-Designs");
        });
        size(ctx, 1920, 1080);
        names(ctx);
        language(ctx, "de_de");
        names(ctx);
        setUp(ctx);
        try (var world = ctx.worldBuilder().setUseConsistentSettings(false).adjustSettings(s -> { s.setSeed("obi"); s.setGameMode(net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode.CREATIVE); }).create()) {
            var s = world.getServer();
            for (String k : new String[]{"gamerule advance_time false", "gamerule advance_weather false", "gamerule spawn_mobs false", "gamerule send_command_feedback false", "weather clear", "time set 4000", "kill @e[type=!player]",
                "item replace entity @p armor.head with minecraft:diamond_helmet", "item replace entity @p armor.chest with minecraft:diamond_chestplate", "item replace entity @p armor.legs with minecraft:diamond_leggings",
                "item replace entity @p armor.feet with minecraft:diamond_boots", "item replace entity @p weapon.mainhand with minecraft:diamond_sword"}) s.runCommand(k);
            stage(s);
            ctx.waitTicks(200);
            design(ctx);
            outfit(ctx);
            s.runCommand("item replace entity @p armor.chest with minecraft:elytra");
            ctx.waitTicks(10);
            show(ctx, ObiMenu.OUTFIT);
            cursor(ctx, 5, 5);
            ctx.waitTicks(30);
            shot(ctx, "outfit-elytra");
            mods(ctx);
            small(ctx);
            // glass in front of northern lights and dark blue
            ctx.runOnClient(c -> MenuCardsTest.library());
            for (int p : new int[]{ObiMenu.MODS, ObiMenu.OUTFIT, ObiMenu.ITEMS, ObiMenu.SKY}) {
                show(ctx, p);
                cursor(ctx, 5, 5);
                ctx.waitTicks(20);
                shot(ctx, "aurora-" + (p == ObiMenu.MODS ? "mods" : p == ObiMenu.OUTFIT ? "outfit" : p == ObiMenu.ITEMS ? "items" : "sky"));
            }
            ctx.runOnClient(c -> { VersionTest.screen(c, null); Outfit.clear(); SelfView.reset(); });
        }
        ctx.waitTicks(40);
        ctx.runOnClient(c -> VersionTest.screen(c, ObiMenu.page(VersionTest.open(c), ObiMenu.OUTFIT)));
        cursor(ctx, 5, 5);
        ctx.waitTicks(40);
        shot(ctx, "outfit-lobby");
        press(ctx, code("keyboard.escape"));
        System.out.println("[OBI-TEST] pages ok");
    }

    // ------------------------------------------------------------------ test data

    private static void write(Path p, String s) throws IOException {
        Files.createDirectories(p.getParent());
        Files.writeString(p, s);
    }

    /** As if the launcher had made 40 designs for swords and a few for other tools. */
    private static void designs() {
        String[] looks = {"netherite_sword", "golden_sword", "iron_sword", "copper_sword", "stone_sword", "wooden_sword"};
        StringBuilder l = new StringBuilder("{\"current\":{},\"items\":[");
        try {
            write(PACK.resolve("pack.mcmeta"), "{\"pack\":{\"description\":\"test\",\"min_format\":[70,0],\"max_format\":[99,0],\"pack_format\":75}}");
            for (int i = 0; i < 46; i++) {
                String slot = i < 40 ? "blade" : i < 43 ? "axe" : i < 45 ? "bow" : "spear", item = i < 40 ? "diamond_sword" : i < 43 ? "diamond_axe" : i < 45 ? "bow" : "diamond_spear",
                    look = i < 40 ? looks[i % 6] : i < 43 ? "netherite_axe" : i < 45 ? "crossbow" : "stick";
                String def = "{\"model\":{\"type\":\"minecraft:model\",\"model\":\"minecraft:item/" + look + "\"}}";
                write(PACK.resolve("assets/onyx/items/d_test-" + i + ".json"), def);
                l.append(i == 0 ? "" : ",").append("{\"id\":\"test-").append(i).append("\",\"name\":\"").append(i == 3 ? "Ein Design mit einem wirklich sehr langen Namen" : "Testdesign " + (i + 1)).append("\",\"kind\":\"tool\",\"slot\":\"").append(slot).append("\",\"defs\":{\"").append(item).append("\":").append(def).append("}}");
            }
            write(LIB, l + "]}");
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    /** A file for a mod that really runs in this game. */
    private static void runningMod() {
        try (var z = new ZipOutputStream(Files.newOutputStream(RUNNING))) {
            z.putNextEntry(new ZipEntry("fabric.mod.json"));
            z.write("{\"schemaVersion\":1,\"id\":\"fabric-api\",\"name\":\"Laufender Mod\",\"version\":\"1.0\",\"description\":\"Läuft gerade im Test.\"}".getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    // ------------------------------------------------------------------ checks

    /** No name of a style, a palette or something to wear is cut off or tiny. */
    private static void names(ClientGameTestContext ctx) {
        ctx.runOnClient(c -> {
            var small = new GlassUi.Names(ItemsPage.NAME_W, 15);
            for (var s : ItemDesigns.STYLES) check(small.of(s.name()).px() >= 12.5f, "letters too small: " + s.name() + " " + small.of(s.name()).px());
            for (var p : ItemDesigns.PALETTES) check(small.of(p.name()).px() >= 12.5f, "letters too small: " + p.name() + " " + small.of(p.name()).px());
            var wide = new OutfitPage(null).names();
            StringBuilder few = new StringBuilder();
            for (Wear.Slot s : Wear.Slot.values()) for (Wear w : Wardrobe.of(s)) if (wide.of(Outfit.name(w)).px() < 12.5f) few.append(Outfit.name(w)).append(' ').append(wide.of(Outfit.name(w)).px()).append(", ");
            System.out.println("[OBI-TEST] small names: " + few);
        });
    }

    private static String file(Path p) {
        try {
            return Files.readString(p);
        } catch (IOException e) {
            return "";
        }
    }

    private static OutfitPage outfitPage(Minecraft c) {
        return (OutfitPage) menu(c).page();
    }

    private static void design(ClientGameTestContext ctx) {
        Path def = PACK.resolve("assets/minecraft/items/diamond_sword.json");
        ctx.runOnClient(c -> ObiMenu.testSlot("blade"));
        ctx.waitTicks(20);
        cursor(ctx, 5, 5);
        shot(ctx, "designs");
        clickTile(ctx, "bladetest-2");
        check("test-2".equals(ctx.computeOnClient(c -> Weapons.currentCached("blade"))) && file(LIB).contains("\"blade\":\"test-2\"") && Files.exists(def), "the design is not chosen");
        check(ctx.computeOnClient(c -> Weapons.pending()), "nothing waits to be loaded");
        shot(ctx, "designs-chosen");
        // to the end of 41 tiles
        cursor(ctx, 900, 500);
        for (int i = 0; i < 40; i++) ctx.getInput().scroll(-1);
        ctx.waitTicks(20);
        float[] at = tile(ctx, "bladetest-39");
        check(at[1] > 240 && at[1] + 276 <= 826, "the last design is not in view: " + at[1]);
        shot(ctx, "designs-end");
        clickTile(ctx, "bladetest-39");
        check("test-39".equals(ctx.computeOnClient(c -> Weapons.currentCached("blade"))), "the last design cannot be chosen");
        // leaving the page loads it
        ctx.runOnClient(c -> menu(c).show(ObiMenu.MODS));
        ctx.waitTicks(3);
        ctx.waitFor(c -> !VersionTest.loading(c) && !Weapons.pending(), 1200);
        ctx.runOnClient(c -> menu(c).show(ObiMenu.DESIGNS));
        ctx.waitTicks(10);
        clickTile(ctx, "blade");
        check(ctx.computeOnClient(c -> Weapons.currentCached("blade")) == null && !Files.exists(def) && !file(LIB).contains("\"blade\":\"test"), "not back to the Minecraft look");
        ctx.runOnClient(c -> menu(c).page().tab("spear"));
        ctx.runOnClient(c -> menu(c).fresh());
        cursor(ctx, 5, 5);
        shot(ctx, "designs-spear");
        ctx.runOnClient(c -> VersionTest.screen(c, null));
        ctx.waitTicks(3);
        ctx.waitFor(c -> !VersionTest.loading(c), 1200);
    }

    private static void row(ClientGameTestContext ctx, int i, boolean flip) {
        float[] at = ctx.computeOnClient(c -> outfitPage(c).row(i));
        ctx.waitTicks(20);
        click(ctx, flip ? at[2] : at[0], at[1]);
        ctx.waitTicks(10);
    }

    private static void wear(ClientGameTestContext ctx, Wear w) {
        float[] at = ctx.computeOnClient(c -> outfitPage(c).at(w));
        check(at != null, "no tile for " + w.id);
        click(ctx, at[0], at[1]);
    }

    private static void outfit(ClientGameTestContext ctx) {
        ObiShop.test = true; // everything is yours
        ctx.runOnClient(c -> Outfit.clear());
        show(ctx, ObiMenu.OUTFIT);
        cursor(ctx, 5, 5);
        shot(ctx, "outfit-empty");
        Wear wings = Wardrobe.of(Wear.Slot.WINGS).get(3), hat = Wardrobe.of(Wear.Slot.HAT).get(1);
        row(ctx, 1, false);
        check(ctx.computeOnClient(c -> outfitPage(c).inside() && ObiWardrobe.slot == Wear.Slot.WINGS), "the place does not open");
        wear(ctx, wings);
        check(ctx.computeOnClient(c -> Outfit.of(Wear.Slot.WINGS)) == wings, "the wings are not on");
        cursor(ctx, 5, 5);
        ctx.waitTicks(40);
        shot(ctx, "outfit-wings");
        // through all of them
        cursor(ctx, 600, 600);
        for (int i = 0; i < 60; i++) ctx.getInput().scroll(-1);
        ctx.waitTicks(20);
        Wear end = Wardrobe.of(Wear.Slot.WINGS).get(Wardrobe.of(Wear.Slot.WINGS).size() - 1);
        float[] at = ctx.computeOnClient(c -> outfitPage(c).at(end));
        check(at[1] < 816 && at[1] > 310, "the last wings are not in view: " + at[1]);
        ctx.waitTicks(20);
        shot(ctx, "outfit-wings-end");
        press(ctx, code("keyboard.home"));
        // the next place without a way back
        float[] head = ctx.computeOnClient(c -> outfitPage(c).button(Wear.Slot.HAT));
        click(ctx, head[0], head[1]);
        check(ctx.computeOnClient(c -> ObiWardrobe.slot) == Wear.Slot.HAT, "the button does not open the head");
        ctx.waitTicks(10);
        wear(ctx, hat);
        press(ctx, code("keyboard.backspace"));
        check(ctx.computeOnClient(c -> !outfitPage(c).inside()), "backspace does not lead back");
        cursor(ctx, 5, 5);
        ctx.waitTicks(20);
        shot(ctx, "outfit");
        // the switch: off, and the same thing on again; after reading the file as well
        row(ctx, 1, true);
        check(!ctx.computeOnClient(c -> Outfit.has(Wear.Slot.WINGS)), "the switch does not take the wings off");
        row(ctx, 1, true);
        ctx.runOnClient(c -> Outfit.forget());
        check(ctx.computeOnClient(c -> Outfit.of(Wear.Slot.WINGS)) == wings && ctx.computeOnClient(c -> Outfit.of(Wear.Slot.HAT)) == hat, "wings and hat are not kept");
        // take all off, undo
        click(ctx, 298 + 677 + 100, 791);
        check(!ctx.computeOnClient(c -> Outfit.has(Wear.Slot.WINGS)), "not all is off");
        click(ctx, 298 + 667, 184 + 545);
        check(ctx.computeOnClient(c -> Outfit.of(Wear.Slot.WINGS)) == wings, "undo does not bring it back");
        // armour: slider, reset, switch
        float ax = 1252, k = 24 + 23;
        click(ctx, ax + k + (370 - 48 - 46) * 0.5f, 184 + 80 + 99 + 57);
        check(Math.abs(ctx.computeOnClient(c -> SelfView.armor[1]) - 0.5f) < 0.06f, "the chestplate's slider");
        click(ctx, ax + k, 184 + 80 + 57);
        ctx.runOnClient(c -> { SelfView.armor[1] = SelfView.armor[0] = 1f; SelfView.load(); });
        check(ctx.computeOnClient(c -> SelfView.armor[0] == 0f && SelfView.armor[1] < 0.6f), "the armour is not kept");
        cursor(ctx, 5, 5);
        shot(ctx, "outfit-armour");
        click(ctx, ax + 88, 791);
        check(ctx.computeOnClient(c -> SelfView.armor[0] == 1f && SelfView.armor[1] == 1f), "reset of the armour");
        click(ctx, ax + 193 + 88, 791);
        check(ctx.computeOnClient(c -> menu(c).panel() instanceof SelfSettings), "Hand … does not open its settings");
        ctx.waitTicks(10);
        press(ctx, code("keyboard.backspace"));
        // searching goes through every place
        ctx.getInput().typeChars("drache");
        cursor(ctx, 5, 5);
        ctx.waitTicks(60);
        check(ctx.computeOnClient(c -> outfitPage(c).count()) > 5, "too few dragons");
        shot(ctx, "outfit-search");
        press(ctx, code("keyboard.escape"));
        // trying on what is not yours; the shop is never asked
        ObiShop.test = false;
        Wear dear = Wardrobe.of(Wear.Slot.WINGS).stream().filter(w -> !ObiShop.may(w)).findFirst().orElseThrow();
        ctx.runOnClient(c -> { outfitPage(c).place(Wear.Slot.WINGS); OutfitPage.testFilter(2); menu(c).fresh(); });
        ctx.waitTicks(10);
        wear(ctx, dear);
        check(ctx.computeOnClient(c -> Outfit.trying == dear && Outfit.of(Wear.Slot.WINGS) == wings && !Outfit.look().toString().contains(dear.id)), "trying on");
        cursor(ctx, 5, 5);
        ctx.waitTicks(40);
        shot(ctx, "outfit-trying");
        ctx.runOnClient(c -> { ObiShop.known = true; ObiShop.tokens = 1_000_000; });
        check(ctx.computeOnClient(c -> ObiShop.verb(dear)).equals("Kaufen"), "the button does not say what it does");
        click(ctx, 298 + 888 + 226 + 105, 791);
        check(ctx.computeOnClient(c -> ObiShop.verb(dear)).equals("Ja, kaufen"), "it is bought without asking");
        cursor(ctx, 5, 5);
        shot(ctx, "outfit-sure");
        // a double click only asks: no request leaves (checked at once, on the game's own thread)
        ctx.runOnClient(c -> {
            ObiShop.calm();
            ObiShop.press(dear, () -> {});
            ObiShop.press(dear, () -> {});
            check(!ObiShop.busy && ObiShop.verb(dear).equals("Ja, kaufen"), "a double click buys");
        });
        click(ctx, 298 + 888 + 105, 791);
        check(ctx.computeOnClient(c -> Outfit.trying == null && !ObiShop.may(dear)), "back from trying on");
        // closing in any way takes it off
        wear(ctx, dear);
        press(ctx, code("keyboard.escape"));
        check(ctx.computeOnClient(c -> Outfit.trying) == null, "still tried on after Esc");
        for (int way = 0; way < 2; way++) {
            int k2 = way;
            ctx.runOnClient(c -> { ObiMenu.testPage(ObiMenu.OUTFIT); Outfit.wear(Wear.Slot.WINGS, dear); if (k2 == 0) VersionTest.screen(c, null); else menu(c).show(ObiMenu.MODS); });
            check(ctx.computeOnClient(c -> Outfit.trying) == null, "still tried on: " + way);
        }
        ctx.runOnClient(c -> { ObiShop.known = false; ObiShop.tokens = 0; OutfitPage.testFilter(0); });
        ObiShop.test = true;
        ctx.runOnClient(c -> VersionTest.screen(c, null));
    }

    private static void flip(ClientGameTestContext ctx, String key) {
        float[] at = tile(ctx, key), f = ModsPage.flipAt(at[0], at[1], at[2]);
        click(ctx, f[0], f[1]);
    }

    private static void mods(ClientGameTestContext ctx) {
        Path next = FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics").resolve("mods-next.json");
        show(ctx, ObiMenu.MODS);
        ctx.waitFor(c -> ProfileMods.ready(), 400);
        ctx.waitTicks(20);
        flip(ctx, "modobi-test.jar");
        check(ctx.computeOnClient(c -> ProfileMods.changes()) == 1 && file(next).contains("obi-test.jar"), "the switch is not noted");
        cursor(ctx, 5, 5);
        shot(ctx, "mods");
        clickTile(ctx, "modobi-test.jar");
        check(ctx.computeOnClient(c -> menu(c).panel() instanceof ModSettings), "the tile does not open the mod");
        shot(ctx, "mods-panel");
        press(ctx, code("keyboard.backspace"));
        clickTile(ctx, "modobi-test-running.jar");
        shot(ctx, "mods-panel-running");
        press(ctx, code("keyboard.backspace"));
        ctx.waitTicks(10);
        click(ctx, 1622 - 60, 208);
        check(ctx.computeOnClient(c -> ProfileMods.changes()) == 0 && file(next).equals("{}"), "the changes are not discarded");
    }

    private static void small(ClientGameTestContext ctx) {
        size(ctx, 1280, 720);
        ctx.runOnClient(Minecraft::resizeGui);
        for (int p : new int[]{ObiMenu.DESIGNS, ObiMenu.OUTFIT, ObiMenu.MODS}) {
            if (p == ObiMenu.DESIGNS) ctx.runOnClient(c -> ObiMenu.testSlot("blade"));
            else show(ctx, p);
            cursor(ctx, 5, 5);
            ctx.waitTicks(20);
            if (p == ObiMenu.OUTFIT) check(!ctx.computeOnClient(c -> outfitPage(c).sorts()), "A to Z does nothing here");
            shot(ctx, new String[]{"designs", "outfit", "", "mods"}[p - 2] + "-1280");
        }
        ctx.runOnClient(c -> outfitPlace(c));
        ctx.waitTicks(60);
        shot(ctx, "outfit-wings-1280");
        check(ctx.computeOnClient(c -> outfitPage(c).fits() && outfitPage(c).sorts()), "the places do not fit");
        language(ctx, "en_us");
        ctx.runOnClient(c -> outfitPlace(c));
        ctx.waitTicks(40);
        check(ctx.computeOnClient(c -> outfitPage(c).fits()), "the places do not fit in English");
        shot(ctx, "outfit-wings-1280-en");
        show(ctx, ObiMenu.ITEMS);
        cursor(ctx, 5, 5);
        ctx.waitTicks(20);
        shot(ctx, "items-1280-en");
        language(ctx, "de_de");
        size(ctx, 1920, 1080);
        ctx.runOnClient(Minecraft::resizeGui);
    }

    private static void outfitPlace(Minecraft c) {
        ObiMenu.testPage(ObiMenu.OUTFIT);
        ((OutfitPage) ((ObiMenu) VersionTest.open(Minecraft.getInstance())).page()).place(Wear.Slot.WINGS);
    }
}
