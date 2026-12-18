package de.onyx.cosmetics.wear;

import static de.onyx.cosmetics.wear.Art.*;

import de.onyx.cosmetics.wear.Wear.At;
import de.onyx.cosmetics.wear.Wear.Part;
import de.onyx.cosmetics.wear.Wear.Slot;
import java.util.ArrayList;
import java.util.List;

/** Capes: 20 x 32 little cubes of cloth in 16 strips that swing one after the other. */
final class Capes {
    private Capes() {}

    /** Colour of the cloth as seen from behind: x -5 (left) to 5, y 0 (hem) to 16; 0 = a hole. */
    interface Cloth {
        int at(double x, double y);
    }

    private static void add(List<Wear> l, String id, String de, String en, Cloth f) {
        add(l, id, de, en, 0f, f);
    }

    /** hue = how fast shining colours run through the rainbow. */
    private static void add(List<Wear> l, String id, String de, String en, float hue, Cloth f) {
        l.add(new Wear(Slot.CAPE, id, de, en, () -> {
            List<Part> ps = new ArrayList<>();
            for (int r = 0; r < 16; r++) {
                int row = r;
                Part p = new Part(At.BODY, () -> new Vox(-5, -1, 0, 5, 0, 0.5, 0.5).fill((x, y, z) -> f.at(-x, 16 - row + y))).hue(hue);
                ps.add(p.anim((m, c, i) -> {
                    float run = c.run(), lift = Math.min(1.15f, 0.09f + 0.62f * run + 0.5f * c.air());
                    m.translate(0f, -0.1f, 2.4f).rotateX(-lift);
                    for (int k = 0; k <= row; k++) {
                        m.rotateX((0.012f + 0.045f * run) * (float) Math.sin(c.t() * 3.5 - k * 0.5) - (k > 0 ? 0.004f : 0f));
                        if (k < row) m.translate(0f, -1f, 0f);
                    }
                }));
            }
            return ps;
        }));
    }

    // ------------------------------------------------------------------ brushes

    /** A little picture around (cx, cy); one letter per cell of size u; 0 outside. */
    private static int pic(double x, double y, double cx, double cy, double u, String art, int... pal) {
        String[] rows = art.split("/");
        int w = 0;
        for (String r : rows) w = Math.max(w, r.length());
        int i = (int) Math.floor((x - cx) / u + w / 2.0), j = (int) Math.floor((cy - y) / u + rows.length / 2.0);
        if (j < 0 || j >= rows.length || i < 0 || i >= rows[j].length() || rows[j].charAt(i) == '.') return 0;
        return pal[rows[j].charAt(i) - 'a'];
    }

    private static int or(int a, int b) {
        return a != 0 ? a : b;
    }

    private static boolean edge(double x, double y, double w) {
        return Math.abs(x) > 5 - w || y < w || y > 16 - w;
    }

    /** Soft folds of the cloth. */
    private static int fold(int c, double x, double y) {
        return shade(c, 1 + 0.07 * Math.sin(x * 1.9 + y * 0.05) - 0.06 * hash(x * 2, y * 2, 3));
    }

    /** A torn hem. */
    private static boolean torn(double x, double y, double deep) {
        return y < deep * noise(x * 1.1 + 40, 0.5, 7) + (hash(x * 2, 1, 9) > 0.6 ? 0.8 : 0);
    }

    private static final String CROWN = "a..a..a/a.aaa.a/aaaaaaa/ababcba/aaaaaaa", BONES = "..bbbbb../.bbbbbbb./.baabaab./.baabaab./.bbbabbb./..bbbbb../b..bab..b/.bb...bb./...bbb.../.bb...bb./b.......b",
        MOON = "..aaa/.aa../aa.../aa.../aa.../.aa../..aaa", CATFACE = "a.....a/aa...aa/aaaaaaa/abaaaba/aaacaaa/.aaaaa.", WINGPIC = "aa.....aa/aaa...aaa/.aaa.aaa./.aaa.aaa./..aa.aa../...a.a...",
        SWORD = "......aa/.....aaa/....aaa./b..aaa../bbaaa.../.bba..../cbbb..../c..bb...", LEAF = "...a./..aa./.aaa./aaba./aba../.b...", TREE = "...c.../...a.../..aba../.aaaaa./..aaa../.abaaa./aaaaaba/...d...", PAW = ".a.a.a./.a.a.a./......./..aaa../.aaaaa./..a.a..";

    private static int stars(double x, double y, int bg, double many) {
        double h = hash(x * 2, y * 2, 11);
        return h > 1 - many ? glow(h > 1 - many * 0.4 ? 0xFFFFFF : 0xBFC7FF) : bg;
    }

    private static int ore(double x, double y, int a, int b) {
        int stone = shade(rgb(0x7F7F86), 0.85 + 0.25 * hash(Math.floor(x * 2), Math.floor(y * 2), 4));
        double q = noise(x * 1.05 + 3, y * 1.05, 8);
        return q > 0.74 ? glow(b) : q > 0.66 ? rgb(a) : stone;
    }

    // ------------------------------------------------------------------ the capes

    static void all(List<Wear> l) {
        add(l, "obi", "OBI-Umhang", "OBI cape", 0f, (x, y) -> {
            double q = Math.max(Math.abs(x), Math.abs(y - 9) * 0.86), q2 = Math.max(q, (Math.abs(x) + Math.abs(y - 9)) * 0.7);
            if (q2 < 3.4 && q2 > 1.7) return glow(x + y - 9 > 0 ? 0xC9A6FF : 0x8B5CF6);
            return edge(x, y, 0.5) ? glow(0x8B5CF6) : fold(grad(y / 16, 0x0F0B1A, 0x1B1430), x, y);
        });
        add(l, "rgb", "RGB-Rahmen", "RGB frame", 0.16f, (x, y) -> edge(x, y, 0.5) ? glow(hsv(y / 16 * 0.7 + x * 0.02, 0.85, 1)) : edge(x, y, 1) ? rgb(0x23202C) : fold(rgb(0x100E16), x, y));
        add(l, "royal", "Königsmantel", "Royal mantle", (x, y) -> {
            if (y > 13.5) return hash(Math.floor(x), Math.floor(y), 2) > 0.8 ? rgb(0x1B1A20) : rgb(0xF6F2EA);
            if (edge(x, y, 0.75)) return rgb(0xE5B94E);
            return or(pic(x, y, 0, 8, 1, CROWN, rgb(0xF2C544), glow(0xE5484D), glow(0x3B82F6)), fold(rgb(0xA01428), x, y));
        });
        add(l, "kingblue", "Saphirkönig", "Sapphire king", (x, y) -> y > 14 ? rgb(0xF6F2EA) : edge(x, y, 0.75) ? rgb(0xD7DEE6) : (int) (Math.floor(x + 20) + Math.floor(y)) % 4 == 0 && Math.floorMod((int) Math.floor(y), 2) == 0 ? rgb(0xC9D4F2) : fold(rgb(0x1E3A9E), x, y));
        add(l, "night", "Sternennacht", "Starry night", (x, y) -> or(pic(x, y, 1.6, 11.6, 0.75, MOON, glow(0xFFF0B8)), stars(x, y, grad(y / 16, 0x31265E, 0x141433, 0x0A0A1E), 0.05)));
        add(l, "galaxy", "Galaxie", "Galaxy", (x, y) -> {
            double q = noise(x * 0.5 + y * 0.35, y * 0.45 - x * 0.2, 1), p = noise(x * 0.9, y * 0.9, 5);
            int c = grad(q, 0x0B0A1F, 0x2A1458, 0x7A2BD6, 0xE04BD0, 0xFFC9F2);
            return stars(x, y, p > 0.6 ? glow(c) : c, 0.05);
        });
        add(l, "saturn", "Saturn", "Saturn", (x, y) -> {
            double q = Math.hypot(x, y - 9), v = (y - 9) + x * 0.35, u = x - (y - 9) * 0.35, ring = Math.hypot(u / 4.6, v / 1.1);
            if (ring > 0.78 && ring < 1.06 && (q > 2.4 || v < 0)) return glow(0xE9D3A0);
            return q < 2.4 ? Math.floorMod((int) Math.floor(v * 1.4), 2) == 0 ? rgb(0xE5B973) : rgb(0xC99A55) : stars(x, y, grad(y / 16, 0x170E33, 0x080816), 0.05);
        });
        add(l, "eclipse", "Sonnenfinsternis", "Eclipse", (x, y) -> {
            double q = Math.hypot(x, y - 9), a = Math.atan2(y - 9, x), r = 3.6 + 0.9 * Math.sin(a * 5) * Math.sin(a * 3 + 1);
            return q < 2.4 ? rgb(0x050507) : q < 2.9 ? glow(0xFFF6D6) : q < r ? glow(0xFFB02E) : q < r + 1 ? glow(0xA8401A) : fold(rgb(0x120C10), x, y);
        });
        add(l, "aurora", "Nordlicht", "Aurora", (x, y) -> {
            double c = 10.5 + 1.6 * Math.sin(x * 0.8) + 0.8 * Math.sin(x * 2.1), d = c - y;
            if (y < 2 + 1.2 * Math.abs(Math.sin(x * 1.1))) return rgb(0x0B1420);
            return d > -1 && d < 5.5 ? glow(mix(0x3DFFB0, 0x7A4BFF, d < 0 ? 0 : d / 5.5)) : stars(x, y, rgb(0x0C1230), 0.04);
        });
        add(l, "sunset", "Sonnenuntergang", "Sunset", (x, y) -> {
            if (y < 3.4 + 2.4 * noise(x * 0.5 + 9, 1, 1)) return rgb(0x1A1026);
            return Math.hypot(x, y - 7) < 2.7 ? glow(0xFFE08A) : grad((y - 4) / 12, 0xFF9A4A, 0xF2557A, 0x7A2B8C, 0x2B1055);
        });
        add(l, "vapor", "Vaporwave", "Vaporwave", (x, y) -> {
            double q = Math.hypot(x, y - 9);
            if (y < 5) return Math.abs(x / (0.5 + (5 - y) * 0.3) % 1.4) < 0.3 || Math.abs(y - 4.75) < 0.3 || Math.abs(y - 3.25) < 0.3 || Math.abs(y - 0.75) < 0.3 ? glow(0x35F2FF) : rgb(0x1A0B3A);
            return q < 3.6 && (y > 9 || Math.floorMod((int) Math.floor(y * 2), 3) != 0) ? glow(grad((y - 5.4) / 7, 0xFF3D9A, 0xFFD84A) & 0xFFFFFF) : grad((y - 5) / 11, 0x8A2BD6, 0x2A0E5A);
        });
        add(l, "rainbow", "Regenbogen", "Rainbow", (x, y) -> fold(hsv(0.83 * (1 - y / 16), 0.75, 0.98), x, y));
        add(l, "rainbowflow", "Fließender Regenbogen", "Flowing rainbow", 0.2f, (x, y) -> glow(hsv((x + y) / 18, 0.7, 1)));
        add(l, "lava", "Lava", "Lava", (x, y) -> {
            double q = Math.abs(noise(x * 0.7, y * 0.7, 2) - 0.5) + Math.abs(noise(x * 1.3 + 20, y * 1.3, 4) - 0.5) * 0.4;
            return q < 0.06 ? glow(0xFFF0A0) : q < 0.12 ? glow(0xFF9A1C) : q < 0.18 ? glow(0xE0400E) : shade(rgb(0x2A1714), 0.8 + 0.4 * hash(x * 2, y * 2, 1));
        });
        add(l, "flames", "Flammen", "Flames", (x, y) -> {
            double h = 6.5 + 2.5 * Math.sin(x * 1.7) + 1.8 * Math.sin(x * 3.9 + 2) - y;
            return h > 5 ? glow(0xFFF3B0) : h > 2.6 ? glow(0xFFB02E) : h > 0 ? glow(0xE8400F) : fold(rgb(0x17131A), x, y);
        });
        add(l, "soulflames", "Seelenflammen", "Soul flames", (x, y) -> {
            double h = 6.5 + 2.5 * Math.sin(x * 1.7 + 1) + 1.8 * Math.sin(x * 3.9) - y;
            return h > 5 ? glow(0xE6FFFF) : h > 2.6 ? glow(0x4FE3F5) : h > 0 ? glow(0x1577A8) : fold(rgb(0x101820), x, y);
        });
        add(l, "ocean", "Ozean", "Ocean", (x, y) -> {
            for (int k = 0; k < 5; k++) {
                double top = 2.6 + k * 2.4 + 0.7 * Math.sin(x * 1.3 + k * 1.7);
                if (y < top) return top - y < 0.5 ? rgb(0xE8FBFF) : rgb(new int[]{0x0B2A5A, 0x10407E, 0x1659A0, 0x1F78C4, 0x3A9CE0}[k]);
            }
            return grad((y - 12) / 4, 0xBFE6FF, 0x7FC6F5);
        });
        add(l, "greatwave", "Große Welle", "Great wave", (x, y) -> {
            double q = Math.hypot(x + 1.4, y - 7.5);
            if (Math.hypot(x - 2.4, y - 12) < 1.8) return rgb(0xE5484D);
            boolean wave = y < 5 + x * -0.5 + Math.sin(x * 2) * 0.3 && x < 2 || q < 4.4 && q > 2.2 && (y > 7 || x < -1);
            if (wave) return q > 3.8 && q < 4.6 && y > 7 || Math.floorMod((int) Math.floor((x + y) * 1.2), 4) == 0 ? rgb(0xF4F8FF) : rgb(0x1F4E8C);
            return y < 3 + Math.sin(x) * 0.4 ? rgb(0x173A6B) : rgb(0xEADFC6);
        });
        add(l, "ice", "Frost", "Frost", (x, y) -> or(pic(x, y, 0, 9, 1, Heads.FLAKE, glow(0xF4FCFF), glow(0xFFFFFF)), edge(x, y, 0.5) ? rgb(0xE8F7FF) : fold(grad(y / 16, 0xA9E2FF, 0x4B9CE0, 0x1F4E9C), x, y)));
        add(l, "lightning", "Gewitter", "Thunder", (x, y) -> or(pic(x, y, 0, 8.4, 1.3, Heads.BOLT, glow(0xFFE84A)), grad(noise(x * 0.5, y * 0.5, 3), 0x12131C, 0x2A2E44, 0x454C66)));
        add(l, "hearts", "Herzen", "Hearts", (x, y) -> or(or(pic(x, y, -2.2, 12, 0.5, Heads.HEART, rgb(0xFF3D6E), rgb(0xFFC2D4)), pic(x, y, 1.8, 9, 0.75, Heads.HEART, rgb(0xFF3D6E), rgb(0xFFC2D4))), or(pic(x, y, -1.9, 5.4, 0.75, Heads.HEART, rgb(0xFF3D6E), rgb(0xFFC2D4)), or(pic(x, y, 2.4, 2.8, 0.5, Heads.HEART, rgb(0xFF3D6E), rgb(0xFFC2D4)), fold(grad(y / 16, 0xFFB3CF, 0xFFE0EC), x, y)))));
        add(l, "bigheart", "Leuchtherz", "Glowing heart", (x, y) -> heart(x, y - 9, 3.8) < 0 ? glow(0xFF2E63) : heart(x, y - 9, 4.6) < 0 ? glow(0x8A1238) : fold(rgb(0x1A0E16), x, y));
        add(l, "skull", "Totenkopf", "Skull", (x, y) -> or(pic(x, y, 0, 9, 1, Heads.SKULL, rgb(0xE8E4DC), rgb(0x0E0C12)), edge(x, y, 0.5) ? rgb(0x8A1220) : fold(rgb(0x15131A), x, y)));
        add(l, "pirate", "Piratenflagge", "Pirate flag", (x, y) -> torn(x, y, 3.2) ? 0 : or(pic(x, y, 0, 9.4, 0.75, BONES, rgb(0x16141B), rgb(0xECE8E0)), fold(rgb(0x16141B), x, y)));
        add(l, "vampire", "Vampir", "Vampire", (x, y) -> y < 1.8 * Math.abs(Math.sin(x * 1.25)) ? 0 : Math.abs(x) > 4 - y * 0.12 ? fold(rgb(0xA3121F), x, y) : fold(rgb(0x120F16), x, y));
        add(l, "ghost", "Geisterstoff", "Ghost cloth", (x, y) -> torn(x, y, 4) ? 0 : glass(mix(0xFFFFFF, 0x9FD8FF, 1 - y / 16), 0.25 + 0.5 * y / 16));
        add(l, "angel", "Engel", "Angel", (x, y) -> edge(x, y, 0.5) ? rgb(0xF2C544) : or(pic(x, y, 0, 9, 1, WINGPIC, rgb(0xE5B94E)), fold(rgb(0xFAF7F0), x, y)));
        add(l, "demon", "Dämon", "Demon", (x, y) -> {
            double e = Math.abs(Math.abs(x) - 2) + Math.abs(y - 10 - Math.abs(x) * 0.5) * 1.6;
            if (e < 1.4) return glow(0xFF2A1A);
            return y < 2.5 + 1.5 * Math.sin(x * 2.4) ? glow(0xC2260E) : fold(grad(y / 16, 0x4A0A12, 0x16090C), x, y);
        });
        add(l, "dragoneye", "Drachenauge", "Dragon eye", (x, y) -> {
            double q = ell(x, y - 8.5, 0, 3.8, 2.6, 1);
            if (q < 1) return Math.abs(x) < 0.6 * (1 - Math.abs(y - 8.5) / 3) ? rgb(0x0A0A0A) : glow(q < 0.45 ? 0xFFD84A : 0xF28A1C);
            if (q < 1.35) return rgb(0x10291A);
            double gx = Math.abs((x + (Math.floorMod((int) Math.floor(y), 2) == 0 ? 0.75 : 0) + 30) % 1.5 - 0.75);
            return gx + (y - Math.floor(y)) * 0.6 > 0.75 ? rgb(0x1D5A34) : rgb(0x2F8A4C);
        });
        add(l, "amethyst", "Amethyst", "Amethyst", (x, y) -> {
            double q = noise(Math.floor((x + y) / 1.5) * 1.3, Math.floor((x - y + 40) / 2) * 1.7, 6);
            return q > 0.75 ? glow(0xE6C9FF) : grad(q, 0x3A1866, 0x6B32B8, 0xA866F0);
        });
        add(l, "obsidian", "Obsidian", "Obsidian", (x, y) -> {
            double q = noise(x * 0.8 + y * 0.3, y * 0.8, 9);
            return q > 0.72 ? glow(0x7A35D6) : grad(q, 0x0B0812, 0x1E1430, 0x35225A);
        });
        add(l, "portal", "Netherportal", "Nether portal", 0.02f, (x, y) -> edge(x, y, 1) ? shade(rgb(0x1B1228), 0.8 + 0.5 * hash(x * 2, y * 2, 2)) : glow(grad(noise(x * 0.5 + Math.sin(y * 0.6) * 1.2, y * 0.4, 3), 0x3A0E7A, 0x8A2BE2, 0xD68BFF) & 0xFFFFFF));
        add(l, "ender", "Enderauge", "Ender", (x, y) -> Math.abs(y - 10) < 0.75 && Math.abs(Math.abs(x) - 2.5) < 1.5 ? glow(Math.abs(Math.abs(x) - 2.5) < 0.6 ? 0xF2B8FF : 0xC03BF0) : hash(x * 2, y * 2, 8) > 0.97 ? glow(0x8A2BD6) : fold(rgb(0x141218), x, y));
        add(l, "creeper", "Creeper", "Creeper", (x, y) -> {
            int c = shade(rgb(0x4CAF50), 0.75 + 0.45 * hash(x * 2, y * 2, 4));
            return or(pic(x, y, 0, 9, 1, "aa....aa/aa....aa/...aa.../..aaaa../..aaaa../..a..a..", rgb(0x0E1A0E)), c);
        });
        add(l, "diamond", "Diamanterz", "Diamond ore", (x, y) -> ore(x, y, 0x2BA7B8, 0x7DF3FF));
        add(l, "emerald", "Smaragderz", "Emerald ore", (x, y) -> ore(x, y, 0x1C8A46, 0x4BFF9A));
        add(l, "redstone", "Redstone-Erz", "Redstone ore", (x, y) -> ore(x, y, 0x8A1414, 0xFF3A2A));
        add(l, "gold", "Golderz", "Gold ore", (x, y) -> ore(x, y, 0xC99A2E, 0xFFE04A));
        add(l, "grass", "Grasblock", "Grass block", (x, y) -> y > 12.5 - (hash(x * 2, 3, 3) > 0.5 ? 1 : 0) ? shade(rgb(0x6AB04C), 0.8 + 0.35 * hash(x * 2, y * 2, 4)) : shade(rgb(0x8A5A3A), 0.75 + 0.4 * hash(x * 2, y * 2, 5)));
        add(l, "tnt", "TNT", "TNT", (x, y) -> y > 6 && y < 11 ? or(pic(x, y, 0, 8.5, 0.75, "aaa.a..a.aaa/.a..aa.a..a./.a..a.aa..a./.a..a..a..a.", rgb(0x1B1A20)), rgb(0xF2EEE6)) : Math.floorMod((int) Math.floor(x * 1.0 + 20), 2) == 0 ? rgb(0xD63A2F) : rgb(0xB82C24));
        add(l, "matrix", "Matrix", "Matrix", (x, y) -> {
            double k = hash(x * 2, 1, 1), q = ((y + k * 16) % 8) / 8;
            return q < 0.07 ? glow(0xE0FFE8) : q < 0.6 && hash(x * 2, y * 2, 5) > 0.35 ? glow(mix(0x3DFF7A, 0x062A10, q / 0.6)) : rgb(0x050A07);
        });
        add(l, "circuit", "Platine", "Circuit", (x, y) -> {
            double gx = Math.abs(x % 2.5), gy = Math.abs(y % 3);
            boolean via = gx < 0.6 && gy < 0.6 && hash(Math.floor(x / 2.5), Math.floor(y / 3), 2) > 0.4;
            return via ? glow(0xFFE9A0) : (gx < 0.3 && hash(Math.floor(x / 2.5), Math.floor(y / 3), 6) > 0.35 || gy < 0.3 && hash(Math.floor(x / 2.5), Math.floor(y / 3), 7) > 0.45) ? glow(0x2BE08A) : fold(rgb(0x0C2A1E), x, y);
        });
        add(l, "neongrid", "Neon-Gitter", "Neon grid", 0.1f, (x, y) -> Math.abs(Math.abs(x) % 2 - 1) < 0.3 || Math.abs(y % 2 - 1) < 0.3 ? glow(hsv(y / 20, 0.8, 1)) : rgb(0x0E0B18));
        add(l, "blueprint", "Bauplan", "Blueprint", (x, y) -> Math.hypot(x, y - 9) < 3.3 && Math.hypot(x, y - 9) > 2.8 || Math.abs(x) < 0.3 && y > 3 && y < 14 || Math.abs(y - 9) < 0.3 && Math.abs(x) < 4 ? rgb(0xF4F8FF) : Math.abs(x) % 1.5 < 0.5 || y % 1.5 < 0.5 ? rgb(0x3A6FC4) : rgb(0x2556A8));
        add(l, "carbon", "Carbon", "Carbon", (x, y) -> Math.floorMod((int) Math.floor(x * 2) + (int) Math.floor(y * 2), 4) < 2 ? rgb(0x2A2D33) : rgb(0x181A1E));
        add(l, "checker", "Rennflagge", "Race flag", (x, y) -> Math.floorMod((int) Math.floor(x / 2) + (int) Math.floor(y / 2), 2) == 0 ? rgb(0xF4F4F4) : rgb(0x16161A));
        add(l, "marble", "Marmor", "Marble", (x, y) -> {
            double q = Math.abs(Math.sin(x * 0.5 + y * 0.35 + noise(x * 0.5, y * 0.5, 2) * 5));
            return q < 0.1 ? rgb(0xD9B45A) : grad(q, 0xB9BEC8, 0xF7F7FA);
        });
        add(l, "blackmarble", "Schwarzer Marmor", "Black marble", (x, y) -> {
            double q = Math.abs(Math.sin(x * 0.5 - y * 0.4 + noise(x * 0.5, y * 0.5, 4) * 5));
            return q < 0.12 ? glow(0xFFD36A) : grad(q, 0x2A2A32, 0x0E0E12);
        });
        add(l, "camo", "Tarnung", "Camo", (x, y) -> new int[]{rgb(0x3E4A2C), rgb(0x5C6B3A), rgb(0x8A8358), rgb(0x23291C)}[(int) Math.min(3, noise(x * 0.55, y * 0.55, 3) * 2 + noise(x * 0.8 + 9, y * 0.8, 5) * 2)]);
        add(l, "pinkcamo", "Pinke Tarnung", "Pink camo", (x, y) -> new int[]{rgb(0xF28AC0), rgb(0xFFC2E0), rgb(0xC94A92), rgb(0xFFF0F8)}[(int) Math.min(3, noise(x * 0.55, y * 0.55, 13) * 2 + noise(x * 0.8 + 9, y * 0.8, 15) * 2)]);
        add(l, "tiger", "Tiger", "Tiger", (x, y) -> Math.sin(y * 2.2 + Math.abs(x) * 0.9 + noise(x * 0.6, y * 0.6, 3) * 3) > 0.45 + 0.1 * (5 - Math.abs(x)) ? rgb(0x1B1410) : fold(rgb(Math.abs(x) < 1 ? 0xF7C06A : 0xEB8A24), x, y));
        add(l, "leopard", "Leopard", "Leopard", (x, y) -> {
            double q = noise(x * 1.1, y * 1.1, 4);
            return q > 0.72 ? rgb(0x9A6526) : q > 0.6 ? rgb(0x2A1A10) : fold(rgb(0xE3B468), x, y);
        });
        add(l, "cow", "Kuh", "Cow", (x, y) -> noise(x * 0.45, y * 0.45, 21) > 0.55 ? rgb(0x1E1C20) : fold(rgb(0xF7F5F2), x, y));
        add(l, "bee", "Biene", "Bee", (x, y) -> Math.floorMod((int) Math.floor(y / 2), 2) == 0 ? fold(rgb(0xF7C63C), x, y) : fold(rgb(0x221A12), x, y));
        add(l, "panda", "Panda", "Panda", (x, y) -> Math.hypot(x, y - 8) < 4 ? Math.hypot(Math.abs(x) - 1.7, y - 8.6) < 1.1 ? Math.hypot(Math.abs(x) - 1.6, y - 8.8) < 0.45 ? rgb(0xFFFFFF) : rgb(0x1B1A20) : Math.abs(x) < 0.7 && Math.abs(y - 6.9) < 0.5 ? rgb(0x1B1A20) : rgb(0xF7F5F2) : Math.hypot(Math.abs(x) - 3, y - 11.2) < 1.4 ? rgb(0x1B1A20) : fold(rgb(0x6FBF6A), x, y));
        add(l, "cat", "Kätzchen", "Kitty", (x, y) -> or(pic(x, y, 0, 8.5, 1, CATFACE, rgb(0x2A2730), glow(0x9CFF6A), rgb(0xF59BB0)), or(pic(x, y, 0, 2.2, 0.5, PAW, rgb(0xE58AB0)), fold(rgb(0xF7C2D8), x, y))));
        add(l, "sakura", "Kirschblüte", "Cherry blossom", (x, y) -> {
            for (double[] f : new double[][]{{-2, 11}, {1, 12.2}, {3, 10}, {0, 8.4}, {-3.4, 7}, {2.6, 6}}) {
                double q = star(x - f[0], y - f[1], 1.6, 5, 0.75);
                if (q < 1) return q < 0.35 ? rgb(0xFFE27A) : rgb(0xFF9CC2);
            }
            return line(x, y, -5, 15, 1, 11) < 0.4 || line(x, y, -2, 12.8, -3.4, 7) < 0.3 || line(x, y, 1, 11, 3, 6) < 0.3 ? rgb(0x5B3A2A) : hash(x * 2, y * 2, 6) > 0.95 ? rgb(0xFFB8D4) : fold(rgb(0xFFEAF2), x, y);
        });
        add(l, "leaves", "Herbstlaub", "Autumn leaves", (x, y) -> {
            for (int k = 0; k < 9; k++) {
                int p = pic(x, y, -4 + hash(k, 1, 3) * 8, 1.5 + k * 1.65, 0.5, LEAF, rgb(new int[]{0xD9622B, 0xF2A33A, 0xB3262A}[k % 3]), rgb(0x6B3A1E));
                if (p != 0) return p;
            }
            return fold(rgb(0x4A2A1C), x, y);
        });
        add(l, "forest", "Waldgeist", "Forest spirit", (x, y) -> torn(x, y, 2.4) ? 0 : hash(x * 2, y * 2, 3) > 0.965 ? glow(0xD6FF7A) : shade(rgb(0x2F6B35), 0.65 + 0.7 * noise(x * 1.4, y * 1.4, 7)));
        add(l, "pumpkin", "Kürbisfratze", "Pumpkin face", (x, y) -> {
            boolean eye = y > 9 && y < 12 && Math.abs(Math.abs(x) - 2) < (12 - y) * 0.6, mouth = y > 4.6 && y < 7.4 - Math.floorMod((int) Math.floor(x + 20), 2) && Math.abs(x) < 3.6;
            return eye || mouth ? glow(0xFFE04A) : shade(rgb(0xE5771E), 0.82 + 0.2 * Math.abs(Math.sin(x * 1.2)));
        });
        add(l, "santa", "Weihnachtsmann", "Santa", (x, y) -> y < 2 || y > 14.5 ? shade(rgb(0xF7F5F2), 0.9 + 0.1 * hash(x * 2, y * 2, 2)) : or(pic(x, y, 0, 8.6, 0.75, TREE, rgb(0x2E8A4A), glow(0xFFD84A), glow(0xFFE98A), rgb(0x6B3A1E)), fold(rgb(0xC41E2E), x, y)));
        add(l, "snowfall", "Schneefall", "Snowfall", (x, y) -> y < 2.4 + Math.sin(x) * 0.4 ? rgb(0xF7FBFF) : hash(x * 2, y * 2, 14) > 0.93 ? rgb(0xFFFFFF) : grad(y / 16, 0x3A5A8C, 0x16243F));
        add(l, "watermelon", "Wassermelone", "Watermelon", (x, y) -> y < 1.5 ? rgb(0x2E8A3A) : y < 2.5 ? rgb(0xE9F7D6) : hash(Math.floor(x), Math.floor(y / 1.5), 6) > 0.8 && y - Math.floor(y) < 0.6 && x - Math.floor(x) < 0.5 ? rgb(0x2A1410) : fold(rgb(0xF24A5A), x, y));
        add(l, "strawberry", "Erdbeere", "Strawberry", (x, y) -> y > 13.5 - Math.abs(Math.sin(x * 1.4)) * 1.4 ? rgb(0x3FA64A) : hash(Math.floor(x), Math.floor(y), 5) > 0.75 && y - Math.floor(y) < 0.5 && x - Math.floor(x) < 0.5 ? rgb(0xFFE27A) : fold(rgb(0xE5303F), x, y));
        add(l, "pizza", "Pizza", "Pizza", (x, y) -> y > 14 ? rgb(0xC98A4A) : Math.hypot((x + 30) % 3 - 1.5, (y + 1) % 3.4 - 1.7) < 1.05 ? rgb(0xB3302A) : hash(x * 2, y * 2, 4) > 0.93 ? rgb(0x4A8A3A) : fold(rgb(0xFFD25A), x, y));
        add(l, "knight", "Ritterwappen", "Knight crest", (x, y) -> edge(x, y, 0.5) ? rgb(0xE5B94E) : Math.abs(x) < 0.6 || Math.abs(y - 9) < 0.6 ? rgb(0xE5B94E) : x > 0 == y > 9 ? or(pic(x, y, x > 0 ? 2.7 : -2.7, y > 9 ? 12.4 : 5, 0.5, CROWN, rgb(0xE5B94E), rgb(0xE5B94E), rgb(0xE5B94E)), fold(rgb(0x2346A0), x, y)) : fold(rgb(0xF2F0EA), x, y));
        add(l, "sword", "Schwertträger", "Sword bearer", (x, y) -> or(pic(x, y, 0, 9, 1, SWORD, glow(0xC9F4FF), rgb(0xE5B94E), rgb(0x5B3A22)), edge(x, y, 0.5) ? rgb(0x5A6474) : fold(rgb(0x20242E), x, y)));
        add(l, "redsun", "Rote Sonne", "Red sun", (x, y) -> line(x, y, -5, 4, 2, 8) < 0.35 || line(x, y, -1, 6.2, 1, 5) < 0.3 ? rgb(0x1B1A20) : Math.hypot(x, y - 9.5) < 3.2 ? glow(0xE5252F) : fold(rgb(0x2B2430), x, y));
        add(l, "ninja", "Schattenmantel", "Shadow cloak", (x, y) -> torn(x, y, 3.6) ? 0 : Math.abs(line(x, y, -5, 14, 5, 4)) < 0.4 ? rgb(0xA3121F) : fold(rgb(0x1B1A22), x, y));
        add(l, "yinyang", "Yin und Yang", "Yin and yang", (x, y) -> {
            double q = Math.hypot(x, y - 9);
            if (q > 4) return fold(rgb(0x3A3D48), x, y);
            if (Math.hypot(x, y - 11) < 0.7) return rgb(0x15151A);
            if (Math.hypot(x, y - 7) < 0.7) return rgb(0xF7F7FA);
            return Math.hypot(x, y - 11) < 2 || x < 0 && Math.hypot(x, y - 7) > 2 ? rgb(0xF7F7FA) : rgb(0x15151A);
        });
        add(l, "music", "Musik", "Music", (x, y) -> or(or(pic(x, y, -1.6, 11, 0.75, Heads.NOTE, glow(0x35F2FF)), pic(x, y, 1.8, 5, 0.75, Heads.NOTE, glow(0xFF4FC4))), Math.abs(y % 2 - 1) < 0.25 ? rgb(0x3A3350) : rgb(0x1A1626)));
        add(l, "pixelheart", "Lebensbalken", "Health bar", (x, y) -> {
            for (int k = 0; k < 4; k++) for (int j = 0; j < 2; j++) {
                int p = pic(x, y, j == 0 ? -2.4 : 2.4, 13.8 - k * 3.8, 0.5, Heads.HEART, k == 3 && j == 1 ? rgb(0x3A3340) : glow(0xF2283C), k == 3 && j == 1 ? rgb(0x4A4250) : glow(0xFFB8C0));
                if (p != 0) return p;
            }
            return fold(rgb(0x211C28), x, y);
        });
        add(l, "gradientpink", "Zuckerwatte", "Cotton candy", (x, y) -> fold(grad(y / 16, 0x8FD6FF, 0xC9B6FF, 0xFFA9DC), x, y));
        add(l, "mint", "Minze", "Mint", (x, y) -> fold(grad(y / 16, 0xE6FFF4, 0x7DE3C0, 0x2FA88A), x, y));
        add(l, "ember", "Glut", "Ember", (x, y) -> hash(x * 2, y * 2, 17) > 0.88 + y * 0.008 ? glow(0xFF8A1F) : fold(grad(y / 16, 0x5A1710, 0x1A1214, 0x100E12), x, y));
        add(l, "toxic", "Giftig", "Toxic", (x, y) -> {
            double drip = 9 + 3 * Math.sin(x * 1.9) + 2 * Math.sin(x * 4.1 + 1);
            return y > drip ? y - drip < 0.6 ? glow(0xE6FF6A) : glow(0x7BE82A) : fold(rgb(0x1C241A), x, y);
        });
        add(l, "gold2", "Pures Gold", "Pure gold", (x, y) -> shade(rgb(0xE8B83A), 0.78 + 0.4 * Math.abs(Math.sin((x + y) * 0.55)) + (hash(x * 2, y * 2, 5) > 0.96 ? 0.5 : 0)));
        add(l, "silver", "Sterling", "Sterling", (x, y) -> shade(rgb(0xC9D1DA), 0.72 + 0.4 * Math.abs(Math.sin((x - y) * 0.5))));
        add(l, "white", "Schlicht Weiß", "Plain white", (x, y) -> fold(rgb(0xF4F2EE), x, y));
        add(l, "black", "Schlicht Schwarz", "Plain black", (x, y) -> fold(rgb(0x1B1920), x, y));
        add(l, "red", "Superheld", "Superhero", (x, y) -> fold(rgb(0xD6202F), x, y));
        add(l, "purple", "Schlicht Lila", "Plain purple", (x, y) -> fold(rgb(0x7C3AED), x, y));
    }
}
