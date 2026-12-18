package de.onyx.cosmetics;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/**
 * The smooth OBI crosshair: the shapes are described as distances (a ring is "how far from the circle
 * line"), so every screen pixel gets exactly the share of the shape that covers it. Edges are soft over
 * one pixel instead of stair steps, a circle is really round. Rendered once into a small texture in real
 * screen pixels and only rebuilt when the settings, the GUI scale or the window change.
 */
final class Smooth {
    private Smooth() {}

    private static final Identifier ID = Identifier.of("obi", "hud/crosshair_smooth");
    private static String built = "";
    private static int n;

    static void draw(DrawContext g, Visuals v) {
        var win = MinecraftClient.getInstance().getWindow();
        float k = (float) win.getScaleFactor();
        float u = v.crosshairExact ? 1f : k; // one crosshair unit in screen pixels
        String key = v.crosshair + v.crosshairColor + "/" + v.crosshairSize + "/" + v.crosshairGap + "/" + v.crosshairThickness + v.crosshairOutline + "/" + u;
        if (!key.equals(built)) {
            build(v, u);
            built = key;
        }
        var m = g.getMatrices();
        m.pushMatrix();
        m.scale(1f / k, 1f / k);
        int x = win.getFramebufferWidth() / 2 - n / 2, y = win.getFramebufferHeight() / 2 - n / 2;
        g.drawTexture(RenderPipelines.GUI_TEXTURED, ID, x, y, 0f, 0f, n, n, n, n, n, n, 0xFFFFFFFF);
        m.popMatrix();
    }

    private static void build(Visuals v, float u) {
        float t = v.crosshairThickness * u, s = v.crosshairSize * u, gap = v.crosshairGap * u;
        float edge = v.crosshairOutline ? Math.max(1f, u * 0.6f) : 0f;
        float reach = v.crosshair.equals("dot") ? dotR(v, u) : gap + s + t;
        n = 2 * (int) Math.ceil(reach + edge + 2f);
        NativeImage img = new NativeImage(n, n, false);
        int rgb = v.crosshairColor & 0xFFFFFF;
        float c = n / 2f;
        for (int py = 0; py < n; py++) {
            for (int px = 0; px < n; px++) {
                float x = px + 0.5f - c, y = py + 0.5f - c;
                float d = dist(v, x, y, t, s, gap, u);
                float a = cover(d), o = edge > 0f ? cover(d - edge) * 0.72f : 0f;
                // colour over the dark edge (both soft)
                float outA = a + o * (1f - a);
                int argb = 0;
                if (outA > 0.002f) {
                    float r = ((rgb >> 16) & 255) * a / outA, gr = ((rgb >> 8) & 255) * a / outA, b = (rgb & 255) * a / outA;
                    argb = Math.round(outA * 255f) << 24 | Math.round(r) << 16 | Math.round(gr) << 8 | Math.round(b);
                }
                img.setColorArgb(px, py, argb);
            }
        }
        MinecraftClient.getInstance().getTextureManager().registerTexture(ID, new NativeImageBackedTexture(() -> "obi_crosshair_smooth", img));
    }

    /** Share of a pixel covered by a shape whose edge is d pixels away (negative = inside). */
    private static float cover(float d) {
        return Math.max(0f, Math.min(1f, 0.5f - d));
    }

    private static float dotR(Visuals v, float u) {
        return Math.max(0.8f, v.crosshairExact ? v.crosshairThickness / 2f : v.crosshairThickness * u);
    }

    /** Distance from (x, y) to the line a-b with round ends, minus the half width r. */
    private static float line(float x, float y, float ax, float ay, float bx, float by, float r) {
        float dx = bx - ax, dy = by - ay, l = dx * dx + dy * dy;
        float h = l == 0f ? 0f : Math.max(0f, Math.min(1f, ((x - ax) * dx + (y - ay) * dy) / l));
        float ex = x - ax - dx * h, ey = y - ay - dy * h;
        return (float) Math.sqrt(ex * ex + ey * ey) - r;
    }

    private static float dist(Visuals v, float x, float y, float t, float s, float gap, float u) {
        float r = Math.max(0.5f, t / 2f), len = (float) Math.sqrt(x * x + y * y);
        float ring = Math.abs(len - (gap + s)) - r;
        float dot = len - Math.max(0.8f, r * 1.2f);
        // arms from the gap outwards; round ends sit inside the arm length
        float a0 = gap + r, a1 = gap + s - r;
        if (a1 < a0) a1 = a0;
        float left = line(x, y, -a0, 0, -a1, 0, r), right = line(x, y, a0, 0, a1, 0, r);
        float up = line(x, y, 0, -a0, 0, -a1, r), down = line(x, y, 0, a0, 0, a1, r);
        float cross = Math.min(Math.min(left, right), down);
        return switch (v.crosshair) {
            case "dot" -> len - dotR(v, u);
            case "ring" -> ring;
            case "circle" -> Math.min(ring, dot);
            case "cross_dot" -> Math.min(Math.min(cross, up), dot);
            case "t_cross" -> cross;
            case "brackets" -> {
                float b = gap + s, h = s;
                float l1 = Math.min(line(x, y, -b, -h, -b, h, r), Math.min(line(x, y, -b, -h, -b + 2.2f * u, -h, r), line(x, y, -b, h, -b + 2.2f * u, h, r)));
                float r1 = Math.min(line(x, y, b, -h, b, h, r), Math.min(line(x, y, b, -h, b - 2.2f * u, -h, r), line(x, y, b, h, b - 2.2f * u, h, r)));
                yield Math.min(Math.min(l1, r1), dot);
            }
            default -> Math.min(cross, up); // cross
        };
    }
}
