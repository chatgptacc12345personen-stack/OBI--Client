package de.onyx.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.onyx.cosmetics.wear.Wear;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Every OBI feature of the menu: its name, whether the launcher set it up, and the switch in-game. Switches only turn
 * off what is set up (config/obi-cosmetics/ingame.json), so switching back on brings your exact look back.
 */
final class Features {
    private Features() {}

    /** One feature: where it lives in visuals.json, its names and the filter it belongs to. */
    record Feature(String id, String de, String en, String group) {
        String name() {
            return Ui.tr(de, en);
        }
    }

    static final String GUARD = "itemguard";

    static final List<Feature> ALL = List.of(
        new Feature(SelfView.ID, "Rüstung & Hand", "Armour & hand", "player"),
        new Feature(ItemScale.ID, "Item-Größe", "Item size", "look"),
        new Feature(Zoom.ID, "Zoom", "Zoom", "look"),
        new Feature(GUARD, "Item-Schutz", "Item guard", "player"),
        new Feature("sky", "Himmel", "Sky", "look"),
        new Feature("crosshair", "Fadenkreuz", "Crosshair", "hud"),
        new Feature("outline", "Blockumrandung", "Block outline", "look"),
        new Feature("swing", "Schlag-Animation", "Swing animation", "look"),
        new Feature("inspect", "Inspizieren", "Inspect", "look"),
        new Feature("back", "Waffe am Rücken", "Weapon on back", "player"),
        new Feature("wings", "Flügel", "Wings", "player"),
        new Feature("cape", "Umhang", "Cape", "player"),
        new Feature("crown", "Krone", "Crown", "player"),
        new Feature("skin", "3D-Skin", "3D skin", "player"),
        new Feature(ObiPeers.ID, "OBI-Spieler", "OBI players", "player"),
        new Feature("jump", "Sprungkreise", "Jump circles", "fx"),
        new Feature("steps", "Schrittspuren", "Step trail", "fx"),
        new Feature("menu", "OBI-Hauptmenü", "OBI main menu", "hud"));

    /** Features that came with the newest version; the filter "Neu" only shows while there are some. */
    static final Set<String> NEW = Set.of();

    static Feature of(String id) {
        for (Feature f : ALL) if (f.id().equals(id)) return f;
        return null;
    }

    static boolean in(Feature f, String group) {
        return group.equals("all") || group.equals("new") && NEW.contains(f.id()) || group.equals(f.group());
    }

    // ------------------------------------------------------------------ switches

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics").resolve("ingame.json");
    }

    private static Set<String> off;

    /** Which launcher file the switches were made for: a new design from the launcher starts fresh. */
    private static String base() {
        return Visuals.raw == null ? "" : Integer.toHexString(Visuals.raw.toString().hashCode());
    }

    /** Ids switched off in-game (forgotten as soon as the launcher hands over different visuals). */
    static Set<String> off() {
        if (off == null) {
            off = new LinkedHashSet<>();
            try {
                JsonObject o = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
                boolean same = o.has("base") && o.get("base").getAsString().equals(base());
                for (JsonElement e : o.getAsJsonArray("off")) {
                    String id = e.getAsString();
                    if (same || own(id)) off.add(id);
                }
            } catch (Exception ignored) {
            }
        }
        return off;
    }

    /** Features that do not come from the launcher's visuals: their switch survives a new design. */
    private static boolean own(String id) {
        return id.equals("sky") || id.equals(ObiPeers.ID) || id.equals(SelfView.ID);
    }

    /** Game tests: reads the file again, as after a restart. */
    static void forget() {
        off = null;
    }

    private static JsonObject obj(JsonObject o, String k) {
        if (!o.has(k) || !o.get(k).isJsonObject()) o.add(k, new JsonObject());
        return o.getAsJsonObject(k);
    }

    /** Lays the "off" of this feature over a copy of the launcher file. */
    static void switchOff(JsonObject o, String id) {
        switch (id) {
            case "crosshair" -> obj(o, "crosshair").addProperty("style", "vanilla");
            case "swing" -> obj(o, "swing").addProperty("style", "vanilla");
            case "outline", "cape", "skin", "jump", "steps", "inspect", "wings", "crown", "back", "menu" -> obj(o, id).addProperty("on", false);
            default -> { }
        }
    }

    /** True if there is something to switch (otherwise its page says where to set it up). */
    static boolean setUp(String id) {
        if (id.equals(Zoom.ID)) return !Zoom.resting();
        if (id.equals(ItemScale.ID) || id.equals(GUARD)) return true;
        if (own(id)) return true;
        JsonObject r = Visuals.raw;
        if (r == null) return false;
        try {
            return switch (id) {
                case "crosshair", "swing" -> r.has(id) && !r.getAsJsonObject(id).get("style").getAsString().equals("vanilla");
                case "menu" -> !r.has("menu") || !r.getAsJsonObject("menu").has("on") || r.getAsJsonObject("menu").get("on").getAsBoolean();
                default -> r.has(id) && r.getAsJsonObject(id).get("on").getAsBoolean();
            };
        } catch (RuntimeException e) {
            return false;
        }
    }

    static boolean isOn(String id) {
        return switch (id) {
            case ItemScale.ID -> ItemScale.on;
            case Zoom.ID -> Zoom.on && !Zoom.resting();
            case GUARD -> ItemGuard.isOn();
            case "sky" -> SkyStore.available() && !off().contains(id);
            default -> setUp(id) && !off().contains(id);
        };
    }

    /** The features that keep their switch in their own file. True if this is one. */
    private static boolean setOwn(String id, boolean on) {
        switch (id) {
            case ItemScale.ID -> {
                ItemScale.on = on;
                // the first time, or with every place switched off, nothing would happen
                if (on && !ItemScale.hand.on && !ItemScale.ground.on && !ItemScale.inventory.on) ItemScale.hand.on = ItemScale.ground.on = ItemScale.inventory.on = true;
                ItemScale.save();
            }
            case Zoom.ID -> {
                Zoom.on = on;
                Zoom.save();
            }
            case GUARD -> ItemGuard.setOn(on);
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Switches a feature in-game and applies it at once; remembered for the next start. */
    static void set(String id, boolean on) {
        if (setOwn(id, on)) return;
        if (on) off().remove(id);
        else off().add(id);
        try {
            JsonObject o = new JsonObject();
            JsonArray a = new JsonArray();
            for (String s : off()) a.add(s);
            o.add("off", a);
            o.addProperty("base", base());
            Files.createDirectories(file().getParent());
            Files.writeString(file(), o.toString());
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI: could not save in-game switch: {}", e.toString());
        }
        if (id.equals("sky")) SkyStore.apply();
        else if (Visuals.raw != null) Visuals.current = Visuals.withSwitches();
    }

    // ------------------------------------------------------------------ texts

    /** What it does, in a sentence or two. */
    static String about(String id) {
        return switch (id) {
            case "sky" -> Ui.tr("Dein eigener Himmel mit Farben, Sternen, Nordlichtern und Planeten.", "Your own sky with colours, stars, northern lights and planets.");
            case "crosshair" -> Ui.tr("Dein Fadenkreuz: Form, Farbe, Größe, glatt oder in Pixeln.", "Your crosshair: shape, colour, size, smooth or pixel.");
            case "outline" -> Ui.tr("Die Umrandung des Blocks, auf den du schaust, in deiner Farbe und Dicke.", "The outline of the block you look at, in your colour and width.");
            case "swing" -> Ui.tr("Wie deine Hand und dein Item beim Schlagen schwingen.", "How your hand and item swing when you hit.");
            case "inspect" -> Ui.tr("Taste drücken und dein Item in der Hand ansehen, wie in Shootern.", "Press a key to look at the item in your hand, like in shooters.");
            case SelfView.ID -> Ui.tr("Blende deine Rüstung aus, rück deine Hand zurecht. Nur du siehst das.", "Hide your armour, move your hand. Only you see this.");
            case ItemScale.ID -> Ui.tr("Mach Items kleiner oder größer. Nur für dich.", "Make items smaller or bigger. Only for you.");
            case Zoom.ID -> Ui.tr("Taste halten und heranholen.", "Hold the key to look closer.");
            case GUARD -> Ui.tr("Diese Items kannst du nicht aus Versehen droppen.", "You can't drop these items by accident.");
            case "back" -> Ui.tr("Deine Waffe hängt auf dem Rücken, wenn du sie nicht hältst. Nur du siehst sie.", "Your weapon hangs on your back while you don't hold it. Only you see it.");
            case "cape" -> Ui.tr("Dein Umhang aus weichem Stoff: Er schwingt beim Laufen, Springen und Drehen mit. Nur du siehst ihn.", "Your cape as soft cloth: it sways when you run, jump and turn. Only you see it.");
            case "wings" -> Ui.tr("Flügel auf deinem Rücken, in deinen Farben. Nur du siehst sie.", "Wings on your back in your colours. Only you see them.");
            case "crown" -> Ui.tr("Eine Krone über deinem Kopf. Nur du siehst sie.", "A crown above your head. Only you see it.");
            case "skin" -> Ui.tr("Dein Skin aus dem OBI Studio, mit abstehender zweiter Schicht.", "Your skin from OBI Studio, with the outer layer standing out.");
            case ObiPeers.ID -> Ui.tr("Spieler mit OBI sehen gegenseitig ihr Outfit, und OBI steht in der Tab-Liste vor ihrem Namen. Dafür erfährt der OBI-Server, was du trägst und wer um dich herum spielt. Auf welchem Server, erfährt er nicht.",
                "Players with OBI see each other's outfit, and OBI stands before their name in the player list. For that the OBI server learns what you wear and who plays around you, not on which server.");
            case "jump" -> Ui.tr("Ein leuchtender Kreis am Boden, wenn du springst und landest.", "A glowing circle on the ground when you jump and land.");
            case "steps" -> Ui.tr("Leuchtende Spuren hinter dir, die langsam verblassen.", "Glowing tracks behind you that slowly fade.");
            default -> Ui.tr("Das OBI-Hauptmenü mit deinem Charakter, Designs, Chat und Himmel statt des Titelbilds von Minecraft.", "The OBI main menu with your character, designs, chat and sky instead of the Minecraft title screen.");
        };
    }

    /** Where in the launcher it is shaped, or null: the launcher has no place for it. */
    static String launcher(String id) {
        return switch (id) {
            case "sky" -> Ui.tr("AI Studio, Himmel", "AI Studio, Sky");
            case "crosshair" -> Ui.tr("AI Studio, Fadenkreuz", "AI Studio, Crosshair");
            case "outline" -> Ui.tr("AI Studio, Fadenkreuz, Blockrand", "AI Studio, Crosshair, Block outline");
            case "swing", "inspect" -> Ui.tr("AI Studio, Waffen, Bewegung", "AI Studio, Weapons, Motion");
            case "cape" -> Ui.tr("AI Studio, Umhang", "AI Studio, Cape");
            case "skin" -> Ui.tr("AI Studio, Skin", "AI Studio, Skin");
            default -> null;
        };
    }

    /** The place in the outfit where more of this is to be found, or null. */
    static Wear.Slot wear(String id) {
        return switch (id) {
            case "wings" -> Wear.Slot.WINGS;
            case "cape" -> Wear.Slot.CAPE;
            case "crown" -> Wear.Slot.HAT;
            default -> null;
        };
    }
}
