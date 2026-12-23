package de.onyx.cosmetics;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** Dev-only check (run with ONYX_ONLY=zoom): the zoom hooks of this Minecraft version. */
public class ZoomTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"zoom".equals(System.getenv("ONYX_ONLY"))) return;
        ctx.runOnClient(c -> { c.options.framerateLimit().set(60); Zoom.reset(); });
        try (var world = ctx.worldBuilder().create()) {
            var s = world.getServer();
            for (String k : new String[]{"time set 6000", "gamemode creative @a", "fill -4 119 -4 4 119 4 minecraft:stone", "tp @p 0 120 0 0 0",
                "setblock 0 121 20 minecraft:gold_block", "item replace entity @p weapon.mainhand with minecraft:diamond_sword"}) s.runCommand(k);
            ctx.waitTicks(40);
            ctx.runOnClient(c -> focus(c.getWindow()));
            int option = ctx.computeOnClient(c -> c.options.fov().get());
            float fov = fov(ctx);
            ctx.takeScreenshot("zoom-0-before");
            double turned = turn(ctx);
            check(turned > 1, "the mouse does not turn the player: " + turned);
            ctx.getInput().holdKey(InputConstants.KEY_C);
            ctx.waitTicks(20);
            check(zoom(ctx) == 4f, "zoom is " + zoom(ctx));
            check(Math.abs(Math.tan(Math.toRadians(fov) / 2) / Math.tan(Math.toRadians(fov(ctx)) / 2) - 4) < 0.001, "fov " + fov + " -> " + fov(ctx));
            ctx.takeScreenshot("zoom-1-held-4x");
            double slow = turn(ctx);
            check(Math.abs(turned / slow - 4) < 0.05, "mouse " + turned + " -> " + slow);
            int slot = slot(ctx);
            ctx.getInput().scroll(2);
            ctx.waitTicks(20);
            check(slot(ctx) == slot && Math.abs(zoom(ctx) - 5.76f) < 0.01f, "wheel: slot " + slot(ctx) + ", zoom " + zoom(ctx));
            // a screen ends it while the key stays held
            ctx.getInput().pressKey(o -> o.keyInventory);
            ctx.waitTicks(20);
            check(ctx.computeOnClient(c -> ZoomGame.screen() != null), "no screen");
            back(ctx, fov, option, "with a screen");
            // the menu shows it live; without a screen it ends by itself
            ctx.runOnClient(c -> Zoom.preview(true));
            ctx.waitTicks(20);
            check(zoom(ctx) == 4f, "preview " + zoom(ctx));
            ctx.getInput().releaseKey(InputConstants.KEY_C);
            ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
            ctx.waitTicks(20);
            check(ctx.computeOnClient(c -> ZoomGame.screen() == null), "the screen is still open");
            back(ctx, fov, option, "after the preview");
            ctx.takeScreenshot("zoom-2-after");
            check(Math.abs(turn(ctx) - turned) < 1e-3, "the mouse is not as fast as before");
            ctx.getInput().scroll(1);
            ctx.waitTicks(2);
            check(slot(ctx) != slot, "the wheel no longer switches the slot");
        }
        System.out.println("[OBI-TEST] zoom ok");
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("Zoom: " + what);
    }

    private static void back(ClientGameTestContext ctx, float fov, int option, String when) {
        check(zoom(ctx) == 1f && fov(ctx) == fov && ctx.computeOnClient(c -> c.options.fov().get()) == option, when + ": zoom " + zoom(ctx) + ", fov " + fov(ctx) + " instead of " + fov);
    }

    private static float zoom(ClientGameTestContext ctx) { return ctx.computeOnClient(c -> Zoom.now()); }

    private static float fov(ClientGameTestContext ctx) {
        return ctx.computeOnClient(c -> {
            // getMainCamera in 26.1, mainCamera since 26.2
            for (var m : c.gameRenderer.getClass().getMethods()) {
                if (!m.getName().equals("mainCamera") && !m.getName().equals("getMainCamera")) continue;
                try { return ((net.minecraft.client.Camera) m.invoke(c.gameRenderer)).getFov(); } catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
            }
            throw new AssertionError("no camera");
        });
    }

    /** The test window never has the real focus (ONYX_NOFOCUS). */
    static void focus(com.mojang.blaze3d.platform.Window w) {
        try {
            var f = w.getClass().getDeclaredField("focused");
            f.setAccessible(true);
            f.setBoolean(w, true);
        } catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
    }

    private static int slot(ClientGameTestContext ctx) { return ctx.computeOnClient(c -> c.player.getInventory().getSelectedSlot()); }

    /** Degrees the same mouse movement turns the player. */
    private static double turn(ClientGameTestContext ctx) {
        ctx.runOnClient(c -> c.mouseHandler.grabMouse());
        ctx.getInput().moveCursor(1, 0); // Minecraft ignores the first movement after taking the cursor
        ctx.waitTicks(3);
        float a = ctx.computeOnClient(c -> c.player.getYRot());
        ctx.getInput().moveCursor(200, 0);
        ctx.waitTicks(3);
        float b = ctx.computeOnClient(c -> c.player.getYRot());
        ctx.runOnClient(c -> c.player.setYRot(a));
        ctx.waitTicks(2);
        return Math.abs(b - a);
    }
}
