package de.onyx.cosmetics;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screen.TitleScreen;

/** Dev-only check (run with ONYX_ONLY=ess and the Essential mod in run/mods): OBI title screen and pause menu next to Essential. */
public class EssentialTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"ess".equals(System.getenv("ONYX_ONLY"))) return;
        ctx.runOnClient(c -> c.options.getMaxFps().setValue(40));
        Visuals.current = Visuals.parse("{\"version\":1}");
        ObiHome.testEntrance = 0;
        ObiHome.testTab(0);
        ctx.setScreen(() -> new TitleScreen());
        ctx.waitTicks(140);
        ctx.takeScreenshot("ess-title");
        try (var world = ctx.worldBuilder().create()) {
            ctx.waitTicks(20);
            ctx.runOnClient(c -> c.setScreen(new net.minecraft.client.gui.screen.GameMenuScreen(true)));
            ctx.waitTicks(20);
            ctx.takeScreenshot("ess-pause");
            ctx.runOnClient(c -> c.setScreen(null));
        }
        Visuals.current = null;
    }
}
