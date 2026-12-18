package de.onyx.cosmetics;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;

/** Dev-only: walks through every OBI design once in this Minecraft version and takes pictures. */
public class VersionTest implements FabricClientGameTest {
    static void screen(Minecraft c, Screen s) { c.gui.setScreen(s); }
    static boolean loading(Minecraft c) { return c.gui.overlay() != null; }

    private static void menuOn(ClientGameTestContext ctx) {
        ctx.runOnClient(c -> {
            Visuals.raw = com.google.gson.JsonParser.parseString("{\"version\":1,\"menu\":{\"on\":true}}").getAsJsonObject();
            Visuals.current = Visuals.withSwitches();
        });
    }

    private static void shot(ClientGameTestContext ctx, int ticks, String name) {
        ctx.waitTicks(ticks);
        ctx.takeScreenshot(name);
        System.out.println("[OBI-TEST] " + name);
    }

    /** The own sky with Iris and a shader pack (-Pextra with Sodium and Iris, ONYX_SHADERS = zips separated by ;). */
    private static void shaders(ClientGameTestContext ctx) {
        String packs = System.getenv("ONYX_SHADERS");
        if (packs == null || packs.isEmpty() || !net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("iris")) return;
        int n = 0;
        for (String p : packs.split(";")) {
            try {
                var zip = java.nio.file.Path.of(p);
                var dir = java.nio.file.Files.createDirectories(net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("shaderpacks"));
                java.nio.file.Files.copy(zip, dir.resolve(zip.getFileName()), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                java.nio.file.Files.writeString(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("iris.properties"), "enableShaders=true\nshaderPack=" + zip.getFileName() + "\n");
            } catch (java.io.IOException e) { throw new RuntimeException(e); }
            ctx.runOnClient(c -> {
                try { Class.forName("net.irisshaders.iris.Iris").getMethod("reload").invoke(null); } catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
            });
            shot(ctx, 80, "11-sky-shaders-" + n);
            // text over a shader pack (it once turned into dots): chat and the pause menu
            ctx.runOnClient(c -> c.gui.chatListener().handleSystemMessage(net.minecraft.network.chat.Component.literal("OBI text test: The quick brown fox 0123456789"), false));
            shot(ctx, 10, "11-text-shaders-" + n);
            ctx.runOnClient(c -> screen(c, new PauseScreen(true)));
            shot(ctx, 30, "11-pause-shaders-" + n++);
            ctx.runOnClient(c -> screen(c, null));
        }
    }

    @Override
    public void runTest(ClientGameTestContext ctx) {
        ctx.runOnClient(c -> c.options.framerateLimit().set(60));
        menuOn(ctx);
        ctx.runOnClient(c -> screen(c, new TitleScreen()));
        shot(ctx, 120, "01-home");
        String pack = System.getenv("ONYX_TEST_PACK");
        if (pack != null) ctx.runOnClient(c -> {
            var src = java.nio.file.Path.of(pack);
            var dst = c.getResourcePackDirectory().resolve("OBI-Designs");
            try (var walk = java.nio.file.Files.walk(src)) {
                for (var p : walk.toList()) {
                    var t = dst.resolve(src.relativize(p).toString());
                    if (java.nio.file.Files.isDirectory(p)) java.nio.file.Files.createDirectories(t);
                    else java.nio.file.Files.copy(p, t, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (java.io.IOException e) { throw new RuntimeException(e); }
            var packs = c.getResourcePackRepository();
            packs.reload();
            System.out.println("[OBI-TEST] pack " + packs.getAvailableIds() + " -> " + packs.addPack("file/OBI-Designs"));
            c.reloadResourcePacks();
        });
        shot(ctx, 4, "02-reload");
        ctx.waitFor(c -> !loading(c), 2400);
        try (var world = ctx.worldBuilder().create()) {
            var s = world.getServer();
            for (String k : new String[]{"time set 6000", "gamemode creative @a", "fill -4 119 -4 4 119 4 minecraft:stone", "setblock 0 120 3 minecraft:stone", "tp @p 0 120 0 0 25",
                "item replace entity @p armor.chest with minecraft:diamond_chestplate[minecraft:trim={pattern:\"minecraft:silence\",material:\"minecraft:gold\"},minecraft:enchantments={\"minecraft:protection\":4}]",
                "item replace entity @p armor.legs with minecraft:diamond_leggings", "item replace entity @p weapon.mainhand with minecraft:diamond_sword", "item replace entity @p hotbar.1 with minecraft:totem_of_undying"}) s.runCommand(k);
            Visuals.raw = com.google.gson.JsonParser.parseString("{\"version\":1,\"crosshair\":{\"style\":\"circle\",\"smooth\":true},\"outline\":{\"on\":true,\"width\":5},\"wings\":{\"on\":true},\"jump\":{\"on\":true},\"steps\":{\"on\":true},\"menu\":{\"on\":true}}").getAsJsonObject();
            Visuals.current = Visuals.withSwitches();
            shot(ctx, 60, "03-hud-sword-outline");
            ctx.getInput().holdKeyFor(o -> o.keyJump, 3);
            shot(ctx, 9, "04-jump");
            s.runCommand("tp @p 0 120 0 0 70");
            shot(ctx, 20, "04a-down");
            ctx.getInput().holdKeyFor(o -> o.keyJump, 2);
            shot(ctx, 4, "04b-ground");
            shot(ctx, 8, "04c-ground");
            s.runCommand("tp @p 0 120 0 0 25");
            ctx.waitTicks(20);
            ctx.getInput().pressKey(o -> o.keyAttack);
            shot(ctx, 2, "05-swing");
            ctx.runOnClient(c -> { c.options.setCameraType(CameraType.THIRD_PERSON_BACK); ObiMenu.set(SelfView.ID, true); });
            shot(ctx, 30, "06-wings-armor");
            ctx.runOnClient(c -> { java.util.Arrays.fill(SelfView.armor, 0.4f); c.options.setCameraType(CameraType.THIRD_PERSON_FRONT); });
            shot(ctx, 20, "07-armor-40");
            ctx.runOnClient(c -> { SelfView.reset(); c.options.setCameraType(CameraType.FIRST_PERSON); });
            for (int p : new int[]{0, 1, 2, 3, 4, 5}) {
                ctx.runOnClient(c -> ObiMenu.testPage(p));
                shot(ctx, 40, "08-menu-" + p);
            }
            ctx.runOnClient(c -> ObiMenu.testDetail(SelfView.ID));
            shot(ctx, 20, "09-self-page");
            ctx.runOnClient(c -> screen(c, new PauseScreen(true)));
            shot(ctx, 40, "10-pause");
            ctx.runOnClient(c -> screen(c, null));
            String sky = "{\"version\":2,\"zenith\":\"050a1f\",\"mid\":\"0d1b45\",\"horizon\":\"1e3a6e\",\"fog\":\"142847\",\"dark\":true,\"aurora\":1.0,\"auroraA\":\"2fe07a\",\"auroraB\":\"b03fe0\",\"stars\":1,\"sun\":false,\"moon\":true,\"clouds\":false,\"layers\":[{\"type\":\"strands\",\"color\":\"ffffff\",\"color2\":\"ffffff\",\"scale\":1,\"speed\":1,\"strength\":0.9}]}";
            s.runCommand("time set 18000");
            s.runCommand("tp @p 0 120 0 180 -22");
            ctx.runOnClient(c -> SkyConfig.current = SkyConfig.parse(sky));
            shot(ctx, 30, "11-sky");
            shaders(ctx);
            ctx.runOnClient(c -> { SkyConfig.current = null; });
        }
        ctx.runOnClient(c -> screen(c, new TitleScreen()));
        shot(ctx, 120, "12-home-again");
    }
}
