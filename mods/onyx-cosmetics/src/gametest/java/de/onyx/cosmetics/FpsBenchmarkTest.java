package de.onyx.cosmetics;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * Dev-only frame-time benchmark (run with ONYX_ONLY=bench): the same night scene in third person,
 * once vanilla, once with the full OBI sky, once with sky plus every player effect. The client gametest
 * runs ticks in real time; with vsync off and no fps cap, the measured fps shows the cost of a frame. Rounds alternate to
 * even out warm-up and background noise; the median of each scene is written to obi-bench.txt.
 */
public class FpsBenchmarkTest implements FabricClientGameTest {
    private static final String SKY = "{\"version\":2,\"zenith\":\"050a1f\",\"mid\":\"0d1b45\",\"horizon\":\"1e3a6e\",\"fog\":\"142847\",\"dark\":true,"
            + "\"aurora\":1.0,\"auroraA\":\"3fae4f\",\"auroraB\":\"7a3fd1\",\"stars\":1,\"milkyway\":true,\"sun\":false,\"moon\":true,\"clouds\":true,"
            + "\"nebula\":true,\"planets\":true,\"meteors\":3}";
    private static final String FX = "{\"version\":1,\"crosshair\":{\"style\":\"cross_dot\",\"color\":\"ff4fd8\",\"size\":6,\"gap\":3,\"thickness\":2,\"outline\":true},"
            + "\"outline\":{\"on\":true,\"color\":\"8b5cf6\",\"width\":5,\"pulse\":true,\"rainbow\":true},"
            + "\"swing\":{\"style\":\"smooth\",\"speed\":0.7,\"scale\":0.85,\"x\":0,\"y\":0,\"noEquipDip\":true},\"cape\":{\"on\":true},"
            + "\"jump\":{\"on\":true,\"color\":\"b07cf0\",\"size\":1.2,\"double\":true},\"steps\":{\"on\":true,\"color\":\"4fe3e0\",\"fade\":3},"
            + "\"wings\":{\"on\":true,\"style\":\"feather\",\"a\":\"f2f2f2\",\"b\":\"7cc6f5\",\"size\":1},"
            + "\"crown\":{\"on\":true,\"style\":\"crown\",\"color\":\"f2c33d\",\"gem\":\"d23a3a\"},\"skin\":{\"on\":true,\"slim\":false}}";

    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"bench".equals(System.getenv("ONYX_ONLY"))) return;
        int ticks = Integer.parseInt(System.getenv().getOrDefault("ONYX_BENCH_TICKS", "300"));
        int rounds = Integer.parseInt(System.getenv().getOrDefault("ONYX_BENCH_ROUNDS", "3"));
        try (var world = ctx.worldBuilder().create()) {
            var server = world.getServer();
            server.runCommand("gamerule doDaylightCycle false");
            server.runCommand("gamerule doWeatherCycle false");
            server.runCommand("gamemode creative @a");
            server.runCommand("weather clear");
            server.runCommand("time set 18000");
            server.runCommand("fill -4 119 -4 4 119 4 minecraft:stone");
            server.runCommand("setblock 0 120 2 minecraft:stone");
            server.runCommand("tp @p 0 120 0 180 -25");
            server.runOnServer(s -> s.getPlayerManager().getPlayerList().forEach(p -> p.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD))));
            ctx.runOnClient(c -> {
                c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
                c.options.getEnableVsync().setValue(false);
                c.options.getMaxFps().setValue(260); // 260 = unlimited
                // the test window has no input, so the default AFK limit would cap it at 30 fps
                c.options.getInactivityFpsLimit().setValue(net.minecraft.client.option.InactivityFpsLimit.MINIMIZED);
            });
            ctx.waitTicks(100); // chunks and shaders settle

            SkyConfig sky = SkyConfig.parse(SKY);
            Visuals fx = Visuals.parse(FX);
            String[] names = {"vanilla", "obi-sky", "obi-sky+effects"};
            List<List<Double>> ms = new ArrayList<>();
            for (int i = 0; i < names.length; i++) ms.add(new ArrayList<>());
            for (int r = 0; r < rounds; r++) {
                for (int i = 0; i < names.length; i++) {
                    SkyConfig.current = i >= 1 ? sky : null;
                    Visuals.current = i >= 2 ? fx : null;
                    ctx.waitTicks(40);
                    // frames are not tied to ticks: read the real fps once per second (20 ticks)
                    double sum = 0;
                    int n = 0;
                    for (int k = 0; k < ticks; k += 20) {
                        ctx.waitTicks(20);
                        sum += ctx.computeOnClient(c -> c.getCurrentFps());
                        n++;
                    }
                    ms.get(i).add(1000.0 / (sum / n));
                }
            }
            SkyConfig.current = null;
            Visuals.current = null;

            StringBuilder out = new StringBuilder("scene ms/frame from fps (median of " + rounds + " x " + ticks + " frames)\n");
            double base = 0;
            for (int i = 0; i < names.length; i++) {
                var l = ms.get(i);
                l.sort(Double::compare);
                double med = l.get(l.size() / 2);
                if (i == 0) base = med;
                out.append(String.format(java.util.Locale.ROOT, "%-16s %7.3f ms  (~%5.0f fps)  %+6.1f%%  all=%s%n",
                        names[i], med, 1000.0 / med, (med / base - 1) * 100, l));
            }
            System.out.println("[OBI-BENCH]\n" + out);
            ctx.runOnClient(c -> {
                try {
                    java.nio.file.Files.writeString(c.runDirectory.toPath().resolve("obi-bench.txt"), out.toString());
                } catch (java.io.IOException e) {
                    throw new RuntimeException(e);
                }
            });
        }
    }
}
