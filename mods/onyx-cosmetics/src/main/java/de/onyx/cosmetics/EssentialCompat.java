package de.onyx.cosmetics;

import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;

/**
 * Essential (a popular mod) lays its side bars (player preview, wardrobe, social, update notes) over the
 * title screen, right on top of the OBI main menu. While the OBI main menu is open, Essential's own
 * "Essential menu: Off" layout is used; as soon as you leave it (world, pause menu, any other screen)
 * your Essential setting comes back. The setting to restore is noted in config/obi-cosmetics/essential.txt,
 * so even after quitting straight from the title screen it is put back at the next start. Without
 * Essential, or if Essential changes its code, this does nothing.
 */
public final class EssentialCompat {
    private EssentialCompat() {}

    private static boolean failed;
    private static Object saved; // the user's layout while we hold it on OFF
    private static boolean restoredAtStart;

    private static Path note() {
        return FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics").resolve("essential.txt");
    }

    private static Object config() throws Exception {
        Class<?> c = Class.forName("gg.essential.config.EssentialConfig", false, MinecraftClient.class.getClassLoader());
        return c.getField("INSTANCE").get(null);
    }

    private static Object layout(String name) throws Exception {
        Class<?> e = Class.forName("gg.essential.config.EssentialConfig$EssentialMenuLayout", false, MinecraftClient.class.getClassLoader());
        for (Object o : e.getEnumConstants()) if (((Enum<?>) o).name().equals(name)) return o;
        return null;
    }

    private static Object get(Object cfg) throws Exception {
        return cfg.getClass().getMethod("getEssentialMenuLayout").invoke(cfg);
    }

    private static void set(Object cfg, Object v) throws Exception {
        Class<?> e = Class.forName("gg.essential.config.EssentialConfig$EssentialMenuLayout", false, MinecraftClient.class.getClassLoader());
        cfg.getClass().getMethod("setEssentialMenuLayout", e).invoke(cfg, v);
    }

    /** Once per client tick. */
    public static void tick(MinecraftClient mc) {
        if (failed) return;
        try {
            if (!restoredAtStart) {
                restoredAtStart = true;
                if (Files.isRegularFile(note())) {
                    Object cfg = config();
                    Object back = layout(Files.readString(note()).trim());
                    if (back != null) set(cfg, back);
                    Files.deleteIfExists(note());
                }
            }
            boolean home = ObiHome.active() && (mc.currentScreen instanceof TitleScreen
                || mc.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen p && p.shouldShowMenu());
            if (home && saved == null) {
                Object cfg = config();
                Object now = get(cfg), off = layout("OFF");
                if (off == null || now == off) return;
                saved = now;
                Files.createDirectories(note().getParent());
                Files.writeString(note(), ((Enum<?>) now).name());
                set(cfg, off);
            } else if (!home && saved != null) {
                set(config(), saved);
                saved = null;
                Files.deleteIfExists(note());
            }
        } catch (ClassNotFoundException e) {
            failed = true; // no Essential
        } catch (Throwable e) {
            failed = true;
            OnyxCosmetics.LOG.warn("OBI: Essential menu could not be adjusted: {}", e.toString());
        }
    }
}
