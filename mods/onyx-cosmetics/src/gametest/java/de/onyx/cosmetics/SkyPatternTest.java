package de.onyx.cosmetics;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** Dev-only check (run with ONYX_ONLY=pattern): every moving sky pattern in the game, a picture and its fps against the plain sky. */
public class SkyPatternTest implements FabricClientGameTest {
    private static String layer(String type) {
        return "{\"type\":\"" + type + "\",\"color\":\"2060ff\",\"color2\":\"c8e0ff\",\"scale\":1,\"speed\":1,\"strength\":1}";
    }

    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"pattern".equals(System.getenv("ONYX_ONLY"))) return;
        try (var world = ctx.worldBuilder().create()) {
            var server = world.getServer();
            server.runCommand("gamerule doDaylightCycle false");
            server.runCommand("gamerule doWeatherCycle false");
            server.runCommand("gamemode creative @a");
            server.runCommand("weather clear");
            server.runCommand("time set 18000");
            server.runCommand("fill -4 119 -4 4 119 4 minecraft:stone");
            server.runCommand("tp @p 0 120 0 180 -30");
            ctx.runOnClient(c -> {
                c.options.getEnableVsync().setValue(false);
                c.options.getMaxFps().setValue(260);
                c.options.getInactivityFpsLimit().setValue(net.minecraft.client.option.InactivityFpsLimit.MINIMIZED);
            });
            ctx.waitTicks(100);
            var out = new StringBuilder();
            var all = new java.util.ArrayList<String>();
            all.add("");
            for (String p : SkyConfig.PATTERNS) all.add(layer(p));
            all.add(layer("cells") + "," + layer("smoke"));
            all.add("");
            for (int i = 0; i < all.size(); i++) {
                SkyConfig.current = SkyConfig.parse("{\"version\":2,\"zenith\":\"020206\",\"mid\":\"050818\",\"horizon\":\"0a1030\",\"fog\":\"050818\",\"dark\":true,"
                        + "\"aurora\":0,\"stars\":0,\"sun\":false,\"moon\":false,\"clouds\":false,\"layers\":[" + all.get(i) + "]}");
                ctx.waitTicks(30);
                double sum = 0;
                for (int k = 0; k < 3; k++) {
                    ctx.waitTicks(20);
                    sum += ctx.computeOnClient(c -> c.getCurrentFps());
                }
                String name = i == 0 || i == all.size() - 1 ? "plain" : i <= SkyConfig.PATTERNS.size() ? SkyConfig.PATTERNS.get(i - 1) : "cells+smoke";
                out.append(name).append(' ').append(Math.round(sum / 3)).append(" fps\n");
                ctx.takeScreenshot("pattern-" + (i < 10 ? "0" : "") + i + "-" + name);
            }
            SkyConfig.current = null;
            ctx.runOnClient(c -> {
                try {
                    java.nio.file.Files.writeString(c.runDirectory.toPath().resolve("obi-pattern.txt"), out.toString());
                } catch (java.io.IOException e) {
                    throw new RuntimeException(e);
                }
            });
        }
    }
}