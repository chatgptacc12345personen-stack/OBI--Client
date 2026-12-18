package de.onyx.cosmetics.wear;

/** Colours, noise and shapes for painting cosmetics. */
final class Art {
    private Art() {}

    static int rgb(int c) {
        return 0xFF000000 | c;
    }

    /** Shines by itself. */
    static int glow(int c) {
        return 0xFE000000 | c & 0xFFFFFF;
    }

    /** See-through and shining, a = 0..1. */
    static int glass(int c, double a) {
        return (int) Math.max(8, Math.min(0xF0, a * 255)) << 24 | c & 0xFFFFFF;
    }

    static double clamp(double v) {
        return v < 0 ? 0 : v > 1 ? 1 : v;
    }

    static double smooth(double a, double b, double x) {
        double t = clamp((x - a) / (b - a));
        return t * t * (3 - 2 * t);
    }

    /** Between two colours; keeps the first one's alpha. */
    static int mix(int a, int b, double t) {
        t = clamp(t);
        int r = (int) Math.round((a >> 16 & 255) * (1 - t) + (b >> 16 & 255) * t);
        int g = (int) Math.round((a >> 8 & 255) * (1 - t) + (b >> 8 & 255) * t);
        int l = (int) Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return a & 0xFF000000 | r << 16 | g << 8 | l;
    }

    /** Along a row of colours, t = 0..1; solid. */
    static int grad(double t, int... c) {
        t = clamp(t) * (c.length - 1);
        int i = Math.min(c.length - 2, (int) t);
        return c.length == 1 ? rgb(c[0]) : rgb(mix(c[i], c[i + 1], t - i));
    }

    /** Lighter (over 1) or darker (under 1). */
    static int shade(int c, double k) {
        int r = (int) Math.min(255, (c >> 16 & 255) * k), g = (int) Math.min(255, (c >> 8 & 255) * k), b = (int) Math.min(255, (c & 255) * k);
        return c & 0xFF000000 | r << 16 | g << 8 | b;
    }

    static int hsv(double h, double s, double v) {
        h = (h - Math.floor(h)) * 6;
        int[] o = new int[3];
        int[] n = {5, 3, 1};
        for (int i = 0; i < 3; i++) {
            double k = (n[i] + h) % 6;
            o[i] = (int) Math.round(255 * (v - v * s * Math.max(0, Math.min(Math.min(k, 4 - k), 1))));
        }
        return 0xFF000000 | o[0] << 16 | o[1] << 8 | o[2];
    }

    /** Turns the hue (0..1 = once around). */
    static int hue(int c, float by) {
        double r = (c >> 16 & 255) / 255.0, g = (c >> 8 & 255) / 255.0, b = (c & 255) / 255.0;
        double mx = Math.max(r, Math.max(g, b)), mn = Math.min(r, Math.min(g, b)), d = mx - mn;
        double h = d == 0 ? 0 : mx == r ? (g - b) / d / 6 : mx == g ? (b - r) / d / 6 + 1 / 3.0 : (r - g) / d / 6 + 2 / 3.0;
        return c & 0xFF000000 | hsv(h + by, mx == 0 ? 0 : d / mx, mx) & 0xFFFFFF;
    }

    /** 0..1, the same for the same place. */
    static double hash(double x, double y, double z) {
        int n = (int) Math.floor(x) * 374761393 + (int) Math.floor(y) * 668265263 + (int) Math.floor(z) * 1274126177;
        n = (n ^ n >>> 13) * 1103515245;
        return ((n ^ n >>> 16) & 0xFFFF) / 65535.0;
    }

    /** Soft noise, 0..1. */
    static double noise(double x, double y, double z) {
        double fx = Math.floor(x), fy = Math.floor(y), fz = Math.floor(z);
        double a = smooth(0, 1, x - fx), b = smooth(0, 1, y - fy), c = smooth(0, 1, z - fz), v = 0;
        for (int i = 0; i < 8; i++) {
            int dx = i & 1, dy = i >> 1 & 1, dz = i >> 2;
            v += hash(fx + dx, fy + dy, fz + dz) * (dx == 1 ? a : 1 - a) * (dy == 1 ? b : 1 - b) * (dz == 1 ? c : 1 - c);
        }
        return v;
    }

    /** Below 1 inside the ellipsoid. */
    static double ell(double x, double y, double z, double rx, double ry, double rz) {
        return x * x / (rx * rx) + y * y / (ry * ry) + z * z / (rz * rz);
    }

    /** Where a point lies along a line, 0..1. */
    static double along(double x, double y, double z, double ax, double ay, double az, double bx, double by, double bz) {
        double vx = bx - ax, vy = by - ay, vz = bz - az, l = vx * vx + vy * vy + vz * vz;
        return l == 0 ? 0 : clamp(((x - ax) * vx + (y - ay) * vy + (z - az) * vz) / l);
    }

    /** Distance to a line in the picture plane. */
    static double line(double x, double y, double ax, double ay, double bx, double by) {
        double t = along(x, y, 0, ax, ay, 0, bx, by, 0);
        return Math.hypot(x - ax - (bx - ax) * t, y - ay - (by - ay) * t);
    }

    /** A heart about as wide as r*2, below 0 inside. */
    static double heart(double x, double y, double r) {
        x = Math.abs(x) / r;
        y = y / r + 0.15;
        double k = x * x + y * y - 0.62;
        return k * k * k - 0.9 * x * x * y * y * y;
    }

    /** A star with n points, below 1 inside. */
    static double star(double x, double y, double r, int n, double in) {
        double a = Math.atan2(x, y) / (2 * Math.PI) * n, f = Math.abs(a - Math.floor(a) - 0.5) * 2; // 1 at a point
        return Math.hypot(x, y) / (r * (in + (1 - in) * f * f));
    }
}
