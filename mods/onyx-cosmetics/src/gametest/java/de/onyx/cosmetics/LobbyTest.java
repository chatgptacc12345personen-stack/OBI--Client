package de.onyx.cosmetics;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.TitleScreen;

/** Dev-only check (run with ONYX_ONLY=lobby): pause menu, world settings, world picture, lobby with all designs, play button. */
public class LobbyTest implements FabricClientGameTest {
    private static void click(ClientGameTestContext ctx, double kx, double ky) {
        double sf = ctx.computeOnClient(c -> (double) c.getWindow().getScaleFactor());
        ctx.getInput().setCursorPos(kx * Kit.U * sf, ky * Kit.U * sf);
        ctx.waitTicks(4);
        ctx.getInput().pressMouse(0);
    }

    private static void shot(ClientGameTestContext ctx, String n) {
        ctx.takeScreenshot(n);
    }

    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"lobby".equals(System.getenv("ONYX_ONLY"))) return;
        Visuals.raw = com.google.gson.JsonParser.parseString("{\"version\":1,\"crosshair\":{\"style\":\"circle\",\"smooth\":true},\"cape\":{\"on\":true},\"menu\":{\"on\":true}}").getAsJsonObject();
        Visuals.current = Visuals.withSwitches();
        try {
            var dir = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics");
            java.nio.file.Files.createDirectories(dir);
            for (String n : new String[]{"logo.png", "title.png", "actor.png", "actor.json"}) java.nio.file.Files.copy(java.nio.file.Path.of(System.getenv("ONYX_IMG")).resolve(n), dir.resolve(n), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (java.io.IOException | RuntimeException ignored) {
        }
        ctx.runOnClient(c -> ObiImages.reset());
        ctx.runOnClient(c -> {
            c.options.getMaxFps().setValue(60);
            // the game draws at 1920 x 1080, the window itself stays small on the other monitor
            try {
                for (String n : new String[]{"width", "windowedWidth", "framebufferWidth", "height", "windowedHeight", "framebufferHeight"}) {
                    var fd = net.minecraft.client.util.Window.class.getDeclaredField(n);
                    fd.setAccessible(true);
                    fd.setInt(c.getWindow(), n.toLowerCase().endsWith("width") ? 1920 : 1080);
                }
                c.onResolutionChanged();
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
        });
        ctx.runOnClient(c -> {
            c.getLanguageManager().setLanguage("de_de");
            c.options.language = "de_de";
            c.reloadResources();
        });
        ctx.waitTicks(100);
        try (var world = ctx.worldBuilder().create()) {
            world.getClientWorld().waitForChunksRender();
            ctx.runOnClient(c -> c.setScreen(new GameMenuScreen(true)));
            ctx.waitTicks(4);
            shot(ctx, "lobby-01-pause-in");
            ctx.waitTicks(40);
            shot(ctx, "lobby-02-pause");
            click(ctx, 296, 482); // world settings
            ctx.waitTicks(20);
            shot(ctx, "lobby-03-world");
            click(ctx, 1380, 328); // creative -> spectator is the 4th; hard is the 4th of the second row
            click(ctx, 1280, 444);
            click(ctx, 900, 526); // commands
            ctx.waitTicks(10);
            shot(ctx, "lobby-04-world-set");
            click(ctx, 1280, 783); // apply
            ctx.waitTicks(20);
            shot(ctx, "lobby-05-applied");
            System.out.println("OBI lobby test: mode=" + ctx.computeOnClient(c -> c.interactionManager.getCurrentGameMode().toString())
                + " difficulty=" + ctx.computeOnClient(c -> c.getServer().getSaveProperties().getDifficulty().toString())
                + " commands=" + ctx.computeOnClient(c -> c.getServer().getSaveProperties().areCommandsAllowed())
                + " picture=" + ctx.computeOnClient(c -> java.nio.file.Files.isRegularFile(c.getServer().getIconFile().get().resolveSibling("obi-bild.png"))));
            click(ctx, 430, 370); // resume
            ctx.waitTicks(5);
            System.out.println("OBI lobby test: resumed=" + ctx.computeOnClient(c -> c.currentScreen == null));
            ctx.runOnClient(c -> c.setScreen(new GameMenuScreen(true)));
            ctx.waitTicks(30);
        }
        ctx.setScreen(TitleScreen::new);
        for (int i = 0; i < 8; i++) {
            ctx.waitTicks(i < 4 ? 5 : 8);
            shot(ctx, "lobby-10-in-" + i);
        }
        ctx.waitTicks(60);
        for (Worlds.D d : Worlds.ALL) {
            ctx.runOnClient(c -> Worlds.pick(d));
            ctx.waitTicks(40);
            shot(ctx, "lobby-20-" + d.key());
        }
        click(ctx, 1920 - 410 + 21 + 2 * 87 + 30, 116 + 290); // axe
        ctx.waitTicks(30);
        shot(ctx, "lobby-30-axe");
        ctx.runOnClient(c -> {
            for (var e : java.util.List.copyOf(c.currentScreen.children())) if (e instanceof Tap t && t.getMessage().getString().matches("Himmel|Sky")) t.onClick(null, false);
        });
        ctx.waitTicks(20);
        shot(ctx, "lobby-31-sky");
        ctx.runOnClient(c -> {
            for (var e : java.util.List.copyOf(c.currentScreen.children())) if (e instanceof Tap t && t.getMessage().getString().matches("OBI-Chat|OBI chat")) t.onClick(null, false);
        });
        ctx.waitTicks(20);
        shot(ctx, "lobby-32-chat");
        ctx.runOnClient(c -> {
            for (var e : java.util.List.copyOf(c.currentScreen.children())) if (e instanceof Tap t && t.getMessage().getString().startsWith("Minecraft")) t.onClick(null, false);
        });
        ctx.waitTicks(30);
        shot(ctx, "lobby-33-vanilla");
        ctx.runOnClient(c -> {
            ObiHome.vanilla = false;
            c.setScreen(new TitleScreen());
        });
        ctx.waitTicks(100);
        click(ctx, 870, 960);
        for (int i = 0; i < 9; i++) {
            ctx.waitTicks(3);
            shot(ctx, "lobby-40-play-" + i);
        }
        ctx.waitFor(c -> c.world != null || c.currentScreen instanceof net.minecraft.client.gui.screen.world.SelectWorldScreen, 400);
        System.out.println("OBI lobby test: play -> world=" + ctx.computeOnClient(c -> c.world != null));
        ctx.waitTicks(60);
        if (ctx.computeOnClient(c -> c.world != null)) {
            ctx.runOnClient(c -> c.setScreen(new GameMenuScreen(true)));
            ctx.waitTicks(30);
            click(ctx, 430, 782); // save and quit
            for (int i = 0; i < 12; i++) {
                ctx.waitTicks(10);
                System.out.println("OBI lobby test: leaving world=" + ctx.computeOnClient(c -> c.world != null) + " screen=" + ctx.computeOnClient(c -> String.valueOf(c.currentScreen)));
            }
            ctx.setScreen(TitleScreen::new);
            ctx.waitTicks(60);
            shot(ctx, "lobby-50-back");
        }
        // small windows and big GUI scales: nothing may overlap or leave the screen
        ctx.runOnClient(c -> c.options.getGuiScale().setValue(4));
        ctx.runOnClient(c -> c.onResolutionChanged());
        ctx.waitTicks(20);
        shot(ctx, "lobby-60-scale4");
        Visuals.raw = null;
        Visuals.current = null;
    }
}
