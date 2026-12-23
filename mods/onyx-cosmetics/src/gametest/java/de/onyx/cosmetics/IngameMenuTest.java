package de.onyx.cosmetics;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** Dev-only check (run with ONYX_ONLY=menu): the OBI menu in-game (cards, sky, designs) and its pause-menu button. */
public class IngameMenuTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"menu".equals(System.getenv("ONYX_ONLY"))) return;
        modFile();
        ctx.runOnClient(c -> c.options.getMaxFps().setValue(40));
        try (var world = ctx.worldBuilder().create()) {
            var server = world.getServer();
            server.runCommand("gamerule doDaylightCycle false");
            server.runCommand("time set 6000");
            // as if the launcher had set these up: crosshair, outline, wings, jump circles
            Visuals.raw = com.google.gson.JsonParser.parseString("{\"version\":1,\"crosshair\":{\"style\":\"circle\",\"smooth\":true},\"outline\":{\"on\":true},\"wings\":{\"on\":true},\"jump\":{\"on\":true},\"menu\":{\"on\":true}}").getAsJsonObject();
            Visuals.current = Visuals.withSwitches();
            ctx.waitTicks(20);
            ctx.runOnClient(c -> c.setScreen(new ObiMenu(null)));
            ctx.waitTicks(10);
            ctx.takeScreenshot("round15-menu-mods");
            ctx.runOnClient(c -> ObiMenu.set("outline", false));
            ctx.waitTicks(3);
            ctx.takeScreenshot("round15-menu-outline-off");
            if (Visuals.current.outline) throw new AssertionError("outline should be off after the in-game switch");
            ctx.runOnClient(c -> ObiMenu.set("outline", true));
            if (!Visuals.current.outline) throw new AssertionError("outline should be back on");
            ctx.runOnClient(c -> ObiMenu.testPage(1));
            ctx.waitTicks(5);
            ctx.takeScreenshot("round15-menu-sky");
            ctx.runOnClient(c -> ObiMenu.testPage(2));
            ctx.waitTicks(5);
            ctx.takeScreenshot("round15-menu-designs");
            ctx.runOnClient(c -> ObiMenu.testDetail("outline"));
            ctx.waitTicks(8);
            ctx.takeScreenshot("round15-menu-detail");
            ctx.runOnClient(c -> ObiMenu.testPage(0));
            ctx.waitTicks(2);
            ctx.takeScreenshot("round15-menu-opening");
            ctx.runOnClient(c -> c.setScreen(new net.minecraft.client.gui.screen.GameMenuScreen(true)));
            ctx.waitTicks(10);
            ctx.takeScreenshot("round15-pause");
            ctx.runOnClient(c -> c.setScreen(null));
            Visuals.raw = null;
            Visuals.current = null;
            items(ctx, server);
        }
    }

    /** Item designs and the mods of the profile. */
    private static void items(ClientGameTestContext ctx, net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server) {
        ctx.runOnClient(c -> ObiMenu.testPage(4));
        ctx.waitTicks(60);
        ctx.takeScreenshot("items-free");
        ctx.runOnClient(c -> {
            // everybody may use them, without any account
            ItemDesigns.choose(ItemDesigns.slot("totem"), new ItemDesigns.Design("neon", 0xff2fd6, 0x00e5ff, true));
            if (ItemDesigns.of("totem") == null) throw new AssertionError("item designs are free");
            ObiMenu.testItem("crystal");
        });
        ctx.waitTicks(40);
        ctx.takeScreenshot("items-crystal");
        ctx.runOnClient(c -> ObiMenu.testItem("obsidian"));
        ctx.waitTicks(60);
        ctx.takeScreenshot("items-obsidian");
        ctx.runOnClient(c -> {
            int n = 0;
            for (ItemDesigns.Slot s : ItemDesigns.SLOTS) {
                var st = ItemDesigns.styles(s);
                var p = ItemDesigns.PALETTES.get(n * 5 % ItemDesigns.PALETTES.size());
                ItemDesigns.choose(s, new ItemDesigns.Design(st.get(n++ % st.size()).id(), p.c1(), p.c2(), true));
            }
            ItemDesigns.choose(ItemDesigns.slot("obsidian"), new ItemDesigns.Design("e_heart", 0xa855f7, 0x22d3ee, true));
            ItemDesigns.choose(ItemDesigns.slot("glowstone"), new ItemDesigns.Design("galaxy", 0x2563eb, 0xff2fd6, true));
            ItemDesigns.choose(ItemDesigns.slot("hearts"), new ItemDesigns.Design("classic", 0x10b981, 0xd9f99d, false));
            ObiMenu.testPage(4);
        });
        ctx.waitTicks(40);
        ctx.takeScreenshot("items-chosen");
        ctx.runOnClient(c -> c.setScreen(null));
        ctx.waitTicks(10);
        ctx.waitFor(c -> c.getOverlay() == null, 1200);
        for (String s : new String[]{"gamemode creative @a", "tp @a 0.5 -60 0.5 0 12", "fill -4 -60 4 4 -60 4 obsidian", "setblock -3 -59 4 respawn_anchor[charges=4]", "setblock -2 -59 4 glowstone", "setblock -1 -59 4 crying_obsidian", "setblock 2 -59 4 tnt", "setblock 3 -59 4 ender_chest", "setblock 4 -59 4 anvil", "setblock 1 -59 4 cobweb", "summon end_crystal 0.5 -59 4.5", "item replace entity @a hotbar.0 with totem_of_undying", "item replace entity @a hotbar.1 with end_crystal", "item replace entity @a hotbar.2 with obsidian", "item replace entity @a hotbar.3 with respawn_anchor", "item replace entity @a hotbar.4 with golden_apple 64", "item replace entity @a hotbar.5 with ender_pearl 16", "item replace entity @a hotbar.6 with experience_bottle 64", "item replace entity @a hotbar.7 with elytra", "item replace entity @a hotbar.8 with netherite_chestplate", "item replace entity @a weapon.offhand with shield", "gamemode survival @a"}) server.runCommand(s);
        ctx.waitTicks(60);
        ctx.takeScreenshot("items-world");
        ctx.runOnClient(c -> ObiMenu.testPage(5));
        ctx.waitTicks(20);
        ctx.takeScreenshot("mods-list");
        ctx.runOnClient(c -> {
            var m = ProfileMods.list().stream().filter(x -> x.id().equals("obi-test")).findFirst().orElseThrow(() -> new AssertionError("test mod not found"));
            ProfileMods.set(m, true);
            if (!ProfileMods.changed(m)) throw new AssertionError("mod should be on from the next start");
            ProfileMods.set(m, false);
            if (ProfileMods.changed(m)) throw new AssertionError("mod should be as before");
            ObiMenu.testMod();
        });
        ctx.waitTicks(15);
        ctx.takeScreenshot("mods-page");
        ctx.runOnClient(c -> {
            for (ItemDesigns.Slot s : ItemDesigns.SLOTS) ItemDesigns.choose(s, null);
            c.setScreen(null);
        });
        ctx.waitTicks(10);
        ctx.waitFor(c -> c.getOverlay() == null, 1200);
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
            try (var z = new java.util.zip.ZipOutputStream(java.nio.file.Files.newOutputStream(f)); var in = IngameMenuTest.class.getResourceAsStream("/assets/obi/textures/gui/icon/crown.png")) {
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
