package de.onyx.cosmetics;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;

/** Dev-only check (run with ONYX_ONLY=cape): OBI cape as cloth vs. the stiff vanilla board, standing and running. */
public class CapeTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"cape".equals(System.getenv("ONYX_ONLY"))) return;
        try (var world = ctx.worldBuilder().create()) {
            var server = world.getServer();
            server.runCommand("gamerule doDaylightCycle false");
            server.runCommand("time set 6000");
            server.runCommand("fill -4 119 -60 4 119 40 minecraft:grass_block");
            server.runCommand("tp @p 0 120 30 180 10");
            ctx.runOnClient(c -> {
                // asymmetric test motif: outside red on the left, blue on the right, yellow band on top; inside grey
                NativeImage img = new NativeImage(64, 32, true);
                for (int x = 0; x < 64; x++) for (int y = 0; y < 32; y++) {
                    int col = 0xFF202020;
                    if (x >= 1 && x < 11 && y >= 1 && y < 17) col = y < 4 ? 0xFFFFD000 : x < 6 ? 0xFFD02020 : 0xFF2050E0;
                    if (x >= 12 && x < 22 && y >= 1 && y < 17) col = 0xFF808080;
                    img.setColorArgb(x, y, col);
                }
                c.getTextureManager().registerTexture(CapeCloth.TEXTURE, new NativeImageBackedTexture(() -> "obi-test-cape", img));
                c.options.setPerspective(Perspective.THIRD_PERSON_BACK);
            });
            Visuals.current = Visuals.parse("{\"version\":1,\"cape\":{\"on\":true}}");
            ctx.waitTicks(30);
            ctx.takeScreenshot("cape-cloth-still");
            CapeCloth.off = true;
            ctx.waitTicks(3);
            ctx.takeScreenshot("cape-vanilla-still");
            CapeCloth.off = false;
            ctx.getInput().holdKey(o -> o.forwardKey);
            ctx.getInput().holdKey(o -> o.sprintKey);
            ctx.waitTicks(25);
            ctx.takeScreenshot("cape-cloth-run");
            ctx.waitTicks(4);
            ctx.takeScreenshot("cape-cloth-run2");
            ctx.runOnClient(c -> c.options.setPerspective(Perspective.THIRD_PERSON_FRONT));
            ctx.waitTicks(3);
            ctx.takeScreenshot("cape-cloth-run-front");
            ctx.runOnClient(c -> c.options.setPerspective(Perspective.THIRD_PERSON_BACK));
            ctx.getInput().releaseKey(o -> o.forwardKey);
            ctx.getInput().releaseKey(o -> o.sprintKey);
            ctx.waitTicks(6);
            ctx.takeScreenshot("cape-cloth-stop");
            ctx.runOnClient(c -> c.options.setPerspective(Perspective.THIRD_PERSON_FRONT));
            ctx.waitTicks(20);
            ctx.takeScreenshot("cape-cloth-front");
            ctx.runOnClient(c -> c.options.setPerspective(Perspective.FIRST_PERSON));
            Visuals.current = null;
        }
    }
}
