package de.onyx.cosmetics;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;

/**
 * Dev-only check (run with ONYX_ONLY=stage, ONYX_SCENES = dir with the scene zips, ONYX_WORLDS = comma
 * list like "amethyst"): the live scene behind the OBI main menu, from loading to the end of the
 * recording, and leaving it through Singleplayer.
 */
public class StageTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"stage".equals(System.getenv("ONYX_ONLY"))) return;
        Visuals.current = Visuals.parse("{\"version\":1}");
        ctx.runOnClient(c -> c.options.getMaxFps().setValue(60));
        Path scenes = Path.of(System.getenv("ONYX_SCENES"));
        String worlds = System.getenv().getOrDefault("ONYX_WORLDS", "amethyst");
        int[] at = {5, 40, 80, 120, 180, 260, 340, 420, 500, 580, 660};
        for (String name : worlds.split(",")) {
            try {
                Path dst = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics");
                Files.createDirectories(dst);
                Files.copy(scenes.resolve(name.trim() + ".zip"), dst.resolve("scene.zip"), StandardCopyOption.REPLACE_EXISTING);
                Files.deleteIfExists(dst.resolve("film.obif"));
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            ctx.runOnClient(c -> ObiTitle.reset());
            ctx.setScreen(() -> new TitleScreen());
            int last = 0;
            for (int t : at) {
                ctx.waitTicks(t - last);
                last = t;
                ctx.takeScreenshot("stage-" + name.trim() + "-" + t);
            }
            boolean live = ctx.computeOnClient(c -> ObiStage.live());
            System.out.println("OBI stage test " + name + ": live=" + live);
            // leaving through Singleplayer closes the scene world first
            ctx.runOnClient(c -> ObiStage.leaveThen(() -> c.setScreen(new SelectWorldScreen(c.currentScreen))));
            ctx.waitFor(c -> c.world == null && c.currentScreen instanceof SelectWorldScreen, 600);
            ctx.waitTicks(5);
            ctx.takeScreenshot("stage-" + name.trim() + "-left");
            System.out.println("OBI stage test " + name + ": after leaving world=" + ctx.computeOnClient(c -> c.world != null));
            ctx.setScreen(() -> new TitleScreen());
            ctx.waitTicks(5);
        }
    }
}
