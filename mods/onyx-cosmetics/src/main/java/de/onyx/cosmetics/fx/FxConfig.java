package de.onyx.cosmetics.fx;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Effects from visuals.json that need the mod's own drawing: jump circles, step tiles, the inspect
 * animation and the two accessories (wings, crown). Immutable, every value clamped.
 * Purely visual and only on this client; nothing here is sent to a server or changes gameplay.
 * No Minecraft classes here so it can be unit-tested without the game.
 */
public final class FxConfig {
    public static final String[] INSPECT_STYLES = {"karambit", "flip", "spin", "toss", "edge", "heft", "raise", "twirl"};
    public static final String[] WING_STYLES = {"feather", "crystal"};
    public static final String[] CROWN_STYLES = {"crown", "halo"};

    public final boolean jump, jumpRainbow;
    public final int jumpColor;
    public final float jumpSize;
    public final boolean jumpDouble;

    public final boolean steps, stepsRainbow;
    public final int stepsColor;
    public final float stepsFade;

    public final boolean inspect;
    public final String inspectStyle;
    public final int inspectKey;
    public final float inspectSpeed;

    public final boolean wings;
    public final String wingStyle;
    public final int wingColorA, wingColorB;
    public final float wingSize;

    public final boolean crown;
    public final String crownStyle;
    public final int crownColor, crownGem;
    /** Best hotbar weapon hangs on your back while you hold something else. */
    public final boolean back;

    private FxConfig(JsonObject o) {
        JsonObject j = obj(o, "jump"), s = obj(o, "steps"), i = obj(o, "inspect"), w = obj(o, "wings"), c = obj(o, "crown");
        jump = bool(j, "on", false);
        jumpColor = rgb(j, "color", 0xB07CF0);
        jumpRainbow = bool(j, "rainbow", false);
        jumpSize = num(j, "size", 0.5f, 2f, 1f);
        jumpDouble = bool(j, "double", false);

        steps = bool(s, "on", false);
        stepsColor = rgb(s, "color", 0x4FE3E0);
        stepsRainbow = bool(s, "rainbow", false);
        stepsFade = num(s, "fade", 0.5f, 3f, 1.2f);

        inspect = bool(i, "on", false);
        inspectStyle = ownTrack(i) != null ? ownTrack(i) : pick(i, "style", INSPECT_STYLES);
        inspectKey = key(i, "key");
        inspectSpeed = num(i, "speed", 0.5f, 2f, 1f);

        wings = bool(w, "on", false);
        wingStyle = pick(w, "style", WING_STYLES);
        wingColorA = rgb(w, "a", 0xF2F2F2);
        wingColorB = rgb(w, "b", 0x7CC6F5);
        wingSize = num(w, "size", 0.6f, 1.4f, 1f);

        crown = bool(c, "on", false);
        crownStyle = pick(c, "style", CROWN_STYLES);
        crownColor = rgb(c, "color", 0xF2C33D);
        crownGem = rgb(c, "gem", 0xD23A3A);

        back = bool(obj(o, "back"), "on", false);
    }

    /** Defaults for everything (all effects off). */
    public static final FxConfig NONE = new FxConfig(new JsonObject());

    public static FxConfig parse(String json) {
        return from(JsonParser.parseString(json).getAsJsonObject());
    }

    public static FxConfig from(JsonObject o) {
        return new FxConfig(o);
    }

    /** True if any of these effects is switched on (the launcher only installs the mod then). */
    public boolean any() {
        return jump || steps || inspect || wings || crown || back;
    }

    // ------------------------------------------------------------ helpers (also used by the tests)
    static JsonObject obj(JsonObject o, String k) {
        return o.has(k) && o.get(k).isJsonObject() ? o.getAsJsonObject(k) : new JsonObject();
    }

    static boolean bool(JsonObject o, String k, boolean d) {
        try {
            return o.get(k).getAsBoolean();
        } catch (RuntimeException e) {
            return d;
        }
    }

    static float num(JsonObject o, String k, float lo, float hi, float d) {
        try {
            float f = o.get(k).getAsFloat();
            return Float.isFinite(f) ? Math.max(lo, Math.min(hi, f)) : d;
        } catch (RuntimeException e) {
            return d;
        }
    }

    static int rgb(JsonObject o, String k, int d) {
        try {
            String s = o.get(k).getAsString();
            if (!s.matches("[0-9a-fA-F]{6}")) return d;
            return Integer.parseInt(s, 16);
        } catch (RuntimeException e) {
            return d;
        }
    }

    /** Own inspect track from the launcher ("keys:…", already checked there). */
    static String ownTrack(JsonObject o) {
        try {
            String s = o.get("style").getAsString();
            return s.startsWith(AnimKeys.PREFIX) && s.length() < 600 ? s : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    static String pick(JsonObject o, String k, String[] allowed) {
        try {
            String s = o.get(k).getAsString();
            for (String a : allowed) if (a.equals(s)) return a;
        } catch (RuntimeException ignored) {
        }
        return allowed[0];
    }

    /** One letter A–Z; GLFW key codes for letters are their upper-case ASCII codes. Default G. */
    static int key(JsonObject o, String k) {
        try {
            String s = o.get(k).getAsString().trim().toUpperCase(java.util.Locale.ROOT);
            if (s.length() == 1 && s.charAt(0) >= 'A' && s.charAt(0) <= 'Z') return s.charAt(0);
        } catch (RuntimeException ignored) {
        }
        return 'G';
    }
}
