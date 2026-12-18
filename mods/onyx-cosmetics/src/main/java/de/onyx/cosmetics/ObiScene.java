package de.onyx.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;

/**
 * Your player inside the OBI world film: once the camera has come to rest he does something that fits the
 * place (fishes and climbs up to the oasis hut, lies down on a bed, sits by the lava, ...). The launcher
 * renders him with your skin, seen from the scene's angle and in its light (actor.png, rows of poses) and
 * writes the timeline (actor.json, kind "scene"); front.png is the part of the still picture standing in
 * front of him. Positions are pixels of the film, so he stays in place however the film covers the screen.
 * The same drawing as sceneComposite.ts in the launcher (its preview).
 */
final class ObiScene {
    private ObiScene() {}

    private record Step(int row, int frames, float frameMs, boolean loop, float start, float dur, float fx0, float fy0, float fx1, float fy1,
                        float size0, float size1, boolean shadow, boolean behind, float fadeIn, float fadeOut, String fx, float bx, float by) {}

    private static JsonObject parsedFrom;
    private static Step[] steps;
    private static float[][][] tips;
    private static float cell, view, anchor, filmW, filmH, shDx, shDy, shA;
    /** Where the stand-in player of the recording was in every film frame: x, y (feet), height, row, frame (-1: by
     *  time) or null (not in the picture). Played before the steps; trackFps frames per second. */
    private static float[][] track;
    private static float trackFps = 30f;

    private static float f(JsonElement e, float d) {
        try { return e.getAsFloat(); } catch (RuntimeException ex) { return d; }
    }

    private static boolean parse(JsonObject m) {
        if (!Worlds.current().isEmpty()) { // the lobby draws the designs itself
            parsedFrom = null;
            steps = null;
            return false;
        }
        if (m == parsedFrom) return steps != null;
        parsedFrom = m;
        steps = null;
        try {
            if (!m.has("kind") || !"scene".equals(m.get("kind").getAsString())) return false;
            cell = f(m.get("cell"), 256);
            view = f(m.get("view"), 48);
            anchor = f(m.get("anchor"), 0.84f);
            JsonArray film = m.getAsJsonArray("film");
            filmW = f(film.get(0), 1280);
            filmH = f(film.get(1), 720);
            JsonArray sh = m.getAsJsonArray("shadow");
            shDx = f(sh.get(0), 0);
            shDy = f(sh.get(1), 0);
            shA = f(sh.get(2), 0.3f);
            JsonArray st = m.getAsJsonArray("steps");
            Step[] out = new Step[st.size()];
            for (int i = 0; i < out.length; i++) {
                JsonObject s = st.get(i).getAsJsonObject();
                JsonArray from = s.getAsJsonArray("from"), to = s.getAsJsonArray("to"), size = s.getAsJsonArray("size");
                JsonElement bob = s.get("bobber");
                boolean hasBob = bob != null && bob.isJsonArray();
                out[i] = new Step(s.get("row").getAsInt(), Math.max(1, s.get("frames").getAsInt()), Math.max(16f, f(s.get("frameMs"), 100)),
                    s.get("loop").getAsBoolean(), f(s.get("start"), 0), f(s.get("dur"), 0),
                    f(from.get(0), 0), f(from.get(1), 0), f(to.get(0), 0), f(to.get(1), 0), f(size.get(0), 100), f(size.get(1), 100),
                    s.get("shadow").getAsBoolean(), s.get("behind").getAsBoolean(), f(s.get("fadeIn"), 0), f(s.get("fadeOut"), 0),
                    s.has("fx") ? s.get("fx").getAsString() : "",
                    hasBob ? f(bob.getAsJsonArray().get(0), 0) : 0, hasBob ? f(bob.getAsJsonArray().get(1), 0) : 0);
            }
            JsonArray tp = m.getAsJsonArray("tips");
            tips = new float[tp.size()][][];
            for (int r = 0; r < tips.length; r++) {
                JsonArray row = tp.get(r).getAsJsonArray();
                tips[r] = new float[row.size()][];
                for (int k = 0; k < row.size(); k++) {
                    JsonElement e = row.get(k);
                    tips[r][k] = e.isJsonArray() ? new float[]{f(e.getAsJsonArray().get(0), 0), f(e.getAsJsonArray().get(1), 0)} : null;
                }
            }
            track = null;
            if (m.has("track") && m.get("track").isJsonObject()) {
                JsonObject t = m.getAsJsonObject("track");
                trackFps = Math.max(1f, f(t.get("fps"), 30));
                JsonArray pts = t.getAsJsonArray("pts");
                track = new float[pts.size()][];
                for (int i = 0; i < track.length; i++) {
                    JsonElement e = pts.get(i);
                    if (!e.isJsonArray()) continue;
                    JsonArray a = e.getAsJsonArray();
                    track[i] = new float[]{f(a.get(0), 0), f(a.get(1), 0), f(a.get(2), 100), f(a.get(3), 0), f(a.get(4), -1)};
                }
            }
            steps = out;
            return true;
        } catch (RuntimeException e) {
            OnyxCosmetics.LOG.warn("OBI: scene timeline unreadable: {}", e.toString());
            return false;
        }
    }

    private static float ease(float x) {
        x = Math.max(0f, Math.min(1f, x));
        return x < 0.5f ? 2f * x * x : 1f - (float) Math.pow(-2f * x + 2f, 2) / 2f;
    }

    /** True when a scene plays over the film (then the menu's own host player stays away). */
    static boolean active() {
        var m = ObiImages.actorMeta();
        return ObiFilm.image() != null && ObiImages.actor() != null && m != null && parse(m);
    }

    /** Draws the player of this moment over the film (film covers the screen at frame f). */
    static void draw(DrawContext g, int w, int h) {
        if (!active()) return;
        ObiImages.Image film = ObiFilm.image(), sheet = ObiImages.actor(), front = ObiImages.front();
        float ms = ObiTitle.tick();
        if (track != null && ms * trackFps / 1000f < track.length) {
            drawTrack(g, w, h, film, sheet, ms);
            return;
        }
        Step s = null;
        for (Step x : steps) if (ms >= x.start) s = x;
        if (s == null) return;
        float into = ms - s.start;
        if (s.dur > 0) into = Math.min(into, s.dur);
        float k = s.dur > 0 ? ease(into / s.dur) : 0f;
        float fx = s.fx0 + (s.fx1 - s.fx0) * k, fy = s.fy0 + (s.fy1 - s.fy0) * k, size = s.size0 + (s.size1 - s.size0) * k;
        float cellPx = size * view / 32f, cx = fx - cellPx / 2f, cy = fy - anchor * cellPx;
        float alpha = 1f;
        if (s.fadeIn > 0) alpha = Math.min(alpha, into / s.fadeIn);
        if (s.fadeOut > 0 && s.dur > 0) alpha = Math.min(alpha, (s.dur - into) / s.fadeOut);
        alpha = Math.max(0f, Math.min(1f, alpha));
        int frame = (int) (into / s.frameMs);
        frame = s.loop ? frame % s.frames : Math.min(s.frames - 1, frame);

        float[] fr = MenuStyle.frame(w, h, film);
        float sc = fr[2] / filmW;
        var mat = g.getMatrices();
        mat.pushMatrix();
        mat.translate(fr[0], fr[1]);
        mat.scale(sc, sc);
        Glass.begin(g);
        if (s.shadow) {
            // soft contact shadow, a few stacked ovals
            float sx = fx + shDx * size, sy = fy + shDy * size;
            for (int i = 0; i < 3; i++) {
                float rw = size * (0.2f + 0.05f * i), rh = size * (0.05f + 0.014f * i);
                Glass.pill(sx - rw, sy - rh, rw * 2, rh * 2, rh, Glass.alpha(0xFF000000, shA * alpha * (0.5f - 0.13f * i)));
            }
        }
        if ("bobber".equals(s.fx)) bobber(s, frame, into, cx, cy, cellPx, alpha, ms);
        if ("teleport".equals(s.fx)) sparks(fx, fy, size, into, s.fadeIn);
        Glass.end();
        int color = Glass.alpha(0xFFFFFFFF, alpha);
        if ("flicker".equals(s.fx)) {
            // the lava's warm light breathes on him
            float fl = 0.5f + 0.5f * (float) Math.sin(ms / 230.0) * (float) Math.sin(ms / 517.0 + 1.3);
            int gb = 232 - Math.round(26 * fl);
            color = Glass.alpha(0xFF000000 | 0xFF0000 | gb << 8 | (gb - 22), alpha);
        } else if ("underwater".equals(s.fx)) {
            // outside the glass in the sea: blue and a little see-through
            color = Glass.alpha(0xFF78AACD, alpha * 0.72f);
        }
        mat.pushMatrix();
        mat.translate(cx, cy);
        mat.scale(cellPx / cell, cellPx / cell);
        int c = Math.round(cell);
        g.drawTexture(RenderPipelines.GUI_TEXTURED, sheet.id(), 0, 0, frame * cell, s.row * cell, c, c, c, c, sheet.w(), sheet.h(), color);
        mat.popMatrix();
        if (s.behind && front != null) {
            int x0 = Math.max(0, Math.round(cx)), y0 = Math.max(0, Math.round(cy));
            int x1 = Math.min(Math.round(filmW), Math.round(cx + cellPx)), y1 = Math.min(Math.round(filmH), Math.round(cy + cellPx));
            if (x1 > x0 && y1 > y0) {
                float fs = front.w() / filmW;
                g.drawTexture(RenderPipelines.GUI_TEXTURED, front.id(), x0, y0, x0 * fs, y0 * fs, x1 - x0, y1 - y0, Math.round((x1 - x0) * fs), Math.round((y1 - y0) * fs), front.w(), front.h());
            }
        }
        mat.popMatrix();
    }

    /** The player where the stand-in of the recording was, frame by frame (also while the camera flies). */
    private static void drawTrack(DrawContext g, int w, int h, ObiImages.Image film, ObiImages.Image sheet, float ms) {
        float at = ms * trackFps / 1000f;
        int i = (int) at;
        float[] a = track[i];
        if (a == null) return;
        float[] b = i + 1 < track.length && track[i + 1] != null ? track[i + 1] : a;
        float k = at - i;
        float fx = a[0] + (b[0] - a[0]) * k, fy = a[1] + (b[1] - a[1]) * k, size = a[2] + (b[2] - a[2]) * k;
        // fade in for a few frames when he comes into the picture
        int seen = 0;
        while (seen < 5 && i - seen - 1 >= 0 && track[i - seen - 1] != null) seen++;
        float alpha = Math.min(1f, (seen + k) / 5f);
        int row = Math.max(0, Math.round(a[3]));
        int cols = Math.max(1, Math.round(sheet.w() / cell));
        int frame = a[4] >= 0 ? Math.round(a[4]) : (int) (ms / 180f) % Math.min(8, cols);
        float cellPx = size * view / 32f, cx = fx - cellPx / 2f, cy = fy - anchor * cellPx;
        float[] fr = MenuStyle.frame(w, h, film);
        float sc = fr[2] / filmW;
        var mat = g.getMatrices();
        mat.pushMatrix();
        mat.translate(fr[0], fr[1]);
        mat.scale(sc, sc);
        mat.translate(cx, cy);
        mat.scale(cellPx / cell, cellPx / cell);
        int c = Math.round(cell);
        g.drawTexture(RenderPipelines.GUI_TEXTURED, sheet.id(), 0, 0, frame * cell, row * cell, c, c, c, c, sheet.w(), sheet.h(), Glass.alpha(0xFFFFFFFF, alpha));
        mat.popMatrix();
    }

    /** Fishing line from the rod tip to the bobber, rings on the water; reeling pulls the bobber in and a fish comes up. */
    private static void bobber(Step s, int frame, float into, float cx, float cy, float cellPx, float alpha, float ms) {
        float[][] row = s.row < tips.length ? tips[s.row] : null;
        float[] tip = row != null && frame < row.length ? row[frame] : null;
        if (tip == null) return;
        float tx = cx + tip[0] * cellPx, ty = cy + tip[1] * cellPx;
        float bx = s.bx, by = s.by;
        boolean reel = s.dur > 0 && neighbour(s, 1) != null && !"bobber".equals(neighbour(s, 1).fx);
        boolean cast = s.dur > 0 && (neighbour(s, -1) == null || !"bobber".equals(neighbour(s, -1).fx));
        float pull = reel ? ease(into / s.dur) : cast ? 1f - ease((into / s.dur - 0.45f) / 0.55f) : 0f;
        if (!reel && !cast) by += (float) Math.sin(ms / 420.0) * 0.8f; // floats on the small waves
        // the bobber flies in towards the rod tip while reeling
        bx += (tx - bx) * pull * 0.85f;
        by += (ty + 18f - by) * pull * 0.85f;
        int line = Glass.alpha(0xFFE8E8EC, 0.7f * alpha);
        float sag = 16f * (1f - pull);
        float px = tx, py = ty;
        for (int i = 1; i <= 8; i++) {
            float t = i / 8f;
            float qx = tx + (bx - tx) * t, qy = ty + (by - ty) * t + sag * 4f * t * (1f - t);
            Glass.line(px, py, qx, qy, 0.8f, line);
            px = qx;
            py = qy;
        }
        if (!reel && !cast) {
            // rings spreading on the water
            for (int i = 0; i < 2; i++) {
                float r = ((ms / 1400f + i * 0.5f) % 1f);
                float rw = 4f + r * 16f;
                Glass.pill(bx - rw, by - rw * 0.3f, rw * 2f, rw * 0.6f, rw * 0.3f, Glass.alpha(0xFFFFFFFF, 0.16f * (1f - r) * alpha));
            }
        }
        if (reel && pull > 0.55f) {
            // the catch: a small fish hanging on the line, wriggling
            float wig = (float) Math.sin(ms / 70.0) * 1.2f;
            Glass.pill(bx - 3f + wig, by, 6f, 11f, 2.5f, Glass.alpha(0xFFC08A55, alpha));
            Glass.pill(bx - 2f + wig, by + 9f, 4f, 3f, 1f, Glass.alpha(0xFF8E623C, alpha));
        } else {
            Glass.pill(bx - 2.5f, by - 3.5f, 5f, 3.5f, 1.2f, Glass.alpha(0xFFD83A3A, alpha));
            Glass.pill(bx - 2.5f, by - 0.5f, 5f, 2.5f, 1.2f, Glass.alpha(0xFFF0F0F0, alpha));
        }
    }

    /** The step before (-1) or after (+1) this one, or null. */
    private static Step neighbour(Step s, int d) {
        for (int i = 0; i < steps.length; i++) if (steps[i] == s) return i + d >= 0 && i + d < steps.length ? steps[i + d] : null;
        return null;
    }

    /** Purple ender sparks rising around him while he appears. */
    private static void sparks(float fx, float fy, float size, float into, float fadeIn) {
        float life = Math.max(1f, fadeIn * 1.8f);
        if (into > life) return;
        float a = 1f - into / life;
        for (int i = 0; i < 18; i++) {
            float seed = i * 12.9898f;
            float ox = (float) Math.sin(seed) * size * 0.32f, rise = ((into / life) + (i % 5) * 0.13f) % 1f;
            float y = fy - size * (0.1f + 0.9f * rise) + (float) Math.cos(seed * 1.7f) * size * 0.05f;
            float d = size * 0.035f + (i % 3);
            Glass.pill(fx + ox - d / 2f, y - d / 2f, d, d, 0.5f, Glass.alpha(i % 2 == 0 ? 0xFFC77DFF : 0xFF8A3FD9, a * (1f - rise * 0.6f)));
        }
    }
}
