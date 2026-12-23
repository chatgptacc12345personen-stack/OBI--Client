package de.onyx.cosmetics;

import de.onyx.cosmetics.compat.Blur;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gui.DrawContext;

/**
 * The one glass of all OBI menus: a thick violet pane showing the running world behind it, softened, bent at the
 * rim and tinted (assets/obi/shaders/core/glass.fsh). Places are Kit pixels. Always OBI violet, and independent of
 * the surface chosen in the launcher (Kit.style).
 *
 * 1.21.5 and older draw the menu at once: the first pane of a frame copies the picture so far (the finished world,
 * MenuHudMixin leaves out the HUD) softly into a texture of half the size (compat.Blur), and all panes read from that.
 * A frame without a pane frees the textures again (GlassFrameMixin); without glass on screen that is one comparison.
 *
 * It never fails: without a world or when shader or copy do not work, the pane is a plain violet gradient (Soft),
 * and if those shaders do not work either, plain rectangles. fill, ring, glow follow the same rule.
 */
public final class LiquidGlass {
    private LiquidGlass() {}

    /** The colour of OBI, for glass and everything on it. */
    static final int VIOLET = 0x8B5CF6;

    /** What works right now: rectangles only, Soft shapes, real glass. */
    static final int PLAIN = 0, SOFT = 1, GLASS = 2;

    /** Tint of the glass, above and below; how strong it is stands in glass.fsh. */
    private static final int TOP = 0x7C46DC, BOTTOM = 0x34166E;
    /** How far the light is bent, Kit pixels from the edge. */
    private static final float RIM = 60f;

    private static boolean copyFailed;
    private static int warned = GLASS;

    /** A pane was drawn in this or the last frame. Read once a frame by GlassFrameMixin. */
    public static boolean active;
    /** In this frame: a pane was drawn, and the world is copied. */
    private static boolean seen, copied;
    /** level() of this frame, -1 = not checked yet. */
    private static int known = -1;

    /** What can be drawn right now, checked once a frame: resources can be reloaded. */
    static int level() {
        if (active && known >= 0) return known;
        return known = check();
    }

    private static int check() {
        int l = PLAIN;
        try {
            if (Soft.usable() && Soft.works(false)) l = SOFT;
            if (l == SOFT && !copyFailed && Soft.works(true) && Blur.works()) l = GLASS;
        } catch (RuntimeException e) {
            if (l < warned) OnyxCosmetics.LOG.warn("OBI: checking the glass shaders failed", e);
        }
        if (l < warned) {
            warned = l;
            OnyxCosmetics.LOG.warn("OBI: no glass on this system, menus use {}", l == SOFT ? "a violet gradient" : "plain rectangles");
        }
        return l;
    }

    /** Copies the world once a frame; false = not possible. */
    private static boolean world(DrawContext g, Framebuffer screen) {
        if (copied) return true;
        g.draw();
        try {
            if ("nocopy".equals(System.getProperty("obi.glass"))) throw new IllegalStateException("obi.glass=nocopy"); // game test
            Blur.copy(screen);
            return copied = true;
        } catch (RuntimeException e) {
            copyFailed = true;
            known = SOFT;
            warned = SOFT;
            OnyxCosmetics.LOG.warn("OBI: copying the world for the glass failed, menus use a violet gradient", e);
            Blur.free();
            return false;
        }
    }

    /** Before a frame is drawn, only while active. */
    public static void frame() {
        active = seen;
        if (!copied) Blur.free();
        seen = copied = false;
        known = -1;
    }

    /** Game tests: are there textures right now? */
    static boolean allocated() {
        return Blur.allocated();
    }

    // ------------------------------------------------------------------ drawing in Kit pixels

    /** A pane of glass with its shadow; r = corner radius, a = how visible (0..1). */
    static void pane(DrawContext g, float x, float y, float w, float h, float r, float a) {
        if (a <= 0.01f) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!active) known = -1;
        seen = active = true;
        int l = level();
        Framebuffer screen = mc.getFramebuffer();
        boolean world = l == GLASS && mc.world != null && world(g, screen);
        glow(g, l, x + 6, y + 30, w - 12, h - 6, r, 60, Kit.al(0x78080414, a));
        if (world) {
            float u = Kit.U, k = u * Soft.sf();
            int rim = Math.max(1, Math.min(127, Math.round(Math.min(RIM, Math.min(w, h) * 0.4f) * k)));
            Soft.glass(g, Blur.ID, x * u, y * u, w * u, h * u, r * k, rim, Math.max(1, Math.min(127, Math.round(k * 32f))), screen.textureWidth, screen.textureHeight,
                Kit.al(0xFF000000 | TOP, a), Kit.al(0xFF000000 | BOTTOM, a));
            return;
        }
        fillV(g, l, x, y, w, h, r, Kit.al(0xD0482A8C, a), Kit.al(0xE0281254, a));
        ring(g, l, x + 9, y + 9, w - 18, h - 18, r - 9, 1.5f, Kit.al(0x40C4A8FF, a), Kit.al(0x28C4A8FF, a));
        ring(g, l, x, y, w, h, r, 2f, Kit.al(0xC0F0E8FF, a), Kit.al(0x70E2D2FF, a));
    }

    static void fill(DrawContext g, float x, float y, float w, float h, float r, int c) {
        fillV(g, level(), x, y, w, h, r, c, c);
    }

    /** Colour from top to bottom. */
    static void fillV(DrawContext g, float x, float y, float w, float h, float r, int top, int bottom) {
        fillV(g, level(), x, y, w, h, r, top, bottom);
    }

    /** A line along the inside of the shape. */
    static void ring(DrawContext g, float x, float y, float w, float h, float r, float px, int top, int bottom) {
        ring(g, level(), x, y, w, h, r, px, top, bottom);
    }

    /** Soft light or shadow around the shape (left out where only rectangles work). */
    static void glow(DrawContext g, float x, float y, float w, float h, float r, float blur, int c) {
        glow(g, level(), x, y, w, h, r, blur, c);
    }

    private static void fillV(DrawContext g, int l, float x, float y, float w, float h, float r, int top, int bottom) {
        float u = Kit.U;
        if (l > PLAIN) {
            Soft.fillV(g, x * u, y * u, w * u, h * u, r * u, top, bottom);
            return;
        }
        float s = Soft.sf(), k = u * s;
        var m = g.getMatrices();
        m.pushMatrix();
        m.scale(1f / s, 1f / s); // rectangles exact to the screen pixel
        g.fillGradient(Math.round(x * k), Math.round(y * k), Math.round((x + w) * k), Math.round((y + h) * k), top, bottom);
        m.popMatrix();
    }

    private static void ring(DrawContext g, int l, float x, float y, float w, float h, float r, float px, int top, int bottom) {
        float u = Kit.U, one = 1f / (u * Soft.sf());
        if (l > PLAIN) {
            Soft.ring(g, x * u, y * u, w * u, h * u, r * u, Math.max(1, Math.round(px / one)), top, bottom);
            return;
        }
        float t = Math.max(px, one);
        fillV(g, l, x, y, w, t, 0, top, top);
        fillV(g, l, x, y + h - t, w, t, 0, bottom, bottom);
        fillV(g, l, x, y + t, t, h - 2 * t, 0, top, bottom);
        fillV(g, l, x + w - t, y + t, t, h - 2 * t, 0, top, bottom);
    }

    private static void glow(DrawContext g, int l, float x, float y, float w, float h, float r, float blur, int c) {
        float u = Kit.U;
        if (l > PLAIN) Soft.glow(g, x * u, y * u, w * u, h * u, r * u, blur * u, c);
    }
}
