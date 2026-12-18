package de.onyx.cosmetics;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** Draws the OBI crosshair styles with plain rectangles (GUI coordinates). */
public final class Crosshair {
    private Crosshair() {}

    private static void rect(DrawContext g, int x0, int y0, int x1, int y1, int argb, boolean outline) {
        if (outline) g.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, 0xC0000000);
        g.fill(x0, y0, x1, y1, argb);
    }

    /** Round dot of diameter d (exact mode), drawn row by row. */
    private static void disc(DrawContext g, int cx, int cy, int d, int col, boolean outline) {
        float r = d / 2f;
        for (int pass = outline ? 0 : 1; pass < 2; pass++) {
            float rr = pass == 0 ? r + 1 : r;
            int c = pass == 0 ? 0xC0000000 : col;
            for (int y = (int) Math.floor(-rr); y < Math.ceil(rr); y++) {
                float yc = y + 0.5f;
                int half = Math.round((float) Math.sqrt(Math.max(0f, rr * rr - yc * yc)));
                if (half > 0) g.fill(cx - half, cy + y, cx + half, cy + y + 1, c);
            }
        }
    }

    public static void draw(DrawContext g, Visuals v) {
        if (v.crosshairSmooth && !v.crosshair.equals("pixel")) {
            Smooth.draw(g, v);
            return;
        }
        if (!v.crosshairExact) {
            shapes(g, v, g.getScaledWindowWidth() / 2, g.getScaledWindowHeight() / 2);
            return;
        }
        // exact: draw in real screen pixels (1 unit = 1 pixel), centred on the framebuffer
        var win = MinecraftClient.getInstance().getWindow();
        float k = (float) win.getScaleFactor();
        var m = g.getMatrices();
        m.pushMatrix();
        m.scale(1f / k, 1f / k);
        shapes(g, v, win.getFramebufferWidth() / 2, win.getFramebufferHeight() / 2);
        m.popMatrix();
    }

    private static void shapes(DrawContext g, Visuals v, int cx, int cy) {
        int col = 0xFF000000 | v.crosshairColor, t = v.crosshairThickness, s = v.crosshairSize, gap = v.crosshairGap;
        int h0 = cx - t / 2, h1 = h0 + t, v0 = cy - t / 2, v1 = v0 + t;
        boolean o = v.crosshairOutline;
        if (v.crosshair.equals("pixel") && v.crosshairPixels != null) {
            int n = v.crosshairPixelSize, half = n / 2;
            for (int pass = o ? 0 : 1; pass < 2; pass++) {
                for (int y = 0; y < n; y++) {
                    for (int x = 0; x < n; x++) {
                        int c = v.crosshairPixels[y * n + x];
                        if (c == 0) continue;
                        int px = cx - half + x, py = cy - half + y;
                        if (pass == 0) g.fill(px - 1, py - 1, px + 2, py + 2, 0x90000000);
                        else g.fill(px, py, px + 1, py + 1, c);
                    }
                }
            }
            return;
        }
        switch (v.crosshair) {
            case "dot" -> {
                if (!v.crosshairExact) rect(g, cx - t, cy - t, cx + t, cy + t, col, o);
                else if (t < 4) rect(g, h0, v0, h1, v1, col, o);
                else disc(g, cx, cy, t, col, o);
            }
            case "ring", "circle" -> {
                // outline pass first so the ring stays clean
                for (int pass = o ? 0 : 1; pass < 2; pass++) {
                    int n = Math.max(16, s * 8);
                    for (int i = 0; i < n; i++) {
                        double a = 2 * Math.PI * i / n;
                        int x = cx + (int) Math.round(Math.cos(a) * (s + gap)), y = cy + (int) Math.round(Math.sin(a) * (s + gap));
                        if (pass == 0) g.fill(x - 1, y - 1, x + t + 1, y + t + 1, 0x90000000);
                        else g.fill(x, y, x + t, y + t, col);
                    }
                }
                if (v.crosshair.equals("circle")) rect(g, h0, v0, h1, v1, col, o);
            }
            case "brackets" -> {
                int r = gap + s;
                rect(g, cx - r - t, cy - s, cx - r, cy + s, col, o);
                rect(g, cx - r, cy - s, cx - r + 2, cy - s + t, col, o);
                rect(g, cx - r, cy + s - t, cx - r + 2, cy + s, col, o);
                rect(g, cx + r, cy - s, cx + r + t, cy + s, col, o);
                rect(g, cx + r - 2, cy - s, cx + r, cy - s + t, col, o);
                rect(g, cx + r - 2, cy + s - t, cx + r, cy + s, col, o);
                rect(g, h0, v0, h1, v1, col, o);
            }
            default -> { // cross, cross_dot, t_cross (no top arm)
                rect(g, cx - gap - s, v0, cx - gap, v1, col, o);
                rect(g, cx + gap + (t % 2), v0, cx + gap + s + (t % 2), v1, col, o);
                if (!v.crosshair.equals("t_cross")) rect(g, h0, cy - gap - s, h1, cy - gap, col, o);
                rect(g, h0, cy + gap + (t % 2), h1, cy + gap + s + (t % 2), col, o);
                if (v.crosshair.equals("cross_dot")) rect(g, h0, v0, h1, v1, col, o);
            }
        }
    }
}
