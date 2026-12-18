package de.onyx.cosmetics.wear;

import static de.onyx.cosmetics.wear.Art.*;

import de.onyx.cosmetics.wear.Wear.At;
import de.onyx.cosmetics.wear.Wear.Part;
import de.onyx.cosmetics.wear.Wear.Slot;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Wings. Painted flat, seen from behind (x away from the spine, y up from the shoulder), then bent while they flap. */
final class Wings {
    private Wings() {}

    private static final double U = 0.5;

    static void add(List<Wear> l, String id, String de, String en, double beat, Supplier<Vox> v) {
        add(l, id, de, en, beat, 0f, v);
    }

    /** beat: how far and fast it flaps, 1 = like a bird. */
    static void add(List<Wear> l, String id, String de, String en, double beat, float hue, Supplier<Vox> v) {
        l.add(new Wear(Slot.WINGS, id, de, en, () -> List.of(wing(v, beat, 0, 0).hue(hue))));
    }

    static Part wing(Supplier<Vox> v, double beat, double dy, double phase) {
        Part p = new Part(At.BODY, v).both();
        p.anim((m, c, i) -> m.translate(0f, (float) (-3 + dy), 2.6f));
        p.bend = (c, mesh) -> {
            double w = c.t() * (1.7 + 2.2 * c.run() + 5 * c.air()) * (0.6 + 0.4 * beat) + phase;
            double open = 0.48 - 0.12 * c.air() + 0.2 * c.run(), amp = beat * (0.16 + 0.1 * c.run() + 0.32 * c.air());
            return new Mesh.Bend(mesh, open + amp * Math.sin(w), 0.42 + 0.28 * beat * Math.sin(w - 0.9));
        };
        return p;
    }

    // ------------------------------------------------------------------ feathers

    private record F(double x, double y, double dx, double dy, double len, double w, int layer, double tone) {}

    /** Look of a feathered wing. */
    static final class Plume {
        int[] top, mid, tip; // colours: along the bone, the middle feathers, the long feathers (root to end)
        int bone, kind = 0xFF, sparkCol = 0xFFFFFF;
        double size = 1, lift, sharp, gap, spark; // spark: share of shining dots
        boolean glowTip, eyes;

        Plume(int bone, int[] top, int[] mid, int[] tip) {
            this.bone = bone;
            this.top = top;
            this.mid = mid;
            this.tip = tip;
        }
    }

    static int[] a(int... c) {
        return c;
    }

    static Vox feathers(Plume p) {
        List<F> fs = new ArrayList<>();
        double wx = 8, wy = 8 + p.lift, ex = 16, ey = 8.5 + p.lift * 1.3; // wrist, end of the hand
        int np = 8, ns = 7;
        for (int layer = 0; layer < 3; layer++) {
            double k = layer == 0 ? 1 : layer == 1 ? 0.66 : 0.38, wd = layer == 0 ? 1.65 : layer == 1 ? 1.6 : 1.5;
            for (int i = 0; i < ns; i++) { // arm
                double t = i / (double) ns, x = 0.6 + (wx - 0.6) * t, y = wy * Math.pow(t, 0.8), an = Math.toRadians(-97 + 9 * t);
                fs.add(new F(x, y, Math.cos(an), Math.sin(an), (9 + 6.5 * t) * k, wd, layer, hash(i, layer, 3)));
            }
            for (int i = 0; i < np; i++) { // hand
                double t = i / (np - 1.0), x = wx + (ex - wx) * t, y = wy + (ey - wy) * t, an = Math.toRadians(-86 + 98 * Math.pow(t, 1.15) + p.lift * 2);
                fs.add(new F(x, y, Math.cos(an), Math.sin(an), (16 - 5.5 * t * t + 1.5 * Math.sin(t * 3)) * k, wd, layer, hash(i, layer, 7)));
            }
        }
        Vox v = new Vox(0, -17 * p.size, -0.75, 31 * p.size, 20 * p.size, 0.75, U);
        return v.fill((px, py, z) -> {
            double x = px / p.size, y = py / p.size;
            // the arm bone
            double bone = Math.min(line(x, y, 0, 0, wx, wy), line(x, y, wx, wy, ex, ey)), br = 1.5 - 0.035 * x;
            if (bone < br) return paint(p, shade(rgb(p.bone), 1.06 - 0.1 * Math.floor(bone / br * 2)), x, y);
            for (int layer = 2; layer >= 0; layer--) {
                if (layer == 0 ? Math.abs(z) > 0.3 : layer == 1 && Math.abs(z) > 0.6) continue;
                int best = 0;
                double bd = 9;
                for (F f : fs) {
                    if (f.layer != layer) continue;
                    double rx = x - f.x, ry = y - f.y, u = rx * f.dx + ry * f.dy, s = -rx * f.dy + ry * f.dx, t = u / f.len;
                    if (t < 0 || t > 1) continue;
                    double w = f.w * (p.sharp > 0 ? Math.pow(1 - t, p.sharp) * 1.25 : t > 0.72 ? Math.sqrt(Math.max(0, 1 - Math.pow((t - 0.72) / 0.28, 2))) : 0.86 + 0.14 * t / 0.72);
                    double d = Math.abs(s) / Math.max(w, 1e-6);
                    if (d > 1 - p.gap || d > bd) continue;
                    bd = d;
                    int[] pal = layer == 0 ? p.tip : layer == 1 ? p.mid : p.top;
                    int c = grad(Math.floor(t * 6) / 5.0 * 0.92 + f.tone * 0.08, pal);
                    if (p.eyes && layer == 0) {
                        double e = Math.hypot((t - 0.8) * f.len, s);
                        if (e < 0.6) c = rgb(0x10224F);
                        else if (e < 1.3) c = rgb(0x22C3E6);
                        else if (e < 1.9) c = rgb(0xD9A23B);
                    }
                    if (d > 0.74) c = shade(c, 0.80);
                    else if (Math.abs(s) < 0.25) c = shade(c, 1.09);
                    if (p.glowTip && layer == 0 && t > 0.45) c = glow(c);
                    best = paint(p, c, x, y);
                }
                if (best != 0) return best;
            }
            return 0;
        });
    }

    static int paint(Plume p, int c, double x, double y) {
        if (p.spark > 0 && hash(Math.floor(x * 2), Math.floor(y * 2), 11) < p.spark) return glow(p.sparkCol);
        return p.kind == 0xFF ? c : p.kind == 0xFE ? glow(c) : c & 0xFFFFFF | p.kind << 24;
    }

    // ------------------------------------------------------------------ skin between long fingers

    interface Own {
        /** An own colour at this spot, 0 = keep. */
        int at(double x, double y);
    }

    static final class Hide {
        int bone, skin0, skin1, kind = 0xFF, claw;
        double[] fingers = {22, 23, 20, 17}; // lengths
        double[] angles = {38, 2, -34, -66};
        double size = 1, scallop = 0.3, hole, thick = 1;
        Own extra;
        boolean skinless;

        Hide(int bone, int skin0, int skin1, int claw) {
            this.bone = bone;
            this.skin0 = skin0;
            this.skin1 = skin1;
            this.claw = claw;
        }
    }

    static Vox hide(Hide h) {
        double wx = 6, wy = 8, bx = 0.5, by = -9; // wrist; where the skin meets the back
        int n = h.fingers.length;
        double[] an = new double[n + 1], ln = new double[n + 1];
        System.arraycopy(h.angles, 0, an, 0, n);
        System.arraycopy(h.fingers, 0, ln, 0, n);
        an[n] = Math.toDegrees(Math.atan2(by - wy, bx - wx));
        ln[n] = Math.hypot(bx - wx, by - wy);
        Vox v = new Vox(0, -18 * h.size, -0.75, 31 * h.size, 26 * h.size, 0.75, U);
        return v.fill((px, py, z) -> {
            double x = px / h.size, y = py / h.size, rx = x - wx, ry = y - wy, r = Math.hypot(rx, ry);
            // bones first
            double arm = line(x, y, 0, 0, wx, wy);
            if (arm < 1.15 * h.thick) return shade(rgb(h.bone), arm < 0.5 ? 1.15 : 0.92);
            for (int i = 0; i < n; i++) {
                double ax = Math.cos(Math.toRadians(an[i])), ay = Math.sin(Math.toRadians(an[i])), u = rx * ax + ry * ay, s = -rx * ay + ry * ax;
                s += Math.sin(u / ln[i] * Math.PI) * 1.1 * (i == 0 ? 1 : 0.6); // a soft arch
                double w = (0.85 - 0.5 * u / ln[i]) * h.thick;
                if (u > -0.4 && u < ln[i] && Math.abs(s) < w && Math.abs(z) < 0.6) {
                    if (u > ln[i] - 2) return rgb(h.claw);
                    return shade(rgb(h.bone), s > 0 ? 1.12 : 0.9);
                }
            }
            double tc = line(x, y, wx, wy, wx - 0.8, wy + 4); // thumb claw
            if (tc < 0.9 - 0.2 * (y - wy) && y > wy) return rgb(h.claw);
            if (h.skinless || Math.abs(z) > 0.3) return 0;
            double a = Math.toDegrees(Math.atan2(ry, rx));
            for (int i = 0; i < n; i++) {
                if (a <= an[i] + 3 && a >= an[i + 1]) {
                    double t = clamp((an[i] - a) / (an[i] - an[i + 1])), R = (ln[i] - 0.6) * (1 - t) + (ln[i + 1] - 0.6) * t;
                    R *= 1 - h.scallop * Math.sin(Math.PI * t);
                    return r < R ? skin(h, x, y, r / R, t) : 0;
                }
            }
            // between the upper arm and the back
            boolean in = x > 0 && y < wy / wx * x && (x - bx) * (wy - by) - (y - by) * (wx - bx) <= 0;
            return in ? skin(h, x, y, 0.25, 0.3) : 0;
        });
    }

    static int skin(Hide h, double x, double y, double k, double t) {
        if (h.hole > 0 && noise(x * 0.5, y * 0.5, 4) < h.hole && k > 0.35) return 0;
        if (h.extra != null) {
            int e = h.extra.at(x, y);
            if (e != 0) return e;
        }
        int c = grad(Math.floor(k * 6) / 6 + (noise(x * 0.6, y * 0.6, 1) > 0.6 ? 0.1 : 0), h.skin0, h.skin1);
        if (t > 0.42 && t < 0.58 && k < 0.8) c = shade(c, 0.9); // a fold
        return h.kind == 0xFF ? c : h.kind == 0xFE ? glow(c) : c & 0xFFFFFF | h.kind << 24;
    }

    // ------------------------------------------------------------------ butterflies

    interface Dye {
        /** up = the upper half; e = 0 middle .. 1 edge; r from the root 0..1. */
        int at(double x, double y, boolean up, double e, double r);
    }

    static Vox butterfly(double size, boolean tail, Dye d) {
        Vox v = new Vox(0, -19 * size, -0.25, 32 * size, 21 * size, 0.25, U);
        return v.fill((px, py, z) -> {
            double x = px / size / 1.35, y = py / size;
            for (int k = 0; k < 2; k++) {
                boolean up = k == 0;
                // from the root along the middle of the lobe
                double an = Math.toRadians(up ? 40 : -48), ax = Math.cos(an), ay = Math.sin(an), yy = y + (up ? 1 : 0);
                double u = x * ax + yy * ay, s = -x * ay + yy * ax, t = u / (up ? 22 : 16), e = 9;
                if (t > 0 && t < 1) {
                    double w = up ? 9.2 * Math.pow(Math.sin(Math.PI * Math.pow(t, 0.72)), 0.72) + (s > 0 ? 0.5 : 1.8 * t) : 8 * Math.pow(Math.sin(Math.PI * Math.pow(t, 0.65)), 0.75);
                    w *= 1 + 0.04 * Math.sin(t * 34);
                    e = Math.abs(s) / Math.max(w, 1e-3);
                    if (t > 0.8) e = Math.max(e, (t - 0.5) / 0.5);
                }
                if (!up && tail && line(x, y, 9.5, -10.5, 11.5, -17.5) < 1) e = Math.min(e, 0.9);
                if (e < 1) {
                    int c = d.at(x, y, up, e, clamp(t));
                    if (c != 0) return c;
                }
            }
            return 0;
        });
    }

    static boolean vein(double x, double y) {
        double a = Math.toDegrees(Math.atan2(y, x)) / 19;
        return Math.abs(a - Math.round(a)) * 19 * Math.hypot(x, y) / 57 < 0.22;
    }

    static Dye plain(int root, int mid, int edge, int dots) {
        return (x, y, up, e, r) -> {
            if (e > 0.83) return hash(Math.floor(x / 1.5), Math.floor(y / 1.5), 2) > 0.72 && e < 0.95 ? rgb(dots) : rgb(edge);
            if (vein(x, y)) return shade(rgb(edge), 1.15);
            return grad(Math.floor(r * 6) / 6, root, mid);
        };
    }

    // ------------------------------------------------------------------ blades, shards, leaves

    record B(double x, double y, double deg, double len, double w) {}

    interface Coat {
        /** t along (0 root), d = 0 middle .. 1 edge (signed), i = which one. */
        int at(double x, double y, double t, double d, int i);
    }

    static Vox blades(List<B> bs, double bulge, double ext, Coat c, Vox.F over) {
        Vox v = new Vox(0, -ext, -0.5, ext, ext, 0.5, U);
        return v.fill((x, y, z) -> {
            if (over != null) {
                int o = over.at(x, y, z);
                if (o != 0) return o;
            }
            if (z > 0) return 0;
            for (int i = 0; i < bs.size(); i++) {
                B b = bs.get(i);
                double ax = Math.cos(Math.toRadians(b.deg)), ay = Math.sin(Math.toRadians(b.deg)), rx = x - b.x, ry = y - b.y, u = rx * ax + ry * ay, s = -rx * ay + ry * ax, t = u / b.len;
                if (t < 0 || t > 1) continue;
                double w = b.w * (t < bulge ? 0.35 + 0.65 * t / bulge : 1 - (t - bulge) / (1 - bulge)), d = s / Math.max(w, 1e-6);
                if (Math.abs(d) > 1) continue;
                int col = c.at(x, y, t, d, i);
                if (col != 0) return col;
            }
            return 0;
        });
    }

    static List<B> fan(int n, double a0, double a1, double l0, double l1, double w) {
        List<B> l = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            double t = i / (n - 1.0), a = a0 + (a1 - a0) * t;
            l.add(new B(2 + 1.2 * Math.cos(Math.toRadians(a)), 3 * Math.sin(Math.toRadians(a)), a, l0 + (l1 - l0) * t, w));
        }
        return l;
    }

    static Coat glassy(int c0, int c1, double al) {
        return (x, y, t, d, i) -> Math.abs(d) > 0.72 ? glow(shade(grad(t, c0, c1), 1.1)) : glass(grad(Math.floor(t * 5) / 5, c0, c1), al);
    }

    static Coat fire(int hot, int warm, int mid, int out) {
        return (x, y, t, d, i) -> {
            double k = t + Math.abs(d) * 0.35 + (noise(x * 0.9, y * 0.9, i) - 0.5) * 0.35;
            return k < 0.3 ? glow(hot) : k < 0.55 ? glow(warm) : k < 0.82 ? glow(mid) : k < 1.1 ? glass(out, 0.75) : 0;
        };
    }

    // ------------------------------------------------------------------ the list

    static void plume(List<Wear> l, String id, String de, String en, double beat, int bone, int[] top, int[] mid, int[] tip, java.util.function.Consumer<Plume> more) {
        plume(l, id, de, en, beat, 0f, bone, top, mid, tip, more);
    }

    static void plume(List<Wear> l, String id, String de, String en, double beat, float hue, int bone, int[] top, int[] mid, int[] tip, java.util.function.Consumer<Plume> more) {
        add(l, id, de, en, beat, hue, () -> {
            Plume p = new Plume(bone, top, mid, tip);
            more.accept(p);
            return feathers(p);
        });
    }

    static void hide(List<Wear> l, String id, String de, String en, double beat, int bone, int s0, int s1, int claw, java.util.function.Consumer<Hide> more) {
        add(l, id, de, en, beat, () -> {
            Hide h = new Hide(bone, s0, s1, claw);
            more.accept(h);
            return hide(h);
        });
    }

    static Supplier<Vox> holy(double size, double lift) {
        return () -> {
            Plume p = new Plume(0xFFF2C4, a(0xFFFFFF, 0xFFF4D2), a(0xFFFDF5, 0xF8E7BC), a(0xFFFFFF, 0xF0D898));
            p.size = size;
            p.lift = lift;
            return feathers(p);
        };
    }

    static void all(List<Wear> l) {
        plume(l, "angel", "Engel", "Angel", 1, 0xFFFFFF, a(0xFFFFFF, 0xF4F6FB), a(0xFDFDFF, 0xE6EAF4), a(0xF6F8FD, 0xD3DAEA), p -> { });
        plume(l, "raven", "Rabe", "Raven", 1, 0x2A2732, a(0x3A3645, 0x2B2834), a(0x2B2834, 0x211F29), a(0x24212C, 0x14131A), p -> { });
        plume(l, "seraph", "Seraph", "Seraph", 0.9, 0xF7CE57, a(0xFFE9A6, 0xF7CE57), a(0xFFF8E4, 0xFCE7A8), a(0xFFFFFF, 0xFBE39A, 0xF2B632), p -> {
            p.size = 1.08;
            p.spark = 0.012;
            p.sparkCol = 0xFFF6C8;
        });
        l.add(new Wear(Slot.WINGS, "sixwings", "Sechs Flügel", "Six wings", () -> List.of(wing(holy(0.82, 4), 0.9, 2, 0), wing(holy(0.72, 0), 0.9, -2, -0.6), wing(holy(0.6, -6), 0.9, -6, -1.2))));
        plume(l, "cherub", "Cherub", "Cherub", 1.5, 0xFFFFFF, a(0xFFFFFF, 0xFFEFF5), a(0xFFF4F8, 0xFFE0EC), a(0xFFF6FA, 0xFFC6DC), p -> p.size = 0.58);
        plume(l, "fallen", "Gefallener Engel", "Fallen angel", 0.8, 0x4A1018, a(0x6B1420, 0x3A0C14), a(0x38101A, 0x200A10), a(0x2A0C13, 0x180609, 0xB3122A), p -> {
            p.sharp = 0.55;
            p.gap = 0.1;
        });
        plume(l, "phoenix", "Phönix", "Phoenix", 1, 0xFFD24A, a(0xFFE98A, 0xFFB52E), a(0xFFB52E, 0xFF7A1C), a(0xFF8A1F, 0xF0431A, 0xB01630), p -> {
            p.kind = 0xFE;
            p.sharp = 0.5;
            p.spark = 0.02;
            p.sparkCol = 0xFFF2B0;
        });
        plume(l, "icefeather", "Frostfedern", "Frost feathers", 0.9, 0xF2FCFF, a(0xF2FCFF, 0xC6EEFF), a(0xCFF2FF, 0x94D8F8), a(0xBDEBFF, 0x63B9EC, 0x3C8FD6), p -> {
            p.sharp = 0.7;
            p.spark = 0.02;
        });
        plume(l, "rainbow", "Regenbogen", "Rainbow", 1, 0.08f, 0xFFFFFF, a(0xFF5E7A, 0xFFB14A), a(0xFFE052, 0x56E07A), a(0x4FC3FF, 0x7A6BFF, 0xE45BFF), p -> p.kind = 0xFE);
        plume(l, "galaxy", "Galaxie", "Galaxy", 0.8, 0x6C4BD6, a(0x3A2A86, 0x2A1E66), a(0x2B1C6E, 0x3E1F7E), a(0x1B1450, 0x4A2296, 0xC63FB0), p -> {
            p.spark = 0.055;
            p.sparkCol = 0xE8E4FF;
        });
        plume(l, "sakura", "Kirschblüte", "Sakura", 1, 0x7A4A44, a(0xFFE4EE, 0xFFC7DC), a(0xFFD2E3, 0xFFA9C9), a(0xFFC1D8, 0xF782AE), p -> {
            p.spark = 0.02;
            p.sparkCol = 0xFFF3F8;
        });
        plume(l, "owl", "Eule", "Owl", 0.9, 0x6E4A2C, a(0x9B7346, 0x7A5632), a(0xC7A675, 0x8A6439), a(0xD9BE92, 0x8A6439, 0x5B3C20), p -> { });
        plume(l, "eagle", "Adler", "Eagle", 1, 0x4A2F1B, a(0xF3EEE2, 0xD9CDB4), a(0x7A5230, 0x5A3A20), a(0x4E321D, 0x2E1C10), p -> { });
        plume(l, "parrot", "Papagei", "Parrot", 1.1, 0xC81E24, a(0xE8252B, 0xC81E24), a(0xFFC928, 0xF2A81C), a(0x2A7BE8, 0x1B4FB8), p -> { });
        plume(l, "peacock", "Pfau", "Peacock", 0.7, 0x1455A8, a(0x1C6FD0, 0x1455A8), a(0x0F8F8A, 0x12A36C), a(0x14906B, 0x2BB673, 0x7FBF3F), p -> {
            p.eyes = true;
            p.size = 1.08;
        });
        plume(l, "toxic", "Giftig", "Toxic", 1, 0x1E2A1A, a(0x2C3E22, 0x1E2A1A), a(0x263A1C, 0x3C6A1E), a(0x22351A, 0x58B81E, 0xA6FF3C), p -> {
            p.sharp = 0.6;
            p.glowTip = true;
        });
        plume(l, "unicorn", "Einhorn", "Unicorn", 1, 0xFFFFFF, a(0xFFF1FB, 0xFFD9F3), a(0xE9D6FF, 0xCDB8FF), a(0xC4E6FF, 0xB8FFE6), p -> p.spark = 0.02);
        plume(l, "spirit", "Geisterflügel", "Spirit", 0.9, 0xD6F6FF, a(0xE4FBFF, 0xA8EEFF), a(0xB0EEFF, 0x6FD6F5), a(0x9FE8FF, 0x4BA9E8), p -> p.kind = 0x8C);
        plume(l, "matrix", "Matrix", "Matrix", 0.6, 0x0E2414, a(0x0D2012, 0x0A180E), a(0x0B1C10, 0x08140B), a(0x07120A, 0x0E3A1C), p -> {
            p.spark = 0.14;
            p.sparkCol = 0x2BFF6A;
        });

        hide(l, "demon", "Dämon", "Demon", 0.9, 0x2A0E12, 0x7A1018, 0xC22026, 0x0E0608, h -> { });
        hide(l, "bat", "Fledermaus", "Bat", 1.4, 0x2B2530, 0x433A4C, 0x5E5068, 0x191520, h -> {
            h.size = 0.82;
            h.scallop = 0.38;
        });
        hide(l, "vampire", "Vampir", "Vampire", 0.9, 0x141016, 0x1C141C, 0x7A1226, 0xD8D0C8, h -> {
            h.scallop = 0.42;
            h.fingers = new double[]{25, 22, 19, 16, 14};
            h.angles = new double[]{46, 16, -14, -42, -70};
        });
        hide(l, "dragon", "Drache", "Dragon", 0.8, 0x1F6B3A, 0x2F9A52, 0xB5D65A, 0xF0E8C8, h -> {
            h.size = 1.05;
            h.thick = 1.25;
        });
        hide(l, "firedragon", "Feuerdrache", "Fire dragon", 0.8, 0x5A1410, 0x9A1C12, 0xFFA02A, 0xF3D9A0, h -> {
            h.size = 1.05;
            h.thick = 1.3;
        });
        hide(l, "icedragon", "Eisdrache", "Ice dragon", 0.8, 0xE6F6FF, 0x6CBCF0, 0xD4F4FF, 0xFFFFFF, h -> {
            h.kind = 0xD0;
            h.thick = 1.15;
        });
        hide(l, "ender", "Enderdrache", "Ender dragon", 0.8, 0x2C2C33, 0x17171C, 0x24222C, 0xB9B4C6, h -> {
            h.size = 1.1;
            h.thick = 1.35;
            h.scallop = 0.2;
            h.extra = (x, y) -> Math.abs(noise(x * 0.28, y * 0.28, 8) - 0.5) < 0.025 ? glow(0xD04BFF) : 0;
        });
        hide(l, "nether", "Netherbrand", "Nether blaze", 0.8, 0x2A1414, 0x3A1410, 0x24100E, 0x120808, h -> {
            h.thick = 1.2;
            h.extra = (x, y) -> {
                double v = Math.abs(noise(x * 0.35, y * 0.35, 5) - 0.5);
                return v < 0.03 ? glow(0xFFD84A) : v < 0.075 ? glow(0xFF6A14) : 0;
            };
        });
        hide(l, "sculk", "Sculk", "Sculk", 0.8, 0x0B2A33, 0x0A1C24, 0x0E2E38, 0xCFD9C0, h ->
            h.extra = (x, y) -> noise(x * 0.8, y * 0.8, 12) > 0.8 ? glow(0x2BE8E0) : noise(x * 0.5, y * 0.5, 3) > 0.72 ? rgb(0x11606A) : 0);
        hide(l, "shadow", "Schatten", "Shadow", 0.9, 0x0C0A12, 0x2A1B4A, 0x7A3BD8, 0x9C5BFF, h -> {
            h.kind = 0xA0;
            h.hole = 0.3;
        });
        hide(l, "bones", "Knochen", "Bones", 0.7, 0xE9E2CE, 0, 0, 0xC9BE9E, h -> {
            h.skinless = true;
            h.thick = 1.5;
            h.fingers = new double[]{22, 23, 21, 18, 14};
            h.angles = new double[]{40, 12, -16, -44, -72};
        });
        hide(l, "hologram", "Hologramm", "Hologram", 0.7, 0x35F2FF, 0x18C8FF, 0x35F2FF, 0xB8FBFF, h ->
            h.extra = (x, y) -> (Math.floorMod((int) Math.floor(x / 1.5), 2) == 0) == (Math.floorMod((int) Math.floor(y / 1.5), 2) == 0) ? glass(0x1FD8FF, 0.4) : glass(0x0A7BFF, 0.22));

        add(l, "monarch", "Monarchfalter", "Monarch", 1.5, () -> butterfly(1, false, plain(0xFFB13B, 0xF07818, 0x1B1512, 0xFFF3DD)));
        add(l, "morpho", "Blauer Morpho", "Blue morpho", 1.5, () -> butterfly(1, false, plain(0x8CE4FF, 0x1C6CF0, 0x0B1230, 0xCDEBFF)));
        add(l, "rosefly", "Rosenfalter", "Rose butterfly", 1.5, () -> butterfly(0.9, false, plain(0xFFE1EF, 0xFF6FAE, 0x7A1846, 0xFFFFFF)));
        add(l, "deathhead", "Totenkopffalter", "Death moth", 1.2, () -> butterfly(1, false, plain(0xE8C25A, 0x7A4B1C, 0x1A100C, 0xB89058)));
        add(l, "luna", "Mondfalter", "Luna moth", 1.2, () -> butterfly(1, true, (x, y, up, e, r) -> {
            double q = Math.hypot(x - (up ? 11 : 8), y - (up ? 9 : -8));
            if (q < 1.1) return rgb(0x5A2A50);
            if (q < 2) return rgb(0xFFF0A0);
            if (e > 0.86) return rgb(up ? 0x8C3B63 : 0x86D8A0);
            return grad(Math.floor(r * 5) / 5, 0xF1FFE6, 0xB9F0B0, 0x86D8A0);
        }));
        add(l, "neonfly", "Neonfalter", "Neon butterfly", 1.5, 0.1f, () -> butterfly(1, true, (x, y, up, e, r) ->
            e > 0.84 || vein(x, y) ? glow(0xFF3DF2) : glass(grad(r, 0x2B0A4A, 0x7A1CFF), 0.45)));
        add(l, "fairy", "Fee", "Fairy", 2, () -> butterfly(0.85, false, (x, y, up, e, r) ->
            e > 0.86 ? glow(0xFFE6FF) : vein(x, y) ? glass(0xFFFFFF, 0.7) : hash(Math.floor(x), Math.floor(y), 5) > 0.96 ? glow(0xFFFFFF) : glass(grad(r, 0xFFC7F2, 0xB7D8FF, 0xC8FFE9), 0.42)));
        add(l, "dragonfly", "Libelle", "Dragonfly", 2.4, () -> blades(List.of(new B(0, 1, 24, 25, 2.6), new B(0, -1, -8, 23, 2.8)), 0.7, 26, (x, y, t, d, i) ->
            Math.abs(d) > 0.75 ? glow(0xBFF6FF) : Math.abs(d) < 0.12 ? glow(0x7DE0F0) : t > 0.82 && d > 0.2 ? rgb(0x1B4A5A) : glass(0x9BE8FF, 0.35), null));

        add(l, "crystal", "Amethyst", "Amethyst", 0.5, () -> blades(fan(7, 82, -62, 18, 12, 2.7), 0.45, 24, (x, y, t, d, i) ->
            d > 0.55 ? rgb(0xF0D8FF) : d > 0 ? grad(t, 0xB57BFF, 0xD9AEFF) : d > -0.6 ? grad(t, 0x7A3FD0, 0xA968F0) : rgb(0x5A2AA8), null));
        add(l, "ice", "Eissplitter", "Ice shards", 0.5, () -> blades(fan(8, 78, -70, 20, 11, 2.2), 0.3, 24, (x, y, t, d, i) ->
            d > 0.5 ? glow(0xF4FDFF) : d > -0.1 ? glass(0xBDEBFF, 0.85) : glass(0x6FC3F2, 0.8), null));
        add(l, "emerald", "Smaragd", "Emerald", 0.5, () -> blades(fan(6, 74, -56, 18, 12, 3), 0.5, 24, (x, y, t, d, i) ->
            d > 0.55 ? rgb(0xD6FFE4) : d > 0 ? rgb(0x41F384) : d > -0.6 ? rgb(0x17C65A) : rgb(0x0C7A3A), null));
        add(l, "ruby", "Rubin", "Ruby", 0.5, () -> blades(fan(6, 74, -56, 18, 12, 3), 0.5, 24, (x, y, t, d, i) ->
            d > 0.55 ? rgb(0xFFD6DC) : d > 0 ? rgb(0xFF4460) : d > -0.6 ? rgb(0xD01434) : rgb(0x860A22), null));
        add(l, "obsidian", "Obsidian", "Obsidian", 0.5, () -> blades(fan(7, 78, -60, 20, 12, 2.5), 0.4, 25, (x, y, t, d, i) ->
            Math.abs(d) > 0.8 ? glow(0x9A4BFF) : noise(x, y, i) > 0.72 ? rgb(0x3B2A5C) : d > 0 ? rgb(0x1E1830) : rgb(0x120E1E), null));
        add(l, "energy", "Energieklingen", "Energy blades", 0.6, () -> blades(fan(6, 64, -52, 23, 14, 1.5), 0.25, 27, glassy(0x3DF0FF, 0x2A6BFF, 0.7), null));
        add(l, "neon", "Neon", "Neon", 0.6, 0.12f, () -> blades(fan(6, 64, -52, 23, 14, 1.5), 0.25, 27, glassy(0xFF3DC8, 0x9A3DFF, 0.6), null));
        add(l, "saber", "Laserklingen", "Laser blades", 0.6, () -> blades(fan(5, 56, -44, 22, 15, 1.3), 0.15, 27, (x, y, t, d, i) ->
            t < 0.16 ? rgb(0x50545E) : Math.abs(d) < 0.45 ? glow(0xFFE4E4) : glass(0xFF2A3A, 0.8), null));
        add(l, "swords", "Schwertflügel", "Sword wings", 0.5, () -> blades(fan(6, 62, -50, 23, 16, 1.6), 0.28, 27, (x, y, t, d, i) ->
            t < 0.16 ? rgb(0x5B3A22) : t < 0.23 ? rgb(0xE2B23A) : d > 0.1 ? rgb(0xE9F2F6) : d > -0.12 ? rgb(0x7D8C99) : rgb(0xB7C5CF), null));
        add(l, "netherite", "Netheritklingen", "Netherite blades", 0.5, () -> blades(fan(6, 62, -50, 23, 15, 1.8), 0.28, 27, (x, y, t, d, i) ->
            t < 0.18 ? rgb(0xC8912E) : Math.abs(d) < 0.14 ? glow(0xFF7A2A) : d > 0 ? rgb(0x4E4A50) : rgb(0x322E34), null));
        add(l, "gold", "Goldflügel", "Golden wings", 0.6, () -> blades(fan(8, 58, -70, 22, 12, 2.2), 0.55, 26, (x, y, t, d, i) ->
            d > 0.5 ? rgb(0xFFF6BE) : d > -0.2 ? grad(Math.floor(t * 5) / 5, 0xF9CF45, 0xFFE27A) : rgb(0xC98A1C), null));
        add(l, "flame", "Flammen", "Flames", 0.9, () -> blades(fan(9, 80, -66, 21, 10, 2.8), 0.22, 25, fire(0xFFF3B0, 0xFFC23A, 0xFF7418, 0xE0301A), null));
        add(l, "soulflame", "Seelenfeuer", "Soul fire", 0.9, () -> blades(fan(9, 80, -66, 21, 10, 2.8), 0.22, 25, fire(0xF0FFFF, 0x8CF6FF, 0x2CC4E6, 0x1476B8), null));
        add(l, "cursedflame", "Fluchfeuer", "Cursed fire", 0.9, () -> blades(fan(9, 80, -66, 21, 10, 2.8), 0.22, 25, fire(0xF6E0FF, 0xC77BFF, 0x8A2CE6, 0x3E1076), null));
        add(l, "leaf", "Blätter", "Leaves", 0.8, () -> blades(fan(7, 70, -62, 18, 12, 3), 0.42, 24, (x, y, t, d, i) ->
            Math.abs(d) < 0.1 ? rgb(0xB9E27A) : Math.abs((t * 9 + Math.abs(d) * 1.6) % 1 - 0.5) < 0.1 ? rgb(0x2E7A30) : d > 0 ? rgb(0x58B947) : rgb(0x419A3A), null));
        add(l, "autumn", "Herbstlaub", "Autumn leaves", 0.8, () -> blades(fan(7, 70, -62, 18, 12, 3), 0.42, 24, (x, y, t, d, i) ->
            Math.abs(d) < 0.1 ? rgb(0x6B2E12) : shade(grad((i * 0.37) % 1, 0xD8431F, 0xF08A24, 0xF5C23C), d > 0 ? 1 : 0.84), null));
        add(l, "candy", "Zuckerstange", "Candy cane", 0.7, () -> blades(fan(6, 62, -54, 20, 12, 1.9), 0.12, 25, (x, y, t, d, i) ->
            Math.floorMod((int) Math.floor(t * 9 + d * 0.5), 2) == 0 ? rgb(0xE63946) : rgb(0xFFF8F5), null));
        add(l, "mech", "Mecha", "Mech", 0.5, () -> blades(fan(5, 48, -46, 23, 15, 2.6), 0.2, 27, (x, y, t, d, i) -> {
            if (Math.abs(d) < 0.16 && t > 0.2) return glow(0x35D8FF);
            if (Math.abs((t * 4) % 1) < 0.09) return rgb(0x2B3038);
            return d > 0 ? rgb(0xC9D1DA) : rgb(0x8E99A6);
        }, (x, y, z) -> {
            double q = Math.hypot(x - 2.5, y);
            return q < 1 ? glow(0x35D8FF) : q < 3 ? rgb(0x454C57) : q < 3.6 ? rgb(0x2B3038) : 0;
        }));
        add(l, "steampunk", "Steampunk", "Steampunk", 0.5, () -> blades(fan(6, 54, -56, 22, 13, 2.5), 0.5, 26, (x, y, t, d, i) -> {
            if (Math.abs(d) < 0.14) return rgb(0x5A3418);
            if (Math.floorMod((int) (t * 12), 3) == 0 && Math.abs(d) > 0.5 && Math.abs(d) < 0.75) return rgb(0xF0CF7A);
            return d > 0 ? rgb(0xC07A36) : rgb(0x97592A);
        }, (x, y, z) -> {
            double q = Math.hypot(x - 4, y), g = 4.2 + (Math.cos(Math.atan2(y, x - 4) * 9) > 0 ? 0.9 : 0);
            return q < 1 ? rgb(0x4A2E18) : q < 2 ? rgb(0xE2B866) : q < 2.7 ? 0 : q < g ? rgb(0xC9973F) : 0;
        }));
        add(l, "hearts", "Herzen", "Hearts", 1.2, () -> {
            double[][] hs = {{9, 4, 7}, {17.5, 7, 4.6}, {7, -7, 4.6}, {15, -3.5, 3.4}};
            return new Vox(0, -14, -0.25, 24, 16, 0.25, U).fill((x, y, z) -> {
                for (double[] h : hs) {
                    double k = heart(x - h[0], y - h[1], h[2]);
                    if (k < 0) return k > -0.02 ? rgb(0xFFD5E4) : Math.hypot(x - h[0] + h[2] * 0.4, y - h[1] - h[2] * 0.35) < h[2] * 0.2 ? glow(0xFFFFFF) : rgb(0xFF4F8B);
                }
                return 0;
            });
        });
        add(l, "cloud", "Wolken", "Clouds", 0.7, () -> {
            double[][] bs = {{4, 1, 4}, {8, 5, 5}, {13, 8, 5}, {18, 8, 4}, {22, 6, 3}, {10, -1, 5}, {15, 2, 5}, {20, 2, 3}, {6, -5, 4}, {12, -6, 4}, {17, -4, 3}};
            return new Vox(0, -12, -2, 25, 14, 2, 0.5).fill((x, y, z) -> {
                double m = 9;
                for (double[] b : bs) m = Math.min(m, ell(x - b[0], y - b[1], z, b[2], b[2], Math.min(2, b[2] * 0.5)));
                return m >= 1 ? 0 : y < -3 ? rgb(0xCFD8EA) : y < 2 ? rgb(0xE6EBF5) : rgb(0xFFFFFF);
            });
        });
    }
}
