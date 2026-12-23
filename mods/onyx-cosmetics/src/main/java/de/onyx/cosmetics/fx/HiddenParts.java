package de.onyx.cosmetics.fx;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** The switches for hidden armour: what they do to a slider and how they are kept (no Minecraft classes). */
public final class HiddenParts {
    private HiddenParts() {}

    /** 0..1: how visible a piece is with its switch and its slider. */
    public static float shown(boolean hide, float slider) {
        return hide ? 0f : slider;
    }

    /** So faint that it is not drawn at all. */
    public static boolean gone(float shown) {
        return shown < 0.02f;
    }

    /** Reads "hide"; whatever is missing (files from before) or is no switch counts as visible. */
    public static void read(JsonObject o, boolean[] into) {
        JsonArray a = o.has("hide") && o.get("hide").isJsonArray() ? o.getAsJsonArray("hide") : new JsonArray();
        for (int i = 0; i < into.length; i++) {
            JsonElement e = i < a.size() ? a.get(i) : null;
            into[i] = e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean() && e.getAsBoolean();
        }
    }

    public static JsonArray write(boolean[] hide) {
        JsonArray a = new JsonArray();
        for (boolean h : hide) a.add(h);
        return a;
    }
}
