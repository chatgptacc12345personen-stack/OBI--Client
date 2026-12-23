package de.onyx.cosmetics;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Which sky you chose in the game and what you changed about it, in sky-ingame.json. sky.json and skies.json belong to the
 * launcher: they are only read here. A sky is known by its key: "launcher", "sky:" + id from the library, "preset:" + id;
 * "" is Minecraft's own, which is the feature "sky" switched off, so the choice is still there afterwards.
 */
final class SkyStore {
    private SkyStore() {}

    /** sky: with the player's changes; null = Minecraft's own. */
    record Look(String key, String name, SkyConfig sky) {}

    private record Preset(String id, String de, String en, String json) {}

    private static final String LAUNCHER = "launcher";
    private static final List<Preset> PRESETS = List.of(
        preset("polar", "Polarnacht", "Polar night", "04060e", "0a122d", "1b2850", "18213c", "'aurora':1,'stars':1,'moon':true,'meteors':0.5"),
        preset("galaxy", "Galaxie", "Galaxy", "07041a", "1d0f45", "3f1f6e", "1a0f33", "'auroraA':'8b5cf6','auroraB':'ec4899','stars':1,'milkyway':true,'nebula':true,'planets':true,'meteors':0.5"),
        preset("sunset", "Sonnenuntergang", "Sunset", "272c66", "80488a", "ee8448", "f4ae78", "'sun':true,'moon':true,'clouds':true,'stars':0.5"),
        preset("blood", "Blutmond", "Blood moon", "120203", "3a0709", "8a1a14", "4a0e0c", "'moon':true,'stars':0.5"),
        preset("dream", "Traum", "Dream", "97b5ee", "c4b2ec", "f4c3da", "f9dfe8", "'sun':true,'moon':true,'clouds':true,'planets':true,'stars':0.5"));

    private static Preset preset(String id, String de, String en, String zenith, String mid, String horizon, String fog, String parts) {
        String off = "";
        for (String p : new String[]{"stars", "meteors"}) if (!parts.contains("'" + p + "'")) off += ",'" + p + "':0";
        for (String p : new String[]{"sun", "moon", "clouds"}) if (!parts.contains("'" + p + "'")) off += ",'" + p + "':false";
        return new Preset(id, de, en, ("{'version':2,'zenith':'" + zenith + "','mid':'" + mid + "','horizon':'" + horizon + "','fog':'" + fog + "'," + parts + off + "}").replace('\'', '"'));
    }

    // ------------------------------------------------------------------ the parts of a sky

    /** What can be switched, in the order of the menu, and what it gets if the sky never had it. */
    static final List<String> PARTS = List.of("stars", "aurora", "planets", "moon", "sun", "clouds", "milkyway", "nebula", "meteors");
    static final List<String> COLOURS = List.of("zenith", "mid", "horizon", "auroraA", "auroraB");

    static JsonPrimitive value(SkyConfig c, String field) {
        return switch (field) {
            case "stars" -> new JsonPrimitive(c.stars());
            case "aurora" -> new JsonPrimitive(c.aurora());
            case "meteors" -> new JsonPrimitive(c.meteors());
            case "planets" -> new JsonPrimitive(c.planets());
            case "moon" -> new JsonPrimitive(c.moon());
            case "sun" -> new JsonPrimitive(c.sun());
            case "clouds" -> new JsonPrimitive(c.clouds());
            case "milkyway" -> new JsonPrimitive(c.milkyway());
            case "nebula" -> new JsonPrimitive(c.nebula());
            default -> hex(colour(c, field));
        };
    }

    static int colour(SkyConfig c, String field) {
        return switch (field) {
            case "zenith" -> c.zenith();
            case "mid" -> c.mid();
            case "horizon" -> c.horizon();
            case "auroraA" -> c.auroraA();
            default -> c.auroraB();
        };
    }

    static JsonPrimitive hex(int rgb) {
        return new JsonPrimitive(String.format("%06x", rgb & 0xFFFFFF));
    }

    static boolean has(SkyConfig c, String part) {
        JsonPrimitive v = value(c, part);
        return v.isBoolean() ? v.getAsBoolean() : v.getAsFloat() > 0f;
    }

    /** The original with the changes of the player over it; everything else in it stays. */
    static JsonObject apply(JsonObject original, JsonObject set) {
        JsonObject o = original.deepCopy();
        SkyConfig was = SkyConfig.parse(original.toString());
        for (String f : new String[]{"zenith", "mid", "horizon", "fog"}) o.add(f, f.equals("fog") ? hex(was.fog()) : value(was, f)); // an old sky may leave some out
        o.addProperty("dark", was.dark());
        for (Map.Entry<String, JsonElement> e : set.entrySet()) if (PARTS.contains(e.getKey()) || COLOURS.contains(e.getKey())) o.add(e.getKey(), e.getValue());
        // as the launcher does it: the fog follows the lowest colour, a dark zenith makes a night sky
        if (set.has("horizon")) o.add("fog", hex(SkyConfig.mix(was.fog(), SkyConfig.rgb(o, "horizon", was.horizon()), 0.6f)));
        if (set.has("zenith")) o.addProperty("dark", SkyConfig.luminance(SkyConfig.rgb(o, "zenith", was.zenith())) < 0.12f);
        return o;
    }

    // ------------------------------------------------------------------ state

    private static JsonObject launcher;
    private static List<ObiHome.Sky> library = List.of();
    private static String base = "", pick = LAUNCHER;
    /** By key: "of" the hash of the original, "set" the changed fields. */
    private static final Map<String, JsonObject> edits = new HashMap<>();
    private static final Map<String, SkyConfig> looks = new HashMap<>();

    private static Path file() {
        return OnyxCosmetics.skyFile().resolveSibling("sky-ingame.json");
    }

    private static String hash(JsonElement e) {
        return e == null ? "" : UUID.nameUUIDFromBytes(e.toString().getBytes(StandardCharsets.UTF_8)).toString();
    }

    /** At the start of the game: reads all three files. A new sky from the launcher replaces the choice made in the game. */
    static void start() {
        edits.clear();
        looks.clear();
        pick = LAUNCHER;
        base = "";
        library = ObiHome.skies().stream().filter(s -> s.sky() != null && s.sky().isJsonObject()).toList();
        launcher = null;
        Path sky = OnyxCosmetics.skyFile();
        try {
            if (Files.isRegularFile(sky)) launcher = JsonParser.parseString(Files.readString(sky)).getAsJsonObject();
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI: the sky of the launcher could not be read: {}", e.toString());
        }
        String now = hash(launcher);
        boolean known = read();
        if (!known || !base.equals(now)) {
            pick = LAUNCHER;
            base = now;
            save();
            if (known && launcher != null && ObiMenu.off().contains("sky")) ObiMenu.set("sky", true);
        }
        if (original(pick) == null) pick = LAUNCHER; // the launcher no longer has this sky
        edits.entrySet().removeIf(e -> original(e.getKey()) != null && !hash(original(e.getKey())).equals(e.getValue().get("of").getAsString()));
        apply();
    }

    /** False: no file yet, or a damaged one, which is kept under another name. */
    private static boolean read() {
        Path f = file();
        if (!Files.isRegularFile(f)) return false;
        try {
            JsonObject o = JsonParser.parseString(Files.readString(f)).getAsJsonObject();
            base = o.get("base").getAsString();
            pick = o.get("pick").getAsString();
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("edits").entrySet()) {
                JsonObject d = e.getValue().getAsJsonObject();
                d.get("of").getAsString();
                d.getAsJsonObject("set").size();
                edits.put(e.getKey(), d);
            }
            return true;
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI: sky-ingame.json is damaged, the sky of the launcher is used; the old file is kept as sky-ingame.json.broken: {}", e.toString());
            edits.clear();
            try {
                Files.copy(f, f.resolveSibling("sky-ingame.json.broken"), StandardCopyOption.REPLACE_EXISTING);
            } catch (Exception x) {
                OnyxCosmetics.LOG.warn("OBI: could not keep the damaged file: {}", x.toString());
            }
            return false;
        }
    }

    static void save() {
        JsonObject o = new JsonObject(), all = new JsonObject();
        o.addProperty("version", 1);
        o.addProperty("base", base);
        o.addProperty("pick", pick);
        edits.forEach(all::add);
        o.add("edits", all);
        try {
            Path f = file(), t = f.resolveSibling("sky-ingame.json.tmp");
            Files.createDirectories(f.getParent());
            Files.writeString(t, o.toString());
            Files.move(t, f, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI: could not save the sky: {}", e.toString());
        }
    }

    /** Shows the chosen sky, or Minecraft's own if the feature is off. */
    static void apply() {
        SkyConfig.current = ObiMenu.off().contains("sky") ? null : look(resolved());
    }

    private static JsonObject original(String key) {
        if (key.equals(LAUNCHER)) return launcher;
        for (ObiHome.Sky s : library) if (key.equals("sky:" + s.id())) return s.sky().getAsJsonObject();
        for (Preset p : PRESETS) if (key.equals("preset:" + p.id())) return JsonParser.parseString(p.json()).getAsJsonObject();
        return null;
    }

    /** The sky of the launcher under the name it has in the library; "" if the launcher has none. */
    private static String launcherKey() {
        if (launcher == null) return "";
        for (ObiHome.Sky s : library) if (s.sky().equals(launcher)) return "sky:" + s.id();
        return LAUNCHER;
    }

    private static String resolved() {
        return pick.equals(LAUNCHER) ? launcherKey() : pick;
    }

    // ------------------------------------------------------------------ what the menus use

    /** The sky as it looks now, always the same object until it changes; null for "" and for a sky that cannot be read. */
    static SkyConfig look(String key) {
        return looks.computeIfAbsent(key, k -> {
            JsonObject o = original(k), e = edits.get(k);
            try {
                return o == null ? null : SkyConfig.parse((e == null ? o : apply(o, e.getAsJsonObject("set"))).toString());
            } catch (RuntimeException x) {
                OnyxCosmetics.LOG.warn("OBI: this sky cannot be read: {}, {}", k, x.toString());
                return null;
            }
        });
    }

    /** Minecraft's own, your own ones, then the presets. */
    static List<Look> list() {
        List<Look> out = new ArrayList<>();
        out.add(new Look("", Ui.tr("Minecraft-Himmel", "Minecraft sky"), null));
        if (launcherKey().equals(LAUNCHER)) add(out, LAUNCHER, Ui.tr("Aus dem Launcher", "From the launcher"));
        for (ObiHome.Sky s : library) add(out, "sky:" + s.id(), s.name());
        for (Preset p : PRESETS) add(out, "preset:" + p.id(), Ui.tr(p.de(), p.en()));
        return out;
    }

    private static void add(List<Look> out, String key, String name) {
        SkyConfig c = look(key);
        if (c != null) out.add(new Look(key, name, c));
    }

    /** The first seven for the lobby; the chosen one is always among them. */
    static List<Look> lobby() {
        List<Look> all = list();
        if (all.size() <= 7) return all;
        List<Look> out = new ArrayList<>(all.subList(0, 7));
        String now = picked();
        if (out.stream().noneMatch(l -> l.key().equals(now))) all.stream().filter(l -> l.key().equals(now)).findFirst().ifPresent(l -> out.set(6, l));
        return out;
    }

    /** Is there a sky to switch on? */
    static boolean available() {
        return look(resolved()) != null;
    }

    /** The key of the sky that is shown, "" = Minecraft's own. */
    static String picked() {
        return ObiMenu.off().contains("sky") || !available() ? "" : resolved();
    }

    static void pick(String key) {
        if (key.isEmpty()) {
            ObiMenu.set("sky", false);
            return;
        }
        pick = key;
        save();
        ObiMenu.set("sky", true); // applies it as well
    }

    static boolean changed(String key) {
        return edits.containsKey(key);
    }

    /** Changes the shown sky at once; save() keeps it. */
    static void set(String field, JsonPrimitive v) {
        String key = picked();
        JsonObject o = original(key);
        if (o == null) return;
        JsonObject e = edits.computeIfAbsent(key, k -> {
            JsonObject n = new JsonObject();
            n.addProperty("of", hash(o));
            n.add("set", new JsonObject());
            return n;
        }), set = e.getAsJsonObject("set");
        if (v.equals(value(SkyConfig.parse(o.toString()), field))) set.remove(field);
        else set.add(field, v);
        if (set.size() == 0) edits.remove(key);
        looks.remove(key);
        apply();
    }

    /** Switches a part on or off; on brings back what the sky had. */
    static void flip(String part) {
        SkyConfig c = look(picked());
        JsonObject o = original(picked());
        if (c == null || o == null) return;
        JsonPrimitive was = value(SkyConfig.parse(o.toString()), part);
        if (was.isBoolean()) set(part, new JsonPrimitive(!has(c, part)));
        else set(part, new JsonPrimitive(has(c, part) ? 0f : was.getAsFloat() > 0f ? was.getAsFloat() : part.equals("aurora") ? 0.55f : 0.5f));
        save();
    }

    /** What the button "reset" does now. */
    enum Reset { NOTHING, CHANGES, LAUNCHER }

    static Reset reset() {
        return changed(picked()) ? Reset.CHANGES : launcher != null && !picked().equals(launcherKey()) ? Reset.LAUNCHER : Reset.NOTHING;
    }

    static void doReset() {
        switch (reset()) {
            case CHANGES -> {
                String key = picked();
                edits.remove(key);
                looks.remove(key);
                save();
                apply();
            }
            case LAUNCHER -> pick(LAUNCHER);
            default -> { }
        }
    }
}
