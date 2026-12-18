package de.onyx.cosmetics;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Life inside the title picture, fitting the OBI world it shows: fish jump out of the water with a
 * splash and rings spreading on the surface, birds cross the sky (Golden Hour, Dunes, Alpine); fish and
 * bubbles (Ocean); twinkling crystal glints and drifting motes (Amethyst); embers rising (Obsidian).
 * Everything is placed in picture coordinates, so it drifts with the picture and stays in it.
 * Small, pixel-style, a handful of shapes per frame.
 */
final class ObiLife {
    private ObiLife() {}

    private enum Type { JUMP, RING, BIRDS, FISH, BUBBLE, GLINT, MOTE, EMBER }

    /** One thing happening: where (picture fractions), when it started, how long, a seed for variety. */
    private record Ev(Type type, float x, float y, float start, float dur, float a, float b) {}

    private static final List<Ev> live = new ArrayList<>();
    private static final Random rnd = new Random();
    private static final float[] next = new float[Type.values().length];
    private static float clock = -1f;
    private static String lastWorld = null;

    static void reset() {
        live.clear();
        clock = -1f;
        java.util.Arrays.fill(next, 0f);
    }

    private static String world() {
        return Worlds.current();
    }

    private static float water() {
        var m = ObiImages.actorMeta();
        try {
            return m.getAsJsonArray("to").get(1).getAsFloat();
        } catch (RuntimeException e) {
            return 0.84f;
        }
    }

    private static float r(float lo, float hi) {
        return lo + rnd.nextFloat() * (hi - lo);
    }

    /** Spawns new events of a type every [lo, hi] ms. */
    private static boolean due(Type t, float now, float lo, float hi) {
        int i = t.ordinal();
        if (next[i] == 0f) next[i] = now + r(150f, lo * 0.4f);
        if (now < next[i]) return false;
        next[i] = now + r(lo, hi);
        return true;
    }

    private static void spawn(String world, float now, float minX) {
        float wy = water();
        switch (world) {
            case "Golden Hour", "Dunes", "Alpine" -> {
                if (due(Type.JUMP, now, 2600, 5200)) live.add(new Ev(Type.JUMP, r(Math.max(minX, 0.38f), 0.92f), r(wy - 0.16f, wy + 0.04f), now, 760, rnd.nextBoolean() ? 1 : -1, r(0.8f, 1.2f)));
                if (due(Type.RING, now, 1800, 3600)) live.add(new Ev(Type.RING, r(Math.max(minX, 0.3f), 0.97f), r(wy - 0.18f, wy + 0.1f), now, 2200, r(0.6f, 1f), 0));
                if (due(Type.BIRDS, now, 9000, 16000)) live.add(new Ev(Type.BIRDS, 0, r(0.07f, 0.3f), now, r(15000, 21000), rnd.nextBoolean() ? 1 : -1, r(0.7f, 1.1f)));
            }
            case "Ocean" -> {
                if (due(Type.FISH, now, 3500, 7000)) live.add(new Ev(Type.FISH, 0, r(0.5f, 0.9f), now, r(9000, 14000), rnd.nextBoolean() ? 1 : -1, r(0.8f, 1.3f)));
                if (due(Type.BUBBLE, now, 350, 900)) live.add(new Ev(Type.BUBBLE, r(Math.max(minX, 0.32f), 0.97f), r(0.8f, 1.02f), now, r(3500, 6000), r(0.6f, 1.2f), r(0f, 6.28f)));
                if (due(Type.RING, now, 2500, 5000)) live.add(new Ev(Type.RING, r(Math.max(minX, 0.3f), 0.97f), r(wy - 0.06f, wy + 0.1f), now, 2200, r(0.6f, 1f), 0));
            }
            case "Amethyst" -> {
                if (due(Type.GLINT, now, 260, 700)) live.add(new Ev(Type.GLINT, r(Math.max(minX, 0.3f), 0.98f), r(0.25f, 0.97f), now, r(700, 1300), r(0.6f, 1.3f), 0));
                if (due(Type.MOTE, now, 500, 1100)) live.add(new Ev(Type.MOTE, r(Math.max(minX, 0.3f), 0.98f), r(0.6f, 1f), now, r(5000, 8000), r(0.5f, 1f), r(0f, 6.28f)));
            }
            case "Obsidian" -> {
                if (due(Type.EMBER, now, 160, 420)) live.add(new Ev(Type.EMBER, r(Math.max(minX, 0.3f), 0.98f), r(0.85f, 1.02f), now, r(3500, 6500), r(0.6f, 1.2f), r(0f, 6.28f)));
                if (due(Type.GLINT, now, 900, 1800)) live.add(new Ev(Type.GLINT, r(Math.max(minX, 0.3f), 0.98f), r(0.4f, 0.95f), now, r(600, 1000), r(0.5f, 0.9f), 1));
            }
            default -> {
                if (due(Type.MOTE, now, 700, 1400)) live.add(new Ev(Type.MOTE, r(Math.max(minX, 0.3f), 0.98f), r(0.6f, 1f), now, r(5000, 8000), r(0.5f, 1f), r(0f, 6.28f)));
            }
        }
    }

    /** Draws everything for this frame. leftGui: GUI x where the menu column ends (nothing spawns behind it). */
    static void draw(GuiGraphicsExtractor g, int w, int h, float leftGui) {
        if (ObiFilm.image() != null) return; // the film has its own life (water, clouds, light)
        ObiImages.Image t = ObiImages.title();
        if (t == null) return;
        float now = ObiTitle.tick();
        if (clock < 0f) clock = now;
        float[] f = MenuStyle.frame(w, h, t);
        String world = world();
        if (!world.equals(lastWorld)) {
            reset();
            lastWorld = world;
        }
        spawn(world, now, (leftGui - f[0]) / f[2]);
        float k = f[3] / 210f; // one "pixel" of the life at this picture size

        live.removeIf(e -> now - e.start() > e.dur());
        for (Ev e : live) {
            float p = (now - e.start()) / e.dur();
            float x = f[0] + e.x() * f[2], y = f[1] + e.y() * f[3];
            float depth = 0.55f + 0.45f * Math.max(0f, Math.min(1f, (e.y() - 0.55f) / 0.4f)); // nearer = bigger
            float px = Math.max(0.6f, k * depth);
            switch (e.type()) {
                case JUMP -> jump(g, x, y, p, px * e.b(), e.a(), e);
                case RING -> ring(g, x, y, p, px * e.a(), 0.5f);
                case BIRDS -> birds(g, f, e, p, px);
                case FISH -> fishSchool(g, f, e, p, px);
                case BUBBLE -> {
                    float yy = y - p * f[3] * 0.35f, xx = x + (float) Math.sin(e.b() + p * 9) * px * 2;
                    int a = Math.round(140 * (1 - p));
                    dot(g, xx, yy, px * e.a() * 1.4f, a << 24 | 0xDDF4FF);
                }
                case GLINT -> {
                    float s = (float) Math.sin(p * Math.PI);
                    int col = e.b() > 0 ? 0xFFB070 : 0xF2E6FF;
                    star(g, x, y, px * e.a() * (1.5f + 2.5f * s), Math.round(220 * s) << 24 | col);
                }
                case MOTE -> {
                    float yy = y - p * f[3] * 0.25f, xx = x + (float) Math.sin(e.b() + p * 5) * px * 4;
                    float s = (float) Math.sin(p * Math.PI);
                    dot(g, xx, yy, px * e.a(), Math.round(150 * s) << 24 | 0xE4D2FF);
                }
                case EMBER -> {
                    float yy = y - p * f[3] * 0.45f, xx = x + (float) Math.sin(e.b() + p * 7) * px * 5;
                    float s = (float) Math.sin(p * Math.PI);
                    int col = p < 0.5f ? 0xFFB347 : 0xFF6A2B;
                    dot(g, xx, yy, px * e.a(), Math.round(230 * s) << 24 | col);
                }
            }
        }
    }

    private static void dot(GuiGraphicsExtractor g, float x, float y, float s, int argb) {
        if ((argb >>> 24) < 4 || s <= 0) return;
        Glass.begin(g);
        Glass.pill(x - s / 2, y - s / 2, s, s, 0, argb);
        Glass.end();
    }

    private static void star(GuiGraphicsExtractor g, float x, float y, float s, int argb) {
        if ((argb >>> 24) < 4) return;
        Glass.begin(g);
        float t = Math.max(0.5f, s / 6f);
        Glass.pill(x - s, y - t / 2, 2 * s, t, 0, argb);
        Glass.pill(x - t / 2, y - s, t, 2 * s, 0, argb);
        Glass.pill(x - t, y - t, 2 * t, 2 * t, 0, argb | 0xFF000000);
        Glass.end();
    }

    /** Ring spreading on the water: a flat ellipse, growing and fading. */
    private static void ring(GuiGraphicsExtractor g, float x, float y, float p, float px, float flat) {
        float rx = px * (3 + 22 * p), ry = rx * 0.28f;
        int a = Math.round(120 * (1 - p) * (1 - p));
        if (a < 4) return;
        Glass.begin(g);
        int n = 36;
        float t = Math.max(0.6f, px * 0.7f);
        int col = a << 24 | 0xFFF3DC;
        for (int i = 0; i < n; i++) {
            double a0 = i * Math.PI * 2 / n, a1 = (i + 1) * Math.PI * 2 / n;
            Glass.line(x + (float) Math.cos(a0) * rx, y + (float) Math.sin(a0) * ry, x + (float) Math.cos(a1) * rx, y + (float) Math.sin(a1) * ry, t, col);
        }
        Glass.end();
    }

    /** For the game test: one of each thing of this world, caught halfway, so a screenshot shows them. */
    static void showcase() {
        String world = world();
        lastWorld = world;
        live.clear();
        float now = ObiTitle.tick(), wy = water();
        switch (world) {
            case "Golden Hour", "Dunes", "Alpine" -> {
                live.add(new Ev(Type.JUMP, 0.6f, wy - 0.02f, now - 330, 760, 1, 1.1f));
                live.add(new Ev(Type.RING, 0.82f, wy + 0.06f, now - 500, 2200, 1, 0));
                live.add(new Ev(Type.BIRDS, 0, 0.18f, now - 8000, 18000, -1, 1f));
            }
            case "Ocean" -> live.add(new Ev(Type.FISH, 0, 0.7f, now - 5000, 12000, 1, 1.1f));
            default -> { }
        }
    }

    /** A fish jumping out of the water in an arc, with splash and rings where it leaves and lands. */
    private static void jump(GuiGraphicsExtractor g, float x, float y, float p, float px, float dir, Ev e) {
        float span = px * 26, height = px * 18;
        float fx = x + dir * (p - 0.5f) * span, fy = y - (float) Math.sin(p * Math.PI) * height;
        float angle = (float) Math.atan2(-Math.cos(p * Math.PI) * height * Math.PI, dir * span); // along the arc
        if (p > 0.04f && p < 0.96f) fish(g, fx, fy, px, dir, angle, 0xFFC9D6E3, 0xFF5F7488);
        // splash where it leaves (start) and lands (end)
        splash(g, x - dir * span / 2, y, p / 0.25f, px);
        splash(g, x + dir * span / 2, y, (p - 0.9f) / 0.25f, px);
        if (p > 0.05f) ring(g, x - dir * span / 2, y, Math.min(1f, p * 1.3f), px * 0.8f, 0.5f);
        if (p > 0.92f) ring(g, x + dir * span / 2, y, (p - 0.92f) / 0.08f * 0.3f, px * 0.8f, 0.5f);
    }

    private static void splash(GuiGraphicsExtractor g, float x, float y, float q, float px) {
        if (q <= 0f || q >= 1f) return;
        for (int i = 0; i < 6; i++) {
            float vx = (i - 2.5f) * px * 1.6f, up = px * (6 + (i % 3) * 3);
            float dx = vx * q, dy = -up * q + px * 14 * q * q;
            dot(g, x + dx, y + dy, px * 1.1f, Math.round(200 * (1 - q)) << 24 | 0xF4FBFF);
        }
    }

    /** A small pixel fish (body, darker back, tail, eye), turned along its path. */
    private static void fish(GuiGraphicsExtractor g, float x, float y, float px, float dir, float angle, int body, int back) {
        var m = g.pose();
        m.pushMatrix();
        m.translate(x, y);
        m.rotate(angle);
        m.scale(dir * px, px);
        g.fill(-4, -1, 4, 2, body);
        g.fill(-3, -2, 3, -1, back);
        g.fill(-3, 2, 3, 3, body);
        g.fill(-7, -2, -5, 0, back);
        g.fill(-7, 1, -5, 3, back);
        g.fill(-5, 0, -4, 1, back);
        g.fill(2, -1, 3, 0, 0xFF101820);
        m.popMatrix();
    }

    private static void birds(GuiGraphicsExtractor g, float[] f, Ev e, float p, float px) {
        float x0 = e.a() > 0 ? -0.1f : 1.1f, x1 = e.a() > 0 ? 1.1f : -0.1f;
        float bx = f[0] + (x0 + (x1 - x0) * p) * f[2], by = f[1] + e.y() * f[3];
        float s = px * e.b();
        for (int i = 0; i < 3; i++) {
            float ox = -e.a() * i * s * 9, oy = (i == 0 ? 0 : (i == 1 ? -1 : 1)) * s * 5 * (i > 0 ? 1 : 0);
            float flap = (float) Math.sin((p * e.dur() / 150f) + i * 1.7f);
            bird(g, bx + ox, by + oy + (float) Math.sin(p * 20 + i) * s, s, flap);
        }
    }

    private static void bird(GuiGraphicsExtractor g, float x, float y, float s, float flap) {
        int col = 0xC0141018;
        float lift = flap * 2.2f * s;
        Glass.begin(g);
        for (int i = 1; i <= 4; i++) {
            float wy = y - lift * i / 4f;
            Glass.pill(x - i * s, wy, s, s * 0.8f, 0, col);
            Glass.pill(x + (i - 1) * s, wy, s, s * 0.8f, 0, col);
        }
        Glass.pill(x - s * 0.5f, y, s, s, 0, col);
        Glass.end();
    }

    private static void fishSchool(GuiGraphicsExtractor g, float[] f, Ev e, float p, float px) {
        float x0 = e.a() > 0 ? -0.1f : 1.1f, x1 = e.a() > 0 ? 1.1f : -0.1f;
        float cx = f[0] + (x0 + (x1 - x0) * p) * f[2], cy = f[1] + e.y() * f[3];
        float s = px * e.b();
        for (int i = 0; i < 5; i++) {
            float ox = -e.a() * (i % 3) * s * 14 + (i * 37 % 11) * s, oy = ((i * 53 % 9) - 4) * s * 2.2f;
            float wig = (float) Math.sin(p * 60 + i) * 0.08f;
            fish(g, cx + ox, cy + oy + (float) Math.sin(p * 9 + i) * s * 2, s, e.a(), wig, 0xE0F2C14E, 0xE0C47A1E);
        }
    }
}
