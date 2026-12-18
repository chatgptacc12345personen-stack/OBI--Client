package de.onyx.cosmetics;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.util.Mth;

/**
 * OBI loading screens. Game start (over Mojang's splash, which keeps doing the work): the blurred picture of your
 * design, the logo in a turning ring of light, the word mark, real progress; then the dark lifts while the lobby's
 * camera moves in behind it. Fonts and shaders are not loaded yet at that point, so everything there is a ready
 * picture (scripts/make-splash.mjs). Later waits (worlds, resources) show the same screen with live texts.
 */
public final class ObiSplash {
    private ObiSplash() {}

    /** Minecraft holds the finished splash for a second before the menu shows through. */
    private static final long EXIT_WAIT = 1000, EXIT_MS = 850;
    private static final int BG = 0x0B0912, ACCENT = 0xA78BFA, ACCENT_DEEP = 0x2E1A5C;

    // 5×7 pixel glyphs, one int per row (bit 4 = left)
    private static final int[][] GLYPH = {
        {0b01110, 0b10001, 0b10001, 0b10001, 0b10001, 0b10001, 0b01110}, // O
        {0b11110, 0b10001, 0b10001, 0b11110, 0b10001, 0b10001, 0b11110}, // B
        {0b11111, 0b00100, 0b00100, 0b00100, 0b00100, 0b00100, 0b11111}, // I
        {0b01111, 0b10000, 0b10000, 0b10000, 0b10000, 0b10000, 0b01111}, // C
        {0b10000, 0b10000, 0b10000, 0b10000, 0b10000, 0b10000, 0b11111}, // L
        {0b11111, 0b10000, 0b10000, 0b11110, 0b10000, 0b10000, 0b11111}, // E
        {0b10001, 0b11001, 0b10101, 0b10011, 0b10001, 0b10001, 0b10001}, // N
        {0b11111, 0b00100, 0b00100, 0b00100, 0b00100, 0b00100, 0b00100}, // T
    };
    private static final String LETTERS = "OBICLENT";

    static float clamp01(float v) { return Mth.clamp(v, 0f, 1f); }
    static float easeOut(float t) { t = clamp01(t); float u = 1f - t; return 1f - u * u * u; }
    static float easeInOut(float t) { t = clamp01(t); return t < 0.5f ? 4f * t * t * t : 1f - (float) Math.pow(-2f * t + 2f, 3) / 2f; }
    static float easeOutBack(float t) { t = clamp01(t); float c = 1.6f, u = t - 1f; return 1f + (c + 1f) * u * u * u + c * u * u; }
    private static int argb(float a, int rgb) { return (Mth.clamp(Math.round(a * 255f), 0, 255) << 24) | (rgb & 0xFFFFFF); }

    /** A picture of the jar, smooth when scaled (the normal dynamic texture is blocky). */
    private static final class Smoothed extends net.minecraft.client.renderer.texture.DynamicTexture {
        Smoothed(String name, com.mojang.blaze3d.platform.NativeImage img) {
            super(() -> name, img);
            sampler = com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().getClampToEdge(com.mojang.renderpearl.api.textures.FilterMode.LINEAR);
        }
    }

    private static final java.util.Map<String, ObiImages.Image> PICS = new java.util.HashMap<>();

    private static ObiImages.Image pic(String name) {
        return PICS.computeIfAbsent(name, n -> {
            try (var in = ObiSplash.class.getResourceAsStream("/assets/obi/textures/gui/splash/" + n + ".png")) {
                var img = com.mojang.blaze3d.platform.NativeImage.read(in);
                var id = net.minecraft.resources.Identifier.fromNamespaceAndPath("obi", "gui/splash/" + n);
                net.minecraft.client.Minecraft.getInstance().getTextureManager().register(id, new Smoothed("obi_" + n, img));
                return new ObiImages.Image(id, img.getWidth(), img.getHeight());
            } catch (Exception | LinkageError e) {
                OnyxCosmetics.LOG.warn("OBI: loading screen picture {}: {}", n, e.toString());
                return new ObiImages.Image(null, 1, 1);
            }
        });
    }

    /** Part (u, uw in picture pixels) of a picture at x, y, w, h in Kit pixels. */
    private static void put(GuiGraphicsExtractor g, ObiImages.Image i, float x, float y, float w, float h, float u, float uw, int color) {
        if (i == null || i.id() == null || (color >>> 24) < 3) return;
        var m = g.pose();
        int pw = Math.round(uw);
        m.pushMatrix();
        m.translate(x * Kit.U, y * Kit.U);
        m.scale(w * Kit.U / pw, h * Kit.U / i.h());
        g.blit(RenderPipelines.GUI_TEXTURED, i.id(), 0, 0, u, 0f, pw, i.h(), pw, i.h(), i.w(), i.h(), color);
        m.popMatrix();
    }

    private static void put(GuiGraphicsExtractor g, ObiImages.Image i, float cx, float cy, float w, float h, int color) {
        if (i != null) put(g, i, cx - w / 2f, cy - h / 2f, w, h, 0f, i.w(), color);
    }

    /** A rounded bar out of two half dots and a middle. */
    private static void pill(GuiGraphicsExtractor g, float x, float y, float w, float h, int color) {
        ObiImages.Image d = pic("dot");
        float r = h / 2f;
        put(g, d, x, y, r, h, 0f, d.w() / 2f, color);
        put(g, d, x + w - r, y, r, h, d.w() / 2f, d.w() / 2f, color);
        var m = g.pose();
        m.pushMatrix();
        m.translate((x + r) * Kit.U, y * Kit.U);
        m.scale((w - h) * Kit.U / 100f, h * Kit.U / 100f);
        g.fill(0, 0, 100, 100, color);
        m.popMatrix();
    }

    private static int frames;

    /**
     * Game start. ms: time since the overlay appeared; exitMs: time since loading finished, or -1 while loading
     * (for the first second of it Minecraft still holds the overlay, then the lobby shows underneath).
     */
    public static void start(GuiGraphicsExtractor g, int w, int h, float progress, long ms, long exitMs) {
        if (frames++ == 0) shown = 0f;
        Kit.fit(w, h);
        float e = exitMs < EXIT_WAIT ? 0f : easeInOut((exitMs - EXIT_WAIT) / (float) EXIT_MS);
        if (e >= 1f) return;
        float a = 1f - e, in = frames < 3 ? 0f : easeOut(ms / 600f);
        if (e <= 0f) {
            g.fill(0, 0, w, h, 0xFF0B0912);
            // the picture takes a moment to read: first one dark frame
            ObiImages.Image blur = frames < 3 ? null : ObiImages.titleBlur();
            if (blur != null) {
                // the lobby's first camera position
                float k = Math.max(w / (float) blur.w(), h / (float) blur.h()) * 1.02f;
                var m = g.pose();
                m.pushMatrix();
                m.translate((w - blur.w() * k) / 2f, (h - blur.h() * k) / 2f);
                m.scale(k, k);
                g.blit(RenderPipelines.GUI_TEXTURED, blur.id(), 0, 0, 0f, 0f, blur.w(), blur.h(), blur.w(), blur.h(), blur.w(), blur.h(), argb(in, 0xFFFFFF));
                m.popMatrix();
            }
        }
        g.fill(0, 0, w, h, argb(0.56f * a, 0x070510));
        g.fillGradient(0, h * 2 / 3, w, h, argb(0f, 0x070510), argb(0.5f * a, 0x070510));
        in *= 1f - easeOut(e * 1.6f);
        if (in <= 0.01f) return;

        int acc = Ui.accent();
        float t = ms / 1000f, pulse = 0.5f + 0.5f * (float) Math.sin(t * 2.2), cx = Kit.WM / 2f, cy = Kit.HM / 2f - 110;
        var m = g.pose();
        m.pushMatrix();
        // on the way out it comes towards you, like the picture behind it
        float grow = 1f + 0.12f * e;
        m.translate(cx * Kit.U, cy * Kit.U);
        m.scale(grow, grow);
        m.translate(-cx * Kit.U, -cy * Kit.U);
        put(g, pic("glow"), cx, cy, 420 + 30 * pulse, 420 + 30 * pulse, argb(in * (0.4f + 0.16f * pulse), acc));
        float rr = 240f * (0.8f + 0.2f * in);
        m.pushMatrix();
        m.translate(cx * Kit.U, cy * Kit.U);
        m.rotate(t * 0.45f * (float) Math.PI * 2f);
        m.translate(-cx * Kit.U, -cy * Kit.U);
        put(g, pic("ring"), cx, cy, rr, rr, argb(in, Ui.light(acc, 0.45f)));
        m.popMatrix();
        ObiImages.Image logo = ObiImages.logo();
        float s = 112f * (0.85f + 0.15f * easeOutBack(ms / 700f)) * (1f + 0.02f * pulse);
        if (logo != null) put(g, logo, cx, cy, s, s, argb(in, 0xFFFFFF));

        // the word mark slides in from both sides
        ObiImages.Image obi = pic("obi"), cl = pic("client");
        float ow = obi.w() / 2f - 8, cw = cl.w() / 2f - 8, full = ow + 14 + cw, sl = 26f * (1f - easeOut((ms - 150) / 700f)), wa = in * easeOut((ms - 150) / 600f);
        put(g, obi, cx - full / 2 - 4 - sl, cy + 172 - obi.h() / 4f, obi.w() / 2f, obi.h() / 2f, 0f, obi.w(), argb(wa, 0xFFFFFF));
        put(g, cl, cx - full / 2 + ow + 14 - 4 + sl, cy + 176 - cl.h() / 4f, cl.w() / 2f, cl.h() / 2f, 0f, cl.w(), argb(wa, Ui.light(acc, 0.65f)));

        // the bar: real progress, gliding, never back
        float want = exitMs >= 0 ? 1f : clamp01(progress);
        shown = Math.max(shown, Math.min(want, shown + (want - shown) * 0.14f + 0.0005f));
        float bw = 460, bx = cx - bw / 2, by = cy + 244, fw = Math.max(8f, bw * shown);
        pill(g, bx, by, bw, 8, argb(0.18f * in, 0xFFFFFF));
        put(g, pic("glow"), bx + fw, by + 4, 90, 90, argb(0.55f * in, acc));
        pill(g, bx, by, fw, 8, argb(in, Ui.light(acc, 0.3f)));
        ObiImages.Image word = pic(Ui.de() ? "load_de" : "load_en"), digits = pic("digits");
        String pc = Math.round(shown * 100) + "%";
        float ww = word.w() / 2f - 8, total = ww + 12;
        for (char c : pc.toCharArray()) total += c == '%' ? 18 : 12;
        float x = cx - total / 2f, ty = by + 40;
        put(g, word, x - 4, ty - word.h() / 4f, word.w() / 2f, word.h() / 2f, 0f, word.w(), argb(in, 0xECE8F5));
        x += ww + 12;
        for (char c : pc.toCharArray()) {
            int n = c == '%' ? 10 : c - '0';
            float cwid = c == '%' ? 18 : 12;
            put(g, digits, x, ty - digits.h() / 4f, cwid, digits.h() / 2f, 8 + n * 24, cwid * 2, argb(in, Ui.light(acc, 0.5f)));
            x += cwid;
        }
        m.popMatrix();
    }

    /** Highest progress shown so far in this start (the bar only fills up). */
    private static float shown;

    /** World join / respawn screen: OBI background, the lockup and the chunk progress as a line. */
    public static void world(GuiGraphicsExtractor g, int w, int h, float progress, long ms) {
        if (Soft.usable()) {
            wait(g, w, h, Ui.tr("Welt wird geladen", "Loading the world"), null, progress, ms);
            return;
        }
        MenuStyle.background(g, w, h);
        g.fill(0, 0, w, h, 0x8C0B0912);
        int size = Math.max(24, Math.min(w, h) / 6);
        float cy = h / 2f - size * 0.4f;
        lockup(g, w / 2, cy, size, 1f, ms, 1f, false);
        int bw = Math.round(Math.min(w * 0.3f, 220f)), by = Math.round(cy) + lockupBottom(size, false) + 8, bh = 2;
        g.fill(w / 2 - bw / 2, by, w / 2 + bw / 2, by + bh, 0x30FFFFFF);
        int fw = Math.round(bw * clamp01(progress));
        g.fill(w / 2 - bw / 2, by, w / 2 - bw / 2 + fw, by + bh, 0xFF000000 | Ui.accent());
    }

    /**
     * Any other wait (saving the world, preparing, resource pack download): the same OBI screen with the
     * message in the OBI font. progress < 0 = unknown, then a short light runs along the line.
     */
    public static void message(GuiGraphicsExtractor g, int w, int h, String title, String task, float progress, long ms) {
        if (Soft.usable()) {
            wait(g, w, h, title, task, progress, ms);
            return;
        }
        MenuStyle.background(g, w, h);
        g.fill(0, 0, w, h, 0x8C0B0912);
        int size = Math.max(24, Math.min(w, h) / 6);
        float cy = h / 2f - size * 0.4f;
        lockup(g, w / 2, cy, size, 1f, ms, 1f, false);
        int bw = Math.round(Math.min(w * 0.3f, 220f)), by = Math.round(cy) + lockupBottom(size, false) + 8, bh = 2;
        g.fill(w / 2 - bw / 2, by, w / 2 + bw / 2, by + bh, 0x30FFFFFF);
        int acc = 0xFF000000 | Ui.accent();
        if (progress >= 0f) {
            g.fill(w / 2 - bw / 2, by, w / 2 - bw / 2 + Math.round(bw * clamp01(progress)), by + bh, acc);
        } else {
            float p = (ms % 1400L) / 1400f, seg = bw * 0.28f;
            float x0 = w / 2f - bw / 2f + (bw + seg) * p - seg;
            int a = Math.max(Math.round(w / 2f - bw / 2f), Math.round(x0)), b = Math.min(w / 2 + bw / 2, Math.round(x0 + seg));
            if (b > a) g.fill(a, by, b, by + bh, acc);
        }
        float ty = by + 9;
        for (String line : new String[]{title, task}) {
            if (line == null || line.isBlank()) continue;
            var t = Ui.fit(line, Math.round(w * 0.8f), false);
            Ui.draw(g, t, (w - Ui.width(t)) / 2f, ty, 1f, line == title ? 0xFFE8E4F2 : 0xFFA9A3BC);
            ty += 10;
        }
    }

    /** Lowest pixel of the lockup below its centre (unscaled). */
    private static int lockupBottom(int size, boolean client) {
        int px = Math.max(2, Math.round(size / 22f)), wy = Math.round(size * 0.5f + size * 0.16f);
        return client ? wy + 10 * px + 7 * Math.max(1, px / 2) : wy + 7 * px;
    }

    /** Logo plus "OBI" (and "CLIENT" at game start), centred on (cx, cy). */
    private static void lockup(GuiGraphicsExtractor g, int cx, float cy, int size, float scale, long ms, float alpha, boolean client) {
        if (alpha <= 0f) return;
        var m = g.pose();
        m.pushMatrix();
        m.translate(cx, cy);
        m.scale(scale, scale);

        // logo: fades and settles in with a little overshoot and a small turn
        float t = (ms - 80) / 650f;
        float a = easeOut(t) * alpha;
        float s = 0.78f + 0.22f * easeOutBack(t);
        float turn = (1f - easeOut(t)) * -0.35f;
        if (a > 0f) {
            m.pushMatrix();
            m.scale(s, s);
            m.rotate(turn);
            int half = size / 2;
            ObiImages.Image logo = ObiImages.logo();
            if (logo != null) {
                g.blit(RenderPipelines.GUI_TEXTURED, logo.id(), -half, -half, 0f, 0f, size, size, logo.w(), logo.h(), logo.w(), logo.h(), argb(a, 0xFFFFFF));
            } else {
                diamond(g, half, Math.max(2, size / 12), argb(a, 0xFFFFFF));
            }
            m.popMatrix();
            sweep(g, size, ms, a);
        }

        // facet ring: flashes out once when the logo lands, then a calm pulse every 2.8 s
        ring(g, size, (ms - 420) / 900f, alpha);
        if (ms > 2400) ring(g, size, ((ms - 2400) % 2800) / 1400f, alpha * 0.5f);

        // "OBI" rises letter by letter
        int px = Math.max(2, Math.round(size / 22f));
        int wordW = 3 * 5 * px + 2 * 2 * px;
        int wy = Math.round(size * 0.5f + size * 0.16f);
        for (int i = 0; i < 3; i++) {
            float lt = easeOut((ms - 420 - i * 110) / 420f);
            if (lt <= 0f) continue;
            int x = -wordW / 2 + i * 7 * px;
            int y = wy + Math.round((1f - lt) * px * 5);
            glyph(g, i, x, y, px, argb(lt * alpha, 0xFFFFFF));
        }
        if (client) {
            int sp = Math.max(1, px / 2);
            int cw = 6 * 5 * sp + 5 * 3 * sp;
            float ct = easeOut((ms - 900) / 500f);
            if (ct > 0f) {
                int y = wy + 7 * px + 3 * px;
                int[] word = {3, 4, 2, 5, 6, 7};
                for (int i = 0; i < word.length; i++)
                    glyph(g, word[i], -cw / 2 + i * 8 * sp, y, sp, argb(ct * alpha * 0.7f, ACCENT));
            }
        }
        m.popMatrix();
    }

    private static void glyph(GuiGraphicsExtractor g, int idx, int x, int y, int px, int color) {
        int[] rows = GLYPH[idx];
        for (int r = 0; r < 7; r++)
            for (int c = 0; c < 5; c++)
                if ((rows[r] >> (4 - c) & 1) != 0) g.fill(x + c * px, y + r * px, x + (c + 1) * px, y + (r + 1) * px, color);
    }

    /** Outline of a square turned by 45°, half size r, border b. */
    private static void diamond(GuiGraphicsExtractor g, int r, int b, int color) {
        var m = g.pose();
        m.pushMatrix();
        m.rotate((float) Math.PI / 4f);
        int q = Math.round(r * 0.72f);
        g.fill(-q, -q, q, -q + b, color);
        g.fill(-q, q - b, q, q, color);
        g.fill(-q, -q + b, -q + b, q - b, color);
        g.fill(q - b, -q + b, q, q - b, color);
        m.popMatrix();
    }

    private static void ring(GuiGraphicsExtractor g, int size, float t, float alpha) {
        if (t <= 0f || t >= 1f) return;
        float k = easeOut(t);
        int r = Math.round(size * (0.6f + 0.75f * k));
        diamond(g, r, Math.max(1, size / 40), argb((1f - t) * 0.55f * alpha, ACCENT));
    }

    /** A diagonal light band crossing the logo every 2.4 s while loading. */
    private static void sweep(GuiGraphicsExtractor g, int size, long ms, float alpha) {
        if (ms < 1100) return;
        float t = ((ms - 1100) % 2400) / 700f;
        if (t >= 1f) return;
        int half = size / 2;
        var m = g.pose();
        m.pushMatrix();
        m.translate(Mth.lerp(easeInOut(t), -size * 0.9f, size * 0.9f), 0f);
        m.rotate(0.45f);
        int bw = Math.max(3, size / 9);
        g.fill(-bw / 3, -half, bw / 3, half, argb(0.16f * alpha * (1f - Math.abs(t * 2f - 1f)), 0xFFFFFF));
        m.popMatrix();
    }

    // ------------------------------------------------------------------ waiting, in the lobby's look

    private static float shownWait;
    private static long waitStart, waitLast;
    private static String waitFor = "";

    private static String tip(int i) {
        return switch (i % 5) {
            case 0 -> Ui.tr("Rechts-Shift öffnet im Spiel das OBI-Menü.", "Right Shift opens the OBI menu in the game.");
            case 1 -> Ui.tr("Das Esc-Menü zeigt dein Loadout und die Welt-Einstellungen.", "The Esc menu shows your loadout and the world settings.");
            case 2 -> Ui.tr("In der Lobby wechselst du rechts das Design mit einem Klick.", "In the lobby you switch the design on the right with one click.");
            case 3 -> Ui.tr("Klick deine Figur in der Lobby an, dann winkt sie.", "Click your player in the lobby and they wave.");
            default -> Ui.tr("Das Bild deiner Welt wird beim Pausieren neu aufgenommen.", "The picture of your world is taken anew when you pause.");
        };
    }

    /** The blurred design, the logo in a turning ring of light, what is happening, a bar, a tip. */
    private static void wait(GuiGraphicsExtractor g, int w, int h, String title, String task, float progress, long ms) {
        Kit.fit(w, h);
        // one wait after the other (preparing, then loading chunks) stays one picture, without a new fade
        long now = net.minecraft.util.Util.getMillis();
        if (now - waitLast > 600) waitStart = now;
        if (now - waitLast > 600 || !String.valueOf(title).equals(waitFor)) shownWait = 0f;
        waitLast = now;
        waitFor = String.valueOf(title);
        MenuStyle.background(g, w, h);
        ObiImages.Image pic = ObiImages.title(), blur = ObiImages.titleBlur();
        if (pic != null && blur != null) {
            float[] f = MenuStyle.frame(w, h, pic);
            Soft.image(g, blur.id(), f[0], f[1], f[2], f[3], 0f, 0f, 0f, 1f, 1f, true, 0xFFFFFFFF);
        }
        int design = Worlds.index(Worlds.current());
        g.fill(0, 0, w, h, 0x90070510);
        Soft.lobby(g, w, h, design < 0 ? 6 : design, (System.currentTimeMillis() % 3_600_000L) / 1000f, Ui.light(Ui.accent(), 0.4f), 0.6f);

        float cx = Kit.WM / 2f, cy = Kit.HM / 2f - 110, in = easeOut((now - waitStart) / 500f), t = (System.currentTimeMillis() % 3_600_000L) / 1000f;
        float pulse = 0.5f + 0.5f * (float) Math.sin(t * 2.2);
        Kit.glow(g, cx - 70, cy - 70, 140, 140, 70, 90, Kit.al(0xFF000000 | Ui.accent(), in * (0.25f + 0.15f * pulse)));
        int dots = 40;
        for (int i = 0; i < dots; i++) {
            float q = ((i / (float) dots - t * 0.45f) % 1f + 1f) % 1f, a = 0.10f + 0.90f * q * q * q, r = 2.4f + 2.6f * q * q;
            double an = i * Math.PI * 2 / dots;
            float rr = 104f * (0.8f + 0.2f * in), x = cx + rr * (float) Math.cos(an), y = cy + rr * (float) Math.sin(an);
            Kit.fill(g, x - r, y - r, r * 2, r * 2, r, Kit.al(0xFF000000 | Ui.light(Ui.accent(), 0.2f + 0.5f * q), a * in));
        }
        ObiImages.Image logo = ObiImages.logo();
        float s = 112f * (0.85f + 0.15f * easeOutBack((now - waitStart) / 600f)) * (1f + 0.02f * pulse);
        if (logo != null) Kit.picture(g, logo, cx - s / 2, cy - s / 2, s, s, 0, 1f, Kit.al(0xFFFFFFFF, in));

        var obi = Ui.d("OBI");
        var cl = Ui.dl("CLIENT");
        float ow = Kit.width(obi, 46), full = ow + 14 + Kit.width(cl, 33);
        Kit.text(g, obi, cx - full / 2, cy + 172, 46, Kit.al(0xFFFFFFFF, in));
        Kit.text(g, cl, cx - full / 2 + ow + 14, cy + 176, 33, Kit.al(0xFF000000 | Ui.light(Ui.accent(), 0.65f), in));

        // the bar: real progress glides up, never back; without a number a light runs along
        float bw = 460, bx = cx - bw / 2, by = cy + 244;
        int lo = 0xFF000000 | Ui.accent(), hi = 0xFF000000 | Ui.light(Ui.accent(), 0.5f);
        Kit.fill(g, bx, by, bw, 8, 4, Kit.al(0x30FFFFFF, in));
        if (progress >= 0f) {
            shownWait = Math.max(shownWait, shownWait + (clamp01(progress) - shownWait) * 0.12f);
            float fw = Math.max(8, bw * shownWait);
            Kit.glow(g, bx, by, fw, 8, 4, 14, Kit.al(Kit.acc(0x90), in));
            Kit.fillH(g, bx, by, fw, 8, 4, Kit.al(lo, in), Kit.al(hi, in));
        } else {
            float p = 0.5f - 0.5f * (float) Math.cos(t * 2.4), fw = 130;
            Kit.glow(g, bx + (bw - fw) * p, by, fw, 8, 4, 14, Kit.al(Kit.acc(0x90), in));
            Kit.fillH(g, bx + (bw - fw) * p, by, fw, 8, 4, Kit.al(lo, in), Kit.al(hi, in));
        }
        String line = title == null ? "" : title;
        if (progress >= 0f) line += "  ·  " + Math.round(shownWait * 100) + " %";
        Kit.textC(g, Kit.fit(line, Kit.WM * 0.8f, 18, true), cx, by + 38, 18, Kit.al(0xFFECE8F5, in));
        if (task != null && !task.isBlank()) Kit.textC(g, Kit.fit(task, Kit.WM * 0.8f, 15, false), cx, by + 66, 15, Kit.al(0xFFA59FB9, in));

        float tp = (t / 5f) % 1f, ta = clamp01(Math.min(tp, 1f - tp) * 10f) * in;
        Kit.textC(g, Ui.t(tip((int) (t / 5f))), cx, Kit.HM - 70, 16, Kit.al(0xFFB6B0C9, ta));
    }
}
