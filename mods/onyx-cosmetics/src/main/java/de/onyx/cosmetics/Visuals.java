package de.onyx.cosmetics;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Visual effects written by the OBI launcher (config/obi-cosmetics/visuals.json). Immutable.
 * Everything here is drawn only on this client and never changes gameplay.
 */
public final class Visuals {
    /** null = all vanilla. */
    public static volatile Visuals current;

    public final String crosshair;
    public final int crosshairColor, crosshairSize, crosshairGap, crosshairThickness;
    public final boolean crosshairOutline;
    /** Sizes in real screen pixels instead of GUI pixels (fine crosshairs, down to a 1-pixel dot). */
    public final boolean crosshairExact;
    /** Drawn smooth (anti-aliased shapes in screen pixels) instead of square pixels. */
    public final boolean crosshairSmooth;
    /** Own pixel crosshair (style "pixel"): ARGB per cell, row by row, 0 = empty; null = none. */
    public final int[] crosshairPixels;
    public final int crosshairPixelSize;
    public final boolean outline, outlinePulse, outlineRainbow;
    public final int outlineColor, outlineColor2;
    /** solid, gradient (color → color2 and back), heartbeat (double beat), flicker (like a torch) */
    public final String outlineStyle;
    public final float outlineWidth;
    public final String swing;
    public final float swingSpeed, swingScale, swingX, swingY;
    public final boolean noEquipDip;
    public final boolean cape;
    /** OBI menu look (title screen, menus without a world); on unless switched off. */
    public final boolean menu;
    /** Live scene behind the OBI main menu (config/obi-cosmetics/scene.zip); on unless switched off. */
    public final boolean menuScene;
    /** Jump circles, step tiles, inspect animation, wings and crown. Never null. */
    public final de.onyx.cosmetics.fx.FxConfig fx;
    /** Own skin from the OBI pack (obi:textures/entity/skin.png); slim = 3-pixel arms. */
    public final boolean skin, skinSlim;
    /** vanilla item path (e.g. "iron_sword") → own swing style of the OBI tool on it; never null */
    public final java.util.Map<String, String> toolSwing;
    /** vanilla item path → inspect style of the OBI tool on it ("none" = no inspect); never null */
    public final java.util.Map<String, String> toolInspect;

    private Visuals(JsonObject o) {
        JsonObject c = obj(o, "crosshair"), l = obj(o, "outline"), s = obj(o, "swing"), k = obj(o, "cape"), sk = obj(o, "skin");
        crosshair = str(c, "style", "vanilla");
        crosshairColor = SkyConfig.rgb(c, "color", 0xFFFFFF);
        crosshairExact = SkyConfig.bool(c, "exact", false);
        crosshairSize = Math.round(SkyConfig.num(c, "size", 5f, crosshairExact ? 40f : 12f));
        crosshairGap = Math.round(SkyConfig.num(c, "gap", 2f, crosshairExact ? 30f : 8f));
        crosshairThickness = Math.max(1, Math.round(SkyConfig.num(c, "thickness", 1f, crosshairExact ? 8f : 3f)));
        crosshairOutline = SkyConfig.bool(c, "outline", true);
        crosshairSmooth = SkyConfig.bool(c, "smooth", false);
        crosshairPixels = pixels(c);
        crosshairPixelSize = crosshairPixels == null ? 0 : (int) Math.round(Math.sqrt(crosshairPixels.length));
        outline = SkyConfig.bool(l, "on", false);
        outlineColor = SkyConfig.rgb(l, "color", 0x8B5CF6);
        outlineWidth = Math.max(1f, SkyConfig.num(l, "width", 3f, 6f));
        outlinePulse = SkyConfig.bool(l, "pulse", false);
        outlineRainbow = SkyConfig.bool(l, "rainbow", false);
        outlineStyle = str(l, "style", "solid");
        outlineColor2 = SkyConfig.rgb(l, "color2", 0x22D3EE);
        swing = str(s, "style", "vanilla");
        swingSpeed = Math.max(0.4f, SkyConfig.num(s, "speed", 1f, 2f));
        swingScale = Math.max(0.5f, SkyConfig.num(s, "scale", 1f, 1.5f));
        swingX = clamp(s, "x");
        swingY = clamp(s, "y");
        noEquipDip = SkyConfig.bool(s, "noEquipDip", false);
        cape = SkyConfig.bool(k, "on", false);
        menu = SkyConfig.bool(obj(o, "menu"), "on", true);
        menuScene = SkyConfig.bool(obj(o, "menu"), "scene", true);
        fx = de.onyx.cosmetics.fx.FxConfig.from(o);
        skin = SkyConfig.bool(sk, "on", false);
        skinSlim = SkyConfig.bool(sk, "slim", false);
        java.util.Map<String, String> ts = new java.util.HashMap<>();
        JsonObject tso = obj(o, "toolSwing");
        for (var e : tso.entrySet()) {
            if (e.getValue().isJsonPrimitive() && e.getKey().matches("[a-z_]{1,32}")) ts.put(e.getKey(), e.getValue().getAsString());
        }
        toolSwing = java.util.Map.copyOf(ts);
        java.util.Map<String, String> ti = new java.util.HashMap<>();
        for (var e : obj(o, "toolInspect").entrySet()) {
            if (e.getValue().isJsonPrimitive() && e.getKey().matches("[a-z_]{1,32}")) ti.put(e.getKey(), e.getValue().getAsString());
        }
        toolInspect = java.util.Map.copyOf(ti);
    }

    /** "pixels": N rows of N chars ("." or "1"–"4"), "palette": 4 hex colors → ARGB cells; null if anything is off. */
    static int[] pixels(JsonObject c) {
        try {
            var rows = c.getAsJsonArray("pixels");
            var pal = c.getAsJsonArray("palette");
            int n = rows.size();
            if (n < 3 || n > 32 || pal.size() < 4) return null;
            int[] col = new int[4];
            for (int i = 0; i < 4; i++) col[i] = 0xFF000000 | Integer.parseInt(pal.get(i).getAsString(), 16);
            int[] out = new int[n * n];
            for (int y = 0; y < n; y++) {
                String r = rows.get(y).getAsString();
                if (r.length() != n) return null;
                for (int x = 0; x < n; x++) {
                    char ch = r.charAt(x);
                    out[y * n + x] = ch >= '1' && ch <= '4' ? col[ch - '1'] : 0;
                }
            }
            return out;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static JsonObject obj(JsonObject o, String k) {
        return o.has(k) && o.get(k).isJsonObject() ? o.getAsJsonObject(k) : new JsonObject();
    }

    private static String str(JsonObject o, String k, String d) {
        try {
            return o.get(k).getAsString();
        } catch (RuntimeException e) {
            return d;
        }
    }

    private static float clamp(JsonObject o, String k) {
        try {
            return Math.max(-0.5f, Math.min(0.5f, o.get(k).getAsFloat()));
        } catch (RuntimeException e) {
            return 0f;
        }
    }

    public static Visuals parse(String json) {
        return new Visuals(JsonParser.parseString(json).getAsJsonObject());
    }

    /** The visuals file as the launcher wrote it; in-game switches (ObiMenu) are laid over a copy of it. */
    static JsonObject raw;

    public static Visuals load(Path file) {
        try {
            raw = Files.isRegularFile(file) ? JsonParser.parseString(Files.readString(file)).getAsJsonObject() : null;
            return withSwitches();
        } catch (Exception e) {
            raw = null;
            OnyxCosmetics.LOG.warn("OBI visuals could not be read, using vanilla: {}", e.toString());
            return null;
        }
    }

    /** The launcher file with what was switched off in the OBI menu in-game; null without a file. */
    static Visuals withSwitches() {
        if (raw == null) return null;
        JsonObject o = raw.deepCopy();
        for (String id : ObiMenu.off()) ObiMenu.switchOff(o, id);
        return new Visuals(o);
    }

    /** Outline color for this frame (ARGB), with optional rainbow and pulse. */
    public int outlineArgb(long timeMs) {
        int rgb = outlineRainbow
                ? net.minecraft.util.math.MathHelper.hsvToRgb((timeMs % 4000L) / 4000f, 0.75f, 1f) & 0xFFFFFF
                : de.onyx.cosmetics.fx.OutlineFx.rgb(outlineStyle, outlineColor, outlineColor2, timeMs);
        float a = outlinePulse ? 0.55f + 0.45f * (float) Math.sin(timeMs / 260.0) : 1f;
        a *= de.onyx.cosmetics.fx.OutlineFx.alpha(outlineStyle, timeMs);
        return (Math.round(Math.max(0f, Math.min(1f, a)) * 255f) << 24) | rgb;
    }
}
