package de.onyx.cosmetics;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.option.Perspective;

/** Dev-only check (run with ONYX_ONLY=selfview): hide armour, hand size and place, and their page in the OBI menu. */
public class SelfViewTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"selfview".equals(System.getenv("ONYX_ONLY"))) return;
        ctx.runOnClient(c -> c.options.getMaxFps().setValue(40));
        try (var world = ctx.worldBuilder().create()) {
            var s = world.getServer();
            s.runCommand("time set 6000");
            s.runCommand("gamerule doDaylightCycle false");
            String trim = "[minecraft:trim={pattern:\"minecraft:silence\",material:\"minecraft:gold\"}]";
            s.runCommand("item replace entity @p armor.head with minecraft:diamond_helmet" + trim);
            s.runCommand("item replace entity @p armor.chest with minecraft:diamond_chestplate" + trim);
            s.runCommand("item replace entity @p armor.legs with minecraft:diamond_leggings[minecraft:enchantments={\"minecraft:protection\":4}]");
            s.runCommand("item replace entity @p armor.feet with minecraft:diamond_boots");
            s.runCommand("item replace entity @p weapon.mainhand with minecraft:diamond_sword");
            s.runCommand("item replace entity @p weapon.offhand with minecraft:shield");
            ctx.waitTicks(40);
            ctx.runOnClient(c -> { SelfView.reset(); c.options.setPerspective(Perspective.THIRD_PERSON_FRONT); });
            shot(ctx, "self-armor-100");
            ctx.runOnClient(c -> java.util.Arrays.fill(SelfView.armor, 0.4f));
            shot(ctx, "self-armor-40");
            ctx.runOnClient(c -> { SelfView.armor[0] = 0f; SelfView.armor[1] = 0f; SelfView.armor[2] = 1f; SelfView.armor[3] = 1f; });
            shot(ctx, "self-armor-mixed");
            ctx.runOnClient(c -> { java.util.Arrays.fill(SelfView.armor, 0f); ObiMenu.set(SelfView.ID, false); });
            shot(ctx, "self-armor-switched-off");
            ctx.runOnClient(c -> { ObiMenu.set(SelfView.ID, true); SelfView.reset(); c.options.setPerspective(Perspective.FIRST_PERSON); });
            shot(ctx, "self-hand-normal");
            ctx.runOnClient(c -> { SelfView.hand[0] = 0.6f; SelfView.hand[1] = 0.2f; });
            shot(ctx, "self-hand-small");
            ctx.runOnClient(c -> { SelfView.hand[0] = 1.4f; SelfView.hand[1] = 0f; SelfView.hand[2] = 0.2f; SelfView.hand[3] = 0.15f; });
            shot(ctx, "self-hand-big");
            // kept for the next start
            ctx.runOnClient(c -> { SelfView.armor[1] = 0.35f; SelfView.save(); SelfView.armor[1] = 1f; SelfView.hand[0] = 1f; SelfView.load(); });
            if (SelfView.armor[1] != 0.35f || SelfView.hand[0] != 1.4f) throw new AssertionError("armour and hand settings were not kept");
            ctx.runOnClient(c -> ObiMenu.testPage(0));
            shot(ctx, "self-menu-cards");
            ctx.runOnClient(c -> ObiMenu.testDetail(SelfView.ID));
            shot(ctx, "self-menu-page");
            ctx.runOnClient(c -> SelfPage.testDrag(0));
            shot(ctx, "self-menu-dragging");
            ctx.runOnClient(c -> { SelfPage.release(); SelfView.reset(); c.setScreen(null); });
            ctx.waitTicks(5);
        }
    }

    private static void shot(ClientGameTestContext ctx, String name) {
        ctx.waitTicks(12);
        ctx.takeScreenshot(name);
    }
}