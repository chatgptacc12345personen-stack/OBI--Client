package de.onyx.cosmetics;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;

/**
 * OBI menu look (title screen and menus without a world): a calm obsidian gradient instead of the
 * panorama, and flat dark buttons with a violet edge on hover. Purely visual, every button keeps its
 * text, size and function. Switch: "menu" in the visuals file (on by default).
 */
public final class MenuStyle {
    private MenuStyle() {}

    public static boolean on() {
        Visuals v = Visuals.current;
        return v != null && v.menu && !ObiHome.vanilla;
    }

    /**
     * Where the title picture lies: {x, y, width, height} in GUI units. It covers the screen a little
     * zoomed in and drifts very slowly (about a minute per round), so the menu feels alive without
     * anything jumping. Shared with Glass, so the frosted panels show the same spot of the picture.
     */
    static float[] frame(int w, int h, ObiImages.Image t) {
        if (ObiFilm.image() != null) {
            // the film brings its own camera: the picture just covers the screen, still
            float k = Math.max(w / (float) t.w(), h / (float) t.h());
            return new float[]{(w - t.w() * k) / 2f, (h - t.h() * k) / 2f, t.w() * k, t.h() * k};
        }
        float in = intro();
        // when the menu first appears the camera moves in once, slower and slower, and stays there
        float k = Math.max(w / (float) t.w(), h / (float) t.h()) * (1f + 0.09f * in);
        float dw = t.w() * k, dh = t.h() * k;
        double s = net.minecraft.util.Util.getMeasuringTimeMs() / 1000.0;
        float px = (float) Math.sin(s * 0.11), py = (float) Math.sin(s * 0.083 + 1.3);
        return new float[]{(w - dw) / 2f + px * (dw - w) * 0.45f * in, (h - dh) / 2f + py * (dh - h) * 0.45f * in, dw, dh};
    }

    /** Length of the camera's way in, in ms of menu time. */
    static final float INTRO_MS = 3000f;

    /** 0..1 along the one way in per game session (fast first, settling gently), 1 afterwards. */
    static float intro() {
        float t = Math.min(1f, ObiTitle.tick() / INTRO_MS);
        return 1f - (1f - t) * (1f - t) * (1f - t);
    }

    public static void background(DrawContext g, int w, int h) {
        ObiImages.Image film = ObiFilm.image();
        if (film != null) {
            // your OBI world film: camera flight into the scene, then the still scene in a seamless loop
            float ms = ObiTitle.tick();
            ObiFilm.update(ms);
            float[] f = frame(w, h, film);
            var m = g.getMatrices();
            m.pushMatrix();
            m.translate(f[0], f[1]);
            m.scale(f[2] / film.w(), f[3] / film.h());
            g.drawTexture(RenderPipelines.GUI_TEXTURED, film.id(), 0, 0, 0f, 0f, film.w(), film.h(), film.w(), film.h());
            m.popMatrix();
            g.fillGradient(0, 0, w, h / 3, 0x50000000, 0x00000000);
            float dark = 1f - Math.min(1f, ms / 450f);
            if (dark > 0.01f) g.fill(0, 0, w, h, Glass.alpha(0xFF0B0912, dark));
            return;
        }
        ObiImages.Image t = ObiImages.title();
        float cover = ObiStage.cover();
        if (cover <= 0f) {
            // the live scene: the world itself is the background, only a soft shade at the top
            g.fillGradient(0, 0, w, h / 3, 0x40000000, 0x00000000);
            return;
        }
        if (t != null && cover < 1f) {
            // the still picture fades away once the live world is built behind it
            float[] f = frame(w, h, t);
            var m = g.getMatrices();
            m.pushMatrix();
            m.translate(f[0], f[1]);
            m.scale(f[2] / t.w(), f[3] / t.h());
            g.drawTexture(RenderPipelines.GUI_TEXTURED, t.id(), 0, 0, 0f, 0f, t.w(), t.h(), t.w(), t.h(), t.w(), t.h(), Glass.alpha(0xFFFFFFFF, cover));
            m.popMatrix();
            g.fillGradient(0, 0, w, h / 3, 0x40000000, 0x00000000);
            return;
        }
        if (t != null) {
            // your OBI world, covering the screen (cropped, never stretched), drawn with sub-pixel motion
            float[] f = frame(w, h, t);
            var m = g.getMatrices();
            m.pushMatrix();
            m.translate(f[0], f[1]);
            m.scale(f[2] / t.w(), f[3] / t.h());
            g.drawTexture(RenderPipelines.GUI_TEXTURED, t.id(), 0, 0, 0f, 0f, t.w(), t.h(), t.w(), t.h());
            m.popMatrix();
            g.fillGradient(0, 0, w, h / 3, 0x50000000, 0x00000000);
            float in = intro();
            if (in < 1f) {
                // depth of field: the picture comes into focus (the loading screen leaves it blurred)
                ObiImages.Image b = ObiImages.titleBlur();
                float blur = (1f - in) * (1f - in);
                if (b != null && blur > 0.01f) {
                    m.pushMatrix();
                    m.translate(f[0], f[1]);
                    m.scale(f[2] / b.w(), f[3] / b.h());
                    g.drawTexture(RenderPipelines.GUI_TEXTURED, b.id(), 0, 0, 0f, 0f, b.w(), b.h(), b.w(), b.h(), b.w(), b.h(), Glass.alpha(0xFFFFFFFF, blur));
                    m.popMatrix();
                }
            }
            return;
        }
        g.fillGradient(0, 0, w, h, 0xFF0B0912, 0xFF1A1030);
        // soft accent glow at the bottom
        g.fillGradient(0, h * 2 / 3, w, h, 0x00000000, 0x302E1A5C);
    }

    public static void button(DrawContext g, int x, int y, int w, int h, boolean hover, boolean active) {
        int bg = !active ? 0x80101014 : hover ? 0xE0271C40 : 0xC0141019;
        int edge = !active ? 0x40FFFFFF : hover ? 0xFFA78BFA : 0x50FFFFFF;
        g.fill(x + 1, y, x + w - 1, y + h, bg);
        g.fill(x, y + 1, x + 1, y + h - 1, bg);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, bg);
        // 1px edge, corners left out for a rounded feel
        g.fill(x + 1, y, x + w - 1, y + 1, edge);
        g.fill(x + 1, y + h - 1, x + w - 1, y + h, edge);
        g.fill(x, y + 1, x + 1, y + h - 1, edge);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, edge);
    }
}
