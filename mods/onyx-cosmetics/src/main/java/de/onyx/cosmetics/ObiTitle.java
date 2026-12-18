package de.onyx.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;

/**
 * Your player in the title picture: a sprite sheet made by the launcher (rowing a boat, swimming or walking,
 * with your skin) moved along a path that fits the world. It comes in once per game session, then stays and
 * bobs gently; a boat leaves a small wake and is mirrored in the water.
 */
public final class ObiTitle {
    private ObiTitle() {}

    // must match ANCHOR in titleArt.ts: height of the waterline / body centre / feet in a frame
    private static float anchor(String kind) {
        return switch (kind) { case "boat" -> 0.72f; case "swim" -> 0.55f; default -> 0.92f; };
    }

    private static long last = -1L;
    private static float clock;

    /** Time that never jumps: a hitch of the game only slows the scene down for a moment. */
    static float tick() {
        long now = Util.getMeasuringTimeMs();
        // the world film is still loading its first picture: the scene waits for it
        if (ObiFilm.waiting()) {
            last = now;
            return clock;
        }
        if (last >= 0) clock += Math.min(50L, Math.max(0L, now - last));
        last = now;
        return clock;
    }

    static void reset() {
        last = -1L;
        clock = 0f;
    }

    private static float f(JsonObject o, String k, float d) {
        try { return o.get(k).getAsFloat(); } catch (RuntimeException e) { return d; }
    }

    private static float at(JsonObject o, String k, int i, float d) {
        try { JsonArray a = o.getAsJsonArray(k); return a.get(i).getAsFloat(); } catch (RuntimeException e) { return d; }
    }

    /** Draws the player over the title picture, which covers (ox, oy, dw, dh) on screen. */
    public static void draw(DrawContext g, int ox, int oy, int dw, int dh) {
        ObiImages.Image sheet = ObiImages.actor();
        JsonObject m = ObiImages.actorMeta();
        if (sheet == null || m == null) return;
        int frames = Math.max(1, Math.round(f(m, "frames", 1)));
        float frameMs = Math.max(40f, f(m, "frameMs", 120));
        float enterMs = Math.max(1f, f(m, "enterMs", 5000));
        String kind = m.has("kind") ? m.get("kind").getAsString() : "walk";
        boolean reflect = m.has("reflect") && m.get("reflect").getAsBoolean();
        float ms = tick();

        float t = MathHelper.clamp(ms / enterMs, 0f, 1f);
        float e = 1f - (1f - t) * (1f - t); // glides in and slows down at the end
        float fx = MathHelper.lerp(e, at(m, "from", 0, 1.2f), at(m, "to", 0, 0.75f));
        float fy = MathHelper.lerp(e, at(m, "from", 1, 0.8f), at(m, "to", 1, 0.8f));
        int s = Math.max(16, Math.round(f(m, "size", 0.3f) * dh));
        float bob = kind.equals("walk") ? 0f : (float) Math.sin(ms / 900.0) * s * 0.012f;
        int ax = ox + Math.round(fx * dw), ay = oy + Math.round(fy * dh + bob);
        float an = anchor(kind);
        int x = ax - s / 2, y = ay - Math.round(an * s);

        // which frame: the full cycle while moving in; afterwards rest (boat, walk) or tread water slowly (swim)
        int frame;
        if (t < 1f) frame = (int) (ms / frameMs) % frames;
        else if (kind.equals("swim")) frame = (int) (ms / (frameMs * 2.2f)) % frames;
        else frame = 0;
        int fw = sheet.w() / frames, fh = sheet.h();

        if (kind.equals("walk")) {
            // soft contact shadow under the feet
            int sw = Math.round(s * 0.36f), sh = Math.max(2, s / 28);
            g.fill(ax - sw / 2, ay - sh, ax + sw / 2, ay + sh, 0x40000000);
            g.fill(ax - sw / 3, ay - sh, ax + sw / 3, ay + sh, 0x30000000);
        }
        if (kind.equals("boat")) {
            // wake behind the boat while it moves, fading out when it stops
            float wake = t < 1f ? 1f : Math.max(0f, 1f - (ms - enterMs) / 1500f);
            if (wake > 0f) {
                for (int i = 0; i < 4; i++) {
                    int len = Math.round(s * (0.5f - i * 0.1f)), wy = ay + 1 + i * Math.max(1, s / 40);
                    int a = Math.round(wake * (90 - i * 20));
                    g.fill(ax + s / 6 + i * s / 12, wy, ax + s / 6 + i * s / 12 + len, wy + 1, (a << 24) | 0xFFFFFF);
                }
            }
        }
        if (reflect) {
            // the part above the waterline mirrored below it, faint and squashed
            int part = Math.round(an * fh);
            var mat = g.getMatrices();
            mat.pushMatrix();
            mat.translate(x, ay);
            mat.scale(1f, -0.55f);
            g.drawTexture(RenderPipelines.GUI_TEXTURED, sheet.id(), 0, 0, frame * fw, 0, s, Math.round(an * s), fw, part, sheet.w(), sheet.h(), 0x48FFFFFF);
            mat.popMatrix();
        }
        g.drawTexture(RenderPipelines.GUI_TEXTURED, sheet.id(), x, y, frame * fw, 0, s, s, fw, fh, sheet.w(), sheet.h(), 0xFFFFFFFF);
    }
}
