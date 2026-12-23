package de.onyx.cosmetics;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.locale.Language;

/**
 * Items the player cannot drop by accident: the drop key and throwing them out of a window do nothing for them, and
 * nothing is sent to the server. Moving, wearing and storing them work as always. Off until switched on, kept in
 * config/obi-cosmetics/itemguard.json. Items are compared by their id as text, so ids of other versions stay in the list.
 */
public final class ItemGuard {
    private ItemGuard() {}

    /** One line of the item list. item is null for a protected id this version does not know. */
    record Entry(String id, String name, Item item) {}

    private static boolean on;
    private static LinkedHashSet<String> items = ItemGuardRules.normal().items();
    /** Answers of guarded() per item, emptied with every change of the list. */
    private static final Map<Item, Boolean> known = new IdentityHashMap<>();
    /** All items in the language of the game, and the last search in them. */
    private static List<Entry> all = List.of(), found;
    private static Language language;
    private static String lastQuery;
    private static boolean lastOnly;

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics").resolve("itemguard.json");
    }

    static void load() {
        try {
            if (!Files.isRegularFile(file())) return;
            String json = new String(Files.readAllBytes(file()), StandardCharsets.UTF_8);
            if (ItemGuardRules.broken(json)) {
                Path kept = file().resolveSibling("itemguard.json.broken");
                Files.copy(file(), kept, StandardCopyOption.REPLACE_EXISTING);
                OnyxCosmetics.LOG.warn("OBI: itemguard.json is damaged, starting with the normal list; the old file is kept as {}", kept);
            }
            use(ItemGuardRules.parse(json));
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI: protected items could not be read: {}", e.toString());
        }
    }

    static void save() {
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), ItemGuardRules.write(on, items));
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI: protected items could not be saved: {}", e.toString());
        }
    }

    /** Back to normal: off, only the elytra chosen. */
    static void reset() {
        use(ItemGuardRules.normal());
        save();
    }

    private static void use(ItemGuardRules.State s) {
        on = s.on();
        items = s.items();
        changed();
    }

    private static void changed() {
        known.clear();
        found = null;
    }

    static boolean isOn() {
        return on;
    }

    static void setOn(boolean v) {
        if (on == v) return;
        on = v;
        save();
    }

    /** The chosen ids in the order they were added, also while switched off. */
    static List<String> items() {
        return List.copyOf(items);
    }

    static boolean has(String id) {
        return items.contains(ItemGuardRules.id(id));
    }

    /** How many of these items are protected right now. */
    enum Share { OFF, PART, ON }

    static Share state(Collection<String> ids) {
        int n = 0;
        if (on) for (String id : ids) if (items.contains(id)) n++;
        return n == 0 ? Share.OFF : n < ids.size() ? Share.PART : Share.ON;
    }

    /** All of them at once; protecting some switches the guard on. */
    static void set(Collection<String> ids, boolean guard) {
        if (guard) {
            items.addAll(ids);
            on = true;
        } else items.removeAll(ids);
        changed();
        save();
    }

    /** False if it was already in the list. */
    static boolean add(String id) {
        String k = ItemGuardRules.id(id);
        if (k == null || !items.add(k)) return false;
        changed();
        save();
        return true;
    }

    static boolean remove(String id) {
        if (!items.remove(ItemGuardRules.id(id))) return false;
        changed();
        save();
        return true;
    }

    /** Items by name in the game's language or by id; an empty search finds all. onlyGuarded: just the chosen ones, also unknown ids. */
    static List<Entry> search(String query, boolean onlyGuarded) {
        if (language != Language.getInstance() || all.isEmpty()) {
            language = Language.getInstance();
            List<Entry> list = new ArrayList<>();
            for (Item i : BuiltInRegistries.ITEM) if (i != Items.AIR) list.add(new Entry(BuiltInRegistries.ITEM.getKey(i).toString(), language.getOrDefault(i.getDescriptionId()), i));
            all = List.copyOf(list);
            found = null;
        }
        String q = query == null ? "" : query;
        if (found != null && onlyGuarded == lastOnly && q.equals(lastQuery)) return found;
        List<Entry> hits = new ArrayList<>();
        for (Entry e : all) if ((!onlyGuarded || items.contains(e.id())) && ItemGuardRules.matches(q, e.name(), e.id())) hits.add(e);
        if (onlyGuarded) {
            LinkedHashSet<String> unknown = new LinkedHashSet<>(items);
            for (Entry e : all) unknown.remove(e.id());
            for (String id : unknown) if (ItemGuardRules.matches(q, id, id)) hits.add(new Entry(id, id, null));
        }
        lastQuery = q;
        lastOnly = onlyGuarded;
        return found = List.copyOf(hits);
    }

    /** Switched on and this item chosen. */
    public static boolean guarded(ItemStack stack) {
        return on && !stack.isEmpty() && known.computeIfAbsent(stack.getItem(), i -> items.contains(BuiltInRegistries.ITEM.getKey(i).toString()));
    }

    /** Whether a slot should carry the protection mark. Cheap enough for every frame. */
    public static boolean marks(Slot slot) {
        return on && slot != null && guarded(slot.getItem());
    }

    /** The drop key in the world. */
    public static boolean blocksDrop(Player player) {
        return on && blocks(player.getMainHandItem());
    }

    /** A click in any window, before anything happens on either side. */
    public static boolean blocksClick(Player player, int syncId, int slot, int button, ContainerInput type) {
        if (!on) return false;
        AbstractContainerMenu h = player.containerMenu;
        if (h.containerId != syncId) return false;
        Slot at = slot >= 0 && slot < h.slots.size() ? h.slots.get(slot) : null;
        return type == ContainerInput.SWAP ? at != null && swapDrops(player, at, button) && blocks(at.getItem()) : blocksClick(at, slot, type, h.getCarried(), false);
    }

    /** A number key over the helmet with a stack of pumpkins in the hotbar: the helmet has to go somewhere (ScreenHandler, SWAP). */
    private static boolean swapDrops(Player player, Slot at, int button) {
        var inv = player.getInventory();
        if (button < 0 || button >= inv.getContainerSize() || player.hasInfiniteMaterials()) return false;
        ItemStack in = inv.getItem(button), out = at.getItem();
        return !in.isEmpty() && !out.isEmpty() && at.mayPickup(player) && at.mayPlace(in)
            && ItemGuardRules.swapDrops(in.getCount(), at.getMaxStackSize(in), inv.getFreeSlot() >= 0 || inv.getSlotWithRemainingSpace(out) >= 0);
    }

    /** A click in the creative inventory, which has its own way of dropping. */
    public static boolean blocksCreative(Slot slot, int id, ContainerInput type, ItemStack cursor) {
        return on && blocksClick(slot, slot == null ? id : 0, type, cursor, true);
    }

    private static boolean blocksClick(Slot slot, int id, ContainerInput type, ItemStack cursor, boolean creative) {
        return switch (ItemGuardRules.source(type == ContainerInput.THROW, type == ContainerInput.PICKUP || type == ContainerInput.QUICK_MOVE, id, creative)) {
            case SLOT -> slot != null && blocks(slot.getItem());
            case CURSOR -> blocks(cursor);
            case NONE -> false;
        };
    }

    private static boolean blocks(ItemStack stack) {
        if (!guarded(stack)) return false;
        ItemGuardHint.show(stack);
        return true;
    }
}
