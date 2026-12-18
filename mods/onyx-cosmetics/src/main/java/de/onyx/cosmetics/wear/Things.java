package de.onyx.cosmetics.wear;

import static de.onyx.cosmetics.wear.Art.*;
import static de.onyx.cosmetics.wear.Heads.sprite;

import de.onyx.cosmetics.wear.Wear.Anim;
import de.onyx.cosmetics.wear.Wear.At;
import de.onyx.cosmetics.wear.Wear.Part;
import de.onyx.cosmetics.wear.Wear.Slot;
import java.util.List;
import java.util.function.Supplier;

/** Things on the back (the back is x -4..4, y -12..0, from z 2.5 on), pets at the shoulder and auras around the player. */
final class Things {
    private Things() {}

    private static final double TAU = Math.PI * 2;

    static void add(List<Wear> l, Slot s, String id, String de, String en, Part... parts) {
        List<Part> ps = List.of(parts);
        l.add(new Wear(s, id, de, en, () -> ps));
    }

    static Part body(Supplier<Vox> v) {
        return new Part(At.BODY, v);
    }

    static Part feet(Supplier<Vox> v) {
        return new Part(At.FEET, v);
    }

    static float sin(double a) {
        return (float) Math.sin(a);
    }

    // ------------------------------------------------------------------ back

    static Vox pack() {
        return new Vox(-7, -14, 2, 7, 2, 11, 0.5);
    }

    /** A tail: segments from the hip, swinging more towards the end. */
    static Part tail(int n, float step, float up, float curl, float sway, Supplier<Vox> seg) {
        return body(seg).copies(n).anim((m, c, i) -> {
            m.translate(0f, -10.5f, 2f);
            m.rotateY(0f);
            for (int k = 0; k <= i; k++) {
                m.rotateX((k == 0 ? up : curl) - 0.05f * c.run()).rotateY(sway * sin(c.t() * 2.2 - k * 0.5) * (0.35f + k * 0.12f));
                if (k < i) m.translate(0f, 0f, step);
            }
        });
    }

    static void backs(List<Wear> l) {
        Slot s = Slot.BACK;
        add(l, s, "backpack", "Rucksack", "Backpack", body(() -> pack().fill((x, y, z) -> Math.abs(x) < 4 && y > -11 && y < -1 && z > 2.4 && z < 7 ? y > -5 ? rgb(0x2F6E5E) : rgb(0x38836F) : 0).box(-3, -10, 7, 3, -5.5, 8.5, rgb(0x2A6153)).box(-0.6, -7, 8.5, 0.6, -6, 9, rgb(0xF2C544)).box(-4, -5.4, 7, 4, -5, 7.5, rgb(0xF2C544)).rod(-4.5, 0, 4, 4.5, 0, 4, 1.6, 1.6, rgb(0xC98F5A)).box(-3, -1.8, 3, -2, 1.5, 5.5, rgb(0x5B3A22)).box(2, -1.8, 3, 3, 1.5, 5.5, rgb(0x5B3A22))));
        add(l, s, "teddy", "Teddy-Rucksack", "Teddy backpack", body(() -> pack().ball(0, -7, 5, 3.6, 4, 2.6, rgb(0xB07B48)).ball(0, -7.4, 6.6, 2.2, 2.6, 1.4, rgb(0xD6AC79)).ball(0, -1.6, 5, 3, 2.6, 2.6, rgb(0xB07B48)).ball(2.4, 0.6, 5, 1.3, rgb(0x9A6738)).ball(-2.4, 0.6, 5, 1.3, rgb(0x9A6738)).ball(0, -2.2, 7.2, 1.4, 1.1, 0.9, rgb(0xE6C79C)).box(-0.5, -2, 8, 0.5, -1.4, 8.6, rgb(0x2A1C12)).box(0.9, -1.2, 7, 1.6, -0.4, 7.8, rgb(0x1B1A20)).box(-1.6, -1.2, 7, -0.9, -0.4, 7.8, rgb(0x1B1A20)).ball(3.8, -6, 5.6, 1.3, 2, 1.3, rgb(0xA06D3C)).ball(-3.8, -6, 5.6, 1.3, 2, 1.3, rgb(0xA06D3C)).ball(2.4, -10.6, 6, 1.6, 1.4, 1.6, rgb(0xA06D3C)).ball(-2.4, -10.6, 6, 1.6, 1.4, 1.6, rgb(0xA06D3C))));
        add(l, s, "jetpack", "Jetpack", "Jetpack", body(() -> pack().cyl(2.4, 5, -10, -2, 1.9, 1.9, rgb(0xC9D1DA)).cyl(2.4, 5, -2, 0.4, 1.9, 0.4, rgb(0xE5484D)).cyl(2.4, 5, -11.6, -10, 1.6, 1.2, rgb(0x2B3038)).cyl(2.4, 5, -6, -5, 2, 2, rgb(0xF2B632)).mirror().box(-1, -8, 3, 1, -3, 5.4, rgb(0x454C57)).box(-0.5, -5, 5.2, 0.5, -4, 5.7, glow(0x35D8FF))),
            body(() -> new Vox(1, -18, 3, 4, -11, 7, 0.5).fill((x, y, z) -> {
                double t = (-11 - y) / 6.5, q = Math.hypot(x - 2.4, z - 5);
                return q < 1.2 * (1 - t) + 0.1 ? t < 0.35 ? glow(0xFFF3B0) : t < 0.65 ? glow(0xFFB02E) : glow(0xFF5A14) : 0;
            })).both().anim((m, c, i) -> m.translate(0f, -11f, 0f).scale(1f, 0.55f + 0.3f * c.run() + 0.5f * c.air() + 0.12f * sin(c.t() * 23), 1f).translate(0f, 11f, 0f)));
        add(l, s, "rocket", "Rakete", "Rocket", body(() -> pack().fill((x, y, z) -> y > -11 && y < 2 && Math.hypot(x, z - 6) < (y > -3 ? 2.8 * Math.sqrt(Math.max(0, (2 - y) / 5)) : 2.8 - Math.max(0, (-8 - y) * 0.3)) ? y > -1.5 ? rgb(0xE5484D) : Math.hypot(x, y + 5) < 1.4 && z > 8 ? rgb(0x5AB8FF) : rgb(0xF2F4F8) : 0).fill((x, y, z) -> y > -12 && y < -8 && (Math.abs(x) < 0.5 && z > 8 && z < 11 - (y + 12) * 0.5 || Math.abs(z - 6) < 0.5 && Math.abs(x) > 2 && Math.abs(x) < 5.4 - (y + 12) * 0.6) ? rgb(0xE5484D) : 0)));
        add(l, s, "katanas", "Doppel-Katana", "Twin katanas", body(() -> new Vox(-14, -18, 2, 14, 10, 5, 0.5).rod(9.5, -14, 3.2, -4.5, 0.5, 3.2, 0.8, 0.8, rgb(0x1E1B26)).rod(-4.5, 0.5, 3.2, -5, 1, 3.2, 1.4, 1.4, rgb(0xE5B94E)).rod(-5.2, 1.2, 3.2, -9, 5.2, 3.2, 0.8, 0.8, rgb(0xB3202F)).rod(-9.5, -14, 4.2, 4.5, 0.5, 4.2, 0.8, 0.8, rgb(0x1E1B26)).rod(4.5, 0.5, 4.2, 5, 1, 4.2, 1.4, 1.4, rgb(0xE5B94E)).rod(5.2, 1.2, 4.2, 9, 5.2, 4.2, 0.8, 0.8, rgb(0xB3202F))));
        add(l, s, "greatsword", "Riesenschwert", "Greatsword", body(() -> new Vox(-16, -18, 2, 16, 14, 4.5, 0.5).fill((x, y, z) -> {
            double u = (x * -0.62 + (y + 3) * 0.78), v = (x * 0.78 + (y + 3) * 0.62);
            if (z < 2.8 || z > 4) return 0;
            if (u > -15 && u < 5 && Math.abs(v) < Math.min(2.6, (u + 15) * 0.8)) return Math.abs(v) < 0.5 ? glow(0x66D9FF) : v > 0 ? rgb(0xC9D4DD) : rgb(0x97A4B1);
            if (u >= 5 && u < 6.4 && Math.abs(v) < 4) return rgb(0x3A3F4A);
            return u >= 6.4 && u < 11 && Math.abs(v) < 0.8 ? rgb(0x5B3A22) : u >= 11 && u < 12.4 && Math.abs(v) < 1.3 ? rgb(0x3A3F4A) : 0;
        })));
        add(l, s, "shield", "Schild", "Shield", body(() -> pack().fill((x, y, z) -> {
            double w = y > -6 ? 5 : 5 * Math.sqrt(Math.max(0, 1 - Math.pow((y + 6) / 7, 2)));
            if (z < 2.6 || z > 3.8 || y > 0 || Math.abs(x) > w) return 0;
            if (Math.abs(x) > w - 0.8 || y > -0.8) return rgb(0xD7DEE6);
            return (x > 0) == (y > -6) ? rgb(0x7C3AED) : rgb(0x2A2438);
        }).ball(0, -6, 4, 1.3, rgb(0xE5B94E))));
        add(l, s, "quiver", "Köcher", "Quiver", body(() -> new Vox(-8, -14, 2, 8, 7, 7, 0.5).rod(3, -11, 4.4, -3, 0, 4.4, 2, 2, rgb(0x7A4B28)).rod(-3, 0, 4.4, -3.3, 0.6, 4.4, 2.2, 2.2, rgb(0xE5B94E)).rod(-3.4, 1, 3.6, -5.4, 4.8, 3.6, 0.4, 0.4, rgb(0xC9A36B)).rod(-2.6, 1, 5.2, -4.4, 4.8, 5.2, 0.4, 0.4, rgb(0xC9A36B)).rod(-4, 1, 5, -6.2, 4, 5, 0.4, 0.4, rgb(0xC9A36B)).ball(-5.4, 4.8, 3.6, 1, rgb(0xFFFFFF)).ball(-4.4, 4.8, 5.2, 1, rgb(0xE5484D)).ball(-6.2, 4, 5, 1, rgb(0x5AB8FF))));
        add(l, s, "turtle", "Schildkrötenpanzer", "Turtle shell", body(() -> pack().fill((x, y, z) -> {
            double e = ell(x, y + 6, z - 2.2, 5.4, 6.6, 4.4);
            if (z < 2.4 || e > 1) return 0;
            if (z < 3.2) return rgb(0xE2C98C);
            double gx = Math.abs(Math.abs(x) % 3.6 - 1.8), gy = Math.abs(((y + 60) % 3.6) - 1.8);
            return gx > 1.4 || gy > 1.4 ? rgb(0x2C6A34) : rgb(0x4FA64A);
        })));
        add(l, s, "oxygen", "Sauerstoffflaschen", "Oxygen tanks", body(() -> pack().cyl(2.3, 4.6, -11, -2, 1.8, 1.8, rgb(0xF2F4F8)).ball(2.3, -2, 4.6, 1.8, rgb(0xD5DCE6)).cyl(2.3, 4.6, -8, -7, 1.9, 1.9, rgb(0x2A8CFF)).cyl(2.3, 4.6, -0.6, 0.6, 0.6, 0.6, rgb(0x6B7280)).mirror().box(-2, 0, 4.2, 2, 0.6, 5, rgb(0x6B7280))));
        add(l, s, "guitar", "E-Gitarre", "Electric guitar", body(() -> new Vox(-14, -16, 2, 14, 13, 5, 0.5).fill((x, y, z) -> {
            double u = (x * -0.6 + (y + 5) * 0.8), v = (x * 0.8 + (y + 5) * 0.6);
            if (z < 2.6 || z > 4.2) return 0;
            if (u > -2 && u < 12 && Math.abs(v) < 0.7) return Math.floorMod((int) u, 2) == 0 ? rgb(0x4A2E1C) : rgb(0x3A2416);
            if (u >= 12 && u < 14.4 && Math.abs(v) < 1.2) return rgb(0x1B1A20);
            double b = Math.min(ell(u + 5.4, v, 0, 4, 4.4, 1), Math.min(ell(u + 1, v - 1.8, 0, 2.6, 2.4, 1), ell(u + 1.6, v + 1.8, 0, 2.4, 2.2, 1)));
            return b < 1 ? Math.abs(v) < 1.2 && u > -6 && z > 3.5 ? Math.floorMod((int) (u * 1.5), 2) == 0 ? rgb(0x1B1A20) : rgb(0xF2F4F8) : b > 0.8 ? rgb(0x7A0F1C) : rgb(0xD62839) : 0;
        })));
        add(l, s, "keyhole", "Aufziehschlüssel", "Wind-up key", body(() -> new Vox(-4, -4, 0, 4, 4, 8, 0.5).rod(0, 0, 0, 0, 0, 4, 0.8, 0.8, rgb(0xC99A35)).fill((x, y, z) -> z > 4 && z < 7.6 && Math.abs(y) < 0.6 && Math.hypot(Math.abs(x) - 1.9, z - 5.8) < 1.9 && Math.hypot(Math.abs(x) - 1.9, z - 5.8) > 0.8 ? rgb(0xE5B94E) : 0)).anim((m, c, i) -> m.translate(0f, -5f, 2f).rotateZ(c.t() * 1.6f)));
        add(l, s, "balloons", "Luftballons", "Balloons", body(() -> new Vox(-2.5, -3, -2.5, 2.5, 3, 2.5, 0.5).fill((x, y, z) -> ell(x, y, z, 2.2, 2.6, 2.2) < 1 ? Math.hypot(x + 0.8, y - 1) < 0.6 && z < -1 ? rgb(0xFFFFFF) : rgb(0xE5484D) : 0)).anim((m, c, i) -> m.translate(-2.5f + 0.8f * sin(c.t() * 1.3), 13f + 0.4f * sin(c.t() * 1.7), 5f)),
            body(() -> new Vox(-2.5, -3, -2.5, 2.5, 3, 2.5, 0.5).ball(0, 0, 0, 2.2, 2.6, 2.2, rgb(0x3B82F6))).anim((m, c, i) -> m.translate(2.8f + 0.8f * sin(c.t() * 1.2 + 1), 14.5f + 0.4f * sin(c.t() * 1.5), 6f)),
            body(() -> new Vox(-2.5, -3, -2.5, 2.5, 3, 2.5, 0.5).ball(0, 0, 0, 2.2, 2.6, 2.2, rgb(0xF7C63C))).anim((m, c, i) -> m.translate(0.4f + 0.8f * sin(c.t() * 1.4 + 2), 18f + 0.4f * sin(c.t() * 1.6), 4f)),
            body(() -> new Vox(-4, -6, 2, 4, 16, 8, 0.5).rod(0, -5, 3, -2.5, 11, 5, 0.26, 0.26, rgb(0xF4F2EE)).rod(0, -5, 3, 2.8, 12, 6, 0.26, 0.26, rgb(0xF4F2EE)).rod(0, -5, 3, 0.4, 15.5, 4, 0.26, 0.26, rgb(0xF4F2EE))));
        add(l, s, "speaker", "Bassbox", "Speaker", body(() -> pack().box(-4.5, -12, 2.5, 4.5, 0, 7, rgb(0x1B1D24)).fill((x, y, z) -> {
            if (z < 7 || z > 7.5) return 0;
            double a = Math.hypot(x, y + 8.4), b = Math.hypot(x, y + 2.8);
            return a < 3.2 ? a > 2.5 ? glow(0xA855F7) : a < 1 ? rgb(0x6B7280) : rgb(0x3A3D48) : b < 2 ? b > 1.4 ? glow(0x35D8FF) : rgb(0x3A3D48) : 0;
        })).hue(0.1f));
        add(l, s, "anchor", "Anker", "Anchor", body(() -> pack().fill((x, y, z) -> {
            if (z < 2.6 || z > 4.2) return 0;
            boolean ring = Math.abs(Math.hypot(x, y - 0.4) - 1.4) < 0.5, bar = Math.abs(x) < 0.7 && y < -1 && y > -12, cross = Math.abs(y + 2.6) < 0.6 && Math.abs(x) < 3.6, arc = Math.abs(Math.hypot(x, y + 6.4) - 5.4) < 0.8 && y < -7;
            return ring || bar || cross || arc ? rgb(x > 0 ? 0x4C5663 : 0x66717E) : 0;
        })));
        add(l, s, "scythe", "Sense", "Scythe", body(() -> new Vox(-14, -18, 2, 14, 14, 5, 0.5).rod(8, -16, 3.2, -7, 9, 3.2, 0.7, 0.7, rgb(0x3A2A20)).fill((x, y, z) -> {
            double r = Math.hypot(x - 1, y + 3), r2 = Math.hypot(x - 0, y + 5);
            return z > 2.8 && z < 3.8 && r < 14.5 && r2 > 14 && x > -8 && y > 5 ? r2 < 14.8 ? glow(0xB04BFF) : rgb(0x8D97A3) : 0;
        })));
        add(l, s, "core", "Energiekern", "Energy core", body(() -> pack().fill((x, y, z) -> {
            double q = Math.hypot(x, y + 5);
            if (z < 2.5 || z > 5) return 0;
            return q < 1.8 ? glow(0xE8FFFF) : q < 2.8 ? glow(0x35F2FF) : q < 4 ? rgb(0x2B3038) : q < 4.8 && Math.cos(Math.atan2(y + 5, x) * 8) > 0 && z < 4 ? rgb(0x6B7280) : 0;
        })).hue(0.05f), body(() -> new Vox(-7, -7, -0.25, 7, 7, 0.25, 0.5).fill((x, y, z) -> {
            double q = Math.hypot(x, y);
            return q > 5.6 && q < 6.4 && Math.sin(Math.atan2(y, x) * 3) > -0.2 ? glow(0x35F2FF) : 0;
        })).hue(0.05f).anim((m, c, i) -> m.translate(0f, -5f, 4.5f).rotateZ(c.t() * 1.2f)));
        add(l, s, "spikes", "Drachenstacheln", "Dragon spikes", body(() -> new Vox(-1, -13, 2, 1, 1, 8, 0.5).fill((x, y, z) -> {
            double k = ((y + 13) % 3.2) / 3.2, t = 1 - Math.abs(k - 0.6) / 0.6;
            return Math.abs(x) < 0.6 && z < 2.4 + t * (2.4 + 2 * Math.sin((y + 12) / 12 * Math.PI)) ? t > 0.6 ? rgb(0xD6F08A) : rgb(0x2F9A52) : 0;
        })));
        add(l, s, "cattail", "Katzenschwanz", "Cat tail", tail(8, 1.7f, -0.5f, 0.16f, 0.5f, () -> new Vox(-1, -1, 0, 1, 1, 2.5, 0.5).rod(0, 0, 0.4, 0, 0, 2, 0.95, 0.95, rgb(0x2A2730))));
        add(l, s, "foxtail", "Fuchsschwanz", "Fox tail", tail(6, 1.9f, -0.35f, 0.14f, 0.45f, () -> new Vox(-2, -2, 0, 2, 2, 3, 0.5).ball(0, 0, 1.4, 1.9, 1.9, 1.6, rgb(0xE5772E))), body(() -> new Vox(-2, -2, -1, 2, 2, 4, 0.5).fill((x, y, z) -> Math.hypot(x, y) < 1.8 - Math.max(0, z) * 0.5 ? rgb(0xFFF6EC) : 0)).anim((m, c, i) -> {
            m.translate(0f, -10.5f, 2f);
            for (int k = 0; k <= 6; k++) {
                m.rotateX((k == 0 ? -0.35f : 0.14f) - 0.05f * c.run()).rotateY(0.45f * sin(c.t() * 2.2 - k * 0.5) * (0.35f + k * 0.12f));
                if (k < 6) m.translate(0f, 0f, 1.9f);
            }
        }));
        add(l, s, "ninetails", "Neun Schwänze", "Nine tails", body(() -> new Vox(-2, -2, 0, 2, 2, 3, 0.5).ball(0, 0, 1.4, 1.5, 1.5, 1.6, rgb(0xFFF3E4))).copies(63).anim((m, c, i) -> {
            int tl = i / 7, k0 = i % 7;
            m.translate(0f, -10f, 2f).rotateZ((tl - 4) * 0.36f);
            for (int k = 0; k <= k0; k++) {
                m.rotateX(k == 0 ? 0.5f : 0.1f).rotateY(0.2f * sin(c.t() * 1.8 - k * 0.5 + tl * 1.3));
                if (k < k0) m.translate(0f, 0f, 2.1f);
            }
            float g = 1.15f - 0.09f * k0;
            m.scale(g, g, g);
        }));
        add(l, s, "demontail", "Teufelsschwanz", "Devil tail", tail(9, 1.6f, -0.7f, 0.2f, 0.4f, () -> new Vox(-1, -1, 0, 1, 1, 2, 0.5).rod(0, 0, 0.2, 0, 0, 1.7, 0.6, 0.6, rgb(0x9A1620))), body(() -> new Vox(-2, -1, 0, 2, 1, 4, 0.5).fill((x, y, z) -> Math.abs(y) < 0.5 && Math.abs(x) < (z < 1.2 ? z * 1.5 : (4 - z) * 0.65) ? rgb(0xC41E2E) : 0)).anim((m, c, i) -> {
            m.translate(0f, -10.5f, 2f);
            for (int k = 0; k <= 9; k++) {
                m.rotateX((k == 0 ? -0.7f : 0.2f) - 0.05f * c.run()).rotateY(0.4f * sin(c.t() * 2.2 - k * 0.5) * (0.35f + k * 0.12f));
                if (k < 9) m.translate(0f, 0f, 1.6f);
            }
        }));
        add(l, s, "dragontail", "Drachenschwanz", "Dragon tail", body(() -> new Vox(-2, -2, 0, 2, 3, 2.5, 0.5).ball(0, 0, 1.2, 1.8, 1.8, 1.8, rgb(0x2F9A52)).fill((x, y, z) -> Math.abs(x) < 0.5 && y > 1 && y < 3 - Math.abs(z - 1.2) ? rgb(0xD6F08A) : 0).tint((x, y, z) -> y < -0.8 ? rgb(0xCFE08A) : 0)).copies(10).anim((m, c, i) -> {
            m.translate(0f, -10f, 1.5f);
            for (int k = 0; k <= i; k++) {
                m.rotateX(k == 0 ? -0.75f : 0.12f).rotateY(0.3f * sin(c.t() * 1.7 - k * 0.45) * (0.4f + k * 0.08f));
                if (k < i) m.translate(0f, 0f, 1.9f - k * 0.08f);
            }
            float g = 1.1f - i * 0.085f;
            m.scale(g, g, g);
        }));
        add(l, s, "tentacles", "Tentakel", "Tentacles", body(() -> new Vox(-1, -1, 0, 1, 1, 2.5, 0.5).rod(0, 0, 0.2, 0, 0, 2.2, 0.95, 0.95, rgb(0x5A2A86)).fill((x, y, z) -> y < -0.5 && Math.abs(x) < 0.5 && z > 0.6 && z < 1.6 ? glow(0xD97BFF) : 0)).copies(40).anim((m, c, i) -> {
            int tl = i / 10, k0 = i % 10;
            m.translate(tl % 2 == 0 ? 2f : -2f, tl < 2 ? -3f : -8f, 2f).rotateZ(new float[]{-0.9f, 0.9f, -2.2f, 2.2f}[tl]);
            for (int k = 0; k <= k0; k++) {
                m.rotateX(k == 0 ? -0.5f : -0.05f + 0.24f * sin(c.t() * 1.6 - k * 0.45 + tl * 1.7));
                if (k < k0) m.translate(0f, 0f, 1.9f);
            }
            float g = 1.1f - k0 * 0.08f;
            m.scale(g, g, g);
        }));
        add(l, s, "floatswords", "Schwebende Schwerter", "Floating swords", body(() -> new Vox(-2, -8, -0.5, 2, 5, 0.5, 0.5).fill((x, y, z) -> y < 1 ? Math.abs(x) < Math.min(0.9, (y + 8) * 0.6) ? x > 0 ? glow(0xC9F4FF) : glow(0x6FD6F5) : 0 : y < 2 ? Math.abs(x) < 2 ? rgb(0xE5B94E) : 0 : Math.abs(x) < 0.5 ? rgb(0x3A3F4A) : 0)).copies(5).anim((m, c, i) -> m.translate(0f, -3f, 7f).rotateZ((i - 2) * 0.55f).translate(0f, 12f + 0.8f * sin(c.t() * 2 + i), 0f).rotateZ((float) Math.PI)));
        add(l, s, "cannons", "Schulterkanonen", "Shoulder cannons", body(() -> new Vox(4, -1, -6, 9, 5, 6, 0.5).rod(6.5, 2.5, -5, 6.5, 2.5, 3, 1.5, 1.8, rgb(0x6B7280)).rod(6.5, 2.5, -6, 6.5, 2.5, -4.4, 1.9, 1.9, rgb(0x2B3038)).rod(6.5, 2.5, -6, 6.5, 2.5, -5.4, 1, 1, glow(0x35F2FF)).box(5.6, -0.6, -1, 7.4, 1.4, 1.5, rgb(0x2B3038)).ball(6.5, 2.5, 4, 2, rgb(0xE5484D))).both());
        add(l, s, "pizza", "Pizza-Tasche", "Pizza bag", body(() -> pack().box(-5, -11, 2.5, 5, -1, 5.5, rgb(0xD62839)).fill((x, y, z) -> {
            if (z < 5.5 || z > 6 || y > -2.4 || y < -10) return 0;
            double t = (-2.4 - y) / 7, w = 3.4 * (1 - t);
            if (Math.abs(x) > w) return 0;
            return y > -3.6 ? rgb(0xC98A4A) : hash(Math.floor(x / 1.5), Math.floor(y / 1.5), 5) > 0.65 ? rgb(0xB3202F) : rgb(0xFFD95A);
        })));
    }

    // ------------------------------------------------------------------ pets

    static Vox pet() {
        return new Vox(-5, -5, -6, 5, 6, 7, 0.5);
    }

    static Vox eyes(Vox v, double x, double y, double z, int c) {
        return v.fill((px, py, pz) -> Math.abs(Math.abs(px) - x) < 0.5 && Math.abs(py - y) < 0.6 && Math.abs(pz - z) < 0.7 && v.at(px, py, pz) != 0 ? c : 0);
    }

    /** Hovers beside the right shoulder and looks around a little. */
    static Anim hover(float size) {
        return (m, c, i) -> m.translate(-13f, 25f + 0.9f * sin(c.t() * 1.7), 2.5f + 2.5f * c.run()).rotateY(0.28f * sin(c.t() * 0.6)).rotateX(0.2f * c.run()).rotateZ(0.06f * sin(c.t() * 1.1)).scale(size);
    }

    /** Sits on the left shoulder. */
    static Anim perch(float size) {
        return (m, c, i) -> m.translate(6f, 0f, 0f).rotateY(0.25f * sin(c.t() * 0.7)).scale(size, size * (1 + 0.02f * sin(c.t() * 3)), size);
    }

    /** Walks beside the player on the ground. */
    static Anim walk(float size) {
        return (m, c, i) -> m.translate(-14f, 4f * size + (c.run() > 0.05f ? Math.abs(sin(c.t() * 9)) * 1.4f * c.run() : 0f), 4f).rotateY(0.2f * sin(c.t() * 0.8)).scale(size);
    }

    static Part flap(Supplier<Vox> wing, Anim where, double speed, double amp) {
        Part p = feet(wing).both().anim(where);
        p.bend = (c, me) -> new Mesh.Bend(me, 0.4 + amp * Math.sin(c.t() * speed), 0.2);
        return p;
    }

    /** Four legs, body, head: side view animals. */
    static Vox animal(int fur, int belly, int legs, double bodyLen, double headR) {
        Vox v = pet();
        for (int k = -1; k < 2; k += 2) v.box(k * 1.5 - 0.75, -4, -bodyLen + 0.4, k * 1.5 + 0.75, -1, -bodyLen + 1.9, legs).box(k * 1.5 - 0.75, -4, bodyLen - 1.9, k * 1.5 + 0.75, -1, bodyLen - 0.4, legs);
        v.box(-2.2, -2, -bodyLen, 2.2, 1.4, bodyLen, fur).box(-1.6, -2, -bodyLen + 0.5, 1.6, -1.5, bodyLen - 0.5, belly);
        return v.box(-headR, 0, -bodyLen - headR * 1.2, headR, headR * 2, -bodyLen + headR * 0.6, fur);
    }

    static void pets(List<Wear> l) {
        Slot s = Slot.PET;
        Anim h = hover(0.8f);
        add(l, s, "ghost", "Geist", "Ghost", feet(() -> eyes(pet().fill((x, y, z) -> ell(x, y - 0.5, z, 3.4, 4, 3.4) < 1 && y > 0 || Math.hypot(x, z) < 3.4 && y <= 0.5 && y > -3.4 + Math.sin(Math.atan2(z, x) * 6) * 0.9 ? glass(0xF2F6FF, 0.82) : 0), 1.3, 1.3, -3, rgb(0x22222A)).box(-0.5, -0.6, -4, 0.5, 0.4, -2.9, rgb(0x22222A))).anim(h));
        add(l, s, "dragon", "Baby-Drache", "Baby dragon", feet(() -> eyes(pet().ball(0, -1, 1, 2.2, 2.2, 2.8, rgb(0x2F9A52)).ball(0, -1.4, 0.4, 1.6, 1.8, 2.8, rgb(0xCFE08A)).box(-2, 1, -4, 2, 4.5, 0, rgb(0x37AD5E)).box(-1.4, 1, -5.5, 1.4, 2.6, -4, rgb(0x37AD5E)).rod(1.2, 4.4, -1, 2, 6, 0, 0.6, 0.3, rgb(0xF0E8C8)).rod(-1.2, 4.4, -1, -2, 6, 0, 0.6, 0.3, rgb(0xF0E8C8)).rod(0, -1.6, 3, 0, -1, 6.6, 1.1, 0.4, rgb(0x2F9A52)).box(-1.8, -4, -1, -0.6, -2, 1, rgb(0x2A8A49)).box(0.6, -4, -1, 1.8, -2, 1, rgb(0x2A8A49)), 1.6, 3.2, -4, rgb(0x15151A))).anim(h),
            flap(() -> new Vox(1, -1, 1, 9, 6, 1.5, 0.5).fill((x, y, z) -> y < 1 + (x - 1) * 0.6 && y > -0.6 + Math.abs(Math.floorMod((int) (x * 2), 6) - 2.5) * -0.3 + (x - 1) * 0.15 ? y > (x - 1) * 0.6 ? rgb(0x1F6B3A) : rgb(0x9CCB5A) : 0), h, 7, 0.6));
        add(l, s, "enderdragon", "Mini-Enderdrache", "Mini ender dragon", feet(() -> eyes(pet().ball(0, -0.4, 1, 2, 1.8, 3.4, rgb(0x1C1C22)).box(-1.8, 0, -4, 1.8, 3, -0.6, rgb(0x24242B)).box(-1.2, 0, -6, 1.2, 1.4, -4, rgb(0x24242B)).rod(0, -0.4, 3, 0, 0.6, 6.8, 1, 0.5, rgb(0x1C1C22)).box(-0.4, 2, 0, 0.4, 2.8, 0.8, rgb(0x6B6B76)).box(-0.4, 1.4, 2, 0.4, 2.2, 2.8, rgb(0x6B6B76)).box(0.8, 3, -1.6, 1.4, 4, -0.8, rgb(0x6B6B76)).box(-1.4, 3, -1.6, -0.8, 4, -0.8, rgb(0x6B6B76)), 1.4, 2, -4, glow(0xD04BFF))).anim(h),
            flap(() -> new Vox(1, -1, 0, 10, 5, 0.5, 0.5).fill((x, y, z) -> y < 0.6 + (x - 1) * 0.35 && y > -0.8 + (x - 1) * 0.1 ? y > (x - 1) * 0.35 - 0.2 ? rgb(0x3A3A44) : rgb(0x17171C) : 0), h, 6, 0.6));
        add(l, s, "phoenix", "Baby-Phönix", "Baby phoenix", feet(() -> eyes(pet().ball(0, -0.6, 0.6, 2.2, 2.2, 2.6, glow(0xFF7A1C)).ball(0, 2.4, -1.4, 1.9, glow(0xFF9A2E)).box(-0.5, 1.6, -4, 0.5, 2.4, -3, rgb(0xFFE08A)).rod(0, 4, -1, 0, 6, 0.6, 0.6, 0.3, glow(0xFFD84A)).rod(0, -1, 2.6, 0, -3.6, 6.6, 1, 0.4, glow(0xFFC23A)).rod(0, -1, 2.6, 2, -3, 5.6, 0.7, 0.3, glow(0xF0431A)).rod(0, -1, 2.6, -2, -3, 5.6, 0.7, 0.3, glow(0xF0431A)), 1.2, 2.8, -2.6, rgb(0x2A1408))).anim(h),
            flap(() -> new Vox(1.5, -3, 0, 9, 4, 0.5, 0.5).fill((x, y, z) -> y < (x - 1) * 0.4 && y > -2.6 + (x - 2) * 0.3 + Math.floorMod((int) (x * 2), 3) * 0.3 ? grad((x - 1) / 8, 0xFFE98A, 0xFF8A1F, 0xD0301A) & 0xFFFFFF | 0xFE000000 : 0), h, 8, 0.7));
        add(l, s, "bee", "Biene", "Bee", feet(() -> eyes(pet().ball(0, 0, 0.4, 2.6, 2.4, 3.2, rgb(0xF7C63C)).tint((x, y, z) -> z > 0.2 && z < 1.4 || z > 2.2 && z < 3 ? rgb(0x2A1C12) : 0).rod(0, 0, 3, 0, 0, 4.6, 0.5, 0.2, rgb(0x2A1C12)).rod(0.8, 2, -2, 1.4, 3.6, -3.4, 0.35, 0.35, rgb(0x2A1C12)).rod(-0.8, 2, -2, -1.4, 3.6, -3.4, 0.35, 0.35, rgb(0x2A1C12)), 1.3, 0.4, -2.2, rgb(0x15151A))).anim(h),
            flap(() -> new Vox(0.5, 1.5, 0, 5.5, 5, 0.5, 0.5).fill((x, y, z) -> ell(x - 3, y - 3, 0, 2.4, 1.6, 1) < 1 ? glass(0xE6F6FF, 0.65) : 0), h, 30, 0.5));
        add(l, s, "allay", "Hilfsgeist", "Allay", feet(() -> eyes(pet().box(-1.8, 1, -1.8, 1.8, 4.6, 1.8, glow(0x7DE3FF)).fill((x, y, z) -> y < 1 && y > -4 && Math.max(Math.abs(x), Math.abs(z)) < 1.3 * (1 - (1 - y) * 0.1) ? glow(0x4CC4F0) : 0).box(-2, -1.6, -0.6, -1.3, 0.8, 0.6, glow(0x4CC4F0)).box(1.3, -1.6, -0.6, 2, 0.8, 0.6, glow(0x4CC4F0)), 1, 2.8, -1.6, rgb(0xFFFFFF))).anim(h),
            flap(() -> new Vox(0.5, -1, 1.5, 4.5, 3, 2, 0.5).fill((x, y, z) -> y < x && y > x * 0.3 - 1.2 ? glass(0xC6F4FF, 0.7) : 0), h, 14, 0.5));
        add(l, s, "vex", "Plagegeist", "Vex", feet(() -> eyes(pet().box(-1.8, 1, -1.8, 1.8, 4.6, 1.8, rgb(0x9DB4C8)).fill((x, y, z) -> y < 1 && y > -4 && Math.max(Math.abs(x), Math.abs(z)) < 1.3 * (1 - (1 - y) * 0.1) ? rgb(0x7D96AC) : 0).box(1.4, -1, -4, 2, -0.4, 0.4, rgb(0xC9D4DD)), 1, 2.8, -1.6, glow(0xFF4A3A))).anim(h),
            flap(() -> new Vox(0.5, -1, 1.5, 4.5, 3, 2, 0.5).fill((x, y, z) -> y < x && y > x * 0.3 - 1.2 ? glass(0xD5E4F0, 0.7) : 0), h, 14, 0.5));
        add(l, s, "ufo", "Ufo", "UFO", feet(() -> pet().ball(0, 0, 0.5, 4.8, 1.4, 4.8, rgb(0x9AA5B4)).fill((x, y, z) -> ell(x, y - 0.8, z - 0.5, 2.2, 2.6, 2.2) < 1 && y > 1 ? glass(0x7DF3FF, 0.6) : 0).fill((x, y, z) -> Math.abs(y) < 0.4 && Math.hypot(x, z - 0.5) > 4 && Math.hypot(x, z - 0.5) < 4.8 && Math.cos(Math.atan2(z - 0.5, x) * 8) > 0.5 ? glow(0xFFE04A) : 0).ball(0, 1.2, 0.5, 0.9, rgb(0x6BE05A))).anim((m, c, i) -> {
            h.at(m, c, i);
            m.rotateY(c.t() * 1.4f);
        }), feet(() -> new Vox(-3, -7, -2.5, 3, -1, 3.5, 0.5).fill((x, y, z) -> Math.hypot(x, z - 0.5) < 0.8 - y * 0.25 ? glass(0x9CFFB0, 0.22) : 0)).anim(h).fade((c, i) -> 0.7f + 0.3f * sin(c.t() * 3)));
        add(l, s, "robot", "Roboter", "Robot", feet(() -> pet().box(-2.6, -1, -2.6, 2.6, 3.4, 2.6, rgb(0xD5DCE6)).box(-2, 0, -3, 2, 2.6, -2.6, rgb(0x15181E)).box(-1.4, 1, -3.2, -0.6, 2, -2.8, glow(0x35F2FF)).box(0.6, 1, -3.2, 1.4, 2, -2.8, glow(0x35F2FF)).rod(0, 3.4, 0, 0, 5, 0, 0.3, 0.3, rgb(0x6B7280)).ball(0, 5.2, 0, 0.7, glow(0xFF4A5A)).box(-1.6, -3, -1.6, 1.6, -1, 1.6, rgb(0x9AA5B4)).box(-3.4, 0, -0.8, -2.6, 2, 0.8, rgb(0xE5484D)).box(2.6, 0, -0.8, 3.4, 2, 0.8, rgb(0xE5484D))).anim(h), feet(() -> sprite(0.6, Heads.FLAME, glow(0x2CC4E6), glow(0x8CF6FF), glow(0xFFFFFF))).anim((m, c, i) -> {
            h.at(m, c, i);
            m.translate(0f, -5f, 0f).scale(1f, -0.8f - 0.3f * sin(c.t() * 20), 1f);
        }));
        add(l, s, "eye", "Auge", "Floating eye", feet(() -> pet().ball(0, 0.5, 0, 3.6, rgb(0xF4F2EE)).fill((x, y, z) -> {
            double q = Math.hypot(x, y - 0.5);
            return z < -2 && ell(x, y - 0.5, z, 3.6, 3.6, 3.6) < 1.02 && q < 2.2 ? q < 0.9 ? rgb(0x0E0C10) : glow(q < 1.6 ? 0xB04BFF : 0x7A2BD6) : 0;
        })).anim(h));
        add(l, s, "star", "Sternchen", "Little star", feet(() -> new Vox(-5, -5, -1, 5, 5, 1, 0.5).fill((x, y, z) -> {
            double k = star(x, y, 5, 5, 0.5);
            if (k > 1 || Math.abs(z) > 1 - k * 0.5) return 0;
            return z < 0 && Math.abs(Math.abs(x) - 1) < 0.5 && y > 0 && y < 1.4 ? rgb(0x2A1C12) : z < 0 && Math.abs(x) < 0.5 && y > -1 && y < -0.4 ? rgb(0x2A1C12) : k > 0.75 ? glow(0xFFC23A) : glow(0xFFE27A);
        })).anim(h));
        add(l, s, "moon", "Kleiner Mond", "Little moon", feet(() -> new Vox(-5, -5, -1, 5, 5, 1, 0.5).fill((x, y, z) -> Math.hypot(x, y) < 4.8 && Math.hypot(x - 2, y - 0.6) > 3.8 ? noise(x, y, 2) > 0.65 ? glow(0xC9CFEA) : glow(0xF2F4FF) : 0)).anim(h));
        add(l, s, "soul", "Seelenfeuer", "Soul flame", feet(() -> pet().fill((x, y, z) -> {
            double r = Math.hypot(x, z) / Math.max(0.1, y < 0 ? 2.6 * Math.sqrt(Math.max(0, 1 - y * y / 9)) : 2.6 * (1 - y / 6));
            return r < 1 ? r < 0.45 ? glow(0xE6FFFF) : r < 0.75 ? glow(0x53E0F5) : glow(0x1E9CC8) : 0;
        }).fill((x, y, z) -> z < -1 && Math.abs(Math.abs(x) - 1) < 0.5 && Math.abs(y - 0.3) < 0.8 && Math.hypot(x, z) < 2.8 ? rgb(0x0B2A38) : 0)).anim((m, c, i) -> {
            h.at(m, c, i);
            m.scale(1f, 1f + 0.08f * sin(c.t() * 9), 1f);
        }));
        add(l, s, "blaze", "Mini-Lohe", "Mini blaze", feet(() -> eyes(pet().box(-2, 0, -2, 2, 4, 2, rgb(0xE5A020)).tint((x, y, z) -> noise(x, y, z) > 0.6 ? rgb(0xF7CF4A) : 0), 1, 2.2, -1.8, rgb(0x2A1408))).anim(h), feet(() -> new Vox(-0.5, -2, -0.5, 0.5, 2, 0.5, 0.5).fill((x, y, z) -> y > 0.6 ? glow(0xFFE27A) : rgb(0xD68A1C))).copies(8).anim((m, c, i) -> {
            h.at(m, c, i);
            double a = c.t() * (i < 4 ? 2 : -1.5) + i * TAU / 4;
            m.translate((float) Math.cos(a) * 3.6f, (i < 4 ? 0f : -3.4f), (float) Math.sin(a) * 3.6f);
        }));
        add(l, s, "pufferfish", "Kugelfisch", "Pufferfish", feet(() -> eyes(pet().ball(0, 0.5, 0, 3.4, rgb(0xF2C13A)).tint((x, y, z) -> y < -0.8 ? rgb(0xF6EBD0) : 0).rod(0, 3.6, 0, 0, 5, 0, 0.6, 0.3, rgb(0xC98A1C)).rod(3, 2, 0, 4.4, 3, 0, 0.6, 0.3, rgb(0xC98A1C)).rod(-3, 2, 0, -4.4, 3, 0, 0.6, 0.3, rgb(0xC98A1C)).rod(0, 2, 3, 0, 3, 4.4, 0.6, 0.3, rgb(0xC98A1C)).rod(3, -1, 0, 4.6, -1, 1, 0.9, 0.4, rgb(0x3F9AD6)).rod(-3, -1, 0, -4.6, -1, 1, 0.9, 0.4, rgb(0x3F9AD6)), 1.6, 1.4, -2.6, rgb(0x15151A))).anim(h));
        add(l, s, "balloonpet", "Ballonhund", "Balloon dog", feet(() -> pet().ball(0, -0.5, 0.5, 1.4, 1.4, 2.6, rgb(0xFF4F8B)).ball(0, 2.6, -3, 1.3, 1.3, 2, rgb(0xFF4F8B)).ball(0.9, 4.4, -2.2, 0.8, 1.4, 0.8, rgb(0xFF6FA5)).ball(-0.9, 4.4, -2.2, 0.8, 1.4, 0.8, rgb(0xFF6FA5)).ball(0, 1, -1.8, 1, rgb(0xFF6FA5)).ball(1, -3, -1.4, 0.8, 1.6, 0.8, rgb(0xE83C78)).ball(-1, -3, -1.4, 0.8, 1.6, 0.8, rgb(0xE83C78)).ball(1, -3, 2.6, 0.8, 1.6, 0.8, rgb(0xE83C78)).ball(-1, -3, 2.6, 0.8, 1.6, 0.8, rgb(0xE83C78)).ball(0, 1.4, 3.6, 0.6, 1.8, 0.6, rgb(0xFF6FA5))).anim(h));

        add(l, s, "parrot", "Papagei", "Parrot", body(() -> eyes(new Vox(-3, 0, -3, 3, 9, 5, 0.5).ball(0, 3, 0.4, 1.7, 2.6, 1.8, rgb(0xE5252B)).ball(0, 6.2, -0.4, 1.6, rgb(0xE5252B)).box(-0.5, 5, -2.6, 0.5, 6.2, -1.6, rgb(0x2B2E34)).box(1.2, 1.4, -0.6, 2, 4.8, 2, rgb(0x2A7BE8)).box(-2, 1.4, -0.6, -1.2, 4.8, 2, rgb(0x2A7BE8)).box(1.2, 3.8, -0.6, 2, 4.8, 2, rgb(0xFFC928)).box(-2, 3.8, -0.6, -1.2, 4.8, 2, rgb(0xFFC928)).rod(0, 1.6, 1.6, 0, 0.4, 4.4, 0.7, 0.5, rgb(0x2A7BE8)), 1.3, 6.5, -1, rgb(0x15151A))).anim(perch(0.8f)));
        add(l, s, "owl", "Eule", "Owl", body(() -> eyes(new Vox(-3, 0, -3, 3, 9, 4, 0.5).ball(0, 3, 0.4, 2.2, 3, 2, rgb(0x8A6439)).ball(0, 6, 0, 2.2, 2, 2, rgb(0x9B7346)).ball(0, 2.8, -0.6, 1.5, 2.2, 1.4, rgb(0xD9BE92)).box(1.2, 7.4, -0.6, 2, 8.6, 0.4, rgb(0x6E4A2C)).box(-2, 7.4, -0.6, -1.2, 8.6, 0.4, rgb(0x6E4A2C)).box(-0.4, 5, -2.6, 0.4, 5.8, -1.8, rgb(0xF2B632)), 1, 6.4, -1.6, rgb(0xFFE04A))).anim(perch(0.85f)));
        add(l, s, "cat", "Katze", "Cat", feet(() -> eyes(animal(rgb(0x2A2730), rgb(0xF4F2EE), rgb(0x2A2730), 3, 1.9).box(0.8, 3.6, -4.4, 1.8, 5, -3.6, rgb(0x2A2730)).box(-1.8, 3.6, -4.4, -0.8, 5, -3.6, rgb(0x2A2730)).rod(0, 1, 3, 0, 4.6, 5, 0.6, 0.6, rgb(0x2A2730)).box(-0.5, 0.8, -5.8, 0.5, 1.4, -5, rgb(0xFF9FC0)), 1, 2.4, -5, glow(0x9CFF6A))).anim(walk(0.9f)));
        add(l, s, "dog", "Hund", "Dog", feet(() -> eyes(animal(rgb(0xC99A5E), rgb(0xF4E8D2), rgb(0xB5864C), 3, 1.9).box(1.6, 1.4, -4.4, 2.4, 4, -3, rgb(0x8A6038)).box(-2.4, 1.4, -4.4, -1.6, 4, -3, rgb(0x8A6038)).box(-1, 0, -6, 1, 1.6, -5, rgb(0xF4E8D2)).box(-0.5, 1, -6, 0.5, 1.6, -5.5, rgb(0x15151A)).rod(0, 1, 3, 0, 3, 4.6, 0.7, 0.5, rgb(0xC99A5E)).box(-2.2, 0, -3.2, 2.2, 0.8, -2.4, rgb(0xE5484D)), 1, 2.6, -5, rgb(0x15151A))).anim(walk(0.9f)));
        add(l, s, "fox", "Fuchs", "Fox", feet(() -> eyes(animal(rgb(0xE5772E), rgb(0xFFF1E0), rgb(0x3A2A20), 3, 1.9).box(0.9, 3.6, -4.6, 1.9, 5.4, -3.6, rgb(0xE5772E)).box(-1.9, 3.6, -4.6, -0.9, 5.4, -3.6, rgb(0xE5772E)).box(-0.8, 0.2, -6, 0.8, 1.2, -4.8, rgb(0xFFF1E0)).ball(0, 0, 4.6, 1.5, 1.5, 2.2, rgb(0xE5772E)).ball(0, 0, 6.2, 1, 1, 0.9, rgb(0xFFF1E0)), 1.1, 2.2, -5, rgb(0x15151A))).anim(walk(0.9f)));
        add(l, s, "panda", "Panda", "Panda", feet(() -> eyes(animal(rgb(0xF4F2EE), rgb(0xF4F2EE), rgb(0x1C1C22), 3, 2.2).box(1.2, 4, -4.4, 2.4, 5.4, -3.4, rgb(0x1C1C22)).box(-2.4, 4, -4.4, -1.2, 5.4, -3.4, rgb(0x1C1C22)).tint((x, y, z) -> z > -2.4 && z < -1 ? rgb(0x1C1C22) : 0), 1.2, 2.6, -5.4, rgb(0x1C1C22))).anim(walk(0.95f)));
        add(l, s, "axolotl", "Axolotl", "Axolotl", feet(() -> eyes(animal(rgb(0xFBC1E0), rgb(0xFFE3F1), rgb(0xF29CC8), 3, 1.8).rod(1.8, 2, -3.6, 3.8, 3.4, -3, 0.5, 0.4, rgb(0xE05A9E)).rod(-1.8, 2, -3.6, -3.8, 3.4, -3, 0.5, 0.4, rgb(0xE05A9E)).rod(1.8, 1.4, -3.6, 4.2, 1.6, -3, 0.5, 0.4, rgb(0xE05A9E)).rod(-1.8, 1.4, -3.6, -4.2, 1.6, -3, 0.5, 0.4, rgb(0xE05A9E)).fill((x, y, z) -> Math.abs(x) < 0.5 && z > 2.8 && z < 6.4 && y > -1.6 && y < 1.6 ? rgb(0xF29CC8) : 0), 1.2, 2, -4.8, rgb(0x15151A))).anim(walk(0.9f)));
        add(l, s, "chicken", "Huhn", "Chicken", feet(() -> eyes(pet().box(-2, -2, -2, 2, 1.6, 2.4, rgb(0xFAFAFF)).box(-1.4, 1, -3.4, 1.4, 5, -1.4, rgb(0xFAFAFF)).box(-0.9, 2.6, -4.6, 0.9, 3.6, -3.4, rgb(0xF2A81C)).box(-0.5, 1.6, -4, 0.5, 2.6, -3.4, rgb(0xD62839)).box(-0.4, 5, -3, 0.4, 5.8, -1.8, rgb(0xD62839)).box(2, -1, -1.4, 2.6, 1, 1.8, rgb(0xE4E6F0)).box(-2.6, -1, -1.4, -2, 1, 1.8, rgb(0xE4E6F0)).box(0.6, -4, 0, 1.2, -2, 0.6, rgb(0xF2A81C)).box(-1.2, -4, 0, -0.6, -2, 0.6, rgb(0xF2A81C)).box(0.4, -4, -1, 1.4, -3.5, 0.6, rgb(0xF2A81C)).box(-1.4, -4, -1, -0.4, -3.5, 0.6, rgb(0xF2A81C)), 1.2, 4, -3, rgb(0x15151A))).anim(walk(0.9f)));
        add(l, s, "penguin", "Pinguin", "Penguin", feet(() -> eyes(pet().ball(0, -0.4, 0, 2.4, 3.6, 2.2, rgb(0x22252E)).ball(0, -0.8, -0.8, 1.7, 2.8, 1.6, rgb(0xFAFAFF)).ball(0, 3, -0.2, 2, 1.8, 1.9, rgb(0x22252E)).box(-0.5, 2.4, -3, 0.5, 3.2, -1.8, rgb(0xFF9A2E)).box(0.4, -4, -2, 1.8, -3.4, 0.4, rgb(0xFF9A2E)).box(-1.8, -4, -2, -0.4, -3.4, 0.4, rgb(0xFF9A2E)).rod(2.2, 1, 0, 3.4, -1.6, 0, 0.6, 0.4, rgb(0x22252E)).rod(-2.2, 1, 0, -3.4, -1.6, 0, 0.6, 0.4, rgb(0x22252E)), 1, 3.6, -1.6, rgb(0xFFFFFF))).anim(walk(0.95f)));
        add(l, s, "slime", "Schleim", "Slime", feet(() -> eyes(pet().fill((x, y, z) -> {
            double q = Math.max(Math.abs(x), Math.max(Math.abs(y + 0.5), Math.abs(z)));
            return q < 2 ? rgb(0x66B24E) : q < 3.5 ? glass(0x7EDB63, 0.45) : 0;
        }), 1, 0.2, -1.8, rgb(0x22401A))).anim((m, c, i) -> {
            float b = Math.abs(sin(c.t() * 2.4)), k = 0.85f + 0.2f * b;
            m.translate(-14f, 3.6f + 4f * b, 4f).scale(1.1f - 0.15f * b, k, 1.1f - 0.15f * b).rotateY(0.3f * sin(c.t() * 0.5));
        }));
        add(l, s, "creeper", "Mini-Creeper", "Mini creeper", feet(() -> pet().box(-2, 1, -2, 2, 5, 2, rgb(0x5FB04A)).box(-1.4, -2.6, -0.9, 1.4, 1, 0.9, rgb(0x57A344)).box(-1.6, -4, -2, 1.6, -2.2, 2, rgb(0x4E933D)).tint((x, y, z) -> hash(Math.floor(x), Math.floor(y), Math.floor(z)) > 0.75 ? rgb(0x83CF6C) : 0).box(-1.5, 3, -2.1, -0.5, 4, -1.4, rgb(0x15201A)).box(0.5, 3, -2.1, 1.5, 4, -1.4, rgb(0x15201A)).box(-0.5, 1.6, -2.1, 0.5, 3, -1.4, rgb(0x15201A)).box(-1, 1, -2.1, 1, 2.2, -1.4, rgb(0x15201A))).anim(walk(0.95f)));
        add(l, s, "enderman", "Mini-Enderman", "Mini enderman", feet(() -> eyes(pet().box(-1.6, 3, -1.6, 1.6, 6, 1.6, rgb(0x17171C)).box(-1, 0.6, -0.6, 1, 3, 0.6, rgb(0x1C1C22)).box(-1, -4, -0.5, -0.2, 0.6, 0.5, rgb(0x17171C)).box(0.2, -4, -0.5, 1, 0.6, 0.5, rgb(0x17171C)).box(-1.8, -2, -0.5, -1, 3, 0.5, rgb(0x17171C)).box(1, -2, -0.5, 1.8, 3, 0.5, rgb(0x17171C)), 1, 4.4, -1.4, glow(0xE07BFF))).anim(walk(1.1f)));
        add(l, s, "golem", "Mini-Golem", "Mini golem", feet(() -> eyes(pet().box(-1.6, 3, -1.8, 1.6, 6, 1.2, rgb(0xDAD4CA)).box(-0.5, 3, -2.6, 0.5, 4.4, -1.6, rgb(0xC4B8A4)).box(-3, -0.4, -1.4, 3, 3, 1.4, rgb(0xD2CBC0)).box(-1.6, -2, -1, 1.6, -0.4, 1, rgb(0xC6BFB2)).box(-4.4, -3, -1, -3, 2.6, 1, rgb(0xCFC8BC)).box(3, -3, -1, 4.4, 2.6, 1, rgb(0xCFC8BC)).box(-1.8, -4, -1, -0.3, -2, 1, rgb(0xC6BFB2)).box(0.3, -4, -1, 1.8, -2, 1, rgb(0xC6BFB2)).tint((x, y, z) -> Math.abs(x - 1.4 - Math.sin(y * 1.5)) < 0.4 && z < -0.8 && y < 3 && y > -2 ? rgb(0x5C8A3A) : 0), 0.9, 5, -1.6, rgb(0xB3202F))).anim(walk(1f)));
    }

    // ------------------------------------------------------------------ auras

    /** A flat picture on the ground. */
    static Part floor(double r, Vox.F f, float turn) {
        return feet(() -> new Vox(-r, 0, -r, r, 0.5, r, 0.5).fill(f)).anim((m, c, i) -> m.translate(0f, 0.2f, 0f).rotateY(c.t() * turn));
    }

    /** Little things that rise around the player. */
    static Part rise(int n, double r, double high, double speed, double swirl, Supplier<Vox> v) {
        return feet(v).copies(n).anim((m, c, i) -> {
            double p = (c.t() * speed + hash(i, 5, 2) * 0.5 + i * 0.382) % 1, a = i * 2.4 + c.t() * swirl, q = r * (0.75 + 0.35 * hash(i, 1, 1));
            float k = (float) Math.min(1, Math.sin(Math.PI * p) * 1.6);
            m.translate((float) (Math.cos(a) * q), (float) (1 + p * high), (float) (Math.sin(a) * q)).rotateY((float) (c.t() * 1.5 + i)).scale(k);
        });
    }

    /** Little things that fall. */
    static Part fall(int n, double r, double high, double speed, Supplier<Vox> v) {
        return feet(v).copies(n).anim((m, c, i) -> {
            double p = (c.t() * speed + hash(i, 7, 3) * 0.6 + i * 0.382) % 1, a = i * 2.4 + 0.6 * Math.sin(c.t() + i), q = r * (0.5 + 0.6 * hash(i, 2, 1));
            float k = (float) Math.min(1, Math.sin(Math.PI * p) * 2);
            m.translate((float) (Math.cos(a) * q + Math.sin(c.t() * 1.6 + i) * 1.2), (float) (high * (1 - p)), (float) (Math.sin(a) * q)).rotateY((float) (c.t() * 1.8 + i)).rotateX((float) (c.t() + i)).scale(k);
        });
    }

    static Part circle(int n, double r, double y, double turn, double wave, Supplier<Vox> v) {
        return feet(v).copies(n).anim(Heads.orbit(n, r, y, turn, 1.5, wave));
    }

    static Part spiral(int n, double r, double high, double turn, Supplier<Vox> v) {
        return feet(v).copies(n).anim((m, c, i) -> {
            double p = ((double) i / n + c.t() * 0.16) % 1, a = p * TAU * 2 + c.t() * turn + (i % 2) * Math.PI;
            m.translate((float) (Math.cos(a) * r), (float) (p * high), (float) (Math.sin(a) * r)).rotateY((float) -a).scale((float) Math.min(1, Math.sin(Math.PI * p) * 2));
        });
    }

    static Vox dot(double r, int c) {
        return new Vox(-r, -r, -r, r, r, r, 0.5).ball(0, 0, 0, r, c);
    }

    static void auras(List<Wear> l) {
        Slot s = Slot.AURA;
        add(l, s, "hearts", "Herzen", "Hearts", rise(14, 12, 30, 0.22, 0.2, () -> sprite(0.45, Heads.HEART, rgb(0xFF4F7E), glow(0xFFFFFF))));
        add(l, s, "stars", "Sterne", "Stars", rise(14, 12, 32, 0.18, 0.3, () -> sprite(0.45, Heads.STAR, glow(0xFFE27A), glow(0xFFFFFF))));
        add(l, s, "sparkle", "Glitzer", "Sparkles", rise(26, 11, 32, 0.3, 0.1, () -> sprite(0.4, "..a../..a../aabaa/..a../..a..", glow(0xFFE9A0), glow(0xFFFFFF))).hue(0f));
        add(l, s, "flames", "Flammen", "Flames", rise(22, 10, 20, 0.6, 0.4, () -> sprite(0.55, Heads.FLAME, glow(0xFF5A14), glow(0xFFB52E), glow(0xFFF3B0))));
        add(l, s, "soulflames", "Seelenflammen", "Soul flames", rise(22, 10, 20, 0.6, 0.4, () -> sprite(0.55, Heads.FLAME, glow(0x1E9CC8), glow(0x53E0F5), glow(0xE6FFFF))));
        add(l, s, "snow", "Schneefall", "Snowfall", fall(22, 15, 42, 0.16, () -> sprite(0.35, Heads.FLAKE, glow(0xE6F6FF), glow(0xFFFFFF))));
        add(l, s, "sakura", "Kirschblüten", "Cherry blossoms", fall(22, 15, 42, 0.14, () -> sprite(0.5, Heads.PETAL, rgb(0xFFB3D1), rgb(0xF782AE))));
        add(l, s, "leaves", "Herbstblätter", "Autumn leaves", fall(9, 15, 42, 0.14, () -> sprite(0.55, Heads.PETAL, rgb(0xE0712A), rgb(0xB8481C))), fall(9, 13, 40, 0.17, () -> sprite(0.55, Heads.PETAL, rgb(0xF2B632), rgb(0xD68A1C))));
        add(l, s, "bubbles", "Seifenblasen", "Bubbles", rise(14, 12, 34, 0.14, 0.2, () -> new Vox(-2, -2, -2, 2, 2, 2, 0.5).fill((x, y, z) -> {
            double r = Math.sqrt(x * x + y * y + z * z);
            return r > 1.9 || r < 1.3 ? 0 : x < -0.5 && y > 0.8 ? glow(0xFFFFFF) : glass(y > 0 ? 0xBFEFFF : 0xF0C8FF, 0.35);
        })));
        add(l, s, "notes", "Musiknoten", "Music notes", rise(12, 12, 32, 0.2, 0.3, () -> sprite(0.45, Heads.NOTE, glow(0xA855F7), glow(0xFFFFFF))).hue(0.15f));
        add(l, s, "butterflies", "Schmetterlinge", "Butterflies", feet(() -> sprite(0.5, Heads.BUTTER, rgb(0x5AA8FF), rgb(0x1A2444))).copies(9).anim((m, c, i) -> {
            double a = c.t() * (0.5 + 0.1 * (i % 3)) + i * 2.1;
            m.translate((float) Math.cos(a) * (11 + i % 3 * 2), 8 + i * 3f + 2.5f * sin(c.t() * 1.5 + i), (float) Math.sin(a) * (11 + i % 3 * 2)).rotateY((float) -a).scale(0.3f + 0.7f * Math.abs(sin(c.t() * 8 + i)), 1f, 1f);
        }));
        add(l, s, "fireflies", "Glühwürmchen", "Fireflies", feet(() -> dot(0.75, glow(0xE6FF6A))).copies(18).anim((m, c, i) -> {
            double a = i * 2.4 + 0.4 * Math.sin(c.t() * 0.7 + i);
            m.translate((float) (Math.cos(a) * (9 + hash(i, 1, 2) * 7)), (float) (6 + hash(i, 3, 2) * 28 + 2.5 * Math.sin(c.t() + i * 1.3)), (float) (Math.sin(a) * (9 + hash(i, 1, 2) * 7))).scale((float) Math.max(0, Math.sin(c.t() * 2 + i * 1.9)));
        }));
        add(l, s, "lightning", "Blitze", "Lightning", feet(() -> sprite(0.8, Heads.BOLT, glow(0x9CE4FF))).copies(7).anim((m, c, i) -> {
            double q = Math.floor(c.t() * 5 + i * 0.7);
            double a = hash(q, i, 1) * TAU;
            m.translate((float) Math.cos(a) * 11, (float) (4 + hash(q, i, 2) * 26), (float) Math.sin(a) * 11).rotateY((float) -a + 1.57f).scale(hash(q, i, 3) > 0.45 ? 1f : 0f);
        }), floor(13, (x, y, z) -> Math.abs(Math.hypot(x, z) - 12) < 0.5 && noise(x, 1, z) > 0.4 ? glow(0x6FC8FF) : 0, 1.5f));
        add(l, s, "orbit", "Kristall-Orbit", "Crystal orbit", circle(6, 13, 18, 0.9, 2, () -> new Vox(-1.5, -3, -1.5, 1.5, 3, 1.5, 0.5).fill((x, y, z) -> Math.abs(x) + Math.abs(z) < 1.6 - Math.abs(y) * 0.5 ? x > 0 ? glow(0xD7A6FF) : glow(0x9A52F0) : 0)));
        add(l, s, "orbs", "Energiekugeln", "Energy orbs", circle(3, 12, 20, 1.6, 5, () -> new Vox(-2, -2, -2, 2, 2, 2, 0.5).ball(0, 0, 0, 2, glass(0x35F2FF, 0.35)).ball(0, 0, 0, 1.2, glow(0xC9FBFF))), circle(3, 12, 12, -1.3, 4, () -> new Vox(-2, -2, -2, 2, 2, 2, 0.5).ball(0, 0, 0, 2, glass(0xFF5AC8, 0.35)).ball(0, 0, 0, 1.2, glow(0xFFD0F0))));
        add(l, s, "helix", "Doppelhelix", "Double helix", spiral(28, 10, 34, 0.8, () -> dot(1, glow(0x7DF3FF))));
        add(l, s, "rainbowhelix", "Regenbogenhelix", "Rainbow helix", spiral(28, 10, 34, 0.8, () -> dot(1, glow(0xFF4A6A))).hue(0.3f));
        add(l, s, "goldhelix", "Goldspirale", "Golden spiral", spiral(26, 10, 34, 1, () -> sprite(0.45, "..a../.aba./abbba/.aba./..a..", glow(0xFFC23A), glow(0xFFF3B0))));
        add(l, s, "magic", "Magiekreis", "Magic circle", floor(16, (x, y, z) -> {
            double r = Math.hypot(x, z), a = Math.atan2(z, x);
            if (y > 0.5) return 0;
            if (Math.abs(r - 15) < 0.4 || Math.abs(r - 12.4) < 0.3 || Math.abs(r - 5) < 0.3) return glow(0xB04BFF);
            for (int k = 0; k < 6; k++) {
                double q = k * TAU / 6, w = q + TAU / 3;
                if (r < 12.4 && line(x, z, Math.cos(q) * 12.4, Math.sin(q) * 12.4, Math.cos(w) * 12.4, Math.sin(w) * 12.4) < 0.3) return glow(0x8A2CE6);
            }
            return r > 12.8 && r < 14.6 && hash(Math.floor(a * 14), Math.floor(r), 4) > 0.6 ? glow(0xE0B0FF) : 0;
        }, 0.4f));
        add(l, s, "holycircle", "Heiliger Kreis", "Holy circle", floor(16, (x, y, z) -> {
            double r = Math.hypot(x, z), a = Math.atan2(z, x) / TAU * 12;
            if (Math.abs(r - 15) < 0.4 || Math.abs(r - 11) < 0.4) return glow(0xFFE79A);
            return r > 11 && r < 15 && Math.abs(a - Math.round(a)) < 0.12 - (r - 11) * 0.02 || r < 11 && r > 4 && Math.abs(a / 3 - Math.round(a / 3)) * r < 0.5 ? glow(0xFFD24A) : 0;
        }, 0.4f), rise(10, 12, 26, 0.25, 0.2, () -> dot(0.75, glow(0xFFF3B0))));
        add(l, s, "firecircle", "Feuerkreis", "Fire circle", floor(15, (x, y, z) -> {
            double r = Math.hypot(x, z), k = 13 + 2 * (noise(x * 0.8, 2, z * 0.8) - 0.5);
            return r > k ? 0 : r > k - 1 ? glow(0xFFE27A) : r > k - 2.4 ? glow(0xFF8A1F) : r > k - 3.6 ? glass(0xE0301A, 0.7) : 0;
        }, 0.3f), circle(14, 12.6, 2.6, 0.3, 0.4, () -> sprite(0.6, Heads.FLAME, glow(0xFF5A14), glow(0xFFB52E), glow(0xFFF3B0))));
        add(l, s, "icecircle", "Eiskreis", "Ice circle", floor(15, (x, y, z) -> {
            double r = Math.hypot(x, z), a = Math.atan2(z, x) / TAU * 6, k = Math.abs(a - Math.round(a)) * r;
            return r < 14 && (k < 0.3 || r > 6 && Math.abs(k - (r - 6) * 0.1) < 0.12 && r < 10 || Math.abs(r - 13.4) < 0.4) ? glow(0xBFEFFF) : 0;
        }, 0.3f), circle(9, 13, 2, 0.3, 0, () -> new Vox(-1.5, -2, -1.5, 1.5, 5, 1.5, 0.5).fill((x, y, z) -> Math.abs(x) + Math.abs(z) < 1.5 * (5 - y) / 7 ? x > 0 ? rgb(0xE8FAFF) : rgb(0x8CD6F8) : 0)));
        add(l, s, "galaxy", "Galaxie", "Galaxy", floor(16, (x, y, z) -> {
            double r = Math.hypot(x, z), a = Math.atan2(z, x), q = Math.sin(a * 2 - r * 0.42);
            if (r > 15.5) return 0;
            if (r < 2) return glow(0xFFF3E0);
            if (hash(Math.floor(x * 2), 1, Math.floor(z * 2)) > 0.965) return glow(0xFFFFFF);
            return q > 0.45 + r * 0.02 ? glass(grad(r / 15, 0xFFB0E0, 0x9A4BFF, 0x2A6BFF), 0.75) : q > 0.1 ? glass(0x3A1C7A, 0.35) : 0;
        }, 0.5f));
        add(l, s, "blackhole", "Schwarzes Loch", "Black hole", floor(15, (x, y, z) -> {
            double r = Math.hypot(x, z), a = Math.atan2(z, x);
            return r < 6 ? rgb(0x050308) : r < 7 ? glow(0xFFE0B0) : r < 14 && noise(a * 3 + r * 0.6, r * 0.8, 2) > r / 22 + 0.1 ? r < 9 ? glow(0xFFA02E) : glass(0xFF6A14, 0.6) : 0;
        }, -1.2f));
        add(l, s, "radar", "Hologramm-Ringe", "Hologram rings", feet(() -> new Vox(-12, -0.25, -12, 12, 0.25, 12, 0.5).fill((x, y, z) -> {
            double r = Math.hypot(x, z);
            return Math.abs(r - 11) < 0.35 ? glow(0x35F2FF) : r > 9.4 && r < 10.4 && Math.sin(Math.atan2(z, x) * 12) > 0.6 ? glass(0x35F2FF, 0.6) : 0;
        })).copies(3).anim((m, c, i) -> m.translate(0f, 17f + 15f * sin(c.t() * 1.1 + i * 2.1), 0f).rotateY(c.t() * (i % 2 == 0 ? 1 : -1))));
        add(l, s, "money", "Geldregen", "Money rain", fall(18, 14, 42, 0.2, () -> sprite(0.5, "aaaaaaaa/abbaabba/abaccaba/abaccaba/abbaabba/aaaaaaaa", rgb(0x2E7A4A), rgb(0x9CD8A8), rgb(0xF4F2EE))));
        add(l, s, "diamonds", "Diamantenregen", "Diamond rain", fall(16, 14, 42, 0.2, () -> sprite(0.45, ".aaaaa./abbaaca/aaaaaca/.aaaca./..aca../...a...", rgb(0x4DE0E6), rgb(0xFFFFFF), rgb(0x1FA3B0))));
        add(l, s, "skulls", "Totenköpfe", "Skulls", rise(10, 12, 30, 0.16, 0.5, () -> sprite(0.5, Heads.SKULL, rgb(0xEDE6D4), glow(0xFF3030))));
        add(l, s, "toxic", "Giftwolke", "Toxic cloud", rise(16, 11, 16, 0.25, 0.4, () -> new Vox(-2, -2, -2, 2, 2, 2, 0.5).ball(0, 0, 0, 1.9, glass(0x7EDB3C, 0.4)).ball(0, 0, 0, 0.9, glass(0xC8FF7A, 0.6))));
        add(l, s, "shadow", "Schattennebel", "Shadow mist", rise(20, 11, 12, 0.22, 0.5, () -> new Vox(-2.5, -2, -2.5, 2.5, 2, 2.5, 0.5).ball(0, 0, 0, 2.4, 1.6, 2.4, glass(0x1A0F2E, 0.6))), rise(8, 10, 24, 0.3, 0.5, () -> dot(0.5, glow(0xB04BFF))));
        add(l, s, "pixels", "Pixelregen", "Matrix rain", fall(26, 14, 44, 0.35, () -> new Vox(-0.5, -2.5, -0.5, 0.5, 2.5, 0.5, 1).fill((x, y, z) -> y < -1.4 ? glow(0xD0FFE0) : glass(0x2BFF6A, 0.3 + 0.1 * (2 - y)))));
        add(l, s, "flowers", "Blumenwiese", "Flower field", circle(8, 12, 2.2, 0.15, 0.2, () -> sprite(0.5, Heads.FLOWER, rgb(0xFF6F9C), rgb(0xFFE08A))), circle(8, 9, 1.8, -0.15, 0.2, () -> sprite(0.4, Heads.FLOWER, rgb(0xFFFFFF), rgb(0xFFD24A))));
        add(l, s, "swordring", "Schwertkreis", "Ring of swords", feet(() -> new Vox(-2, -7, -0.5, 2, 6, 0.5, 0.5).fill((x, y, z) -> y < 2 ? Math.abs(x) < Math.min(0.9, (y + 7) * 0.6) ? x > 0 ? rgb(0xE9F2F6) : rgb(0xA9B8C4) : 0 : y < 3 ? Math.abs(x) < 2 ? rgb(0xE2B23A) : 0 : Math.abs(x) < 0.5 ? rgb(0x5B3A22) : 0)).copies(8).anim((m, c, i) -> {
            double a = c.t() * 0.9 + i * TAU / 8;
            m.translate((float) Math.cos(a) * 13, 16 + 1.2f * sin(c.t() * 2 + i), (float) Math.sin(a) * 13).rotateY((float) -a + 1.57f);
        }));
    }

    static void all(List<Wear> l) {
        backs(l);
        pets(l);
        auras(l);
    }
}
