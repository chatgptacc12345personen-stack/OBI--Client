package de.onyx.cosmetics;

import net.minecraft.resource.DataPackSettings;
import net.minecraft.util.registry.DynamicRegistryManager;
import net.minecraft.util.registry.Registry;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameMode;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.level.LevelInfo;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.ParentElement;
import net.minecraft.client.gui.screen.SaveLevelScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.world.CreateWorldScreen;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableText;
import net.minecraft.world.GameRules;
import net.minecraft.client.world.GeneratorType;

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
                runOnClient(c -> { c.options.pauseOnLostFocus = false; c.options.tutorialStep = net.minecraft.client.tutorial.TutorialStep.NONE; });
                new VersionTest().runTest(this);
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

    /**
     * Like Fabric's TestWorldBuilder with its consistent settings: flat, seed 1, no structures, no day/weather/mob cycle.
     * 1.18.2 has no WorldCreator: the world is made directly with the integrated server loader, without the screen,
     * like the demo world of the title screen (MinecraftClient.createWorld). The flat type is private in 1.18.2: read here by name.
     */
    public final class WorldBuilder {
        public World create() {
            runOnClient(c -> {
                GameRules rules = new GameRules();
                rules.get(GameRules.DO_DAYLIGHT_CYCLE).set(false, null);
                rules.get(GameRules.DO_WEATHER_CYCLE).set(false, null);
                rules.get(GameRules.DO_MOB_SPAWNING).set(false, null);
                rules.get(GameRules.SEND_COMMAND_FEEDBACK).set(false, null); // keeps the chat (and the pictures) clear of command echoes
                LevelInfo info = new LevelInfo("OBI Test", GameMode.SURVIVAL, false, Difficulty.NORMAL, true, rules, DataPackSettings.SAFE_MODE);
                DynamicRegistryManager registries = DynamicRegistryManager.createAndLoad();
                // by the order of the constants, not by name: a finished game has other names (DEFAULT is the first, FLAT the second)
                GeneratorType flatType = null;
                try {
                    int n = 0;
                    for (var f : GeneratorType.class.getDeclaredFields()) {
                        if (f.getType() != GeneratorType.class || n++ != 1) continue;
                        f.setAccessible(true);
                        flatType = (GeneratorType) f.get(null);
                    }
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError("no flat world type", e);
                }
                GeneratorOptions flat = flatType.createDefaultOptions(registries, 1L, false, false);
                c.createWorld("obi-test", info, registries, flat);
            });
            // like Fabric's waitForWorldLoad: the integrated server runs and the player is in the world
            waitFor(c -> c.getServer() != null && c.world != null && c.player != null && c.currentScreen == null, 20 * 60 * 10);
            return new World(computeOnClient(MinecraftClient::getServer));
        }
    }

    private static PressableWidget button(ParentElement parent, String key) {
        for (Element e : parent.children()) {
            if (e instanceof PressableWidget b && b.getMessage() instanceof TranslatableText t && t.getKey().equals(key)) return b;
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
            server.submit(() -> server.getCommandManager().execute(server.getCommandSource(), command)).join();
        }

        /** Leaves and saves the world like the pause menu, back to the title screen. */
        @Override
        public void close() {
            runOnClient(c -> {
                if (c.world != null) c.world.disconnect();
                c.disconnect(new net.minecraft.client.gui.screen.SaveLevelScreen(new net.minecraft.text.TranslatableText("menu.savingLevel")));
                c.setScreen(new TitleScreen());
            });
            waitFor(c -> c.world == null && c.getServer() == null, 20 * 60 * 5);
        }
    }
}
