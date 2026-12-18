package de.onyx.cosmetics.fx;

import java.util.ArrayDeque;
import java.util.Iterator;

/**
 * Jump circles and step tiles: flat shapes on the ground under your own feet that fade out.
 * Pure logic (no Minecraft classes): the game feeds in the player's position once per tick and asks
 * for triangles once per frame. At most {@link #MAX} shapes live at the same time, so the cost stays
 * a single small draw call. Only you see them.
 */
public final class GroundFx {
    public static final int MAX = 48;
    static final int RING_SEGMENTS = 40;
    static final long RING_LIFE_MS = 650;
    static final float LIFT = 0.02f; // above the block top, so it never flickers with the ground

    /** Receives one vertex: position relative to the camera and color as ARGB. */
    public interface Sink {
        void vertex(float x, float y, float z, int argb);
    }

    enum Kind { RING, TILE }

    static final class Decal {
        final Kind kind;
        final double x, y, z;
        final long born, life;
        final float size;
        final int rgb;
        final boolean rainbow;

        Decal(Kind kind, double x, double y, double z, long born, long life, float size, int rgb, boolean rainbow) {
            this.kind = kind;
            this.x = x;
            this.y = y;
            this.z = z;
            this.born = born;
            this.life = life;
            this.size = size;
            this.rgb = rgb;
            this.rainbow = rainbow;
        }
    }

    final ArrayDeque<Decal> decals = new ArrayDeque<>();
    private boolean known, wasOnGround;
    private int lastBlockX, lastBlockZ;
    private double lastX, lastY, lastZ;

    /** Forget the last position (world change, respawn, effects switched off). */
    public void reset() {
        decals.clear();
        known = false;
    }

    public boolean isEmpty() {
        return decals.isEmpty();
    }

    public int size() {
        return decals.size();
    }

    /** Called once per client tick with your own player's feet position. */
    public void tick(FxConfig cfg, long now, double x, double y, double z, boolean onGround, double velocityY) {
        prune(now);
        if (cfg == null || !(cfg.jump || cfg.steps)) {
            reset();
            return;
        }
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        boolean teleported = known && (Math.abs(x - lastX) > 8 || Math.abs(y - lastY) > 8 || Math.abs(z - lastZ) > 8);
        if (known && !teleported) {
            // left the ground going up: a jump (not falling off an edge, not being pushed down)
            if (cfg.jump && wasOnGround && !onGround && velocityY > 0.2) {
                add(new Decal(Kind.RING, lastX, lastY + LIFT, lastZ, now, RING_LIFE_MS, cfg.jumpSize, cfg.jumpColor, cfg.jumpRainbow));
                if (cfg.jumpDouble)
                    add(new Decal(Kind.RING, lastX, lastY + LIFT * 1.5, lastZ, now + 140, RING_LIFE_MS, cfg.jumpSize * 0.65f, cfg.jumpColor, cfg.jumpRainbow));
            }
            if (cfg.steps && onGround && (bx != lastBlockX || bz != lastBlockZ || !wasOnGround)) {
                add(new Decal(Kind.TILE, bx, y + LIFT, bz, now, Math.round(cfg.stepsFade * 1000), 1f, cfg.stepsColor, cfg.stepsRainbow));
            }
        }
        known = true;
        wasOnGround = onGround;
        lastBlockX = bx;
        lastBlockZ = bz;
        lastX = x;
        lastY = y;
        lastZ = z;
    }

    private void add(Decal d) {
        while (decals.size() >= MAX) decals.pollFirst();
        decals.addLast(d);
    }

    void prune(long now) {
        for (Iterator<Decal> it = decals.iterator(); it.hasNext(); ) {
            Decal d = it.next();
            if (now - d.born >= d.life) it.remove();
        }
    }

    /** Writes triangles for every live shape, relative to the camera. Returns the vertex count. */
    public int mesh(long now, double camX, double camY, double camZ, Sink out) {
        int n = 0;
        for (Decal d : decals) {
            float t = (now - d.born) / (float) d.life;
            if (t < 0f || t >= 1f) continue; // a delayed second ring has not started yet
            int rgb = d.rainbow ? hsv(((d.born / 9) % 360) / 360f) : d.rgb;
            float x = (float) (d.x - camX), y = (float) (d.y - camY), z = (float) (d.z - camZ);
            n += d.kind == Kind.RING ? ring(out, x, y, z, t, d.size, rgb) : tile(out, x, y, z, t, rgb);
        }
        return n;
    }

    static float easeOut(float t) {
        float u = 1f - t;
        return 1f - u * u * u;
    }

    /** Ring alpha over its life: quick fade-in, slow fade-out. */
    static float ringAlpha(float t) {
        float in = Math.min(1f, t / 0.08f);
        return 0.9f * in * (float) Math.pow(1f - t, 1.6);
    }

    /** Tile alpha: full for the first third, then fades. */
    static float tileAlpha(float t) {
        return t < 0.33f ? 1f : (float) Math.pow(1f - (t - 0.33f) / 0.67f, 1.3);
    }

    static float ringRadius(float t, float size) {
        return size * (0.25f + 0.85f * easeOut(t));
    }

    private static int ring(Sink out, float cx, float cy, float cz, float t, float size, int rgb) {
        float r = ringRadius(t, size), w = 0.09f * size * (1f - 0.5f * t);
        float r0 = Math.max(0f, r - w);
        int outer = argb(rgb, ringAlpha(t)), inner = argb(rgb, ringAlpha(t) * 0.15f);
        int n = 0;
        for (int i = 0; i < RING_SEGMENTS; i++) {
            double a0 = 2 * Math.PI * i / RING_SEGMENTS, a1 = 2 * Math.PI * (i + 1) / RING_SEGMENTS;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            // outer edge bright, inner edge soft: reads as a glowing ring, not a flat disc
            out.vertex(cx + c0 * r0, cy, cz + s0 * r0, inner);
            out.vertex(cx + c0 * r, cy, cz + s0 * r, outer);
            out.vertex(cx + c1 * r, cy, cz + s1 * r, outer);
            out.vertex(cx + c0 * r0, cy, cz + s0 * r0, inner);
            out.vertex(cx + c1 * r, cy, cz + s1 * r, outer);
            out.vertex(cx + c1 * r0, cy, cz + s1 * r0, inner);
            n += 6;
        }
        return n;
    }

    /** One block top (x, z = block corner): faint fill plus a brighter frame. */
    private static int tile(Sink out, float x, float y, float z, float t, int rgb) {
        float a = tileAlpha(t), in = 0.06f, b = 0.09f;
        int fill = argb(rgb, 0.22f * a), edge = argb(rgb, 0.85f * a);
        int n = quad(out, x + in + b, y, z + in + b, x + 1 - in - b, z + 1 - in - b, fill);
        n += quad(out, x + in, y, z + in, x + 1 - in, z + in + b, edge);
        n += quad(out, x + in, y, z + 1 - in - b, x + 1 - in, z + 1 - in, edge);
        n += quad(out, x + in, y, z + in + b, x + in + b, z + 1 - in - b, edge);
        n += quad(out, x + 1 - in - b, y, z + in + b, x + 1 - in, z + 1 - in - b, edge);
        return n;
    }

    private static int quad(Sink out, float x0, float y, float z0, float x1, float z1, int c) {
        out.vertex(x0, y, z0, c);
        out.vertex(x1, y, z0, c);
        out.vertex(x1, y, z1, c);
        out.vertex(x0, y, z0, c);
        out.vertex(x1, y, z1, c);
        out.vertex(x0, y, z1, c);
        return 6;
    }

    static int argb(int rgb, float a) {
        return (Math.round(Math.max(0f, Math.min(1f, a)) * 255f) << 24) | (rgb & 0xFFFFFF);
    }

    /** Saturated color for hue h (0..1). */
    static int hsv(float h) {
        float r = channel(5, h), g = channel(3, h), b = channel(1, h);
        return (Math.round(r * 255) << 16) | (Math.round(g * 255) << 8) | Math.round(b * 255);
    }

    private static float channel(int n, float h) {
        float k = (n + h * 6f) % 6f;
        return 1f - 0.8f * Math.max(0f, Math.min(Math.min(k, 4f - k), 1f));
    }
}
