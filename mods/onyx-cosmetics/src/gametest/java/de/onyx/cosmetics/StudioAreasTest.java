package de.onyx.cosmetics;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.option.Perspective;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

/**
 * Dev-only check of the 0.0.10 Studio areas in the real game (run with ONYX_ONLY=studio): the graphics
 * preset written into options.txt, an own pixel crosshair, northern lights colored left to right, a
 * cape with an own motif and a free-form AI model (banana) held as a sword. Saves screenshots and
 * studio-check.txt with what the game actually loaded.
 */
public class StudioAreasTest implements FabricClientGameTest {
    private static final String CROSSHAIR;

    static {
        // 15×15 ring with a dot, like an AI pixel crosshair
        StringBuilder rows = new StringBuilder();
        for (int y = 0; y < 15; y++) {
            StringBuilder r = new StringBuilder();
            for (int x = 0; x < 15; x++) {
                double d = Math.hypot(x - 7, y - 7);
                r.append(d < 1 ? '3' : Math.abs(d - 5.5) < 0.75 ? '1' : Math.abs(d - 5.5) < 1.25 ? '2' : '.');
            }
            rows.append(y == 0 ? "" : ",").append('"').append(r).append('"');
        }
        CROSSHAIR = "{\"version\":1,\"crosshair\":{\"style\":\"pixel\",\"pixels\":[" + rows + "],\"palette\":[\"ff4fd8\",\"7a2a6b\",\"ffffff\",\"000000\"]}}";
    }

    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"studio".equals(System.getenv("ONYX_ONLY"))) return;
        StringBuilder report = new StringBuilder();
        // 1. preset: what the game read from options.txt (written by the launcher's preset.rs before start)
        ctx.runOnClient(c -> {
            var o = c.options;
            report.append("viewDistance=").append(o.getViewDistance().getValue())
                    .append(" simulationDistance=").append(o.getSimulationDistance().getValue())
                    .append(" graphicsPreset=").append(o.getPreset().getValue())
                    .append(" cutoutLeaves=").append(o.getCutoutLeaves().getValue())
                    .append(" weatherRadius=").append(o.getWeatherRadius().getValue())
                    .append(" particles=").append(o.getParticles().getValue())
                    .append(" clouds=").append(o.getCloudRenderMode().getValue())
                    .append(" shadows=").append(o.getEntityShadows().getValue())
                    .append(" ao=").append(o.getAo().getValue())
                    .append(" fov=").append(o.getFov().getValue())
                    .append(" maxFps=").append(o.getMaxFps().getValue())
                    .append(" vsync=").append(o.getEnableVsync().getValue())
                    .append(" bobView=").append(o.getBobView().getValue())
                    .append(" gamma=").append(o.getGamma().getValue()).append('\n');
        });
        try (var world = ctx.worldBuilder().create()) {
            var server = world.getServer();
            server.runCommand("gamerule doDaylightCycle false");
            server.runCommand("gamerule doWeatherCycle false");
            server.runCommand("gamemode creative @a");
            server.runCommand("weather clear");
            server.runCommand("fill -4 119 -4 4 119 4 minecraft:stone");
            server.runCommand("setblock 0 120 2 minecraft:stone");
            ctx.runOnClient(c -> {
                String src = System.getenv("ONYX_TEST_PACK");
                if (src == null) return;
                var dst = c.getResourcePackDir().resolve("OBI-Designs");
                try (var walk = java.nio.file.Files.walk(java.nio.file.Path.of(src))) {
                    for (var p : walk.toList()) {
                        var t = dst.resolve(java.nio.file.Path.of(src).relativize(p).toString());
                        if (java.nio.file.Files.isDirectory(p)) java.nio.file.Files.createDirectories(t);
                        else java.nio.file.Files.copy(p, t, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    }
                    String cape = System.getenv("ONYX_TEST_CAPE");
                    if (cape != null) {
                        var t = dst.resolve("assets/obi/textures/entity/cape.png");
                        java.nio.file.Files.createDirectories(t.getParent());
                        java.nio.file.Files.copy(java.nio.file.Path.of(cape), t, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    }
                } catch (java.io.IOException e) {
                    throw new RuntimeException(e);
                }
                var packs = c.getResourcePackManager();
                packs.scanPacks();
                if (packs.hasProfile("file/OBI-Designs")) packs.enable("file/OBI-Designs");
            });
            ctx.runOnClient(c -> c.reloadResources());
            ctx.waitFor(c -> c.getOverlay() == null);

            // 2. own pixel crosshair
            server.runCommand("time set 6000");
            server.runCommand("tp @p 0 120 0 0 20");
            Visuals.current = Visuals.parse(CROSSHAIR);
            ctx.runOnClient(c -> report.append("crosshair=").append(Visuals.current.crosshair).append(" pixels=").append(Visuals.current.crosshairPixelSize).append('\n'));
            ctx.waitTicks(20);
            ctx.takeScreenshot("studio-01-pixel-crosshair");

            // 3. northern lights: bottom-to-top (old) and left-to-right (new), looking north
            String sky = "{\"version\":2,\"zenith\":\"050a1f\",\"mid\":\"0d1b45\",\"horizon\":\"1e3a6e\",\"fog\":\"142847\",\"dark\":true,\"aurora\":1.0,"
                    + "\"auroraA\":\"2fe07a\",\"auroraB\":\"b03fe0\",\"stars\":1,\"sun\":false,\"moon\":true,\"clouds\":false";
            Visuals.current = null;
            server.runCommand("time set 18000");
            server.runCommand("tp @p 0 120 0 180 -22");
            SkyConfig.current = SkyConfig.parse(sky + "}");
            ctx.waitTicks(15);
            ctx.takeScreenshot("studio-02-aurora-up");
            SkyConfig.current = SkyConfig.parse(sky + ",\"auroraAcross\":true}");
            ctx.runOnClient(c -> report.append("auroraAcross=").append(SkyConfig.current.auroraAcross()).append('\n'));
            ctx.waitTicks(15);
            ctx.takeScreenshot("studio-03-aurora-across");
            SkyConfig.current = null;

            // 4. cape with own motif (texture from the pack), seen from behind
            server.runCommand("time set 6000");
            server.runCommand("tp @p 0 120 0 0 10");
            Visuals.current = Visuals.parse("{\"version\":1,\"cape\":{\"on\":true}}");
            ctx.runOnClient(c -> c.options.setPerspective(Perspective.THIRD_PERSON_BACK));
            ctx.waitTicks(20);
            ctx.takeScreenshot("studio-04-cape-back");
            ctx.runOnClient(c -> c.options.setPerspective(Perspective.FIRST_PERSON));
            Visuals.current = null;

            // 5. free-form AI model: the banana on the stone sword
            server.runCommand("tp @p 0 120 0 0 0");
            server.runOnServer(s -> s.getPlayerManager().getPlayerList().forEach(p -> p.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, new ItemStack(Items.STONE_SWORD))));
            ctx.waitTicks(50);
            ctx.takeScreenshot("studio-05-banana-first-person");
            ctx.runOnClient(c -> c.options.setPerspective(Perspective.THIRD_PERSON_FRONT));
            ctx.waitTicks(10);
            ctx.takeScreenshot("studio-06-banana-third-person");
            ctx.runOnClient(c -> c.options.setPerspective(Perspective.FIRST_PERSON));
        }
        System.out.println("[OBI-STUDIO]\n" + report);
        ctx.runOnClient(c -> {
            try {
                java.nio.file.Files.writeString(c.runDirectory.toPath().resolve("studio-check.txt"), report.toString());
            } catch (java.io.IOException e) {
                throw new RuntimeException(e);
            }
        });
    }
}
