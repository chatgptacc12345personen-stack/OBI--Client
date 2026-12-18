package de.onyx.cosmetics;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screen.TitleScreen;

/**
 * Dev-only check (run with ONYX_ONLY=film, ONYX_FILM="dir with *.obif", optional ONYX_IMG = dir with title.png /
 * actor files, ONYX_WORLDS = comma list of film names): the world film behind the OBI main menu: flight, rest,
 * and the seamless loop.
 */
public class FilmTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"film".equals(System.getenv("ONYX_ONLY"))) return;
        Visuals.current = Visuals.parse("{\"version\":1}");
        ctx.runOnClient(c -> c.options.getMaxFps().setValue(60));
        String worlds = System.getenv().getOrDefault("ONYX_WORLDS", "ocean");
        Path films = Path.of(System.getenv("ONYX_FILM"));
        String img = System.getenv("ONYX_IMG");
        int[] at = parse(System.getenv().getOrDefault("ONYX_AT", "10,40,90,140,200,300"));
        for (String name : worlds.split(",")) {
            ctx.runOnClient(c -> ObiFilm.reset()); // the film keeps its file open
            try {
                Path dst = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics");
                Files.createDirectories(dst);
                Files.copy(films.resolve(name.trim() + ".obif"), dst.resolve("film.obif"), StandardCopyOption.REPLACE_EXISTING);
                for (String n : new String[]{"title.png", "actor.png", "actor.json", "front.png"}) {
                    Path s = img == null ? null : Path.of(img).resolve(name.trim()).resolve(n);
                    if (s != null && Files.exists(s)) Files.copy(s, dst.resolve(n), StandardCopyOption.REPLACE_EXISTING);
                    else Files.deleteIfExists(dst.resolve(n));
                }
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            ctx.runOnClient(c -> ObiImages.reset());
            ctx.runOnClient(c -> ObiTitle.reset());
            ctx.setScreen(() -> new TitleScreen());
            int last = 0;
            for (int t : at) {
                ctx.waitTicks(t - last);
                last = t;
                ctx.takeScreenshot("film-" + name.trim() + "-" + t);
            }
        }
    }

    private static int[] parse(String s) {
        String[] p = s.split(",");
        int[] r = new int[p.length];
        for (int i = 0; i < p.length; i++) r[i] = Integer.parseInt(p[i].trim());
        return r;
    }
}
