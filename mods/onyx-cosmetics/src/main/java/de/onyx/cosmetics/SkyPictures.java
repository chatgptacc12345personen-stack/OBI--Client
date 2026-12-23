package de.onyx.cosmetics;

import de.onyx.cosmetics.fx.SkyPaint;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/** The pictures of skies in the menu. Each place has its own; it is painted beside the game and the old one stays until the new one is there. */
final class SkyPictures {
    private SkyPictures() {}

    /** How Minecraft's own sky looks in the pictures. */
    static final SkyConfig MINECRAFT = SkyConfig.parse("{\"zenith\":\"78a7ff\",\"mid\":\"9cc0ff\",\"horizon\":\"c8deff\",\"dark\":false}");
    private static final ExecutorService PAINTER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "OBI sky pictures");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });

    private static final class Pic {
        SkyConfig of, next;
        int w, h, nw, nh;
        ObiImages.Image image;
        CompletableFuture<int[]> job;
    }

    private static final Map<String, Pic> PICS = new HashMap<>();
    private static int made;

    /** Fills the place with the sky; place: its name, one for every spot of the screen. */
    static void draw(DrawContext g, String place, SkyConfig c, SkyPaint.View v, float x, float y, float w, float h, float r, float a) {
        Pic p = PICS.computeIfAbsent(place, k -> new Pic());
        SkyConfig s = c == null ? MINECRAFT : c;
        // as large as it is on the screen; the big preview stays a little soft instead of costing time
        float k = Kit.U * MinecraftClient.getInstance().getWindow().getScaleFactor() * Math.min(1f, 640f / w);
        int pw = Math.max(8, Math.round(w * k)), ph = Math.max(8, Math.round(h * k));
        if (p.job != null && p.job.isDone()) {
            CompletableFuture<int[]> job = p.job;
            p.job = null;
            p.of = p.next;
            p.w = p.nw;
            p.h = p.nh;
            if (job.isCompletedExceptionally()) OnyxCosmetics.LOG.warn("OBI: could not paint a sky for the menu: {}", place);
            else show(p, job.join());
        }
        if (p.job == null && (p.of != s || p.w != pw || p.h != ph)) {
            p.next = s;
            p.nw = pw;
            p.nh = ph;
            p.job = CompletableFuture.supplyAsync(() -> SkyPaint.paint(s, pw, ph, v), PAINTER);
        }
        if (p.image != null) GlassUi.picture(g, p.image, x, y, w, h, r, a);
        else LiquidGlass.fillV(g, x, y, w, h, r, Kit.al(0xFF000000 | s.zenith(), a), Kit.al(0xFF000000 | s.horizon(), a));
    }

    private static void show(Pic p, int[] px) {
        NativeImage n = new NativeImage(p.w, p.h, false);
        for (int y = 0; y < p.h; y++) for (int x = 0; x < p.w; x++) n.setColorArgb(x, y, px[y * p.w + x]);
        Identifier id = Identifier.of("obi", "gui/sky/p" + made++);
        MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "obi_sky", n));
        drop(p);
        p.image = new ObiImages.Image(id, p.w, p.h);
    }

    private static void drop(Pic p) {
        if (p.image == null) return;
        Identifier old = p.image.id();
        MinecraftClient mc = MinecraftClient.getInstance();
        mc.send(() -> mc.getTextureManager().destroyTexture(old)); // not before this frame is drawn
        p.image = null;
    }

    /** The menu is closed: nothing of it stays in memory. */
    static void free() {
        PICS.values().forEach(SkyPictures::drop);
        PICS.clear();
        SkyPaint.free();
    }

    /** Every picture that is wanted is there (game tests). */
    static boolean ready() {
        return PICS.values().stream().allMatch(p -> p.job == null && p.image != null);
    }
}
