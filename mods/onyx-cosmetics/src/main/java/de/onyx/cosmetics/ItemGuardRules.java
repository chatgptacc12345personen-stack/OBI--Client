package de.onyx.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Locale;

/** The part of the item guard that needs no Minecraft classes: which click drops something, the file, the search. */
final class ItemGuardRules {
    private ItemGuardRules() {}

    /** Protected until the player chooses otherwise. */
    static final String FIRST = "minecraft:elytra";
    /** Slot number of a click beside the window. */
    static final int OUTSIDE = -999;
    /** At most one hint in this time. */
    static final long HINT_EVERY_MS = 2000;

    /** Which stack a click would drop. */
    enum Source { NONE, SLOT, CURSOR }

    /**
     * @param thrown  the drop key over a slot
     * @param click   a plain or shift click (not: spreading by dragging, which also reports slot -999)
     * @param creative the creative inventory turns a click beside the window into a throw itself
     */
    static Source source(boolean thrown, boolean click, int slot, boolean creative) {
        if (slot == OUTSIDE) return click || creative && thrown ? Source.CURSOR : Source.NONE;
        return thrown && slot >= 0 ? Source.SLOT : Source.NONE;
    }

    /** A number key over a slot that takes fewer than the hotbar holds: what was in it goes to the inventory, or is dropped when that is full. */
    static boolean swapDrops(int inHotbar, int slotTakes, boolean room) {
        return inHotbar > slotTakes && !room;
    }

    static boolean hintDue(long now, long last) {
        return now - last >= HINT_EVERY_MS;
    }

    /** "Elytra " -> "minecraft:elytra"; null if nothing is left. */
    static String id(String raw) {
        String s = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        return s.isEmpty() ? null : s.indexOf(':') < 0 ? "minecraft:" + s : s;
    }

    record State(boolean on, LinkedHashSet<String> items) {}

    static State normal() {
        LinkedHashSet<String> items = new LinkedHashSet<>();
        items.add(FIRST);
        return new State(false, items);
    }

    /** Whatever is missing or wrong stays at its normal value; ids this version does not know are kept. */
    static State parse(String json) {
        State n = normal();
        JsonElement root;
        try {
            root = JsonParser.parseString(json);
        } catch (RuntimeException e) {
            return n;
        }
        if (!root.isJsonObject()) return n;
        JsonElement on = root.getAsJsonObject().get("on"), list = root.getAsJsonObject().get("items");
        boolean active = on != null && on.isJsonPrimitive() && on.getAsJsonPrimitive().isBoolean() && on.getAsBoolean();
        if (list == null || !list.isJsonArray()) return new State(active, n.items());
        LinkedHashSet<String> items = new LinkedHashSet<>();
        for (JsonElement e : list.getAsJsonArray()) {
            String id = e.isJsonPrimitive() && e.getAsJsonPrimitive().isString() ? id(e.getAsString()) : null;
            if (id != null) items.add(id);
        }
        return new State(active, items);
    }

    /** Not a list of ours at all: parse() then gives the normal state, and the file should be kept before it is written anew. */
    static boolean broken(String json) {
        try {
            JsonElement root = JsonParser.parseString(json);
            return !root.isJsonObject() || root.getAsJsonObject().has("items") && !root.getAsJsonObject().get("items").isJsonArray();
        } catch (RuntimeException e) {
            return true;
        }
    }

    static String write(boolean on, Collection<String> items) {
        JsonObject o = new JsonObject();
        JsonArray a = new JsonArray();
        for (String id : items) a.add(id);
        o.addProperty("on", on);
        o.add("items", a);
        return o.toString();
    }

    /** Every word of the search must be in the name or in the id; "diamond_sword" and "diamond sword" find the same. */
    static boolean matches(String query, String name, String id) {
        String in = plain(name) + " " + plain(id);
        for (String word : plain(query).split(" ")) if (!in.contains(word)) return false;
        return true;
    }

    static String plain(String s) {
        return s.trim().toLowerCase(Locale.ROOT).replace('_', ' ');
    }
}
