package de.onyx.cosmetics;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.item.ItemStack;

/**
 * Dev-only check (run with ONYX_ONLY=round4): the 0.0.13 crosshair "t_cross" and the new inspects
 * "raise" and "twirl", caught along the track.
 */
public class Round4Test implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"round4".equals(System.getenv("ONYX_ONLY"))) return;
        try (var world = ctx.worldBuilder().create()) {
            var server = world.getServer();
            server.runCommand("gamerule doDaylightCycle false");
            server.runCommand("gamemode creative @a");
            server.runCommand("time set 6000");
            server.runCommand("fill -4 119 -4 4 119 4 minecraft:stone");
            server.runCommand("tp @p 0 120 0 0 0");

            Visuals.current = Visuals.parse("{\"version\":1,\"crosshair\":{\"style\":\"t_cross\",\"color\":\"ff3366\",\"size\":7,\"gap\":3,\"thickness\":2,\"outline\":true},"
                    + "\"fx\":{\"inspect\":true},\"toolInspect\":{\"iron_sword\":\"raise\",\"golden_sword\":\"twirl\"}}");
            ctx.waitTicks(20);
            ctx.takeScreenshot("round4-crosshair-tcross");

            String[][] inspects = {{"iron_sword", "raise"}, {"golden_sword", "twirl"}};
            for (String[] in : inspects) {
                var item = net.minecraft.registry.Registries.ITEM.get(net.minecraft.util.Identifier.ofVanilla(in[0]));
                var stack = new ItemStack(item);
                server.runOnServer(s -> s.getPlayerManager().getPlayerList().forEach(p -> p.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, stack.copy())));
                ctx.waitTicks(40);
                ctx.runOnClient(c -> ObiFx.inspect(c.player.getMainHandStack(), in[1]));
                int[] at = {6, 14, 22, 30, 40};
                int done = 0;
                for (int k : at) {
                    ctx.waitTicks(k - done);
                    done = k;
                    ctx.takeScreenshot("round4-inspect-" + in[1] + "-t" + (k < 10 ? "0" + k : "" + k));
                }
            }
            Visuals.current = null;
        }
    }
}
