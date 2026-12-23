package de.onyx.cosmetics;

import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Dev-only check (ONYX_ONLY=shadersky, -Pextra with Sodium and Iris, ONYX_IMG = dir with sky.json and skies.json as the launcher writes
 * them, ONYX_SHADERS = shader pack zips separated by ;): the sky alone, picked in the OBI menu, and with each shader pack.
 */
public class ShaderSkyTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"shadersky".equals(System.getenv("ONYX_ONLY"))) return;
        Path from = Path.of(System.getenv("ONYX_IMG")), game = FabricLoader.getInstance().getGameDir();
        Path cfg = FabricLoader.getInstance().getConfigDir();
        try (var world = ctx.worldBuilder().create()) {
            var server = world.getServer();
            for (String cmd : new String[]{"gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "gamemode creative @a", "weather clear", "time set 6000",
                    "fill -4 119 -4 4 119 4 minecraft:stone", "fill -3 120 5 3 123 5 minecraft:glass", "setblock -3 120 4 minecraft:oak_leaves", "fill -20 118 -20 20 118 20 minecraft:water", "tp @p 0 120 0 0 -20"})
                server.runCommand(cmd);
            ctx.waitTicks(60);
            Files.createDirectories(cfg.resolve("obi-cosmetics/library"));
            Files.copy(from.resolve("skies.json"), cfg.resolve("obi-cosmetics/library/skies.json"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            int n = 0;
            ctx.runOnClient(c -> SkyStore.start());
            for (SkyStore.Look sky : ctx.computeOnClient(c -> SkyStore.list())) {
                if (!sky.key().startsWith("sky:")) continue;
                ctx.runOnClient(c -> SkyStore.pick(sky.key()));
                ctx.waitTicks(20);
                ctx.takeScreenshot("shadersky-pick-" + n++);
            }
            Files.createDirectories(game.resolve("shaderpacks"));
            String packs = System.getenv("ONYX_SHADERS");
            for (String p : packs == null ? new String[0] : packs.split(";")) {
                Path zip = Path.of(p);
                Files.copy(zip, game.resolve("shaderpacks").resolve(zip.getFileName()), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                Files.writeString(cfg.resolve("iris.properties"), "enableShaders=true\nshaderPack=" + zip.getFileName() + "\n");
                ctx.runOnClient(c -> {
                    try {
                        Class.forName("net.irisshaders.iris.Iris").getMethod("reload").invoke(null);
                    } catch (ReflectiveOperationException e) {
                        throw new RuntimeException(e);
                    }
                });
                String name = zip.getFileName().toString().replaceAll("[^A-Za-z0-9]", "").toLowerCase().substring(0, 8);
                for (int yaw : new int[]{0, 180}) {
                    for (String time : new String[]{"6000", "18000"}) {
                        server.runCommand("time set " + time);
                        server.runCommand("tp @p 0 120 0 " + yaw + " " + (yaw == 0 ? -20 : 5));
                        ctx.waitTicks(60);
                        ctx.takeScreenshot("shadersky-" + name + "-" + yaw + "-" + time);
                    }
                }
                ctx.runOnClient(c -> SkyConfig.current = null);
                ctx.waitTicks(20);
                ctx.takeScreenshot("shadersky-" + name + "-without");
                ctx.runOnClient(c -> SkyStore.apply());
            }
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
    }
}
