package de.onyx.cosmetics.wear;

import static de.onyx.cosmetics.wear.Art.*;
import static de.onyx.cosmetics.wear.Heads.above;
import static de.onyx.cosmetics.wear.Heads.angle;
import static de.onyx.cosmetics.wear.Heads.head;
import static de.onyx.cosmetics.wear.Heads.orbit;
import static de.onyx.cosmetics.wear.Heads.ring;
import static de.onyx.cosmetics.wear.Heads.ringBox;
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
import java.util.function.Supplier;

/** The second collection: more wings, halos, hats, faces, pets and auras. */
final class More {
    private More() {}

    private static final double TAU = Math.PI * 2;

    static void all(List<Wear> l) {
        wings(l);
        halos(l);
        hats(l);
        faces(l);
        pets(l);
        auras(l);
        backs(l);
    }

    // ------------------------------------------------------------------ wings

    private static void wings(List<Wear> l) {
        plume(l, "goldangel", "Goldengel", "Golden angel", 0.9, 0xFFF0B0, a(0xFFF2B8, 0xF7CE57), a(0xFCE08A, 0xEDB73A), a(0xF7CE57, 0xD9962A, 0xA86A18), p -> {
            p.spark = 0.02;
            p.sparkCol = 0xFFFBE0;
        });
        plume(l, "nightangel", "Nachtengel", "Night angel", 0.9, 0x1A2046, a(0x232B5E, 0x161B40), a(0x161B40, 0x0F1230), a(0x0E1130, 0x1E2A6E, 0x4C6BE0), p -> {
            p.spark = 0.04;
            p.sparkCol = 0xDDE6FF;
        });
        plume(l, "flamingo", "Flamingo", "Flamingo", 1.1, 0xFF8FA8, a(0xFFC2CE, 0xFF9DB2), a(0xFF9DB2, 0xFF7594), a(0xFF7594, 0xF04C78, 0x3A1620), p -> { });
        plume(l, "bluejay", "Blauhäher", "Blue jay", 1.2, 0x2456B8, a(0x3D7BE0, 0x2456B8), a(0xF2F6FF, 0x5FA0F0), a(0x2F6FD8, 0x163A8C, 0x0D1630), p -> p.size = 0.88);
        plume(l, "cardinal", "Rotkardinal", "Cardinal", 1.2, 0x8C1218, a(0xE0262E, 0xB81820), a(0xB81820, 0x8C1218), a(0xA0161E, 0x5A0C12), p -> p.size = 0.88);
        plume(l, "snowowl", "Schneeeule", "Snowy owl", 0.9, 0xF4F4F0, a(0xFFFFFF, 0xF0EFEA), a(0xFAFAF7, 0xE2E0D8), a(0xFFFFFF, 0xD8D5CB, 0x6B665C), p -> {
            p.spark = 0.06;
            p.sparkCol = 0x8C867A;
        });
        plume(l, "lavender", "Lavendel", "Lavender", 1, 0xC9B6FF, a(0xEDE4FF, 0xCDBBFF), a(0xD6C6FF, 0xAE93F5), a(0xB79DF7, 0x8461E0, 0x5C3BB8), p -> { });
        plume(l, "sunset", "Abendrot", "Sunset", 1, 0xFFD58A, a(0xFFE3A0, 0xFFB45E), a(0xFFA255, 0xF2557A), a(0xE24A86, 0x8A2E96, 0x3A1A66), p -> p.size = 1.05);
        plume(l, "mint", "Minze", "Mint", 1, 0xE8FFF6, a(0xF2FFFA, 0xBDF5DE), a(0xC6F7E4, 0x84E3C0), a(0x8CE6C6, 0x3DBE98, 0x1E8A74), p -> { });
        plume(l, "ocean", "Ozean", "Ocean", 0.9, 0x9AE6FF, a(0xB8F0FF, 0x5AC6F0), a(0x5AC6F0, 0x2686D0), a(0x2A90D8, 0x1450A0, 0x0A2860), p -> {
            p.spark = 0.015;
            p.sparkCol = 0xE8FBFF;
        });
        plume(l, "blackgold", "Schwarzgold", "Black gold", 0.9, 0xF2C544, a(0x2A2724, 0x1A1816), a(0x1E1C1A, 0x141312), a(0x161514, 0x1E1B16, 0xF2C544), p -> p.glowTip = false);
        plume(l, "bloodmoon", "Blutmond", "Blood moon", 0.8, 0x2A0408, a(0x4A0A12, 0x2A0408), a(0x3A060E, 0x6A0E1A), a(0x3A060E, 0x9C1424, 0xFF3A3A), p -> {
            p.sharp = 0.5;
            p.glowTip = true;
        });
        plume(l, "copper", "Kupfer", "Copper", 0.8, 0x8A4A2A, a(0xF0A878, 0xD07C4C), a(0xD07C4C, 0xA85C34), a(0xC06E40, 0x5FA08C, 0x3E7F70), p -> p.gap = 0.06);
        plume(l, "cotton", "Zuckerwatte", "Cotton candy", 1.1, 0xFFFFFF, a(0xFFFFFF, 0xFFE0F4), a(0xFFD0EC, 0xD9C6FF), a(0xC6D4FF, 0x9AD8FF), p -> p.spark = 0.01);
        plume(l, "emberwing", "Glutschwinge", "Ember wing", 0.9, 0x1A1214, a(0x2A1C1C, 0x1A1214), a(0x1E1416, 0x2E1512), a(0x1E1214, 0x5A1A0E, 0xFF6A14), p -> {
            p.sharp = 0.45;
            p.glowTip = true;
            p.spark = 0.012;
            p.sparkCol = 0xFFB52E;
        });
        plume(l, "frostfire", "Frostfeuer", "Frostfire", 1, 0xFFFFFF, a(0x9AE8FF, 0x4AB4F0), a(0x7A8CF5, 0xA85CE0), a(0xD64C9A, 0xFF5A3A, 0xFFC23A), p -> {
            p.kind = 0xFE;
            p.sharp = 0.4;
        });
        plume(l, "obi", "OBI-Schwingen", "OBI wings", 0.9, 0x8B5CF6, a(0x2A2340, 0x1C1730), a(0x221B38, 0x18132A), a(0x1A1430, 0x4A2E96, 0xA97BFF), p -> {
            p.glowTip = true;
            p.size = 1.05;
        });

        hide(l, "golddragon", "Golddrache", "Gold dragon", 0.8, 0xB8801E, 0xF2C544, 0xFFEFA8, 0xFFFFFF, h -> {
            h.size = 1.05;
            h.thick = 1.25;
        });
        hide(l, "amethystdragon", "Amethystdrache", "Amethyst dragon", 0.8, 0x4A2A8C, 0x7A46D0, 0xD6A8FF, 0xF4E8FF, h -> {
            h.size = 1.05;
            h.thick = 1.2;
            h.extra = (x, y) -> noise(x * 0.9, y * 0.9, 6) > 0.8 ? glow(0xF0D8FF) : 0;
        });
        hide(l, "waterdragon", "Wasserdrache", "Water dragon", 0.9, 0x14508C, 0x1F7AC8, 0x6FE0E8, 0xE8FBFF, h -> {
            h.kind = 0xC8;
            h.extra = (x, y) -> Math.abs(noise(x * 0.4, y * 0.25, 3) - 0.5) < 0.03 ? glow(0xC8FAFF) : 0;
        });
        hide(l, "cyberdragon", "Cyberdrache", "Cyber dragon", 0.7, 0x2A2E38, 0x10131A, 0x1A202C, 0x35F2FF, h -> {
            h.thick = 1.2;
            h.extra = (x, y) -> Math.abs(x % 4) < 0.35 && hash(Math.floor(x / 4), Math.floor(y / 3), 2) > 0.35 || Math.abs(y % 3) < 0.35 && hash(Math.floor(x / 4), Math.floor(y / 3), 5) > 0.5 ? glow(0x35F2FF) : 0;
        });
        hide(l, "stained", "Kirchenfenster", "Stained glass", 0.7, 0x1A1A22, 0x1A1A22, 0x1A1A22, 0x1A1A22, h -> {
            h.thick = 1.1;
            h.extra = (x, y) -> {
                double gx = x / 3.4 + Math.sin(y * 0.4) * 0.3, gy = y / 3.4, fx = gx - Math.floor(gx), fy = gy - Math.floor(gy);
                return fx < 0.12 || fy < 0.12 ? rgb(0x1A1A22) : glass(hsv(hash(Math.floor(gx), Math.floor(gy), 4), 0.7, 1), 0.75);
            };
        });
        hide(l, "pirate", "Piratensegel", "Pirate sails", 0.7, 0x5B3A22, 0xE8DFC8, 0xCFC3A4, 0x3A2416, h -> {
            h.scallop = 0.14;
            h.hole = 0.2;
            h.extra = (x, y) -> Math.abs(y % 5) < 0.4 ? rgb(0xA83232) : 0;
        });
        hide(l, "umbrella", "Regenschirm", "Umbrella", 1.1, 0x2A2A30, 0xD6202F, 0xFF5A66, 0x2A2A30, h -> {
            h.size = 0.85;
            h.scallop = 0.22;
            h.thick = 0.7;
        });
        hide(l, "zombie", "Zombieschwinge", "Zombie wing", 0.8, 0x3A4A2C, 0x55703E, 0x7C9A58, 0xD8D4BC, h -> {
            h.hole = 0.34;
            h.extra = (x, y) -> noise(x * 0.7, y * 0.7, 14) > 0.78 ? rgb(0x7A2A26) : 0;
        });

        Wings.add(l, "goldfly", "Goldfalter", "Golden butterfly", 1.4, () -> butterfly(1, true, plain(0xFFF3B0, 0xF2B632, 0x6B4410, 0xFFF8DC)));
        Wings.add(l, "jadefly", "Jadefalter", "Jade butterfly", 1.4, () -> butterfly(1, false, plain(0xD6FFE4, 0x2BC47A, 0x0E3A2A, 0xC8FFE0)));
        Wings.add(l, "ghostfly", "Geisterfalter", "Ghost butterfly", 1.2, () -> butterfly(1, true, (x, y, up, e, r) -> e > 0.85 ? glow(0xE6FBFF) : vein(x, y) ? glass(0xFFFFFF, 0.6) : glass(0x9FE0FF, 0.3)));
        Wings.add(l, "nightfly", "Sternenfalter", "Starlight butterfly", 1.2, () -> butterfly(1, false, (x, y, up, e, r) ->
            e > 0.86 ? rgb(0x0B0A1C) : hash(Math.floor(x * 2), Math.floor(y * 2), 5) > 0.95 ? glow(0xFFFFFF) : grad(noise(x * 0.35, y * 0.35, 2), 0x14103A, 0x3A1F8C, 0xB23FB8)));
        Wings.add(l, "rainbowfly", "Regenbogenfalter", "Rainbow butterfly", 1.5, 0.1f, () -> butterfly(1, false, (x, y, up, e, r) -> e > 0.84 || vein(x, y) ? rgb(0x15131C) : glow(hsv(r * 0.8, 0.75, 1))));
        Wings.add(l, "bee", "Bienenflügel", "Bee wings", 2.6, () -> butterfly(0.62, false, (x, y, up, e, r) -> e > 0.85 ? rgb(0x4A3A20) : vein(x, y) ? glass(0x6B5A34, 0.8) : glass(0xFFF2C8, 0.45)));

        Wings.add(l, "diamond", "Diamant", "Diamond", 0.5, () -> blades(fan(6, 74, -56, 18, 12, 3), 0.5, 24, (x, y, t, d, i) -> d > 0.55 ? rgb(0xFFFFFF) : d > 0 ? rgb(0x8CFBFF) : d > -0.6 ? rgb(0x38D6E8) : rgb(0x1892A8), null));
        Wings.add(l, "topaz", "Topas", "Topaz", 0.5, () -> blades(fan(6, 74, -56, 18, 12, 3), 0.5, 24, (x, y, t, d, i) -> d > 0.55 ? rgb(0xFFF6D0) : d > 0 ? rgb(0xFFC83A) : d > -0.6 ? rgb(0xF09A1C) : rgb(0xA85A0C), null));
        Wings.add(l, "prism", "Prisma", "Prism", 0.6, 0.15f, () -> blades(fan(7, 78, -60, 20, 13, 2.6), 0.45, 25, (x, y, t, d, i) -> Math.abs(d) > 0.8 ? glow(0xFF8AC8) : glass(hsv(i / 7.0, 0.6, 1), 0.6), null));
        Wings.add(l, "lightning", "Blitze", "Lightning", 0.8, () -> new Vox(0, -16, -0.25, 28, 22, 0.25, 0.5).fill((x, y, z) -> {
            for (int k = 0; k < 4; k++) {
                double px = 1, py = 0, an = Math.toRadians(52 - k * 34);
                for (int j = 0; j < 5; j++) {
                    double b = an + (j % 2 == 0 ? 0.55 : -0.55), qx = px + Math.cos(b) * 5.2, qy = py + Math.sin(b) * 5.2, q = line(x, y, px, py, qx, qy), w = 1.4 - j * 0.2;
                    if (q < w * 0.45) return glow(0xFFFFFF);
                    if (q < w) return glow(0x6BC8FF);
                    px = qx;
                    py = qy;
                }
            }
            return 0;
        }));
        Wings.add(l, "tentacle", "Tentakel", "Tentacles", 1.1, () -> new Vox(0, -16, -0.5, 26, 20, 0.5, 0.5).fill((x, y, z) -> {
            for (int k = 0; k < 5; k++) {
                double an = Math.toRadians(58 - k * 30), ux = Math.cos(an), uy = Math.sin(an), u = x * ux + y * uy, s = -x * uy + y * ux + Math.sin(u * 0.45 + k) * 1.7, w = 1.9 - u * 0.07;
                if (u > 0 && u < 23 && Math.abs(s) < w) return s < -w * 0.3 && Math.floorMod((int) Math.floor(u), 2) == 0 ? rgb(0xF0B8D8) : rgb(s < 0 ? 0x7A2E6E : 0x9C4090);
            }
            return 0;
        }));
        Wings.add(l, "spider", "Spinnenbeine", "Spider legs", 0.7, () -> new Vox(0, -20, -0.5, 22, 18, 0.5, 0.5).fill((x, y, z) -> {
            for (int k = 0; k < 4; k++) {
                double ky = 12 - k * 5, kx = 11 + Math.sin(k * 1.2) * 2, ex = kx + 7, ey = ky - 11 - k * 1.2;
                double q = line(x, y, 0.5, 1 - k, kx, ky), e = line(x, y, kx, ky, ex, ey);
                if (q < 0.9 || e < 0.75 - Math.max(0, (ky - y)) * 0.03) return Math.hypot(x - kx, y - ky) < 1.3 ? rgb(0x8A1220) : rgb(0x1E1A22);
            }
            return 0;
        }));
        Wings.add(l, "arrows", "Pfeile", "Arrows", 0.5, () -> blades(fan(7, 72, -58, 22, 14, 1.5), 0.9, 26, (x, y, t, d, i) -> t > 0.86 ? rgb(0xD7DEE6) : t < 0.2 ? Math.abs(d) < 0.9 ? rgb(0xF4F2EE) : 0 : Math.abs(d) < 0.36 ? rgb(0x7A4F2E) : 0, null));
        Wings.add(l, "cards", "Spielkarten", "Playing cards", 0.7, () -> new Vox(0, -12, -0.25, 25, 20, 0.25, 0.5).fill((x, y, z) -> {
            for (int k = 4; k >= 0; k--) {
                double an = Math.toRadians(60 - k * 27), cx = 1 + Math.cos(an) * 13, cy = 2 + Math.sin(an) * 13, u = (x - cx) * Math.cos(an) + (y - cy) * Math.sin(an), s = -(x - cx) * Math.sin(an) + (y - cy) * Math.cos(an);
                if (Math.abs(u) < 5 && Math.abs(s) < 3.4) {
                    if (Math.abs(u) > 4.5 || Math.abs(s) > 2.9) return rgb(0xC9C4D4);
                    boolean red = k % 2 == 0;
                    return (red ? heart(s, u, 1.9) < 0 : Math.abs(u) + Math.abs(s) * 1.2 < 2) ? rgb(red ? 0xD6202F : 0x17131A) : rgb(0xFBFAF7);
                }
            }
            return 0;
        }));
        Wings.add(l, "gears", "Uhrwerk", "Clockwork", 0.5, () -> new Vox(0, -13, -0.5, 26, 18, 0.5, 0.5).fill((x, y, z) -> {
            double[][] gs = {{6, 3, 5}, {14, 8, 5.4}, {21, 5, 3.6}, {12, -4, 4}, {19, -2.6, 2.8}};
            for (int k = 0; k < gs.length; k++) {
                double[] g = gs[k];
                double q = Math.hypot(x - g[0], y - g[1]), w = Math.atan2(y - g[1], x - g[0]), r = g[2] + (Math.cos(w * Math.round(g[2] * 2.2)) > 0 ? 0.6 : -0.3);
                if (q < r) return q < 0.9 ? rgb(0x3A2416) : q < g[2] * 0.35 ? rgb(0xE5C066) : q < g[2] * 0.68 && Math.cos(w * 3) < 0.5 ? 0 : rgb(k % 2 == 0 ? 0xC98A3A : 0xA8AEB8);
            }
            return 0;
        }));
        Wings.add(l, "kite", "Papierflieger", "Paper plane", 0.6, () -> new Vox(0, -8, -0.5, 24, 14, 0.5, 0.5).fill((x, y, z) -> {
            double t = x / 23;
            return y < 10 - t * 2 && y > -5 + t * 12 + 0 ? Math.abs(y - (4 + t * 3)) < 0.35 ? rgb(0xB9C2D6) : y > 4 + t * 3 ? rgb(0xFFFFFF) : rgb(0xDFE5F0) : 0;
        }));
        Wings.add(l, "fins", "Haiflossen", "Shark fins", 0.8, () -> blades(List.of(new Wings.B(0, 2, 34, 20, 5.5), new Wings.B(0, -3, -30, 15, 4)), 0.3, 22, (x, y, t, d, i) -> Math.abs(d) > 0.85 ? rgb(0x3E5568) : d < -0.3 ? rgb(0xDCE6EE) : rgb(0x5E7C94), null));
        Wings.add(l, "coral", "Koralle", "Coral", 0.7, () -> new Vox(0, -14, -0.5, 24, 18, 0.5, 0.5).fill((x, y, z) -> {
            double best = 9;
            int col = 0xFF6F91;
            for (int k = 0; k < 4; k++) {
                double an = Math.toRadians(56 - k * 36), ax = Math.cos(an), ay = Math.sin(an);
                double q = line(x, y, 0, 0, ax * 18, ay * 18);
                for (int j = 1; j < 4; j++) for (int e = -1; e < 2; e += 2) {
                    double bx = ax * j * 5, by = ay * j * 5, bn = an + e * 0.75;
                    q = Math.min(q, line(x, y, bx, by, bx + Math.cos(bn) * (7 - j), by + Math.sin(bn) * (7 - j)) + 0.1);
                }
                if (q < best) {
                    best = q;
                    col = new int[]{0xFF6F91, 0xFF9A5A, 0xD45CE0, 0xFFC94A}[k];
                }
            }
            return best < 0.95 ? best > 0.6 ? shade(rgb(col), 0.8) : rgb(col) : 0;
        }));
        Wings.add(l, "notes", "Notenblatt", "Sheet music", 0.8, () -> new Vox(0, -10, -0.25, 25, 16, 0.25, 0.5).fill((x, y, z) -> {
            double c = 3 + 3 * Math.sin(x * 0.28), q = y - c;
            for (int k = 0; k < 3; k++) {
                double nx = 5 + k * 7, ny = 3 + 3 * Math.sin(nx * 0.28) + (k % 2 == 0 ? 1.5 : -2);
                if (ell(x - nx, y - ny, 0, 1.7, 1.2, 1) < 1 || Math.abs(x - nx - 1.3) < 0.35 && y > ny && y < ny + 6 || y > ny + 4.4 && y < ny + 6 && x > nx + 1 && x < nx + 3.4) return glow(0xFFD84A);
            }
            for (int k = -2; k < 3; k++) if (Math.abs(q - k * 2) < 0.28) return glow(0xB58BFF);
            return 0;
        }));
        Wings.add(l, "bananas", "Bananen", "Bananas", 0.9, () -> new Vox(0, -12, -1, 22, 18, 1, 0.5).fill((x, y, z) -> {
            for (int k = 0; k < 4; k++) {
                double an = Math.toRadians(60 - k * 36), u = x * Math.cos(an) + y * Math.sin(an), s = -x * Math.sin(an) + y * Math.cos(an) - Math.pow((u - 10) / 6, 2) * 1.6, w = 1.9 * Math.sqrt(Math.max(0, 1 - Math.pow((u - 10) / 9.6, 2)));
                if (u > 0.6 && u < 19.6 && Math.abs(s) < w) return u < 2.2 || u > 18.6 ? rgb(0x6B4A1E) : s > w * 0.4 ? rgb(0xE5B82E) : rgb(0xFFDE4A);
            }
            return 0;
        }));
        Wings.add(l, "flakes", "Schneekristalle", "Snow crystals", 0.6, () -> new Vox(0, -14, -0.25, 26, 18, 0.25, 0.5).fill((x, y, z) -> {
            for (double[] f : new double[][]{{9, 5, 8}, {19, 9, 5}, {9, -8, 5}, {18, -2, 4.4}}) {
                double q = Math.hypot(x - f[0], y - f[1]), w = Math.atan2(y - f[1], x - f[0]) / TAU * 6, k = Math.abs(w - Math.round(w)) / 6 * TAU * q;
                if (q < f[2] && (k < 0.4 || Math.abs(k - (q - f[2] * 0.45) * 0.6) < 0.35 && q > f[2] * 0.45 && q < f[2] * 0.8)) return glow(q < f[2] * 0.4 ? 0xFFFFFF : 0xBFEAFF);
            }
            return 0;
        }));
    }

    // ------------------------------------------------------------------ halos

    private static void halo(List<Wear> l, String id, String de, String en, Wear.Part... parts) {
        Things.add(l, Slot.HALO, id, de, en, parts);
    }

    private static Supplier<Vox> studded(int n, double r, int band, Vox.F paint) {
        return () -> {
            Vox v = ringBox(r + 3).ring(0, 0, 0, r, 0.5, band);
            for (int i = 0; i < n; i++) {
                double a = i * TAU / n, x = Math.cos(a) * r, z = Math.sin(a) * r;
                v.ball(x, 0, z, 1.2, paint.at((float) x, i, (float) z));
            }
            return v;
        };
    }

    private static void halos(List<Wear> l) {
        Anim up = above(11.5, 0.5);
        halo(l, "pearl", "Perlenkranz", "Pearl halo", head(studded(14, 5.2, rgb(0xD9D3C8), (x, y, z) -> rgb(0xFFFFFF))).anim(up));
        halo(l, "ruby", "Rubinkranz", "Ruby halo", head(studded(8, 5.2, rgb(0xE5B94E), (x, y, z) -> glow(0xFF2A4A))).anim(up));
        halo(l, "sapphire", "Saphirkranz", "Sapphire halo", head(studded(8, 5.2, rgb(0xD7DEE6), (x, y, z) -> glow(0x2A7BFF))).anim(up));
        halo(l, "emerald", "Smaragdkranz", "Emerald halo", head(studded(8, 5.2, rgb(0xE5B94E), (x, y, z) -> glow(0x1FE07A))).anim(up));
        halo(l, "candyring", "Bonbonring", "Candy halo", head(ring(5.2, 0.9, (x, y, z) -> Math.floorMod((int) Math.floor(angle(x, z) * 20 + y * 0.4), 2) == 0 ? rgb(0xF23A5A) : rgb(0xFFF8F5))).anim(up));
        halo(l, "bee", "Bienenring", "Bee halo", head(ring(5.2, 0.9, (x, y, z) -> Math.floorMod((int) Math.floor(angle(x, z) * 16), 2) == 0 ? rgb(0xF7C63C) : rgb(0x221A12))).anim(up));
        halo(l, "lava", "Lavaring", "Lava halo", head(ring(5.2, 1, (x, y, z) -> noise(x, y, z) > 0.52 ? glow(0xFF8A1F) : rgb(0x2A1410))).anim(up), head(() -> sprite(0.35, Heads.FLAME, glow(0xFF5A14), glow(0xFFB52E), glow(0xFFF3B0))).copies(8).anim(orbit(8, 5.2, 13, 0.5, 0, 0.3)));
        halo(l, "water", "Wasserring", "Water halo", head(ring(5.2, 1, (x, y, z) -> y > 0.4 ? glass(0xE6FBFF, 0.8) : glass(0x2A9CF0, 0.6))).anim(up), head(() -> sprite(0.3, Heads.DROP, glow(0x5AC8FF), glow(0xFFFFFF))).copies(6).anim((m, c, i) -> {
            double p = (c.t() * 0.5 + i / 6.0) % 1, q = i * TAU / 6;
            m.translate((float) (Math.cos(q) * 5.2), (float) (11 - p * 4), (float) (Math.sin(q) * 5.2)).scale((float) (1 - p * 0.7));
        }));
        halo(l, "galaxyring", "Galaxiering", "Galaxy halo", head(ring(5.4, 1.1, (x, y, z) -> hash(x * 2, y * 2, z * 2) > 0.93 ? glow(0xFFFFFF) : glow(grad(noise(x * 0.4, y * 0.4, z * 0.4), 0x2A1458, 0x7A2BD6, 0xE04BD0) & 0xFFFFFF))).anim(up));
        halo(l, "circuit", "Schaltkreis", "Circuit halo", head(ring(5.2, 0.8, (x, y, z) -> Math.floorMod((int) Math.floor(angle(x, z) * 30), 3) == 0 ? glow(0x2BFFA0) : rgb(0x0E2A22))).anim(up), head(() -> new Vox(-0.5, -0.5, -0.5, 0.5, 0.5, 0.5, 0.5).fill((x, y, z) -> glow(0xB8FFE0))).copies(4).anim(orbit(4, 7, 11.5, -1.4, 1, 0.2)));
        halo(l, "runes", "Runenring", "Rune halo", head(() -> new Vox(-7, -0.5, -7, 7, 0.5, 7, 0.5).fill((x, y, z) -> {
            double q = Math.hypot(x, z), w = Math.atan2(z, x) / TAU * 16;
            return Math.abs(q - 6.4) < 0.3 || Math.abs(q - 4) < 0.3 ? glow(0xB04BFF) : q > 4.5 && q < 6 && hash(Math.floor(w * 3), Math.floor(q * 2), 3) > 0.55 && Math.abs(w - Math.round(w)) < 0.36 ? glow(0xE6C0FF) : 0;
        })).anim((m, c, i) -> m.translate(0f, 12f, 0f).rotateX(0.18f).rotateY(c.t() * 0.6f)));
        halo(l, "sword", "Schwertkranz", "Sword halo", head(() -> sprite(0.4, ".a./.a./.a./.a./.a./bbb/.c.", rgb(0xDDE7EF), rgb(0xE5B94E), rgb(0x5B3A22))).copies(8).anim((m, c, i) -> {
            double q = c.t() * 0.6 + i * TAU / 8;
            m.translate((float) (Math.cos(q) * 5.6), 12.5f, (float) (Math.sin(q) * 5.6));
        }));
        halo(l, "hologram", "Hologramm", "Hologram halo", head(ring(5.2, 0.5, (x, y, z) -> glow(0x35F2FF))).copies(3).anim((m, c, i) -> {
            float k = (c.t() * 0.4f + i / 3f) % 1f;
            m.translate(0f, 10.5f + k * 4f, 0f).scale(1f - k * 0.5f);
        }));
        halo(l, "atom", "Atom", "Atom", head(ring(5, 0.35, (x, y, z) -> glow(0x7DF3FF))).copies(3).anim((m, c, i) -> m.translate(0f, 14.5f, 0f).rotateY(i * 2.09f + c.t() * 0.4f).rotateX(1.1f)),
            head(() -> new Vox(-1.5, -1.5, -1.5, 1.5, 1.5, 1.5, 0.5).ball(0.4, 0, 0, 1, rgb(0xFF4A5A)).ball(-0.6, 0.3, 0.4, 0.9, rgb(0x4A8CFF))).anim(above(14.5, 2)),
            head(() -> new Vox(-0.5, -0.5, -0.5, 0.5, 0.5, 0.5, 0.5).fill((x, y, z) -> glow(0xFFFFFF))).copies(3).anim((m, c, i) -> m.translate(0f, 14.5f, 0f).rotateY(i * 2.09f + c.t() * 0.4f).rotateX(1.1f).rotateY(c.t() * 3 + i).translate(5f, 0f, 0f)));
        halo(l, "snow", "Schneekranz", "Snow halo", head(() -> sprite(0.4, Heads.FLAKE, glow(0xCDEFFF), glow(0xFFFFFF))).copies(6).anim(orbit(6, 5.4, 11.8, 0.6, 0.8, 0.6)));
        halo(l, "flamering", "Seelenkranz", "Soul crown", head(() -> sprite(0.4, Heads.FLAME, glow(0x1E9CC8), glow(0x53E0F5), glow(0xE6FFFF))).copies(8).anim(orbit(8, 5, 11.5, 0.7, 0, 0.3)));
        halo(l, "notes", "Notenkranz", "Music halo", head(() -> sprite(0.4, Heads.NOTE, glow(0xC87BFF))).copies(5).hue(0.15f).anim(orbit(5, 5.6, 12, 0.8, 0.4, 0.9)));
        halo(l, "bolts", "Blitzkranz", "Lightning halo", head(() -> sprite(0.4, Heads.BOLT, glow(0xFFE84A))).copies(6).anim(orbit(6, 5.4, 12, 1.1, 0, 0.5)));
        halo(l, "skulls", "Totenkranz", "Skull halo", head(() -> sprite(0.4, Heads.SKULL, rgb(0xEDE6D4), glow(0xFF3030))).copies(5).anim(orbit(5, 5.8, 12, 0.6, 0, 0.5)));
        halo(l, "pearls", "Enderperlen", "Ender pearls", head(() -> new Vox(-1.5, -1.5, -1.5, 1.5, 1.5, 1.5, 0.5).ball(0, 0, 0, 1.4, rgb(0x0F5A4A)).ball(0.4, 0.4, -0.6, 0.9, glow(0x2FE0A8))).copies(6).anim(orbit(6, 5.6, 12, 0.8, 1, 0.6)));
        halo(l, "fish", "Fischschwarm", "School of fish", head(() -> sprite(0.4, "...aaa..a/.aaaaaaaa/acaaaabaa/.aaaaaaaa/...aaa..a", rgb(0xFF8A2E), rgb(0xFFFFFF), rgb(0x17131A))).copies(5).anim((m, c, i) -> {
            double q = -c.t() * 0.8 + i * TAU / 5;
            m.translate((float) (Math.cos(q) * 6), 11.5f + 0.8f * (float) Math.sin(c.t() * 2 + i * 2), (float) (Math.sin(q) * 6)).rotateY((float) (-q + Math.PI / 2 + Math.PI));
        }));
        halo(l, "eyes", "Wachende Augen", "Watching eyes", head(() -> new Vox(-1.5, -1.5, -1.5, 1.5, 1.5, 1.5, 0.5).ball(0, 0, 0, 1.4, rgb(0xF7F5F2)).tint((x, y, z) -> z < -0.7 ? Math.hypot(x, y) < 0.5 ? rgb(0x15131A) : Math.hypot(x, y) < 1 ? glow(0xE5484D) : 0 : 0)).copies(5).anim((m, c, i) -> {
            double q = c.t() * 0.5 + i * TAU / 5;
            m.translate((float) (Math.cos(q) * 5.6), 12f + 0.5f * (float) Math.sin(c.t() * 2 + i), (float) (Math.sin(q) * 5.6)).rotateY((float) (-q - Math.PI / 2));
        }));
        halo(l, "square", "Viereck", "Square halo", head(() -> new Vox(-6, -0.5, -6, 6, 0.5, 6, 0.5).fill((x, y, z) -> Math.max(Math.abs(x), Math.abs(z)) > 4.8 ? glow(0xFFF3B0) : 0)).anim(above(11.5, 0.6)));
        halo(l, "hex", "Sechseck", "Hexagon", head(() -> new Vox(-6, -0.5, -6, 6, 0.5, 6, 0.5).fill((x, y, z) -> {
            double q = Math.max(Math.abs(x) * 0.87 + Math.abs(z) * 0.5, Math.abs(z));
            return q > 4.2 && q < 5.2 ? glow(0x2BF0C8) : 0;
        })).anim(above(11.5, 0.6)));
        halo(l, "starring", "Sternenreif", "Star ring", head(() -> new Vox(-7, -0.5, -7, 7, 0.5, 7, 0.5).fill((x, y, z) -> {
            double q = star(x, z, 6.8, 5, 0.45);
            return q < 1 && q > 0.72 ? glow(0xFFD84A) : 0;
        })).anim(above(11.8, 0.7)));
        halo(l, "heartring", "Herzreif", "Heart ring", head(() -> new Vox(-7, -0.5, -7, 7, 0.5, 7, 0.5).fill((x, y, z) -> heart(x, z, 5.4) < 0 && heart(x, z, 4.4) > 0 ? glow(0xFF4F8B) : 0)).anim(above(11.8, 0.7)));
        halo(l, "infinity", "Unendlich", "Infinity", head(() -> new Vox(-8, -4, -0.5, 8, 4, 0.5, 0.5).fill((x, y, z) -> Math.abs(Math.hypot(Math.abs(x) - 3.6, y) - 2.8) < 0.6 ? glow(0xFF7AD0) : 0)).hue(0.12f).anim(above(14, 0.7)));
        halo(l, "tornado", "Wirbelsturm", "Tornado", head(ring(3, 0.5, (x, y, z) -> Math.sin(angle(x, z) * 12) > -0.6 ? glass(0xDDE7F5, 0.75) : 0)).copies(6).anim((m, c, i) -> m.translate((float) (0.5 * Math.sin(c.t() * 2 + i)), 9.6f + i * 1.3f, (float) (0.5 * Math.cos(c.t() * 2 + i))).rotateY(c.t() * (4 - i * 0.3f)).scale(0.4f + i * 0.3f, 1f, 0.4f + i * 0.3f)));
    }

    // ------------------------------------------------------------------ hats

    private static void hat(List<Wear> l, String id, String de, String en, Wear.Part... parts) {
        Things.add(l, Slot.HAT, id, de, en, parts);
    }

    private static Vox cap() {
        return new Vox(-9, 2, -9, 9, 22, 9, 0.5);
    }

    private static void hats(List<Wear> l) {
        hat(l, "diamondcrown", "Diamantkrone", "Diamond crown", head(() -> Heads.crown(0x8CF3FF, 0xFFFFFF, 3.2, 8)));
        hat(l, "rosecrown", "Roségoldkrone", "Rose gold crown", head(() -> Heads.crown(0xF0B09A, 0xFF5A8C, 2.6, 8)));
        hat(l, "voidcrown", "Krone der Leere", "Void crown", head(() -> Heads.crown(0x1E1430, 0xB04BFF, 3.6, 6)));
        hat(l, "bonecrown", "Knochenkrone", "Bone crown", head(() -> Heads.crown(0xE8E0CC, 0x2BFFA0, 3.4, 7)));
        hat(l, "rgbcrown", "RGB-Krone", "RGB crown", head(() -> Heads.crown(0x1B1922, 0xFF3D6E, 3, 8).tint((x, y, z) -> y < 7 ? glow(0xFF3D6E) : 0)).hue(0.2f));
        hat(l, "sombrero", "Sombrero", "Sombrero", head(() -> Heads.dome(cap(), 7.6, 4.8, 6, (x, y, z) -> y < 9.2 ? rgb(0xD6202F) : rgb(0xE5C07A)).fill((x, y, z) -> {
            double q = Math.hypot(x, z);
            return q < 8.8 && q > 3 && y > 7.4 + (q > 7.4 ? 0.8 : 0) && y < 8.6 + (q > 7.4 ? 1 : 0) ? q > 8 ? rgb(0x2E8A4A) : q > 7 ? rgb(0xD6202F) : rgb(0xE5C07A) : 0;
        })));
        hat(l, "fez", "Fes", "Fez", head(() -> cap().cyl(0, 0, 8, 13, 3.8, 3, rgb(0xB3182A)).rod(0, 13, 0, 3.4, 12.6, 0, 0.3, 0.3, rgb(0x17131A)).rod(3.4, 12.6, 0, 3.6, 9, 0, 0.3, 0.6, rgb(0x17131A))));
        hat(l, "jester", "Narrenkappe", "Jester hat", head(() -> Heads.dome(cap(), 6.8, 4.9, 3.4, (x, y, z) -> x > 0 ? rgb(0x7C3AED) : rgb(0xF2C544)).rod(3, 9, 0, 7, 12, 0, 2, 1, rgb(0x7C3AED)).rod(7, 12, 0, 8, 8, 0, 1, 0.5, rgb(0x7C3AED)).rod(-3, 9, 0, -7, 12, 0, 2, 1, rgb(0xF2C544)).rod(-7, 12, 0, -8, 8, 0, 1, 0.5, rgb(0xF2C544)).ball(8, 7.4, 0, 0.9, glow(0xFFE98A)).ball(-8, 7.4, 0, 0.9, glow(0xFFE98A))));
        hat(l, "cone", "Verkehrshütchen", "Traffic cone", head(() -> cap().box(-5, 8, -5, 5, 9, 5, rgb(0xE5641E)).cyl(0, 0, 9, 18, 3.6, 0.8, rgb(0xF2711E)).tint((x, y, z) -> y > 11 && y < 12.6 || y > 14.4 && y < 15.6 ? rgb(0xF7F5F2) : 0)));
        hat(l, "bucket", "Eimer", "Bucket", head(() -> cap().cyl(0, 0, 4.6, 12, 6.2, 4.8, rgb(0xAEB8C4)).tint((x, y, z) -> y < 5.4 ? rgb(0x8894A2) : 0).fill((x, y, z) -> y < 8 && Math.max(Math.abs(x), Math.abs(z)) < 4.4 ? Vox.ERASE : 0)));
        hat(l, "detective", "Detektiv", "Detective", head(() -> Heads.dome(cap(), 7.4, 5, 4.4, (x, y, z) -> Math.floorMod((int) Math.floor(x) + (int) Math.floor(z), 2) == 0 ? rgb(0x8A6A48) : rgb(0x6E5236)).fill((x, y, z) -> y > 7 && y < 8 && Math.abs(x) < 3.6 && Math.abs(z) > 4 && Math.abs(z) < 7.4 ? rgb(0x6E5236) : 0).ball(0, 12, 0, 0.9, rgb(0x5B3A22))));
        hat(l, "police", "Polizei", "Police", head(() -> Heads.dome(cap(), 8, 5.4, 3.4, (x, y, z) -> rgb(0x1E2C5A)).box(-4.6, 7, -4.8, 4.6, 8.4, 4.8, rgb(0x17131A)).box(-4, 7, -7, 4, 7.6, -4.6, rgb(0x17131A)).box(-1, 8.6, -5.6, 1, 10.6, -4.8, rgb(0xF2C544))));
        hat(l, "fire", "Feuerwehr", "Firefighter", head(() -> Heads.dome(cap(), 6.6, 5.2, 5, (x, y, z) -> Math.abs(x) < 0.6 ? rgb(0xF2C544) : rgb(0xC41E2E)).fill((x, y, z) -> y > 6.4 && y < 7.4 && Math.hypot(x, z - 1.4) < 7.4 ? rgb(0xA01424) : 0).box(-1.5, 8, -5.8, 1.5, 10.6, -4.6, rgb(0xF2C544))));
        hat(l, "construction", "Bauhelm", "Hard hat", head(() -> Heads.dome(cap(), 6.8, 5, 4.4, (x, y, z) -> Math.abs(x) < 0.8 ? rgb(0xE0A81C) : rgb(0xF7C63C)).box(-4.6, 6.8, -7, 4.6, 7.4, -4.4, rgb(0xF7C63C))));
        hat(l, "pilot", "Fliegermütze", "Aviator", head(() -> Heads.dome(cap(), 5, 5, 4.6, (x, y, z) -> rgb(0x6B4426)).box(-5, 1.5, -2, -4.2, 6, 2, rgb(0x5B3A22)).box(4.2, 1.5, -2, 5, 6, 2, rgb(0x5B3A22)).fill((x, y, z) -> z < -3.8 && z > -5.6 && Math.hypot(Math.abs(x) - 2, y - 8) < 1.8 ? Math.hypot(Math.abs(x) - 2, y - 8) < 1.2 ? glass(0x8CE0FF, 0.8) : rgb(0xC9973F) : 0)));
        hat(l, "nurse", "Samthut", "Velvet hat", head(() -> cap().cyl(0, 0, 8, 11, 4.4, 4, rgb(0x6B1F4A)).cyl(0, 0, 7.6, 8.4, 7, 7, rgb(0x7C2A58)).cyl(0, 0, 8.4, 9.4, 4.6, 4.5, rgb(0x17131A)).ball(3.6, 9.4, -2.4, 1.2, rgb(0xE5B94E))));
        hat(l, "samurai", "Samuraihelm", "Samurai helmet", head(() -> Heads.dome(cap(), 6, 5.4, 4.8, (x, y, z) -> rgb(0x1E1A22)).fill((x, y, z) -> y > 3.4 && y < 6.4 && Math.hypot(x, z) > 4.8 && Math.hypot(x, z) < 6.4 + (6.4 - y) * 0.3 && z > -2.4 ? Math.floorMod((int) Math.floor(y), 2) == 0 ? rgb(0xA01428) : rgb(0x1E1A22) : 0).rod(1, 8.6, -5, 4.6, 14, -5.4, 0.8, 0.4, rgb(0xE5B94E)).rod(-1, 8.6, -5, -4.6, 14, -5.4, 0.8, 0.4, rgb(0xE5B94E)).ball(0, 8.4, -5, 1.1, rgb(0xE5B94E))));
        hat(l, "spartan", "Spartaner", "Spartan helmet", head(() -> cap().fill((x, y, z) -> {
            double q = Math.max(Math.abs(x), Math.abs(z));
            if (q > 5 || y > 9 || q < 4.5 && y < 8.4) return 0;
            if (z < -4 && y < 5.4 && y > 2.4 && Math.abs(Math.abs(x) - 2) < 1.4) return 0;
            if (z < -4 && Math.abs(x) < 0.8 && y < 3) return 0;
            return rgb(q > 4.8 ? 0xC9973F : 0xA87A2E);
        }).fill((x, y, z) -> Math.abs(x) < 1 && y > 8 - Math.max(0, z - 4) * 1.4 && Math.hypot(y - 7, z) < 6.6 && Math.hypot(y - 7, z) > 2 && y > 4 && z > -5 ? rgb(0xC41E2E) : 0)));
        hat(l, "birthday", "Geburtstagstorte", "Birthday cake", head(() -> cap().cyl(0, 0, 8, 12, 4.8, 4.8, rgb(0xF7E2C4)).tint((x, y, z) -> y > 11 - Math.abs(Math.sin(Math.atan2(z, x) * 5)) ? rgb(0xFF9CC2) : y > 9.4 && y < 10 ? rgb(0xB3302A) : 0).cyl(0, 0, 12, 15, 0.5, 0.5, rgb(0x8CC8FF)).cyl(2.4, 0, 12, 14.4, 0.5, 0.5, rgb(0xFFE04A)).cyl(-2.4, 0, 12, 14.4, 0.5, 0.5, rgb(0x9CFF9A)).ball(0, 15.6, 0, 0.7, glow(0xFFC23A)).ball(2.4, 15, 0, 0.7, glow(0xFFC23A)).ball(-2.4, 15, 0, 0.7, glow(0xFFC23A))));
        hat(l, "burger", "Burger", "Burger", head(() -> cap().cyl(0, 0, 8, 9.4, 5, 5, rgb(0xD9964A)).cyl(0, 0, 9.4, 10.6, 5.4, 5.4, rgb(0x5B3018)).cyl(0, 0, 10.6, 11.2, 5.8, 5.8, rgb(0x5FBF4A)).fill((x, y, z) -> y > 11 && y < 11.6 && Math.max(Math.abs(x), Math.abs(z)) < 4.6 ? rgb(0xFFC93A) : y > 11.4 && ell(x, y - 11.4, z, 5.4, 4, 5.4) < 1 ? hash(x * 2, y * 2, z * 2) > 0.93 ? rgb(0xFFF1CC) : rgb(0xDE9A4C) : 0)));
        hat(l, "donut", "Donut", "Donut", head(() -> new Vox(-7, -3, -7, 7, 3, 7, 0.5).ring(0, 0, 0, 4, 2.1, rgb(0xD9A05A)).tint((x, y, z) -> y > -0.2 + 0.5 * Math.sin(Math.atan2(z, x) * 7) ? hash(x * 2, y * 2, z * 2) > 0.9 ? hsv(hash(x, y, z), 0.7, 1) : rgb(0xFF8AC0) : 0)).anim((m, c, i) -> m.translate(0f, 10f, 0f).rotateX(0.12f)));
        hat(l, "egg", "Spiegelei", "Fried egg", head(() -> cap().fill((x, y, z) -> y > 8 && y < 9 && Math.hypot(x, z) < 5.4 + 1.2 * Math.sin(Math.atan2(z, x) * 3 + 1) ? rgb(0xFDFBF5) : 0).ball(0.6, 9, -0.4, 2.2, 1.6, 2.2, rgb(0xFFC23A))));
        hat(l, "bulb", "Glühbirne", "Light bulb", head(() -> new Vox(-4, -4, -4, 4, 6, 4, 0.5).ball(0, 2, 0, 3.2, glass(0xFFF3A0, 0.8)).ball(0, 2, 0, 1.2, glow(0xFFFFFF)).cyl(0, 0, -3, -0.6, 1.4, 1.6, rgb(0x8894A2))).anim(above(13, 0)));
        hat(l, "exclaim", "Quest-Zeichen", "Quest mark", head(() -> sprite(0.8, ".aaa./.aaa./.aaa./.aaa./.aaa./..a../...../.aaa./.aaa.", glow(0xFFD84A))).anim(above(15, 1.6)));
        hat(l, "question", "Fragezeichen", "Question mark", head(() -> sprite(0.8, ".aaa./aa.aa/...aa/..aa./..a../...../..a../..a..", glow(0x8CF3FF))).anim(above(15, 1.6)));
        hat(l, "butterfly", "Schmetterling", "Butterfly", head(() -> sprite(0.6, Heads.BUTTER, rgb(0xFF8A3A), rgb(0x1A1210))).anim((m, c, i) -> m.translate(2.6f, 9.6f, -2f).rotateX(-0.9f).rotateZ(-0.3f).scale(0.5f + 0.5f * Math.abs((float) Math.sin(c.t() * 2)), 1f, 1f)));
        hat(l, "bow", "Schleife", "Hair bow", head(() -> cap().fill((x, y, z) -> {
            double q = Math.abs(x);
            return Math.abs(z) < 1 && q < 5 && Math.abs(y - 9.6) < (q < 0.9 ? 1 : 0.5 + q * 0.5) ? q < 0.9 ? rgb(0xC42A6A) : rgb(0xFF5A9C) : 0;
        })));
        hat(l, "antenna", "Alien-Fühler", "Alien antennae", head(() -> cap().rod(1.6, 8, 0, 3.6, 13, -1, 0.4, 0.4, rgb(0x5FBF4A)).rod(-1.6, 8, 0, -3.6, 13, -1, 0.4, 0.4, rgb(0x5FBF4A)).ball(3.7, 13.6, -1, 1.2, glow(0x9CFF6A)).ball(-3.7, 13.6, -1, 1.2, glow(0x9CFF6A))));
        hat(l, "demonhorns", "Flammenhörner", "Flaming horns", head(() -> cap().rod(3, 7.4, -2, 5.6, 11, -3, 1.4, 1, rgb(0x2A1214)).rod(5.6, 11, -3, 5, 15, -2.4, 1, 0.3, glow(0xFF6A14)).rod(-3, 7.4, -2, -5.6, 11, -3, 1.4, 1, rgb(0x2A1214)).rod(-5.6, 11, -3, -5, 15, -2.4, 1, 0.3, glow(0xFF6A14))));
        hat(l, "crystalhorns", "Kristallhörner", "Crystal horns", head(() -> cap().rod(2.6, 7.6, -1.6, 4.6, 14, -2.4, 1.4, 0.2, glass(0xB58BFF, 0.85)).rod(-2.6, 7.6, -1.6, -4.6, 14, -2.4, 1.4, 0.2, glass(0xB58BFF, 0.85)).rod(0, 8, -2, 0, 12, -3, 1, 0.2, glass(0xE6C9FF, 0.85))));
        hat(l, "afro", "Afro", "Afro", head(() -> cap().fill((x, y, z) -> ell(x, y - 8, z - 0.4, 7.4, 6.4, 6.8) < 0.92 + 0.1 * hash(x * 2, y * 2, z * 2) && (z > -3.6 || y > 7.6) && (y > 5 || z > -1) && !(Math.max(Math.abs(x), Math.abs(z)) < 4 && y < 7.6) ? shade(rgb(0x2E1E16), 0.8 + 0.4 * hash(x * 2, y * 2, z * 2)) : 0)));
        hat(l, "ponytail", "Pferdeschwanz", "Ponytail", head(() -> cap().ball(0, 7.4, 4.8, 1.4, rgb(0xE5484D)).rod(0, 7.4, 5, 0, 8.6, 8, 1.6, 1.8, rgb(0xC98A3A)).fill((x, y, z) -> 0)), head(() -> new Vox(-2, -9, -2, 2, 1, 2, 0.5).fill((x, y, z) -> Math.hypot(x, z) < 1.8 + y * 0.14 ? hash(x * 2, 1, z * 2) > 0.5 ? rgb(0xC98A3A) : rgb(0xB0762C) : 0)).anim((m, c, i) -> m.translate(0f, 8.4f, 7.4f).rotateX(-0.12f - 0.6f * c.run() + 0.05f * (float) Math.sin(c.t() * 2)).rotateZ(0.08f * (float) Math.sin(c.t() * 1.7))));
        hat(l, "saiyan", "Goldenes Stachelhaar", "Golden spiky hair", head(() -> {
            Vox v = cap();
            double[][] sp = {{0, 8, -1, 0, 18, 1, 3}, {2.6, 8, -1, 5.6, 16, 0, 2.4}, {-2.6, 8, -1, -5.6, 16, 0, 2.4}, {3.6, 7, 2, 8, 12.6, 3, 2.2}, {-3.6, 7, 2, -8, 12.6, 3, 2.2}, {0, 7, 4, 0, 14, 8, 2.6}, {1.6, 8, -3.6, 2.6, 11.6, -6, 1.4}, {-1.6, 8, -3.6, -2.6, 11.6, -6, 1.4}};
            for (double[] k : sp) v.rod(k[0], k[1], k[2], k[3], k[4], k[5], k[6], 0.2, glow(0xFFE04A));
            return v.tint((x, y, z) -> Math.floorMod((int) Math.floor(x * 1.3 + y * 0.3), 3) == 0 ? glow(0xF2B632) : 0);
        }));
        hat(l, "duckling", "Küken", "Chick", head(() -> cap().ball(0, 10, 0.4, 2.6, 2.2, 2.8, rgb(0xFFE04A)).ball(0, 12.4, -1.2, 1.8, rgb(0xFFE04A)).box(-0.6, 12, -3.6, 0.6, 12.6, -2.6, rgb(0xF28A1C)).box(0.8, 12.6, -2.8, 1.4, 13.2, -2, rgb(0x17131A)).box(-1.4, 12.6, -2.8, -0.8, 13.2, -2, rgb(0x17131A))));
        hat(l, "sleepcat", "Schlafende Katze", "Sleeping cat", head(() -> cap().ball(0, 9, 0.6, 4, 1.8, 3.2, rgb(0xE59A4A)).ball(2.4, 9.6, -1.8, 1.9, 1.5, 1.7, rgb(0xE59A4A)).box(3, 10.6, -2, 3.8, 12, -1.2, rgb(0xE59A4A)).box(1.2, 10.6, -2, 2, 12, -1.2, rgb(0xE59A4A)).rod(-3.6, 8.6, -1, 0, 8.6, -3, 0.8, 0.8, rgb(0xC97A30)).tint((x, y, z) -> x < 1 && Math.floorMod((int) Math.floor(x), 2) == 0 && y > 9.6 ? rgb(0xC97A30) : 0)));
    }

    // ------------------------------------------------------------------ faces

    private static void faces(List<Wear> l) {
        Slot s = Slot.FACE;
        add(l, s, "skimask", "Skibrille", "Ski goggles", head(() -> Heads.face().fill((x, y, z) -> z < -4.4 && z > -5.6 && Math.abs(x) < 4.2 && y > 3 && y < 6.4 ? Math.abs(x) > 3.6 || y < 3.6 || y > 5.8 ? rgb(0x22222A) : z < -5 ? grad((x + 4) / 8, 0xFF8A3A, 0xE04BD0, 0x5A6BFF) : 0 : 0)));
        add(l, s, "cyclops", "Zyklopenauge", "Cyclops eye", head(() -> Heads.face().fill((x, y, z) -> z < -4 && z > -5.4 && ell(x, y - 4.4, 0, 2.6, 2, 1) < 1 ? z < -4.8 && Math.hypot(x, y - 4.4) < 0.7 ? rgb(0x15131A) : z < -4.8 && Math.hypot(x, y - 4.4) < 1.4 ? glow(0x2BB4F0) : rgb(0xFBFAF7) : 0)));
        add(l, s, "tears", "Tränen", "Tears", head(() -> sprite(0.3, Heads.DROP, glow(0x5AC8FF), glow(0xFFFFFF))).copies(4).anim((m, c, i) -> {
            float p = (c.t() * 0.7f + i * 0.25f) % 1f;
            m.translate(i % 2 == 0 ? 2f : -2f, 3.4f - p * 4f, -4.7f).scale(1f - p * 0.5f);
        }));
        add(l, s, "anger", "Wutader", "Anger mark", head(() -> sprite(0.4, "a..a..a/.aa.aa./......./......./.aa.aa./a..a..a", glow(0xFF2A3A))).anim((m, c, i) -> m.translate(3.6f, 8f, -4.6f).scale(1f + 0.15f * (float) Math.sin(c.t() * 6))));
        add(l, s, "sweat", "Schweißtropfen", "Sweat drop", head(() -> sprite(0.5, Heads.DROP, glow(0x8CDCFF), glow(0xFFFFFF))).anim((m, c, i) -> m.translate(4.8f, 7f + 0.4f * (float) Math.sin(c.t() * 2), -3.4f)));
        add(l, s, "freckles", "Sommersprossen", "Freckles", head(() -> Heads.face().fill((x, y, z) -> z < -4.2 && z > -4.8 && Math.abs(Math.abs(x) - 2.4) < 1.3 && y > 2 && y < 3.4 && hash(x * 2, y * 2, 4) > 0.6 ? rgb(0xA8643A) : 0)));
        add(l, s, "warpaint", "Kriegsbemalung", "War paint", head(() -> Heads.face().fill((x, y, z) -> z < -4.2 && z > -4.8 && Math.abs(Math.abs(x) - 2.6) < 1.2 && (y > 2.5 && y < 3 || y > 1.5 && y < 2) ? rgb(0xC41E2E) : 0)));
        add(l, s, "scar", "Narbe", "Scar", head(() -> Heads.face().fill((x, y, z) -> z < -4.2 && z > -4.8 && line(x, y, -3.2, 6.6, -1, 1.8) < 0.35 ? rgb(0xB0564C) : 0)));
        add(l, s, "bandaid", "Pflaster", "Plaster", head(() -> Heads.face().fill((x, y, z) -> z < -4.2 && z > -4.8 && Math.abs(x) < 1.8 && Math.abs(y - 3.4) < 0.7 ? Math.abs(x) < 0.6 ? rgb(0xF2DCC0) : rgb(0xD9A878) : 0)));
        add(l, s, "clownnose", "Rote Nase", "Red nose", head(() -> Heads.face().ball(0, 3.2, -4.8, 1.2, glow(0xFF2A2A))));
        add(l, s, "pignose", "Schweinenase", "Pig snout", head(() -> Heads.face().box(-2, 1.6, -5.4, 2, 4, -4, rgb(0xF29CB4)).box(-1.4, 2.4, -5.6, -0.5, 3.4, -5, rgb(0xB0506C)).box(0.5, 2.4, -5.6, 1.4, 3.4, -5, rgb(0xB0506C))));
        add(l, s, "vampire", "Vampirzähne", "Vampire fangs", head(() -> Heads.face().fill((x, y, z) -> z < -4.2 && z > -4.8 && Math.abs(Math.abs(x) - 1) < (y - 0.2) * 0.5 && y < 1.4 && y > 0.2 ? rgb(0xFFFFFF) : 0)));
        add(l, s, "pipe", "Pfeife", "Pipe", head(() -> new Vox(-3, -1, -9, 3, 4, -3, 0.5).rod(1, 1.4, -4, 1.4, 0.8, -7, 0.4, 0.4, rgb(0x5B3A22)).cyl(1.4, -7.4, 0.2, 2.6, 0.9, 1, rgb(0x7A4B28)).ball(1.4, 2.6, -7.4, 0.5, glow(0xFF7A1C))), head(() -> new Vox(-1, -1, -1, 1, 1, 1, 0.5).ball(0, 0, 0, 0.9, glass(0xDDDDE5, 0.5))).copies(4).anim((m, c, i) -> {
            float p = (c.t() * 0.4f + i / 4f) % 1f;
            m.translate(1.4f + 0.6f * (float) Math.sin(c.t() + i), 3.4f + p * 6f, -7.4f).scale(0.4f + p * 0.7f);
        }));
        add(l, s, "lollipop", "Lolli", "Lollipop", head(() -> new Vox(-3, -1, -8, 4, 5, -3, 0.5).rod(0.8, 1.2, -4, 2, 2.4, -6, 0.3, 0.3, rgb(0xF7F5F2)).ball(2.2, 2.8, -6.4, 1.4, rgb(0xFF4F8B)).tint((x, y, z) -> Math.sin(Math.atan2(y - 2.8, x - 2.2) * 2 + Math.hypot(x - 2.2, y - 2.8) * 4) > 0.5 && Math.hypot(x - 2.2, y - 2.8) < 1.5 && z < -5 ? rgb(0xFFFFFF) : 0)));
        add(l, s, "rose", "Rose im Mund", "Rose", head(() -> new Vox(-4, -1, -7, 5, 4, -3, 0.5).rod(-3, 1, -4.8, 3, 1.4, -4.8, 0.35, 0.35, rgb(0x2E6B3A)).ball(3.6, 1.8, -4.8, 1.2, rgb(0xD6202F)).ball(3.8, 2, -5.4, 0.6, rgb(0x8A1220)).ball(0, 1.8, -5, 0.9, 0.4, 0.5, rgb(0x3F8A3A))));
        add(l, s, "hologlass", "Holo-Brille", "Holo glasses", head(() -> Heads.temples(Heads.face(), rgb(0x22222A)).fill((x, y, z) -> z < -4.6 && z > -5.2 && Math.abs(Math.abs(x) - 2.1) < 1.7 && y > 3.2 && y < 5.6 ? Math.floorMod((int) Math.floor(y * 2), 2) == 0 ? glass(0x35F2FF, 0.6) : glass(0xFF4FC4, 0.6) : 0)).hue(0.1f));
        add(l, s, "pixelglass", "Goldene Pixelbrille", "Golden shades", head(() -> Heads.temples(Heads.face(), rgb(0xE5B94E)).fill((x, y, z) -> z < -4.6 && z > -5.2 && Math.abs(x) < 4 && (y > 5 && y < 5.6 || Math.abs(Math.abs(x) - 2.1) < 1.6 && y > 3.4 && y < 5.6) ? y > 5 ? rgb(0xE5B94E) : Math.floorMod((int) Math.floor((x + y) * 1.2), 4) == 0 ? rgb(0xFFF6D6) : rgb(0xC98A1C) : 0)));
    }

    // ------------------------------------------------------------------ pets

    private static void pets(List<Wear> l) {
        Slot s = Slot.PET;
        Anim h = hover(0.8f), w = walk(0.9f);
        int black = rgb(0x15151A);
        add(l, s, "bat", "Fledermaus", "Bat", feet(() -> eyes(pet().ball(0, 0, 0, 1.9, 2.2, 1.8, rgb(0x3A3040)).box(0.6, 1.6, -0.6, 1.4, 3.6, 0.4, rgb(0x3A3040)).box(-1.4, 1.6, -0.6, -0.6, 3.6, 0.4, rgb(0x3A3040)), 0.8, 0.6, -1.4, glow(0xFF5A5A))).anim(h), flap(() -> new Vox(1, -2, -0.5, 8, 4, 0.5, 0.5).fill((x, y, z) -> y < 3.4 - x * 0.1 && y > -0.6 + 1.2 * Math.abs(Math.sin(x * 1.1)) && z < 0 ? rgb(0x2A2230) : 0), h, 11, 0.5));
        add(l, s, "unicorn", "Einhorn", "Unicorn", feet(() -> eyes(animal(rgb(0xFBFAFF), rgb(0xFBFAFF), rgb(0xEDE8F7), 3, 1.8).rod(0, 3.4, -4.4, 0, 6, -5.6, 0.6, 0.2, rgb(0xF2C544)).fill((x, y, z) -> Math.abs(x) < 0.8 && z > -3.4 && z < -2 && y > 0 && y < 4.4 ? hsv(y / 5, 0.5, 1) : Math.hypot(x, z - 4) < 1.2 && y < 1 && y > -3 ? hsv(y / 5 + 0.4, 0.5, 1) : 0), 1.1, 2.4, -5, black)).anim(w));
        add(l, s, "wolf", "Wolf", "Wolf", feet(() -> eyes(animal(rgb(0xB9B4AE), rgb(0xE6E2DC), rgb(0xA8A29A), 3, 1.9).box(0.9, 3.6, -4.4, 1.8, 5, -3.4, rgb(0x8A847C)).box(-1.8, 3.6, -4.4, -0.9, 5, -3.4, rgb(0x8A847C)).box(-0.9, 0.2, -6, 0.9, 1.6, -5, rgb(0xE6E2DC)).box(-0.5, 1.2, -6, 0.5, 1.6, -5.6, black).rod(0, 0.6, 3, 0, -1.4, 5.6, 0.9, 0.6, rgb(0xA8A29A)), 1, 2.6, -5, black)).anim(w));
        add(l, s, "bunny", "Hase", "Bunny", feet(() -> eyes(pet().ball(0, -1.6, 1, 2.2, 2.2, 2.8, rgb(0xF4F0EA)).ball(0, 0.8, -2, 1.8, rgb(0xF4F0EA)).rod(0.8, 2, -1.6, 1.2, 5.4, -1, 0.7, 0.5, rgb(0xF4F0EA)).rod(-0.8, 2, -1.6, -1.2, 5.4, -1, 0.7, 0.5, rgb(0xF4F0EA)).ball(0, -1.4, 3.8, 1, rgb(0xFFFFFF)).box(-0.4, 0.4, -4, 0.4, 0.8, -3.4, rgb(0xFF9FC0)).box(0.6, -4, -2, 1.6, -3, 1, rgb(0xE5E0D8)).box(-1.6, -4, -2, -0.6, -3, 1, rgb(0xE5E0D8)), 1, 1.2, -3.2, black)).anim((m, c, i) -> {
            w.at(m, c, i);
            m.translate(0f, 1.2f * Math.max(0f, sin(c.t() * 5)) * (0.3f + c.run()), 0f);
        }));
        add(l, s, "pig", "Schweinchen", "Piglet", feet(() -> eyes(animal(rgb(0xF2A8BC), rgb(0xF7C2D0), rgb(0xE592A8), 3, 2).box(-1.2, 0.6, -6, 1.2, 2, -5, rgb(0xE58AA4)).box(-0.8, 1, -6.2, -0.2, 1.6, -5.4, rgb(0xA84A68)).box(0.2, 1, -6.2, 0.8, 1.6, -5.4, rgb(0xA84A68)).rod(0, 0.4, 3, 0.6, 1.4, 4, 0.4, 0.3, rgb(0xE592A8)), 1.3, 2.8, -5.2, black)).anim(w));
        add(l, s, "cow", "Kuh", "Cow", feet(() -> eyes(animal(rgb(0xF7F5F2), rgb(0xF2B8C8), rgb(0x2A2524), 3, 2).tint((x, y, z) -> noise(x * 0.6, y * 0.6, z * 0.6) > 0.56 ? rgb(0x2A2524) : 0).box(-1.2, 0.2, -6, 1.2, 1.4, -5, rgb(0xE5B4A8)).box(1.6, 3.6, -4.6, 2.2, 5, -4, rgb(0xE8DFB8)).box(-2.2, 3.6, -4.6, -1.6, 5, -4, rgb(0xE8DFB8)), 1.3, 2.8, -5.2, black)).anim(w));
        add(l, s, "sheep", "Schaf", "Sheep", feet(() -> eyes(animal(rgb(0xF7F5F2), rgb(0xF7F5F2), rgb(0x2A2524), 3, 1.6).fill((x, y, z) -> ell(x, y - 0.2, z - 0.4, 3, 2.6, 3.6) < 0.9 + 0.15 * hash(x * 2, y * 2, z * 2) ? rgb(hash(x * 2, y * 2, z * 2) > 0.5 ? 0xFFFFFF : 0xEDEAE4) : 0).box(-1.5, 0.4, -5.4, 1.5, 3, -3.6, rgb(0x2A2524)), 0.9, 2, -5, rgb(0xFFFFFF))).anim(w));
        add(l, s, "turtle", "Schildkröte", "Turtle", feet(() -> eyes(pet().ball(0, -2, 0.6, 3, 2.4, 3.4, rgb(0x3F8A3A)).tint((x, y, z) -> y < -2 ? rgb(0xD9C88A) : Math.floorMod((int) Math.floor((x + 10) / 1.5) + (int) Math.floor((z + 10) / 1.5), 2) == 0 ? rgb(0x2E6B2A) : 0).ball(0, -1.4, -3.6, 1.4, rgb(0x8CC86A)).box(2, -4, -2, 3.2, -2.6, 0, rgb(0x8CC86A)).box(-3.2, -4, -2, -2, -2.6, 0, rgb(0x8CC86A)).box(2, -4, 1.6, 3.2, -2.6, 3.2, rgb(0x8CC86A)).box(-3.2, -4, 1.6, -2, -2.6, 3.2, rgb(0x8CC86A)), 0.8, -1, -4.6, black)).anim(w));
        add(l, s, "spider", "Spinne", "Spider", feet(() -> {
            Vox v = pet().ball(0, -1, 2, 2.4, 2, 2.6, rgb(0x2A2226)).ball(0, -1, -1.6, 1.6, 1.4, 1.6, rgb(0x362C30));
            for (int k = 0; k < 4; k++) for (int e = -1; e < 2; e += 2) v.rod(e, -1, -1 + k * 0.9, e * 4, 0.4, -2.6 + k * 1.8, 0.35, 0.3, rgb(0x2A2226)).rod(e * 4, 0.4, -2.6 + k * 1.8, e * 4.6, -4, -3 + k * 2, 0.3, 0.3, rgb(0x2A2226));
            return eyes(v, 0.6, -0.6, -3, glow(0xFF2A2A));
        }).anim(w));
        add(l, s, "snake", "Schlange", "Snake", feet(() -> eyes(pet().fill((x, y, z) -> Math.hypot(Math.hypot(x, z - 0.5) - 2.6, y + 3) < 1.1 || Math.hypot(Math.hypot(x, z - 0.5) - 1.8, y + 1.4) < 1 ? Math.floorMod((int) Math.floor(Math.atan2(z - 0.5, x) * 4), 2) == 0 ? rgb(0x4CAF50) : rgb(0x2E7A34) : 0).rod(0, -1, -1, 0, 2, -2.4, 0.9, 0.8, rgb(0x4CAF50)).ball(0, 2.6, -2.8, 1.3, 1, 1.6, rgb(0x4CAF50)).box(-0.2, 2, -6, 0.2, 2.4, -4.2, rgb(0xE5202F)), 0.9, 3, -3.8, rgb(0xFFE04A))).anim(w));
        add(l, s, "crab", "Krabbe", "Crab", feet(() -> eyes(pet().ball(0, -2.4, 0, 3, 1.5, 2.2, rgb(0xE5482E)).rod(2.4, -2, -1.6, 4, -0.6, -3, 0.6, 0.6, rgb(0xE5482E)).ball(4, 0, -3.4, 1.1, rgb(0xF2603A)).rod(-2.4, -2, -1.6, -4, -0.6, -3, 0.6, 0.6, rgb(0xE5482E)).ball(-4, 0, -3.4, 1.1, rgb(0xF2603A)).box(0.8, -1.4, -2, 1.4, 0.6, -1.4, rgb(0xE5482E)).box(-1.4, -1.4, -2, -0.8, 0.6, -1.4, rgb(0xE5482E)), 1.1, 0.4, -1.8, black)).anim((m, c, i) -> {
            w.at(m, c, i);
            m.translate(1.4f * sin(c.t() * 3), 0f, 0f);
        }));
        add(l, s, "octopus", "Oktopus", "Octopus", feet(() -> eyes(pet().ball(0, 2, 0, 2.6, 3, 2.6, rgb(0xB04BC8)), 1.1, 1.6, -2.2, rgb(0xFFFFFF))).anim(h), feet(() -> new Vox(-0.5, -4, -0.5, 0.5, 0, 0.5, 0.5).fill((x, y, z) -> Math.floorMod((int) Math.floor(y * 2), 2) == 0 && z < 0 ? rgb(0xE5A8F0) : rgb(0x9A3CB0))).copies(8).anim((m, c, i) -> {
            h.at(m, c, 0);
            double q = i * TAU / 8;
            m.rotateY((float) q).translate(0f, 0.4f, -1.8f).rotateX(0.5f + 0.25f * sin(c.t() * 3 + i));
        }));
        add(l, s, "jelly", "Qualle", "Jellyfish", feet(() -> pet().fill((x, y, z) -> {
            double q = ell(x, y - 1, z, 3.4, 2.8, 3.4);
            return y > 0.6 && q < 1 ? q > 0.6 ? glass(0xFF9AE0, 0.65) : glass(0xFFD6F4, 0.5) : 0;
        })).anim((m, c, i) -> {
            h.at(m, c, i);
            float k = 1f + 0.1f * sin(c.t() * 3);
            m.scale(k, 2f - k, k);
        }), feet(() -> new Vox(-0.25, -5, -0.25, 0.25, 0, 0.25, 0.5).fill((x, y, z) -> glass(0xFF7AD0, 0.7))).copies(7).anim((m, c, i) -> {
            h.at(m, c, 0);
            double q = i * TAU / 7;
            m.translate((float) Math.cos(q) * 2f, 0.8f, (float) Math.sin(q) * 2f).rotateZ(0.2f * sin(c.t() * 2 + i)).rotateX(0.2f * sin(c.t() * 2.4 + i));
        }));
        add(l, s, "fish", "Goldfisch", "Goldfish", feet(() -> eyes(pet().ball(0, 0, 0, 1.6, 2.2, 3, rgb(0xFF8A2E)).fill((x, y, z) -> Math.abs(x) < 0.4 && (z > 2.4 && z < 5.6 && Math.abs(y) < (z - 2) * 0.8 || y > 1.4 && y < 3.4 && z > -1 && z < 2) ? rgb(0xFFC05A) : 0), 1.3, 0.6, -1.8, rgb(0xFFFFFF))).anim(h), rise(4, 1, 5, 0.6, 1, () -> new Vox(-0.5, -0.5, -0.5, 0.5, 0.5, 0.5, 0.5).fill((x, y, z) -> glass(0xBFEFFF, 0.6))));
        add(l, s, "snowman", "Schneemann", "Snowman", feet(() -> eyes(pet().ball(0, -2, 0, 2.4, 2, 2.4, rgb(0xFFFFFF)).ball(0, 1, 0, 1.8, rgb(0xFAFCFF)).ball(0, 3.4, 0, 1.4, rgb(0xFFFFFF)).box(-0.3, 3, -3, 0.3, 3.6, -1.2, rgb(0xFF8A2E)).cyl(0, 0, 4.4, 4.9, 1.8, 1.8, black).cyl(0, 0, 4.9, 6, 1.1, 1.1, black).box(-1.6, 2, -1.6, 1.6, 2.6, 1.6, rgb(0xD6202F)), 0.6, 3.9, -1.1, black)).anim(w));
        add(l, s, "cactus", "Kaktus", "Cactus", feet(() -> eyes(pet().cyl(0, 0, -4, 3, 1.8, 1.8, rgb(0x3F9A4A)).ball(0, 3, 0, 1.8, rgb(0x3F9A4A)).rod(1.6, -0.6, 0, 3.4, 0.6, 0, 0.8, 0.8, rgb(0x3F9A4A)).rod(3.4, 0.6, 0, 3.4, 2.4, 0, 0.8, 0.8, rgb(0x3F9A4A)).rod(-1.6, -1.4, 0, -3.2, -0.6, 0, 0.8, 0.8, rgb(0x3F9A4A)).tint((x, y, z) -> hash(x * 2, y * 2, z * 2) > 0.92 ? rgb(0xE6F5C8) : 0).ball(0, 4.8, 0, 1, rgb(0xFF6FA8)), 0.8, 1.6, -1.5, black)).anim(w));
        add(l, s, "toast", "Toasti", "Toasty", feet(() -> pet().fill((x, y, z) -> Math.abs(z) < 1 && Math.abs(x) < (y > 1.6 ? 3.2 : 2.6) && y > -3 && y < 3.4 ? z < -0.5 && Math.abs(x) < 2 && y > -2.4 && y < 2.8 ? y < 0.8 && y > 0 && Math.abs(Math.abs(x) - 1) < 0.5 ? black : y < -0.6 && y > -1.2 && Math.abs(x) < 0.6 ? rgb(0xE5484D) : rgb(0xF7DDA8) : rgb(0xB0723A) : 0)).anim(h));
        add(l, s, "apple", "Goldapfel", "Golden apple", feet(() -> pet().ball(0, 0, 0, 2.8, 2.6, 2.8, glow(0xFFD23F)).tint((x, y, z) -> x > 0.8 || y < -1 ? glow(0xE5A21C) : x < -1 && y > 0.6 ? glow(0xFFF6C8) : 0).rod(0, 2.4, 0, 0.4, 4, 0, 0.4, 0.4, rgb(0x5B3A22)).ball(1.6, 3.4, 0, 1.2, 0.6, 0.8, rgb(0x5FBF4A))).anim(h), circle3(h));
        add(l, s, "tnt", "TNT", "TNT", feet(() -> pet().box(-2.5, -2.5, -2.5, 2.5, 2.5, 2.5, rgb(0xD63A2F)).tint((x, y, z) -> Math.abs(y) < 0.9 ? rgb(0xF2EEE6) : Math.floorMod((int) Math.floor(x + z), 2) == 0 ? rgb(0xB82C24) : 0).box(-0.3, 2.5, -0.3, 0.3, 4, 0.3, rgb(0x5A5A5A)).ball(0, 4.2, 0, 0.6, glow(0xFFC23A))).anim(h));
        add(l, s, "drone", "Drohne", "Drone", feet(() -> pet().ball(0, 0, 0, 2, 1.2, 2, rgb(0x2B3038)).box(-0.6, -0.8, -2.4, 0.6, 0.2, -1.6, glow(0xFF2A3A)).rod(-3.6, 0.4, -3.6, 3.6, 0.4, 3.6, 0.4, 0.4, rgb(0x454C57)).rod(3.6, 0.4, -3.6, -3.6, 0.4, 3.6, 0.4, 0.4, rgb(0x454C57))).anim(h), feet(() -> new Vox(-2, 0, -0.5, 2, 0.5, 0.5, 0.5).fill((x, y, z) -> glass(0xC9D8E6, 0.7))).copies(4).anim((m, c, i) -> {
            h.at(m, c, 0);
            m.translate(i % 2 == 0 ? 3.6f : -3.6f, 1f, i < 2 ? 3.6f : -3.6f).rotateY(c.t() * 22 + i);
        }));
        add(l, s, "satellite", "Satellit", "Satellite", feet(() -> pet().box(-1.4, -1.4, -1.4, 1.4, 1.4, 1.4, rgb(0xE5C878)).box(-5, -1, -0.3, -1.4, 1, 0.3, rgb(0x2A5AC8)).box(1.4, -1, -0.3, 5, 1, 0.3, rgb(0x2A5AC8)).tint((x, y, z) -> Math.abs(x) > 1.4 && Math.floorMod((int) Math.floor(x * 1.0), 2) == 0 ? rgb(0x1E4296) : 0).rod(0, 1.4, 0, 0, 3, -1, 0.3, 0.3, rgb(0xD7DEE6)).ball(0, 3.2, -1.2, 1, 0.5, 1, rgb(0xF4F2EE))).anim(h));
        add(l, s, "book", "Zauberbuch", "Spellbook", feet(() -> new Vox(0, -3, -0.5, 4, 3, 0.5, 0.5).fill((x, y, z) -> z > 0 ? rgb(0x5A2A8C) : x < 3.6 && Math.abs(y) < 2.6 ? Math.floorMod((int) Math.floor(y * 2), 3) == 0 && x > 0.6 && x < 3 ? glow(0x9B6BFF) : rgb(0xF4EAD0) : 0)).copies(2).anim((m, c, i) -> {
            h.at(m, c, 0);
            m.rotateX(0.3f);
            if (i == 1) m.scale(-1f, 1f, 1f);
            m.rotateY(0.35f + 0.2f * sin(c.t() * 2));
        }));
        add(l, s, "sword", "Treues Schwert", "Loyal sword", feet(() -> sprite(0.6, "..a../.aaa./.aba./.aba./.aba./.aba./.aba./ccccc/..d../..d../..c..", rgb(0xDDE7EF), glow(0x8CF3FF), rgb(0xE5B94E), rgb(0x5B3A22))).anim((m, c, i) -> {
            h.at(m, c, 0);
            m.rotateY(c.t() * 0.9f);
        }));
        add(l, s, "cloud", "Wölkchen", "Little cloud", feet(() -> eyes(pet().ball(-2, 0, 0, 2.4, 1.8, 2, rgb(0xFFFFFF)).ball(1.8, -0.2, 0, 2.6, 1.8, 2, rgb(0xF2F6FF)).ball(0, 1.2, 0, 2.4, rgb(0xFFFFFF)), 0.9, 0.4, -1.9, black)).anim(h));
        add(l, s, "dragonfire", "Feuerdrache", "Fire dragon", feet(() -> eyes(pet().ball(0, -1, 1, 2.2, 2.2, 2.8, rgb(0xB3261E)).ball(0, -1.4, 0.4, 1.6, 1.8, 2.8, rgb(0xFFC25A)).box(-2, 1, -4, 2, 4.5, 0, rgb(0xC9342A)).box(-1.4, 1, -5.5, 1.4, 2.6, -4, rgb(0xC9342A)).rod(1.2, 4.4, -1, 2, 6, 0, 0.6, 0.3, rgb(0x2A1410)).rod(-1.2, 4.4, -1, -2, 6, 0, 0.6, 0.3, rgb(0x2A1410)).rod(0, -1.6, 3, 0, -1, 6.6, 1.1, 0.4, rgb(0xB3261E)).ball(0, -1, 6.4, 0.6, glow(0xFFB52E)), 1.6, 3.2, -4, glow(0xFFE04A))).anim(h), flap(() -> new Vox(1, -1, -0.5, 8, 6, 0.5, 0.5).fill((x, y, z) -> z < 0 && y < 5 - Math.abs(x - 4) * 0.5 && y > 0.6 * Math.abs(Math.sin(x * 1.2)) ? y > 4.2 - Math.abs(x - 4) * 0.5 ? rgb(0x7A1612) : rgb(0xFF8A2E) : 0), h, 8, 0.45));
    }

    private static Wear.Part circle3(Anim h) {
        return feet(() -> sprite(0.35, "..a../..a../aabaa/..a../..a..", glow(0xFFE9A0), glow(0xFFFFFF))).copies(3).anim((m, c, i) -> {
            h.at(m, c, 0);
            double q = c.t() * 1.4 + i * TAU / 3;
            m.translate((float) Math.cos(q) * 4.4f, sin(c.t() * 2 + i), (float) Math.sin(q) * 4.4f);
        });
    }

    // ------------------------------------------------------------------ auras

    private static void auras(List<Wear> l) {
        Slot s = Slot.AURA;
        add(l, s, "confetti", "Konfetti", "Confetti", fall(36, 15, 42, 0.22, () -> new Vox(-0.5, -0.75, -0.25, 0.5, 0.75, 0.25, 0.5).fill((x, y, z) -> glow(0xFF4F8B))).hue(0.6f), fall(24, 13, 42, 0.26, () -> new Vox(-0.5, -0.5, -0.25, 0.5, 0.5, 0.25, 0.5).fill((x, y, z) -> glow(0x4FC3FF))).hue(0.6f));
        add(l, s, "golddust", "Goldstaub", "Gold dust", rise(34, 12, 34, 0.18, 0.3, () -> new Vox(-0.5, -0.5, -0.5, 0.5, 0.5, 0.5, 0.5).fill((x, y, z) -> glow(0xFFD84A))));
        add(l, s, "rose", "Rosenblätter", "Rose petals", fall(22, 15, 42, 0.14, () -> sprite(0.5, Heads.PETAL, rgb(0xD6202F), rgb(0x8A1220))));
        add(l, s, "feathers", "Engelsfedern", "Angel feathers", fall(16, 15, 42, 0.1, () -> sprite(0.4, "..a/.aa/aab/aab/aba/aba/.b.", rgb(0xFFFFFF), rgb(0xD3DAEA))));
        add(l, s, "darkfeathers", "Rabenfedern", "Raven feathers", fall(16, 15, 42, 0.1, () -> sprite(0.4, "..a/.aa/aab/aab/aba/aba/.b.", rgb(0x24212C), rgb(0x4A4458))));
        add(l, s, "rain", "Regen", "Rain", fall(34, 14, 44, 0.8, () -> new Vox(-0.25, -1, -0.25, 0.25, 1, 0.25, 0.5).fill((x, y, z) -> glass(0x5AB8FF, 0.75))));
        add(l, s, "embers", "Funkenflug", "Embers", rise(34, 12, 36, 0.35, 0.6, () -> new Vox(-0.5, -0.5, -0.5, 0.5, 0.5, 0.5, 0.5).fill((x, y, z) -> glow(y > 0 ? 0xFFD23F : 0xFF6A14))));
        add(l, s, "soulcircle", "Seelenkreis", "Soul circle", floor(15, (x, y, z) -> {
            double r = Math.hypot(x, z), k = 13 + 2 * (noise(x * 0.8, 2, z * 0.8) - 0.5);
            return r > k ? 0 : r > k - 1 ? glow(0xC8FFFF) : r > k - 2.4 ? glow(0x53E0F5) : r > k - 3.6 ? glass(0x1E7AB8, 0.7) : 0;
        }, 0.3f), circle(14, 12.6, 2.6, 0.3, 0.4, () -> sprite(0.6, Heads.FLAME, glow(0x1E9CC8), glow(0x53E0F5), glow(0xE6FFFF))));
        add(l, s, "starcircle", "Pentagramm", "Pentagram", floor(16, (x, y, z) -> {
            double r = Math.hypot(x, z);
            if (Math.abs(r - 15) < 0.4) return glow(0xFF2A3A);
            for (int k = 0; k < 5; k++) {
                double q = k * TAU / 5, w = q + 2 * TAU / 5;
                if (line(x, z, Math.cos(q) * 15, Math.sin(q) * 15, Math.cos(w) * 15, Math.sin(w) * 15) < 0.35) return glow(0xFF4A3A);
            }
            return 0;
        }, 0.35f), circle(5, 15, 2.4, 0.35, 0.2, () -> sprite(0.45, Heads.FLAME, glow(0xFF5A14), glow(0xFFB52E), glow(0xFFF3B0))));
        add(l, s, "portal", "Portal", "Portal", floor(15, (x, y, z) -> {
            double r = Math.hypot(x, z), q = Math.atan2(z, x);
            return r > 14.5 ? 0 : r > 13.4 ? glow(0xFF8A1F) : glass(grad(0.5 + 0.5 * Math.sin(q * 3 + r * 0.8), 0xFF6A14, 0xFFD23F), 0.5);
        }, 1.2f));
        add(l, s, "portalblue", "Blaues Portal", "Blue portal", floor(15, (x, y, z) -> {
            double r = Math.hypot(x, z), q = Math.atan2(z, x);
            return r > 14.5 ? 0 : r > 13.4 ? glow(0x3A9CFF) : glass(grad(0.5 + 0.5 * Math.sin(q * 3 + r * 0.8), 0x1A5AE0, 0x7DF3FF), 0.5);
        }, -1.2f));
        add(l, s, "disco", "Tanzfläche", "Dance floor", floor(14, (x, y, z) -> {
            int i = (int) Math.floor((x + 14) / 4), j = (int) Math.floor((z + 14) / 4);
            return ((x + 14) % 4) < 0.5 || ((z + 14) % 4) < 0.5 ? rgb(0x17131F) : glow(hsv(hash(i, j, 3), 0.75, 1));
        }, 0f).hue(0.35f));
        add(l, s, "grassland", "Blumenkreis", "Meadow", floor(13, (x, y, z) -> Math.hypot(x, z) < 12.5 - hash(x * 2, 1, z * 2) * 1.6 ? shade(rgb(0x5FAE45), 0.8 + 0.35 * hash(x * 2, 2, z * 2)) : 0, 0f), circle(7, 10, 2, 0f, 0, () -> sprite(0.45, Heads.FLOWER, rgb(0xFF6F9C), rgb(0xFFE08A))), circle(5, 6.5, 1.8, 0f, 0, () -> sprite(0.4, Heads.FLOWER, rgb(0xFFFFFF), rgb(0xFFD24A))));
        add(l, s, "lavafloor", "Lavaboden", "Lava floor", floor(14, (x, y, z) -> {
            double r = Math.hypot(x, z), q = Math.abs(noise(x * 0.4, 1, z * 0.4) - 0.5);
            return r > 13.4 - 1.2 * noise(x, 3, z) ? 0 : q < 0.07 ? glow(0xFFE27A) : q < 0.16 ? glow(0xFF7A1C) : rgb(0x2A1714);
        }, 0f), rise(10, 10, 12, 0.5, 0.2, () -> new Vox(-0.5, -0.5, -0.5, 0.5, 0.5, 0.5, 0.5).fill((x, y, z) -> glow(0xFFB52E))));
        add(l, s, "icefloor", "Eisfläche", "Ice floor", floor(14, (x, y, z) -> {
            double r = Math.hypot(x, z);
            return r > 13.6 - 1.4 * hash(Math.floor(Math.atan2(z, x) * 6), 1, 1) ? 0 : Math.abs(noise(x * 0.45, 1, z * 0.45) - 0.5) < 0.02 ? glow(0xFFFFFF) : glass(0xA9E6FF, 0.6);
        }, 0f), rise(14, 12, 24, 0.2, 0.2, () -> sprite(0.3, Heads.FLAKE, glow(0xE6F6FF), glow(0xFFFFFF))));
        add(l, s, "cage", "Energiekugel", "Energy sphere", feet(() -> new Vox(-18, -0.25, -18, 18, 0.25, 18, 0.5).fill((x, y, z) -> Math.abs(Math.hypot(x, z) - 17) < 0.35 ? glow(0x7A8CFF) : 0)).copies(5).hue(0.05f).anim((m, c, i) -> m.translate(0f, 16f, 0f).rotateY(i * 0.63f + c.t() * 0.5f).rotateX((float) Math.PI / 2)));
        add(l, s, "planets", "Sonnensystem", "Solar system", planet(0xFFB46A, 1.2, 12, 1.1, 0), planet(0x5AA8FF, 1.6, 15, 0.8, 1), planet(0xE5603A, 1.4, 18, 0.6, 2), planet(0xE8CFA0, 2.4, 21, 0.4, 3));
        add(l, s, "bats", "Fledermausschwarm", "Swarm of bats", feet(() -> sprite(0.5, "a...a...a/aa.aaa.aa/aaaaaaaaa/.a.aaa.a.", rgb(0x1E1826))).copies(9).anim((m, c, i) -> {
            double q = c.t() * (0.9 + 0.1 * (i % 3)) + i * 2.1;
            m.translate((float) Math.cos(q) * (12 + i % 3 * 2), 10 + i * 3f + 2f * sin(c.t() * 2 + i), (float) Math.sin(q) * (12 + i % 3 * 2)).rotateY((float) -q).scale(1f, 0.5f + 0.5f * Math.abs(sin(c.t() * 9 + i)), 1f);
        }));
        add(l, s, "fish", "Aquarium", "Aquarium", feet(() -> sprite(0.5, "...aaa..a/.aaaaaaaa/acaaaabaa/.aaaaaaaa/...aaa..a", rgb(0xFF8A2E), rgb(0xFFFFFF), rgb(0x17131A))).copies(5).anim(swim(0)), feet(() -> sprite(0.45, "...aaa..a/.abababaa/acabababa/.abababaa/...aaa..a", rgb(0x3A8CFF), rgb(0xFFE04A), rgb(0x17131A))).copies(4).anim(swim(3)), rise(8, 11, 34, 0.2, 0.1, () -> new Vox(-1, -1, -1, 1, 1, 1, 0.5).ball(0, 0, 0, 0.9, glass(0xBFEFFF, 0.5))));
        add(l, s, "cards", "Kartenwirbel", "Card storm", spiral(16, 11, 34, 0.9, () -> sprite(0.5, "aaaaa/abaaa/aabaa/abbba/aabaa/aaaba/aaaaa", rgb(0xFBFAF7), rgb(0xD6202F))));
        add(l, s, "lightball", "Blitzgewitter", "Thunderstorm", feet(() -> sprite(0.7, Heads.BOLT, glow(0xFFF6A0))).copies(6).anim((m, c, i) -> {
            double q = i * TAU / 6 + Math.floor(c.t() * 2 + i * 0.4) * 1.3;
            float k = (c.t() * 2 + i * 0.4f) % 1f;
            m.translate((float) Math.cos(q) * 13f, 26f - k * 16f, (float) Math.sin(q) * 13f).scale(k < 0.75f ? 1f : 0f);
        }), feet(() -> new Vox(-12, -3, -9, 12, 4, 9, 1).ball(-5, 0, 0, 6, 2.6, 6, rgb(0x3A3F4E)).ball(5, 0, 1, 6, 2.6, 6, rgb(0x454B5C)).ball(0, 1, -2, 6, 3, 6, rgb(0x2E3240))).anim((m, c, i) -> m.translate(0f, 44f, 0f)));
        add(l, s, "hexshield", "Wabenschild", "Hex shield", feet(() -> new Vox(-4, -4, -0.5, 4, 4, 0, 0.5).fill((x, y, z) -> {
            double q = Math.max(Math.abs(x) * 0.87 + Math.abs(y) * 0.5, Math.abs(y));
            return q < 3.6 ? q > 3 ? glow(0x35F2FF) : glass(0x35F2FF, 0.2) : 0;
        })).copies(12).anim((m, c, i) -> {
            double q = (i % 6) * TAU / 6 + (i / 6) * 0.52 + c.t() * 0.4;
            m.translate((float) Math.cos(q) * 14f, 11f + (i / 6) * 10f, (float) Math.sin(q) * 14f).rotateY((float) (Math.PI / 2 - q));
        }));
        add(l, s, "coins", "Münzkreis", "Ring of coins", feet(() -> sprite(0.5, ".aaaa./aabbaa/abaaba/abaaba/aabbaa/.aaaa.", rgb(0xF2C544), rgb(0xFFF0A8))).copies(10).anim((m, c, i) -> {
            double q = c.t() * 0.7 + i * TAU / 10;
            m.translate((float) Math.cos(q) * 13f, 14f + 2f * sin(c.t() * 2 + i * 1.2), (float) Math.sin(q) * 13f).rotateY(c.t() * 3 + i);
        }));
        add(l, s, "ghosts", "Geisterreigen", "Ring of ghosts", feet(() -> sprite(0.6, ".aaaa./aaaaaa/abaaba/abaaba/aaaaaa/aaaaaa/a.aa.a", glass(0xF2F6FF, 0.8), rgb(0x22222A))).copies(6).anim((m, c, i) -> {
            double q = c.t() * 0.5 + i * TAU / 6;
            m.translate((float) Math.cos(q) * 13f, 15f + 3f * sin(c.t() * 1.4 + i * 1.7), (float) Math.sin(q) * 13f).rotateY((float) (Math.PI / 2 - q));
        }));
    }

    private static Anim swim(int k) {
        return (m, c, i) -> {
            double q = -c.t() * (0.5 + k * 0.05) + i * TAU / 5 + k;
            m.translate((float) Math.cos(q) * (12 + k), 8 + k + i * 5f + sin(c.t() * 2 + i), (float) Math.sin(q) * (12 + k)).rotateY((float) (-q - Math.PI / 2));
        };
    }

    private static Wear.Part planet(int col, double r, double far, double speed, int k) {
        return feet(() -> new Vox(-3, -3, -3, 3, 3, 3, 0.5).ball(0, 0, 0, r, rgb(col)).tint((x, y, z) -> noise(x, y, z + k * 5) > 0.6 ? shade(rgb(col), 0.75) : 0)).anim((m, c, i) -> {
            double q = c.t() * speed + k * 1.7;
            m.translate((float) (Math.cos(q) * far), (float) (18 + Math.sin(q + k) * 2.5), (float) (Math.sin(q) * far)).rotateY(c.t());
        });
    }

    // ------------------------------------------------------------------ back

    private static void backs(List<Wear> l) {
        Slot s = Slot.BACK;
        add(l, s, "plushbunny", "Hasenrucksack", "Bunny backpack", body(() -> pack().ball(0, -6.4, 5, 3.8, 4.2, 2.6, rgb(0xFFD6E6)).rod(1.6, -3, 5, 2.4, 1.6, 5, 1, 0.8, rgb(0xFFD6E6)).rod(-1.6, -3, 5, -2.4, 1.6, 5, 1, 0.8, rgb(0xFFD6E6)).fill((x, y, z) -> z > 6.4 && z < 7.6 && Math.abs(Math.abs(x) - 1.4) < 0.5 && Math.abs(y + 5) < 0.6 ? rgb(0x22222A) : 0).ball(0, -6.4, 7.4, 0.6, rgb(0xFF6F9C)).ball(0, -9.4, 7.4, 1.2, rgb(0xFFFFFF))));
        add(l, s, "gamepad", "Spielkonsole", "Handheld console", body(() -> pack().box(-3.6, -11, 3, 3.6, -1, 5.4, rgb(0xC9C4D4)).box(-2.6, -5.6, 5.4, 2.6, -1.8, 5.9, rgb(0x2E4A2C)).box(-2.2, -5.2, 5.6, 2.2, -2.2, 6, glow(0x9CCB4A)).box(-2.6, -8.4, 5.4, -1, -7.8, 6, rgb(0x22222A)).box(-2.1, -8.9, 5.4, -1.5, -7.3, 6, rgb(0x22222A)).box(1, -7.6, 5.4, 1.9, -6.8, 6, rgb(0xB3184A)).box(2, -8.6, 5.4, 2.9, -7.8, 6, rgb(0xB3184A))));
        add(l, s, "cookie", "Riesenkeks", "Giant cookie", body(() -> pack().fill((x, y, z) -> z > 3 && z < 5 && Math.hypot(x, y + 6) < 5 ? z > 4.4 && noise(x * 0.9, y * 0.9, 3) > 0.66 ? rgb(0x4A2A18) : shade(rgb(0xD9A05A), 0.9 + 0.15 * hash(x * 2, y * 2, 1)) : 0)));
        add(l, s, "pencil", "Riesenbleistift", "Giant pencil", body(() -> new Vox(-9, -16, 2, 9, 6, 7, 0.5).rod(-6, -13, 4, 5, 1, 4, 1.3, 1.3, rgb(0xF7C63C)).rod(5, 1, 4, 6.6, 3, 4, 1.4, 1.4, rgb(0xF59BB0)).rod(-6, -13, 4, -7.6, -15, 4, 1.2, 0.2, rgb(0xE8CFA0)).ball(-7.4, -14.8, 4, 0.6, rgb(0x22222A))));
        add(l, s, "umbrella", "Schirm", "Umbrella", body(() -> new Vox(-3, -14, 2, 3, 4, 8, 0.5).cyl(0, 4.6, -11, 1, 0.6, 1.6, rgb(0xD6202F)).tint((x, y, z) -> Math.floorMod((int) Math.floor(Math.atan2(z - 4.6, x) * 2), 2) == 0 ? rgb(0xF7F5F2) : 0).cyl(0, 4.6, 1, 3, 0.4, 0.4, rgb(0x5B3A22))));
        add(l, s, "surfboard", "Surfbrett", "Surfboard", body(() -> new Vox(-4, -20, 2.5, 4, 8, 4, 0.5).fill((x, y, z) -> z < 3.6 && ell(x, y + 6, 0, 3.4, 13, 1) < 1 ? Math.abs(x) < 0.5 ? rgb(0xF7F5F2) : Math.floorMod((int) Math.floor((y + Math.abs(x)) / 2.5), 3) == 0 ? rgb(0xFF6F91) : y > -6 ? rgb(0x2BC4D6) : rgb(0xFFC93A) : 0)));
        add(l, s, "skateboard", "Skateboard", "Skateboard", body(() -> new Vox(-9, -16, 2.5, 9, 4, 6, 0.5).fill((x, y, z) -> {
            double u = (x + y + 6) * 0.707, v = (y + 6 - x) * 0.707;
            if (z < 3.6 && Math.abs(v) < 2.4 && Math.abs(u) < 9 - Math.max(0, Math.abs(v) - 1.4)) return Math.abs(v) < 0.7 ? glow(0x8B5CF6) : rgb(0x22222A);
            return z > 3.4 && z < 5.4 && Math.abs(Math.abs(u) - 6) < 0.9 && Math.abs(Math.abs(v) - 1.6) < 0.7 ? rgb(0xF4F2EE) : 0;
        })));
        add(l, s, "cello", "Geige", "Violin", body(() -> new Vox(-5, -16, 2.5, 5, 7, 6, 0.5).fill((x, y, z) -> z < 4.6 && (ell(x, y + 11, 0, 4, 3.4, 1) < 1 || ell(x, y + 5.6, 0, 3.4, 3, 1) < 1 || Math.abs(x) < 2.4 && y > -12 && y < -5) ? rgb(0xA8561E) : 0).box(-0.6, -8, 4.4, 0.6, 4, 5.2, rgb(0x2A1A10)).box(-1, 4, 4, 1, 6, 5.2, rgb(0x7A3E16))));
        add(l, s, "treasure", "Schatztruhe", "Treasure chest", body(() -> pack().box(-5, -10, 3, 5, -5.6, 8, rgb(0x7A4B28)).fill((x, y, z) -> y >= -5.6 && Math.abs(x) < 5 && Math.hypot(y + 5.6, z - 5.5) < 2.8 ? rgb(0x8C5A32) : 0).tint((x, y, z) -> Math.abs(Math.abs(x) - 3.6) < 0.6 || Math.abs(y + 5.8) < 0.4 ? rgb(0xE5B94E) : 0).box(-0.8, -7, 7.6, 0.8, -5, 8.6, rgb(0xF7DE8A))));
        add(l, s, "lantern", "Laterne", "Lantern", body(() -> new Vox(-3, -8, -3, 3, 3, 3, 0.5).box(-2, -6, -2, 2, -1, 2, glow(0xFFC25A)).fill((x, y, z) -> Math.max(Math.abs(x), Math.abs(z)) < 2.5 && (y < -5.5 && y > -6.5 || y > -1.4 && y < -0.6) || Math.abs(Math.abs(x) - 2) < 0.5 && Math.abs(Math.abs(z) - 2) < 0.5 && y > -6 && y < -1 ? rgb(0x2B2B33) : Math.abs(x) < 0.5 && Math.abs(z) < 0.5 && y >= -0.6 && y < 2.5 ? rgb(0x2B2B33) : 0)).anim((m, c, i) -> m.translate(0f, -2f, 5.4f).rotateX(-0.1f - 0.3f * c.run() + 0.06f * sin(c.t() * 2)).rotateZ(0.06f * sin(c.t() * 1.7))));
        add(l, s, "flag", "OBI-Flagge", "OBI flag", body(() -> new Vox(-1, -12, 2.5, 1, 22, 4.5, 0.5).cyl(0, 3.5, -12, 21, 0.5, 0.5, rgb(0x5B3A22)).ball(0, 21, 3.5, 0.9, rgb(0xE5B94E))), flagcloth());
        add(l, s, "crystals", "Kristallrücken", "Crystal spine", body(() -> {
            Vox v = new Vox(-6, -13, 2, 6, 4, 12, 0.5);
            double[][] k = {{0, -2, 11, 2, 1.6}, {3, -4, 8.6, 1, 1.2}, {-3, -4.4, 9, 0, 1.2}, {0, -7, 10, -5, 1.4}, {2.6, -9, 7.6, -9, 1.1}, {-2.6, -9, 7.6, -9, 1.1}};
            for (double[] q : k) v.rod(q[0], q[1], 2.6, q[0] * 1.7, q[3], q[2], q[4], 0.2, glow(0x9B6BFF));
            return v.tint((x, y, z) -> hash(Math.floor(x), Math.floor(y), Math.floor(z)) > 0.6 ? glow(0xD9B8FF) : 0);
        }).hue(0.03f));
        add(l, s, "solar", "Sonnensegel", "Solar panels", body(() -> new Vox(1, -8, 3, 16, 2, 4, 0.5).fill((x, y, z) -> x < 3 ? Math.abs(y + 3) < 0.6 ? rgb(0x8894A2) : 0 : Math.abs((x - 3) % 4 - 2) > 1.6 || Math.abs((y + 8) % 3.3 - 1.6) > 1.4 ? rgb(0xD7DEE6) : grad((x - 3) / 13, 0x1E4AA8, 0x3A7BE0))).both());
    }

    private static Wear.Part flagcloth() {
        Wear.Part p = body(() -> new Vox(0, 11, 3.25, 13, 20, 3.75, 0.5).fill((x, y, z) -> {
            double q = Math.hypot((x - 6.5), y - 15.5);
            return q < 3 && q > 1.7 ? glow(0xC9A6FF) : rgb(0x2A1A52);
        }));
        p.bend = (c, me) -> new Mesh.Bend(me, 0.5 + 0.15 * Math.sin(c.t() * 2) - 0.2 * c.run(), 0.5 * Math.sin(c.t() * 3.4));
        return p;
    }
}
