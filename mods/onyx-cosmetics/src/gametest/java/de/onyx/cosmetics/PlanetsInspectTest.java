package de.onyx.cosmetics;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.item.ItemStack;

/**
 * Dev-only check (run with ONYX_ONLY=round3): the 0.0.12 planets (drawn after the vanilla stars) and the
 * new inspects toss, edge and heft plus the karambit that whips back one turn, caught along the track.
 */
public class PlanetsInspectTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"round3".equals(System.getenv("ONYX_ONLY"))) return;
        try (var world = ctx.worldBuilder().create()) {
            var server = world.getServer();
            server.runCommand("gamerule doDaylightCycle false");
            server.runCommand("gamerule doWeatherCycle false");
            server.runCommand("gamemode creative @a");
            server.runCommand("weather clear");
            server.runCommand("fill -4 119 -4 4 119 4 minecraft:stone");

            // 1. planets at night and at dusk, all four directions
            SkyConfig.current = SkyConfig.parse("{\"version\":2,\"zenith\":\"020204\",\"mid\":\"0a0617\",\"horizon\":\"1c1035\",\"fog\":\"120b22\",\"dark\":true,"
                    + "\"aurora\":0,\"stars\":1,\"milkyway\":true,\"sun\":false,\"moon\":true,\"clouds\":false,\"planets\":true}");
            int[] yaws = {0, 90, 180, 270};
            for (String time : new String[]{"18000", "13000"}) {
                server.runCommand("time set " + time);
                for (int y : yaws) {
                    server.runCommand("tp @p 0 120 0 " + y + " -30");
                    ctx.waitTicks(10);
                    ctx.takeScreenshot("round3-planets-t" + time + "-yaw" + y);
                }
            }
            SkyConfig.current = null;
            server.runCommand("time set 6000");
            server.runCommand("tp @p 0 120 0 0 0");

            // 2. inspects: toss (knife), edge (long blade), heft (heavy tool), karambit (whips back one turn)
            Visuals.current = Visuals.parse("{\"version\":1,\"fx\":{\"inspect\":true},\"toolInspect\":{\"iron_sword\":\"toss\",\"netherite_sword\":\"edge\",\"iron_axe\":\"heft\",\"golden_sword\":\"karambit\"}}");
            String[][] inspects = {{"iron_sword", "toss"}, {"netherite_sword", "edge"}, {"iron_axe", "heft"}, {"golden_sword", "karambit"}};
            for (String[] in : inspects) {
                var item = net.minecraft.registry.Registries.ITEM.get(net.minecraft.util.Identifier.ofVanilla(in[0]));
                var stack = new ItemStack(item);
                server.runOnServer(s -> s.getPlayerManager().getPlayerList().forEach(p -> p.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, stack.copy())));
                ctx.waitTicks(40);
                ctx.runOnClient(c -> ObiFx.inspect(c.player.getMainHandStack(), in[1]));
                int[] at = {4, 10, 16, 24, 32, 40, 56};
                int done = 0;
                for (int k : at) {
                    ctx.waitTicks(k - done);
                    done = k;
                    ctx.takeScreenshot("round3-inspect-" + in[1] + "-t" + (k < 10 ? "0" + k : "" + k));
                }
            }
            Visuals.current = null;
        }
    }
}
