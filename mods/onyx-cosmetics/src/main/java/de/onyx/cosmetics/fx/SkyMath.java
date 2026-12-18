package de.onyx.cosmetics.fx;

import java.util.ArrayList;
import java.util.List;

/**
 * OBI sky geometry without Minecraft classes. Twin of apps/launcher/src/studio/skyMath.ts: same formulas,
 * same vertex order, so the Studio preview shows what the game draws (tests/skyMath.test.ts compares both).
 * Everything is placed in real 3D, then projected onto the sky sphere.
 */
public final class SkyMath {
    private SkyMath() {}

    public static final double SKY_R = 100;

    /** Non-indexed triangles: xyz per vertex, 0xRRGGBB and alpha 0..1 per vertex. */
    public static final class Mesh {
        public final List<double[]> pos = new ArrayList<>();
        public final List<Integer> rgb = new ArrayList<>();
        public final List<Double> a = new ArrayList<>();

        public int size() { return a.size(); }

        /** 0xAARRGGBB of vertex i with the alpha multiplied by k. */
        public int argb(int i, double k) {
            return ((int) Math.round(clamp(a.get(i) * k, 0, 1) * 255) << 24) | (rgb.get(i) & 0xFFFFFF);
        }
    }

    // ---------------------------------------------------------------- vectors
    static double clamp(double x, double a, double b) { return Math.max(a, Math.min(b, x)); }
    public static double smooth(double a, double b, double x) { double t = clamp((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t); }
    static double dot(double[] a, double[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
    static double[] cross(double[] a, double[] b) { return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]}; }
    static double[] add(double[] a, double[] b) { return new double[]{a[0] + b[0], a[1] + b[1], a[2] + b[2]}; }
    static double[] mul(double[] a, double k) { return new double[]{a[0] * k, a[1] * k, a[2] * k}; }
    static double[] norm(double[] a) { return mul(a, 1 / Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2])); }
    static double[] onSphere(double[] d, double r) { return mul(norm(d), r); }
    static double[] v(double x, double y, double z) { return new double[]{x, y, z}; }

    // ---------------------------------------------------------------- colors
    public static int mixRgb(int a, int b, double t) {
        return (ch(a, b, 16, t) << 16) | (ch(a, b, 8, t) << 8) | ch(a, b, 0, t);
    }
    private static int ch(int a, int b, int s, double t) { return (int) Math.round(((a >> s) & 255) * (1 - t) + ((b >> s) & 255) * t); }
    public static int scaleRgb(int c, double k) {
        int r = (int) Math.min(255, Math.round(((c >> 16) & 255) * k)), g = (int) Math.min(255, Math.round(((c >> 8) & 255) * k)), b = (int) Math.min(255, Math.round((c & 255) * k));
        return (r << 16) | (g << 8) | b;
    }
    public static int addRgb(int c, int o, double k) {
        int r = (int) Math.min(255, ((c >> 16) & 255) + Math.round(((o >> 16) & 255) * k));
        int g = (int) Math.min(255, ((c >> 8) & 255) + Math.round(((o >> 8) & 255) * k));
        int b = (int) Math.min(255, (c & 255) + Math.round((o & 255) * k));
        return (r << 16) | (g << 8) | b;
    }

    // ---------------------------------------------------------------- vanilla day cycle
    public static double skyAngle(double timeOfDay) {
        double f = timeOfDay / 24000 - 0.25;
        f -= Math.floor(f);
        double g = 0.5 - Math.cos(f * Math.PI) / 2;
        return (f * 2 + g) / 3;
    }
    /** 1 at noon, 0 at night. */
    public static double daylight(double timeOfDay) {
        double f = (((timeOfDay % 24000) + 24000) % 24000) / 24000 - 0.25;
        f -= Math.floor(f);
        return clamp(Math.cos(f * 2 * Math.PI) * 2 + 0.5, 0, 1);
    }
    public static double[] starToWorld(double[] p, double angle) {
        double t = angle * 2 * Math.PI, c = Math.cos(t), s = Math.sin(t);
        double y = p[1] * c - p[2] * s, z = p[1] * s + p[2] * c;
        return v(-z, y, p[0]);
    }
    public static double[] sunDir(double angle) { return starToWorld(v(0, 1, 0), angle); }

    private static void vert(Mesh m, double[] p, int rgb, double a) { m.pos.add(p); m.rgb.add(rgb); m.a.add(clamp(a, 0, 1)); }
    private static void grid(Mesh m, int cols, int rows, List<double[]> p, List<Integer> rgb, List<Double> a) {
        for (int i = 0; i + 1 < cols; i++)
            for (int k = 0; k + 1 < rows; k++) {
                int q0 = i * rows + k, q1 = q0 + 1, q2 = q0 + rows, q3 = q2 + 1;
                for (int q : new int[]{q0, q1, q3, q0, q3, q2}) vert(m, p.get(q), rgb.get(q), a.get(q));
            }
    }

    // ---------------------------------------------------------------- noise (bit-exact twin of skyMath.ts)
    public static double hash3(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1440662683;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;
        return (h & 0xffffff) / 16777216.0;
    }
    private static double lerp(double a, double b, double t) { return a + (b - a) * t; }
    public static double vnoise(double x, double y, double z) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y), iz = (int) Math.floor(z);
        double fx = x - ix, fy = y - iy, fz = z - iz;
        double u = fx * fx * (3 - 2 * fx), v = fy * fy * (3 - 2 * fy), w = fz * fz * (3 - 2 * fz);
        return lerp(lerp(lerp(hash3(ix, iy, iz), hash3(ix + 1, iy, iz), u), lerp(hash3(ix, iy + 1, iz), hash3(ix + 1, iy + 1, iz), u), v),
                lerp(lerp(hash3(ix, iy, iz + 1), hash3(ix + 1, iy, iz + 1), u), lerp(hash3(ix, iy + 1, iz + 1), hash3(ix + 1, iy + 1, iz + 1), u), v), w);
    }
    public static double fbm(double x, double y, double z, int oct) {
        double s = 0, a = 0.5, f = 1, n = 0;
        for (int i = 0; i < oct; i++) { s += a * vnoise(x * f + i * 17.3, y * f, z * f); n += a; f *= 2.03; a *= 0.5; }
        return s / n;
    }
    public static int ramp(int[] stops, double t) {
        double x = clamp(t, 0, 1) * (stops.length - 1);
        int i = Math.min(stops.length - 2, (int) Math.floor(x));
        return mixRgb(stops[i], stops[i + 1], x - i);
    }

    // ---------------------------------------------------------------- northern lights
    public static final int AURORA_COLS = 241;
    public static final double[] AURORA_ROWS = {0, 0.03, 0.1, 0.22, 0.4, 0.62, 0.85, 1};
    private static final double[][] AURORA_LAYERS = {{3.4, 2.2, 2.6, 1}, {5.4, 1.6, 1.8, 0.6}}; // dist, height, amp, alpha
    private static final double CURVE = 0.00785;

    static double auroraNoise(double x) {
        return 0.5 + 0.25 * Math.sin(x * 1.7 + 1.3) + 0.15 * Math.sin(x * 3.9 + 0.4) + 0.1 * Math.sin(x * 7.3 + 2.1);
    }
    static double auroraProfile(double u) {
        return u < 0.03 ? u / 0.03 : Math.pow(1 - (u - 0.03) / 0.97, 1.3);
    }

    /** Receives triangle vertices one by one (alpha already clamped to 0..1). */
    public interface Sink { void vertex(double x, double y, double z, int rgb, double a); }

    /** Number of vertices auroraMesh / aurora produce. */
    public static int auroraVertexCount() {
        return AURORA_LAYERS.length * (AURORA_COLS - 1) * (AURORA_ROWS.length - 1) * 6;
    }

    /** Drawn additively. */
    public static Mesh auroraMesh(int colorA, int colorB, double t) {
        return auroraMesh(colorA, colorB, t, false);
    }

    /** across: A on the left (west) to B on the right (east) instead of bottom to top. */
    public static Mesh auroraMesh(int colorA, int colorB, double t, boolean across) {
        Mesh m = new Mesh();
        aurora(colorA, colorB, t, across, (x, y, z, c, a) -> vert(m, v(x, y, z), c, a));
        return m;
    }

    /**
     * Same triangles as auroraMesh, written straight into a sink: no lists, no boxing. It is rebuilt
     * about ten times per second in game, so this keeps the garbage collector (and its stutters) quiet.
     */
    public static void aurora(int colorA, int colorB, double t, Sink out) {
        aurora(colorA, colorB, t, false, out);
    }

    /** across: A on the left (west) to B on the right (east) instead of bottom to top. */
    public static void aurora(int colorA, int colorB, double t, boolean across, Sink out) {
        int cols = AURORA_COLS, rows = AURORA_ROWS.length;
        double r = SKY_R * 0.92;
        // colors and the vertical profile only depend on the row
        int[] rowRgb = new int[rows];
        double[] rowProfile = new double[rows];
        for (int j = 0; j < rows; j++) {
            double u = AURORA_ROWS[j];
            rowRgb[j] = mixRgb(mixRgb(colorA, 0xFFFFFF, 0.3 * (1 - smooth(0, 0.2, u))), colorB, smooth(0.2, 0.8, u));
            rowProfile[j] = auroraProfile(u);
        }
        double[] px = new double[cols * rows], py = new double[cols * rows], pz = new double[cols * rows], pa = new double[cols * rows];
        int[] prgb = new int[cols * rows];
        for (int k = 0; k < AURORA_LAYERS.length; k++) {
            double[] L = AURORA_LAYERS[k];
            for (int i = 0; i < cols; i++) {
                double s = i / (double) (cols - 1);
                double phi = Math.PI * (0.04 + 0.92 * s);
                double dist = L[0] + 0.8 * Math.sin(3 * phi + 0.05 * t + k * 2.1) + 0.45 * Math.sin(5 * phi + 0.13 * t + k) + 0.15 * Math.sin(11 * phi - 0.21 * t);
                double x = Math.cos(phi) * dist, z = -Math.sin(phi) * dist;
                double height = L[1] + L[2] * auroraNoise(4 * phi + 0.08 * t + k * 3);
                double fine = vnoise(phi * 90 + t * 0.6, k * 7, 0), coarse = vnoise(phi * 23 - t * 0.3, k * 3 + 1, 0);
                double rays = 0.3 + 0.7 * Math.pow(fine, 1.3) * (0.5 + 0.5 * coarse);
                double env = 0.35 + 0.65 * smooth(0.3, 0.7, vnoise(phi * 3 + t * 0.05, k, 2));
                double edge = smooth(0, 0.12, s) * smooth(0, 0.12, 1 - s);
                double col = 1.7 * L[3] * rays * env * edge;
                int acrossRgb = across ? mixRgb(colorB, colorA, smooth(0.08, 0.92, s)) : 0;
                for (int j = 0; j < rows; j++) {
                    double alt = 1 + height * AURORA_ROWS[j] - CURVE * dist * dist;
                    double f = r / Math.sqrt(x * x + alt * alt + z * z);
                    int q = i * rows + j;
                    px[q] = x * f; py[q] = alt * f; pz[q] = z * f;
                    pa[q] = clamp(col * rowProfile[j], 0, 1);
                    prgb[q] = across ? mixRgb(acrossRgb, 0xFFFFFF, 0.3 * (1 - smooth(0, 0.2, AURORA_ROWS[j]))) : rowRgb[j];
                }
            }
            for (int i = 0; i + 1 < cols; i++)
                for (int j = 0; j + 1 < rows; j++) {
                    int q0 = i * rows + j, q1 = q0 + 1, q2 = q0 + rows, q3 = q2 + 1;
                    out.vertex(px[q0], py[q0], pz[q0], prgb[q0], pa[q0]);
                    out.vertex(px[q1], py[q1], pz[q1], prgb[q1], pa[q1]);
                    out.vertex(px[q3], py[q3], pz[q3], prgb[q3], pa[q3]);
                    out.vertex(px[q0], py[q0], pz[q0], prgb[q0], pa[q0]);
                    out.vertex(px[q3], py[q3], pz[q3], prgb[q3], pa[q3]);
                    out.vertex(px[q2], py[q2], pz[q2], prgb[q2], pa[q2]);
                }
        }
    }

    // ---------------------------------------------------------------- milky way (star space)
    private static final double[] MILKY_AXIS = {0.35, 0.5, 0.8};
    private static final int MILKY_SEG = 480, MILKY_ACROSS = 15;
    private static final double MILKY_CORE = 2.2;

    private static double[][] milkyFrame() {
        double[] axis = norm(MILKY_AXIS), u = norm(cross(axis, v(0, 1, 0))), w = norm(cross(axis, u));
        return new double[][]{axis, u, w};
    }
    private static double milkyCore(double a) {
        double d = Math.atan2(Math.sin(a - MILKY_CORE), Math.cos(a - MILKY_CORE));
        return Math.exp(-(d / 0.7) * (d / 0.7));
    }
    private static double milkyWidth(double a) { return 0.32 + 0.08 * Math.sin(2 * a + 1) + 0.12 * milkyCore(a); }

    /** Glowing part, drawn additively. */
    public static Mesh milkyWayMesh() {
        double[][] f = milkyFrame();
        double[] axis = f[0], u = f[1], w = f[2];
        List<double[]> p = new ArrayList<>();
        List<Integer> rgb = new ArrayList<>();
        List<Double> al = new ArrayList<>();
        for (int i = 0; i <= MILKY_SEG; i++) {
            double a = 2 * Math.PI * i / MILKY_SEG, core = milkyCore(a), width = milkyWidth(a);
            double[] d = add(mul(u, Math.cos(a)), mul(w, Math.sin(a)));
            for (int k = 0; k < MILKY_ACROSS; k++) {
                double s = 2.0 * k / (MILKY_ACROSS - 1) - 1;
                double[] q = norm(add(d, mul(axis, s * width)));
                double clouds = smooth(0.3, 0.75, fbm(q[0] * 9 + 3, q[1] * 9, q[2] * 9, 4)) * (0.55 + 0.45 * fbm(q[0] * 34, q[1] * 34 + 2, q[2] * 34, 3));
                double fall = Math.exp(-(s * 1.9) * (s * 1.9));
                int tint = mixRgb(mixRgb(0xAAB4F0, 0xD9A6D8, smooth(0.4, 0.8, vnoise(q[0] * 4, q[1] * 4 + 5, q[2] * 4))), 0xF3CF96, core * 0.85);
                p.add(mul(q, SKY_R * 0.98));
                rgb.add(tint);
                al.add(Math.min(1, (0.12 + 0.7 * clouds) * fall * (0.6 + 1.0 * core)));
            }
        }
        Mesh m = new Mesh();
        grid(m, MILKY_SEG + 1, MILKY_ACROSS, p, rgb, al);
        return m;
    }

    /** Dark dust lane, drawn normally over the glow. */
    public static Mesh milkyDustMesh() {
        double[][] f = milkyFrame();
        double[] axis = f[0], u = f[1], w = f[2];
        List<double[]> p = new ArrayList<>();
        List<Integer> rgb = new ArrayList<>();
        List<Double> al = new ArrayList<>();
        for (int i = 0; i <= MILKY_SEG; i++) {
            double a = 2 * Math.PI * i / MILKY_SEG, core = milkyCore(a), width = milkyWidth(a) * 0.45;
            double[] d = add(mul(u, Math.cos(a)), mul(w, Math.sin(a)));
            double center = 0.12 * Math.sin(3 * a + 0.5);
            for (int k = 0; k < 7; k++) {
                double s = k / 3.0 - 1;
                double[] q = norm(add(d, mul(axis, (center + s) * width)));
                double lumps = smooth(0.35, 0.7, fbm(q[0] * 12 + 9, q[1] * 12, q[2] * 12, 4));
                p.add(mul(q, SKY_R * 0.975));
                rgb.add(0x07060C);
                al.add(0.6 * Math.exp(-(s * 1.8) * (s * 1.8)) * lumps * (0.45 + 0.55 * core));
            }
        }
        Mesh m = new Mesh();
        grid(m, MILKY_SEG + 1, 7, p, rgb, al);
        return m;
    }

    public static final int FIELD_BAND = 5000, FIELD_ALL = 2000;
    private static final int[] FIELD_COLORS = {0xA8C4FF, 0xDFE8FF, 0xFFFFFF, 0xFFE2B0, 0xFFC28A};

    /** Many small extra stars, dense along the milky way (star space, additive). */
    public static Mesh starFieldMesh() {
        double[][] f = milkyFrame();
        double[] axis = f[0], u = f[1], w = f[2];
        Mesh m = new Mesh();
        int[][] corners = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        for (int i = 0; i < FIELD_BAND + FIELD_ALL; i++) {
            double[] c;
            if (i < FIELD_BAND) {
                double a = hash3(i, 1, 977) * 2 * Math.PI, s = (hash3(i, 2, 977) + hash3(i, 3, 977) + hash3(i, 4, 977) - 1.5) / 1.5;
                c = norm(add(add(mul(u, Math.cos(a)), mul(w, Math.sin(a))), mul(axis, s * milkyWidth(a) * 1.3)));
            } else {
                double zz = hash3(i, 1, 977) * 2 - 1, a = hash3(i, 2, 977) * 2 * Math.PI, r = Math.sqrt(1 - zz * zz);
                c = v(Math.cos(a) * r, zz, Math.sin(a) * r);
            }
            double size = 0.1 + 0.22 * Math.pow(hash3(i, 5, 977), 3);
            int col = FIELD_COLORS[Math.min(4, (int) Math.floor(hash3(i, 6, 977) * 5))];
            double h7 = hash3(i, 7, 977), alpha = 0.3 + 0.7 * h7 * h7;
            double[] side = Math.abs(c[1]) > 0.95 ? norm(cross(c, v(1, 0, 0))) : norm(cross(c, v(0, 1, 0)));
            double[] up = cross(c, side), center = mul(c, SKY_R * 0.985);
            double[][] q = new double[4][];
            for (int k = 0; k < 4; k++) q[k] = add(center, add(mul(side, corners[k][0] * size), mul(up, corners[k][1] * size)));
            for (int k : new int[]{0, 1, 2, 0, 2, 3}) vert(m, q[k], col, alpha);
        }
        return m;
    }

    // ---------------------------------------------------------------- nebulae (star space)
    private static final double[][] NEB_DIR = {{0.5, 0.6, -0.62}, {0.62, 0.38, -0.55}, {-0.7, 0.45, 0.4}, {-0.2, 0.9, 0.3}, {0.1, 0.35, 0.93}};
    private static final double[] NEB_SIZE = {0.34, 0.22, 0.3, 0.26, 0.2}, NEB_MIX = {0, 1, 0.5, 1, 0};
    private static final int NEB_RINGS = 10, NEB_SEG = 64;

    /** Wispy gas, drawn additively. */
    public static Mesh nebulaMesh(int colorA, int colorB) {
        Mesh m = new Mesh();
        for (int n = 0; n < NEB_DIR.length; n++) {
            double[] c = norm(NEB_DIR[n]), u = norm(cross(c, v(0, 1, 0))), vv = cross(u, c);
            int col = mixRgb(colorA, colorB, NEB_MIX[n]);
            List<double[]> p = new ArrayList<>();
            List<Integer> rgb = new ArrayList<>();
            List<Double> al = new ArrayList<>();
            for (int b = 0; b <= NEB_SEG; b++) {
                double ang = 2 * Math.PI * b / NEB_SEG;
                double lobe = 1 + 0.28 * Math.sin(3 * ang + NEB_SIZE[n] * 20) + 0.14 * Math.sin(7 * ang + NEB_MIX[n] * 5);
                for (int a = 0; a <= NEB_RINGS; a++) {
                    double rad = (a / (double) NEB_RINGS) * NEB_SIZE[n] * lobe;
                    double[] q = norm(add(c, add(mul(u, Math.cos(ang) * rad), mul(vv, Math.sin(ang) * rad))));
                    double wisps = smooth(0.3, 0.8, fbm(q[0] * 14 + n * 5, q[1] * 14, q[2] * 14, 5));
                    double out = 1 - a / (double) NEB_RINGS;
                    p.add(mul(q, SKY_R * 0.975));
                    rgb.add(mixRgb(col, 0xFFFFFF, 0.3 * out * wisps));
                    al.add(0.5 * Math.pow(out, 1.4) * (0.25 + 0.75 * wisps));
                }
            }
            grid(m, NEB_SEG + 1, NEB_RINGS + 1, p, rgb, al);
        }
        return m;
    }

    // ---------------------------------------------------------------- planets (fixed in the sky)
    public enum Kind { RINGED, GAS, EARTH, MARS, ICE }
    private record Planet(double[] dir, double r, Kind kind, int seed) {}
    private static final Planet[] PLANETS = {
            new Planet(v(-0.34, 0.33, -0.88), 0.14, Kind.RINGED, 1),
            new Planet(v(0.62, 0.42, -0.68), 0.08, Kind.GAS, 2),
            new Planet(v(0.05, 0.52, -0.85), 0.05, Kind.EARTH, 4),
            new Planet(v(0.22, 0.17, -0.96), 0.04, Kind.MARS, 3),
            new Planet(v(-0.78, 0.25, -0.57), 0.03, Kind.ICE, 5),
    };
    private static final double RING_TILT = 0.38, RING_OPEN = 0.24, RING_IN = 1.25, RING_OUT = 2.3;
    private static final int DISC_RINGS = 40, DISC_SEG = 128, RING_SEG = 160, RING_STEPS = 24;
    private static final double DISC_FADE = 1.02;

    static double ringAlphaAt(double rho) {
        if (rho < RING_IN || rho > RING_OUT) return 0;
        double bands = 0.45 + 0.55 * vnoise(rho * 38, 1, 0);
        double inner = rho < 1.45 ? 0.35 : 1;
        double gap = 1 - 0.92 * smooth(1.93, 1.96, rho) * (1 - smooth(2.0, 2.03, rho));
        double edges = smooth(RING_IN, RING_IN + 0.05, rho) * (1 - smooth(RING_OUT - 0.08, RING_OUT, rho));
        return 0.8 * bands * inner * gap * edges;
    }
    private static int ringColorAt(double rho) { return ramp(new int[]{0xB89A72, 0xE8D8B4, 0xCDB48A, 0xF0E4C6}, vnoise(rho * 21, 3, 0)); }

    private record Frame(double[] c, double[] u, double[] v, double[] pole, double[] e1, double[] e2, double rad, double tanR, double[] light) {}

    private static Frame frame(Planet pl) {
        double[] c = norm(pl.dir()), u = norm(cross(c, v(0, 1, 0))), vv = cross(u, c);
        double[] tilted = add(mul(u, -Math.sin(RING_TILT)), mul(vv, Math.cos(RING_TILT)));
        double[] pole = norm(add(mul(tilted, Math.cos(RING_OPEN)), mul(c, -Math.sin(RING_OPEN))));
        double[] e1 = norm(cross(pole, c)), e2 = cross(pole, e1);
        double[] light = norm(add(add(mul(u, 0.78), mul(vv, 0.32)), mul(c, -0.5)));
        return new Frame(c, u, vv, pole, e1, e2, Math.sin(Math.atan(pl.r())), pl.r(), light);
    }

    static int planetSurface(Planet pl, double x, double y, double z) {
        double sd = pl.seed() * 7.13;
        switch (pl.kind()) {
            case GAS: {
                double warp = fbm(x * 2.5 + sd, y * 9, z * 2.5, 4) - 0.5;
                double yy = y + warp * 0.07;
                double stripe = 0.55 * (0.5 + 0.5 * Math.sin(yy * 6.5 * Math.PI * 2)) + 0.45 * vnoise(sd, yy * 14, 0.5);
                double fine = fbm(x * 6 + sd, yy * 40, z * 6, 3);
                int c = ramp(new int[]{0x8A5236, 0xB57E55, 0xD9B58C, 0xF1E6D2}, stripe * 0.8 + fine * 0.3 - 0.05);
                double lon = Math.atan2(z, x), dx = (lon - 0.6) * 1.0, dy = (y + 0.35) * 2.2, d = Math.sqrt(dx * dx + dy * dy) / 0.18;
                return mixRgb(c, mixRgb(0xC0583A, 0xE39A6A, smooth(0.2, 0.8, d)), smooth(1.0, 0.7, d) * 0.85);
            }
            case RINGED: {
                double warp = fbm(x * 2 + sd, y * 7, z * 2, 3) - 0.5;
                double yy = y + warp * 0.03;
                double stripe = 0.35 * (0.5 + 0.5 * Math.sin(yy * 5 * Math.PI * 2)) + 0.65 * vnoise(sd, yy * 11, 0.5);
                int c = ramp(new int[]{0xB08A58, 0xCFB07C, 0xE4D3A8, 0xEFE4C6}, stripe * 0.85 + fbm(x * 5, yy * 30 + sd, z * 5, 2) * 0.2);
                return mixRgb(c, 0x8F9A98, smooth(0.75, 0.95, Math.abs(y)) * 0.6);
            }
            case EARTH: {
                double land = smooth(0.5, 0.54, fbm(x * 1.8 + sd, y * 1.8, z * 1.8, 5));
                int ocean = mixRgb(0x0C2A63, 0x1D5FA8, fbm(x * 3, y * 3 + sd, z * 3, 3));
                int ground = ramp(new int[]{0x2F5A26, 0x4F7A34, 0x8A7A4A, 0xB39A68}, fbm(x * 4 + 3, y * 4, z * 4 + sd, 4) + Math.abs(y) * 0.1 - 0.1);
                int c = mixRgb(ocean, ground, land);
                c = mixRgb(c, 0xF2F6FA, smooth(0.8, 0.86, Math.abs(y)));
                double clouds = smooth(0.52, 0.72, fbm(x * 3 + sd, y * 6, z * 3, 5));
                return mixRgb(c, 0xFFFFFF, clouds * 0.85);
            }
            case MARS: {
                double n = fbm(x * 2.5 + sd, y * 2.5, z * 2.5, 5);
                int c = ramp(new int[]{0x5E2818, 0x8E3F24, 0xB5562F, 0xD0784A}, n * 1.2 - 0.1);
                double craters = smooth(0.62, 0.7, fbm(x * 9, y * 9 + sd, z * 9, 3));
                c = scaleRgb(c, 1 - 0.25 * craters);
                return mixRgb(c, 0xF3ECE6, smooth(0.86, 0.92, y));
            }
            default: { // ICE
                double warp = fbm(x * 2 + sd, y * 5, z * 2, 3) - 0.5;
                double stripe = 0.5 + 0.5 * Math.sin((y * 5 + warp * 0.4) * Math.PI * 2);
                int c = ramp(new int[]{0x24479E, 0x2F5FD0, 0x4F86EA, 0x7FB0F5}, stripe * 0.5 + fbm(x * 6, y * 18 + sd, z * 6, 3) * 0.5);
                double lon = Math.atan2(z, x), dx = lon + 0.8, dy = (y + 0.2) * 2.5, d = Math.sqrt(dx * dx + dy * dy) / 0.2;
                return mixRgb(c, 0x16285E, smooth(1, 0.6, d) * 0.7);
            }
        }
    }

    private static int atmosColor(Kind k) {
        return switch (k) { case RINGED -> 0xE8D2A0; case GAS -> 0xE8C89A; case EARTH -> 0x6FA8FF; case MARS -> 0xD9A07A; case ICE -> 0x8FBCFF; };
    }
    private static double atmosStrength(Kind k) {
        return switch (k) { case EARTH -> 0.9; case ICE -> 0.7; default -> 0.35; };
    }

    private static int planetShade(Planet pl, Frame f, double[] d) {
        double b = dot(d, f.c()), disc = b * b - (1 - f.rad() * f.rad());
        double t = b - Math.sqrt(Math.max(0, disc));
        double[] m = add(mul(d, t), mul(f.c(), -1));
        double[] n = mul(m, 1 / f.rad());
        double dl = dot(n, f.light());
        double lit = smooth(-0.12, 0.3, dl) * 0.25 + Math.max(dl, 0) * 0.8;
        if (pl.kind() == Kind.RINGED) {
            double lp = dot(f.light(), f.pole());
            if (Math.abs(lp) > 1e-4) {
                double s = -dot(m, f.pole()) / lp;
                if (s > 0) {
                    double[] h = add(m, mul(f.light(), s));
                    lit *= 1 - 0.75 * ringAlphaAt(Math.sqrt(dot(h, h)) / f.rad());
                }
            }
        }
        double facing = clamp(-dot(n, f.c()), 0, 1);
        boolean banded = pl.kind() == Kind.GAS || pl.kind() == Kind.RINGED || pl.kind() == Kind.ICE;
        double limb = banded ? 0.65 + 0.35 * Math.sqrt(facing) : 0.85 + 0.15 * Math.sqrt(facing);
        int col = scaleRgb(planetSurface(pl, dot(n, f.e1()), dot(n, f.pole()), dot(n, f.e2())), 0.03 + lit * limb);
        return addRgb(col, atmosColor(pl.kind()), atmosStrength(pl.kind()) * Math.pow(1 - facing, 2.5) * smooth(-0.25, 0.4, dl));
    }

    private static double ringLit(Frame f, double[] m) {
        double b = dot(m, f.light());
        if (b > 0) return 1;
        double perp = Math.sqrt(Math.max(0, dot(m, m) - b * b)) / f.rad();
        return 0.12 + 0.88 * smooth(0.95, 1.05, perp);
    }

    private static void addRing(Mesh m, Frame f, boolean front) {
        for (int s = 0; s < RING_SEG; s++) {
            double mid = 2 * Math.PI * (s + 0.5) / RING_SEG;
            boolean towardViewer = dot(add(mul(f.e1(), Math.cos(mid)), mul(f.e2(), Math.sin(mid))), f.c()) < 0;
            if (towardViewer != front) continue;
            for (int band = 0; band < RING_STEPS; band++) {
                double[][] quad = new double[4][];
                int[] col = new int[4];
                double[] al = new double[4];
                for (int corner = 0; corner < 4; corner++) {
                    double th = 2 * Math.PI * (s + (corner == 1 || corner == 2 ? 1 : 0)) / RING_SEG;
                    double r = RING_IN + (RING_OUT - RING_IN) * (band + (corner >= 2 ? 1 : 0)) / RING_STEPS;
                    double[] rel = mul(add(mul(f.e1(), Math.cos(th)), mul(f.e2(), Math.sin(th))), r * f.rad());
                    quad[corner] = onSphere(add(f.c(), rel), SKY_R * 0.96);
                    col[corner] = scaleRgb(ringColorAt(r), 0.92 * ringLit(f, rel));
                    al[corner] = ringAlphaAt(r);
                }
                for (int q : new int[]{0, 1, 2, 0, 2, 3}) vert(m, quad[q], col[q], al[q]);
            }
        }
    }

    public static Mesh planetsMesh() {
        Mesh m = new Mesh();
        for (Planet pl : PLANETS) {
            Frame f = frame(pl);
            boolean ring = pl.kind() == Kind.RINGED;
            if (ring) addRing(m, f, false);
            List<double[]> p = new ArrayList<>();
            List<Integer> rgb = new ArrayList<>();
            List<Double> al = new ArrayList<>();
            for (int b = 0; b <= DISC_SEG; b++) {
                double ang = 2 * Math.PI * b / DISC_SEG;
                // denser rings towards the limb, plus one transparent ring just outside for a smooth edge
                for (int a = 0; a <= DISC_RINGS + 1; a++) {
                    boolean edge = a > DISC_RINGS;
                    double rad = edge ? f.tanR() * DISC_FADE : Math.sin(Math.PI / 2 * (a / (double) DISC_RINGS)) * f.tanR();
                    double[] d = norm(add(f.c(), add(mul(f.u(), Math.cos(ang) * rad), mul(f.v(), Math.sin(ang) * rad))));
                    p.add(mul(d, SKY_R * 0.96));
                    rgb.add(edge ? rgb.get(rgb.size() - 1) : planetShade(pl, f, d));
                    al.add(edge ? 0.0 : 1.0);
                }
            }
            grid(m, DISC_SEG + 1, DISC_RINGS + 2, p, rgb, al);
            if (ring) addRing(m, f, true);
        }
        return m;
    }

    // ---------------------------------------------------------------- photo sky
    public static final int PHOTO_W = 256, PHOTO_H = 96;
    public static final double PHOTO_LOW = -12;

    public static double photoElevation(int row) { return PHOTO_LOW + (90 - PHOTO_LOW) * row / (PHOTO_H - 1); }

    /** rgb = PHOTO_W·PHOTO_H colors, row 0 = lowest. */
    public static Mesh photoDomeMesh(int[] rgb, int fog) {
        int cols = PHOTO_W + 1, rows = PHOTO_H + 1;
        List<double[]> p = new ArrayList<>();
        List<Integer> c = new ArrayList<>();
        List<Double> al = new ArrayList<>();
        for (int i = 0; i < cols; i++) {
            double lon = 2 * Math.PI * i / PHOTO_W;
            int x = i % PHOTO_W;
            for (int k = 0; k < rows; k++) {
                double el = Math.toRadians(k == 0 ? -90 : photoElevation(k - 1));
                p.add(v(Math.cos(lon) * Math.cos(el) * SKY_R, Math.sin(el) * SKY_R, -Math.sin(lon) * Math.cos(el) * SKY_R));
                c.add(k == 0 ? fog : rgb[(k - 1) * PHOTO_W + x]);
                al.add(1.0);
            }
        }
        Mesh m = new Mesh();
        grid(m, cols, rows, p, c, al);
        return m;
    }

    // ---------------------------------------------------------------- a figure from a picture
    public static double figureElevation(double size) { return Math.min(60, size / 2 + 4); }

    /** The figure as a patch of the sky in the south; px = w·h ARGB pixels, row 0 = top. Empty parts make no triangles. */
    public static Mesh figureMesh(int w, int h, int[] px, double size) {
        double[] c = objectDir(180, figureElevation(size));
        double[] u = norm(cross(c, v(0, 1, 0))), up = cross(u, c);
        double hh = Math.tan(size / 2 * DEG), hw = hh * w / h, wide = Math.tan(42 * DEG);
        if (hw > wide) {
            hh *= wide / hw;
            hw = wide;
        }
        double[][] p = new double[w * h][];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++)
            p[y * w + x] = onSphere(add(c, add(mul(u, ((x + 0.5) / w * 2 - 1) * hw), mul(up, (1 - (y + 0.5) / h * 2) * hh))), OBJ_R);
        Mesh m = new Mesh();
        for (int y = 0; y + 1 < h; y++) for (int x = 0; x + 1 < w; x++) {
            int i = y * w + x;
            if ((px[i] >>> 24 | px[i + 1] >>> 24 | px[i + w] >>> 24 | px[i + w + 1] >>> 24) == 0) continue;
            for (int k : new int[]{i, i + 1, i + w + 1, i, i + w + 1, i + w}) {
                m.pos.add(p[k]);
                m.rgb.add(px[k] & 0xFFFFFF);
                m.a.add((px[k] >>> 24) / 255.0);
            }
        }
        return m;
    }

    // ---------------------------------------------------------------- shooting stars (world space)
    /** Shortest and longest flight of one shooting star (seconds); the trail glows on a bit longer. */
    public static final double METEOR_MIN_LIFE = 1.3, METEOR_MAX_LIFE = 2.2, METEOR_LINGER = 0.7;

    /** Seconds between two possible shooting stars: rate 0.5 (few) about 9 s, rate 1 (many) about 5 s. */
    public static double meteorPeriod(double rate) {
        return 13 - 8 * clamp(rate, 0, 1);
    }

    /** Random directions (tests, previews). */
    public static Mesh meteorMesh(double t, double rate) {
        return meteorMesh(t, rate, k -> Double.NaN);
    }

    /**
     * Shooting stars at time t (seconds). Time is cut into slots; about two of three slots get one
     * meteor. It flares up, streaks across 26–40° of sky with a growing tail, slows a little, flashes
     * once and burns out; its trail then fades and shrinks toward the end point. facing(slot) gives the
     * azimuth (radians) the player looked at when that meteor started, so it appears in view and then
     * stays fixed in the sky; NaN = anywhere. Deterministic for the same t and facing. Drawn additively;
     * an empty mesh means none right now.
     */
    public static Mesh meteorMesh(double t, double rate, java.util.function.LongToDoubleFunction facing) {
        Mesh m = new Mesh();
        if (rate <= 0) return m;
        double period = meteorPeriod(rate);
        long slot = (long) Math.floor(t / period);
        for (long k = slot - 1; k <= slot; k++) {
            int ki = (int) k;
            if (hash3(ki, 17, 3) > 0.68) continue; // empty slot
            double life = METEOR_MIN_LIFE + (METEOR_MAX_LIFE - METEOR_MIN_LIFE) * hash3(ki, 41, 9);
            double start = k * period + hash3(ki, 5, 11) * (period - life - METEOR_LINGER);
            double age = t - start;
            if (age < 0 || age > life + METEOR_LINGER) continue;
            double u = Math.min(1, age / life), linger = age > life ? (age - life) / METEOR_LINGER : 0;
            double look = facing.applyAsDouble(k);
            double az = Double.isNaN(look) ? hash3(ki, 23, 7) * Math.PI * 2 : look + (hash3(ki, 23, 7) - 0.5) * 1.5;
            double elDeg = 40 + 26 * hash3(ki, 2, 29);
            double el = Math.toRadians(elDeg);
            double[] p0 = v(Math.cos(az) * Math.cos(el), Math.sin(el), Math.sin(az) * Math.cos(el));
            // flight direction: tangent on the sky, mostly down, a bit sideways
            double[] east = norm(cross(v(0, 1, 0), p0)), down = norm(cross(east, p0));
            double side = (hash3(ki, 31, 13) - 0.5) * 1.6;
            double[] d = norm(add(down, mul(east, side)));
            double travel = Math.toRadians(Math.min(26 + 14 * hash3(ki, 7, 37), elDeg - 16));
            // a little slower toward the end, like a meteor braking in the air
            double head = travel * (1 - Math.pow(1 - u, 1.35));
            double rise = Math.min(1, u / 0.08), burnOut = 1 - smooth01((u - 0.86) / 0.14);
            double flash = Math.exp(-Math.pow((u - 0.8) / 0.05, 2));
            double headA = age > life ? 0 : rise * burnOut;
            // trail: grows behind the head, after burn-out it fades and shrinks toward the end point
            double tailLen = Math.toRadians(20) * Math.min(1, u * 2.2) * (1 - linger);
            double trailA = Math.min(1, u * 6) * (1 - smooth01(linger));
            if (trailA > 0.003 && tailLen > 1e-4) {
                ribbon(m, p0, d, head - tailLen, head, 0.07, 0.7, trailA, 0x9CC8FF, 0xFFFFFF);
                ribbon(m, p0, d, head - tailLen * 0.7, head, 0.3, 2.1, trailA * 0.22, 0x6FA8FF, 0xCFE4FF); // soft glow
            }
            if (headA > 0.003) {
                double hr = 0.85 * (1 + 0.9 * flash);
                double[] h = mul(arc(p0, d, head), 95), w = norm(cross(arc(p0, d, head), d));
                diamond(m, h, w, d, hr, Math.min(1, headA * (0.85 + 0.6 * flash)), 0xFFFFFF);
                diamond(m, h, w, d, hr * 3.2, headA * 0.28, 0xBFD8FF); // halo
            }
        }
        return m;
    }

    static double smooth01(double x) {
        x = clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    /** Glowing band along the great circle from angle a0 (tail) to a1 (head), widths in blocks at r 95. */
    private static void ribbon(Mesh m, double[] p0, double[] d, double a0, double a1, double w0, double w1, double alpha, int tailRgb, int headRgb) {
        int n = 12;
        for (int j = 0; j < n; j++) {
            double f0 = j / (double) n, f1 = (j + 1) / (double) n;
            double[] q0 = arc(p0, d, a0 + (a1 - a0) * f0), q1 = arc(p0, d, a0 + (a1 - a0) * f1);
            double[] n0 = norm(cross(q0, d)), n1 = norm(cross(q1, d));
            double r0 = w0 + (w1 - w0) * f0, r1 = w0 + (w1 - w0) * f1;
            double[] a = mul(add(q0, mul(n0, r0 / 95)), 95), b = mul(add(q0, mul(n0, -r0 / 95)), 95);
            double[] c = mul(add(q1, mul(n1, r1 / 95)), 95), e = mul(add(q1, mul(n1, -r1 / 95)), 95);
            int c0 = mixRgb(tailRgb, headRgb, f0), c1 = mixRgb(tailRgb, headRgb, f1);
            double al0 = alpha * Math.pow(f0, 1.6), al1 = alpha * Math.pow(f1, 1.6);
            vert(m, a, c0, al0); vert(m, b, c0, al0); vert(m, e, c1, al1);
            vert(m, a, c0, al0); vert(m, e, c1, al1); vert(m, c, c1, al1);
        }
    }

    /** Small bright diamond at p (already on the sphere), stretched along the flight direction. */
    private static void diamond(Mesh m, double[] p, double[] w, double d[], double r, double alpha, int rgb) {
        double[] l = add(p, mul(w, r)), rr = add(p, mul(w, -r)), fw = add(p, mul(d, r * 1.4)), bk = add(p, mul(d, -r * 1.1));
        vert(m, l, rgb, alpha); vert(m, fw, rgb, 0); vert(m, rr, rgb, alpha);
        vert(m, l, rgb, alpha); vert(m, rr, rgb, alpha); vert(m, bk, rgb, 0);
    }

    /** Point on the great circle through p0 in direction d (both unit, d ⟂ p0), angle a. */
    static double[] arc(double[] p0, double[] d, double a) {
        return add(mul(p0, Math.cos(a)), mul(d, Math.sin(a)));
    }

    // ------------------------------------------------------------ own sky objects (AI): black hole, galaxy, comet, star
    /** One own object; az compass degrees (0 = north), el height, size angular radius (degrees), tilt turn in the picture. */
    public record SkyObj(String type, double az, double el, double size, int a, int b, double tilt) {}
    /** Drawn in order: back (added light), body (covers), front (added light). */
    public record ObjectLayers(Mesh back, Mesh body, Mesh front) {}

    static final double DEG = Math.PI / 180, OBJ_R = SKY_R * 0.96;

    public static double[] objectDir(double az, double el) {
        return v(Math.sin(az * DEG) * Math.cos(el * DEG), Math.sin(el * DEG), -Math.cos(az * DEG) * Math.cos(el * DEG));
    }

    interface PolarFn { double[] at(double r, double th); }

    private static void polar(Mesh m, double[] c, int nR, int nS, double th0, double th1, PolarFn f) {
        double[] u = norm(cross(c, Math.abs(c[1]) > 0.95 ? v(0, 0, -1) : v(0, 1, 0))), w = cross(u, c);
        List<double[]> p = new ArrayList<>();
        List<Integer> rgb = new ArrayList<>();
        List<Double> al = new ArrayList<>();
        for (int s = 0; s <= nS; s++) {
            double th = th0 + ((th1 - th0) * s) / nS;
            for (int i = 0; i <= nR; i++) {
                double[] o = f.at(i / (double) nR, th);
                p.add(onSphere(add(c, add(mul(u, o[0]), mul(w, o[1]))), OBJ_R));
                rgb.add((int) o[2]);
                al.add(o[3]);
            }
        }
        grid(m, nS + 1, nR + 1, p, rgb, al);
    }

    private static double[] turn(double x, double y, double t) {
        return new double[]{x * Math.cos(t) - y * Math.sin(t), x * Math.sin(t) + y * Math.cos(t)};
    }

    private static double[] out(double x, double y, int rgb, double a) { return new double[]{x, y, rgb, a}; }

    private static void blackHole(ObjectLayers L, SkyObj o, double[] c) {
        double S = o.size() * DEG, R = S * 0.28, tilt = o.tilt() * DEG, flat = Math.cos(78 * DEG), TAU = 2 * Math.PI;
        polar(L.body(), c, 6, 64, 0, TAU, (r, th) -> out(R * r * Math.cos(th), R * r * Math.sin(th), 0x000000, 1));
        polar(L.back(), c, 4, 96, 0, TAU, (r, th) -> {
            double rr = R * (1 + 0.22 * r), k = Math.sin(Math.PI * r);
            return out(rr * Math.cos(th), rr * Math.sin(th), mixRgb(o.a(), 0xffffff, 0.55), 0.95 * k);
        });
        polar(L.back(), c, 8, 64, 10 * DEG, 170 * DEG, (r, th) -> {
            double rr = R * (1.22 + 0.75 * r);
            double[] xy = turn(rr * Math.cos(th), rr * Math.sin(th), tilt);
            double ends = Math.sin(((th - 10 * DEG) / (160 * DEG)) * Math.PI);
            return out(xy[0], xy[1], mixRgb(mixRgb(o.a(), 0xffffff, 0.3), o.b(), r), 0.75 * Math.pow(1 - r, 1.4) * ends);
        });
        PolarFn disk = (r, th) -> {
            double rr = R * (1.02 + 3.2 * r);
            double[] xy = turn(rr * Math.cos(th), rr * Math.sin(th) * flat, tilt);
            double streaks = 0.55 + 0.45 * fbm(th * 4, r * 6, o.az() * 0.01, 3);
            double doppler = 0.45 + 0.55 * (0.5 + 0.5 * Math.cos(th));
            int hot = mixRgb(mixRgb(o.a(), 0xffffff, 0.45 * (1 - r)), o.b(), smooth(0.15, 1, r));
            return out(xy[0], xy[1], hot, 0.95 * Math.pow(1 - r, 1.3) * smooth(0, 0.05, r + 0.01) * streaks * doppler);
        };
        polar(L.back(), c, 18, 128, 0, Math.PI, disk);
        polar(L.front(), c, 18, 128, Math.PI, TAU, disk);
    }

    private static void galaxy(ObjectLayers L, SkyObj o, double[] c) {
        double S = o.size() * DEG, tilt = o.tilt() * DEG, flat = Math.cos(58 * DEG);
        polar(L.back(), c, 22, 120, 0, 2 * Math.PI, (r, th) -> {
            double[] xy = turn(S * r * Math.cos(th), S * r * Math.sin(th) * flat, tilt);
            double phase = th - 3.4 * Math.log(r * 8 + 1);
            double arm = Math.pow(0.5 + 0.5 * Math.cos(2 * phase), 3);
            double core = Math.exp(-(r / 0.16) * (r / 0.16));
            double dust = 0.6 + 0.4 * fbm(xy[0] / S * 9 + o.az(), xy[1] / S * 9, 1.7, 3);
            return out(xy[0], xy[1], mixRgb(mixRgb(o.b(), 0xffffff, 0.2 * arm), mixRgb(o.a(), 0xffffff, 0.5), core), Math.min(1, 0.95 * core + 0.6 * arm * Math.pow(1 - r, 1.3) * dust));
        });
    }

    private static void comet(ObjectLayers L, SkyObj o, double[] c) {
        double S = o.size() * DEG, tilt = o.tilt() * DEG, len = S * 3.2;
        double[] u = norm(cross(c, Math.abs(c[1]) > 0.95 ? v(0, 0, -1) : v(0, 1, 0))), w = cross(u, c);
        double[] dir = {Math.cos(tilt), Math.sin(tilt)}, side = {-dir[1], dir[0]};
        List<double[]> p = new ArrayList<>();
        List<Integer> rgb = new ArrayList<>();
        List<Double> al = new ArrayList<>();
        int NT = 40, NW = 8;
        for (int i = 0; i <= NT; i++) {
            double t = i / (double) NT, half = S * 0.22 * (0.35 + 1.8 * t);
            for (int k = 0; k <= NW; k++) {
                double s = (k / (double) NW) * 2 - 1, dx = dir[0] * len * t + side[0] * half * s, dy = dir[1] * len * t + side[1] * half * s;
                p.add(onSphere(add(c, add(mul(u, dx), mul(w, dy))), OBJ_R));
                rgb.add(mixRgb(o.a(), o.b(), t));
                al.add(0.8 * Math.pow(1 - t, 1.6) * Math.pow(1 - Math.abs(s), 1.5));
            }
        }
        grid(L.back(), NT + 1, NW + 1, p, rgb, al);
        polar(L.front(), c, 8, 48, 0, 2 * Math.PI, (r, th) -> out(S * 0.3 * r * Math.cos(th), S * 0.3 * r * Math.sin(th), mixRgb(0xffffff, o.a(), r), Math.pow(1 - r, 2)));
    }

    private static void star(ObjectLayers L, SkyObj o, double[] c) {
        double S = o.size() * DEG, tilt = o.tilt() * DEG;
        polar(L.front(), c, 10, 48, 0, 2 * Math.PI, (r, th) -> out(S * r * Math.cos(th), S * r * Math.sin(th), mixRgb(0xffffff, o.a(), smooth(0, 0.6, r)), Math.pow(1 - r, 3)));
        for (int k = 0; k < 4; k++) {
            double a = tilt + (k * Math.PI) / 2;
            polar(L.front(), c, 12, 2, -0.5, 0.5, (r, s) -> {
                double along = S * 2.4 * r, wide = S * 0.035 * (1 - r) * s * 2;
                return out(Math.cos(a) * along - Math.sin(a) * wide, Math.sin(a) * along + Math.cos(a) * wide, mixRgb(0xffffff, o.b(), r), 0.85 * Math.pow(1 - r, 2) * (1 - Math.abs(s) * 2));
            });
        }
    }

    /** All own objects of a sky (max 6), fixed in the sky like the planets. */
    public static ObjectLayers objectsMesh(List<SkyObj> objs) {
        ObjectLayers L = new ObjectLayers(new Mesh(), new Mesh(), new Mesh());
        for (int i = 0; i < Math.min(6, objs.size()); i++) {
            SkyObj o = objs.get(i);
            double[] c = objectDir(o.az(), o.el());
            switch (o.type()) {
                case "black_hole" -> blackHole(L, o, c);
                case "galaxy" -> galaxy(L, o, c);
                case "comet" -> comet(L, o, c);
                default -> star(L, o, c);
            }
        }
        return L;
    }
}
