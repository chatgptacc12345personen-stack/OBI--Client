package de.onyx.cosmetics;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** One colour and its three sliders: hue, strength, light. */
final class ColourSliders {
    /** Height of one of the three rows. */
    static final float ROW = 40f;
    private static final float LABEL = 78f;
    /** Hue, saturation, brightness; the hue stays when the colour turns grey. */
    private final float[] v = {0.75f, 0.7f, 0.95f};
    private int rgb;

    int rgb() {
        return rgb;
    }

    void of(int c) {
        rgb = c & 0xFFFFFF;
        float r = (c >> 16 & 255) / 255f, g = (c >> 8 & 255) / 255f, u = (c & 255) / 255f, hi = Math.max(r, Math.max(g, u)), lo = Math.min(r, Math.min(g, u)), k = hi - lo;
        float h = k == 0 ? v[0] * 6f : hi == r ? (g - u) / k : hi == g ? 2 + (u - r) / k : 4 + (r - g) / k;
        v[0] = ((h / 6f) % 1f + 1f) % 1f;
        v[1] = hi == 0 ? 0 : k / hi;
        v[2] = hi;
    }

    /** x of the middle of the knob at this value (0..1), for a row that starts at x and is w wide. */
    static float at(float x, float w, float value) {
        return x + LABEL + (w - LABEL - 12) * value;
    }

    /** moved: while dragging, end: let go. */
    void draw(ObiMenu m, GuiGraphicsExtractor g, float x, float y, float w, float a, Runnable moved, Runnable end) {
        String[] names = {Ui.tr("Farbton", "Hue"), Ui.tr("Kraft", "Strength"), Ui.tr("Licht", "Light")};
        float bx = x + LABEL, bw = w - LABEL - 12;
        for (int i = 0; i < 3; i++) {
            int n = i, parts = 24;
            float cy = y + ROW * i + ROW / 2f;
            m.zone(bx - 12, cy - ROW / 2f, bw + 24, ROW, () -> m.grab(new ObiMenu.Grab() {
                @Override
                public void move(float mx, float dx, float dy) {
                    v[n] = Math.min(Kit.clamp01((mx - bx) / bw), n == 0 ? 0.999f : 1f);
                    rgb = ItemPaint.hsv(v[0], v[1], v[2]);
                    moved.run();
                }

                @Override
                public void end() {
                    end.run();
                }
            }));
            GlassUi.text(g, Ui.t(names[i]), x + 2, cy, 16, GlassUi.WHITE, a);
            for (int k = 0; k < parts; k++) {
                float q = (k + 0.5f) / parts;
                int c = i == 0 ? ItemPaint.hsv(q, 0.85, 1) : i == 1 ? ItemPaint.hsv(v[0], q, v[2]) : ItemPaint.hsv(v[0], v[1], q);
                LiquidGlass.fill(g, bx + bw * k / parts, cy - 5, bw / parts + 0.5f, 10, 0, Kit.al(0xFF000000 | c, a));
            }
            GlassUi.dot(g, bx + bw * v[i], cy, 24, rgb, 0f, 1f, a);
        }
    }
}
