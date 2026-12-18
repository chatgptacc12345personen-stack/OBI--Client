package de.onyx.cosmetics.fx;

/**
 * Geometry of the OBI accessories, drawn on your own player only: wings (feathers or crystal shards)
 * on the back and a crown or halo above the head. Own shapes, built from a few flat quads, no
 * textures. Coordinates are in entity model space in blocks (Y points down, +Z is the back), relative
 * to the body or head pivot. Every quad is written twice (both windings) so it shows from both sides.
 * No Minecraft classes, so it can be unit-tested.
 */
public final class AccessoryMesh {
    private AccessoryMesh() {}

    /** Receives one vertex of a quad (4 vertices per quad). */
    public interface Sink {
        void vertex(float x, float y, float z, int argb);
    }

    // ------------------------------------------------------------------ wings
    /** Wing root on the back, relative to the body pivot (neck). */
    static final float ROOT_Y = 0.22f, ROOT_Z = 0.15f, ROOT_X = 0.07f;

    /**
     * Both wings. flapDeg opens or closes them around the root (0 = resting, swept back ~22°).
     * Returns the number of vertices written.
     */
    public static int wings(Sink out, String style, int colorA, int colorB, float size, float flapDeg) {
        int n = 0;
        for (int side = -1; side <= 1; side += 2) n += wing(out, side, style, colorA, colorB, size, flapDeg);
        return n;
    }

    private static int wing(Sink out, int side, String style, int a, int b, float size, float flapDeg) {
        double open = Math.toRadians(22f + flapDeg);
        float co = (float) Math.cos(open), so = (float) Math.sin(open);
        boolean crystal = "crystal".equals(style);
        float[] angles = crystal ? new float[]{62f, 28f, -6f, -40f} : new float[]{74f, 50f, 26f, 2f, -24f};
        float[] lengths = crystal ? new float[]{0.66f, 0.84f, 0.62f, 0.42f} : new float[]{0.82f, 0.78f, 0.68f, 0.56f, 0.42f};
        float width = (crystal ? 0.12f : 0.075f) * size;
        int n = 0;
        for (int k = 0; k < angles.length; k++) {
            double th = Math.toRadians(angles[k]);
            float du = (float) Math.cos(th), dv = (float) Math.sin(th);
            float nu = -dv, nv = du; // normal to the feather inside the wing plane
            float len = lengths[k] * size, root = 0.04f * size, mid = crystal ? 0.45f : 0.32f;
            // kite: root, side, tip, other side (u = outwards, v = up)
            float[] u = {du * root, du * len * mid + nu * width, du * len, du * len * mid - nu * width};
            float[] v = {dv * root, dv * len * mid + nv * width, dv * len, dv * len * mid - nv * width};
            int base = crystal && (k % 2 == 1) ? b : a, tip = crystal && (k % 2 == 1) ? a : b;
            float shade = 1f - 0.07f * k; // lower feathers a little darker: reads as layered
            int[] c = {
                    shadeRgb(base, shade * 0.92f) | 0xF0000000,
                    shadeRgb(mix(base, tip, 0.45f), shade) | 0xF0000000,
                    shadeRgb(tip, shade * (crystal ? 1.15f : 1f)) | 0xE0000000,
                    shadeRgb(mix(base, tip, 0.45f), shade * 0.85f) | 0xF0000000,
            };
            float[] x = new float[4], y = new float[4], z = new float[4];
            for (int i = 0; i < 4; i++) {
                // feathers stacked a hair apart in depth so they never flicker against each other
                x[i] = side * (ROOT_X + u[i] * co);
                y[i] = ROOT_Y - v[i];
                z[i] = ROOT_Z + u[i] * so + 0.004f * k;
            }
            n += quad(out, x, y, z, c);
        }
        return n;
    }

    // ------------------------------------------------------------------ crown / halo
    static final int CROWN_SIDES = 8;

    /** Crown or halo above the head, relative to the head pivot. Returns the vertex count. */
    public static int crown(Sink out, String style, int color, int gem, float bobY) {
        return "halo".equals(style) ? halo(out, color, bobY) : crownShape(out, color, gem);
    }

    private static int crownShape(Sink out, int gold, int gem) {
        float r = 0.37f, y0 = -0.49f, y1 = -0.6f, spike = -0.74f;
        int n = 0;
        for (int i = 0; i < CROWN_SIDES; i++) {
            double a0 = 2 * Math.PI * i / CROWN_SIDES + Math.PI / CROWN_SIDES, a1 = 2 * Math.PI * (i + 1) / CROWN_SIDES + Math.PI / CROWN_SIDES;
            float x0 = (float) Math.cos(a0) * r, z0 = (float) Math.sin(a0) * r, x1 = (float) Math.cos(a1) * r, z1 = (float) Math.sin(a1) * r;
            // simple light from the front-left so the faces read as a solid ring
            double mid = (a0 + a1) / 2;
            float light = 0.72f + 0.28f * (float) Math.cos(mid + Math.PI * 0.75);
            int band = shadeRgb(gold, light) | 0xFF000000, top = shadeRgb(gold, light * 1.12f) | 0xFF000000;
            n += quad(out, new float[]{x0, x1, x1, x0}, new float[]{y0, y0, y1, y1}, new float[]{z0, z1, z1, z0}, new int[]{band, band, top, top});
            // a spike on every other side, a small step on the rest
            float mx = (x0 + x1) / 2, mz = (z0 + z1) / 2;
            float peak = i % 2 == 0 ? spike : y1 - 0.05f;
            n += quad(out, new float[]{x0, x1, mx, mx}, new float[]{y1, y1, peak, peak}, new float[]{z0, z1, mz, mz}, new int[]{top, top, top, top});
            // gem on the band (pushed out a little so it sits on top)
            float gx = mx * 1.03f, gz = mz * 1.03f, gy = (y0 + y1) / 2, gs = 0.035f;
            float tx = (x1 - x0) / r * gs * 1.3f, tz = (z1 - z0) / r * gs * 1.3f;
            int g = shadeRgb(gem, light * 1.1f) | 0xFF000000;
            n += quad(out, new float[]{gx - tx, gx, gx + tx, gx}, new float[]{gy, gy - gs, gy, gy + gs}, new float[]{gz - tz, gz, gz + tz, gz}, new int[]{g, g, g, g});
        }
        return n;
    }

    private static int halo(Sink out, int color, float bobY) {
        float r = 0.3f, w = 0.05f, y = -0.74f + bobY;
        int segs = 24, n = 0;
        int outer = color | 0xC0000000, inner = shadeRgb(color, 1.25f) | 0xFF000000;
        for (int i = 0; i < segs; i++) {
            double a0 = 2 * Math.PI * i / segs, a1 = 2 * Math.PI * (i + 1) / segs;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            n += quad(out,
                    new float[]{c0 * (r - w), c1 * (r - w), c1 * r, c0 * r},
                    new float[]{y, y, y, y},
                    new float[]{s0 * (r - w), s1 * (r - w), s1 * r, s0 * r},
                    new int[]{inner, inner, outer, outer});
        }
        return n;
    }

    // ------------------------------------------------------------------ helpers
    private static int quad(Sink out, float[] x, float[] y, float[] z, int[] c) {
        for (int i = 0; i < 4; i++) out.vertex(x[i], y[i], z[i], c[i]);
        for (int i = 3; i >= 0; i--) out.vertex(x[i], y[i], z[i], c[i]);
        return 8;
    }

    static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }

    /** Multiplies the RGB channels (clamped); returns RGB without alpha. */
    static int shadeRgb(int rgb, float k) {
        int r = Math.min(255, Math.round(((rgb >> 16) & 255) * k));
        int g = Math.min(255, Math.round(((rgb >> 8) & 255) * k));
        int b = Math.min(255, Math.round((rgb & 255) * k));
        return (r << 16) | (g << 8) | b;
    }
}
