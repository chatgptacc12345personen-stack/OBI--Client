package de.onyx.cosmetics;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import org.lwjgl.glfw.GLFW;

/**
 * Dev-only check of the glass (run with ONYX_ONLY=glass, or glassbench for the measuring alone): LiquidGlass and GlassUi over a
 * real world, in front of snow, in badlands and in a dark cave, in three window sizes; both ways it falls back (really broken
 * shaders in a resource pack, a copy that throws), with clicks and a resource reload in each; the textures are freed; and FPS.
 * With Iris (gradlew prodClient -Pextra=...) ONYX_SHADERS = a shader pack zip takes pictures with it.
 */
public class GlassTest implements FabricClientGameTest {
    private static final int[][] SIZES = {{1920, 1080}, {1280, 720}, {2560, 1080}};
    private GlassScreen open;

    @Override
    public void runTest(ClientGameTestContext ctx) {
        String only = System.getenv("ONYX_ONLY");
        if (!"glass".equals(only) && !"glassbench".equals(only)) return;
        size(ctx, SIZES[0]);
        ctx.runOnClient(c -> { c.options.getMaxFps().setValue(60); c.options.getViewDistance().setValue(12); });
        try (var world = ctx.worldBuilder().setUseConsistentSettings(false).adjustSettings(s -> { s.setSeed("obi"); s.setGameMode(net.minecraft.client.gui.screen.world.WorldCreator.Mode.CREATIVE); }).create()) {
            var s = world.getServer();
            for (String cmd : new String[]{"gamerule advance_time false", "gamerule advance_weather false", "gamerule spawn_mobs false", "gamerule send_command_feedback false", "gamerule log_admin_commands false", "weather clear", "time set 3000", "kill @e[type=!player]"}) s.runCommand(cmd);
            if ("glassbench".equals(only)) {
                BlockPos p = place(ctx, s, "wooded_badlands");
                look(ctx, s, p, 200, 12);
                bench(ctx);
                return;
            }
            look(ctx, s, place(ctx, s, "wooded_badlands"), 200, 12);
            shaders(ctx);
            views(ctx, "mesa", new int[][]{SIZES[0]});
            BlockPos snow = place(ctx, s, "snowy_plains");
            look(ctx, s, snow, 150, 24);
            views(ctx, "snow", SIZES);
            clicks(ctx);
            freed(ctx);
            fallbacks(ctx, "snow");
            cave(ctx, s, snow);
            views(ctx, "cave", SIZES);
        }
    }

    // ------------------------------------------------------------------ places

    /** Flies above the nearest place of this biome. */
    private static BlockPos place(ClientGameTestContext ctx, TestServerContext s, String biome) {
        BlockPos p = s.computeOnServer(sv -> {
            var w = sv.getOverworld();
            var key = RegistryKey.of(RegistryKeys.BIOME, Identifier.ofVanilla(biome));
            var hit = w.locateBiome(e -> e.matchesKey(key), new BlockPos(0, 80, 0), 6400, 32, 64);
            BlockPos at = hit == null ? new BlockPos(0, 0, 0) : hit.getFirst();
            w.getChunk(at);
            return w.getTopPosition(Heightmap.Type.MOTION_BLOCKING, at);
        });
        System.out.println("[OBI-TEST] " + biome + " at " + p);
        return p;
    }

    private static void look(ClientGameTestContext ctx, TestServerContext s, BlockPos p, int yaw, int pitch) {
        s.runCommand("gamemode spectator @a");
        s.runCommand("tp @p " + p.getX() + " " + (p.getY() + 14) + " " + p.getZ() + " " + yaw + " " + pitch);
        ctx.waitTicks(260); // chunks are made and drawn
    }

    private static void cave(ClientGameTestContext ctx, TestServerContext s, BlockPos p) {
        String at = "execute positioned " + p.getX() + " -30 " + p.getZ() + " run ";
        for (String cmd : new String[]{"fill ~-9 ~ ~-9 ~9 ~6 ~9 deepslate", "fill ~-8 ~1 ~-8 ~8 ~5 ~8 air", "fill ~-8 ~1 ~8 ~8 ~3 ~8 deepslate_diamond_ore", "setblock ~5 ~1 ~6 lantern",
            "setblock ~-5 ~3 ~7 wall_torch[facing=north]", "setblock ~-5 ~3 ~8 deepslate", "fill ~-2 ~1 ~7 ~1 ~1 ~7 amethyst_block"}) s.runCommand(at + cmd);
        s.runCommand("tp @p " + p.getX() + " -29 " + (p.getZ() - 6) + " 0 0");
        ctx.waitTicks(80);
    }

    // ------------------------------------------------------------------ pictures

    /** The game draws in this size; the real window stays small on the second monitor. */
    private static void size(ClientGameTestContext ctx, int[] wh) {
        ctx.getInput().resizeWindow(wh[0], wh[1]);
        String pos = System.getenv("ONYX_WINPOS");
        if (pos != null && pos.contains(",")) ctx.runOnClient(c -> {
            GLFW.glfwSetWindowSize(c.getWindow().getHandle(), 854, 480);
            GLFW.glfwSetWindowPos(c.getWindow().getHandle(), Integer.parseInt(pos.split(",")[0].trim()), Integer.parseInt(pos.split(",")[1].trim()));
        });
        ctx.waitTicks(3);
    }

    private void open(ClientGameTestContext ctx, boolean settings) {
        ctx.runOnClient(c -> c.setScreen(open = new GlassScreen(settings)));
        ctx.waitTicks(4);
    }

    private static void close(ClientGameTestContext ctx) {
        ctx.runOnClient(c -> c.setScreen(null));
        ctx.waitTicks(3);
    }

    private void views(ClientGameTestContext ctx, String name, int[][] sizes) {
        for (int[] wh : sizes) {
            size(ctx, wh);
            for (boolean st : new boolean[]{false, true}) {
                open(ctx, st);
                level(ctx, LiquidGlass.GLASS, name);
                ctx.takeScreenshot("glass-" + name + "-" + (st ? "settings" : "page") + "-" + wh[0] + "x" + wh[1]);
            }
            close(ctx);
        }
        size(ctx, SIZES[0]);
    }

    // ------------------------------------------------------------------ checks

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("glass: " + what);
    }

    private static void level(ClientGameTestContext ctx, int want, String where) {
        int l = ctx.computeOnClient(c -> LiquidGlass.level());
        check(l == want, where + ": level " + l + " instead of " + want);
        boolean tex = ctx.computeOnClient(c -> LiquidGlass.allocated());
        check(tex == (want == LiquidGlass.GLASS), where + ": textures " + tex);
    }

    private static void click(ClientGameTestContext ctx, float[] kit) {
        double[] at = ctx.computeOnClient(c -> new double[]{kit[0] * Kit.U * c.getWindow().getScaleFactor(), kit[1] * Kit.U * c.getWindow().getScaleFactor()});
        ctx.getInput().setCursorPos(at[0], at[1]);
        ctx.waitTick();
        ctx.getInput().pressMouse(0);
        ctx.waitTick();
    }

    /** Switch and slider react to the mouse where they are drawn. */
    private void clicks(ClientGameTestContext ctx) {
        open(ctx, false);
        boolean was = open.on[7];
        click(ctx, open.toggleAt(7));
        check(open.on[7] != was, "the switch did not react");
        open(ctx, true);
        click(ctx, open.sliderMiddle(0));
        check(Math.abs(open.sliders[0] - 0.5f) < 0.02f, "the slider is at " + open.sliders[0]);
        close(ctx);
        ctx.getInput().setCursorPos(5, 5);
    }

    private static void freed(ClientGameTestContext ctx) {
        check(!ctx.computeOnClient(c -> LiquidGlass.allocated() || LiquidGlass.active), "closed, but the textures are still there");
    }

    // ------------------------------------------------------------------ fallbacks

    private void fallbacks(ClientGameTestContext ctx, String name) {
        // the copy throws while the menu is open: gradient from the next frame on, back to glass after a reload
        System.setProperty("obi.glass", "nocopy");
        fallback(ctx, LiquidGlass.SOFT, name + "-fallback-nocopy");
        System.clearProperty("obi.glass");
        reload(ctx);
        open(ctx, false);
        level(ctx, LiquidGlass.GLASS, "after the reload");
        close(ctx);
        // broken shaders, loaded like any resource pack
        pack(ctx, "glass", true);
        fallback(ctx, LiquidGlass.SOFT, name + "-fallback-soft");
        pack(ctx, "soft", true);
        fallback(ctx, LiquidGlass.PLAIN, name + "-fallback-plain");
        pack(ctx, "soft", false);
        pack(ctx, "glass", false);
        open(ctx, false);
        level(ctx, LiquidGlass.GLASS, "without the broken packs");
        close(ctx);
        freed(ctx);
    }

    private void fallback(ClientGameTestContext ctx, int want, String name) {
        for (boolean st : new boolean[]{false, true}) {
            open(ctx, st);
            level(ctx, want, name);
            ctx.takeScreenshot("glass-" + name + (st ? "-settings" : "-page"));
        }
        clicks(ctx);
    }

    private static void reload(ClientGameTestContext ctx) {
        ctx.runOnClient(MinecraftClient::reloadResources);
        ctx.waitFor(c -> c.getOverlay() == null, 1200);
        ctx.waitTicks(20);
    }

    /** Copies a broken shader out of the test's resources into a resource pack and switches it on or off. */
    private static void pack(ClientGameTestContext ctx, String name, boolean on) {
        String id = "obi-broken-" + name, file = "assets/obi/shaders/core/" + name + ".fsh";
        Path dir = FabricLoader.getInstance().getGameDir().resolve("resourcepacks").resolve(id);
        try {
            Files.createDirectories(dir.resolve(file).getParent());
            Files.writeString(dir.resolve("pack.mcmeta"), "{\"pack\":{\"description\":\"OBI test\",\"pack_format\":34,\"supported_formats\":[34,999],\"min_format\":34,\"max_format\":999}}");
            Path from = FabricLoader.getInstance().getModContainer("onyx-cosmetics-test").orElseThrow().findPath("obi-broken/" + name + "/" + file).orElseThrow();
            Files.writeString(dir.resolve(file), Files.readString(from));
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
        ctx.runOnClient(c -> {
            var m = c.getResourcePackManager();
            m.scanPacks();
            if (on) check(m.enable("file/" + id), "the pack " + id + " was not found");
            else m.disable("file/" + id);
        });
        reload(ctx);
    }

    // ------------------------------------------------------------------ Iris

    private void shaders(ClientGameTestContext ctx) {
        String zip = System.getenv("ONYX_SHADERS");
        if (zip == null || zip.isEmpty() || !FabricLoader.getInstance().isModLoaded("iris")) return;
        try {
            Path from = Path.of(zip), dir = Files.createDirectories(FabricLoader.getInstance().getGameDir().resolve("shaderpacks"));
            Files.copy(from, dir.resolve(from.getFileName()), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            Files.writeString(FabricLoader.getInstance().getConfigDir().resolve("iris.properties"), "enableShaders=true\nshaderPack=" + from.getFileName() + "\n");
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
        iris(ctx);
        views(ctx, "iris", new int[][]{SIZES[0]});
        try {
            Files.writeString(FabricLoader.getInstance().getConfigDir().resolve("iris.properties"), "enableShaders=false\n");
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
        iris(ctx);
    }

    private static void iris(ClientGameTestContext ctx) {
        ctx.runOnClient(c -> {
            try {
                Class.forName("net.irisshaders.iris.Iris").getMethod("reload").invoke(null);
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
        });
        ctx.waitTicks(120);
    }

    // ------------------------------------------------------------------ FPS

    private void bench(ClientGameTestContext ctx) {
        ctx.runOnClient(VersionTest::unlimited);
        StringBuilder out = new StringBuilder();
        String[] names = {"no menu", "menu without glass", "menu with glass", "closed again"};
        for (int[] wh : new int[][]{SIZES[0], {3840, 2160}}) {
            size(ctx, wh);
            List<List<Double>> all = new ArrayList<>();
            for (String n : names) all.add(new ArrayList<>());
            for (int r = 0; r < 5; r++) for (int i = 0; i < names.length; i++) {
                int k = i;
                ctx.runOnClient(c -> {
                    GlassScreen sc = new GlassScreen(false);
                    sc.noItems = true;
                    sc.noGlass = k == 1;
                    c.setScreen(k == 1 || k == 2 ? sc : null);
                });
                ctx.waitTicks(30);
                double sum = 0;
                for (int n = 0; n < 5; n++) {
                    ctx.waitTicks(20);
                    sum += ctx.computeOnClient(MinecraftClient::getCurrentFps);
                }
                all.get(i).add(sum / 5);
            }
            for (int i = 0; i < names.length; i++) {
                List<Double> l = all.get(i);
                l.sort(Double::compare);
                double fps = l.get(l.size() / 2);
                out.append(String.format(Locale.ROOT, "%dx%d  %-20s %6.0f fps  %6.3f ms  all=%s%n", wh[0], wh[1], names[i], fps, 1000 / fps, l.stream().map(Math::round).toList()));
            }
            close(ctx);
            freed(ctx);
        }
        System.out.println("[OBI-BENCH]\n" + out);
        try {
            Files.writeString(FabricLoader.getInstance().getGameDir().resolve("obi-glass-bench.txt"), out.toString());
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
    }
}
