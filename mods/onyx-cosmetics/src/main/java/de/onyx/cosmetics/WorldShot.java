package de.onyx.cosmetics;

import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

/**
 * The picture of each of your worlds in the lobby. Minecraft takes one world picture only, right after a
 * world was made; OBI takes a fresh one every time you pause (so also right before you leave), without the
 * menu in it: obi-bild.png in the world folder, and Minecraft's own icon.png for the world list.
 */
public final class WorldShot {
    private WorldShot() {}

    private static final int W = 640, H = 360;
    private static volatile boolean busy;
    private static boolean wanted;
    private static final Map<String, ObiImages.Image> cache = new HashMap<>();
    private static final Map<String, Long> read = new HashMap<>();

    /** The pause menu opens in your own world: take a picture with the next frame. */
    static void want() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getServer() != null && !ObiStage.owning()) wanted = true;
    }

    /** Called right after the world is drawn, with nothing of the menu on it yet. */
    public static void afterWorld() {
        if (!wanted || busy) return;
        wanted = false;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getServer() == null || !(mc.currentScreen instanceof GameMenuScreen)) return;
        Path icon = mc.getServer().getIconFile().orElse(null);
        if (icon == null) return;
        Path big = icon.resolveSibling("obi-bild.png");
        busy = true;
        try {
            ScreenshotRecorder.takeScreenshot(mc.getFramebuffer(), img -> Util.getIoWorkerExecutor().execute(() -> save(img, icon, big)));
        } catch (RuntimeException e) {
            busy = false;
        }
    }

    private static void part(NativeImage img, NativeImage to) {
        int w = img.getWidth(), h = img.getHeight();
        float want = to.getWidth() / (float) to.getHeight();
        int cw = Math.min(w, Math.round(h * want)), ch = Math.min(h, Math.round(w / want));
        img.resizeSubRectTo((w - cw) / 2, (h - ch) / 2, cw, ch, to);
    }

    private static void save(NativeImage img, Path icon, Path big) {
        try (img; NativeImage a = new NativeImage(W, H, false); NativeImage b = new NativeImage(64, 64, false)) {
            if (!Files.isDirectory(icon.getParent())) return;
            part(img, a);
            a.writeTo(big);
            // an icon that is something else (a link, for example) is left alone
            if (!Files.exists(icon) || Files.isRegularFile(icon, LinkOption.NOFOLLOW_LINKS)) {
                part(img, b);
                b.writeTo(icon);
            }
            OnyxCosmetics.LOG.info("OBI: new picture of this world saved");
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI: world picture not saved: {}", e.toString());
        } finally {
            busy = false;
        }
    }

    /** The picture of a world (OBI's, otherwise Minecraft's icon), or null. Read again when the file changed. */
    static ObiImages.Image of(String name, Path icon) {
        if (icon == null) return null;
        Path f = icon.resolveSibling("obi-bild.png");
        if (!Files.isRegularFile(f)) f = icon;
        try {
            long at = Files.isRegularFile(f) ? Files.getLastModifiedTime(f).toMillis() : -1L;
            if (read.getOrDefault(name, -2L) == at) return cache.get(name);
            read.put(name, at);
            ObiImages.Image out = null;
            if (at >= 0) {
                try (var in = Files.newInputStream(f)) {
                    NativeImage img = NativeImage.read(in);
                    Identifier id = Identifier.of("obi", "gui/world/" + Integer.toHexString(name.hashCode()));
                    MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "obi_world", img));
                    out = new ObiImages.Image(id, img.getWidth(), img.getHeight());
                }
            }
            cache.put(name, out);
            return out;
        } catch (Exception e) {
            return null;
        }
    }
}
