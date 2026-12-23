package de.onyx.cosmetics;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;

/** Dev-only (ONYX_ONLY=itemscale): item sizes in hand, on the ground and in slots. Windows open by key, so it runs in every 26.x. */
public class ItemScaleTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"itemscale".equals(System.getenv("ONYX_ONLY"))) return;
        ctx.runOnClient(c -> { c.options.framerateLimit().set(40); ItemScale.reset(); });
        try (var world = ctx.worldBuilder().create()) {
            var s = world.getServer();
            for (String k : new String[]{"time set 6000", "gamemode survival @a", "fill -6 119 -6 6 119 9 minecraft:smooth_stone", "fill -6 120 -6 6 125 9 minecraft:air", "tp @p 0 120 0 0 25", "setblock 0 120 2 minecraft:chest",
                "item replace entity @p hotbar.0 with minecraft:diamond_sword[minecraft:damage=700]", "item replace entity @p hotbar.1 with minecraft:cobblestone 64", "item replace entity @p hotbar.2 with minecraft:iron_pickaxe[minecraft:damage=125]",
                "item replace entity @p hotbar.3 with minecraft:arrow 64", "item replace entity @p weapon.offhand with minecraft:shield[minecraft:damage=200]"}) s.runCommand(k);
            for (int i = 0; i < 27; i++) {
                String what = i % 3 == 0 ? "minecraft:stone 64" : i % 3 == 1 ? "minecraft:iron_axe[minecraft:damage=" + (20 + i * 8) + "]" : "minecraft:redstone 64";
                s.runCommand("item replace entity @p inventory." + i + " with " + what);
                s.runCommand("item replace block 0 120 2 container." + i + " with " + what);
            }
            ctx.waitTicks(40);
            for (float f : new float[]{0.25f, 1f, 2f}) {
                String p = "-" + Math.round(f * 100);
                ctx.runOnClient(c -> {
                    ItemScale.on = true;
                    for (var a : new ItemScale.Area[]{ItemScale.hand, ItemScale.ground, ItemScale.inventory}) { a.on = true; a.size(f); }
                });
                s.runCommand("kill @e[type=item]");
                s.runCommand("summon item -2 120 3 {PickupDelay:32767,Age:-32768,Item:{id:\"minecraft:apple\",count:1}}");
                s.runCommand("summon item 2 120 3 {PickupDelay:32767,Age:-32768,Item:{id:\"minecraft:cobblestone\",count:64}}");
                shot(ctx, "world" + p);
                ctx.runOnClient(c -> c.options.setCameraType(CameraType.THIRD_PERSON_BACK));
                shot(ctx, "third" + p);
                ctx.runOnClient(c -> c.options.setCameraType(CameraType.FIRST_PERSON));
                ctx.waitTicks(3);
                ctx.getInput().pressKey(o -> o.keyUse);
                ctx.waitTicks(10);
                double[] mid = ctx.computeOnClient(c -> new double[]{c.getWindow().getScreenWidth() / 2.0, c.getWindow().getScreenHeight() / 2.0});
                ctx.getInput().setCursorPos(mid[0], mid[1] - 20 * ctx.computeOnClient(c -> c.getWindow().getGuiScale()));
                shot(ctx, "chest" + p);
                ctx.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
                ctx.getInput().setCursorPos(mid[0] + 300, mid[1]);
                shot(ctx, "chest-mouse" + p);
                ctx.getInput().setCursorPos(mid[0], mid[1] - 20 * ctx.computeOnClient(c -> c.getWindow().getGuiScale()));
                ctx.waitTicks(2);
                ctx.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
                ctx.waitTicks(3);
                ctx.getInput().pressKey(o -> o.keyInventory);
                ctx.waitTicks(5);
            }
            ctx.runOnClient(c -> ItemScale.reset());
        }
    }

    private static void shot(ClientGameTestContext ctx, String name) {
        ctx.waitTicks(12);
        ctx.takeScreenshot("itemscale-" + name);
    }
}
