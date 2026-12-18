package de.onyx.cosmetics;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** Dev-only check (run with ONYX_ONLY=round6): the OBI menu look on the title screen. */
public class Round6Test implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"round6".equals(System.getenv("ONYX_ONLY"))) return;
        Visuals.current = Visuals.parse("{\"version\":1}");
        ctx.waitTicks(20);
        ctx.takeScreenshot("round6-title-obi");
        Visuals.current = null;
        ctx.waitTicks(5);
        ctx.takeScreenshot("round6-title-vanilla");
    }
}
