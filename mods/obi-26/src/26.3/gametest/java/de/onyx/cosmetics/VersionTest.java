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
    static Screen open(Minecraft c) { return c.gui.screen(); }
    static net.minecraft.client.Camera camera(Minecraft c) { return c.gameRenderer.mainCamera(); }
    static boolean hudHidden(Minecraft c) { return c.gui.hud.isHidden(); }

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

    /** Dev-only (ONYX_BENCH=1): no FPS limit, so a scene shows what it really costs. */
    static void unlimited(Minecraft c) { c.options.enableVsync().set(false); c.options.framerateLimit().set(260); c.options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.MINIMIZED); }

    /** Dev-only (ONYX_BENCH=1): average FPS of a scene, and how long the slowest frames took (a stutter shows there). */
    private static void bench(ClientGameTestContext ctx, String scene) {
        if (!"1".equals(System.getenv("ONYX_BENCH"))) return;
        ctx.runOnClient(VersionTest::unlimited);
        ctx.waitTicks(60);
        var gaps = new java.util.ArrayList<Double>();
        var run = new java.util.concurrent.atomic.AtomicBoolean(true);
        Thread t = new Thread(() -> {
            Minecraft c = Minecraft.getInstance();
            while (run.get()) {
                long a = System.nanoTime();
                c.submit(() -> {}).join(); // runs once per frame, so a long frame is a long wait
                gaps.add((System.nanoTime() - a) / 1e6);
            }
        }, "OBI bench");
        t.setDaemon(true);
        t.start();
        double sum = 0;
        for (int i = 0; i < 6; i++) { ctx.waitTicks(20); sum += ctx.computeOnClient(c -> c.getFps()); }
        run.set(false);
        try { t.join(5000); } catch (InterruptedException e) { throw new RuntimeException(e); }
        gaps.sort(Double::compare);
        System.out.println(String.format(java.util.Locale.ROOT, "[OBI-BENCH] %-12s %6.0f fps  p99 %6.1f ms  max %6.1f ms", scene, sum / 6, gaps.get((int) (gaps.size() * 0.99)), gaps.get(gaps.size() - 1)));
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
            bench(ctx, "shaders-" + n);
            // text over a shader pack (it once turned into dots): chat and the pause menu
            ctx.runOnClient(c -> c.gui.chatListener().handleSystemMessage(net.minecraft.network.chat.Component.literal("OBI text test: The quick brown fox 0123456789"), false));
            shot(ctx, 10, "11-text-shaders-" + n);
            ctx.runOnClient(c -> screen(c, new PauseScreen(true)));
            shot(ctx, 30, "11-pause-shaders-" + n++);
            ctx.runOnClient(c -> screen(c, null));
        }
    }

    /** Every item in an own design: are all textures painted, does this version accept the pack, how does it look? */
    private static void items(ClientGameTestContext ctx, java.util.function.Consumer<String> run) {
        ctx.runOnClient(c -> {
            screen(c, null);
            for (ItemDesigns.Slot s : ItemDesigns.SLOTS) ItemDesigns.choose(s, new ItemDesigns.Design(ItemDesigns.styles(s).get(0).id(), 0xFF2050, 0x20D0FF, false));
        });
        ctx.waitTicks(20);
        ctx.waitFor(c -> !loading(c), 2400);
        ctx.runOnClient(c -> {
            var packs = c.getResourcePackRepository();
            packs.reload();
            var p = packs.getPack("file/OBI-Designs");
            System.out.println("[OBI-TEST] " + (p != null && p.getCompatibility().isCompatible() ? "pack accepted" : "FAILED: this version does not accept the pack"));
        });
        for (String k : new String[]{"time set 6000", "item replace entity @p armor.head with minecraft:diamond_helmet", "item replace entity @p armor.chest with minecraft:diamond_chestplate", "item replace entity @p armor.legs with minecraft:diamond_leggings",
            "item replace entity @p weapon.mainhand with minecraft:trident", "item replace entity @p weapon.offhand with minecraft:shield"}) run.accept(k);
        shot(ctx, 40, "13-items-hand");
        ctx.runOnClient(c -> c.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        shot(ctx, 20, "13-items-worn");
        run.accept("item replace entity @p armor.chest with minecraft:elytra");
        ctx.runOnClient(c -> c.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        shot(ctx, 20, "13-items-elytra");
        ctx.runOnClient(c -> { c.options.setCameraType(CameraType.FIRST_PERSON); ObiMenu.testPage(4); });
        shot(ctx, 60, "13-items-menu");
        ctx.runOnClient(c -> {
            for (ItemDesigns.Slot s : ItemDesigns.SLOTS) ItemDesigns.choose(s, null);
            screen(c, null);
        });
        ctx.waitTicks(20);
        ctx.waitFor(c -> !loading(c), 2400);
    }

    @Override
    public void runTest(ClientGameTestContext ctx) {
        String only = System.getenv("ONYX_ONLY");
        if (only != null && !only.isEmpty() && !only.equals("version")) return;
        ctx.runOnClient(c -> c.options.framerateLimit().set(60));
        menuOn(ctx);
        ctx.runOnClient(c -> screen(c, new TitleScreen()));
        shot(ctx, 120, "01-home");
        bench(ctx, "home");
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
                if (p == 0) bench(ctx, "menu");
            }
            ctx.runOnClient(c -> ObiMenu.testDetail(SelfView.ID));
            shot(ctx, 20, "09-self-page");
            ctx.runOnClient(c -> screen(c, new PauseScreen(true)));
            shot(ctx, 40, "10-pause");
            bench(ctx, "pause");
            ctx.runOnClient(c -> screen(c, null));
            String sky = "{\"version\":2,\"zenith\":\"050a1f\",\"mid\":\"0d1b45\",\"horizon\":\"1e3a6e\",\"fog\":\"142847\",\"dark\":true,\"aurora\":1.0,\"auroraA\":\"2fe07a\",\"auroraB\":\"b03fe0\",\"stars\":1,\"sun\":false,\"moon\":true,\"clouds\":false,\"layers\":[{\"type\":\"strands\",\"color\":\"ffffff\",\"color2\":\"ffffff\",\"scale\":1,\"speed\":1,\"strength\":0.9}]}";
            s.runCommand("time set 18000");
            s.runCommand("tp @p 0 120 0 180 -22");
            ctx.runOnClient(c -> SkyConfig.current = SkyConfig.parse(sky));
            shot(ctx, 30, "11-sky");
            // the same night scene: only Minecraft, with the OBI sky, with sky and every effect
            var all = Visuals.current;
            var ownSky = SkyConfig.current;
            ctx.runOnClient(c -> { Visuals.current = null; SkyConfig.current = null; });
            bench(ctx, "minecraft");
            ctx.runOnClient(c -> SkyConfig.current = ownSky);
            bench(ctx, "sky");
            ctx.runOnClient(c -> Visuals.current = all);
            bench(ctx, "sky+effects");
            shaders(ctx);
            ctx.runOnClient(c -> { SkyConfig.current = null; });
            items(ctx, s::runCommand);
        }
        ctx.runOnClient(c -> screen(c, new TitleScreen()));
        shot(ctx, 120, "12-home-again");
    }
}
