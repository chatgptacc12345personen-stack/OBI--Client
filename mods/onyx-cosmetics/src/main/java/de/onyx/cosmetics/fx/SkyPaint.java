package de.onyx.cosmetics.fx;

import de.onyx.cosmetics.SkyConfig;
import de.onyx.cosmetics.SkyDome;

/**
 * Paints a picture of a sky without the graphics card, from the same shapes the game shows (SkyMath), so the little
 * pictures of the menu look like the real sky. Pure numbers: runs beside the game on a thread of its own.
 */
public final class SkyPaint {
    private SkyPaint() {}

    /** Where the picture looks: azimuth (0 = north) and height in degrees, and how much it shows from left to right. */
    public record View(double az, double el, double wide) {}

    public static final View SKY = new View(4, 27, 96);
    /** Where the stars stand in the pictures: the bright part of the milky way and a nebula are in view. */
    private static final double STARS = 0.25, TURN = 183 * SkyMath.DEG;

    private static double[] turn(double[] star) {
        double[] p = SkyMath.starToWorld(star, STARS);
        double c = Math.cos(TURN), s = Math.sin(TURN);
        return SkyMath.v(p[0] * c - p[2] * s, p[1], p[2] * c + p[0] * s);
    }

    private static volatile SkyMath.Mesh planets, milky, dust, field;

    /** Forgets the large shapes; the next picture makes them again. */
    public static void free() {
        planets = milky = dust = field = null;
    }

    private static final class Canvas {
        final int w, h;
        final float[] px;
        final double[] f, r, u;
        final double tx, ty;

        Canvas(int w, int h, View v) {
            this.w = w;
            this.h = h;
            px = new float[w * h * 3];
            f = SkyMath.objectDir(v.az(), v.el());
            r = SkyMath.norm(SkyMath.cross(f, SkyMath.v(0, 1, 0)));
            u = SkyMath.cross(r, f);
            tx = Math.tan(v.wide() / 2 * SkyMath.DEG);
            ty = tx * h / w;
        }

        double[] dir(double x, double y) {
            return SkyMath.norm(SkyMath.add(f, SkyMath.add(SkyMath.mul(r, (2 * x / w - 1) * tx), SkyMath.mul(u, (1 - 2 * y / h) * ty))));
        }

        /** {x, y} in the picture, or null behind it. */
        double[] at(double[] p) {
            double z = SkyMath.dot(p, f);
            return z < 5 ? null : new double[]{(SkyMath.dot(p, r) / z / tx + 1) * w / 2, (1 - SkyMath.dot(p, u) / z / ty) * h / 2};
        }

        void dot(int x, int y, double cr, double cg, double cb, double a, boolean glow) {
            if (x < 0 || y < 0 || x >= w || y >= h || a <= 0) return;
            int i = (y * w + x) * 3;
            float k = glow ? 1f : (float) (1 - a);
            px[i] = (float) (px[i] * k + cr * a);
            px[i + 1] = (float) (px[i + 1] * k + cg * a);
            px[i + 2] = (float) (px[i + 2] * k + cb * a);
        }

        void box(double x, double y, double bw, double bh, int rgb, double a) {
            for (int j = (int) Math.round(y); j < Math.round(y + bh); j++) for (int i = (int) Math.round(x); i < Math.round(x + bw); i++)
                dot(i, j, rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, a, false);
        }

        void tri(double[] a, double[] b, double[] c, int ca, int cb, int cc, double aa, double ab, double ac, boolean glow) {
            if (a == null || b == null || c == null || aa + ab + ac <= 0.002) return;
            double area = (b[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b[1] - a[1]);
            if (area == 0) return;
            int x0 = Math.max(0, (int) Math.floor(Math.min(a[0], Math.min(b[0], c[0])))), x1 = Math.min(w - 1, (int) Math.ceil(Math.max(a[0], Math.max(b[0], c[0]))));
            int y0 = Math.max(0, (int) Math.floor(Math.min(a[1], Math.min(b[1], c[1])))), y1 = Math.min(h - 1, (int) Math.ceil(Math.max(a[1], Math.max(b[1], c[1]))));
            for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
                double qx = x + 0.5, qy = y + 0.5;
                double wb = ((qx - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (qy - a[1])) / area, wc = ((b[0] - a[0]) * (qy - a[1]) - (qx - a[0]) * (b[1] - a[1])) / area, wa = 1 - wb - wc;
                if (wa < 0 || wb < 0 || wc < 0) continue;
                dot(x, y, wa * (ca >> 16 & 255) + wb * (cb >> 16 & 255) + wc * (cc >> 16 & 255), wa * (ca >> 8 & 255) + wb * (cb >> 8 & 255) + wc * (cc >> 8 & 255),
                    wa * (ca & 255) + wb * (cb & 255) + wc * (cc & 255), Math.min(1, wa * aa + wb * ab + wc * ac), glow);
            }
        }

        /** turned: the shape lives among the stars. */
        void mesh(SkyMath.Mesh m, double k, boolean glow, boolean turned) {
            for (int i = 0; i + 2 < m.size(); i += 3) {
                double[][] q = new double[3][];
                for (int j = 0; j < 3; j++) q[j] = at(turned ? turn(m.pos.get(i + j)) : m.pos.get(i + j));
                tri(q[0], q[1], q[2], m.rgb.get(i), m.rgb.get(i + 1), m.rgb.get(i + 2), m.a.get(i) * k, m.a.get(i + 1) * k, m.a.get(i + 2) * k, glow);
            }
        }
    }

    /** w x h pixels, 0xFFRRGGBB, row 0 = top. */
    public static int[] paint(SkyConfig s, int w, int h, View view) {
        int fine = w * h <= 160_000 ? 2 : 1; // small pictures twice as fine, then averaged
        // a cut-out figure stands in the south
        Canvas c = new Canvas(w * fine, h * fine, s.figure() != null && view == SKY ? new View(180, view.el(), view.wide()) : view);
        for (int y = 0, i = 0; y < c.h; y++) for (int x = 0; x < c.w; x++) {
            double[] d = c.dir(x + 0.5, y + 0.5);
            int col = s.photo() != null ? photo(s.photo(), d) : SkyDome.gradient(s, (float) d[1]);
            c.px[i++] = col >> 16 & 255;
            c.px[i++] = col >> 8 & 255;
            c.px[i++] = col & 255;
        }
        boolean night = s.dark();
        double k = c.w / 332.0;
        if (night) {
            if (s.nebula()) c.mesh(SkyMath.nebulaMesh(s.auroraA(), s.auroraB()), 1, true, true);
            if (s.milkyway()) {
                if (milky == null) milky = SkyMath.milkyWayMesh();
                if (dust == null) dust = SkyMath.milkyDustMesh();
                SkyMath.Mesh a = milky, b = dust;
                if (a != null) c.mesh(a, 1, true, true);
                if (b != null) c.mesh(b, 1, false, true);
            }
            if (s.milkyway() || s.stars() >= 1f) {
                if (field == null) field = SkyMath.starFieldMesh();
                SkyMath.Mesh m = field;
                for (int i = 0; m != null && i < m.size(); i += 6) star(c, c.at(turn(m.pos.get(i))), m.rgb.get(i), m.a.get(i) * 0.55, 1);
            }
            for (int i = 0; i < Math.round(170 * s.stars()); i++)
                star(c, new double[]{SkyMath.hash3(i, 3, 41) * c.w, SkyMath.hash3(i, 7, 41) * c.h}, 0xFFFFFF, 0.35 + 0.6 * SkyMath.hash3(i, 9, 41), Math.max(1, (int) Math.round((i % 4 == 0 ? 2.6 : 1.7) * Math.min(k, 2))));
        }
        double[] at = c.at(SkyMath.mul(SkyMath.objectDir(view.az() + view.wide() * 0.27, view.el() + view.wide() * 0.15 * Math.pow(c.h / (c.w * 0.59), 3)), 100));
        double size = 30 * k * SKY.wide() / view.wide();
        if (at != null && (night ? s.moon() : s.sun())) {
            for (int i = 3; i > 0; i--) c.box(at[0] - size * (0.5 + 0.16 * i), at[1] - size * (0.5 + 0.16 * i), size * (1 + 0.32 * i), size * (1 + 0.32 * i), night ? 0xAEBBE4 : 0xFFE9A8, night ? 0.05 : 0.14);
            c.box(at[0] - size / 2, at[1] - size / 2, size, size, night ? 0xE6E9F2 : 0xFFFBE2, 1);
            if (night) for (double[] p : new double[][]{{0.12, 0.2, 0.25, 0.2}, {0.55, 0.12, 0.2, 0.2}, {0.5, 0.5, 0.33, 0.25}, {0.18, 0.62, 0.2, 0.2}})
                c.box(at[0] + size * (p[0] - 0.5), at[1] + size * (p[1] - 0.5), size * p[2], size * p[3], 0xBFC5D6, 1);
        }
        if (s.planets()) {
            if (planets == null) planets = SkyMath.planetsMesh();
            SkyMath.Mesh m = planets;
            if (m != null) c.mesh(m, night ? 1 : 0.55, false, false);
        }
        if (s.figure() != null) c.mesh(SkyMath.figureMesh(s.figure().w(), s.figure().h(), s.figure().px(), s.figure().size()), 1, false, false);
        if (!s.objects().isEmpty()) {
            SkyMath.ObjectLayers o = SkyMath.objectsMesh(s.objects());
            c.mesh(o.back(), 1, true, false);
            c.mesh(o.body(), 1, false, false);
            c.mesh(o.front(), 1, true, false);
        }
        if (night && s.aurora() > 0f) {
            double[][] q = new double[3][];
            int[] rgb = new int[3], n = {0};
            double[] a = new double[3];
            SkyMath.aurora(s.auroraA(), s.auroraB(), 12, s.auroraAcross(), (x, y, z, col, al) -> {
                q[n[0]] = c.at(new double[]{x, y, z});
                rgb[n[0]] = col;
                a[n[0]] = al * s.aurora();
                if (++n[0] < 3) return;
                n[0] = 0;
                c.tri(q[0], q[1], q[2], rgb[0], rgb[1], rgb[2], a[0], a[1], a[2], true);
            });
        }
        if (night && s.meteors() > 0f) for (double[] p : new double[][]{{0.4, 0.16, 0.2}, {0.86, 0.5, 0.13}}) {
            double len = p[2] * c.w;
            for (int i = 0; i < len; i++) star(c, new double[]{p[0] * c.w - i * 0.86, p[1] * c.h + i * 0.42}, 0xF4F7FF, 0.75 * Math.pow(i / len, 1.6), Math.max(1, (int) Math.round(1.8 * k)));
        }
        if (s.clouds()) for (double[] p : new double[][]{{0.05, 0.6, 0.26, 0.05}, {0.1, 0.55, 0.15, 0.05}, {0.42, 0.74, 0.32, 0.055}, {0.5, 0.685, 0.18, 0.055}, {0.8, 0.58, 0.2, 0.045}})
            c.box(p[0] * c.w, p[1] * c.h, p[2] * c.w, p[3] * c.h, 0xFFFFFF, night ? 0.16 : 0.72);
        int[] out = new int[w * h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int rgb = 0;
            for (int ch = 0; ch < 3; ch++) {
                float sum = 0;
                for (int j = 0; j < fine; j++) for (int i = 0; i < fine; i++) sum += Math.min(255f, c.px[((y * fine + j) * c.w + x * fine + i) * 3 + ch]);
                rgb = rgb << 8 | Math.min(255, Math.round(sum / (fine * fine)));
            }
            out[y * w + x] = 0xFF000000 | rgb;
        }
        return out;
    }

    private static void star(Canvas c, double[] at, int rgb, double a, int size) {
        if (at == null) return;
        for (int j = 0; j < size; j++) for (int i = 0; i < size; i++) c.dot((int) at[0] + i, (int) at[1] + j, rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, a, true);
    }

    /** The colour of the panorama in this direction, between its pixels. */
    private static int photo(int[] px, double[] d) {
        double x = (Math.atan2(-d[2], d[0]) / (2 * Math.PI) + 1) % 1 * SkyMath.PHOTO_W;
        double y = Math.max(0, Math.min(SkyMath.PHOTO_H - 1.001, (Math.toDegrees(Math.asin(d[1])) - SkyMath.PHOTO_LOW) / (90 - SkyMath.PHOTO_LOW) * (SkyMath.PHOTO_H - 1)));
        int x0 = (int) x % SkyMath.PHOTO_W, x1 = (x0 + 1) % SkyMath.PHOTO_W, y0 = (int) y * SkyMath.PHOTO_W, y1 = y0 + SkyMath.PHOTO_W;
        double fx = x - (int) x;
        return SkyMath.mixRgb(SkyMath.mixRgb(px[y0 + x0], px[y0 + x1], fx), SkyMath.mixRgb(px[y1 + x0], px[y1 + x1], fx), y - (int) y);
    }
}
