package de.onyx.cosmetics;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;

/**
 * Frosted glass panels for the OBI main menu: a blurred copy of the title picture behind the panel, a
 * tint, a soft sheen at the top, a thin light edge and a drop shadow. Drawn in real screen pixels so the
 * rounded corners stay smooth at every GUI scale. Everything is static: nothing moves unless the menu does.
 */
public final class Glass {
    private Glass() {}

    private static DrawContext g;
    private static float sf = 1f;

    /** Switches drawing to real screen pixels; pair with end(). Coordinates below stay in GUI units. */
    static void begin(DrawContext ctx) {
        g = ctx;
        sf = (float) MinecraftClient.getInstance().getWindow().getScaleFactor();
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().scale(1f / sf, 1f / sf);
    }

    static void end() {
        g.getMatrices().popMatrix();
        g = null;
    }

    private static int px(float gui) {
        return Math.round(gui * sf);
    }

    static int alpha(int argb, float a) {
        int al = Math.round(((argb >>> 24) & 255) * Math.max(0f, Math.min(1f, a)));
        return al << 24 | (argb & 0xFFFFFF);
    }

    private interface Strip {
        void draw(int x0, int y0, int x1, int y1);
    }

    private static int inset(int r, int i) {
        double dy = r - i - 0.5;
        return (int) Math.round(r - Math.sqrt(Math.max(0, r * r - dy * dy)));
    }

    /** Rows of a rounded rectangle: single rows in the corners, one block in the middle. */
    private static void shape(int x, int y, int w, int h, int r, Strip s) {
        if (w <= 0 || h <= 0) return;
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        for (int i = 0; i < r; i++) {
            int in = inset(r, i);
            s.draw(x + in, y + i, x + w - in, y + i + 1);
            s.draw(x + in, y + h - 1 - i, x + w - in, y + h - i);
        }
        if (h - 2 * r > 0) s.draw(x, y + r, x + w, y + h - r);
    }

    private static void fill(int x, int y, int w, int h, int r, int argb) {
        if ((argb >>> 24) == 0) return;
        shape(x, y, w, h, r, (a, b, c, d) -> g.fill(a, b, c, d, argb));
    }

    /** The blurred title picture exactly under the panel, as if the picture shone through frosted glass. */
    private static void frost(int x, int y, int w, int h, int r, float a) {
        ObiImages.Image t = ObiImages.title(), b = ObiImages.titleBlur();
        if (t == null || b == null) {
            fill(x, y, w, h, r, alpha(0xE0141019, a));
            return;
        }
        // same framing as MenuStyle.background (cover, slow drift), in screen pixels
        float[] f = MenuStyle.frame(g.getScaledWindowWidth(), g.getScaledWindowHeight(), t);
        float ox = f[0] * sf, oy = f[1] * sf, dw = f[2] * sf, dh = f[3] * sf;
        int color = alpha(0xFFFFFFFF, a);
        shape(x, y, w, h, r, (x0, y0, x1, y1) -> {
            float u = (x0 - ox) / dw * b.w(), v = (y0 - oy) / dh * b.h();
            int rw = Math.max(1, Math.round((x1 - x0) / dw * b.w())), rh = Math.max(1, Math.round((y1 - y0) / dh * b.h()));
            g.drawTexture(RenderPipelines.GUI_TEXTURED, b.id(), x0, y0, u, v, x1 - x0, y1 - y0, rw, rh, b.w(), b.h(), color);
        });
    }

    /** Thin edge: brightest at the top where the light hits, faint at the bottom. */
    private static void edge(int x, int y, int w, int h, int r, int top, int side, int bottom) {
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        g.fill(x + inset(r, 0), y, x + w - inset(r, 0), y + 1, top);
        g.fill(x + inset(r, 0), y + h - 1, x + w - inset(r, 0), y + h, bottom);
        for (int i = 1; i < r; i++) {
            int in = inset(r, i), to = Math.max(in + 1, inset(r, i - 1));
            int ct = i < r / 2 ? top : side, cb = i < r / 2 ? bottom : side;
            g.fill(x + in, y + i, x + to, y + i + 1, ct);
            g.fill(x + w - to, y + i, x + w - in, y + i + 1, ct);
            g.fill(x + in, y + h - 1 - i, x + to, y + h - i, cb);
            g.fill(x + w - to, y + h - 1 - i, x + w - in, y + h - i, cb);
        }
        if (h - 2 * r > 0) {
            g.fill(x, y + r, x + 1, y + h - r, side);
            g.fill(x + w - 1, y + r, x + w, y + h - r, side);
        }
    }

    /** A thin straight line (the panel's cord), GUI units, drawn as small screen-pixel steps. */
    static void line(float ax, float ay, float bx, float by, float width, int argb) {
        float x0 = ax * sf, y0 = ay * sf, x1 = bx * sf, y1 = by * sf;
        int n = Math.max(1, Math.round(Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0))));
        int t = Math.max(1, Math.round(width * sf));
        for (int i = 0; i <= n; i++) {
            int x = Math.round(x0 + (x1 - x0) * i / n), y = Math.round(y0 + (y1 - y0) * i / n);
            g.fill(x - t / 2, y, x - t / 2 + t, y + 1, argb);
        }
    }

    /**
     * A small picture of a sky for the SKY box, in real screen pixels: the colours from the zenith down to
     * the horizon, northern lights as a soft wavy band, stars and the moon at night or the sun by day, a
     * dark line of hills at the bottom and a thin light edge. Rounded like the rest of the menu.
     */
    static void sky(float gx, float gy, float gw, float gh, SkyConfig c, float a) {
        if (a <= 0.01f) return;
        int x = px(gx), y = px(gy), w = px(gx + gw) - x, h = px(gy + gh) - y, r = Math.max(2, px(3f));
        int ground = Math.round(h * 0.8f);
        boolean night = c.dark() || SkyConfig.luminance(c.zenith()) < 0.2f;
        shape(x, y, w, h, r, (x0, y0, x1, y1) -> {
            for (int yy = y0; yy < y1; yy++) {
                float k = Math.min(1f, (yy - y) / (float) Math.max(1, ground));
                int col = k < 0.55f ? SkyConfig.mix(c.zenith(), c.mid(), k / 0.55f) : SkyConfig.mix(c.mid(), c.horizon(), (k - 0.55f) / 0.45f);
                g.fill(x0, yy, x1, yy + 1, alpha(0xFF000000 | col, a));
            }
        });
        // stars: always the same spots for the same thumbnail size
        if (night && c.stars() > 0.05f) {
            int n = Math.round(w * h / 90f * Math.min(1f, c.stars() * 1.4f));
            for (int i = 0; i < n; i++) {
                int hsh = (i * 73856093) ^ (w * 19349663) ^ 0x5bd1e995;
                hsh ^= hsh >>> 13;
                hsh *= 0x27d4eb2d;
                int sx = x + r + Math.floorMod(hsh, Math.max(1, w - 2 * r)), sy = y + 1 + Math.floorMod(hsh >>> 11, Math.max(1, (int) (ground * 0.7f)));
                g.fill(sx, sy, sx + 1, sy + 1, alpha(0xFFFFFFFF, a * (0.45f + 0.55f * Math.floorMod(hsh >>> 5, 100) / 100f)));
            }
        }
        // northern lights: a wavy band that fades at its edges
        if (c.aurora() > 0.05f) {
            float band = Math.max(2f, h * 0.14f);
            for (int cx = x + 1; cx < x + w - 1; cx++) {
                float u = (cx - x) / (float) w;
                float mid = y + h * 0.3f + (float) (Math.sin(u * 9.0) * h * 0.06 + Math.sin(u * 23.0) * h * 0.02);
                int col = SkyConfig.mix(c.auroraA(), c.auroraB(), u);
                float s = Math.min(1f, c.aurora()) * 0.75f;
                g.fill(cx, Math.round(mid - band), cx + 1, Math.round(mid + band * 0.4f), alpha(0xFF000000 | col, a * s * 0.45f));
                g.fill(cx, Math.round(mid - band * 0.45f), cx + 1, Math.round(mid + band * 0.15f), alpha(0xFF000000 | col, a * s));
            }
        }
        // sun by day, moon at night (with a soft glow)
        float bx = x + w * 0.74f, by = y + h * 0.3f, br = Math.max(2f, h * 0.11f);
        if (night ? c.moon() : c.sun()) {
            int core = night ? 0xFFE9ECF6 : 0xFFFFF3D2, glow = night ? 0xFFB8C4E8 : 0xFFFFD98A;
            fill(Math.round(bx - br * 2.2f), Math.round(by - br * 2.2f), Math.round(br * 4.4f), Math.round(br * 4.4f), Math.round(br * 2.2f), alpha(glow, a * 0.16f));
            fill(Math.round(bx - br * 1.5f), Math.round(by - br * 1.5f), Math.round(br * 3f), Math.round(br * 3f), Math.round(br * 1.5f), alpha(glow, a * 0.22f));
            fill(Math.round(bx - br), Math.round(by - br), Math.round(br * 2f), Math.round(br * 2f), Math.round(br), alpha(core, a));
            if (night) fill(Math.round(bx - br * 0.35f), Math.round(by - br * 1.15f), Math.round(br * 2f), Math.round(br * 2f), Math.round(br), alpha(0xFF000000 | c.zenith(), a));
        }
        // hills: two soft waves, the far one lighter, clipped by the rounded bottom corners
        int far = SkyConfig.mix(c.horizon(), 0x0E0C14, 0.55f), near = SkyConfig.mix(c.horizon(), 0x07060B, 0.82f);
        for (int i = 0; i < w; i++) {
            int cut = i < r ? inset(r, i) : i >= w - r ? inset(r, w - 1 - i) : 0;
            int bottom = y + h - cut;
            float u = i / (float) w;
            int t1 = y + Math.round(ground - h * 0.05f + (float) Math.sin(u * 7.0 + 1.3) * h * 0.06f);
            int t2 = y + Math.round(ground + h * 0.04f + (float) Math.sin(u * 4.0 + 0.2) * h * 0.05f);
            if (t1 < bottom) g.fill(x + i, t1, x + i + 1, bottom, alpha(0xFF000000 | far, a));
            if (t2 < bottom) g.fill(x + i, t2, x + i + 1, bottom, alpha(0xFF000000 | near, a));
        }
        edge(x, y, w, h, r, alpha(0x70FFFFFF, a), alpha(0x38FFFFFF, a), alpha(0x20FFFFFF, a));
    }

    /** A plain rounded shape (buttons, chips), GUI units. */
    static void pill(float gx, float gy, float gw, float gh, float radius, int argb) {
        int x = px(gx), y = px(gy), w = px(gx + gw) - x, h = px(gy + gh) - y;
        fill(x, y, w, h, px(radius), argb);
    }

    /**
     * A glass panel at (gx, gy) of gw x gh GUI units. a fades the whole panel (opening animation), lift
     * (0..1) raises it a little and brightens it (hover). With frost=false it is a pane on top of another
     * pane (buttons inside the side bar): tint and edge only.
     */
    static void panel(float gx, float gy, float gw, float gh, float radius, float a, int tint, float lift, boolean frost) {
        if (a <= 0.004f) return;
        int x = px(gx), y = px(gy - lift), w = px(gx + gw) - x, h = px(gy - lift + gh) - y, r = px(radius);
        if (frost) {
            // soft drop shadow, a little lower than the panel
            for (int i = 1; i <= 3; i++) {
                int s = px(i * 1.6f);
                fill(x - s, y - s + px(1.5f), w + 2 * s, h + 2 * s, r + s, alpha(0x12000000, a));
            }
            frost(x, y, w, h, r, a);
        } else if (lift > 0.01f) {
            int s = px(1.2f);
            fill(x - s, y + px(lift), w + 2 * s, h + s, r + s, alpha(0x22000000, a * lift));
        }
        fill(x, y, w, h, r, alpha(tint, a));
        // sheen: light falling onto the upper part of the glass
        int sheen = alpha(0x1CFFFFFF, a * (1f + lift * 0.8f));
        int sh = Math.max(r + 1, Math.round(h * 0.45f));
        int rr = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        for (int i = 0; i < rr; i++) g.fill(x + inset(rr, i), y + i, x + w - inset(rr, i), y + i + 1, sheen);
        if (sh > rr) g.fillGradient(x, y + rr, x + w, y + sh, sheen, sheen & 0xFFFFFF);
        edge(x, y, w, h, r, alpha(0x70FFFFFF, a * (0.8f + lift * 0.4f)), alpha(0x2AFFFFFF, a * (1f + lift)), alpha(0x18FFFFFF, a));
    }
}
