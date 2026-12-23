package de.onyx.cosmetics;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.onyx.cosmetics.fx.ItemSize;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/**
 * How big items are drawn in the own hand, on the ground and in the inventory. Only drawing on this PC: hitboxes,
 * pick-up range and slots stay as they are. Kept in config/obi-cosmetics/itemscale.json, off by default.
 * No Minecraft classes in here, the drawing itself is in ItemScaleDraw.
 */
public final class ItemScale {
    private ItemScale() {}

    /** Id of its card in the OBI menu. */
    static final String ID = "itemscale";

    /** One of the three sliders with its own switch. */
    public static final class Area {
        final String key;
        public boolean on;
        private float size = ItemSize.NORMAL;

        private Area(String key) {
            this.key = key;
        }

        /** 0.25 to 2, 1 = as always. */
        public float size() {
            return size;
        }

        /** Takes effect at once, values outside of the limits are cut; save() keeps it. */
        public void size(float v) {
            size = ItemSize.clamp(v);
        }

        /** Back to 100 %, the switch stays. */
        public void reset() {
            size = ItemSize.NORMAL;
            save();
        }

        /** What the drawing multiplies with, exactly 1 when switched off. */
        float factor() {
            return ItemSize.factor(ItemScale.on, on, size);
        }
    }

    /** Main switch over all three. */
    public static boolean on;
    public static final Area hand = new Area("hand"), ground = new Area("ground"), inventory = new Area("inventory");
    private static final Area[] AREAS = {hand, ground, inventory};

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics").resolve("itemscale.json");
    }

    static void load() {
        defaults();
        try {
            if (!Files.isRegularFile(file())) return;
            JsonElement e = JsonParser.parseString(Files.readString(file()));
            if (!e.isJsonObject()) return;
            JsonObject o = e.getAsJsonObject();
            on = flag(o.get("on"));
            for (Area a : AREAS) {
                JsonElement v = o.get(a.key);
                if (v == null || !v.isJsonObject()) continue;
                a.on = flag(v.getAsJsonObject().get("on"));
                JsonElement s = v.getAsJsonObject().get("size");
                if (s != null && s.isJsonPrimitive() && s.getAsJsonPrimitive().isNumber()) a.size(s.getAsFloat());
            }
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI: item sizes could not be read: {}", e.toString());
        }
    }

    private static boolean flag(JsonElement e) {
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean() && e.getAsBoolean();
    }

    static void save() {
        JsonObject o = new JsonObject();
        o.addProperty("on", on);
        for (Area a : AREAS) {
            JsonObject v = new JsonObject();
            v.addProperty("on", a.on);
            v.addProperty("size", a.size);
            o.add(a.key, v);
        }
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), o.toString());
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI: item sizes could not be saved: {}", e.toString());
        }
    }

    private static void defaults() {
        on = false;
        for (Area a : AREAS) {
            a.on = false;
            a.size = ItemSize.NORMAL;
        }
    }

    /** Everything as on the first start: all off, all 100 %. */
    static void reset() {
        defaults();
        save();
    }
}
