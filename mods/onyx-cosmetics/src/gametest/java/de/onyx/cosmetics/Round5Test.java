package de.onyx.cosmetics;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.option.Perspective;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

/**
 * Dev-only check (run with ONYX_ONLY=round5): weapon on the back (third person) and the reworked
 * toss inspect, caught densely along the track.
 */
public class Round5Test implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"round5".equals(System.getenv("ONYX_ONLY"))) return;
        try (var world = ctx.worldBuilder().create()) {
            var server = world.getServer();
            server.runCommand("gamerule doDaylightCycle false");
            server.runCommand("gamemode creative @a");
            server.runCommand("time set 6000");
            server.runCommand("fill -4 119 -4 4 119 4 minecraft:stone");
            server.runCommand("tp @p 0 120 0 0 0");
            Visuals.current = Visuals.parse("{\"version\":1,\"fx\":{\"inspect\":true},\"back\":{\"on\":true},\"toolInspect\":{\"iron_sword\":\"toss\"}}");

            // 1. back weapon: diamond sword in slot 2, stone in the hand
            server.runOnServer(s -> s.getPlayerManager().getPlayerList().forEach(p -> {
                p.getInventory().setStack(0, new ItemStack(Items.STONE));
                p.getInventory().setStack(1, new ItemStack(Items.DIAMOND_SWORD));
            }));
            ctx.waitTicks(20);
            ctx.runOnClient(c -> c.options.setPerspective(Perspective.THIRD_PERSON_BACK));
            ctx.waitTicks(10);
            ctx.takeScreenshot("round5-back-behind");
            ctx.runOnClient(c -> c.options.setPerspective(Perspective.THIRD_PERSON_FRONT));
            ctx.waitTicks(10);
            ctx.takeScreenshot("round5-back-front");
            ctx.runOnClient(c -> c.options.setPerspective(Perspective.FIRST_PERSON));

            // 2. reworked toss inspect
            server.runOnServer(s -> s.getPlayerManager().getPlayerList().forEach(p -> p.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, new ItemStack(Items.IRON_SWORD))));
            ctx.waitTicks(30);
            ctx.runOnClient(c -> ObiFx.inspect(c.player.getMainHandStack(), "toss"));
            int done = 0;
            for (int k : new int[]{3, 8, 13, 18, 23, 26, 30, 36, 42}) {
                ctx.waitTicks(k - done);
                done = k;
                ctx.takeScreenshot("round5-toss-t" + (k < 10 ? "0" + k : "" + k));
            }
            Visuals.current = null;
        }
    }
}
