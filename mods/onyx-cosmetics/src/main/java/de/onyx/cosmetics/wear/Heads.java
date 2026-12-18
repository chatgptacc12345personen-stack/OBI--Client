package de.onyx.cosmetics.wear;

import static de.onyx.cosmetics.wear.Art.*;

import de.onyx.cosmetics.wear.Wear.Anim;
import de.onyx.cosmetics.wear.Wear.At;
import de.onyx.cosmetics.wear.Wear.Part;
import de.onyx.cosmetics.wear.Wear.Slot;
import java.util.List;
import java.util.function.Supplier;

/** Halos, hats and things for the face. The head is x -4..4, y 0..8, z -4..4 (the skin's outer layer half a pixel more). */
final class Heads {
    private Heads() {}

    private static final double TAU = Math.PI * 2;

    static Part head(Supplier<Vox> v) {
        return new Part(At.HEAD, v);
    }

    static void add(List<Wear> l, Slot s, String id, String de, String en, Part... parts) {
        List<Part> ps = List.of(parts);
        l.add(new Wear(s, id, de, en, () -> ps));
    }

    /** Floats above the head and turns slowly. */
    static Anim above(double y, double turn) {
        return (m, c, i) -> m.translate(0f, (float) (y + 0.45 * Math.sin(c.t() * 1.8)), 0f).rotateY((float) (c.t() * turn));
    }

    /** Copies on a circle. */
    static Anim orbit(int n, double r, double y, double turn, double self, double wave) {
        return (m, c, i) -> {
            double a = c.t() * turn + i * TAU / n;
            m.translate((float) (Math.cos(a) * r), (float) (y + wave * Math.sin(c.t() * 2 + i * 2.1)), (float) (Math.sin(a) * r)).rotateY((float) (c.t() * self - a));
        };
    }

    /** A little flat picture: one letter per cube, a = first colour. */
    static Vox sprite(double u, String art, int... pal) {
        String[] rows = art.split("/");
        int w = 0;
        for (String r : rows) w = Math.max(w, r.length());
        int ww = w, hh = rows.length;
        return new Vox(-ww * u / 2, -hh * u / 2, -u / 2, ww * u / 2, hh * u / 2, u / 2, u).fill((x, y, z) -> {
            int i = (int) Math.floor(x / u + ww / 2.0), j = hh - 1 - (int) Math.floor(y / u + hh / 2.0);
            char ch = j < 0 || j >= hh || i >= rows[j].length() ? '.' : rows[j].charAt(i);
            return ch == '.' ? 0 : pal[ch - 'a'];
        });
    }

    static final String HEART = ".aa.aa./abbaaaa/abaaaaa/aaaaaaa/.aaaaa./..aaa../...a...", STAR = "...a.../...a.../aaabaaa/.abbba./..aba../.aa.aa./.a...a.",
        FLOWER = ".aa.aa./aaaaaaa/aaabaaa/.abbba./aaabaaa/aaaaaaa/.aa.aa.", BOLT = "...aa/..aa./.aaa./aaaaa/..aa./.aa../.a...", DROP = "..a../..a../.aaa./abaaa/aaaaa/.aaa.",
        NOTE = "..aaaa/..a..a/..a..a/..a..a/aaa.aa/aaaaaa/.a..a.", FLAKE = "a..a..a/.a.a.a./..aaa../aaabaaa/..aaa../.a.a.a./a..a..a", SKULL = ".aaaaa./aaaaaaa/abbabba/abbabba/aaabaaa/.aaaaa./.a.a.a.", FLAME = "..a../.aa../.aba./aabba/abcba/abcba/.aba.",
        PETAL = ".aa./aaab/aabb/.bb.", BUTTER = "aa.b.aa/aaabaaa/aaabaaa/.aabaa./aa.b.aa";

    static Vox ringBox(double r) {
        return new Vox(-r, -3, -r, r, 3, r, 0.5);
    }

    static Supplier<Vox> ring(double R, double r, Vox.F paint) {
        return () -> {
            Vox v = ringBox(R + r + 1);
            return v.ring(0, 0, 0, R, r, 1).fill((x, y, z) -> v.at(x, y, z) == 1 ? paint.at(x, y, z) : 0);
        };
    }

    static double angle(double x, double z) {
        return Math.atan2(z, x) / TAU + 0.5;
    }

    // ------------------------------------------------------------------ halos

    static void halos(List<Wear> l) {
        Slot s = Slot.HALO;
        add(l, s, "classic", "Klassisch", "Classic", head(ring(5, 0.8, (x, y, z) -> y > 0.3 ? glow(0xFFF3B0) : glow(0xFFD23F))).anim(above(11.5, 0.5)));
        add(l, s, "holy", "Heilig", "Holy", head(ring(5, 0.6, (x, y, z) -> glow(0xFFFFFF))).anim(above(11.5, 0.5)), head(ring(5, 1.4, (x, y, z) -> glass(0xFFF2C0, 0.28))).anim(above(11.5, 0.5)));
        add(l, s, "gold", "Goldreif", "Golden ring", head(ring(5, 1, (x, y, z) -> Math.floorMod((int) (angle(x, z) * 24), 3) == 0 ? rgb(0xFFF0A8) : y > 0 ? rgb(0xF7C83A) : rgb(0xC98F1E))).anim(above(11.5, 0.5)));
        add(l, s, "demon", "Dämonisch", "Demonic", head(() -> {
            Vox v = ringBox(8);
            v.ring(0, 0, 0, 5, 0.9, glow(0xFF2A2A));
            for (int i = 0; i < 8; i++) {
                double a = i * TAU / 8;
                v.rod(Math.cos(a) * 5, 0, Math.sin(a) * 5, Math.cos(a) * 7.4, 1.6, Math.sin(a) * 7.4, 0.9, 0.3, rgb(0x2A0A0E));
            }
            return v;
        }).anim(above(11.5, 0.6)));
        add(l, s, "dark", "Finster", "Dark", head(ring(5, 0.8, (x, y, z) -> noise(x, y, z) > 0.62 ? glow(0xA24BFF) : rgb(0x17111F))).anim(above(11.5, -0.5)), head(ring(5, 1.4, (x, y, z) -> glass(0x6A1FD0, 0.25))).anim(above(11.5, -0.5)));
        add(l, s, "broken", "Zerbrochen", "Broken", head(ring(5, 0.8, (x, y, z) -> {
            double a = angle(x, z) * 5;
            return a - Math.floor(a) < 0.22 + 0.1 * Math.floor(a % 2) ? 0 : y > 0.2 ? glow(0xFFE9A0) : rgb(0xB58A2E);
        })).anim((m, c, i) -> m.translate(0.6f, 11.5f + 0.4f * (float) Math.sin(c.t() * 1.6), 0f).rotateZ(0.22f).rotateY(c.t() * 0.3f)));
        add(l, s, "double", "Doppelring", "Double ring", head(ring(5, 0.6, (x, y, z) -> glow(0xFFE27A))).anim((m, c, i) -> m.translate(0f, 12f, 0f).rotateZ(0.25f + 0.1f * (float) Math.sin(c.t())).rotateY(c.t())),
            head(ring(6.6, 0.5, (x, y, z) -> glow(0xFFFFFF))).anim((m, c, i) -> m.translate(0f, 12f, 0f).rotateX(0.3f * (float) Math.sin(c.t() * 0.9)).rotateZ(-0.25f).rotateY(-c.t())));
        add(l, s, "gyro", "Gyroskop", "Gyroscope", head(ring(4, 0.5, (x, y, z) -> glow(0x7DF3FF))).copies(3).anim((m, c, i) -> m.translate(0f, 14.5f, 0f).rotateY(i * 1.05f + c.t() * 0.6f).rotateX(1.2f + c.t() * (0.9f + i * 0.35f))),
            head(() -> new Vox(-1.5, -1.5, -1.5, 1.5, 1.5, 1.5, 0.5).ball(0, 0, 0, 1.4, glow(0xFFFFFF))).anim(above(14.5, 1)));
        add(l, s, "neon", "Neonring", "Neon ring", head(ring(5.4, 0.6, (x, y, z) -> glow(0xFF2BD6))).hue(0.12f).anim(above(11.5, 0.8)), head(ring(5.4, 1.4, (x, y, z) -> glass(0xFF2BD6, 0.25))).hue(0.12f).anim(above(11.5, 0.8)));
        add(l, s, "rainbow", "Regenbogenring", "Rainbow ring", head(ring(5.4, 0.9, (x, y, z) -> glow(hsv(Math.floor(angle(x, z) * 18) / 18, 0.75, 1)))).anim(above(11.5, 1.2)));
        add(l, s, "ice", "Eisring", "Ice ring", head(() -> {
            Vox v = ringBox(7);
            v.ring(0, 0, 0, 5, 0.9, glow(0xBFEFFF));
            for (int i = 0; i < 10; i++) {
                double a = i * TAU / 10;
                v.rod(Math.cos(a) * 5, 0, Math.sin(a) * 5, Math.cos(a) * 5, i % 2 == 0 ? -2.8 : 2.6, Math.sin(a) * 5, 0.8, 0.2, rgb(i % 2 == 0 ? 0x8CD6F8 : 0xE8FAFF));
            }
            return v;
        }).anim(above(12, 0.4)));
        add(l, s, "sun", "Sonne", "Sun", head(() -> {
            Vox v = ringBox(9);
            v.ring(0, 0, 0, 4.6, 0.9, glow(0xFFE36A));
            for (int i = 0; i < 12; i++) {
                double a = i * TAU / 12, e = i % 2 == 0 ? 8.6 : 7;
                v.rod(Math.cos(a) * 5, 0, Math.sin(a) * 5, Math.cos(a) * e, 0, Math.sin(a) * e, 0.8, 0.3, glow(i % 2 == 0 ? 0xFFB02E : 0xFFD24A));
            }
            return v;
        }).anim(above(11.5, 0.5)));
        add(l, s, "sundisc", "Strahlenkranz", "Sunburst", head(() -> new Vox(-9, -9, -0.25, 9, 9, 0.25, 0.5).fill((x, y, z) -> {
            double r = Math.hypot(x, y), a = Math.atan2(x, y) / TAU * 16, k = Math.abs(a - Math.floor(a) - 0.5) * 2;
            double len = Math.floorMod((int) Math.floor(a), 2) == 0 ? 8.8 : 7.2;
            return r > 4.6 && r < 5.8 ? glow(0xFFE79A) : r > 6.2 && r < len && k < 0.9 - (r - 6) / 4 ? glow(0xFFC63A) : 0;
        })).anim((m, c, i) -> m.translate(0f, 4.5f, 5.6f).rotateZ(c.t() * 0.25f)));
        add(l, s, "moon", "Mondsichel", "Crescent moon", head(() -> new Vox(-8, -8, -0.5, 8, 8, 0.5, 0.5).fill((x, y, z) -> {
            boolean in = Math.hypot(x, y) < 7.4 && Math.hypot(x - 1, y - 2.6) > 6.3;
            return in ? noise(x * 0.8, y * 0.8, 2) > 0.66 ? glow(0xC9CFEA) : glow(0xF2F4FF) : 0;
        })).anim((m, c, i) -> m.translate(0f, 5f, 6f).rotateZ((float) Math.PI + 0.12f * (float) Math.sin(c.t()))));
        add(l, s, "clock", "Uhrwerk", "Clockwork", head(() -> new Vox(-8, -8, -0.25, 8, 8, 0.25, 0.5).fill((x, y, z) -> {
            double r = Math.hypot(x, y), a = Math.atan2(x, y) / TAU * 12, k = Math.abs(a - Math.round(a));
            return r > 6.6 && r < 7.8 ? rgb(0xE5B94E) : r > 5 && r < 6.2 && k < 0.12 ? rgb(0xFFF3CF) : r < 0.9 ? rgb(0xFFE9A8) : 0;
        })).anim((m, c, i) -> m.translate(0f, 4.5f, 5.6f)), head(() -> new Vox(-0.5, 0, -0.5, 0.5, 5, 0.5, 0.5).fill((x, y, z) -> glow(0xFFF3CF))).copies(2).anim((m, c, i) -> m.translate(0f, 4.5f, 5.6f).rotateZ(c.t() * (i == 0 ? 1f : 0.2f)).scale(1f, i == 0 ? 1f : 0.65f, 1f)));
        add(l, s, "stars", "Sternenkreis", "Star circle", head(() -> sprite(0.45, STAR, glow(0xFFE27A), glow(0xFFFFFF))).copies(6).anim(orbit(6, 6.5, 11, 0.9, 2, 0.5)));
        add(l, s, "hearts", "Herzkreis", "Heart circle", head(() -> sprite(0.45, HEART, rgb(0xFF4F7E), glow(0xFFFFFF))).copies(6).anim(orbit(6, 6.5, 11, 0.9, 1.5, 0.5)));
        add(l, s, "gems", "Kristallkreis", "Crystal circle", head(() -> new Vox(-1.5, -2.5, -1.5, 1.5, 2.5, 1.5, 0.5).fill((x, y, z) -> Math.abs(x) + Math.abs(z) < 1.4 - Math.abs(y) * 0.5 ? x > 0 ? glow(0xD7A6FF) : rgb(0x9A52F0) : 0)).copies(7).anim(orbit(7, 6.5, 11.5, 0.7, 1.4, 0.7)));
        add(l, s, "planets", "Sonnensystem", "Solar system", head(() -> new Vox(-2, -2, -2, 2, 2, 2, 0.5).ball(0, 0, 0, 1.9, glow(0xFFCF4A))).anim(above(13, 1)),
            head(() -> new Vox(-1, -1, -1, 1, 1, 1, 0.5).ball(0, 0, 0, 1, rgb(0x4FA3FF))).anim(orbit(1, 4.5, 13, 1.6, 0, 0)), head(() -> new Vox(-1, -1, -1, 1, 1, 1, 0.5).ball(0, 0, 0, 0.9, rgb(0xE0603A))).anim(orbit(1, 6.4, 13, -1.1, 0, 0)),
            head(() -> new Vox(-2.5, -1.5, -2.5, 2.5, 1.5, 2.5, 0.5).ball(0, 0, 0, 1.3, rgb(0xE8C98A)).ring(0, 0, 0, 2, 0.35, rgb(0xB8935A))).anim(orbit(1, 8.6, 13, 0.7, 0, 0)));
        add(l, s, "saturn", "Saturnring", "Saturn ring", head(() -> new Vox(-10, -0.5, -10, 10, 0.5, 10, 0.5).fill((x, y, z) -> {
            double r = Math.hypot(x, z);
            return y < 0 || r < 6.4 || r > 9.6 || r > 8.2 && r < 8.7 ? 0 : glass(grad((r - 6.4) / 3.2, 0xFFE2B0, 0xC98F5A), 0.85);
        })).anim((m, c, i) -> m.translate(0f, 4f, 0f).rotateZ(0.35f).rotateY(c.t() * 0.5f)));
        add(l, s, "flame", "Flammenring", "Ring of fire", head(() -> sprite(0.5, FLAME, glow(0xFF5A14), glow(0xFFB52E), glow(0xFFF3B0))).copies(9).anim((m, c, i) -> {
            orbit(9, 5.4, 12, 0.8, 0, 0.3).at(m, c, i);
            m.scale(1f, 1f + 0.25f * (float) Math.sin(c.t() * 9 + i * 2), 1f);
        }), head(ring(5.4, 0.6, (x, y, z) -> glow(0xFF7A1C))).anim((m, c, i) -> m.translate(0f, 10.4f, 0f)));
        add(l, s, "soul", "Seelenring", "Soul ring", head(() -> sprite(0.5, FLAME, glow(0x1E9CC8), glow(0x53E0F5), glow(0xE6FFFF))).copies(9).anim((m, c, i) -> {
            orbit(9, 5.4, 12, 0.8, 0, 0.3).at(m, c, i);
            m.scale(1f, 1f + 0.25f * (float) Math.sin(c.t() * 9 + i * 2), 1f);
        }), head(ring(5.4, 0.6, (x, y, z) -> glow(0x2CC4E6))).anim((m, c, i) -> m.translate(0f, 10.4f, 0f)));
        add(l, s, "flowers", "Blumenkranz", "Flower wreath", head(() -> {
            Vox v = new Vox(-7, 5, -7, 7, 10, 7, 0.5);
            v.ring(0, 7.6, 0, 5.3, 0.8, rgb(0x3E8E3A));
            int[] cs = {0xFF6F9C, 0xFFFFFF, 0xFFD24A, 0xB98CFF, 0xFF8A4A, 0x7CC8FF};
            for (int i = 0; i < 12; i++) {
                double a = i * TAU / 12;
                v.ball(Math.cos(a) * 5.6, 7.8, Math.sin(a) * 5.6, 1.35, rgb(cs[i % 6])).ball(Math.cos(a) * 6.5, 8, Math.sin(a) * 6.5, 0.6, rgb(0xFFE79A));
            }
            return v;
        }));
        add(l, s, "laurel", "Lorbeerkranz", "Laurel wreath", head(() -> {
            Vox v = new Vox(-7, 4, -7, 7, 10, 7, 0.5);
            for (int i = 2; i < 22; i++) {
                double a = -Math.PI / 2 + i * TAU / 24;
                v.ball(Math.cos(a) * 5.3, 6.9 + (i % 2) * 0.9, Math.sin(a) * 5.3, 0.9, 0.8, 0.9, rgb(i % 2 == 0 ? 0xF2C544 : 0xFFE38A));
            }
            return v;
        }));
        add(l, s, "thorns", "Dornenkrone", "Crown of thorns", head(() -> {
            Vox v = new Vox(-8, 4, -8, 8, 11, 8, 0.5);
            v.ring(0, 7.2, 0, 5.2, 0.7, rgb(0x4A3424)).ring(0, 6.4, 0, 5.4, 0.6, rgb(0x352418));
            for (int i = 0; i < 14; i++) {
                double a = i * TAU / 14;
                v.rod(Math.cos(a) * 5.2, 7, Math.sin(a) * 5.2, Math.cos(a + 0.2) * 7.2, 7 + (i % 3 - 0.6) * 1.6, Math.sin(a + 0.2) * 7.2, 0.5, 0.25, rgb(0x6B4B32));
            }
            return v;
        }));
        add(l, s, "pixel", "Pixelring", "Pixel halo", head(() -> new Vox(-6, -1, -6, 6, 1, 6, 1).fill((x, y, z) -> {
            double q = Math.max(Math.abs(x), Math.abs(z));
            return q > 4 && Math.abs(x) + Math.abs(z) < 10 && q < 6 && y > 0 ? (Math.floorMod((int) Math.floor(x) + (int) Math.floor(z), 2) == 0 ? glow(0xFFE04A) : glow(0xFFC21F)) : 0;
        })).anim(above(11, 0)));
        add(l, s, "glitch", "Glitch", "Glitch", head(ring(5, 0.6, (x, y, z) -> glow(0xFF2B5E))).anim((m, c, i) -> m.translate((float) (0.5 * Math.signum(Math.sin(c.t() * 7))), 11.7f, 0f)),
            head(ring(5, 0.6, (x, y, z) -> glow(0x2BF0FF))).anim((m, c, i) -> m.translate((float) (-0.5 * Math.signum(Math.sin(c.t() * 7))), 11.2f, 0f)), head(ring(5, 0.5, (x, y, z) -> glow(0xFFFFFF))).anim((m, c, i) -> m.translate(0f, 11.45f, 0f)));
        add(l, s, "butterflies", "Schmetterlinge", "Butterflies", head(() -> sprite(0.5, BUTTER, rgb(0x5AA8FF), rgb(0x1A2444))).copies(5).anim((m, c, i) -> {
            orbit(5, 7, 10.5, 0.7, 0, 1.2).at(m, c, i);
            m.scale(0.35f + 0.65f * Math.abs((float) Math.sin(c.t() * 7 + i)), 1f, 1f);
        }));
        add(l, s, "raincloud", "Regenwolke", "Rain cloud", head(() -> {
            Vox v = new Vox(-7, -3, -5, 7, 4, 5, 0.5);
            return v.ball(-3, 0, 0, 3.6, 2.6, 3.4, rgb(0xB8C0CE)).ball(2.6, -0.2, 0.4, 4, 2.4, 3.6, rgb(0xAEB6C6)).ball(0, 1.4, 0, 3.6, 2.4, 3.2, rgb(0xCBD2DE));
        }).anim(above(16, 0)), head(() -> new Vox(-0.5, -1, -0.5, 0.5, 1, 0.5, 0.5).box(-0.3, -1, -0.3, 0.3, 1, 0.3, glass(0x5AB8FF, 0.85))).copies(8).anim((m, c, i) -> {
            double p = (c.t() * 1.2 + i * 0.37) % 1;
            m.translate((float) (Math.cos(i * 2.4) * 4), (float) (13.5 - 5 * p), (float) (Math.sin(i * 2.4) * 2.6));
        }));
    }

    // ------------------------------------------------------------------ hats

    /** A pointed band around the head. */
    static Vox crown(int metal, int gem, double high, int points) {
        return new Vox(-6, 6, -6, 6, 14, 6, 0.5).fill((x, y, z) -> {
            double r = Math.max(Math.abs(x), Math.abs(z));
            if (r < 4.6 || r > 5.5) return 0;
            double a = angle(x, z) * points, k = Math.abs(a - Math.floor(a) - 0.5) * 2;
            double top = 9 + high * (1 - k);
            if (y > top) return 0;
            if (y > 7 && y < 8.4 && k < 0.22) return glow(gem);
            return y < 7 ? rgb(shade(rgb(metal), 0.8)) : y > top - 0.7 ? shade(rgb(metal), 1.2) : rgb(metal);
        });
    }

    static Vox brim(Vox v, double y, double r, int col) {
        return v.cyl(0, 0, y, y + 1, r, r, col);
    }

    static Vox dome(Vox v, double y, double r, double h, Vox.F col) {
        return v.fill((x, yy, z) -> yy > y && Math.sqrt(Math.pow(x / r, 4) + Math.pow(z / r, 4)) + Math.pow((yy - y) / h, 2) < 1 ? col.at(x, yy, z) : 0);
    }

    static void hats(List<Wear> l) {
        Slot s = Slot.HAT;
        add(l, s, "crown", "Goldkrone", "Golden crown", head(() -> crown(0xF7C63C, 0xFF3A55, 3, 8)));
        add(l, s, "crown_silver", "Silberkrone", "Silver crown", head(() -> crown(0xD5DCE6, 0x45B8FF, 3, 8)));
        add(l, s, "crown_dark", "Dunkle Krone", "Dark crown", head(() -> crown(0x2A2433, 0xB04BFF, 4.2, 6)));
        add(l, s, "crown_ice", "Eiskrone", "Ice crown", head(() -> crown(0x9FE0FF, 0xFFFFFF, 4.8, 10)));
        add(l, s, "crown_emerald", "Smaragdkrone", "Emerald crown", head(() -> crown(0x2BC46A, 0xE6FFF0, 3.4, 8)));
        add(l, s, "crown_float", "Schwebende Krone", "Floating crown", head(() -> crown(0xFFD84F, 0x66E0FF, 3, 8)).anim((m, c, i) -> m.translate(0f, 3.5f + 0.4f * (float) Math.sin(c.t() * 2), 0f).rotateY(c.t() * 0.7f)));
        add(l, s, "kingcrown", "Königskrone", "King's crown", head(() -> {
            Vox v = new Vox(-6, 6, -6, 6, 16, 6, 0.5);
            dome(v, 8, 4.9, 4.4, (x, y, z) -> rgb(0x9E1B32));
            v.fill((x, y, z) -> {
                double r = Math.hypot(x, z);
                if (y < 8.5 && r > 4.4 && r < 5.8) return y < 7 || y > 8 ? rgb(hash(Math.floor(x), 1, Math.floor(z)) > 0.8 ? 0x22222A : 0xFFFFFF) : rgb(0xF7C63C);
                boolean arch = Math.min(Math.abs(x), Math.abs(z)) < 0.8;
                double e = ell(x, y - 8, z, 5.4, 5, 5.4);
                return y > 8 && arch && e < 1 && e > 0.72 ? rgb(0xF7C63C) : 0;
            });
            return v.ball(0, 13.8, 0, 1.1, glow(0x58D8FF));
        }));
        add(l, s, "wizard", "Zauberhut", "Wizard hat", head(() -> {
            Vox v = new Vox(-9, 6, -9, 9, 22, 9, 0.5);
            brim(v, 7.5, 8.2, rgb(0x3A2478));
            v.fill((x, y, z) -> {
                double t = (y - 8.5) / 13, bx = t * t * 3, r = 5.4 * (1 - t) + 0.3;
                if (t < 0 || t > 1 || Math.hypot(x, z - bx) > r) return 0;
                if (y < 10) return rgb(0xE8B93C);
                return hash(Math.floor(x), Math.floor(y), Math.floor(z)) > 0.94 ? glow(0xFFE89A) : t > 0.5 ? rgb(0x53379E) : rgb(0x452C8C);
            });
            return v;
        }));
        add(l, s, "witch", "Hexenhut", "Witch hat", head(() -> {
            Vox v = new Vox(-9, 6, -9, 9, 20, 9, 0.5);
            brim(v, 7.5, 8, rgb(0x1E1B26));
            return v.fill((x, y, z) -> {
                double t = (y - 8.5) / 11, r = 5.2 * (1 - t) + 0.4;
                if (t < 0 || t > 1 || Math.hypot(x - t * t * 2.5, z) > r) return 0;
                return y < 10 ? z < -3.5 && Math.abs(x) < 1.4 ? rgb(0xF0C23C) : rgb(0x5FAE36) : rgb(0x2A2534);
            });
        }));
        add(l, s, "santa", "Weihnachtsmütze", "Santa hat", head(() -> {
            Vox v = new Vox(-7, 5, -7, 10, 17, 7, 0.5);
            v.fill((x, y, z) -> {
                double t = (y - 8) / 7.5, cx = t * t * 5, r = 5.2 * (1 - 0.8 * t);
                return t > 0 && t < 1 && Math.hypot(x - cx, z) < r ? rgb(x - cx > r * 0.5 ? 0xB81E2C : 0xD62839) : 0;
            });
            v.ring(0, 7.6, 0, 5, 1.4, rgb(0xFFFFFF));
            return v.ball(6.8, 13.6, 0, 1.9, rgb(0xFFFFFF));
        }));
        add(l, s, "tophat", "Zylinder", "Top hat", head(() -> brim(new Vox(-8, 6, -8, 8, 18, 8, 0.5), 7.5, 7.4, rgb(0x1B1A20)).cyl(0, 0, 8, 17, 5, 5.4, rgb(0x232229)).cyl(0, 0, 8.5, 10.5, 5.3, 5.3, rgb(0xB3202F))));
        add(l, s, "straw", "Strohhut", "Straw hat", head(() -> {
            Vox v = brim(new Vox(-10, 6, -10, 10, 14, 10, 0.5), 7, 9.2, rgb(0xE3BE6A));
            dome(v, 7.5, 5.4, 4.8, (x, y, z) -> y < 9.5 ? rgb(0xC92A32) : Math.floorMod((int) (y * 2), 2) == 0 ? rgb(0xEBCB7E) : rgb(0xDDB45C));
            return v;
        }));
        add(l, s, "cowboy", "Cowboyhut", "Cowboy hat", head(() -> {
            Vox v = new Vox(-10, 6, -8, 10, 15, 8, 0.5);
            v.fill((x, y, z) -> {
                double lift = x * x * 0.028, e = ell(x, 0, z, 9.4, 1, 7.4);
                return e < 1 && y > 7.2 + lift && y < 8.3 + lift ? rgb(0x7A4B28) : 0;
            });
            return v.fill((x, y, z) -> y > 8 && y < 13 - 0.5 * (2 - Math.min(2, Math.abs(x))) && ell(x, 0, z, 4.9, 1, 5.2) < 1.02 - (y - 8) * 0.03 ? y < 9.5 ? rgb(0x2E1C10) : rgb(0x8B5730) : 0);
        }));
        add(l, s, "cap", "Cap", "Cap", head(() -> {
            Vox v = new Vox(-6, 5, -11, 6, 13, 6, 0.5);
            dome(v, 6.5, 5.4, 4.6, (x, y, z) -> Math.abs(x) < 0.4 ? rgb(0x6B2BD6) : z < -2 ? rgb(0xF2F0F8) : rgb(0x7C3AED));
            return v.fill((x, y, z) -> y > 6.5 && y < 7.5 && z < -4 && ell(x, 0, z + 4.5, 4.8, 1, 5.4) < 1 ? rgb(0x5B21B6) : 0).ball(0, 11.1, 0, 0.8, rgb(0x5B21B6));
        }));
        add(l, s, "backcap", "Cap verkehrt", "Backwards cap", head(() -> {
            Vox v = new Vox(-6, 5, -6, 6, 13, 11, 0.5);
            dome(v, 6.5, 5.4, 4.6, (x, y, z) -> rgb(0x22252E));
            return v.fill((x, y, z) -> y > 6.5 && y < 7.5 && z > 4 && ell(x, 0, z - 4.5, 4.8, 1, 5.4) < 1 ? rgb(0xE23B4E) : 0);
        }));
        add(l, s, "beanie", "Beanie", "Beanie", head(() -> {
            Vox v = new Vox(-6, 5, -6, 6, 15, 6, 0.5);
            dome(v, 6, 5.5, 5.6, (x, y, z) -> y < 8 ? rgb(0xE8E4DC) : Math.floorMod((int) (angle(x, z) * 40), 2) == 0 ? rgb(0x2F7F79) : rgb(0x38938C));
            return v.ball(0, 12.2, 0, 1.7, rgb(0xE8E4DC));
        }));
        add(l, s, "propeller", "Propellermütze", "Propeller cap", head(() -> {
            Vox v = new Vox(-6, 6, -6, 6, 14, 6, 0.5);
            int[] cs = {0xE53E4F, 0xF7C63C, 0x3B82F6, 0x35B869};
            dome(v, 6.5, 5.4, 4.2, (x, y, z) -> rgb(cs[(int) (angle(x, z) * 8) % 4]));
            return v.cyl(0, 0, 10, 12.5, 0.6, 0.6, rgb(0x33333B));
        }), head(() -> new Vox(-6, 12, -1, 6, 13, 1, 0.5).fill((x, y, z) -> y < 12.5 && Math.abs(z) < 0.4 + Math.abs(x) * 0.11 ? rgb(x > 0 ? 0xE53E4F : 0x3B82F6) : 0)).anim((m, c, i) -> m.rotateY(c.t() * 9 + c.run() * 2)));
        add(l, s, "viking", "Wikingerhelm", "Viking helmet", head(() -> {
            Vox v = new Vox(-10, 4, -6, 10, 15, 6, 0.5);
            dome(v, 6, 5.5, 5, (x, y, z) -> y < 7.2 || Math.abs(x) < 0.8 ? rgb(0xB8863B) : rgb(0x8D97A3));
            for (int k = -1; k < 2; k += 2) v.rod(k * 5, 8, 0, k * 8, 9, 0, 1.6, 1.3, rgb(0xF0E6CE)).rod(k * 8, 9, 0, k * 8.8, 14, 0, 1.3, 0.3, rgb(0xE0D2B0));
            return v;
        }));
        add(l, s, "knight", "Ritterhelm", "Knight helmet", head(() -> new Vox(-6, -1, -6, 6, 15, 8, 0.5).fill((x, y, z) -> {
            double q = Math.max(Math.abs(x), Math.abs(z));
            if (Math.abs(x) < 0.8 && y > 9 && z > -2 && y < 14 - Math.abs(z - 2) * 0.5 && z < 7.5) return rgb(0xC2202F);
            if (q < 4.7 || q > 5.5) return y > 8.6 && y < 9.4 && q < 5.5 ? rgb(0xA9B4C0) : 0;
            if (y < -0.5 || y > 9.4) return 0;
            if (z < -4.6 && y > 3.4 && y < 4.8 && Math.abs(x) < 3.8) return Math.abs(x) < 0.5 ? rgb(0xE2B84A) : 0;
            if (z < -4.6 && y < 3 && y > 0.5 && Math.floorMod((int) (x + 8), 2) == 0 && Math.abs(x) < 3) return rgb(0x2B3038);
            return Math.abs(x) < 0.5 && z < -4.6 ? rgb(0xE2B84A) : y < 0.5 || y > 7.6 ? rgb(0x8793A0) : rgb(0xB9C4CF);
        })));
        add(l, s, "party", "Partyhut", "Party hat", head(() -> {
            int[] cs = {0xFF4F8B, 0xFFD24A, 0x4FC3FF};
            return new Vox(-5, 7, -5, 5, 18, 5, 0.5).fill((x, y, z) -> y > 8 && y < 16 && Math.hypot(x, z) < 4.2 * (16 - y) / 8 ? rgb(cs[Math.floorMod((int) Math.floor((y + angle(x, z) * 6) / 1.6), 3)]) : 0).ball(0, 16, 0, 1.3, rgb(0xFFFFFF));
        }));
        add(l, s, "chef", "Kochmütze", "Chef hat", head(() -> new Vox(-7, 6, -7, 7, 18, 7, 0.5).cyl(0, 0, 7, 12, 4.9, 4.9, rgb(0xF4F2EE)).ball(-2.5, 13, -2, 3.8, rgb(0xFFFFFF)).ball(2.5, 13, -2, 3.8, rgb(0xFAF8F4)).ball(0, 13, 2.6, 3.8, rgb(0xFFFFFF)).ball(0, 14.4, 0, 3.4, rgb(0xFFFFFF))));
        add(l, s, "pirate", "Piratenhut", "Pirate hat", head(() -> new Vox(-9, 6, -7, 9, 15, 7, 0.5).fill((x, y, z) -> {
            double top = 13.4 - x * x * 0.08;
            boolean edge = y > top - 1 && y < top;
            if (Math.abs(z) > 4.6 && Math.abs(z) < 5.6 && Math.abs(x) < 8 && y > 7 && y < top) {
                if (z < 0 && Math.abs(x) < 1.6 && y > 8.6 && y < 11.4) return y > 9.4 && Math.abs(Math.abs(x) - 0.75) < 0.4 && y < 10.4 ? rgb(0x1B1A20) : rgb(0xF2EEE2);
                return edge ? rgb(0xE5B94E) : rgb(0x1E1C24);
            }
            return Math.abs(z) < 4.6 && Math.abs(x) < 5 && y > 7.5 && y < 10.5 ? rgb(0x1E1C24) : 0;
        })));
        add(l, s, "grad", "Doktorhut", "Graduation cap", head(() -> new Vox(-7, 6, -7, 7, 12, 7, 0.5).cyl(0, 0, 6.5, 9, 5.2, 5, rgb(0x1E2233)).box(-6.5, 9, -6.5, 6.5, 10, 6.5, rgb(0x272C42)).box(-0.6, 10, -0.6, 0.6, 10.5, 0.6, rgb(0xF2C544)).box(5.4, 6.5, -0.6, 6.4, 10.5, 0.6, rgb(0xF2C544))));
        add(l, s, "headphones", "Kopfhörer", "Headphones", head(() -> {
            Vox v = new Vox(-7, 1, -3, 7, 11, 3, 0.5);
            v.fill((x, y, z) -> Math.abs(z) < 1 && y > 5 && Math.abs(Math.hypot(x, y - 4) - 5.6) < 0.6 ? rgb(0x22242C) : 0);
            return v.fill((x, y, z) -> {
                double q = Math.hypot(y - 4, z);
                return Math.abs(x) > 4.6 && Math.abs(x) < 6.6 && q < 2.7 ? Math.abs(x) > 6 && q > 1 && q < 2 ? glow(0xA855F7) : Math.abs(x) < 5.4 ? rgb(0x3A3D48) : rgb(0x22242C) : 0;
            });
        }));
        add(l, s, "gamer", "Gaming-Headset", "Gaming headset", head(() -> {
            Vox v = new Vox(-7, -1, -7, 7, 11, 3, 0.5);
            v.fill((x, y, z) -> Math.abs(z) < 1 && y > 5 && Math.abs(Math.hypot(x, y - 4) - 5.6) < 0.6 ? glow(Math.abs(x) < 3 ? 0x2BF0A0 : 0x2B8CFF) : 0);
            v.fill((x, y, z) -> {
                double q = Math.max(Math.abs(y - 4), Math.abs(z));
                return Math.abs(x) > 4.6 && Math.abs(x) < 6.6 && q < 2.6 ? Math.abs(x) > 6 && q > 1.4 && q < 2.1 ? glow(0x2BF0A0) : rgb(0x1B1D24) : 0;
            });
            return v.rod(5.8, 2, -1, 5, 0.6, -5.4, 0.5, 0.4, rgb(0x1B1D24)).rod(5, 0.6, -5.4, 2, 0.6, -5.9, 0.4, 0.4, rgb(0x1B1D24)).ball(1.8, 0.6, -5.9, 0.7, glow(0xFF3A4A));
        }));
        add(l, s, "catears", "Katzenohren", "Cat ears", head(() -> ears(0x2A2730, 0xFF9FC0, 4.5, 2.2)));
        add(l, s, "foxears", "Fuchsohren", "Fox ears", head(() -> ears(0xE5772E, 0xFFF1E0, 6, 2.4)));
        add(l, s, "wolfears", "Wolfsohren", "Wolf ears", head(() -> ears(0x8D93A0, 0xD9C7C0, 5, 2.3)));
        add(l, s, "whiteears", "Weiße Katzenohren", "White cat ears", head(() -> ears(0xFAFAFF, 0xFFB3D1, 4.5, 2.2)));
        add(l, s, "bunny", "Hasenohren", "Bunny ears", head(() -> new Vox(-5, 7, -1, 5, 18, 2, 0.5).fill((x, y, z) -> {
            double e = ell(Math.abs(x) - 2.3 - (y - 8) * 0.06, y - 12, z, 1.5, 5.4, 1);
            return e < 1 ? z < 0 && e < 0.6 ? rgb(0xFFB8CF) : rgb(0xF7F3F0) : 0;
        })).anim((m, c, i) -> m.rotateX(0.06f * (float) Math.sin(c.t() * 2) + 0.25f * c.run())));
        add(l, s, "bear", "Bärenohren", "Bear ears", head(() -> new Vox(-7, 6, -1, 7, 13, 1.5, 0.5).fill((x, y, z) -> {
            double q = Math.hypot(Math.abs(x) - 4, y - 9);
            return q < 2.6 ? z < -0.4 && q < 1.5 ? rgb(0xE0B48A) : rgb(0x7B4E2E) : 0;
        })));
        add(l, s, "panda", "Pandaohren", "Panda ears", head(() -> new Vox(-7, 6, -1, 7, 13, 1.5, 0.5).fill((x, y, z) -> Math.hypot(Math.abs(x) - 4, y - 9) < 2.5 ? rgb(0x1C1C22) : 0)));
        add(l, s, "horns", "Teufelshörner", "Devil horns", head(() -> horns(0xC41E2E, 0x3A0A10)));
        add(l, s, "blackhorns", "Schwarze Hörner", "Black horns", head(() -> horns(0x26222C, 0x8C2BFF)));
        add(l, s, "ram", "Widderhörner", "Ram horns", head(() -> {
            Vox v = new Vox(-10, 0, -5, 10, 12, 7, 0.5);
            for (int i = 0; i < 26; i++) {
                double a = 2 + i * 0.22, r = 4.2 - i * 0.07, x = 4.6 + i * 0.13, y = 5.4 + Math.sin(a) * r, z = 1 - Math.cos(a) * r;
                v.ball(x, y, z, 1.7 - i * 0.045, rgb(i % 4 < 1 ? 0x8F7654 : 0xCDB68C));
            }
            return v.mirror();
        }));
        add(l, s, "antlers", "Geweih", "Antlers", head(() -> {
            Vox v = new Vox(-11, 7, -3, 11, 20, 3, 0.5);
            int c = rgb(0x8A6038);
            v.rod(2.5, 8, 0, 5, 12, 0.5, 0.9, 0.8, c).rod(5, 12, 0.5, 8, 18, 0, 0.8, 0.4, c).rod(5, 12, 0.5, 9.5, 13, 0, 0.7, 0.4, c).rod(6.4, 15, 0.2, 10, 16, 0, 0.6, 0.3, c).rod(4, 10.5, 0.2, 2.4, 13.5, -1, 0.6, 0.3, c);
            return v.mirror();
        }));
        add(l, s, "reindeer", "Rentier", "Reindeer", head(() -> {
            Vox v = new Vox(-9, 1, -7, 9, 16, 3, 0.5);
            int c = rgb(0xA8753F);
            v.rod(2.5, 8, 0, 5, 14, 0, 0.8, 0.5, c).rod(4, 11, 0, 7.5, 12.6, 0, 0.6, 0.4, c).rod(4.8, 13, 0, 3.2, 15, 0, 0.5, 0.4, c);
            return v.mirror().ball(0, 2.6, -5.2, 1.3, glow(0xFF3030));
        }));
        add(l, s, "unicorn", "Einhornhorn", "Unicorn horn", head(() -> new Vox(-2, 6, -8, 2, 17, -1, 0.5).fill((x, y, z) -> {
            double t = (y - 7) / 9, cz = -3.6 - t * 2.4;
            if (t < 0 || t > 1 || Math.hypot(x, z - cz) > 1.5 * (1 - t) + 0.25) return 0;
            int[] cs = {0xFF9FD8, 0xFFE08A, 0x9FE8FF, 0xC7A6FF};
            return glow(cs[Math.floorMod((int) Math.floor(y * 1.1 + x * 0.6), 4)]);
        })));
        add(l, s, "mohawk", "Irokese", "Mohawk", head(() -> new Vox(-1, 7, -6, 1, 15, 6, 0.5).fill((x, y, z) -> y < 12.5 - z * z * 0.07 + Math.abs(Math.floorMod((int) (z * 2), 4) - 1.5) * 0.5 ? grad((y - 7) / 6, 0x7A1CFF, 0xFF3DC8, 0xFFD24A) : 0)));
        add(l, s, "flamehair", "Flammenhaar", "Flame hair", head(() -> new Vox(-6, 4, -5, 6, 18, 7, 0.5).fill((x, y, z) -> {
            if (Math.max(Math.abs(x), Math.abs(z)) < 4.6 && y < 8.5 || z < -3 && y < 8) return 0;
            double h = 8 + 8 * noise(x * 0.7, 3, z * 0.7) - 0.14 * (x * x + z * z * 0.5) + 2;
            if (Math.max(Math.abs(x), Math.abs(z)) > 5.4 && y > 9 || y > h) return 0;
            double t = (y - 6) / (h - 5);
            return t < 0.35 ? glow(0xFFF0A0) : t < 0.6 ? glow(0xFFC23A) : t < 0.82 ? glow(0xFF7A1C) : glow(0xE0301A);
        })));
        add(l, s, "mushroom", "Fliegenpilz", "Mushroom", head(() -> {
            Vox v = new Vox(-8, 6, -8, 8, 15, 8, 0.5);
            return dome(v, 7, 7.5, 6.6, (x, y, z) -> y < 8 ? rgb(0xF2E3CF) : hash(Math.floor(x / 2.4), Math.floor(y / 2.4), Math.floor(z / 2.4)) > 0.74 ? rgb(0xFFFFFF) : rgb(0xD62B2B));
        }));
        add(l, s, "pumpkin", "Kürbis", "Pumpkin", head(() -> new Vox(-6, -1, -6, 6, 12, 6, 0.5).fill((x, y, z) -> {
            double q = Math.max(Math.abs(x), Math.abs(z));
            if (Math.hypot(x, z) < 1 && y > 9) return rgb(0x5C7A2A);
            if (y > 9.5 || y < -0.5 || q > 5.5 || q < 4.6 && y < 8.6 && y > 0) return 0;
            if (z < -4.6) {
                boolean eye = y > 4.5 && y < 7 && Math.abs(Math.abs(x) - 2.4) < (7 - y) * 0.7;
                boolean mouth = y > 1.2 && y < 3 + (Math.floorMod((int) (x + 8), 2) == 0 ? 0.6 : -0.4) && Math.abs(x) < 3.6;
                if (eye || mouth) return glow(0xFFD84A);
            }
            return Math.floorMod((int) Math.floor(x + z + 20), 3) == 0 ? rgb(0xC8641A) : rgb(0xE57F24);
        })));
        add(l, s, "slime", "Schleim", "Slime", head(() -> new Vox(-5, 8, -5, 5, 16, 5, 0.5).fill((x, y, z) -> {
            double q = Math.max(Math.abs(x), Math.abs(z));
            if (q < 2.5 && y > 10 && y < 14) return z < -1.8 && y > 12 && Math.abs(Math.abs(x) - 1.4) < 0.6 || z < -1.8 && Math.abs(x - 0.4) < 0.4 && y < 11.2 ? rgb(0x2C4A22) : rgb(0x66B24E);
            return q < 3.8 && y > 8.4 && y < 15.6 ? glass(0x7EDB63, 0.45) : 0;
        })).anim((m, c, i) -> {
            float k = 1f + 0.06f * (float) Math.sin(c.t() * 3 + c.run() * 3);
            m.translate(0f, 8f, 0f).scale(2f - k, k, 2f - k).translate(0f, -8f, 0f);
        }));
        add(l, s, "duck", "Ente", "Rubber duck", head(() -> new Vox(-4, 8, -6, 4, 17, 5, 0.5).ball(0, 10.4, 1, 3, 2.4, 3.6, rgb(0xFFD93B)).ball(0, 13.6, -1.6, 2.2, rgb(0xFFDF52)).ball(0, 11.6, 4, 1, 1, 1, rgb(0xF2C51F)).box(-1, 12.6, -5, 1, 13.4, -3.4, rgb(0xFF8A1F)).box(1, 13.8, -3.8, 1.6, 14.6, -3, rgb(0x1B1A20)).box(-1.6, 13.8, -3.8, -1, 14.6, -3, rgb(0x1B1A20))));
        add(l, s, "frog", "Froschmütze", "Frog hat", head(() -> {
            Vox v = new Vox(-6, 4, -6, 6, 14, 6, 0.5);
            dome(v, 6, 5.5, 4.4, (x, y, z) -> rgb(0x5DBB4A));
            return v.ball(3, 10.6, -2.6, 1.9, rgb(0x6BCB57)).ball(3, 10.8, -3.9, 1.2, rgb(0xFFFFFF)).ball(3, 10.8, -4.9, 0.7, rgb(0x1B1A20)).mirror().box(-2.4, 7, -6, 2.4, 7.6, -5, rgb(0x2F6E28));
        }));
        add(l, s, "shark", "Haimütze", "Shark hat", head(() -> {
            Vox v = new Vox(-6, 2, -7, 6, 16, 7, 0.5);
            dome(v, 6.5, 5.5, 4.4, (x, y, z) -> rgb(0x5E7F9E));
            v.fill((x, y, z) -> Math.abs(x) < 0.9 && y > 9 && y < 15 && z > -1.5 + (y - 10) * 0.6 && z < 3.6 + (y - 10) * 0.25 ? rgb(0x4C6A87) : 0);
            return v.fill((x, y, z) -> z < -4.6 && z > -5.6 && Math.abs(x) < 4.6 && y < 7.4 && y > 5.8 + Math.abs(Math.floorMod((int) (x * 2 + 20), 4) - 1.5) * 0.7 ? rgb(0xFFFFFF) : 0).box(3.4, 8, -4.6, 4.6, 9, -3, rgb(0x15181E)).box(-4.6, 8, -4.6, -3.4, 9, -3, rgb(0x15181E));
        }));
        add(l, s, "astronaut", "Raumhelm", "Space helmet", head(() -> new Vox(-8, -3, -8, 8, 13, 8, 0.5).fill((x, y, z) -> {
            double e = Math.sqrt(ell(x, y - 4.5, z, 7.2, 7.2, 7.2));
            if (y < -1.2) return y > -2.4 && Math.hypot(x, z) < 6 && Math.hypot(x, z) > 4.6 ? rgb(0xC9D0DA) : 0;
            if (e > 1 || e < 0.91) return 0;
            return z > 1 ? rgb(0xF2F4F8) : z > 0.4 ? rgb(0xFF8A2A) : x < -2 && y > 6 && x > -4 ? glass(0xFFFFFF, 0.6) : glass(0x7CC8FF, 0.22);
        })));
        add(l, s, "plumbob", "Plumbob", "Plumbob", head(() -> new Vox(-3, -4.5, -3, 3, 4.5, 3, 0.5).fill((x, y, z) -> {
            double a = Math.floor(angle(x, z) * 6) / 6;
            return Math.hypot(x, z) < 2.6 * (1 - Math.abs(y) / 4.5) ? glow(shade(rgb(0x3BE85A), 0.75 + 0.5 * a)) : 0;
        })).anim(above(15, 1.4)));
        add(l, s, "swordhead", "Schwert im Kopf", "Sword in the head", head(() -> new Vox(-3, 6, -1, 3, 20, 1, 0.5).box(-0.8, 8, -0.4, 0.8, 14, 0.4, rgb(0xC7D3DC)).box(-0.3, 8, -0.4, 0.3, 14, 0.4, rgb(0x8795A2)).box(-2.6, 14, -0.8, 2.6, 15, 0.8, rgb(0xE2B23A)).box(-0.6, 15, -0.6, 0.6, 18, 0.6, rgb(0x5B3A22)).box(-0.9, 18, -0.9, 0.9, 19.4, 0.9, rgb(0xE2B23A))).anim((m, c, i) -> m.rotateZ(-0.25f)));
        add(l, s, "arrowhead", "Pfeil im Kopf", "Arrow through head", head(() -> new Vox(-11, 4, -1.5, 11, 8, 1.5, 0.5).box(-9, 5.6, -0.4, 9, 6.4, 0.4, rgb(0x8A6038)).fill((x, y, z) -> x > 8 && Math.abs(y - 6) < (11 - x) * 0.6 && Math.abs(z) < 0.4 ? rgb(0xB9C4CF) : x < -7 && (Math.abs(y - 6) < 1.2 && Math.abs(z) < 0.3 || Math.abs(z) < 1.2 && Math.abs(y - 6) < 0.3) ? rgb(0xF4F2EE) : 0)));
        add(l, s, "campfire", "Lagerfeuer", "Campfire", head(() -> new Vox(-5, 8, -5, 5, 11, 5, 0.5).rod(-4, 9, -3, 4, 9, 3, 0.9, 0.9, rgb(0x6B4526)).rod(-4, 9.2, 3, 4, 9.2, -3, 0.9, 0.9, rgb(0x7C5230))),
            head(() -> sprite(0.9, FLAME, glow(0xFF5A14), glow(0xFFB52E), glow(0xFFF3B0))).copies(2).anim((m, c, i) -> m.translate(0f, 12.4f, 0f).rotateY(0.78f + i * 1.57f).scale(1f, 1f + 0.15f * (float) Math.sin(c.t() * 8), 1f)));
        add(l, s, "cactus", "Kaktus", "Cactus", head(() -> new Vox(-5, 8, -3, 5, 19, 3, 0.5).cyl(0, 0, 8, 17.5, 2.1, 1.9, rgb(0x3F9A45)).rod(-2, 11.5, 0, -4, 11.5, 0, 0.9, 0.9, rgb(0x378A3E)).rod(-4, 11.5, 0, -4, 14.5, 0, 0.9, 0.8, rgb(0x378A3E)).rod(2, 13, 0, 4, 13, 0, 0.8, 0.8, rgb(0x378A3E)).rod(4, 13, 0, 4, 15.5, 0, 0.8, 0.7, rgb(0x378A3E)).ball(0, 17.8, 0, 1.2, rgb(0xFF6FAE)).tint((x, y, z) -> hash(Math.floor(x * 2), Math.floor(y * 2), Math.floor(z * 2)) > 0.93 && y < 17 ? rgb(0xD6EFC0) : 0)));
        add(l, s, "tnt", "TNT", "TNT", head(() -> new Vox(-3, 8, -3, 3, 16, 3, 0.5).fill((x, y, z) -> y < 14 ? y > 10 && y < 12 ? rgb(0xF2EEE8) : y > 10 - 2 && Math.floorMod((int) Math.floor(x + z + 12), 2) == 0 ? rgb(0xC9302C) : rgb(0xDB4437) : Math.hypot(x, z) < 0.5 ? y > 15 ? glow(0xFFE27A) : rgb(0x33333B) : 0)));
        add(l, s, "ninja", "Stirnband", "Headband", head(() -> new Vox(-6, 4, -6, 6, 8, 8, 0.5).fill((x, y, z) -> {
            double q = Math.max(Math.abs(x), Math.abs(z));
            return y > 5.4 && y < 7.2 && q > 4.6 && q < 5.2 ? z < -4.6 && Math.abs(x) < 2.4 ? rgb(0xB9C4CF) : rgb(0xB3202F) : 0;
        })), new Part(At.HEAD, () -> new Vox(0, -1, 0, 9, 1, 0.5, 0.5).fill((x, y, z) -> Math.abs(y) < 1 - x * 0.04 ? rgb(0xB3202F) : 0)).copies(2).anim((m, c, i) -> m.translate(i == 0 ? 0.6f : -0.6f, 6f, 5f).rotateY(-1.57f).rotateZ(-0.75f + 0.5f * c.run() + (i == 0 ? 0.14f : -0.1f) + 0.15f * (float) Math.sin(c.t() * 3 + i * 1.4f))));
    }

    static Vox ears(int fur, int in, double h, double w) {
        return new Vox(-6, 7, -1, 6, 15, 1.5, 0.5).fill((x, y, z) -> {
            double t = (y - 7.5) / h, d = Math.abs(Math.abs(x) - 3.1 - t * 0.6);
            if (t < 0 || t > 1 || d > w * (1 - t) + 0.2) return 0;
            return z < -0.4 && d < (w - 0.9) * (1 - t) ? t > 0.78 ? rgb(fur) : rgb(in) : z < -0.4 && t < 0.7 && d < (w - 0.9) * (1 - t) + 0.1 ? rgb(in) : rgb(fur);
        });
    }

    static Vox horns(int a, int b) {
        Vox v = new Vox(-8, 6, -4, 8, 16, 4, 0.5);
        for (int i = 0; i < 18; i++) {
            double t = i / 17.0;
            v.ball(2.8 + 3 * Math.sin(t * 2.2), 8 + t * 6.6, -1.4 + t * 1.2, 1.5 * (1 - t) + 0.35, i % 4 == 3 || t > 0.8 ? rgb(b) : rgb(a));
        }
        return v.mirror();
    }

    // ------------------------------------------------------------------ face

    static Vox face() {
        return new Vox(-6, -2, -7, 6, 9, 6, 0.5);
    }

    static Vox temples(Vox v, int c) {
        return v.fill((x, y, z) -> Math.abs(x) > 4.6 && Math.abs(x) < 5.1 && y > 4 && y < 4.6 && z < 1 && z > -5.2 ? c : 0);
    }

    static boolean front(double z) {
        return z < -4.6 && z > -5.2;
    }

    static void faces(List<Wear> l) {
        Slot s = Slot.FACE;
        add(l, s, "sunglasses", "Sonnenbrille", "Sunglasses", head(() -> temples(face(), rgb(0x15151A)).fill((x, y, z) -> {
            if (!front(z) || Math.abs(x) > 4.6) return 0;
            if (y > 4.4 && y < 5) return rgb(0x15151A);
            return y > 2.4 && y < 5 && Math.abs(x) > 0.6 && Math.abs(x) < 4.4 - (4.4 - y) * 0.4 ? x - y * 0.6 > 0 && x - y * 0.6 < 0.7 ? rgb(0x5A5F6E) : rgb(0x1D1E26) : 0;
        })));
        add(l, s, "dealwithit", "Deal with it", "Deal with it", head(() -> temples(face(), rgb(0x08080A)).fill((x, y, z) -> {
            if (!front(z)) return 0;
            int i = (int) Math.floor(x), j = (int) Math.floor(y);
            if (j == 4) return rgb(0x08080A);
            boolean lens = (j == 3 && (i >= -4 && i <= -1 || i >= 1 && i <= 4)) || (j == 2 && (i >= -3 && i <= -2 || i >= 2 && i <= 3));
            return lens && Math.abs(x) < 5 ? (j == 3 && (i == -4 || i == 1) || j == 2 && (i == -3 || i == 2)) ? rgb(0xFFFFFF) : rgb(0x08080A) : 0;
        })));
        add(l, s, "hearts", "Herzbrille", "Heart glasses", head(() -> temples(face(), rgb(0xD61F5C)).fill((x, y, z) -> {
            if (!front(z)) return 0;
            double k = heart(Math.abs(x) - 2.5, y - 3.8, 2.5);
            return k < 0 ? k > -0.12 ? rgb(0xD61F5C) : glass(0xFF5A94, 0.75) : y > 4 && y < 4.6 && Math.abs(x) < 1 ? rgb(0xD61F5C) : 0;
        })));
        add(l, s, "stars", "Sternbrille", "Star glasses", head(() -> temples(face(), rgb(0xF2B632)).fill((x, y, z) -> {
            if (!front(z)) return 0;
            double k = star(Math.abs(x) - 2.6, y - 3.8, 2.8, 5, 0.45);
            return k < 1 ? k > 0.72 ? rgb(0xF2B632) : rgb(0x2A2118) : y > 4 && y < 4.6 && Math.abs(x) < 1.2 ? rgb(0xF2B632) : 0;
        })));
        add(l, s, "round", "Runde Brille", "Round glasses", head(() -> temples(face(), rgb(0x2B2520)).fill((x, y, z) -> {
            if (!front(z)) return 0;
            double q = Math.hypot(Math.abs(x) - 2.3, y - 3.7);
            return q < 2 ? q > 1.4 ? rgb(0x2B2520) : glass(0xDDF3FF, 0.25) : y > 3.8 && y < 4.4 && Math.abs(x) < 0.6 ? rgb(0x2B2520) : 0;
        })));
        add(l, s, "threed", "3D-Brille", "3D glasses", head(() -> temples(face(), rgb(0xF4F2EE)).fill((x, y, z) -> !front(z) || Math.abs(x) > 4.6 || y < 2.4 || y > 5.2 ? 0 :
            y > 2.9 && y < 4.7 && Math.abs(x) > 0.6 && Math.abs(x) < 4 ? x < 0 ? glass(0xFF2A3A, 0.85) : glass(0x2A8CFF, 0.85) : rgb(0xF4F2EE))));
        add(l, s, "visor", "Cyber-Visier", "Cyber visor", head(() -> face().fill((x, y, z) -> {
            double q = Math.max(Math.abs(x), -z);
            if (z > 1 || q < 4.6 || q > 5.4 || y < 2.6 || y > 5.2) return 0;
            return y > 3.1 && y < 4.7 && z < -1 ? glow(y > 4 ? 0x35F2FF : 0x1CA8E8) : rgb(0x1B1D24);
        })).anim((m, c, i) -> { }));
        add(l, s, "rainbowvisor", "Regenbogen-Visier", "Rainbow visor", head(() -> face().fill((x, y, z) -> {
            double q = Math.max(Math.abs(x), -z);
            if (z > 1 || q < 4.6 || q > 5.4 || y < 2.6 || y > 5.2) return 0;
            return y > 3.1 && y < 4.7 && z < -1 ? glow(hsv(Math.floor(x) / 10 + 0.5, 0.8, 1)) : rgb(0x15151A);
        })).hue(0.25f));
        add(l, s, "monocle", "Monokel", "Monocle", head(() -> face().fill((x, y, z) -> {
            if (!front(z)) return 0;
            double q = Math.hypot(x - 2.2, y - 3.7);
            return q < 2 ? q > 1.4 ? rgb(0xE5B94E) : glass(0xE6F6FF, 0.3) : Math.abs(x - 4) < 0.3 && y < 3 && y > -1 ? rgb(0xC99A35) : 0;
        })));
        add(l, s, "eyepatch", "Augenklappe", "Eye patch", head(() -> face().fill((x, y, z) -> {
            double q = Math.max(Math.abs(x), Math.abs(z));
            if (front(z) && Math.abs(x + 2.2) < 1.6 && y > 2.4 && y < 4.8) return rgb(0x15151A);
            return q > 4.6 && q < 5.1 && Math.abs(y - 5 - x * 0.18 * (z < 0 ? 1 : 0)) < 0.4 ? rgb(0x15151A) : 0;
        })));
        add(l, s, "lasereyes", "Laseraugen", "Laser eyes", head(() -> new Vox(1, 3, -16, 3, 5, -4, 0.5).fill((x, y, z) -> {
            double q = Math.hypot(x - 2, y - 3.9);
            return z > -5.2 ? q < 0.9 ? glow(0xFFD0D0) : 0 : q < 0.5 ? glow(0xFF2020) : q < 0.8 ? glass(0xFF2020, 0.4) : 0;
        })).both().fade((c, i) -> 0.8f + 0.2f * (float) Math.sin(c.t() * 14)));
        add(l, s, "gloweyes", "Leuchtaugen", "Glowing eyes", head(() -> new Vox(0.5, 2.5, -5.5, 3.5, 5, -4.5, 0.5).fill((x, y, z) -> z < -5 ? 0 : y > 3 && y < 4.5 && x > 1 && x < 3 ? glow(0xFFFFFF) : glass(0x5AD8FF, 0.35))).both());
        add(l, s, "kitsune", "Kitsune-Maske", "Kitsune mask", head(() -> face().fill((x, y, z) -> {
            double ax = Math.abs(x);
            if (y > 6 && ax > 2 && ax < 5 && Math.abs(ax - 3.4) < (8.8 - y) * 0.6 && z < -4.4 && z > -5.6) return Math.abs(ax - 3.4) < (8 - y) * 0.4 && z < -5 ? rgb(0xD62839) : rgb(0xFAF7F2);
            double dep = 5.2 + 1.4 * smooth(3, 0.4, Math.hypot(x, y - 1.8));
            if (z > -4.6 || z < -dep || ax > 4.6 - (y < 2 ? (2 - y) * 0.8 : 0) || y < -0.6 || y > 7) return 0;
            if (Math.abs(y - 3.8 - ax * 0.25 + 0.5) < 0.4 && ax > 1.2 && ax < 3.6) return rgb(0x15151A);
            if (ax < 0.6 && y > 1.4 && y < 2.2) return rgb(0x15151A);
            if (ax < 0.5 && y > 5.2 || Math.abs(y - 1.4 - ax * 0.2) < 0.3 && ax > 2.4 || Math.hypot(ax - 2.4, y - 5.6) < 0.6) return rgb(0xD62839);
            return rgb(0xFAF7F2);
        })));
        add(l, s, "oni", "Oni-Maske", "Oni mask", head(() -> {
            Vox v = face().fill((x, y, z) -> {
                double ax = Math.abs(x);
                if (z > -4.6 || z < (y < 3.6 && ax < 3.4 ? -6 : -5.4) || ax > 4.8 || y < -1 || y > 7) return 0;
                if (Math.abs(y - 4 + ax * 0.0) < 0.6 && ax > 1.2 && ax < 3.4) return glow(0xFFE04A);
                if (y > 4.8 && y < 5.5 && Math.abs(y - 5.8 + ax * 0.2) < 0.7) return rgb(0x1B0E10);
                if (y < 1.9 && y > 0.4 && ax < 3) return Math.floorMod((int) Math.floor(x + 8), 2) == 0 ? rgb(0xFFF6E0) : rgb(0x1B0E10);
                return rgb(noise(x, y, 3) > 0.6 ? 0xA81822 : 0xC4202C);
            });
            return v.rod(2, 6.5, -5, 3, 9, -6, 0.9, 0.3, rgb(0xF0E6CE)).rod(-2, 6.5, -5, -3, 9, -6, 0.9, 0.3, rgb(0xF0E6CE)).rod(2.3, 1.6, -6, 2.5, 3.4, -6.4, 0.6, 0.2, rgb(0xFFF6E0)).rod(-2.3, 1.6, -6, -2.5, 3.4, -6.4, 0.6, 0.2, rgb(0xFFF6E0));
        }));
        add(l, s, "skull", "Totenkopfmaske", "Skull mask", head(() -> face().fill((x, y, z) -> {
            double ax = Math.abs(x);
            if (z > -4.6 || z < -5.4 || ax > (y < 2 ? 3.4 : 4.8) || y < -0.6 || y > 7.6) return 0;
            if (Math.hypot(ax - 2.2, y - 4) < 1.35) return rgb(0x0E0C10);
            if (ax < 0.8 - (y - 2) * 0.4 && y > 2 && y < 3.4) return rgb(0x0E0C10);
            if (y < 1.4 && Math.floorMod((int) Math.floor(x * 2 + 20), 2) == 0) return rgb(0x8F8776);
            return rgb(0xEDE6D4);
        })));
        add(l, s, "medic", "Mundschutz", "Face mask", head(() -> face().fill((x, y, z) -> {
            double q = Math.max(Math.abs(x), -z);
            if (z < 1 && q > 4.6 && q < 5.2 && y > 2.2 && y < 2.6 && Math.abs(x) > 4.6) return rgb(0xE8EEF4);
            return z < -4.6 && z > -5.4 && Math.abs(x) < 4.4 && y > -0.2 && y < 2.8 ? Math.floorMod((int) (y * 2), 2) == 0 ? rgb(0x9CCBEA) : rgb(0xB5DAF2) : 0;
        })));
        add(l, s, "bandit", "Bandana", "Bandana", head(() -> face().fill((x, y, z) -> {
            double q = Math.max(Math.abs(x), Math.abs(z));
            return q > 4.6 && q < 5.3 && y < 2.9 && y > (z < -4.6 ? -1.6 + Math.abs(x) * 0.5 : 1) ? hash(Math.floor(x / 1.5), Math.floor(y / 1.5), Math.floor(z / 1.5)) > 0.8 ? rgb(0xF4F2EE) : rgb(0xB3202F) : 0;
        })));
        add(l, s, "gasmask", "Gasmaske", "Gas mask", head(() -> face().fill((x, y, z) -> {
            double ax = Math.abs(x);
            if (Math.hypot(ax - 2.4, y - 4) < 1.7 && z < -4.6 && z > -5.8) return Math.hypot(ax - 2.4, y - 4) < 1.1 && z < -5 ? glow(0x8CFF4A) : rgb(0x1B1D22);
            return z < -4.6 && z > -5.3 && ax < 4.6 && y > -0.8 && y < 6.4 ? rgb(0x3A3E36) : Math.abs(z) < 5.3 && ax > 4.6 && ax < 5.2 && Math.abs(y - 4) < 0.6 ? rgb(0x1B1D22) : 0;
        }).fill((x, y, z) -> Math.hypot(Math.abs(x) - 2.2, y - 0.4) < 1.4 && z < -5 && z > -7 ? z < -6.4 ? rgb(0x6B7280) : rgb(0x2B2E34) : 0)));
        add(l, s, "clown", "Clownsnase", "Clown nose", head(() -> face().ball(0, 2.8, -5.2, 1.5, rgb(0xE5202F)).ball(-0.5, 3.4, -6.2, 0.5, rgb(0xFFB0B8))));
        add(l, s, "moustache", "Schnurrbart", "Moustache", head(() -> face().fill((x, y, z) -> {
            double ax = Math.abs(x), c = 1.7 + Math.max(0, ax - 2.2) * 0.8 - (ax < 2.2 ? ax * 0.1 : 0);
            return front(z) && ax < 4 && Math.abs(y - c) < 0.85 - Math.max(0, ax - 1.5) * 0.18 ? rgb(0x3A2416) : 0;
        })));
        add(l, s, "beard", "Wikingerbart", "Viking beard", head(() -> new Vox(-6, -6, -7, 6, 5, 1, 0.5).fill((x, y, z) -> {
            double q = Math.max(Math.abs(x), -z), low = -4.5 + Math.abs(x) * 0.9;
            if (z > -1 || q < 4.6 || q > 5.6 || y > 2.6 || y < low || y > 0.8 && y < 1.6 && Math.abs(x) < 1.4 && z < -4.6) return 0;
            return Math.abs(x) < 1 && y < -2 && Math.floorMod((int) Math.floor(y), 2) == 0 ? rgb(0xE5B94E) : noise(x * 1.4, y * 0.6, z) > 0.55 ? rgb(0xA3561F) : rgb(0x8A4517);
        })));
        add(l, s, "santabeard", "Weihnachtsbart", "Santa beard", head(() -> new Vox(-6, -6, -7, 6, 5, 1, 0.5).fill((x, y, z) -> {
            double q = Math.max(Math.abs(x), -z), low = -5 + Math.abs(x) * 0.8;
            if (z > -1 || q < 4.6 || q > 6 || y > 2.8 || y < low || y > 0.8 && y < 1.5 && Math.abs(x) < 1.2 && z < -4.6) return 0;
            return noise(x, y, z) > 0.55 ? rgb(0xFFFFFF) : rgb(0xE9EDF2);
        })));
        add(l, s, "blush", "Wangenröte", "Blush", head(() -> new Vox(2, 1, -5, 5, 3.5, -4.5, 0.5).fill((x, y, z) -> ell(x - 3.2, y - 2.4, 0, 1.1, 0.8, 1) < 1 ? glass(0xFF6F9C, 0.7) : 0)).both());
        add(l, s, "vr", "VR-Brille", "VR headset", head(() -> face().fill((x, y, z) -> {
            double q = Math.max(Math.abs(x), Math.abs(z));
            if (z < -4.6 && z > -7 && Math.abs(x) < 4.4 && y > 2 && y < 5.6) return z < -6.4 && Math.abs(y - 3.8) < 0.3 ? glow(0x7DF3FF) : rgb(0xF2F4F8);
            return q > 4.6 && q < 5.2 && y > 3.4 && y < 4.6 ? rgb(0x2B2E36) : 0;
        })));
        add(l, s, "bubblegum", "Kaugummiblase", "Bubble gum", head(() -> new Vox(-2, -2, -2, 2, 2, 2, 0.5).ball(0, 0, 0, 1.9, glass(0xFF8AC4, 0.8)).ball(-0.8, 0.8, -1.2, 0.5, glow(0xFFFFFF))).anim((m, c, i) -> {
            float k = 0.25f + 0.95f * (float) Math.pow((c.t() * 0.35f) % 1f, 0.6);
            m.translate(0f, 1.5f, -4.6f - 1.8f * k).scale(k, k, k);
        }));
    }

    static void all(List<Wear> l) {
        halos(l);
        hats(l);
        faces(l);
    }
}
