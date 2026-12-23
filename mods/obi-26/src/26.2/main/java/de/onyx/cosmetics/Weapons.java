package de.onyx.cosmetics;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/**
 * The DESIGN box in the OBI main menu: every 3D design of the Studio, sorted by tool type (knives and
 * swords, pickaxe, axe, …). The launcher copies the designs into the OBI-Designs pack and lists them in
 * library/designs.json together with the ready item definitions; picking one here writes those
 * definitions for every tier of that tool and reloads the resources, so it shows at once. The launcher
 * reads choice.json ("design.<type>") at the next start and keeps the pick.
 */
final class Weapons {
    private Weapons() {}

    record W(String id, String name, String kind, String slot, JsonObject defs) {}

    static final String[] SLOTS = {"blade", "pickaxe", "axe", "shovel", "mace", "spear", "bow"};
    private static final String[] TIERS = {"wooden", "stone", "copper", "iron", "golden", "diamond", "netherite"};

    static String slotName(String slot) {
        return switch (slot) {
            case "blade" -> Ui.tr("Messer & Schwerter", "Knives & swords");
            case "pickaxe" -> Ui.tr("Spitzhacke", "Pickaxe");
            case "axe" -> Ui.tr("Axt", "Axe");
            case "shovel" -> Ui.tr("Schaufel", "Shovel");
            case "mace" -> Ui.tr("Streitkolben", "Mace");
            case "spear" -> Ui.tr("Speer", "Spear");
            case "bow" -> Ui.tr("Bogen", "Bow");
            default -> slot;
        };
    }

    private static Path lib() {
        return FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics").resolve("library").resolve("designs.json");
    }

    private static JsonObject read() {
        try {
            return JsonParser.parseString(Files.readString(lib())).getAsJsonObject();
        } catch (Exception e) {
            return null;
        }
    }

    static List<W> list() {
        List<W> out = new ArrayList<>();
        JsonObject o = read();
        if (o == null || !o.has("items")) return out;
        try {
            for (JsonElement e : o.getAsJsonArray("items")) {
                JsonObject d = e.getAsJsonObject();
                String id = d.get("id").getAsString();
                String slot = d.has("slot") ? d.get("slot").getAsString() : "blade";
                if (!id.matches("[a-z0-9-]{1,40}") || !List.of(SLOTS).contains(slot)) continue;
                JsonObject defs = d.has("defs") && d.get("defs").isJsonObject() ? d.getAsJsonObject("defs") : new JsonObject();
                out.add(new W(id, d.get("name").getAsString(), d.has("kind") ? d.get("kind").getAsString() : "tool", slot, defs));
            }
        } catch (RuntimeException ignored) {
        }
        return out;
    }

    static List<W> list(String slot) {
        List<W> out = new ArrayList<>();
        for (W w : list()) if (w.slot().equals(slot)) out.add(w);
        return out;
    }

    /** Design id on this tool type right now, or null for the Minecraft look. */
    static String current(String slot) {
        JsonObject o = read();
        try {
            if (o == null || !o.has("current") || !o.get("current").isJsonObject()) return null;
            JsonObject c = o.getAsJsonObject("current");
            return c.has(slot) && !c.get(slot).isJsonNull() ? c.get(slot).getAsString() : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    static int count(String slot) {
        cache();
        return count.getOrDefault(slot, 0);
    }

    /** current() without reading the file every frame. */
    static String currentCached(String slot) {
        cache();
        return cur.get(slot);
    }

    private static final java.util.Map<String, Integer> count = new java.util.HashMap<>();
    private static final java.util.Map<String, String> cur = new java.util.HashMap<>();
    private static boolean cached;

    private static void cache() {
        if (cached) return;
        cached = true;
        count.clear();
        cur.clear();
        for (W w : list()) count.merge(w.slot(), 1, Integer::sum);
        for (String s : SLOTS) cur.put(s, current(s));
    }

    private static List<String> items(String slot) {
        List<String> out = new ArrayList<>();
        if (slot.equals("mace") || slot.equals("bow")) out.add(slot);
        else for (String t : TIERS) out.add(t + "_" + (slot.equals("blade") ? "sword" : slot));
        return out;
    }

    private static boolean dirty;

    /** Chosen in the menu's list: saved at once, the resources load when the list closes (the preview needs no loading). */
    static void choose(String slot, W w) {
        if (save(slot, w)) dirty = true;
    }

    /** Something is chosen that the game loads only when the list closes. */
    static boolean pending() {
        return dirty;
    }

    /** Loads chosen designs; true if there was something to load. */
    static boolean flush() {
        if (!dirty) return false;
        dirty = false;
        return true;
    }

    /** Once per tick: chosen designs are loaded as soon as the list is closed. */
    static void tick() {
        var sc = Minecraft.getInstance().gui.screen();
        if (!(sc instanceof net.minecraft.client.gui.screens.TitleScreen) && !(sc instanceof net.minecraft.client.gui.screens.PauseScreen) && !(sc instanceof ObiMenu)) Kit.picking = false;
        if (dirty && !Kit.picking && flush()) Minecraft.getInstance().reloadResourcePacks();
    }

    static void pick(String slot, W w) {
        if (!save(slot, w)) return;
        dirty = false;
        Minecraft.getInstance().reloadResourcePacks();
    }

    private static final java.util.Map<String, Boolean> shown = new java.util.HashMap<>();

    /** The tool with a design on it, for the turning preview (any design, also one that is not chosen). */
    static net.minecraft.world.item.ItemStack preview(String slot, W w) {
        // outside a world items have no properties yet: the picture only needs to know which model to draw
        var item = Kit.tool(slot);
        var holder = item.builtInRegistryHolder();
        var st = holder.areComponentsBound() ? new net.minecraft.world.item.ItemStack(item)
            : new net.minecraft.world.item.ItemStack(net.minecraft.core.Holder.direct(item, net.minecraft.core.component.DataComponentMap.builder()
                .set(net.minecraft.core.component.DataComponents.ITEM_MODEL, net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item)).build()));
        if (w == null) return st;
        var rm = Minecraft.getInstance().getResourceManager();
        if (shown.computeIfAbsent(w.id(), id -> rm.getResource(net.minecraft.resources.Identifier.fromNamespaceAndPath("onyx", "items/d_" + id + ".json")).isPresent()))
            st.set(net.minecraft.core.component.DataComponents.ITEM_MODEL, net.minecraft.resources.Identifier.fromNamespaceAndPath("onyx", "d_" + w.id()));
        return st;
    }

    static void forget() {
        shown.clear();
        cached = false;
    }

    private static boolean save(String slot, W w) {
        Path dir = FabricLoader.getInstance().getGameDir().resolve("resourcepacks").resolve("OBI-Designs").resolve("assets").resolve("minecraft").resolve("items");
        try {
            Files.createDirectories(dir);
            for (String item : items(slot)) {
                Path f = dir.resolve(item + ".json");
                // only the item definitions the launcher made for this design (old swords: no copper)
                if (w == null || !w.defs().has(item) || !item.matches("[a-z_]{3,40}")) Files.deleteIfExists(f);
                else Files.writeString(f, w.defs().get(item).toString());
            }
            JsonObject o = read();
            if (o == null) o = new JsonObject();
            JsonObject cur = o.has("current") && o.get("current").isJsonObject() ? o.getAsJsonObject("current") : new JsonObject();
            if (w == null) cur.remove(slot);
            else cur.addProperty(slot, w.id());
            o.add("current", cur);
            Files.writeString(lib(), o.toString());
            ObiHome.choice("design." + slot, w == null ? "none" : w.id());
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI: could not switch design: {}", e.toString());
            return false;
        }
        return true;
    }
}
