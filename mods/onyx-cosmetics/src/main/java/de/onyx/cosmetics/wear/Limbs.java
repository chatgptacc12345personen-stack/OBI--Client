package de.onyx.cosmetics.wear;

import static de.onyx.cosmetics.wear.Art.*;
import static de.onyx.cosmetics.wear.Heads.sprite;

import de.onyx.cosmetics.wear.Wear.Anim;
import de.onyx.cosmetics.wear.Wear.At;
import de.onyx.cosmetics.wear.Wear.Part;
import de.onyx.cosmetics.wear.Wear.Slot;
import java.util.List;
import java.util.function.Supplier;

/**
 * Things for neck, shoulders, hands and feet. Painted for the left side, the right one is its mirror.
 * The arm is x -1..3, y -10..2, z -2..2; the leg x -2..2, y -12..0, z -2..2; the neck is the body's top
 * (x -4..4, y 0, chest at z -2).
 */
final class Limbs {
    private Limbs() {}

    private static final double TAU = Math.PI * 2;

    private static void add(List<Wear> l, Slot s, String id, String de, String en, Part... parts) {
        List<Part> ps = List.of(parts);
        l.add(new Wear(s, id, de, en, () -> ps));
    }

    private static Part body(Supplier<Vox> v) {
        return new Part(At.BODY, v);
    }

    private static Part arm(Supplier<Vox> v) {
        return new Part(At.ARMS, v);
    }

    private static Part leg(Supplier<Vox> v) {
        return new Part(At.LEGS, v);
    }

    private static float sin(double a) {
        return (float) Math.sin(a);
    }

    static void all(List<Wear> l) {
        neck(l);
        shoulders(l);
        hands(l);
        shoes(l);
    }

    // ------------------------------------------------------------------ neck

    private static Vox chest() {
        return new Vox(-6, -12, -5, 6, 3, 5, 0.5);
    }

    /** A chain around the neck down to y = low. */
    private static Vox chain(double low, double r, int a, int b) {
        return chest().fill((x, y, z) -> {
            if (z > -2.4 && z < 2.4 || z > 3) return 0;
            double c = z < 0 ? low * (1 - x * x / 12.5) : -0.6;
            return Math.abs(x) < 3.6 && z > -3 && Math.abs(y - c) < r + Math.abs(x) * 0.06 ? Math.floorMod((int) Math.floor((x + y + 40) * 2), 2) == 0 ? a : b : 0;
        });
    }

    /** A chain with a little picture on it. */
    private static void pendant(List<Wear> l, String id, String de, String en, int metal, double low, double u, String art, int... pal) {
        add(l, Slot.NECK, id, de, en, body(() -> chain(low, 0.3, rgb(metal), shade(rgb(metal), 0.8))), body(() -> sprite(u, art, pal)).anim((m, c, i) -> m.translate(0f, (float) (low - 1.2), -3.1f).rotateY((float) Math.PI).rotateZ(0.08f * sin(c.t() * 2.4) * (0.4f + c.run()))));
    }

    /** stripes: colour along the scarf. */
    private static void scarf(List<Wear> l, String id, String de, String en, java.util.function.IntUnaryOperator col) {
        add(l, Slot.NECK, id, de, en, body(() -> chest().fill((x, y, z) -> Math.abs(x) < 4.8 && Math.abs(z) < 3 && y > -2.2 && y < 0.8 && Math.abs(x) / 4.8 + Math.abs(z) / 3 < 1.75 ? rgb(col.applyAsInt((int) Math.floor((Math.atan2(z, x) + 4) * 3))) : 0)),
            body(() -> new Vox(-1.5, -7, -0.5, 1.5, 0, 0.5, 0.5).fill((x, y, z) -> y < -6.4 && Math.floorMod((int) Math.floor(x * 2), 2) == 0 ? 0 : rgb(col.applyAsInt((int) Math.floor(y + 20))))).anim((m, c, i) -> m.translate(2.2f, -1f, -3f).rotateX(0.06f + 0.25f * c.run() + 0.05f * sin(c.t() * 2.2)).rotateZ(0.05f * sin(c.t() * 1.6))),
            body(() -> new Vox(-1.5, -8, -0.5, 1.5, 0, 0.5, 0.5).fill((x, y, z) -> y < -7.4 && Math.floorMod((int) Math.floor(x * 2), 2) == 0 ? 0 : rgb(col.applyAsInt((int) Math.floor(y + 20))))).anim((m, c, i) -> m.translate(-2f, -0.6f, 2.9f).rotateX(-0.12f - 0.8f * c.run() - 0.5f * c.air() - 0.06f * sin(c.t() * 2.2)).rotateZ(0.06f * sin(c.t() * 1.9))));
    }

    private static void neck(List<Wear> l) {
        Slot s = Slot.NECK;
        int gold = 0xF2C544, silver = 0xD7DEE6;
        add(l, s, "goldchain", "Goldkette", "Gold chain", body(() -> chain(-4.6, 0.55, rgb(gold), rgb(0xC9922E))));
        add(l, s, "silverchain", "Silberkette", "Silver chain", body(() -> chain(-4.6, 0.55, rgb(silver), rgb(0x9AA5B4))));
        add(l, s, "doublechain", "Doppelkette", "Double chain", body(() -> chain(-3.4, 0.35, rgb(silver), rgb(0x9AA5B4))), body(() -> chain(-6, 0.5, rgb(gold), rgb(0xC9922E))));
        add(l, s, "rgbchain", "RGB-Kette", "RGB chain", body(() -> chain(-4.6, 0.5, glow(0xFF3D6E), glow(0xFF7A9A))).hue(0.2f));
        pendant(l, "heart", "Herzkette", "Heart pendant", silver, -4, 0.45, Heads.HEART, glow(0xFF2E63), glow(0xFFC2D4));
        pendant(l, "star", "Sternkette", "Star pendant", gold, -4, 0.45, Heads.STAR, glow(0xFFD84A), glow(0xFFF6C9));
        pendant(l, "skull", "Totenkopfkette", "Skull pendant", silver, -4, 0.5, Heads.SKULL, rgb(0xF2F0EA), rgb(0x15131A));
        pendant(l, "bolt", "Blitzkette", "Bolt pendant", gold, -4, 0.5, Heads.BOLT, glow(0xFFE84A));
        pendant(l, "drop", "Wassertropfen", "Water drop", silver, -4, 0.5, Heads.DROP, glow(0x3AB4FF), glow(0xD6F2FF));
        pendant(l, "flake", "Schneeflocke", "Snowflake", silver, -4, 0.5, Heads.FLAKE, glow(0xC9F0FF), glow(0xFFFFFF));
        pendant(l, "flame", "Flammenamulett", "Flame amulet", gold, -4, 0.5, Heads.FLAME, glow(0xE8400F), glow(0xFFB02E), glow(0xFFF3B0));
        pendant(l, "diamond", "Diamantkette", "Diamond pendant", silver, -4, 0.5, ".aaaaa./aabbbaa/abbbbba/.abbba./..aba../...a...", glow(0x35D8FF), glow(0xC9FBFF));
        pendant(l, "emerald", "Smaragdkette", "Emerald pendant", gold, -4, 0.5, ".aaa./aabba/abbba/abbba/aabba/.aaa.", glow(0x1FAE5A), glow(0x7DFFB0));
        pendant(l, "moon", "Mondkette", "Moon pendant", silver, -4, 0.45, "..aaa/.aa../aa.../aa.../aa.../.aa../..aaa", glow(0xF2F0C9));
        pendant(l, "key", "Schlüsselkette", "Key pendant", gold, -4, 0.45, ".aaa./a...a/a...a/.aaa./..a../..aa./..a../..aa.", rgb(gold));
        pendant(l, "eyeofender", "Enderauge", "Eye of ender", silver, -4, 0.5, ".aaaa./aabbaa/abccba/abccba/aabbaa/.aaaa.", rgb(0x0F5A4A), glow(0x2FE0A8), rgb(0x0A1A16));
        pendant(l, "dogtag", "Erkennungsmarke", "Dog tag", silver, -4.6, 0.45, ".aaa./aabaa/abbba/aaaaa/abbba/aaaaa/.aaa.", rgb(0xC9D1DA), rgb(0x6B7280));
        pendant(l, "obi", "OBI-Medaille", "OBI medal", gold, -4.2, 0.5, ".aaaaa./aabbbaa/ab...ba/ab...ba/ab...ba/aabbbaa/.aaaaa.", rgb(gold), glow(0x8B5CF6));
        add(l, s, "medal", "Goldmedaille", "Gold medal", body(() -> chest().fill((x, y, z) -> z > -3 && z < -2.4 && y < 0.4 && y > -6 && Math.abs(Math.abs(x) - (y + 6) * 0.55) < 0.8 ? rgb(x > 0 ? 0xE5484D : 0x3B6FE0) : Math.hypot(x, y + 7) < 1.9 && z > -3.4 && z < -2.4 ? Math.hypot(x, y + 7) < 1 && z < -3 ? rgb(0xFFE88A) : rgb(gold) : 0)));
        scarf(l, "scarfred", "Roter Schal", "Red scarf", k -> 0xC41E2E);
        scarf(l, "scarfblack", "Schwarzer Schal", "Black scarf", k -> 0x221F28);
        scarf(l, "scarfwinter", "Winterschal", "Winter scarf", k -> Math.floorMod(k, 3) == 0 ? 0xF4F2EE : 0x2A6BB8);
        scarf(l, "scarfcandy", "Zuckerstangen-Schal", "Candy scarf", k -> Math.floorMod(k, 2) == 0 ? 0xF4F2EE : 0xD6202F);
        scarf(l, "scarfforest", "Waldschal", "Forest scarf", k -> Math.floorMod(k, 4) == 0 ? 0xE5B94E : 0x2E6B3A);
        scarf(l, "scarfrainbow", "Regenbogen-Schal", "Rainbow scarf", k -> hsv(k / 9.0, 0.7, 0.95));
        scarf(l, "scarfpurple", "OBI-Schal", "OBI scarf", k -> Math.floorMod(k, 3) == 0 ? 0x17131F : 0x7C3AED);
        add(l, s, "tie", "Krawatte", "Tie", body(() -> chest().fill((x, y, z) -> z > -3 && z < -2.4 && y < -0.2 && y > -9 && Math.abs(x) < (y > -1.6 ? 0.9 : y > -8 ? 0.55 + (-y) * 0.12 : (9 + y) * 1.5) ? Math.floorMod((int) Math.floor(x + y + 40), 3) == 0 ? rgb(0xF4F2EE) : rgb(0xB3202F) : 0)));
        add(l, s, "tieblack", "Schwarze Krawatte", "Black tie", body(() -> chest().fill((x, y, z) -> z > -3 && z < -2.4 && y < -0.2 && y > -9 && Math.abs(x) < (y > -1.6 ? 0.9 : y > -8 ? 0.55 + (-y) * 0.12 : (9 + y) * 1.5) ? rgb(0x1B1920) : 0)));
        add(l, s, "bowtie", "Fliege", "Bow tie", body(() -> chest().fill((x, y, z) -> z > -3.4 && z < -2.4 && Math.abs(y + 1) < (Math.abs(x) < 0.6 ? 0.6 : Math.abs(x) * 0.5 + 0.2) && Math.abs(x) < 2.6 ? Math.abs(x) < 0.6 ? rgb(0x8A1220) : rgb(0xD6202F) : 0)));
        add(l, s, "bandana", "Cowboy-Tuch", "Bandana", body(() -> chest().fill((x, y, z) -> Math.abs(x) < 4.6 && Math.abs(z) < 2.9 && y > -0.8 && y < 0.6 || z < -2.4 && z > -3 && y <= -0.8 && y > -5.5 && Math.abs(x) < (y + 5.5) * 0.9 ? hash(x * 2, y * 2, z * 2) > 0.86 ? rgb(0xF4F2EE) : rgb(0xC41E2E) : 0)));
        add(l, s, "lei", "Blumenkette", "Flower lei", body(() -> sprite(0.4, Heads.FLOWER, rgb(0xFF6FA8), rgb(0xFFE27A))).copies(14).anim((m, c, i) -> {
            double a = i * TAU / 14;
            m.translate((float) Math.cos(a) * 4.2f, (float) (-0.8 - Math.max(0, -Math.sin(a)) * 2.4), (float) Math.sin(a) * 3.1f).rotateY((float) (Math.PI / 2 - a)).rotateZ(i * 1.1f);
        }));
        add(l, s, "spikes", "Stachelhalsband", "Spiked collar", body(() -> chest().fill((x, y, z) -> Math.abs(x) < 4.5 && Math.abs(z) < 2.7 && y > -1.6 && y < 0.2 ? rgb(0x1B1920) : 0).fill((x, y, z) -> z < -2.6 && z > -4 && Math.abs(Math.abs(x) % 2 - 0.9) + Math.abs(y + 0.8) < (z + 4) * 0.6 && Math.abs(x) < 4 ? rgb(silver) : 0)));
        add(l, s, "bell", "Glöckchen", "Cat bell", body(() -> chest().fill((x, y, z) -> Math.abs(x) < 4.5 && Math.abs(z) < 2.7 && y > -1.1 && y < 0.2 ? rgb(0xE5484D) : 0)), body(() -> new Vox(-1.5, -3, -1.5, 1.5, 0.5, 1.5, 0.5).ball(0, -1.3, 0, 1.3, rgb(gold)).box(-1, -1.7, -2, 1, -1.2, 2, rgb(0x9A6A1E))).anim((m, c, i) -> m.translate(0f, -1f, -3.6f).rotateZ(0.2f * sin(c.t() * 4) * (0.3f + c.run()))));
        add(l, s, "headphones", "Kopfhörer um den Hals", "Neck headphones", body(() -> chest().fill((x, y, z) -> Math.abs(y + 0.2) < 0.6 && z > -2 && Math.abs(Math.hypot(x / 4.6, z / 3.2) - 1) < 0.16 ? rgb(0x22222A) : 0).fill((x, y, z) -> z < -1.4 && z > -3.6 && Math.hypot(Math.abs(x) - 3.2, y + 0.8) < 1.7 ? Math.hypot(Math.abs(x) - 3.2, y + 0.8) < 1.1 && z < -3 ? glow(0x8B5CF6) : rgb(0x2B2B36) : 0)).hue(0.08f));
        add(l, s, "collar", "Vampirkragen", "Vampire collar", body(() -> new Vox(-7, -3, -4, 7, 7, 5, 0.5).fill((x, y, z) -> {
            double h = 5.5 - Math.max(0, 1.5 - z) * 1.6, r = Math.hypot(x / (4.6 + y * 0.22), (z - 0) / (3 + y * 0.18));
            return z > -2 && y > -1 && y < h && Math.abs(r - 1) < 0.13 ? r < 1 ? rgb(0xB3202F) : rgb(0x17131A) : 0;
        })));
        add(l, s, "ruff", "Adelskragen", "Noble ruff", body(() -> new Vox(-7, -1, -7, 7, 2, 7, 0.5).fill((x, y, z) -> {
            double a = Math.atan2(z, x), q = Math.hypot(x, z);
            return q < 6.2 && Math.abs(y - 0.4 - 0.5 * Math.sin(a * 16)) < 0.5 ? Math.sin(a * 16) > 0 ? rgb(0xF7F5F2) : rgb(0xD5D2DC) : 0;
        })));
        add(l, s, "boa", "Federboa", "Feather boa", body(() -> new Vox(-8, -9, -5, 8, 4, 5, 0.5).fill((x, y, z) -> {
            double ring = Math.hypot(Math.hypot(x, z * 1.4) - 4.6, y + 0.2), hang = Math.hypot(Math.abs(x) - 3.4, z + 2.9);
            return ring < 1.5 + 0.5 * hash(x * 2, y * 2, z * 2) || hang < 1.1 + 0.5 * hash(x * 2, y * 2, z * 2) && y < 0 && y > -8 ? shade(rgb(0xF25CA8), 0.8 + 0.35 * hash(x * 2, y * 2, z * 2)) : 0;
        })));
        add(l, s, "snake", "Schlange", "Snake", body(() -> new Vox(-7, -8, -5, 7, 3, 5, 0.5).fill((x, y, z) -> {
            double a = Math.atan2(z, x), yy = -0.2 + 0.8 * Math.sin(a * 1.0);
            return Math.hypot(Math.hypot(x, z * 1.35) - 4.8, y - yy) < 1.15 ? Math.floorMod((int) Math.floor(a * 4 + 40), 2) == 0 ? rgb(0x2F8A4C) : rgb(0x8FCB5A) : 0;
        }).rod(3, -1, -3.2, 2, -5, -3.4, 1.1, 0.9, rgb(0x2F8A4C)).ball(1.8, -5.8, -3.6, 1.3, 1.2, 1.4, rgb(0x2F8A4C)).box(1, -5.8, -5, 1.5, -5.2, -4.4, glow(0xFFD84A)).box(2.2, -5.8, -5, 2.7, -5.2, -4.4, glow(0xFFD84A))));
        add(l, s, "camera", "Kamera", "Camera", body(() -> chain(-5, 0.35, rgb(0x2B2B36), rgb(0x3A3A46))), body(() -> new Vox(-3, -3, -4, 3, 3, 1, 0.5).box(-2.4, -1.6, -1.2, 2.4, 1.6, 0.8, rgb(0x2B2B36)).cyl(0, 0, -9, 9, 0, 0, 0).fill((x, y, z) -> z < -1.2 && z > -2.6 && Math.hypot(x, y) < 1.3 ? Math.hypot(x, y) < 0.7 && z < -2 ? glow(0x5AB8FF) : rgb(0x15151A) : 0).box(1.2, 1.6, -0.8, 2.2, 2.1, 0.4, rgb(0xE5484D))).anim((m, c, i) -> m.translate(0f, -6.4f, -3.4f).rotateX(0.06f * sin(c.t() * 2) + 0.15f * c.run())));
        add(l, s, "orbs", "Seelenkugeln", "Soul orbs", body(() -> new Vox(-1, -1, -1, 1, 1, 1, 0.5).ball(0, 0, 0, 0.95, glow(0x9B6BFF))).copies(7).hue(0.05f).anim((m, c, i) -> {
            double a = i * TAU / 7 + c.t() * 0.5;
            m.translate((float) Math.cos(a) * 6.2f, -1.2f + 0.5f * sin(c.t() * 2 + i), (float) Math.sin(a) * 5f);
        }));
    }

    // ------------------------------------------------------------------ shoulders

    private static Vox pad() {
        return new Vox(-5, -5, -6, 9, 10, 6, 0.5);
    }

    /** A dome over the shoulder. */
    private static Vox dome(double r, double low, int c, int rim) {
        return pad().fill((x, y, z) -> {
            double q = ell(x - 1.4, y - 0.2, z, r + 0.4, r, r);
            return q < 1 && y > low && x > -2.2 ? y < low + 0.7 ? rim : c : 0;
        });
    }

    private static void shoulders(List<Wear> l) {
        Slot s = Slot.SHOULDER;
        int steel = rgb(0xAEB8C4), dark = rgb(0x3A3F4A), gold = rgb(0xE5B94E);
        add(l, s, "steel", "Stahlschultern", "Steel pauldrons", arm(() -> dome(3.6, -2.2, steel, rgb(0x6B7684))));
        add(l, s, "gold", "Goldschultern", "Gold pauldrons", arm(() -> dome(3.6, -2.2, gold, rgb(0xB3802A)).ball(1.4, 3.2, 0, 1, glow(0xE5484D))));
        add(l, s, "obsidian", "Obsidianschultern", "Obsidian pauldrons", arm(() -> dome(3.6, -2.4, rgb(0x1E1430), glow(0x8B5CF6)).fill((x, y, z) -> Math.abs(x - 1.4) < (7 - y) * 0.35 && Math.abs(z) < (7 - y) * 0.35 && y > 2 && y < 7 ? rgb(0x35225A) : 0)));
        add(l, s, "spiked", "Stachelschultern", "Spiked pauldrons", arm(() -> dome(3.4, -2, dark, rgb(0x22262E)).rod(1.4, 2.6, 0, 2.4, 7.5, 0, 1.2, 0.2, rgb(0xE8E4DC)).rod(3.6, 1.6, -1.6, 7, 4.4, -3, 1, 0.2, rgb(0xE8E4DC)).rod(3.6, 1.6, 1.6, 7, 4.4, 3, 1, 0.2, rgb(0xE8E4DC))));
        add(l, s, "dragon", "Drachenschultern", "Dragon pauldrons", arm(() -> dome(3.6, -2.4, rgb(0x2F8A4C), rgb(0x1D5A34)).tint((x, y, z) -> Math.floorMod((int) Math.floor(x + z * 0.7 + y + 40), 2) == 0 ? rgb(0x2F8A4C) : rgb(0x257040)).rod(2, 2.6, -2, 4.4, 7, -3, 1, 0.2, rgb(0xE8DFB8)).rod(2, 2.6, 1, 4.8, 8, 2, 1.1, 0.2, rgb(0xE8DFB8))));
        add(l, s, "skull", "Totenkopfschultern", "Skull pauldrons", arm(() -> pad().ball(1.6, 1.4, 0, 3.4, 3.2, 3.2, rgb(0xE8E4DC)).box(0, -2.4, -2.6, 3.4, -0.6, 2, rgb(0xD5D0C4)).tint((x, y, z) -> z < -1.6 && Math.hypot(Math.abs(x - 1.6) - 1.3, y - 1.4) < 0.9 ? glow(0xFF2A1A) : z < -2 && Math.abs(x - 1.6) < 0.4 && Math.abs(y + 0.2) < 0.5 ? rgb(0x15131A) : 0)));
        add(l, s, "crystal", "Kristallschultern", "Crystal pauldrons", arm(() -> dome(3, -1.6, rgb(0x2A1F4A), rgb(0x5B3AA8)).fill((x, y, z) -> {
            for (double[] k : new double[][]{{1.4, 0, 8.5, 1.3}, {3.4, -1.8, 6, 1}, {3.6, 1.8, 6.6, 1}, {-0.4, 1.6, 6, 0.9}}) if (Math.abs(x - k[0] - (y - 2) * (k[0] - 1.4) * 0.2) + Math.abs(z - k[1]) < Math.min(k[3], (k[2] - y) * 0.6) && y > 1.5 && y < k[2]) return glow(x - k[0] > 0 ? 0xD9B8FF : 0x9B6BFF);
            return 0;
        })).hue(0.04f));
        add(l, s, "flame", "Flammenschultern", "Flaming pauldrons", arm(() -> dome(3.4, -2, rgb(0x2A1714), glow(0xE0400E))), arm(() -> new Vox(-2, 0, -2, 4, 7, 2, 0.5).fill((x, y, z) -> {
            double r = Math.hypot(x - 1, z) / (2 * Math.max(0.05, 1 - y / 6.5));
            return r < 1 ? r < 0.4 ? glow(0xFFF3B0) : r < 0.7 ? glow(0xFFB02E) : glow(0xE8400F) : 0;
        })).anim((m, c, i) -> m.translate(0.4f, 2.4f, 0f).scale(1f, 0.9f + 0.15f * sin(c.t() * 11), 1f).rotateY(c.t() * 2)));
        add(l, s, "ice", "Eisschultern", "Ice pauldrons", arm(() -> dome(3.4, -2, rgb(0x8FD6FF), rgb(0xE8F7FF)).fill((x, y, z) -> y < -2 && y > -5 && Math.hypot((x + 20) % 1.5 - 0.75, (z + 20) % 1.5 - 0.75) < (5 + y) * 0.25 && x > -1 && x < 4.5 && Math.abs(z) < 3 && (x > 3.2 || Math.abs(z) > 2.2) ? glow(0xD6F4FF) : 0)));
        add(l, s, "feather", "Federschultern", "Feather mantle", arm(() -> pad().fill((x, y, z) -> {
            double q = ell(x - 1.6, y - 0.4, z, 4, 3.4, 3.8);
            return q < 1 && y > -3 + 0.8 * Math.sin(x * 3 + z * 3) ? Math.floorMod((int) Math.floor(y * 1.4 + 20), 2) == 0 ? rgb(0x1F1B28) : rgb(0x352E45) : 0;
        })));
        add(l, s, "fur", "Wikingerfell", "Viking fur", arm(() -> pad().fill((x, y, z) -> ell(x - 1.4, y - 0.6, z, 4, 3.2, 3.8) < 0.8 + 0.25 * hash(x * 2, y * 2, z * 2) && y > -2.6 ? shade(rgb(0x8A6A48), 0.7 + 0.5 * hash(x * 2, y * 2, z * 2)) : 0)));
        add(l, s, "mech", "Mech-Schultern", "Mech shoulders", arm(() -> pad().box(-1.4, -1.6, -3, 5, 3.6, 3, rgb(0xD5DCE6)).box(-1.4, -2.2, -3.4, 5.4, -1.2, 3.4, rgb(0x2B3038)).box(4.8, 0, -1.6, 5.5, 2.6, 1.6, glow(0x35F2FF)).box(0, 3.6, -2, 3.6, 4.6, 2, rgb(0x3A4250)).rod(1.8, 5.4, -4, 1.8, 5.4, 3, 1, 1, rgb(0x6B7280)).rod(1.8, 5.4, -4.4, 1.8, 5.4, -3.6, 0.6, 0.6, glow(0xFF4A5A))));
        add(l, s, "samurai", "Samurai-Schultern", "Samurai sode", arm(() -> pad().fill((x, y, z) -> x > 1.4 + (2.6 - y) * 0.42 && x < 2.2 + (2.6 - y) * 0.42 + 0.6 && y > -4.5 && y < 2.8 && Math.abs(z) < 3.4 ? Math.floorMod((int) Math.floor((y + 20) / 1.5), 2) == 0 ? rgb(0xA01428) : rgb(0x1E1A22) : 0).box(-1, 2.2, -2.6, 3, 2.8, 2.6, gold)));
        add(l, s, "general", "Epauletten", "Epaulettes", arm(() -> pad().box(-2, 2.2, -2.4, 4.4, 3, 2.4, gold).fill((x, y, z) -> y < 2.2 && y > 0.2 && (x > 3.6 && x < 4.4 || x > 1 && x < 4.4 && Math.abs(Math.abs(z) - 2.5) < 0.5) && Math.floorMod((int) Math.floor((x + z) * 2 + 40), 2) == 0 ? rgb(0xF2D27A) : 0)));
        add(l, s, "leaf", "Blätterschultern", "Leafy shoulders", arm(() -> pad().fill((x, y, z) -> ell(x - 1.6, y - 0.4, z, 3.8, 3, 3.6) < 0.75 + 0.35 * noise(x, y, z) && y > -2.4 ? hash(x * 2, y * 2, z * 2) > 0.94 ? rgb(0xFF6FA8) : shade(rgb(0x3F8A3A), 0.7 + 0.55 * hash(x * 2, y * 2, z * 2)) : 0)));
        add(l, s, "roses", "Rosenschultern", "Rose shoulders", arm(() -> {
            Vox v = pad().ball(1.4, 1, 0, 3, 2, 3, rgb(0x2E6B3A));
            for (double[] k : new double[][]{{1.4, 3, 0}, {3.8, 1.4, -1.6}, {3.8, 1.4, 1.8}, {-0.6, 2, 2}, {0, 2, -2.2}}) v.ball(k[0], k[1], k[2], 1.4, rgb(0xD6202F)).ball(k[0], k[1] + 0.8, k[2], 0.7, rgb(0x8A1220));
            return v;
        }));
        add(l, s, "pumpkin", "Kürbisschultern", "Pumpkin shoulders", arm(() -> pad().ball(1.6, 1.4, 0, 3.4, 2.9, 3.2, rgb(0xE5771E)).tint((x, y, z) -> z < -1.5 && (y > 1.6 && y < 2.8 && Math.abs(Math.abs(x - 1.6) - 1.2) < 0.6 || y > -0.4 && y < 0.6 && Math.abs(x - 1.6) < 1.8) ? glow(0xFFE04A) : Math.floorMod((int) Math.floor(Math.atan2(z, x - 1.6) * 4 + 40), 3) == 0 ? rgb(0xC45F14) : 0).box(1.2, 4, -0.5, 2, 5.4, 0.5, rgb(0x3F6B2A))));
        add(l, s, "slime", "Schleimschultern", "Slimy shoulders", arm(() -> pad().fill((x, y, z) -> ell(x - 1.4, y - 0.6, z, 3.8, 3.2, 3.4) < 1 && y > -1.5 - 2.4 * noise(x * 1.2, 1, z * 1.2) ? glass(0x6BE05A, 0.75) : 0)));
        add(l, s, "wings", "Flügelschultern", "Winged pauldrons", arm(() -> dome(3.2, -1.8, rgb(0xF4F2EE), gold).fill((x, y, z) -> x > 2.6 && Math.abs(z) < 0.6 && y > 1 + (x - 2.6) * 0.5 && y < 3 + (x - 2.6) * 1.3 - Math.floorMod((int) Math.floor(x * 1.4), 2) * 0.8 ? x < 4 ? gold : rgb(0xF7F5F2) : 0)));
        add(l, s, "speaker", "Boxenschultern", "Speaker shoulders", arm(() -> pad().box(-1, 0, -2.8, 4.6, 5, 2.8, rgb(0x1B1D24)).fill((x, y, z) -> z < -2.8 && z > -3.4 && Math.hypot(x - 1.8, y - 2.5) < 2 ? Math.hypot(x - 1.8, y - 2.5) > 1.4 ? glow(0xA855F7) : rgb(0x3A3D48) : 0)).hue(0.1f));
        add(l, s, "eyes", "Augenschultern", "Watching eyes", arm(() -> pad().ball(1.6, 1.4, 0, 3, rgb(0xF4F2EE)).tint((x, y, z) -> z < -1.4 ? Math.hypot(x - 1.6, y - 1.4) < 0.7 ? rgb(0x0E0C10) : Math.hypot(x - 1.6, y - 1.4) < 1.6 ? glow(0x35D8FF) : 0 : 0)));
        add(l, s, "halo", "Schulterringe", "Shoulder rings", arm(() -> new Vox(-5, -0.5, -5, 5, 0.5, 5, 0.5).ring(0, 0, 0, 4, 0.5, glow(0xB58BFF))).hue(0.1f).copies(2).anim((m, c, i) -> m.translate(1.2f, 0.4f, 0f).rotateZ(i == 0 ? 0.6f : -0.5f).rotateX(0.4f * sin(c.t() * 1.3 + i * 2)).rotateY(c.t())));
    }

    // ------------------------------------------------------------------ hands

    private static Vox hand() {
        return new Vox(-5, -16, -6, 7, 3, 6, 0.5);
    }

    private static Vox glove(double top, int c) {
        return hand().box(-1.45, -10.5, -2.45, 3.45, top, 2.45, c);
    }

    private static Vox cuff(Vox v, double a, double b, double grow, int c) {
        return v.box(-1.45 - grow, a, -2.45 - grow, 3.45 + grow, b, 2.45 + grow, c);
    }

    private static void hands(List<Wear> l) {
        Slot s = Slot.HANDS;
        int gold = rgb(0xE5B94E), steel = rgb(0xAEB8C4);
        add(l, s, "boxing", "Boxhandschuhe", "Boxing gloves", arm(() -> cuff(hand().ball(1, -9, 0, 3.6, 3.2, 3.6, rgb(0xD6202F)).ball(-1.6, -8, -1, 1.3, 1.8, 1.6, rgb(0xB3182A)), -6.6, -4.6, 0, rgb(0xF4F2EE))));
        add(l, s, "boxingblue", "Blaue Boxhandschuhe", "Blue boxing gloves", arm(() -> cuff(hand().ball(1, -9, 0, 3.6, 3.2, 3.6, rgb(0x2A6BE0)).ball(-1.6, -8, -1, 1.3, 1.8, 1.6, rgb(0x1E52B3)), -6.6, -4.6, 0, rgb(0xF4F2EE))));
        add(l, s, "mittens", "Fäustlinge", "Mittens", arm(() -> cuff(glove(-7, rgb(0x2A6BB8)).ball(-1.8, -9, -0.5, 1, 1.4, 1.2, rgb(0x2A6BB8)).tint((x, y, z) -> y > -9.4 && y < -8.6 && Math.floorMod((int) Math.floor(x + z + 40), 2) == 0 ? rgb(0xF4F2EE) : 0), -7, -5.4, 0.5, rgb(0xF4F2EE))));
        add(l, s, "leather", "Lederhandschuhe", "Leather gloves", arm(() -> cuff(glove(-6, rgb(0x5B3A22)), -6, -4.6, 0.4, rgb(0x7A4F2E))));
        add(l, s, "white", "Weiße Handschuhe", "White gloves", arm(() -> glove(-7, rgb(0xF7F5F2))));
        add(l, s, "iron", "Eisenfäuste", "Iron gauntlets", arm(() -> cuff(glove(-4, steel).tint((x, y, z) -> Math.floorMod((int) Math.floor(y * 1.0 + 20), 2) == 0 ? rgb(0x8894A2) : 0), -4.4, -3.2, 0.5, rgb(0x6B7684)).box(0, -8.6, -3, 2, -7.6, -2.4, rgb(0x6B7684))));
        add(l, s, "goldgaunt", "Goldfäuste", "Golden gauntlets", arm(() -> cuff(glove(-4, gold).tint((x, y, z) -> Math.floorMod((int) Math.floor(y + 20), 2) == 0 ? rgb(0xC9922E) : 0), -4.4, -3.2, 0.5, rgb(0xF7DE8A)).box(2.9, -8, -1, 4, -6, 1, glow(0xE5484D))));
        add(l, s, "gems", "Kristallhandschuh", "Gem gauntlet", arm(() -> {
            Vox v = cuff(glove(-4, rgb(0xC9922E)), -4.6, -3, 0.6, gold);
            int[] g = {0xB04BFF, 0x3B82F6, 0xE5484D, 0xFF9A1C, 0x3DDC6A};
            for (int k = 0; k < 4; k++) v.box(-1.3 + k * 1.25, -10, -3, -0.5 + k * 1.25, -9.2, -2.4, glow(g[k]));
            return v.ball(3.5, -7.4, 0, 1, glow(0xFFE04A)).box(0.4, -7.6, -3, 1.6, -6.4, -2.4, glow(g[4]));
        }));
        add(l, s, "claws", "Stahlkrallen", "Steel claws", arm(() -> {
            Vox v = cuff(hand(), -8, -5, 0.2, rgb(0x2B3038));
            for (int k = -1; k < 2; k++) v.rod(3.4, -7, k * 1.6, 2.2, -14.5, k * 1.9, 0.45, 0.2, rgb(0xD7DEE6));
            return v;
        }));
        add(l, s, "demonclaws", "Dämonenklauen", "Demon claws", arm(() -> {
            Vox v = glove(-5, rgb(0x6B0F18));
            for (int k = -1; k < 2; k++) v.rod(2, -10, k * 1.6, 3, -13.5, k * 2, 0.8, 0.2, rgb(0x1B1216));
            return v.rod(3.4, -6, 0, 6, -4, 0, 0.9, 0.2, rgb(0x1B1216)).tint((x, y, z) -> noise(x, y, z) > 0.66 ? glow(0xFF3A1A) : 0);
        }));
        add(l, s, "dragonclaws", "Drachenklauen", "Dragon claws", arm(() -> {
            Vox v = glove(-5, rgb(0x2F8A4C)).tint((x, y, z) -> Math.floorMod((int) Math.floor(x + y + z + 60), 2) == 0 ? rgb(0x257040) : 0);
            for (int k = -1; k < 2; k++) v.rod(1, -10.4, k * 1.6, 1, -13, k * 1.9, 0.8, 0.2, rgb(0xE8DFB8));
            return v;
        }));
        add(l, s, "catpaws", "Katzenpfoten", "Cat paws", arm(() -> hand().ball(1, -9, 0, 3.3, 2.8, 3.3, rgb(0xF4F2EE)).fill((x, y, z) -> y < -11 && y > -12.2 && (Math.hypot(x - 1, z - 0.6) < 1.2 || Math.hypot(Math.abs(x - 1) - 1.5, z + 1.4) < 0.7 || Math.hypot(x - 1, z + 1.9) < 0.7) ? rgb(0xF59BB0) : 0)));
        add(l, s, "bearpaws", "Bärentatzen", "Bear paws", arm(() -> {
            Vox v = hand().ball(1, -9, 0, 3.4, 3, 3.4, rgb(0x6B4A2E));
            for (int k = -1; k < 2; k++) v.rod(1 + k * 1.6, -10.5, -2.6, 1 + k * 1.8, -12, -4, 0.6, 0.2, rgb(0x1B1410));
            return v;
        }));
        add(l, s, "crab", "Krebsscheren", "Crab claws", arm(() -> hand().ball(1, -8.6, 0, 2.6, 2, 2.6, rgb(0xE5482E)).fill((x, y, z) -> Math.abs(x - 1) < 1.6 && y < -8 && y > -15 && Math.abs(Math.hypot(y + 11.5, z) - 2.4) < 1.2 && !(y < -12.5 && Math.abs(z) < 1.2) ? rgb(0xF2603A) : 0)));
        add(l, s, "cyber", "Cyberhände", "Cyber hands", arm(() -> glove(-3, rgb(0x1B1E26)).tint((x, y, z) -> Math.abs(y + 9) < 0.3 || Math.abs(y + 5) < 0.3 || Math.abs(z) < 0.3 && y > -9 || Math.abs(x - 1) < 0.3 && y > -9 ? glow(0x35F2FF) : 0)).hue(0.04f));
        add(l, s, "rgb", "RGB-Handschuhe", "RGB gloves", arm(() -> glove(-6, glow(0xFF3D6E)).tint((x, y, z) -> Math.floorMod((int) Math.floor(y + 20), 2) == 0 ? rgb(0x17131F) : 0)).hue(0.25f));
        add(l, s, "flamefists", "Flammenfäuste", "Flaming fists", arm(() -> new Vox(-3, -13, -4, 5, -3, 4, 0.5).fill((x, y, z) -> {
            double t = (y + 12) / 8, r = Math.hypot(x - 1, z) / Math.max(0.1, 3.6 * Math.sqrt(Math.max(0, 1 - Math.pow(t * 1.1 - 0.25, 2))));
            double n = noise(x * 1.4, y * 0.9, z * 1.4);
            return r < 1 && r > 0.55 && n > 0.42 + t * 0.25 ? n > 0.66 ? glow(0xFFF3B0) : n > 0.54 ? glow(0xFFB02E) : glow(0xE8400F) : 0;
        })).anim((m, c, i) -> m.translate(1f, 0f, 0f).rotateY(c.t() * 3).translate(-1f, 0.2f * sin(c.t() * 9), 0f)));
        add(l, s, "soulfists", "Seelenfäuste", "Soul fists", arm(() -> new Vox(-3, -13, -4, 5, -3, 4, 0.5).fill((x, y, z) -> {
            double t = (y + 12) / 8, r = Math.hypot(x - 1, z) / Math.max(0.1, 3.6 * Math.sqrt(Math.max(0, 1 - Math.pow(t * 1.1 - 0.25, 2))));
            double n = noise(x * 1.4 + 9, y * 0.9, z * 1.4);
            return r < 1 && r > 0.55 && n > 0.42 + t * 0.25 ? n > 0.66 ? glow(0xE6FFFF) : n > 0.54 ? glow(0x4FE3F5) : glow(0x1577A8) : 0;
        })).anim((m, c, i) -> m.translate(1f, 0f, 0f).rotateY(-c.t() * 3).translate(-1f, 0.2f * sin(c.t() * 9), 0f)));
        add(l, s, "icefists", "Eisfäuste", "Ice fists", arm(() -> glove(-6.5, rgb(0x8FD6FF)).fill((x, y, z) -> y > -10 && y < -5 && noise(x * 1.5, y * 1.2, z * 1.5) > 0.62 && x > -2.2 && x < 4.2 && Math.abs(z) < 3.2 ? glow(0xD6F4FF) : 0)));
        add(l, s, "runes", "Runenringe", "Rune rings", arm(() -> new Vox(-5, -0.5, -5, 5, 0.5, 5, 0.5).fill((x, y, z) -> {
            double q = Math.hypot(x, z), a = Math.atan2(z, x);
            return Math.abs(q - 4.2) < 0.4 && Math.sin(a * 9) > -0.5 || Math.abs(q - 3.6) < 0.3 && Math.sin(a * 5) > 0.3 ? glow(0xB58BFF) : 0;
        })).hue(0.03f).copies(2).anim((m, c, i) -> m.translate(1f, -8.5f + i * 2.4f, 0f).rotateX(0.2f).rotateY((i == 0 ? 1 : -1) * c.t() * 1.4f)));
        add(l, s, "shield", "Energieschild", "Energy shield", arm(() -> new Vox(4.5, -14, -6, 5, 0, 6, 0.5).fill((x, y, z) -> {
            double q = Math.hypot(y + 7, z) / 5.6, hx = Math.max(Math.abs(z) * 0.87 + Math.abs(y + 7) * 0.5, Math.abs(y + 7)) / 5;
            return hx < 1 ? hx > 0.88 ? glow(0x7DF3FF) : glass(0x35D8FF, 0.28 + 0.3 * (Math.sin(y * 3) * Math.sin(z * 3) > 0.5 ? 1 : 0)) : 0;
        })));
        add(l, s, "bracelets", "Goldreifen", "Gold bangles", arm(() -> cuff(cuff(cuff(hand(), -8, -7.5, 0.1, gold), -7, -6.5, 0.1, gold), -6, -5.5, 0.1, gold)));
        add(l, s, "beads", "Perlenarmband", "Bead bracelet", arm(() -> cuff(hand(), -8, -7, 0.1, rgb(0xFFFFFF)).tint((x, y, z) -> hsv(Math.floor(x + z * 2 + 20) / 7.0, 0.65, 0.98))));
        add(l, s, "spikeband", "Nietenarmband", "Spiked wristband", arm(() -> cuff(hand(), -8, -5.5, 0, rgb(0x1B1920)).fill((x, y, z) -> {
            double ox = Math.max(0, Math.max(x - 3.45, -1.45 - x)), oz = Math.max(0, Math.abs(z) - 2.45), o = Math.max(ox, oz), along = ox > 0 ? z : x;
            return o > 0 && o < 1.4 && Math.abs(Math.floorMod((int) Math.floor(along * 2) + 40, 3) - 1) < 1 && Math.abs(y + 6.75) < 0.8 - o * 0.4 ? rgb(0xD7DEE6) : 0;
        })));
        add(l, s, "watch", "Smartwatch", "Smart watch", arm(() -> cuff(hand(), -7.6, -6, 0, rgb(0x22222A)).box(3.4, -8, -1.4, 4.2, -5.6, 1.4, rgb(0x15151A)).box(4, -7.6, -1, 4.5, -6, 1, glow(0x35F2FF))));
        add(l, s, "sweat", "Schweißbänder", "Sweatbands", arm(() -> cuff(hand(), -8, -5.4, 0.1, rgb(0xF4F2EE)).tint((x, y, z) -> Math.abs(y + 6.75) < 0.5 ? rgb(0xE5484D) : 0)));
        add(l, s, "bandage", "Bandagen", "Hand wraps", arm(() -> glove(-4, rgb(0xE8E0CC)).tint((x, y, z) -> Math.floorMod((int) Math.floor((y + x * 0.3 + z * 0.3) * 1.4 + 60), 2) == 0 ? rgb(0xD2C8AE) : 0)));
        add(l, s, "shackles", "Fesseln", "Shackles", arm(() -> cuff(hand(), -8, -6, 0.3, rgb(0x5A6474))), arm(() -> new Vox(-1, -1.5, -0.5, 1, 1.5, 0.5, 0.5).fill((x, y, z) -> Math.abs(ell(x, y, 0, 0.8, 1.2, 1) - 0.75) < 0.5 ? rgb(0x8894A2) : 0)).copies(4).anim((m, c, i) -> m.translate(1f, -8.2f, 2.6f).rotateX(0.12f * sin(c.t() * 3) + 0.4f * c.run()).translate(0f, -1f - i * 1.9f, 0f).rotateY(i * 1.57f)));
        add(l, s, "sleeves", "Magierärmel", "Wizard sleeves", arm(() -> hand().fill((x, y, z) -> {
            double g = 0.4 + Math.max(0, (-3 - y)) * 0.28;
            if (y > 1 || y < -8.5 || x < -1.2 - g * 0.6 || x > 3 + g || Math.abs(z) > 2.1 + g) return 0;
            return y < -7.6 ? rgb(0xE5B94E) : hash(x, y, z) > 0.96 ? glow(0xFFE98A) : rgb(0x3A2A7A);
        })));
        add(l, s, "orbit", "Magische Funken", "Magic sparks", arm(() -> new Vox(-0.5, -0.5, -0.5, 0.5, 0.5, 0.5, 0.5).fill((x, y, z) -> glow(0xFF7AE0))).copies(6).hue(0.2f).anim((m, c, i) -> {
            double a = c.t() * 2.4 + i * TAU / 6;
            m.translate(1f + (float) Math.cos(a) * 3.6f, -9f + 1.4f * sin(c.t() * 3 + i * 2), (float) Math.sin(a) * 3.6f).rotateY((float) a).rotateX((float) a);
        }));
        add(l, s, "pompoms", "Pompons", "Pom-poms", arm(() -> hand().fill((x, y, z) -> Math.sqrt(ell(x - 1, y + 10.5, z, 1, 1, 1)) < 3 + 1.6 * hash(x * 2, y * 2, z * 2) ? hash(x * 2 + 5, y * 2, z * 2) > 0.5 ? rgb(0xF25CA8) : rgb(0xFFD6EA) : 0)));
    }

    // ------------------------------------------------------------------ shoes

    private static Vox foot() {
        return new Vox(-4, -14, -8, 5, 0, 5, 0.5);
    }

    /** A boot up to `top` with a toe. */
    private static Vox boot(double top, int c, int sole) {
        return foot().box(-2.45, -12, -2.45, 2.45, top, 2.45, c).box(-2.45, -12, -3.8, 2.45, -9.8, -2, c).box(-2.6, -12.4, -4, 2.6, -11.5, 2.6, sole);
    }

    private static Part wheel(double x, double y, double z, double r, int col) {
        return leg(() -> new Vox(-0.5, -2, -2, 0.5, 2, 2, 0.5).fill((a, b, c) -> Math.hypot(b, c) < r ? Math.hypot(b, c) < r * 0.45 ? rgb(0xD7DEE6) : col : 0)).anim((m, c, i) -> m.translate((float) x, (float) y, (float) z).rotateX(c.t() * 8 * c.run()));
    }

    private static void sneaker(List<Wear> l, String id, String de, String en, int main, int second, int sole, float hue) {
        add(l, Slot.FEET, id, de, en, leg(() -> boot(-8.4, main, sole).tint((x, y, z) -> y > -11.5 && Math.abs(x) > 2 && Math.abs((y + 10.2) - (z + 0.5) * 0.35) < 0.5 ? second : y > -10.2 && z < -2.4 && Math.floorMod((int) Math.floor(z * 2 + 40), 2) == 0 && Math.abs(x) < 1.2 ? second : y > -9 ? second : 0)).hue(hue));
    }

    private static void shoes(List<Wear> l) {
        Slot s = Slot.FEET;
        int gold = rgb(0xE5B94E);
        sneaker(l, "sneakerred", "Rote Sneaker", "Red sneakers", rgb(0xD6202F), rgb(0x17131A), rgb(0xF4F2EE), 0f);
        sneaker(l, "sneakerwhite", "Weiße Sneaker", "White sneakers", rgb(0xF4F2EE), rgb(0xC9CDD6), rgb(0xE5E2DC), 0f);
        sneaker(l, "sneakerpurple", "OBI-Sneaker", "OBI sneakers", rgb(0x1B1626), rgb(0x8B5CF6), glow(0x8B5CF6), 0f);
        sneaker(l, "sneakerrgb", "RGB-Sneaker", "RGB sneakers", rgb(0x17131A), glow(0xFF3D6E), glow(0xFF3D6E), 0.25f);
        sneaker(l, "sneakerblue", "Blaue Sneaker", "Blue sneakers", rgb(0x2A6BE0), rgb(0xF4F2EE), rgb(0xF4F2EE), 0f);
        sneaker(l, "sneakerneon", "Neon-Sneaker", "Neon sneakers", rgb(0x22262E), glow(0x9CFF2E), glow(0x9CFF2E), 0f);
        add(l, s, "cowboy", "Cowboystiefel", "Cowboy boots", leg(() -> boot(-5, rgb(0x7A4B28), rgb(0x3A2416)).tint((x, y, z) -> y > -5.6 || Math.abs(Math.abs(x) - (y + 10)) < 0.5 && z < -2 ? rgb(0xE5C98A) : 0).fill((x, y, z) -> z > 2.4 && z < 4.6 && Math.abs(Math.hypot(y + 10.4, z - 3.6) - 0.9) < 0.4 && Math.abs(x) < 0.5 ? rgb(0xD7DEE6) : 0)));
        add(l, s, "rubber", "Gummistiefel", "Rubber boots", leg(() -> boot(-5.5, rgb(0xF7C63C), rgb(0xC9972A)).tint((x, y, z) -> y > -6.2 ? rgb(0xC9972A) : 0)));
        add(l, s, "moon", "Mondstiefel", "Moon boots", leg(() -> foot().box(-3, -12, -4, 3, -5.5, 3, rgb(0xD5DCE6)).box(-3.2, -12.4, -4.2, 3.2, -11, 3.2, rgb(0x3A4250)).tint((x, y, z) -> Math.floorMod((int) Math.floor(y / 1.5 + 20), 2) == 0 && y > -11 ? rgb(0xB9C2CE) : 0).box(-3.2, -6.4, -3.2, 3.2, -5.6, 3.2, glow(0x35D8FF))));
        add(l, s, "santa", "Nikolausstiefel", "Santa boots", leg(() -> boot(-6.5, rgb(0xC41E2E), rgb(0x17131A)).box(-2.9, -7.4, -2.9, 2.9, -5.6, 2.9, rgb(0xF7F5F2))));
        add(l, s, "iron", "Ritterstiefel", "Knight greaves", leg(() -> boot(-4, rgb(0xAEB8C4), rgb(0x6B7684)).tint((x, y, z) -> Math.floorMod((int) Math.floor(y + 20), 3) == 0 ? rgb(0x8894A2) : 0).ball(0, -4.6, -2.4, 1.6, 1.4, 0.9, rgb(0xD7DEE6))));
        add(l, s, "gold", "Goldstiefel", "Golden boots", leg(() -> boot(-5, gold, rgb(0xB3802A)).box(-2.7, -6, -2.7, 2.7, -5, 2.7, rgb(0xF7DE8A)).box(-0.6, -8.5, -3, 0.6, -7, -2.4, glow(0xE5484D))));
        add(l, s, "hermes", "Flügelschuhe", "Winged shoes", leg(() -> boot(-9, gold, rgb(0xB3802A))), leg(() -> new Vox(2, -11, -1, 8, -3, 0, 0.5).fill((x, y, z) -> y > -10 + (x - 2) * 0.5 && y < -8 + (x - 2) * 0.95 - Math.floorMod((int) Math.floor(x * 1.4), 2) * 0.7 ? rgb(0xF7F5F2) : 0)).anim((m, c, i) -> m.translate(2f, 0f, 2f).rotateY(-0.7f + 0.35f * sin(c.t() * 5)).translate(-2f, 0f, 0f)));
        add(l, s, "rocket", "Raketenstiefel", "Rocket boots", leg(() -> boot(-6, rgb(0xD5DCE6), rgb(0x2B3038)).box(-2.8, -8, -1.4, 2.8, -7, 2.8, rgb(0xE5484D)).cyl(0, 3.4, -12.5, -8, 1.2, 1, rgb(0x6B7280))), leg(() -> new Vox(-2, -5, -2, 2, 0, 2, 0.5).fill((x, y, z) -> {
            double q = Math.hypot(x, z) / Math.max(0.1, 1.6 * (1 + y / 5));
            return q < 1 ? q < 0.5 ? glow(0xFFF3B0) : glow(0xFF7A1C) : 0;
        })).anim((m, c, i) -> m.translate(0f, -12f, 0f).scale(1f, 0.25f + 0.35f * c.run() + 0.9f * c.air() + 0.1f * sin(c.t() * 22), 1f)));
        add(l, s, "skates", "Rollschuhe", "Roller skates", leg(() -> boot(-6, rgb(0xF4F2EE), rgb(0xE5484D)).tint((x, y, z) -> z < -2 && y > -10 && Math.abs(x) < 0.5 ? rgb(0xE5484D) : 0)), wheel(-1.8, -13, -2.6, 1.2, rgb(0xFF7A1C)), wheel(1.8, -13, -2.6, 1.2, rgb(0xFF7A1C)), wheel(-1.8, -13, 1.6, 1.2, rgb(0xFF7A1C)), wheel(1.8, -13, 1.6, 1.2, rgb(0xFF7A1C)));
        add(l, s, "inline", "Inlineskates", "Inline skates", leg(() -> boot(-6, rgb(0x22262E), rgb(0x3B82F6))), wheel(0, -13, -3, 1, glow(0x35F2FF)), wheel(0, -13, -0.7, 1, glow(0x35F2FF)), wheel(0, -13, 1.6, 1, glow(0x35F2FF)));
        add(l, s, "iceskates", "Schlittschuhe", "Ice skates", leg(() -> boot(-6, rgb(0xF7F5F2), rgb(0x3A3F4A)).box(-0.5, -13.8, -4.6, 0.5, -13.2, 3, rgb(0xD7DEE6)).box(-0.5, -13.4, -2.6, 0.5, -12, -1.8, rgb(0xAEB8C4)).box(-0.5, -13.4, 0.8, 0.5, -12, 1.6, rgb(0xAEB8C4))));
        add(l, s, "bunny", "Hasen-Puschen", "Bunny slippers", leg(() -> foot().ball(0, -10.6, -1, 2.9, 2.2, 3.8, rgb(0xFFC2DC)).rod(1, -9, -2.4, 1.6, -5.4, -2, 0.8, 0.6, rgb(0xFFC2DC)).rod(-1, -9, -2.4, -1.6, -5.4, -2, 0.8, 0.6, rgb(0xFFC2DC)).tint((x, y, z) -> z < -2.6 && Math.abs(Math.abs(x) - 1) < 0.4 && Math.abs(y + 10) < 0.4 ? rgb(0x22222A) : z < -3 && Math.abs(x) < 0.5 && Math.abs(y + 10.8) < 0.4 ? rgb(0xF25C8A) : 0).ball(0, -10, 2.8, 1.1, rgb(0xFFFFFF))));
        add(l, s, "duck", "Entenfüße", "Duck feet", leg(() -> foot().fill((x, y, z) -> y < -11 && y > -12.4 && z > -6 && z < 2 && Math.abs(x) < 2 + (2 - z) * 0.22 - Math.max(0, -4.6 - z) * Math.abs(Math.sin(x * 2)) ? rgb(0xF28A1C) : Math.hypot(x, z) < 1 && y < -8 ? rgb(0xF28A1C) : 0)));
        add(l, s, "flippers", "Taucherflossen", "Flippers", leg(() -> foot().fill((x, y, z) -> y < -11.4 && y > -12.4 && z > -7.6 && z < 1 && Math.abs(x) < 2 + (1 - z) * 0.18 ? Math.floorMod((int) Math.floor(x + 20), 2) == 0 ? rgb(0x2A8CFF) : rgb(0x1E6BD0) : 0).box(-2.45, -12, -2.6, 2.45, -9.6, 2.45, rgb(0x1B1E26))));
        add(l, s, "clown", "Clownschuhe", "Clown shoes", leg(() -> foot().fill((x, y, z) -> y < -9.6 && y > -12.4 && z > -7.6 && z < 2.6 && ell(x, y + 11.4, z + 2.4, 3.2, 2.2, 5.2) < 1 ? y < -11.6 ? rgb(0xF4F2EE) : rgb(0xD6202F) : 0).box(-2.45, -11, -2.45, 2.45, -9, 2.45, rgb(0xF7C63C)).ball(0, -9.4, -3, 1.1, rgb(0xF7C63C))));
        add(l, s, "elf", "Elfenschuhe", "Elf shoes", leg(() -> boot(-9, rgb(0x2E8A4A), rgb(0x1E5A30)).rod(0, -11.2, -3.6, 0, -10.6, -6, 1.2, 0.7, rgb(0x2E8A4A)).rod(0, -10.6, -6, 0, -8.6, -6.2, 0.7, 0.5, rgb(0x2E8A4A)).ball(0, -8, -5.8, 0.9, gold).box(-2.9, -9.6, -2.9, 2.9, -8.8, 2.9, rgb(0xD6202F))));
        add(l, s, "ninja", "Ninja-Wickel", "Ninja wraps", leg(() -> boot(-5, rgb(0x1B1A22), rgb(0x0E0D12)).tint((x, y, z) -> y > -10 && Math.floorMod((int) Math.floor((y + x * 0.4) * 1.2 + 40), 3) == 0 ? rgb(0x8A1220) : 0)));
        add(l, s, "spring", "Sprungfedern", "Spring shoes", leg(() -> boot(-9.5, rgb(0xE5484D), rgb(0x2B3038))), leg(() -> new Vox(-2, -5, -2, 2, 0, 2, 0.5).fill((x, y, z) -> {
            double a = Math.atan2(z, x) / TAU, q = Math.hypot(x, z), k = y / 1.6 - a;
            return q > 1 && q < 2 && Math.abs(k - Math.round(k)) < 0.2 ? rgb(0xC9D1DA) : 0;
        })).anim((m, c, i) -> m.translate(0f, -12f, 0f).scale(1f, 0.3f + 0.8f * c.air(), 1f)));
        add(l, s, "lava", "Lavastiefel", "Lava boots", leg(() -> boot(-6, rgb(0x2A1714), glow(0xFF7A1C)).tint((x, y, z) -> Math.abs(noise(x * 0.9, y * 0.9, z * 0.9) - 0.5) < 0.09 ? glow(0xFFB02E) : 0)));
        add(l, s, "frost", "Froststiefel", "Frost boots", leg(() -> boot(-6, rgb(0x8FD6FF), rgb(0xE8F7FF)).tint((x, y, z) -> noise(x, y, z) > 0.62 ? rgb(0xD6F2FF) : 0).box(-2.9, -6.8, -2.9, 2.9, -5.6, 2.9, rgb(0xFFFFFF))));
        add(l, s, "obsidian", "Obsidianstiefel", "Obsidian boots", leg(() -> boot(-6, rgb(0x1E1430), rgb(0x0E0A18)).tint((x, y, z) -> noise(x * 0.8, y * 0.8, z * 0.8) > 0.66 ? glow(0x8B5CF6) : 0)));
        add(l, s, "hooves", "Hufe", "Hooves", leg(() -> foot().box(-2.4, -12.2, -2.8, 2.4, -9.6, 2.4, rgb(0x2A1C14)).fill((x, y, z) -> Math.abs(x) < 0.3 && z < -2 && y < -10 ? Vox.ERASE : 0).fill((x, y, z) -> y >= -9.6 && y < -6 + hash(x * 2, 1, z * 2) && Math.abs(x) < 2.5 && Math.abs(z) < 2.5 ? shade(rgb(0x6B4A2E), 0.8 + 0.35 * hash(x * 2, y * 2, z * 2)) : 0)));
        add(l, s, "claws", "Drachenfüße", "Dragon feet", leg(() -> {
            Vox v = boot(-7, rgb(0x2F8A4C), rgb(0x1D5A34)).tint((x, y, z) -> Math.floorMod((int) Math.floor(x + y + z + 60), 2) == 0 ? rgb(0x257040) : 0);
            for (int k = -1; k < 2; k++) v.rod(k * 1.6, -11.4, -3.6, k * 1.9, -12, -6, 0.8, 0.2, rgb(0xE8DFB8));
            return v;
        }));
        add(l, s, "cloud", "Wolkenfüße", "Cloud feet", leg(() -> new Vox(-5, -15, -6, 5, -9, 5, 0.5).ball(0, -12, -1.4, 2.8, 2, 2.8, rgb(0xFFFFFF)).ball(1.8, -12, 1.4, 2.2, 1.6, 2.2, rgb(0xF2F6FF)).ball(-1.8, -12, 1.2, 2.2, 1.6, 2.2, rgb(0xF2F6FF)).ball(0, -11, 0.4, 3.2, 1.6, 2.4, rgb(0xFFFFFF))));
        add(l, s, "hover", "Schwebescheiben", "Hover discs", leg(() -> boot(-10, rgb(0x22262E), rgb(0x3A4250))), leg(() -> new Vox(-4, -0.5, -4, 4, 0.5, 4, 0.5).fill((x, y, z) -> {
            double q = Math.hypot(x, z);
            return q > 2.6 && q < 3.6 && y < 0 ? glow(0x35F2FF) : q < 2.6 && y < 0 ? glass(0x35F2FF, 0.35) : 0;
        })).hue(0.04f).anim((m, c, i) -> m.translate(0f, -12.6f, -0.6f).rotateY(c.t() * 2).scale(1f + 0.05f * sin(c.t() * 4))));
        add(l, s, "flowers", "Blumenkranz", "Flower anklet", leg(() -> sprite(0.4, Heads.FLOWER, rgb(0xFF8AC0), rgb(0xFFE27A))).copies(8).anim((m, c, i) -> {
            double a = i * TAU / 8;
            m.translate((float) Math.cos(a) * 2.9f, -9.4f, (float) Math.sin(a) * 2.9f).rotateY((float) (Math.PI / 2 - a)).rotateZ(i);
        }));
        add(l, s, "sparkle", "Funkelnde Schritte", "Sparkling steps", leg(() -> new Vox(-0.5, -0.5, -0.5, 0.5, 0.5, 0.5, 0.5).fill((x, y, z) -> glow(0xFFE27A))).copies(8).anim((m, c, i) -> {
            float k = (c.t() * 0.6f + i / 8f) % 1f;
            double a = i * 2.4;
            m.translate((float) Math.cos(a) * 3f, -12f + k * 5f, (float) Math.sin(a) * 3f).rotateY(c.t() * 3 + i).scale(1f - k * 0.85f);
        }));
        add(l, s, "socks", "Ringelsocken", "Striped socks", leg(() -> foot().box(-2.4, -12.2, -2.4, 2.4, -5, 2.4, rgb(0xF4F2EE)).tint((x, y, z) -> Math.floorMod((int) Math.floor(y / 1.0 + 20), 2) == 0 ? rgb(0xE5484D) : 0)));
        add(l, s, "rainbowsocks", "Regenbogensocken", "Rainbow socks", leg(() -> foot().box(-2.4, -12.2, -2.4, 2.4, -3, 2.4, rgb(0xFFFFFF)).tint((x, y, z) -> hsv((y + 12) / 10.0, 0.7, 0.97))));
    }
}
