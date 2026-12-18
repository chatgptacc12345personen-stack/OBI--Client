package de.onyx.cosmetics;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.text.Text;

/** Dev-only check (run with ONYX_ONLY=round7): title picture behind the title screen and the OBI loading screen. */
public class Round7Test implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"round7".equals(System.getenv("ONYX_ONLY"))) return;
        Visuals.current = Visuals.parse("{\"version\":1}");
        String pos = System.getenv("ONYX_WINPOS"); // "x,y": open the test window on another monitor
        if (pos != null && pos.contains(",")) {
            int wx = Integer.parseInt(pos.split(",")[0].trim()), wy = Integer.parseInt(pos.split(",")[1].trim());
            ctx.runOnClient(c -> org.lwjgl.glfw.GLFW.glfwSetWindowPos(c.getWindow().getHandle(), wx, wy));
        }
        // gentle on the PC: tests run next to other games
        ctx.runOnClient(c -> c.options.getMaxFps().setValue(40));
        // one server in the list, so the "continue" card of the OBI menu has something to show
        ctx.runOnClient(c -> {
            var list = new net.minecraft.client.option.ServerList(c);
            list.loadFile();
            if (list.size() == 0) {
                list.add(new net.minecraft.client.network.ServerInfo("OBI Testserver", "play.example.net", net.minecraft.client.network.ServerInfo.ServerType.OTHER), false);
                list.saveFile();
            }
        });
        String[] dirs = System.getenv("ONYX_IMG").split(";");
        for (int i = 0; i < dirs.length; i++) {
            try {
                java.nio.file.Path src = java.nio.file.Path.of(dirs[i]);
                java.nio.file.Path dst = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics");
                java.nio.file.Files.createDirectories(dst);
                for (String n : new String[]{"title.png", "logo.png", "actor.png", "actor.json"})
                    if (java.nio.file.Files.exists(src.resolve(n))) java.nio.file.Files.copy(src.resolve(n), dst.resolve(n), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                // two saved skies for the panel, and the public OBI Lobby (read only) for the chat
                java.nio.file.Files.createDirectories(dst.resolve("library"));
                java.nio.file.Files.writeString(dst.resolve("library").resolve("skies.json"),
                    "[{\"id\":\"test-a\",\"name\":\"Schwarzes Loch\",\"sky\":{\"version\":1,\"zenith\":\"05040A\",\"horizon\":\"3A1E5C\",\"stars\":1}},{\"id\":\"test-b\",\"name\":\"Silberstrom\",\"sky\":{\"version\":1,\"zenith\":\"0C1838\",\"horizon\":\"5E7FC0\",\"aurora\":1,\"auroraA\":\"5CF2D6\",\"auroraB\":\"B38CFF\"}}]");
                java.nio.file.Files.writeString(dst.resolve("library").resolve("designs.json"), "{\"current\":{\"blade\":\"katana-a\"},\"items\":[{\"id\":\"katana-a\",\"name\":\"Nacht-Katana\",\"kind\":\"tool\",\"slot\":\"blade\",\"defs\":{}},{\"id\":\"blade-b\",\"name\":\"Glutklinge\",\"kind\":\"sword\",\"slot\":\"blade\",\"defs\":{}},{\"id\":\"pick-c\",\"name\":\"Kristallhacke\",\"kind\":\"tool\",\"slot\":\"pickaxe\",\"defs\":{}}]}");
                java.nio.file.Files.writeString(dst.resolve("chat.json"), "{\"server\":\"https://obi-lobby.obiclient.workers.dev\"}");
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            ctx.runOnClient(c -> ObiImages.reset());
            ObiHome.testEntrance = 0; // walks in
            ObiHome.testTab(0);
            ctx.setScreen(() -> new TitleScreen());
            ctx.waitTicks(18);
            ctx.takeScreenshot("round10-" + i + "-walk");
            ctx.waitTicks(39);
            ctx.takeScreenshot("round10-" + i + "-pull");
            ctx.waitTicks(60);
            ctx.takeScreenshot("round10-" + i + "-idle");
            ctx.runOnClient(c -> ObiLife.showcase());
            ctx.takeScreenshot("round10-" + i + "-life");
            if (i == 0) {
                ObiHome.testTab(2);
                ctx.setScreen(() -> new TitleScreen());
                ctx.waitTicks(130);
                ctx.takeScreenshot("round10-" + i + "-chat");
                ObiHome.testTab(1);
                ctx.setScreen(() -> new TitleScreen());
                ctx.waitTicks(80);
                ctx.takeScreenshot("round11-sword");
                // back to the Minecraft sword: writes the pack and reloads behind the OBI wait screen
                ctx.runOnClient(c -> Weapons.pick("blade", null));
                ctx.waitTicks(3);
                ctx.takeScreenshot("round11-reload");
                ctx.waitFor(c -> c.getOverlay() == null);
                // all boxes folded: he waits, then unfolds his chair, sits and later stretches
                ObiHome.testTab(-1);
                ctx.setScreen(() -> new TitleScreen());
                ctx.waitTicks(80);
                ctx.takeScreenshot("round12-folded");
                // the folding chair: set down folded, legs swinging apart, open and pushed under him
                for (int ms : new int[]{250, 600, 900, 1300}) {
                    ctx.runOnClient(c -> ObiHome.testChair(ms));
                    ctx.takeScreenshot("round13-chair-" + ms);
                }
                ctx.waitTicks(100);
                ctx.takeScreenshot("round12-sit");
                ctx.waitTicks(112);
                ctx.takeScreenshot("round12-stretch");
                // click on SKY: the cord drops, he walks under it and pulls it straight down, then walks back
                ctx.runOnClient(c -> {
                    c.currentScreen.resize(c.getWindow().getScaledWidth(), c.getWindow().getScaledHeight());
                });
                ctx.waitTicks(8);
                ctx.takeScreenshot("round13-pull-walk");
                ctx.waitTicks(16);
                ctx.takeScreenshot("round13-pull-grab");
                ctx.waitTicks(14);
                ctx.takeScreenshot("round13-pull-down");
                ctx.waitTicks(40);
                ctx.takeScreenshot("round13-pull-done");
                // the other entrances: drops from the sky and lands on his feet / on his face, then waves
                for (int en = 1; en <= 1; en++) {
                    ObiHome.testEntrance = en;
                    ObiHome.testTab(-1);
                    ctx.setScreen(() -> new TitleScreen());
                    int[] at = en == 1 ? new int[]{6, 14, 22, 34} : new int[]{6, 16, 26, 38, 50};
                    int done = 0;
                    for (int tk : at) {
                        ctx.waitTicks(tk - done);
                        done = tk;
                        ctx.takeScreenshot("round14-drop" + en + "-" + tk);
                    }
                }
                ObiHome.testEntrance = 0;
                ObiHome.testTab(0);
            }
        }
        ctx.setScreen(() -> new net.minecraft.client.gui.screen.MessageScreen(net.minecraft.text.Text.translatable("menu.savingLevel")));
        ctx.waitTicks(10);
        ctx.takeScreenshot("round11-saving");
        // start sequence at fixed moments: enter, ring, loading, exit
        long[][] frames = {{250, -1}, {700, -1}, {1700, -1}, {3000, 250}, {3000, 600}};
        float[] prog = {0.05f, 0.2f, 0.6f, 1f, 1f};
        for (int i = 0; i < frames.length; i++) {
            long ms = frames[i][0], exit = frames[i][1];
            float p = prog[i];
            ctx.setScreen(() -> new Screen(Text.literal("obi loading")) {
                @Override
                public void render(DrawContext g, int mx, int my, float delta) {
                    ObiSplash.start(g, width, height, p, ms, exit);
                }
            });
            ctx.waitTicks(3);
            ctx.takeScreenshot("round8-start-" + ms + (exit >= 0 ? "-exit" + exit : ""));
        }
        ctx.setScreen(() -> new Screen(Text.literal("obi world")) {
            @Override
            public void render(DrawContext g, int mx, int my, float delta) {
                ObiSplash.world(g, width, height, 0.45f, 1500);
            }
        });
        ctx.waitTicks(3);
        ctx.takeScreenshot("round8-world");
        ctx.setScreen(() -> new TitleScreen());
        Visuals.current = null;
    }
}
