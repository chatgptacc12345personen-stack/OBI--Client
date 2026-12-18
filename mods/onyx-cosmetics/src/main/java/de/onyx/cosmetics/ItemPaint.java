package de.onyx.cosmetics;

/**
 * Paints the game's own textures (end crystal, totem, obsidian, …) in a style and two colours. The launcher has
 * the same painter for its pictures (studio/itemPaint.ts); keep both in step. No Minecraft classes in here.
 */
final class ItemPaint {
    private ItemPaint() {}

    /** A picture, ARGB row by row. */
    record Img(int w, int h, int[] px, int frames) {
        Img(int w, int h, int[] px) {
            this(w, h, px, 1);
        }
    }

    /** How one texture is to be read; parts are {x, y, w, h, role}. */
    record Tex(String path, int tile, String split, boolean atlas, boolean bright, int[][] parts) {}

    static final int FRAMES = 12, ICON = 128;

    // ------------------------------------------------------------------ colours and noise

    private static double clamp(double v) {
        return v < 0 ? 0 : v > 1 ? 1 : v;
    }

    static int mix(int a, int b, double t) {
        t = clamp(t);
        int o = 0;
        for (int s = 16; s >= 0; s -= 8) {
            int x = a >> s & 255, y = b >> s & 255;
            o |= (int) Math.round(x + (y - x) * t) << s;
        }
        return o;
    }

    private static final int[] BAYER = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};
    private static final double[] STOPS = {0, 0.3, 0.6, 0.85, 1};

    /** Dark to light of one colour. */
    static int ramp(int c, double l) {
        l = clamp(l);
        int i = 0;
        while (i < 3 && l > STOPS[i + 1]) i++;
        return mix(stop(c, i), stop(c, i + 1), (l - STOPS[i]) / (STOPS[i + 1] - STOPS[i]));
    }

    private static int stop(int c, int i) {
        return switch (i) {
            case 0 -> mix(c, 0x05030a, 0.86);
            case 1 -> mix(c, 0x05030a, 0.5);
            case 2 -> c;
            case 3 -> mix(c, 0xffffff, 0.45);
            default -> mix(c, 0xffffff, 0.85);
        };
    }

    private static double hash(int x, int y, int s) {
        int h = x * 374761393 + y * 668265263 + s * 1274126177;
        h = (h ^ h >>> 13) * 1274126177;
        h ^= h >>> 16;
        return (h & 0xFFFFFFFFL) / 4294967296.0;
    }

    private static double smooth(double a, double b, double v) {
        double t = clamp((v - a) / (b - a));
        return t * t * (3 - 2 * t);
    }

    /** Value noise that repeats every 32 pixels. */
    private static double noise(int x, int y, int cell, int s) {
        int n = 32 / cell, ix = Math.floorDiv(x, cell), iy = Math.floorDiv(y, cell);
        double fx = smooth(0, 1, x / (double) cell - ix), fy = smooth(0, 1, y / (double) cell - iy);
        double a = hash(Math.floorMod(ix, n), Math.floorMod(iy, n), s), b = hash(Math.floorMod(ix + 1, n), Math.floorMod(iy, n), s);
        double c = hash(Math.floorMod(ix, n), Math.floorMod(iy + 1, n), s), d = hash(Math.floorMod(ix + 1, n), Math.floorMod(iy + 1, n), s);
        double top = a + (b - a) * fx, bot = c + (d - c) * fx;
        return top + (bot - top) * fy;
    }

    private static double fbm(int x, int y, int s) {
        return noise(x, y, 16, s) * 0.5 + noise(x, y, 8, s + 1) * 0.3 + noise(x, y, 4, s + 2) * 0.2;
    }

    /** Cells of 8 pixels: how far from the border to the next cell, and a random number of this cell. */
    private static double[] cells(int x, int y) {
        double d1 = 99, d2 = 99, r = 0;
        int cx = x >> 3, cy = y >> 3;
        for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) {
            int a = Math.floorMod(cx + i, 4), b = Math.floorMod(cy + j, 4);
            double px = (cx + i + 0.15 + 0.7 * hash(a, b, 21)) * 8, py = (cy + j + 0.15 + 0.7 * hash(a, b, 22)) * 8;
            double d = Math.sqrt((x - px) * (x - px) + (y - py) * (y - py));
            if (d < d1) {
                d2 = d1;
                d1 = d;
                r = hash(a, b, 23);
            } else if (d < d2) d2 = d;
        }
        return new double[]{d2 - d1, r};
    }

    static int hsv(double h, double s, double v) {
        h = (h - Math.floor(h)) * 6;
        int o = 0;
        for (int n = 5; n >= 1; n -= 2) {
            double k = (n + h) % 6;
            o = o << 8 | (int) Math.round(255 * v * (1 - s * Math.max(0, Math.min(1, Math.min(k, 4 - k)))));
        }
        return o;
    }

    // ------------------------------------------------------------------ the painter

    private static int kind(int p, String split) {
        if (split == null) return 0;
        int r = p >> 16 & 255, g = p >> 8 & 255, b = p & 255, hi = Math.max(r, Math.max(g, b)), lo = Math.min(r, Math.min(g, b));
        double l = (0.3 * r + 0.59 * g + 0.11 * b) / 255;
        return switch (split) {
            case "sat" -> hi - lo < 0.25 * hi ? 1 : 0;
            case "lum" -> l > 0.22 ? 1 : 0;
            case "warm" -> r > 110 && g > 60 && g > b && r > b ? 1 : 0;
            default -> g > r * 1.15 && g > 60 ? 1 : 0;
        };
    }

    /** One texture in a design: twice as fine as the original; several frames below each other when it moves. */
    static Img paint(Img img, Tex tex, String style, int A, int B, boolean move, String[] glyph) {
        int W = img.w, H = img.h;
        int strip = tex.atlas && H > W && H % W == 0 ? H / W : 1; // the game's own animation
        int fh = H / strip, frames = strip == 1 && tex.atlas && move ? FRAMES : 1;
        byte[] role = new byte[W * H];
        double[] lum = new double[W * H], lo = {9, 9, 9}, hi = {-1, -1, -1};
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            int i = y * W + x, p = img.px[i];
            if (p >>> 24 < 8) continue;
            int k = kind(p, tex.split);
            for (int[] q : tex.parts) if (x >= q[0] && y >= q[1] && x < q[0] + q[2] && y < q[1] + q[3]) k = q[4];
            role[i] = (byte) k;
            double l = (0.3 * (p >> 16 & 255) + 0.59 * (p >> 8 & 255) + 0.11 * (p & 255)) / 255;
            lum[i] = l;
            lo[k] = Math.min(lo[k], l);
            hi[k] = Math.max(hi[k], l);
        }
        int[] out = new int[W * 2 * H * 2 * frames];
        int S = (tex.tile > 0 ? tex.tile : 16) * 2;
        for (int fr = 0; fr < frames; fr++) for (int oy = 0; oy < H * 2; oy++) for (int ox = 0; ox < W * 2; ox++) {
            int bx = ox >> 1, by = oy >> 1, i = by * W + bx, p = img.px[i];
            if (p >>> 24 < 8) continue;
            int k = role[i], fi = by / fh, top = fi * fh, y = oy - top * 2, tx = ox % S, ty = y % S;
            double l = hi[k] - lo[k] < 0.04 ? 0.6 : Math.pow((lum[i] - lo[k]) / (hi[k] - lo[k]), tex.bright ? 0.4 : 0.85);
            double ph = strip > 1 ? fi / (double) strip : fr / (double) frames;
            int bd = 9;
            if (tex.tile > 0) bd = Math.min(Math.min(tx, ty), Math.min(S - 1 - tx, S - 1 - ty));
            else if (empty(img, bx - 1, by, top, fh) || empty(img, bx + 1, by, top, fh) || empty(img, bx, by - 1, top, fh) || empty(img, bx, by + 1, top, fh)) bd = 0;
            int c;
            if (k == 2) c = ramp(mix(A, 0x50505c, 0.6), l * 0.6);
            else if (k == 1 && !style.equals("rainbow")) c = ramp(B, 0.3 + 0.65 * l);
            else c = look(style, A, B, l, ox, y, tx, ty, S, fh * 2, bd, ph, glyph);
            out[(fr * H * 2 + oy) * W * 2 + ox] = p & 0xFF000000 | c;
        }
        return new Img(W * 2, H * 2 * frames, out, frames);
    }

    private static boolean empty(Img img, int x, int y, int top, int fh) {
        return x < 0 || x >= img.w || y < top || y >= top + fh || img.px[y * img.w + x] >>> 24 < 8;
    }

    private static boolean glyph(String[] m, int tx, int ty, int S, int d) {
        int gx = Math.floorDiv(tx - (S - 20) / 2 - d, 2), gy = Math.floorDiv(ty - (S - 20) / 2 - d, 2);
        return gx >= 0 && gy >= 0 && gx < 10 && gy < 10 && m[gy].charAt(gx) == '#';
    }

    private static int look(String style, int A, int B, double l, int x, int y, int tx, int ty, int S, int H, int bd, double ph, String[] glyph) {
        double wave = Math.sin(2 * Math.PI * ph);
        if (glyph != null) {
            if (glyph(glyph, tx, ty, S, 0)) return ramp(B, 0.68 + 0.14 * wave - 0.008 * (ty - S / 2.0));
            if (glyph(glyph, tx, ty, S, 1) || glyph(glyph, tx, ty, S, 2)) return ramp(A, 0.04);
            return bd < 2 ? ramp(A, 0.62) : ramp(A, 0.14 + 0.24 * l);
        }
        switch (style) {
            case "fade":
                return ramp(mix(A, B, y / (H - 1.0)), 0.1 + 0.85 * l);
            case "neon":
                return bd < 2 ? ramp(A, 0.78 + 0.1 * wave) : l > 0.74 ? ramp(B, 0.72 - 0.1 * wave) : ramp(A, 0.04 + 0.24 * l);
            case "frame":
                return bd < 2 ? ramp(B, 0.74) : bd < 4 ? ramp(B, 0.3) : ramp(A, 0.22 + 0.4 * l);
            case "galaxy": {
                int c = ramp(mix(A, B, smooth(0.45, 0.7, fbm(x, y, 5))), smooth(0.25, 0.8, fbm(x, y, 1)) * 0.62 + 0.3 * l);
                if (hash(x, y, 7) > 0.97) c = mix(c, 0xffffff, 0.55 + 0.45 * Math.sin(2 * Math.PI * (ph + hash(x, y, 8))));
                return bd == 0 ? mix(c, ramp(B, 0.7), 0.4) : c;
            }
            case "magma": {
                double[] e = cells(x, y);
                double g = 1 - smooth(0.3, 3, e[0]), hot = 0.82 + 0.18 * Math.sin(2 * Math.PI * (ph + e[1]));
                return mix(ramp(mix(A, 0x17131c, 0.78), 0.22 + 0.5 * l), mix(ramp(A, 0.66), ramp(B, 0.8), g * hot), g * hot);
            }
            case "facet": {
                double[] e = cells(x, y);
                return e[0] < 1 ? ramp(mix(A, B, 0.35), 0.85) : ramp(e[1] > 0.72 ? B : A, 0.2 + 0.5 * e[1] + 0.28 * l - 0.006 * (ty - S / 2.0));
            }
            case "metal": {
                double b = 0.5 + 0.5 * Math.sin(2 * Math.PI * ((x - y) / 32.0 + ph));
                return mix(ramp(A, 0.12 + 0.5 * l + 0.34 * b * b), ramp(B, 0.8), smooth(0.9, 1, b) * 0.7);
            }
            case "waves":
                return ramp(mix(A, B, 0.5 + 0.5 * Math.sin(2 * Math.PI * (y / 16.0 + 0.3 * Math.sin(2 * Math.PI * x / 32.0) + ph))), 0.2 + 0.65 * l);
            case "rainbow":
                return ramp(hsv((x + y) / 64.0 + ph, 0.78, 1), 0.18 + 0.72 * l);
            case "stripes":
                return ramp((x + y + Math.round(ph * FRAMES) * (16 / 12.0)) % 16 < 8 ? A : B, 0.2 + 0.66 * l);
            case "checker":
                return ramp(((x >> 3) + (y >> 3) & 1) == 1 ? A : B, 0.2 + 0.66 * l);
            case "mosaic": {
                double h = hash(x >> 2, y >> 2, 3);
                return ramp(h > 0.76 ? B : A, 0.18 + 0.42 * h + 0.34 * l);
            }
            case "frost":
                return mix(ramp(A, 0.25 + 0.6 * l), mix(B, 0xffffff, 0.6), smooth(0.46, 0.66, fbm(x, y, 9)) * 0.8);
            case "shadow":
                return l > 0.62 ? ramp(mix(A, B, (l - 0.62) * 2), 0.6 + 0.6 * (l - 0.62)) : ramp(mix(A, 0x08070c, 0.82), 0.2 + 0.7 * l);
            case "comic":
                return bd < 2 ? ramp(A, 0.05) : l > 0.78 ? ramp(B, 0.72) : ramp(A, l > 0.42 ? 0.64 : 0.36);
            case "pastel":
                return ramp(mix(A, 0xffffff, 0.4), 0.5 + 0.38 * l);
            case "clean": {
                int c = ramp(A, l < 0.3 ? 0.34 : l < 0.62 ? 0.56 : l < 0.86 ? 0.74 : 0.9);
                return bd < 1 ? ramp(A, 0.12) : l >= 0.86 ? mix(c, ramp(B, 0.85), 0.5) : c;
            }
            case "glass": {
                int c = ramp(A, 0.2 + 0.35 * l);
                return bd < 2 ? ramp(B, 0.82) : Math.floorMod(x - y, 24) < 3 ? mix(c, ramp(B, 0.92), 0.6) : c;
            }
            case "glow":
                if (bd == 0) return ramp(A, 0.05);
                return l > 0.55 ? ramp(mix(A, B, smooth(0.55, 1, l)), 0.62 + 0.3 * l + 0.06 * wave) : ramp(A, 0.06 + 0.5 * l);
            case "carbon": {
                double t = ((x >> 2) + (y >> 2) & 1) == 0 ? (x & 3) / 3.0 : (y & 3) / 3.0;
                int c = ramp(A, 0.1 + 0.2 * t + 0.3 * l);
                return l > 0.8 ? mix(c, ramp(B, 0.8), 0.5) : c;
            }
            case "hex": {
                double d1 = 99, d2 = 99;
                int r0 = Math.floorDiv(y, 8);
                for (int j = -1; j <= 1; j++) {
                    int r = r0 + j, off = (r & 1) * 4, c0 = Math.floorDiv(x - off, 8);
                    for (int i = -1; i <= 1; i++) {
                        int px = (c0 + i) * 8 + off + 4, py = r * 8 + 4;
                        double d = Math.sqrt((double) (x - px) * (x - px) + (double) (y - py) * (y - py));
                        if (d < d1) {
                            d2 = d1;
                            d1 = d;
                        } else if (d < d2) d2 = d;
                    }
                }
                return d2 - d1 < 1.2 ? ramp(B, 0.8) : ramp(A, 0.18 + 0.3 * l + 0.25 * (1 - smooth(0, 5, d1)));
            }
            case "marble": {
                double v = Math.abs(Math.sin(2 * Math.PI * (x + y) / 32.0 + 6 * fbm(x, y, 11)));
                return mix(ramp(mix(A, 0xffffff, 0.25), 0.45 + 0.45 * l), ramp(B, 0.45), (1 - smooth(0, 0.18, v)) * 0.85);
            }
            case "camo": {
                double n = fbm(x, y, 13);
                return n < 0.42 ? ramp(A, 0.15 + 0.3 * l) : n < 0.58 ? ramp(A, 0.45 + 0.35 * l) : ramp(B, 0.4 + 0.4 * l);
            }
            case "dots": {
                double dx = (x & 7) - 3.5, dy = (y & 7) - 3.5;
                return dx * dx + dy * dy < 5 ? ramp(B, 0.55 + 0.35 * l) : ramp(A, 0.2 + 0.55 * l);
            }
            case "scales": {
                double fx = Math.floorMod(x + (y >> 3 & 1) * 4, 8) + 0.5 - 4, fy = (y & 7) + 0.5 - 8, d = Math.sqrt(fx * fx + fy * fy);
                return d > 7.2 ? ramp(A, 0.08) : ramp(mix(B, A, d / 8), 0.25 + 0.4 * l + 0.2 * (1 - d / 8));
            }
            case "aurora": {
                double t = 0.5 + 0.5 * Math.sin(2 * Math.PI * (x / 32.0 + 0.35 * Math.sin(2 * Math.PI * (y / 32.0 + ph))));
                return mix(ramp(mix(A, 0x05030a, 0.5), 0.2 + 0.4 * l), ramp(B, 0.75 + 0.15 * l), smooth(0.55, 1, t));
            }
            case "plasma": {
                double v = Math.sin(2 * Math.PI * (x / 32.0 + ph)) + Math.sin(2 * Math.PI * (y / 32.0 - ph)) + Math.sin(2 * Math.PI * ((x + y) / 32.0 + ph));
                return ramp(mix(A, B, 0.5 + v / 6), 0.25 + 0.6 * l);
            }
            case "split": {
                int d = tx + ty - (S - 1);
                return Math.abs(d) < 1 ? mix(A, 0xffffff, 0.85) : ramp(d < 0 ? A : B, 0.2 + 0.68 * l);
            }
            case "ember": {
                int yy = Math.floorMod(y + (int) Math.round(ph * 32), 32);
                double h = hash(x >> 1, yy >> 1, 43);
                int base = ramp(mix(A, 0x0a0608, 0.5), 0.15 + 0.35 * l + 0.25 * fbm(x, y, 17));
                return h > 0.93 ? mix(base, ramp(B, 0.9), 0.85) : l > 0.8 ? mix(base, ramp(B, 0.7), 0.5) : base;
            }
            case "chrome": {
                double h = ty / (double) S + 0.08 * Math.sin(2 * Math.PI * tx / S);
                return h < 0.5 ? ramp(mix(B, 0xffffff, 0.35), 0.62 + 0.3 * l - 0.25 * h) : ramp(mix(A, 0x05030a, 0.25), 0.18 + 0.45 * l + 0.2 * (h - 0.5));
            }
            case "dither": {
                int lev = (int) Math.floor((0.15 + 0.8 * l) * 3 + (BAYER[(y & 3) * 4 + (x & 3)] + 0.5) / 16);
                return lev <= 0 ? ramp(A, 0.12) : lev == 1 ? ramp(A, 0.45) : lev == 2 ? ramp(B, 0.55) : ramp(B, 0.85);
            }
            default:
                return ramp(A, 0.08 + 0.87 * l);
        }
    }

    // ------------------------------------------------------------------ pictures

    /** A part of a picture: {x, y, w, h}. */
    record Face(Img img, int[] r) {
        int at(double u, double v) {
            return img.px[(r[1] + Math.min(r[3] - 1, (int) (v * r[3]))) * img.w + r[0] + Math.min(r[2] - 1, (int) (u * r[2]))];
        }
    }

    private static void put(int[] out, int i, int p, double shade) {
        int a = p >>> 24;
        if (a < 8) return;
        int c = mix(p & 0xffffff, 0, 1 - shade), q = out[i], qa = q >>> 24;
        out[i] = a >= 250 || qa < 8 ? a << 24 | c : Math.max(a, qa) << 24 | mix(q & 0xffffff, c, a / 255.0);
    }

    /** A cube seen from above; (cx, cy) is the middle of its upper face. */
    static void cube(int[] out, double cx, double cy, double hw, double h, Face top, Face side) {
        double hh = hw / 2;
        for (int y = 0; y < ICON; y++) for (int x = 0; x < ICON; x++) {
            double dx = x + 0.5 - cx, dy = y + 0.5 - cy, u = (dx / hw + dy / hh + 1) / 2, v = (dy / hh - dx / hw + 1) / 2;
            int i = y * ICON + x;
            if (u >= 0 && v >= 0 && u < 1 && v < 1) {
                put(out, i, top.at(u, v), 1);
                continue;
            }
            if (dx < -hw || dx >= hw) continue;
            boolean left = dx < 0;
            double su = left ? (dx + hw) / hw : dx / hw, sv = (dy - (left ? su * hh : hh - su * hh)) / h;
            if (sv >= 0 && sv < 1) put(out, i, side.at(su, sv), left ? 0.82 : 0.64);
        }
    }

    static void flat(int[] out, Face f) {
        double k = Math.min(116.0 / f.r[2], 116.0 / f.r[3]), w = f.r[2] * k, h = f.r[3] * k, x0 = (ICON - w) / 2, y0 = (ICON - h) / 2;
        for (int y = 0; y < ICON; y++) for (int x = 0; x < ICON; x++) {
            double u = (x + 0.5 - x0) / w, v = (y + 0.5 - y0) / h;
            if (u >= 0 && v >= 0 && u < 1 && v < 1) put(out, y * ICON + x, f.at(u, v), 1);
        }
    }

    /** The end crystal: base, core, glass around it. t is its whole texture, twice as fine (scale 1 = as it is). */
    static void crystal(int[] out, Img t, int scale) {
        int[][] r = {{24, 32, 24, 24}, {0, 56, 24, 8}, {80, 0, 16, 16}, {64, 16, 16, 16}, {16, 0, 16, 16}, {0, 16, 16, 16}};
        Face[] f = new Face[6];
        for (int i = 0; i < 6; i++) f[i] = new Face(t, new int[]{r[i][0] * scale, r[i][1] * scale, r[i][2] * scale, r[i][3] * scale});
        cube(out, 64, 88, 42, 14, f[0], f[1]);
        cube(out, 64, 36, 24, 27, f[2], f[3]);
        cube(out, 64, 26, 38, 42, f[4], f[5]);
    }
}
