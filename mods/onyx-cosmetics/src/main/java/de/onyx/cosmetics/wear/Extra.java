package de.onyx.cosmetics.wear;

import static de.onyx.cosmetics.wear.Art.*;
import static de.onyx.cosmetics.wear.Heads.above;
import static de.onyx.cosmetics.wear.Heads.angle;
import static de.onyx.cosmetics.wear.Heads.head;
import static de.onyx.cosmetics.wear.Heads.orbit;
import static de.onyx.cosmetics.wear.Heads.ring;
import static de.onyx.cosmetics.wear.Heads.sprite;
import static de.onyx.cosmetics.wear.Things.*;
import static de.onyx.cosmetics.wear.Wings.a;
import static de.onyx.cosmetics.wear.Wings.blades;
import static de.onyx.cosmetics.wear.Wings.butterfly;
import static de.onyx.cosmetics.wear.Wings.fan;
import static de.onyx.cosmetics.wear.Wings.hide;
import static de.onyx.cosmetics.wear.Wings.plain;
import static de.onyx.cosmetics.wear.Wings.plume;
import static de.onyx.cosmetics.wear.Wings.vein;

import de.onyx.cosmetics.wear.Wear.Anim;
import de.onyx.cosmetics.wear.Wear.Slot;
import java.util.List;

/** The third collection: still more wings and halos, animal hoods, auras, and outfits made of the new things. */
final class Extra {
    private Extra() {}

    private static final double TAU = Math.PI * 2;

    static void all(List<Wear> l) {
        wings(l);
        halos(l);
        hoods(l);
        auras(l);
        sets(l);
    }

    // ------------------------------------------------------------------ wings

    private static void wings(List<Wear> l) {
        plume(l, "swan", "Schwan", "Swan", 0.8, 0xFFFFFF, a(0xFFFFFF, 0xF8F8FC), a(0xFFFFFF, 0xEEF0F8), a(0xFDFDFF, 0xDDE2F0), p -> p.size = 1.15);
        plume(l, "macaw", "Ara", "Macaw", 1.1, 0xD6202F, a(0xE5303A, 0xD6202F), a(0xFFD23F, 0xF2B632), a(0x2A7BE0, 0x1650B0), p -> { });
        plume(l, "bluemacaw", "Blauer Ara", "Blue macaw", 1.1, 0x1E6BE0, a(0x2F86F2, 0x1E6BE0), a(0x1E6BE0, 0x1650B8), a(0xFFD23F, 0xE5A21C), p -> { });
        plume(l, "kingfisher", "Eisvogel", "Kingfisher", 1.2, 0x0E8C9C, a(0x2BD0D8, 0x12A0B4), a(0xFF9A4A, 0xE5742A), a(0x12A0B4, 0x0A5A7A), p -> p.size = 0.88);
        plume(l, "mallard", "Stockente", "Mallard", 1.2, 0x8A7A66, a(0xA8967E, 0x8A7A66), a(0xF7F5F2, 0x2A5AC8), a(0x6B5E4E, 0x453A2E), p -> p.size = 0.88);
        plume(l, "pigeon", "Taube", "Pigeon", 1.3, 0x8E96A4, a(0xB6BECB, 0x9AA2B0), a(0xA8B0BE, 0x3A404C), a(0xA8B0BE, 0x7C8492, 0x2E333D), p -> p.size = 0.85);
        plume(l, "robin", "Rotkehlchen", "Robin", 1.3, 0x6B5236, a(0xF2703A, 0xD9582A), a(0x8A6E4A, 0x6B5236), a(0x6B5236, 0x40301E), p -> p.size = 0.82);
        plume(l, "hummingbird", "Kolibri", "Hummingbird", 3.2, 0x1FA86A, a(0x5FF0B0, 0x1FC47A), a(0xE04BD0, 0x9B3BE0), a(0x3A4CE0, 0x1E2470), p -> p.size = 0.7);
        plume(l, "starling", "Star", "Starling", 1.2, 0x16202E, a(0x1F2E42, 0x16202E), a(0x1E3A4A, 0x2A1E4A), a(0x16202E, 0x2E6B5A), p -> {
            p.size = 0.85;
            p.spark = 0.08;
            p.sparkCol = 0xE5DDBE;
        });
        plume(l, "silver", "Silberengel", "Silver angel", 0.9, 0xF4F7FA, a(0xF4F7FA, 0xD2DAE3), a(0xD2DAE3, 0xAEB9C6), a(0xC2CCD8, 0x7D8998), p -> {
            p.spark = 0.02;
            p.sparkCol = 0xFFFFFF;
        });
        plume(l, "rosegold", "Roségoldengel", "Rose gold angel", 0.9, 0xFFD9CC, a(0xFFE0D4, 0xF5BFAC), a(0xF5BFAC, 0xDE9480), a(0xE5A490, 0xB0645A), p -> { });
        plume(l, "jade", "Jadeengel", "Jade angel", 0.9, 0xD4FFE4, a(0xC8F7D8, 0x7ED9A0), a(0x7ED9A0, 0x3FAA70), a(0x3FAA70, 0x17643F), p -> { });
        plume(l, "ash", "Asche", "Ash", 0.8, 0x3A3A3E, a(0x6B6B70, 0x4E4E54), a(0x4E4E54, 0x36363C), a(0x3A3A40, 0x8A2E1A), p -> {
            p.gap = 0.1;
            p.spark = 0.02;
            p.sparkCol = 0xFF8A3A;
        });
        plume(l, "bluefire", "Blaues Feuer", "Blue fire", 1, 0xE6FBFF, a(0xE6FBFF, 0x8CE8FF), a(0x6BD0FF, 0x2A7BFF), a(0x2A6BFF, 0x3A1FB0), p -> {
            p.kind = 0xFE;
            p.sharp = 0.5;
        });
        plume(l, "greenfire", "Grünes Feuer", "Green fire", 1, 0xF4FFE0, a(0xF4FFE0, 0xB8FF6A), a(0x9CFF4A, 0x2BD04A), a(0x2BC04A, 0x0A5A3A), p -> {
            p.kind = 0xFE;
            p.sharp = 0.5;
        });
        plume(l, "pastel", "Pastell", "Pastel", 1, 0xFFFFFF, a(0xFFD6E0, 0xFFE8C8), a(0xFFF7C8, 0xD0F5D6), a(0xC8E6FF, 0xDCD0FF), p -> { });
        plume(l, "duskangel", "Zwielicht", "Twilight", 0.9, 0xFFFFFF, a(0xFFFFFF, 0xE5E2F0), a(0x9A94AD, 0x5A5470), a(0x2E2A3E, 0x14121E), p -> p.size = 1.08);
        plume(l, "cherry", "Schwarzkirsche", "Black cherry", 0.9, 0x1E0C14, a(0x2E121E, 0x1E0C14), a(0x3A1424, 0x5A1A34), a(0x7A1F46, 0xC42A6A), p -> { });
        plume(l, "aurora", "Polarlicht", "Aurora", 0.7, 0.04f, 0xE0FFF4, a(0xD0FFF0, 0x6AF5C0), a(0x4AE0B0, 0x3A9CE0), a(0x3A8CE0, 0x8A3AE0), p -> p.kind = 0xFE);

        hide(l, "chocolate", "Schokolade", "Chocolate", 0.8, 0x3A2014, 0x5A3420, 0x7A4A2E, 0xF7E2C4, h -> h.extra = (x, y) -> {
            double gx = ((x % 3.4) + 3.4) % 3.4, gy = ((y % 3.4) + 3.4) % 3.4;
            return gx < 0.4 || gy < 0.4 ? rgb(0x40240F) : gx < 0.9 || gy > 2.9 ? rgb(0x8A5836) : 0;
        });
        hide(l, "marble", "Marmor", "Marble", 0.6, 0xC9A227, 0xF5F4F0, 0xE2E0DA, 0xF2C544, h -> h.extra = (x, y) -> Math.abs(noise(x * 0.3, y * 0.3, 8) - 0.5) < 0.025 ? rgb(0x8E8C88) : Math.abs(noise(x * 0.25, y * 0.25, 21) - 0.5) < 0.012 ? rgb(0xD9AE4A) : 0);
        hide(l, "lavabat", "Magma", "Magma", 0.8, 0x1E1210, 0x2A1814, 0x3A201A, 0xFFC23A, h -> h.extra = (x, y) -> {
            double q = Math.abs(noise(x * 0.4, y * 0.4, 4) - 0.5);
            return q < 0.04 ? glow(0xFFE27A) : q < 0.09 ? glow(0xFF7A1C) : 0;
        });
        hide(l, "honeycomb", "Honigwabe", "Honeycomb", 1, 0xA8680E, 0xFFC93A, 0xF2A21C, 0xFFF0B0, h -> h.extra = (x, y) -> {
            double row = Math.floor(y / 2.2), gx = x / 2.6 + (Math.floorMod((int) row, 2) == 0 ? 0 : 0.5), fx = Math.abs(gx - Math.floor(gx) - 0.5), fy = Math.abs(y / 2.2 - row - 0.5);
            return fx > 0.4 || fy > 0.38 ? rgb(0xB8740E) : 0;
        });
        hide(l, "tiger", "Tiger", "Tiger", 0.9, 0x2A1A10, 0xF29A3A, 0xE5822A, 0xFFF3DC, h -> h.extra = (x, y) -> Math.sin(y * 1.1 + Math.sin(x * 0.6) * 2.2 + x * 0.4) > 0.72 ? rgb(0x1E140E) : 0);
        hide(l, "leopard", "Leopard", "Leopard", 0.9, 0x6B4A22, 0xE5B868, 0xD9A850, 0xFFF3DC, h -> h.extra = (x, y) -> {
            double q = noise(x * 0.75, y * 0.75, 9);
            return q > 0.7 ? rgb(0xA8742E) : q > 0.6 ? rgb(0x2A1A10) : 0;
        });
        hide(l, "zebra", "Zebra", "Zebra", 0.9, 0x1A1A1E, 0xF7F5F2, 0xEDEAE4, 0x1A1A1E, h -> h.extra = (x, y) -> Math.sin(x * 1.1 + Math.sin(y * 0.5) * 2) > 0.2 ? rgb(0x1A1A1E) : 0);
        hide(l, "camo", "Tarnmuster", "Camo", 0.8, 0x2E3A20, 0x5A6B3A, 0x6B7A46, 0x1E2416, h -> h.extra = (x, y) -> {
            double q = noise(x * 0.35, y * 0.35, 5);
            return q > 0.62 ? rgb(0x2E3A20) : q > 0.5 ? rgb(0x8A8052) : 0;
        });
        hide(l, "ghostdragon", "Geisterdrache", "Ghost dragon", 0.7, 0xD6F4FF, 0x8CD8FF, 0xE6FBFF, 0xFFFFFF, h -> {
            h.kind = 0x90;
            h.size = 1.05;
            h.hole = 0.15;
        });
        hide(l, "emeralddragon", "Smaragddrache", "Emerald dragon", 0.8, 0x0E5A34, 0x17A058, 0x5FF0A0, 0xF2C544, h -> {
            h.size = 1.05;
            h.thick = 1.2;
            h.extra = (x, y) -> Math.floorMod((int) Math.floor(x + y), 5) == 0 && noise(x, y, 5) > 0.5 ? rgb(0x0F7A42) : 0;
        });
        hide(l, "stormdragon", "Sturmdrache", "Storm dragon", 0.9, 0x1E2436, 0x2E3854, 0x4A5A80, 0xFFE84A, h -> {
            h.size = 1.08;
            h.extra = (x, y) -> Math.abs(noise(x * 0.28, y * 0.28, 12) - 0.5) < 0.018 ? glow(0xFFF6A0) : 0;
        });
        hide(l, "candybat", "Pastellfledermaus", "Pastel bat", 1.1, 0x9A7AE0, 0xFFB8DC, 0xC8B8FF, 0xFFFFFF, h -> h.size = 0.85);
        hide(l, "galaxybat", "Galaxiedrache", "Galaxy dragon", 0.8, 0x14103A, 0x2A1A5E, 0x6A2FB0, 0xFFFFFF, h -> h.extra = (x, y) -> hash(Math.floor(x * 2), Math.floor(y * 2), 5) > 0.965 ? glow(0xFFFFFF) : noise(x * 0.3, y * 0.3, 7) > 0.64 ? glow(0xC04BE0) : 0);

        Wings.add(l, "swallowtail", "Schwalbenschwanz", "Swallowtail", 1.4, () -> butterfly(1, true, (x, y, up, e, r) -> e > 0.82 ? rgb(0x15120E) : e > 0.72 && !up ? rgb(0x3A6BE0) : vein(x, y) ? rgb(0x2A2210) : rgb(0xFFE27A)));
        Wings.add(l, "tigerfly", "Tigerfalter", "Tiger butterfly", 1.4, () -> butterfly(1, false, (x, y, up, e, r) -> e > 0.86 ? rgb(0x15110E) : Math.sin(r * 22) > 0.45 ? rgb(0x15110E) : up ? rgb(0xFF9A2E) : rgb(0xE5642A)));
        Wings.add(l, "cyberfly", "Cyberfalter", "Cyber butterfly", 1.2, () -> butterfly(1, true, (x, y, up, e, r) -> e > 0.86 ? glow(0x35F2FF) : vein(x, y) ? glow(0xFF4FC4) : rgb(0x121722)));
        Wings.add(l, "lavafly", "Lavafalter", "Lava butterfly", 1.2, () -> butterfly(1, false, (x, y, up, e, r) -> {
            double q = Math.abs(noise(x * 0.5, y * 0.5, 3) - 0.5);
            return e > 0.88 ? rgb(0x1E1210) : q < 0.06 ? glow(0xFFE27A) : q < 0.14 ? glow(0xFF7A1C) : rgb(0x2A1612);
        }));
        Wings.add(l, "icefly", "Eisfalter", "Ice butterfly", 1.2, () -> butterfly(1, true, (x, y, up, e, r) -> e > 0.85 ? glow(0xFFFFFF) : vein(x, y) ? glow(0xCFF4FF) : glass(0x7AD0FF, 0.55)));
        Wings.add(l, "sakurafly", "Kirschblütenfalter", "Sakura butterfly", 1.4, () -> butterfly(1, false, plain(0xFFFFFF, 0xFFB7D5, 0xE0588F, 0xFFF0F6)));
        Wings.add(l, "poisonfly", "Giftfalter", "Poison butterfly", 1.3, () -> butterfly(1, true, plain(0xD6FF6A, 0x7AC81E, 0x2A1240, 0xB04BFF)));
        Wings.add(l, "goldblackfly", "Nachtgoldfalter", "Night gold butterfly", 1.2, () -> butterfly(1, false, (x, y, up, e, r) -> e > 0.88 || vein(x, y) ? rgb(0xF2C544) : rgb(0x17131A)));

        Wings.add(l, "amethyst", "Amethystsplitter", "Amethyst shards", 0.5, () -> blades(fan(6, 74, -56, 18, 12, 3), 0.5, 24, (x, y, t, d, i) -> d > 0.55 ? rgb(0xF4E6FF) : d > 0 ? rgb(0xC08AFF) : d > -0.6 ? rgb(0x8A4AE0) : rgb(0x55259C), null));
        Wings.add(l, "rosequartz", "Rosenquarz", "Rose quartz", 0.5, () -> blades(fan(6, 74, -56, 18, 12, 3), 0.5, 24, (x, y, t, d, i) -> d > 0.55 ? rgb(0xFFF2F6) : d > 0 ? rgb(0xFFC0D6) : d > -0.6 ? rgb(0xF08AB0) : rgb(0xB85A82), null));
        Wings.add(l, "icicles", "Eiszapfen", "Icicles", 0.4, () -> blades(fan(9, 80, -70, 21, 10, 1.7), 0.15, 25, (x, y, t, d, i) -> d > 0.3 ? glow(0xF2FCFF) : d > -0.4 ? rgb(0xA8E4FF) : rgb(0x5AB0E0), null));
        Wings.add(l, "katanas", "Katanas", "Katanas", 0.4, () -> blades(fan(5, 70, -50, 22, 16, 1.4), 0.9, 26, (x, y, t, d, i) -> t < 0.22 ? Math.abs(d) < 0.8 ? Math.floorMod((int) Math.floor(t * 60), 2) == 0 ? rgb(0xA01428) : rgb(0x1E1A22) : 0 : t < 0.26 ? rgb(0xE5B94E) : d > 0.2 ? rgb(0xFFFFFF) : rgb(0x9AA6B4), null));
        Wings.add(l, "lasers", "Neonklingen", "Neon blades", 0.5, 0.12f, () -> blades(fan(5, 72, -52, 22, 14, 1.3), 0.95, 26, (x, y, t, d, i) -> t < 0.16 ? rgb(0x2B3038) : Math.abs(d) < 0.4 ? glow(0xFFFFFF) : glow(0xFF2A5A), null));
        Wings.add(l, "carrots", "Karotten", "Carrots", 0.8, () -> blades(fan(5, 66, -48, 18, 12, 2.4), 0.35, 22, (x, y, t, d, i) -> t < 0.16 ? rgb(0x4CAF50) : Math.floorMod((int) Math.floor(t * 14), 4) == 0 && d > 0 ? rgb(0xC8621A) : rgb(0xFF8A2E), null));
        Wings.add(l, "crayons", "Buntstifte", "Crayons", 0.6, () -> blades(fan(7, 72, -58, 19, 13, 1.7), 0.9, 23, (x, y, t, d, i) -> t > 0.92 ? rgb(0x22222A) : t > 0.82 ? rgb(0xE8CFA0) : d > 0.4 ? shade(hsv(i / 7.0, 0.75, 1), 1.15) : hsv(i / 7.0, 0.8, 0.9), null));
        Wings.add(l, "peacockeyes", "Pfauenrad", "Peacock fan", 0.5, () -> blades(fan(9, 84, -40, 22, 16, 2.2), 0.92, 26, (x, y, t, d, i) -> {
            double q = Math.hypot((t - 0.86) * 9, d * 1.1);
            return q < 0.4 ? rgb(0x1E2470) : q < 0.75 ? rgb(0x2BD0D8) : q < 1.1 ? rgb(0xE5A83A) : Math.abs(d) < 0.15 ? rgb(0xE8F5C8) : t < 0.7 && Math.abs(d) > 0.7 ? 0 : rgb(0x1F8A5A);
        }, null));
        Wings.add(l, "palm", "Palmwedel", "Palm leaves", 0.6, () -> blades(fan(5, 70, -50, 21, 15, 3), 0.5, 25, (x, y, t, d, i) -> Math.abs(d) < 0.14 ? rgb(0x8AA83A) : Math.sin(t * 48 - Math.abs(d) * 3) > 0.75 && Math.abs(d) > 0.3 ? 0 : d > 0 ? rgb(0x3FA84A) : rgb(0x2B7A36), null));
        Wings.add(l, "guitars", "Saitenspiel", "Harp wings", 0.5, () -> new Vox(0, -12, -0.5, 24, 18, 0.5, 0.5).fill((x, y, z) -> {
            double top = 14 - Math.pow((x - 6) / 9, 2) * 7 + Math.sin(x * 0.4) * 1.2, low = -9 + x * 0.75;
            if (x > 1 && x < 23 && (Math.abs(y - top) < 1 || Math.abs(y - low) < 0.9 || x < 2.4 && y < top && y > low)) return rgb(y > top - 0.2 ? 0xF7DE8A : 0xD9A23A);
            return y < top && y > low && Math.floorMod((int) Math.floor(x * 2), 4) == 0 && Math.abs(z) < 0.5 ? glass(0xFFF6D0, 0.8) : 0;
        }));
        Wings.add(l, "clocks", "Zeitflügel", "Wings of time", 0.4, () -> new Vox(0, -13, -0.5, 26, 18, 0.5, 0.5).fill((x, y, z) -> {
            double q = Math.hypot(x - 12, y - 2), w = Math.atan2(y - 2, x - 12);
            if (q > 11.4) return 0;
            if (q > 10.4 || Math.abs(q - 7) < 0.3) return rgb(0xE5B94E);
            if (line(x, y, 12, 2, 12, 8) < 0.5 || line(x, y, 12, 2, 18, 4) < 0.5) return glow(0xFFF3B0);
            double k = w / TAU * 12;
            return q > 7.4 && q < 10 && Math.abs(k - Math.round(k)) < 0.12 ? rgb(0xF7DE8A) : q < 1 ? rgb(0xE5B94E) : glass(0x3A2A6B, 0.55);
        }));
        Wings.add(l, "web", "Spinnennetz", "Spider web", 0.5, () -> new Vox(0, -14, -0.25, 25, 18, 0.25, 0.5).fill((x, y, z) -> {
            double q = Math.hypot(x, y), w = Math.toDegrees(Math.atan2(y, x)), k = (w + 60) / 24, f = Math.abs(k - Math.round(k)) * 24 / 57.3 * q, sag = (0.25 - Math.pow(k - Math.floor(k) - 0.5, 2)) * q * 0.4;
            if (w < -62 || w > 62 || q > 24) return 0;
            double r = (q + sag) / 4.4;
            return f < 0.35 || Math.abs(r - Math.round(r)) < 0.075 && q > 3 ? glass(0xF2F4FA, 0.85) : 0;
        }));
        Wings.add(l, "pixelwings", "8-Bit", "8-bit", 0.8, () -> new Vox(0, -9, -0.5, 22, 15, 0.5, 0.5).fill((x, y, z) -> {
            int i = (int) Math.floor(x / 2), j = (int) Math.floor((y + 9) / 2);
            int[] low = {4, 3, 2, 1, 0, 0, 1, 2, 4, 6, 8}, high = {6, 8, 9, 10, 11, 11, 11, 11, 10, 10, 9};
            if (i < 0 || i > 10 || j < low[i] || j > high[i]) return 0;
            return j == low[i] || j == high[i] || i == 10 ? rgb(0x17131A) : j == high[i] - 1 ? rgb(0xFFFFFF) : j < low[i] + 3 ? rgb(0x9AD0FF) : rgb(0xDCEBFF);
        }));
        Wings.add(l, "propellers", "Propeller", "Propellers", 0.3, () -> new Vox(0, -10, -0.5, 24, 14, 0.5, 0.5).fill((x, y, z) -> {
            if (line(x, y, 0, 0, 14, 3) < 0.9) return rgb(0x454C57);
            double q = Math.hypot(x - 14, y - 3), w = Math.atan2(y - 3, x - 14);
            return q < 1.6 ? rgb(0xE5484D) : q > 8.2 && q < 9 ? rgb(0x8894A2) : q < 8.2 && Math.abs(Math.sin(w * 1.5)) < 0.35 - q * 0.015 ? rgb(0xD7DEE6) : q < 8.2 ? glass(0xBFD4E8, 0.18) : 0;
        }));
        Wings.add(l, "scales", "Meerjungfrau", "Mermaid", 0.8, () -> butterfly(1, true, (x, y, up, e, r) -> {
            double row = Math.floor(y / 1.6), gx = x / 2 + (Math.floorMod((int) row, 2) == 0 ? 0 : 0.5), fx = gx - Math.floor(gx) - 0.5, fy = y / 1.6 - row;
            return e > 0.9 ? rgb(0xE6FFF8) : Math.hypot(fx, fy * 0.7) > 0.5 ? rgb(0x0E6B7A) : grad(r, 0x7AF5D0, 0x2BB0D8, 0xA06BF0);
        }));
    }

    // ------------------------------------------------------------------ halos

    private static void halo(List<Wear> l, String id, String de, String en, Wear.Part... parts) {
        Things.add(l, Slot.HALO, id, de, en, parts);
    }

    /** A tilted disc lying above the head, painted from the top. */
    private static Wear.Part disc(double turn, Vox.F f) {
        return head(() -> new Vox(-8, -0.5, -8, 8, 0.5, 8, 0.5).fill(f)).anim((m, c, i) -> m.translate(0f, 12f, 0f).rotateX(0.3f).rotateY((float) (c.t() * turn)));
    }

    /** Standing behind the head like on old paintings. */
    private static Wear.Part behind(double turn, Vox.F f) {
        return head(() -> new Vox(-11, -11, -0.5, 11, 11, 0.5, 0.5).fill(f)).anim((m, c, i) -> m.translate(0f, 6f, 6f).rotateZ((float) (c.t() * turn)));
    }

    private static Wear.Part swarm(int n, double u, String art, int... pal) {
        return head(() -> sprite(u, art, pal)).copies(n).anim(orbit(n, 5.6, 12.2, 0.7, 0.4, 0.5));
    }

    private static void halos(List<Wear> l) {
        Anim up = above(11.5, 0.5);
        halo(l, "copper", "Kupferreif", "Copper halo", head(ring(5.2, 0.9, (x, y, z) -> noise(x, y, z) > 0.6 ? rgb(0x5FA08C) : rgb(0xD07C4C))).anim(up));
        halo(l, "silver", "Silberreif", "Silver halo", head(ring(5.2, 0.8, (x, y, z) -> y > 0.2 ? rgb(0xFFFFFF) : rgb(0xB9C4D0))).anim(up));
        halo(l, "rosegold", "Roségoldreif", "Rose gold halo", head(ring(5.2, 0.8, (x, y, z) -> y > 0.2 ? rgb(0xFFE0D4) : rgb(0xE5A490))).anim(up));
        halo(l, "jade", "Jadereif", "Jade halo", head(ring(5.2, 0.9, (x, y, z) -> noise(x * 0.8, y, z * 0.8) > 0.55 ? rgb(0xB8F5D0) : rgb(0x3FAA70))).anim(up));
        halo(l, "zebra", "Zebrareif", "Zebra halo", head(ring(5.2, 0.9, (x, y, z) -> Math.floorMod((int) Math.floor(angle(x, z) * 24), 2) == 0 ? rgb(0x17131A) : rgb(0xF7F5F2))).anim(up));
        halo(l, "police", "Blaulicht", "Police lights", head(ring(5.2, 0.8, (x, y, z) -> Math.floorMod((int) Math.floor(angle(x, z) * 8), 2) == 0 ? glow(0xFF2A3A) : glow(0x2A5AFF))).anim(above(11.5, 4)));
        halo(l, "caution", "Absperrband", "Caution tape", head(ring(5.4, 0.8, (x, y, z) -> Math.floorMod((int) Math.floor(angle(x, z) * 28 + y), 2) == 0 ? rgb(0xFFD23F) : rgb(0x17131A))).anim(up));
        halo(l, "chain", "Kettenreif", "Chain halo", head(ring(5.2, 0.9, (x, y, z) -> {
            double k = angle(x, z) * 16;
            return Math.floorMod((int) Math.floor(k), 2) == 0 ? Math.abs(y) < 0.4 && Math.abs(k - Math.floor(k) - 0.5) < 0.2 ? 0 : rgb(0x8894A2) : Math.abs(y) < 0.5 ? rgb(0xAEB8C4) : 0;
        })).anim(up));
        halo(l, "bamboo", "Bambusreif", "Bamboo halo", head(ring(5.2, 0.8, (x, y, z) -> {
            double k = angle(x, z) * 12;
            return k - Math.floor(k) < 0.12 ? rgb(0x4A7A2A) : rgb(0x8CC850);
        })).anim(up), head(() -> new Vox(-1, 0, -0.5, 1, 2, 0.5, 0.5).fill((x, y, z) -> Math.abs(x) < 1 - y * 0.4 ? rgb(0x5FAE45) : 0)).copies(4).anim(orbit(4, 5.6, 12, 0.5, 0, 0)));
        halo(l, "triple", "Dreifachreif", "Triple halo", head(ring(5.4, 0.35, (x, y, z) -> glow(0xFFF3B0))).copies(3).anim((m, c, i) -> m.translate(0f, 11f + i * 1.6f, 0f).rotateY(c.t() * (0.5f + i * 0.2f)).rotateZ(0.12f * (float) Math.sin(c.t() + i * 2)).scale(1f - i * 0.22f)));
        halo(l, "seraph", "Seraphenring", "Seraph halo", head(ring(5.4, 0.6, (x, y, z) -> {
            double k = angle(x, z) * 8;
            return Math.abs(k - Math.floor(k) - 0.5) < 0.16 && Math.abs(y) < 0.4 ? rgb(0x2A5AC8) : glow(0xFFE27A);
        })).copies(2).anim((m, c, i) -> m.translate(0f, 13.5f, 0f).rotateY(c.t() * (i == 0 ? 0.6f : -0.6f)).rotateZ(i == 0 ? 0.5f : -0.5f)));
        halo(l, "spiral", "Spirale", "Spiral", disc(1.2, (x, y, z) -> {
            double q = Math.hypot(x, z), w = Math.atan2(z, x);
            return q < 7.4 && Math.sin(w * 2 + q * 1.4) > 0.35 ? glow(0xB04BFF) : 0;
        }));
        halo(l, "vinyl", "Schallplatte", "Vinyl record", disc(2, (x, y, z) -> {
            double q = Math.hypot(x, z);
            return q > 7.4 || q < 0.6 ? 0 : q < 2.4 ? rgb(x > 0 ? 0xE5484D : 0xF2703A) : Math.abs(Math.sin(Math.atan2(z, x))) < 0.14 ? rgb(0x55505E) : Math.floorMod((int) Math.floor(q * 2), 2) == 0 ? rgb(0x17131A) : rgb(0x26222C);
        }));
        halo(l, "target", "Zielscheibe", "Target", disc(0.6, (x, y, z) -> {
            double q = Math.hypot(x, z);
            return q < 7 ? Math.floorMod((int) Math.floor(q / 1.4), 2) == 0 ? rgb(0xD6202F) : rgb(0xF7F5F2) : 0;
        }));
        halo(l, "compass", "Kompass", "Compass", disc(0.4, (x, y, z) -> {
            double q = Math.hypot(x, z);
            return q > 6.4 && q < 7.2 ? rgb(0xE5B94E) : Math.abs(x) < 1 - Math.abs(z) * 0.16 ? z < 0 ? glow(0xFF2A3A) : rgb(0xF7F5F2) : 0;
        }));
        halo(l, "yinyang", "Yin und Yang", "Yin yang", disc(0.8, (x, y, z) -> {
            double q = Math.hypot(x, z), t = Math.hypot(x, z - 3), b = Math.hypot(x, z + 3);
            if (q > 6.4) return 0;
            if (t < 1 || b > 1 && b < 3.2) return rgb(0xF7F5F2);
            if (b < 1 || t < 3.2) return rgb(0x17131A);
            return rgb(x > 0 ? 0xF7F5F2 : 0x17131A);
        }));
        halo(l, "sunburst", "Goldene Strahlen", "Golden rays", behind(0.15, (x, y, z) -> {
            double q = Math.hypot(x, y), w = Math.atan2(y, x);
            return q > 4.6 && q < 5.6 ? glow(0xFFF3B0) : q > 5.6 && q < 7.6 + 2.8 * Math.abs(Math.sin(w * 5)) && Math.abs(Math.sin(w * 10)) > 0.55 ? glow(0xFFC93A) : 0;
        }));
        halo(l, "rosewindow", "Rosenfenster", "Rose window", behind(0.1, (x, y, z) -> {
            double q = Math.hypot(x, y), k = Math.atan2(y, x) / TAU * 12, f = Math.abs(k - Math.round(k));
            if (q > 10 || q < 4.6) return 0;
            return q > 9.4 || q < 5.2 || Math.abs(q - 7.4) < 0.3 || f < 0.1 ? rgb(0x2A2732) : glass(hsv((Math.floorMod((int) Math.floor(k), 12)) / 12.0 + (q > 7.4 ? 0.5 : 0), 0.75, 1), 0.8);
        }));
        halo(l, "bloodmoon", "Blutmond", "Blood moon", behind(0, (x, y, z) -> {
            double q = Math.hypot(x, y);
            return q < 8 ? noise(x * 0.4, y * 0.4, 3) > 0.6 ? glow(0x8A1220) : glow(0xD62A3A) : q < 9 && hash(x * 2, y * 2, 1) > 0.5 ? glass(0xFF4A5A, 0.5) : 0;
        }));
        halo(l, "eclipse", "Sonnenfinsternis", "Eclipse", behind(0.1, (x, y, z) -> {
            double q = Math.hypot(x, y);
            return q < 7 ? rgb(0x0B0A12) : q < 7.8 ? glow(0xFFFFFF) : q < 8.6 + 1.8 * Math.abs(Math.sin(Math.atan2(y, x) * 4)) ? glow(0xFFA83A) : 0;
        }));
        halo(l, "web", "Netzkranz", "Web halo", behind(0, (x, y, z) -> {
            double q = Math.hypot(x, y), k = Math.atan2(y, x) / TAU * 10, f = Math.abs(k - Math.round(k)) / 10 * TAU * q, r = q / 2.2;
            return q < 10 && (f < 0.3 || Math.abs(r - Math.round(r)) < 0.13) ? glass(0xF2F4FA, 0.85) : 0;
        }));
        halo(l, "clover", "Kleeblätter", "Clovers", swarm(5, 0.4, ".aa.aa./aaaaaaa/aaaaaaa/.aabaa./aaabaaa/aa.b.aa/...b...", rgb(0x3FB04A), rgb(0x2B7A36)));
        halo(l, "dice", "Würfel", "Dice", head(() -> new Vox(-1.5, -1.5, -1.5, 1.5, 1.5, 1.5, 0.5).box(-1.5, -1.5, -1.5, 1.5, 1.5, 1.5, rgb(0xF7F5F2)).tint((x, y, z) -> {
            boolean c = Math.abs(x) < 0.5 && Math.abs(y) < 0.5 || Math.abs(y) < 0.5 && Math.abs(z) < 0.5 || Math.abs(x) < 0.5 && Math.abs(z) < 0.5;
            return c || Math.abs(x) > 0.9 && Math.abs(y) > 0.9 && Math.abs(z) > 0.9 ? 0 : 0;
        }).tint((x, y, z) -> Math.abs(z) > 1.1 && Math.abs(Math.abs(x) - 0.75) < 0.3 && Math.abs(Math.abs(y) - 0.75) < 0.3 || Math.abs(x) > 1.1 && Math.abs(y) < 0.3 && Math.abs(z) < 0.3 || Math.abs(y) > 1.1 && Math.abs(Math.abs(x) - 0.75) < 0.3 && Math.abs(Math.abs(z) - 0.75) < 0.3 ? rgb(0xD6202F) : 0)).copies(5).anim(orbit(5, 5.8, 12, 0.7, 1.4, 0.5)));
        halo(l, "cherries", "Kirschen", "Cherries", swarm(5, 0.4, "....bb./...b.b./..b..b./.aa..aa/aca.aca/aaa.aaa/.a...a.", rgb(0xD6202F), rgb(0x3F8A3A), rgb(0xFF9AA4)));
        halo(l, "candy", "Bonbons", "Sweets", swarm(6, 0.4, "a.bbb.a/aabcbaa/aabbbaa/aabcbaa/a.bbb.a", rgb(0xFF8AC0), rgb(0xFF4F8B), rgb(0xFFFFFF)));
        halo(l, "coins", "Münzkranz", "Coin halo", swarm(7, 0.4, ".aaaa./aabbaa/abaaba/abaaba/aabbaa/.aaaa.", rgb(0xF2C544), rgb(0xFFF0A8)));
        halo(l, "ghosts", "Geisterkranz", "Ghost halo", swarm(5, 0.4, ".aaaa./aaaaaa/abaaba/abaaba/aaaaaa/aaaaaa/a.aa.a", glass(0xF2F6FF, 0.85), rgb(0x22222A)));
        halo(l, "crowns", "Kronenkranz", "Crown halo", swarm(5, 0.4, "a..a..a/a.aaa.a/aaaaaaa/ababaab/aaaaaaa", rgb(0xF2C544), glow(0xFF4A5A)));
        halo(l, "cats", "Katzenkranz", "Cat halo", swarm(5, 0.4, "a.....a/aa...aa/aaaaaaa/abaaaba/aaacaaa/.aaaaa.", rgb(0x2A2630), glow(0x8CFF6A), rgb(0xFF9FC0)));
        halo(l, "maple", "Herbstkranz", "Autumn halo", swarm(7, 0.4, "...a.../.a.a.a./.aaaaa./aaabaaa/.aabaa./..aba../...b...", rgb(0xE5642A), rgb(0x8A3A16)));
        halo(l, "letters", "OBI-Schriftzug", "OBI letters", head(() -> sprite(0.5, ".aaa..aaaa..aaa/a...a.a...a..a./a...a.aaaa...a./a...a.a...a..a./.aaa..aaaa..aaa", glow(0xC9A6FF))).anim(above(13, 0.9)));
        halo(l, "gg", "GG", "GG", head(() -> sprite(0.6, ".aaa...aaa./a.....a..../a.aaa.a.aaa/a...a.a...a/.aaa...aaa.", glow(0x7DFF6A))).anim(above(13, 0.9)));
        halo(l, "loading", "Ladekreis", "Loading", head(() -> new Vox(-0.75, -0.75, -0.75, 0.75, 0.75, 0.75, 0.5).fill((x, y, z) -> glow(0xFFFFFF))).copies(10).anim((m, c, i) -> {
            double q = i * TAU / 10;
            float k = (float) (((i / 10.0 - c.t() * 0.8) % 1 + 1) % 1);
            m.translate((float) Math.cos(q) * 4f, 14.5f + (float) Math.sin(q) * 4f, 0f).scale(0.3f + 0.9f * k);
        }));
    }

    // ------------------------------------------------------------------ animal hoods

    /** A hood over the head that leaves the face free. */
    private static Vox hood(int c, int in) {
        return new Vox(-9, -1, -9, 9, 20, 9, 0.5).fill((x, y, z) -> {
            double q = Math.max(Math.max(Math.abs(x), Math.abs(z)), Math.abs(y - 4));
            if (q > 5 || q < 4.5 || y < -0.4) return 0;
            if (z < -4.4 && Math.abs(x) < 3.6 && y < 7) return 0;
            return z < -4.4 ? rgb(in) : rgb(c);
        });
    }

    private static void hood(List<Wear> l, String id, String de, String en, java.util.function.Supplier<Vox> v) {
        Things.add(l, Slot.HAT, id, de, en, head(v));
    }

    private static Vox hoodEyes(Vox v, double y, int c) {
        return v.box(1.4, y, -5.5, 2.4, y + 1, -4.8, c).box(-2.4, y, -5.5, -1.4, y + 1, -4.8, c);
    }

    private static void hoods(List<Wear> l) {
        int black = rgb(0x17131A);
        hood(l, "hoodblack", "Kapuze", "Hood", () -> hood(0x1E1B26, 0x2E2A3A));
        hood(l, "hoodpurple", "Lila Kapuze", "Purple hood", () -> hood(0x5A2FB0, 0x7C4DE0));
        hood(l, "hoodfox", "Fuchskapuze", "Fox hood", () -> hoodEyes(hood(0xE5742A, 0xFFE3C2).rod(3, 8.6, 0, 4, 12, 0, 1.6, 0.3, rgb(0xE5742A)).rod(-3, 8.6, 0, -4, 12, 0, 1.6, 0.3, rgb(0xE5742A)).box(-0.5, 7.4, -6, 0.5, 8.2, -5, black), 8, black));
        hood(l, "hoodpanda", "Pandakapuze", "Panda hood", () -> hoodEyes(hood(0xF7F5F2, 0xE8E4DC).ball(4, 9.6, 0, 1.8, black).ball(-4, 9.6, 0, 1.8, black), 7.8, black));
        hood(l, "hoodbear", "Bärenkapuze", "Bear hood", () -> hoodEyes(hood(0x7A4B28, 0x9A6A40).ball(4, 9.6, 0, 1.7, rgb(0x7A4B28)).ball(-4, 9.6, 0, 1.7, rgb(0x7A4B28)).ball(0, 7.6, -5.2, 1, rgb(0xC99A68)), 8, black));
        hood(l, "hoodshark", "Haikapuze", "Shark hood", () -> hoodEyes(hood(0x4E6A80, 0xC9D8E4).rod(0, 8.6, 1, 0, 13, 3, 1.6, 0.3, rgb(0x3E5568)).fill((x, y, z) -> z < -4.6 && z > -5.5 && Math.abs(x) < 3.6 && y < 7.2 && y > 7.2 - (1 - Math.abs(Math.abs(x) % 1.2 - 0.6) / 0.6) * 1.4 ? rgb(0xFFFFFF) : 0), 8, black));
        hood(l, "hooddino", "Dinokapuze", "Dino hood", () -> hoodEyes(hood(0x3FA84A, 0xD6F0A8).rod(0, 8.6, -2, 0, 11, -2, 1.2, 0.3, rgb(0xFFC23A)).rod(0, 8.6, 1, 0, 11.6, 1.6, 1.4, 0.3, rgb(0xFFC23A)).rod(0, 7.6, 4, 0, 9.6, 6.6, 1.4, 0.3, rgb(0xFFC23A)).rod(0, 4, 4.6, 0, 4.6, 7, 1.3, 0.3, rgb(0xFFC23A)), 8, black));
        hood(l, "hoodunicorn", "Einhornkapuze", "Unicorn hood", () -> hoodEyes(hood(0xFBFAFF, 0xFFD6EA).rod(0, 8.6, -3, 0, 14, -4, 0.9, 0.2, rgb(0xF2C544)).fill((x, y, z) -> Math.abs(x) < 1 && (y > 8.8 && y < 10.6 && z > -2 && z < 5 || z > 4.8 && z < 6.6 && y > 0 && y < 10) ? hsv((z + y) / 14 % 1, 0.45, 1) : 0), 8, black));
        hood(l, "hoodduck", "Entenkapuze", "Duck hood", () -> hoodEyes(hood(0xFFD83A, 0xFFF0A8).box(-2, 6.8, -7, 2, 7.8, -5, rgb(0xF28A1C)).rod(0, 9, 0, 1, 11, 1, 0.7, 0.4, rgb(0xFFD83A)), 8.2, black));
        hood(l, "hoodbee", "Bienenkapuze", "Bee hood", () -> hoodEyes(hood(0xF7C63C, 0xFFE9A0).tint((x, y, z) -> z > -4 && Math.floorMod((int) Math.floor((z + 20) / 1.6), 2) == 0 ? black : 0).rod(1.6, 8.8, -3, 3, 12, -4, 0.4, 0.4, black).rod(-1.6, 8.8, -3, -3, 12, -4, 0.4, 0.4, black).ball(3, 12.2, -4, 0.8, black).ball(-3, 12.2, -4, 0.8, black), 8, black));
        hood(l, "hoodcow", "Kuhkapuze", "Cow hood", () -> hoodEyes(hood(0xF7F5F2, 0xF2B8C8).tint((x, y, z) -> z > -4.4 && noise(x * 0.5, y * 0.5, z * 0.5) > 0.56 ? rgb(0x2A2524) : 0).rod(4, 9, -1, 5.6, 11.4, -1.4, 0.8, 0.3, rgb(0xE8DFB8)).rod(-4, 9, -1, -5.6, 11.4, -1.4, 0.8, 0.3, rgb(0xE8DFB8)), 8, black));
        hood(l, "hoodcreeper", "Creeperkapuze", "Creeper hood", () -> hood(0x5FBF4A, 0x2E6B2A).tint((x, y, z) -> hash(Math.floor(x), Math.floor(y), Math.floor(z)) > 0.6 ? rgb(0x4AA03A) : 0));
        hood(l, "hoodaxolotl", "Axolotlkapuze", "Axolotl hood", () -> hoodEyes(hood(0xFFB0CC, 0xFFD6E6).rod(4.8, 6.6, 0, 8, 9.4, 0.6, 0.8, 0.5, rgb(0xE05A90)).rod(4.8, 4.6, 0, 8.4, 5.4, 0.6, 0.8, 0.5, rgb(0xE05A90)).rod(-4.8, 6.6, 0, -8, 9.4, 0.6, 0.8, 0.5, rgb(0xE05A90)).rod(-4.8, 4.6, 0, -8.4, 5.4, 0.6, 0.8, 0.5, rgb(0xE05A90)), 8, black));
        hood(l, "hooddragon", "Drachenkapuze", "Dragon hood", () -> hoodEyes(hood(0x8A1220, 0xF2C544).rod(2.6, 8.6, 1, 4.4, 12.6, 4, 1.1, 0.3, rgb(0xE8DFC0)).rod(-2.6, 8.6, 1, -4.4, 12.6, 4, 1.1, 0.3, rgb(0xE8DFC0)), 8, glow(0xFFC23A)));
        hood(l, "hoodreaper", "Sensenmannkapuze", "Reaper hood", () -> hood(0x15131A, 0x0B0A10).rod(0, 8.6, 0, 0, 10, 4.4, 2.4, 1, rgb(0x15131A)).fill((x, y, z) -> z < -3.9 && z > -4.4 && Math.abs(Math.abs(x) - 2) < 0.8 && y > 3.6 && y < 4.8 ? glow(0x53E0F5) : 0));
    }

    // ------------------------------------------------------------------ auras

    private static void auras(List<Wear> l) {
        Slot s = Slot.AURA;
        add(l, s, "rainbowrings", "Regenbogenringe", "Rainbow rings", feet(() -> new Vox(-14, -0.5, -14, 14, 0.5, 14, 0.5).fill((x, y, z) -> Math.abs(Math.hypot(x, z) - 12.5) < 0.5 ? glow(0xFF4F8B) : 0)).copies(3).hue(0.2f).anim((m, c, i) -> {
            float k = (c.t() * 0.3f + i / 3f) % 1f, q = (float) Math.sin(k * Math.PI);
            m.translate(0f, k * 34f, 0f).scale(0.4f + 0.6f * q);
        }));
        add(l, s, "gyro", "Magische Ringe", "Arcane rings", feet(() -> new Vox(-17, -0.5, -17, 17, 0.5, 17, 0.5).fill((x, y, z) -> {
            double q = Math.hypot(x, z), k = Math.atan2(z, x) / TAU * 24;
            return Math.abs(q - 16) < 0.35 || Math.abs(q - 14) < 0.3 || q > 14 && q < 16 && Math.abs(k - Math.round(k)) < 0.12 ? glow(0x9B6BFF) : 0;
        })).copies(2).anim((m, c, i) -> m.translate(0f, 17f, 0f).rotateY(c.t() * (i == 0 ? 0.7f : -0.7f)).rotateX(i == 0 ? 0.5f : -0.5f)));
        add(l, s, "clovers", "Glücksklee", "Lucky clovers", rise(14, 12, 34, 0.22, 0.4, () -> sprite(0.5, ".aa.aa./aaaaaaa/aaaaaaa/.aabaa./aaabaaa/aa.b.aa/...b...", rgb(0x3FB04A), rgb(0x2B7A36))));
        add(l, s, "cherry", "Kirschregen", "Cherry rain", fall(14, 14, 42, 0.2, () -> sprite(0.45, "....bb./...b.b./..b..b./.aa..aa/aca.aca/aaa.aaa/.a...a.", rgb(0xD6202F), rgb(0x3F8A3A), rgb(0xFF9AA4))));
        add(l, s, "candyrain", "Bonbonregen", "Candy rain", fall(16, 14, 42, 0.2, () -> sprite(0.45, "a.bbb.a/aabcbaa/aabbbaa/aabcbaa/a.bbb.a", rgb(0xFF8AC0), rgb(0xFF4F8B), rgb(0xFFFFFF))).hue(0.5f));
        add(l, s, "maple", "Ahornblätter", "Maple leaves", fall(20, 15, 42, 0.14, () -> sprite(0.5, "...a.../.a.a.a./.aaaaa./aaabaaa/.aabaa./..aba../...b...", rgb(0xE5642A), rgb(0x8A3A16))));
        add(l, s, "emeralds", "Smaragdregen", "Emerald rain", fall(18, 14, 42, 0.22, () -> sprite(0.45, "..a../.aba./.aba./aabaa/.aca./.aca./..c..", rgb(0x17C964), rgb(0xA6FFD0), rgb(0x0E8A44))));
        add(l, s, "xp", "Erfahrungskugeln", "Experience orbs", rise(26, 12, 32, 0.3, 0.7, () -> new Vox(-1, -1, -1, 1, 1, 1, 0.5).ball(0, 0, 0, 0.9, glow(0x9CFF2E)).ball(0, 0, 0, 0.5, glow(0xF2FFB0))));
        add(l, s, "pets", "Pfotenspuren", "Paw prints", circle(8, 12, 0.6, 0f, 0, () -> new Vox(-2, -0.25, -2, 2, 0.25, 2, 0.5).fill((x, y, z) -> Math.hypot(x, z - 0.5) < 1.1 || Math.hypot(Math.abs(x) - 0.5, z + 1.2) < 0.5 || Math.hypot(Math.abs(x) - 1.5, z + 0.4) < 0.5 ? glow(0xFFB0D0) : 0)));
        add(l, s, "crystalring", "Kristallkreis", "Crystal circle", feet(() -> new Vox(-2, 0, -2, 2, 9, 2, 0.5).fill((x, y, z) -> Math.abs(x) + Math.abs(z) < (y < 6 ? 1 + y * 0.12 : (9 - y) * 0.6) ? y > 6 || x > 0 ? glow(0xD9B8FF) : glow(0x9B6BFF) : 0)).copies(8).hue(0.04f).anim((m, c, i) -> {
            double q = i * TAU / 8 + c.t() * 0.25;
            m.translate((float) Math.cos(q) * 13f, 0.6f + 0.5f * sin(c.t() * 2 + i), (float) Math.sin(q) * 13f).rotateY((float) -q).rotateZ(-0.3f).scale(0.7f + 0.3f * (i % 2));
        }));
        add(l, s, "runestones", "Runensteine", "Runestones", feet(() -> sprite(0.5, ".aaaaa./aabbbaa/aabaaba/aabbbaa/aabaaaa/aabaaaa/.aaaaa.", rgb(0x55505E), glow(0x53E0F5))).copies(6).anim((m, c, i) -> {
            double q = c.t() * 0.5 + i * TAU / 6;
            m.translate((float) Math.cos(q) * 13f, 14f + 2f * sin(c.t() * 1.3 + i * 2), (float) Math.sin(q) * 13f).rotateY((float) (Math.PI / 2 - q)).rotateZ(0.2f * sin(c.t() + i));
        }));
        add(l, s, "dna", "DNA", "DNA", feet(() -> new Vox(-1, -1, -1, 1, 1, 1, 0.5).ball(0, 0, 0, 0.9, glow(0xFF4FC4))).copies(18).anim((m, c, i) -> m.rotateY(c.t() * 1.2f + i * 0.5f).translate(11f, 1f + i * 1.9f, 0f)), feet(() -> new Vox(-1, -1, -1, 1, 1, 1, 0.5).ball(0, 0, 0, 0.9, glow(0x35F2FF))).copies(18).anim((m, c, i) -> m.rotateY(c.t() * 1.2f + i * 0.5f + (float) Math.PI).translate(11f, 1f + i * 1.9f, 0f)));
        add(l, s, "spotlight", "Scheinwerfer", "Spotlight", feet(() -> new Vox(-10, 0, -10, 10, 40, 10, 1).fill((x, y, z) -> {
            double q = Math.hypot(x, z), r = 9.5 - y * 0.14;
            return q < r && q > r - 1 && hash(Math.floor(Math.atan2(z, x) * 6), 1, 1) > 0.35 ? glass(0xFFF6D0, 0.14) : 0;
        })), floor(11, (x, y, z) -> Math.hypot(x, z) < 10 ? glass(0xFFF6D0, 0.4) : 0, 0f));
        add(l, s, "waves", "Schallwellen", "Sound waves", feet(() -> new Vox(-16, -0.5, -16, 16, 0.5, 16, 0.5).fill((x, y, z) -> Math.abs(Math.hypot(x, z) - 15) < 0.5 ? glow(0x7DF3FF) : 0)).copies(4).hue(0.1f).anim((m, c, i) -> {
            float k = (c.t() * 0.5f + i / 4f) % 1f;
            m.translate(0f, 0.6f, 0f).scale(0.35f + 0.75f * k, k < 0.94f ? 1f : 0f, 0.35f + 0.75f * k);
        }));
        add(l, s, "tetris", "Bausteine", "Falling blocks", fall(12, 14, 42, 0.16, () -> sprite(0.6, "..aab./..aab./aaaaab/aaaaab/bbbbbb", glow(0xFFD23F), glow(0xE5A21C))).hue(0.7f));
        add(l, s, "stardust", "Sternenstaub", "Stardust", rise(40, 13, 38, 0.12, 0.2, () -> new Vox(-0.25, -0.25, -0.25, 0.25, 0.25, 0.25, 0.5).fill((x, y, z) -> glow(0xFFFFFF))), rise(16, 11, 34, 0.16, -0.3, () -> new Vox(-0.5, -0.5, -0.5, 0.5, 0.5, 0.5, 0.5).fill((x, y, z) -> glow(0xB58BFF))));
    }

    // ------------------------------------------------------------------ outfits

    private static void sets(List<Wear> l) {
        Sets.add(l, "goldangel", "Goldengel", "Golden angel", "WINGS/goldangel", "HALO/sunburst", "NECK/goldchain", "HANDS/goldgaunt", "FEET/gold", "AURA/golddust");
        Sets.add(l, "nightangel", "Nachtengel", "Night angel", "WINGS/nightangel", "HALO/eclipse", "FEET/obsidian", "NECK/moon", "AURA/stardust");
        Sets.add(l, "bloodmoon", "Blutmond", "Blood moon", "WINGS/bloodmoon", "HALO/bloodmoon", "HANDS/demonclaws", "FEET/obsidian", "AURA/starcircle");
        Sets.add(l, "ocean", "Meeresgott", "Sea god", "WINGS/scales", "HALO/water", "CAPE/ocean", "FEET/flippers", "PET/octopus", "AURA/fish");
        Sets.add(l, "pirateking", "Geisterpirat", "Ghost pirate", "WINGS/ghostdragon", "HAT/pirate", "FACE/eyepatch", "AURA/ghosts", "PET/ghost");
        Sets.add(l, "samurai", "Samurai", "Samurai", "BACK/katanas", "HAT/samurai", "SHOULDER/samurai", "FACE/oni", "HANDS/bandage", "FEET/ninja", "AURA/sakura");
        Sets.add(l, "dino", "Dino", "Dino", "HAT/hooddino", "BACK/dragontail", "HANDS/dragonclaws", "FEET/claws", "PET/turtle");
        Sets.add(l, "unicorn", "Einhorn", "Unicorn", "HAT/hoodunicorn", "WINGS/pastel", "PET/unicorn", "FEET/rainbowsocks", "AURA/stars");
        Sets.add(l, "bee", "Biene", "Bee", "HAT/hoodbee", "WINGS/bee", "HALO/bee", "PET/bee", "FEET/rubber");
        Sets.add(l, "reaper", "Sensenmann", "Reaper", "HAT/hoodreaper", "BACK/scythe", "HANDS/soulfists", "FEET/obsidian", "AURA/ghosts");
        Sets.add(l, "steampunk", "Steampunk", "Steampunk", "WINGS/gears", "HAT/tophat", "FACE/monocle", "HANDS/leather", "FEET/cowboy", "PET/drone");
        Sets.add(l, "storm", "Sturm", "Storm", "WINGS/stormdragon", "HALO/bolts", "SHOULDER/steel", "AURA/lightball", "NECK/bolt");
        Sets.add(l, "saiyan", "Goldkrieger", "Golden warrior", "HAT/saiyan", "AURA/goldhelix", "HANDS/bracelets", "FEET/rubber");
        Sets.add(l, "cards", "Spieler", "Gambler", "WINGS/cards", "HALO/dice", "FACE/sunglasses", "NECK/bowtie", "AURA/cards", "FEET/sneakerred");
        Sets.add(l, "party", "Geburtstag", "Birthday", "HAT/birthday", "FACE/stars", "BACK/balloons", "AURA/confetti", "FEET/sneakerrgb");
        Sets.add(l, "cosmonaut", "Sonnensystem", "Solar system", "HAT/astronaut", "BACK/oxygen", "FEET/moon", "PET/satellite", "AURA/planets", "HANDS/white");
        Sets.add(l, "school", "Musikstar", "Rock star", "WINGS/notes", "BACK/guitar", "FACE/dealwithit", "HALO/vinyl", "AURA/waves", "FEET/sneakerneon");
        Sets.add(l, "spider", "Spinne", "Spider", "WINGS/spider", "HALO/web", "PET/spider", "HANDS/claws", "FEET/ninja");
        Sets.add(l, "crystal", "Kristall", "Crystal", "WINGS/amethyst", "HAT/crystalhorns", "SHOULDER/crystal", "NECK/diamond", "AURA/crystalring");
        Sets.add(l, "rock", "Goldrausch", "Gold rush", "WINGS/golddragon", "HAT/crown", "CAPE/gold", "BACK/treasure", "AURA/coins", "HALO/coins");
    }
}
