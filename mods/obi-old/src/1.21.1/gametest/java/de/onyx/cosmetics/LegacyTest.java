package de.onyx.cosmetics;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.ParentElement;
import net.minecraft.client.gui.screen.MessageScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.world.CreateWorldScreen;
import net.minecraft.client.gui.screen.world.WorldCreator;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.world.GameRules;
import net.minecraft.world.gen.WorldPresets;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Dev-only game test for 1.21.3 and older, which have no Fabric client gametest API (it starts with 1.21.4).
 * Started with -Dobi.legacytest (gradlew runLegacyTest), it walks VersionTest on its own thread with the same calls
 * as Fabric's ClientGameTestContext: waiting ticks, running code on the client, screenshots, a flat test world,
 * key presses. Unlike Fabric's, the game is not paused between the steps, so waits are counted in real ticks.
 * The game closes at the end; a failure ends it with exit code 1.
 */
public final class LegacyTest implements ClientModInitializer {
    private static final Object LOCK = new Object();
    private static long ticks;
    private int shots;

    @Override
    public void onInitializeClient() {
        if (System.getProperty("obi.legacytest") == null) return;
        ClientTickEvents.END_CLIENT_TICK.register(c -> { synchronized (LOCK) { ticks++; LOCK.notifyAll(); } });
        Thread t = new Thread(() -> {
            try {
                // like Fabric: wait until the game has loaded and shows its first screen
                waitFor(c -> c.getOverlay() == null && c.currentScreen != null, 20 * 60 * 10);
                runOnClient(c -> { c.options.pauseOnLostFocus = false; c.options.onboardAccessibility = false; c.options.tutorialStep = net.minecraft.client.tutorial.TutorialStep.NONE; });
                if ("glassmenu".equals(System.getenv("ONYX_ONLY"))) {
                    getInput().alone();
                    new GlassMenuTest().runTest(this);
                }
                else new VersionTest().runTest(this);
                System.out.println("[OBI-TEST] done");
                runOnClient(MinecraftClient::scheduleStop);
            } catch (Throwable e) {
                System.out.println("[OBI-TEST] FAILED " + e);
                e.printStackTrace(System.out);
                Runtime.getRuntime().halt(1);
            }
        }, "OBI legacy test");
        t.setDaemon(true);
        t.start();
    }

    // ------------------------------------------------------------ the calls of ClientGameTestContext

    public void waitTicks(int n) {
        synchronized (LOCK) {
            long end = ticks + n;
            while (ticks < end) {
                try { LOCK.wait(); } catch (InterruptedException e) { throw new RuntimeException(e); }
            }
        }
    }

    public void runOnClient(Consumer<MinecraftClient> action) {
        MinecraftClient c = MinecraftClient.getInstance();
        c.submit(() -> action.accept(c)).join();
    }

    public <T> T computeOnClient(Function<MinecraftClient, T> f) {
        MinecraftClient c = MinecraftClient.getInstance();
        return c.submit(() -> f.apply(c)).join();
    }

    public void waitFor(Predicate<MinecraftClient> done, int maxTicks) {
        for (int i = 0; i <= maxTicks; i++) {
            if (computeOnClient(done::test)) return;
            waitTicks(1);
        }
        throw new AssertionError("timed out after " + maxTicks + " ticks");
    }

    /** Saved like Fabric's: screenshots/0000_name.png in the run folder. */
    public void takeScreenshot(String name) {
        String file = String.format("%04d_%s.png", shots++, name);
        runOnClient(c -> ScreenshotRecorder.saveScreenshot(c.runDirectory, file, c.getFramebuffer(), m -> {}));
    }

    public Input getInput() { return new Input(); }

    public WorldBuilder worldBuilder() { return new WorldBuilder(); }

    public final class Input {
        /** As if GLFW had reported it; the methods are private, their names those of the development game. */
        private void report(Object to, String method, Object... args) {
            runOnClient(c -> {
                try {
                    for (var m : to.getClass().getDeclaredMethods()) if (m.getName().equals(method) && m.getParameterCount() == args.length + 1) {
                        Object[] all = new Object[args.length + 1];
                        all[0] = c.getWindow().getHandle();
                        System.arraycopy(args, 0, all, 1, args.length);
                        m.setAccessible(true);
                        m.invoke(to, all);
                        return;
                    }
                    throw new AssertionError("no " + method);
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(e);
                }
            });
        }

        /** The real mouse and keyboard no longer reach this window, only what the test presses. */
        void alone() {
            runOnClient(c -> {
                long w = c.getWindow().getHandle();
                org.lwjgl.glfw.GLFW.glfwSetCursorPosCallback(w, null);
                org.lwjgl.glfw.GLFW.glfwSetMouseButtonCallback(w, null);
                org.lwjgl.glfw.GLFW.glfwSetScrollCallback(w, null);
                org.lwjgl.glfw.GLFW.glfwSetKeyCallback(w, null);
                org.lwjgl.glfw.GLFW.glfwSetCharModsCallback(w, null);
            });
        }

        public void setCursorPos(double x, double y) {
            report(MinecraftClient.getInstance().mouse, "onCursorPos", x, y);
        }

        public void pressMouse(int button) {
            report(MinecraftClient.getInstance().mouse, "onMouseButton", button, 1, 0);
            waitTicks(1);
            report(MinecraftClient.getInstance().mouse, "onMouseButton", button, 0, 0);
        }

        public void holdKey(int key) {
            report(MinecraftClient.getInstance().keyboard, "onKey", key, 0, 1, 0);
        }

        public void releaseKey(int key) {
            report(MinecraftClient.getInstance().keyboard, "onKey", key, 0, 0, 0);
        }

        public void typeChars(String text) {
            text.codePoints().forEach(p -> report(MinecraftClient.getInstance().keyboard, "onChar", p, 0));
        }

        public void resizeWindow(int w, int h) {
            runOnClient(c -> org.lwjgl.glfw.GLFW.glfwSetWindowSize(c.getWindow().getHandle(), w, h));
            waitTicks(2);
        }

        private InputUtil.Key key(KeyBinding k) { return InputUtil.fromTranslationKey(k.getBoundKeyTranslationKey()); }

        public void holdKeyFor(Function<GameOptions, KeyBinding> which, int n) {
            runOnClient(c -> KeyBinding.setKeyPressed(key(which.apply(c.options)), true));
            waitTicks(n);
            runOnClient(c -> KeyBinding.setKeyPressed(key(which.apply(c.options)), false));
        }

        public void pressKey(Function<GameOptions, KeyBinding> which) {
            runOnClient(c -> { InputUtil.Key k = key(which.apply(c.options)); KeyBinding.setKeyPressed(k, true); KeyBinding.onKeyPressed(k); });
            waitTicks(1);
            runOnClient(c -> KeyBinding.setKeyPressed(key(which.apply(c.options)), false));
        }
    }

    /** Like Fabric's TestWorldBuilder with its consistent settings: flat, seed 1, no structures, no day/weather/mob cycle. */
    public final class WorldBuilder {
        public World create() {
            runOnClient(c -> {
                // 1.21.1: create() loads the data packs right away and then opens the screen
                CreateWorldScreen.create(c, c.currentScreen);
                if (!(c.currentScreen instanceof CreateWorldScreen s)) throw new AssertionError("CreateWorldScreen.create did not open the screen");
                WorldCreator w = s.getWorldCreator();
                var flat = w.getGeneratorOptionsHolder().getCombinedRegistryManager().get(RegistryKeys.WORLD_PRESET)
                    .getEntry(WorldPresets.FLAT).orElseThrow();
                w.setWorldType(new WorldCreator.WorldType(flat));
                w.setSeed("1");
                w.setGenerateStructures(false);
                w.getGameRules().get(GameRules.DO_DAYLIGHT_CYCLE).set(false, null);
                w.getGameRules().get(GameRules.DO_WEATHER_CYCLE).set(false, null);
                w.getGameRules().get(GameRules.DO_MOB_SPAWNING).set(false, null);
                PressableWidget b = button(s, "selectWorld.create");
                if (b == null) throw new AssertionError("no create button");
                b.onPress();
            });
            // like Fabric's waitForWorldLoad: the integrated server runs and the player is in the world
            waitFor(c -> c.getServer() != null && c.world != null && c.player != null && c.currentScreen == null, 20 * 60 * 10);
            return new World(computeOnClient(MinecraftClient::getServer));
        }
    }

    private static PressableWidget button(ParentElement parent, String key) {
        for (Element e : parent.children()) {
            if (e instanceof PressableWidget b && b.getMessage().getContent() instanceof TranslatableTextContent t && t.getKey().equals(key)) return b;
            if (e instanceof ParentElement p) {
                PressableWidget b = button(p, key);
                if (b != null) return b;
            }
        }
        return null;
    }

    public final class World implements AutoCloseable {
        private final MinecraftServer server;
        World(MinecraftServer server) { this.server = server; }

        public World getServer() { return this; }

        public void runCommand(String command) {
            server.submit(() -> server.getCommandManager().executeWithPrefix(server.getCommandSource(), command)).join();
        }

        /** Leaves and saves the world like the pause menu, back to the title screen. */
        @Override
        public void close() {
            runOnClient(c -> {
                if (c.world != null) c.world.disconnect();
                c.disconnect(new MessageScreen(Text.translatable("menu.savingLevel")));
                c.setScreen(new TitleScreen());
            });
            waitFor(c -> c.world == null && c.getServer() == null, 20 * 60 * 5);
        }
    }
}
