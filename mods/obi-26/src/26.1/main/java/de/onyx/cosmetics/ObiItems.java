package de.onyx.cosmetics;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** What is set up on the page Items: the item that is open, its style and colours, and which real items belong to it. */
final class ObiItems {
    private ObiItems() {}

    /** The item that is open; kept while the game runs. */
    static ItemDesigns.Slot open;
    static String style = "classic";
    static final ColourSliders[] COLOURS = {new ColourSliders(), new ColourSliders()};
    static boolean move;
    /** A colour is being dragged: only the picture shows it, letting go writes it. */
    static boolean dragging;

    static void open(ItemDesigns.Slot s) {
        ItemDesigns.Design d = ItemDesigns.of(s.id());
        ItemDesigns.Palette p = ItemDesigns.PALETTES.get(0);
        style = d == null ? ItemDesigns.styles(s).stream().anyMatch(x -> x.id().equals(style)) ? style : "classic" : d.own() != null ? "classic" : d.style();
        boolean colours = d != null && d.own() == null;
        colours(colours ? d.c1() : p.c1(), colours ? d.c2() : p.c2());
        move = !colours || d.move();
        dragging = false;
        sure = 0;
        open = s;
    }

    static void colours(int a, int b) {
        COLOURS[0].of(a);
        COLOURS[1].of(b);
    }

    static ItemDesigns.Design draft() {
        ItemDesigns.Style s = ItemDesigns.style(style);
        return new ItemDesigns.Design(style, COLOURS[0].rgb(), COLOURS[1].rgb(), move && s != null && s.move());
    }

    /** What the item looks like now; null = Minecraft. */
    static ItemDesigns.Design used() {
        return ItemDesigns.of(open.id());
    }

    /** Can this style move on this item? */
    static boolean moves() {
        ItemDesigns.Design d = used();
        ItemDesigns.Style s = d == null ? null : ItemDesigns.style(d.style());
        return s != null && s.move() && open.tex().stream().anyMatch(ItemPaint.Tex::atlas);
    }

    // ------------------------------------------------------------------ changing it

    private static long sure, asked;
    private static Runnable waiting;
    /** What was asked about: the item and the choice. */
    private static ItemDesigns.Slot askedItem;
    private static String askedFor;

    /** A picture painted by hand would be lost: the next click decides. */
    static boolean asking() {
        return Kit.ms() < sure && open == askedItem;
    }

    /** Does it, or asks first if the player painted this item himself; the yes counts only for the same choice. */
    static void change(String choice, Runnable what) {
        ItemDesigns.Design d = used();
        if (d != null && d.own() != null) {
            long t = Kit.ms();
            if (!asking() || !choice.equals(askedFor)) {
                asked = t;
                sure = t + 4000;
                waiting = what;
                askedItem = open;
                askedFor = choice;
                ObiShop.say(Ui.tr("Selbst gemalt: Noch ein Klick löscht dein Bild", "Painted by you: one more click deletes your picture"));
                return;
            }
            if (t - asked < 350) return; // a double click is no answer
        }
        sure = 0;
        what.run();
    }

    /** The button under it: back to Minecraft, or yes to what was asked. */
    static void reset() {
        if (asking()) change(askedFor, waiting);
        else change("minecraft", () -> ItemDesigns.choose(open, null));
    }

    static void use() {
        ItemDesigns.choose(open, draft());
    }

    // ------------------------------------------------------------------ the real items

    /** The first one stands for all; *_x takes every item that ends like this. */
    private static final Map<String, String> ITEMS = new HashMap<>();
    private static final Map<String, List<String>> IDS = new HashMap<>();
    private static final Map<String, ItemStack> STACKS = new HashMap<>();

    static {
        for (String s : ("crystal=end_crystal totem=totem_of_undying anchor=respawn_anchor obsidian=obsidian crying=crying_obsidian glowstone=glowstone gapple=golden_apple,enchanted_golden_apple "
            + "pearl=ender_pearl xp=experience_bottle cobweb=cobweb tnt=tnt shield=shield elytra=elytra rocket=firework_rocket bow=bow arrow=arrow,tipped_arrow,spectral_arrow wind=wind_charge rod=fishing_rod "
            + "netherite=netherite_chestplate,netherite_helmet,netherite_leggings,netherite_boots diamond=diamond_chestplate,diamond_helmet,diamond_leggings,diamond_boots "
            + "sword=netherite_sword,*_sword axe=netherite_axe,*_axe pickaxe=netherite_pickaxe,*_pickaxe shovel=netherite_shovel,*_shovel spear=netherite_spear,*_spear mace=mace trident=trident crossbow=crossbow "
            + "enderchest=ender_chest anvil=anvil,chipped_anvil,damaged_anvil steak=cooked_beef carrot=golden_carrot chorus=chorus_fruit").split(" ")) ITEMS.put(s.substring(0, s.indexOf('=')), s.substring(s.indexOf('=') + 1));
    }

    /** The items this design is for; empty for fire, hearts and the like. */
    static List<String> ids(ItemDesigns.Slot s) {
        return IDS.computeIfAbsent(s.id(), k -> {
            LinkedHashSet<String> out = new LinkedHashSet<>();
            for (String n : ITEMS.getOrDefault(k, "").split(",")) {
                if (n.startsWith("*")) {
                    for (Identifier i : BuiltInRegistries.ITEM.keySet()) if (i.getPath().endsWith(n.substring(1))) out.add(i.toString());
                } else if (!n.isEmpty() && BuiltInRegistries.ITEM.containsKey(Identifier.withDefaultNamespace(n))) out.add("minecraft:" + n);
            }
            return new ArrayList<>(out);
        });
    }

    /** The item that stands for it, or an empty stack. */
    static ItemStack stack(ItemDesigns.Slot s) {
        return STACKS.computeIfAbsent(s.id(), k -> {
            List<String> ids = ids(s);
            Item i = ids.isEmpty() ? null : BuiltInRegistries.ITEM.getValue(Identifier.parse(ids.get(0)));
            return i == null ? ItemStack.EMPTY : stack(i);
        });
    }

    /** An item to look at. Outside a world items have no properties yet: the picture only needs to know which model to draw. */
    static ItemStack stack(Item item) {
        return stack(item, 1);
    }

    static ItemStack stack(Item item, int count) {
        if (item.builtInRegistryHolder().areComponentsBound()) return new ItemStack(item, count);
        return new ItemStack(net.minecraft.core.Holder.direct(item, net.minecraft.core.component.DataComponentMap.builder()
            .set(net.minecraft.core.component.DataComponents.ITEM_MODEL, BuiltInRegistries.ITEM.getKey(item)).build()), count);
    }
}
