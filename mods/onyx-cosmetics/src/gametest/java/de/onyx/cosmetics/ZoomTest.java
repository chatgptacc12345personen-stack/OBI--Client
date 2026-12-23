package de.onyx.cosmetics;

import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.InputUtil;

/** Dev-only check (run with ONYX_ONLY=zoom): zoom key, wheel, mouse, everything that ends it, preview and file. */
public class ZoomTest implements FabricClientGameTest {
    private static final int C = InputUtil.GLFW_KEY_C;

    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"zoom".equals(System.getenv("ONYX_ONLY"))) return;
        file(ctx);
        ctx.runOnClient(c -> { c.options.getMaxFps().setValue(60); c.options.pauseOnLostFocus = false; Zoom.reset(); });
        try (var world = ctx.worldBuilder().create()) {
            var s = world.getServer();
            for (String k : new String[]{"time set 6000", "gamemode creative @a", "fill -4 119 -4 4 119 4 minecraft:stone", "tp @p 0 120 0 0 0",
                "setblock 0 121 20 minecraft:gold_block", "item replace entity @p weapon.mainhand with minecraft:diamond_sword"}) s.runCommand(k);
            ctx.waitTicks(40);
            // the test window never has the real focus (ONYX_NOFOCUS)
            ctx.runOnClient(c -> c.onWindowFocusChanged(true));
            int option = ctx.computeOnClient(c -> c.options.getFov().getValue());
            double speed = ctx.computeOnClient(c -> c.options.getMouseSensitivity().getValue());
            float fov = fov(ctx, true), hand = fov(ctx, false);
            shot(ctx, "zoom-0-before");
            double turned = turn(ctx);
            check(turned > 1, "the mouse does not turn the player: " + turned);

            ctx.getInput().holdKey(C);
            ctx.waitTicks(20);
            check(zoom(ctx) == 4f, "zoom is " + zoom(ctx));
            float near = fov(ctx, true);
            check(Math.abs(Math.tan(Math.toRadians(fov) / 2) / Math.tan(Math.toRadians(near) / 2) - 4) < 0.001, "fov " + fov + " -> " + near);
            check(fov(ctx, false) == hand, "the hand changed");
            shot(ctx, "zoom-1-held-4x");
            double slow = turn(ctx);
            check(Math.abs(turned / slow - 4) < 0.05, "mouse " + turned + " -> " + slow);

            // the wheel changes the zoom and keeps the slot
            int slot = slot(ctx);
            ctx.getInput().scroll(2);
            ctx.waitTicks(20);
            check(slot(ctx) == slot, "the wheel switched the slot");
            check(Math.abs(zoom(ctx) - 5.76f) < 0.01f, "wheel zoom " + zoom(ctx));
            shot(ctx, "zoom-2-wheel");
            ctx.getInput().releaseKey(C);
            ctx.waitTicks(20);
            back(ctx, fov, option, speed, "after letting go");
            shot(ctx, "zoom-3-after");
            check(Math.abs(turn(ctx) - turned) < 1e-3, "the mouse is not as fast as before");
            ctx.getInput().scroll(1);
            ctx.waitTicks(2);
            check(slot(ctx) != slot, "the wheel no longer switches the slot");
            ctx.getInput().holdKey(C);
            ctx.waitTicks(20);
            check(zoom(ctx) == 4f, "the wheel strength was kept: " + zoom(ctx));

            // C + number: the slot, never a saved hotbar; without the zoom Minecraft saves as always
            ctx.getInput().pressKey(o -> o.hotbarKeys[4]);
            ctx.waitTicks(3);
            check(slot(ctx) == 4 && !saved(ctx, 4), "C + 5 while zooming: slot " + slot(ctx) + ", saved " + saved(ctx, 4));
            ctx.runOnClient(c -> Zoom.on = false);
            ctx.waitTicks(20);
            ctx.getInput().pressKey(o -> o.hotbarKeys[5]);
            ctx.waitTicks(3);
            check(slot(ctx) == 4 && saved(ctx, 5), "C + 6 with the zoom off does not save");
            ctx.runOnClient(c -> { Zoom.on = true; c.options.saveToolbarActivatorKey.setBoundKey(InputUtil.fromTranslationKey("key.keyboard.v")); net.minecraft.client.option.KeyBinding.updateKeysByCode(); });
            ctx.getInput().holdKey(InputUtil.GLFW_KEY_V);
            ctx.waitTicks(20);
            ctx.getInput().pressKey(o -> o.hotbarKeys[6]);
            ctx.waitTicks(3);
            check(zoom(ctx) == 4f && saved(ctx, 6), "another key for saving must work while zooming");
            ctx.getInput().releaseKey(InputUtil.GLFW_KEY_V);
            ctx.runOnClient(c -> { c.options.saveToolbarActivatorKey.setBoundKey(c.options.saveToolbarActivatorKey.getDefaultKey()); net.minecraft.client.option.KeyBinding.updateKeysByCode(); });

            // F3 + C belongs to Minecraft
            ctx.getInput().releaseKey(C);
            ctx.waitTicks(20);
            ctx.getInput().holdKey(o -> o.debugModifierKey);
            ctx.waitTicks(2);
            ctx.getInput().holdKey(C);
            ctx.waitTicks(10);
            check(zoom(ctx) == 1f, "zoom with F3");
            ctx.getInput().releaseKey(o -> o.debugModifierKey);
            ctx.waitTicks(20);
            check(zoom(ctx) == 4f, "no zoom after F3");

            // Minecraft's own wheel settings
            ctx.runOnClient(c -> c.options.getDiscreteMouseScroll().setValue(true));
            ctx.getInput().scroll(3);
            ctx.waitTicks(20);
            check(Math.abs(zoom(ctx) - 4.8f) < 0.01f, "discrete scrolling " + zoom(ctx));
            ctx.runOnClient(c -> { c.options.getDiscreteMouseScroll().setValue(false); c.options.getMouseWheelSensitivity().setValue(2.0); });
            ctx.getInput().scroll(-1);
            ctx.waitTicks(20);
            check(Math.abs(zoom(ctx) - 4.8f / 1.44f) < 0.01f, "wheel sensitivity " + zoom(ctx));
            ctx.runOnClient(c -> c.options.getMouseWheelSensitivity().setValue(1.0));

            // the open spectator menu keeps the wheel
            s.runCommand("gamemode spectator @a");
            ctx.waitTicks(10);
            ctx.getInput().pressKey(o -> o.hotbarKeys[0]);
            ctx.waitTicks(3);
            float level = zoom(ctx);
            check(ctx.computeOnClient(c -> c.inGameHud.getSpectatorHud().isOpen()), "no spectator menu");
            ctx.getInput().scroll(2);
            ctx.waitTicks(10);
            check(zoom(ctx) == level, "the wheel zoomed in the spectator menu");
            s.runCommand("gamemode creative @a");
            ctx.getInput().releaseKey(C);
            ctx.waitTicks(20);
            ctx.waitTicks(80); // Minecraft's own field of view effect of flying fades out first
            fov = fov(ctx, true);
            ctx.getInput().holdKey(C);
            ctx.waitTicks(20);
            ctx.getInput().scroll(1);
            ctx.waitTicks(20);
            check(Math.abs(zoom(ctx) - 4.8f) < 0.01f, "wheel after the spectator menu " + zoom(ctx));
            ctx.getInput().releaseKey(C);
            ctx.waitTicks(20);
            ctx.getInput().holdKey(C);
            ctx.waitTicks(20);

            // the wheel setting off: the wheel belongs to the hotbar
            int before = slot(ctx);
            ctx.runOnClient(c -> Zoom.wheel = false);
            ctx.getInput().scroll(1);
            ctx.waitTicks(4);
            check(slot(ctx) != before && zoom(ctx) == 4f, "wheel setting off");
            ctx.runOnClient(c -> Zoom.wheel = true);

            // a screen ends it, also while the key stays held
            ctx.runOnClient(c -> c.setScreen(new ChatScreen("", false)));
            ctx.waitTicks(20);
            back(ctx, fov, option, speed, "with a screen");
            ctx.runOnClient(c -> c.setScreen(null));
            ctx.waitTicks(20);
            check(zoom(ctx) == 4f, "no zoom after the screen");
            ctx.runOnClient(c -> c.onWindowFocusChanged(false));
            ctx.waitTicks(20);
            back(ctx, fov, option, speed, "without focus");
            ctx.runOnClient(c -> c.onWindowFocusChanged(true));
            ctx.waitTicks(20);
            check(zoom(ctx) == 4f, "no zoom after the focus is back");
            // switched off in the middle, and without the soft way
            ctx.runOnClient(c -> { Zoom.on = false; Zoom.smooth = false; });
            ctx.waitTicks(2);
            back(ctx, fov, option, speed, "switched off");
            ctx.runOnClient(c -> Zoom.on = true);
            ctx.waitTicks(2);
            check(zoom(ctx) == 4f, "not at once without the soft way");
            ctx.runOnClient(c -> Zoom.smooth = true);
            // death
            s.runCommand("gamemode survival @a");
            s.runCommand("gamerule doImmediateRespawn true");
            ctx.waitTicks(5);
            ctx.runOnClient(c -> c.player.setHealth(0f));
            ctx.runOnClient(c -> check(!ZoomGame.free(), "free while dead"));
            ctx.runOnClient(c -> c.player.setHealth(20f));
            ctx.getInput().releaseKey(C);
            ctx.waitTicks(20);
            back(ctx, fov, option, speed, "released");

            // the menu shows it live, and closing the menu ends it
            ctx.runOnClient(c -> { c.setScreen(new ChatScreen("", false)); Zoom.strength(8f); Zoom.preview(true); });
            ctx.waitTicks(20);
            check(zoom(ctx) == 8f, "preview " + zoom(ctx));
            shot(ctx, "zoom-4-preview-8x");
            ctx.runOnClient(c -> c.setScreen(null));
            ctx.waitTicks(20);
            back(ctx, fov, option, speed, "preview after closing");
            ctx.runOnClient(c -> { c.setScreen(new ChatScreen("", false)); Zoom.preview(true); });
            ctx.waitTicks(10);
            ctx.runOnClient(c -> Zoom.preview(false));
            ctx.waitTicks(20);
            back(ctx, fov, option, speed, "preview(false)");
            ctx.runOnClient(c -> { c.setScreen(null); Zoom.preview(true); });
            ctx.waitTicks(5);
            back(ctx, fov, option, speed, "preview without a screen");

            // third person zooms too; leaving the world while zoomed is checked below
            ctx.runOnClient(c -> { Zoom.reset(); c.options.setPerspective(Perspective.THIRD_PERSON_BACK); });
            ctx.getInput().holdKey(C);
            ctx.waitTicks(20);
            shot(ctx, "zoom-5-third-person");
            ctx.runOnClient(c -> c.options.setPerspective(Perspective.FIRST_PERSON));
        }
        ctx.waitTicks(5);
        check(zoom(ctx) == 1f, "zoom left over after the world");
        ctx.getInput().releaseKey(C);
        System.out.println("[OBI-TEST] zoom ok");
    }

    /** Settings are kept; a broken file never stops the start. */
    private static void file(ClientGameTestContext ctx) {
        Path f = FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics").resolve("zoom.json");
        ctx.runOnClient(c -> {
            Zoom.reset();
            Zoom.on = false; Zoom.smooth = false; Zoom.strength(7f); Zoom.slow(0.5f);
            Zoom.save();
            Zoom.on = true; Zoom.smooth = true; Zoom.strength(2f); Zoom.slow(1f);
            Zoom.load();
            check(!Zoom.on && !Zoom.smooth && Zoom.wheel && Zoom.strength() == 7f && Zoom.slow() == 0.5f, "settings were not kept");
            try {
                Files.writeString(f, "{\"on\":\"yes\",\"strength\":900,\"smooth\":[],\"slow\":null,\"new\":{}}");
                Zoom.load();
                check(Zoom.on && Zoom.smooth && Zoom.wheel && Zoom.strength() == 10f && Zoom.slow() == 1f, "wrong fields");
                for (String bad : new String[]{"", "[]", "{", "null", "{\"strength\":\"x\"}"}) { Files.writeString(f, bad); Zoom.load(); }
            } catch (java.io.IOException e) { throw new RuntimeException(e); }
        });
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("Zoom: " + what);
    }

    private static void back(ClientGameTestContext ctx, float fov, int option, double speed, String when) {
        check(zoom(ctx) == 1f && fov(ctx, true) == fov, when + ": zoom " + zoom(ctx) + ", fov " + fov(ctx, true) + " instead of " + fov);
        check(ctx.computeOnClient(c -> c.options.getFov().getValue()) == option && ctx.computeOnClient(c -> c.options.getMouseSensitivity().getValue()) == speed, when + ": an option changed");
    }

    private static float zoom(ClientGameTestContext ctx) { return ctx.computeOnClient(c -> Zoom.now()); }

    private static int slot(ClientGameTestContext ctx) { return ctx.computeOnClient(c -> c.player.getInventory().getSelectedSlot()); }

    private static boolean saved(ClientGameTestContext ctx, int i) {
        return ctx.computeOnClient(c -> !c.getCreativeHotbarStorage().getSavedHotbar(i).isEmpty());
    }

    /** Degrees the same mouse movement turns the player. */
    private static double turn(ClientGameTestContext ctx) {
        ctx.runOnClient(c -> c.mouse.lockCursor());
        ctx.getInput().moveCursor(1, 0); // Minecraft ignores the first movement after taking the cursor
        ctx.waitTicks(3);
        float a = ctx.computeOnClient(c -> c.player.getYaw());
        ctx.getInput().moveCursor(200, 0);
        ctx.waitTicks(3);
        float b = ctx.computeOnClient(c -> c.player.getYaw());
        ctx.runOnClient(c -> { c.player.setYaw(a); c.player.lastYaw = a; });
        ctx.waitTicks(2);
        return Math.abs(b - a);
    }

    private static float fov(ClientGameTestContext ctx, boolean world) {
        return ctx.computeOnClient(c -> fov(c, world));
    }

    private static float fov(MinecraftClient c, boolean world) {
        try {
            var m = GameRenderer.class.getDeclaredMethod("getFov", Camera.class, float.class, boolean.class);
            m.setAccessible(true);
            return (float) m.invoke(c.gameRenderer, c.gameRenderer.getCamera(), 1f, world);
        } catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
    }

    private static void shot(ClientGameTestContext ctx, String name) {
        ctx.waitTicks(3);
        ctx.takeScreenshot(name);
    }
}
