package de.onyx.cosmetics;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/**
 * The mods of your profile (the files in its mods folder), with their pictures. A running game cannot load or
 * unload mods, so switching one is noted in config/obi-cosmetics/mods-next.json; the launcher renames the file
 * before the next start.
 */
final class ProfileMods {
    private ProfileMods() {}

    /** One mod file. wasOn: how the file was when the game started. */
    record Mod(String file, Path path, String id, String name, String version, String about, String by, String icon, Set<String> needs, Set<String> gives, boolean wasOn) {
        /** Runs in this game right now. */
        boolean running() {
            return wasOn && FabricLoader.getInstance().isModLoaded(id);
        }
    }

    private static volatile List<Mod> all;
    private static boolean reading;
    private static final Map<String, Boolean> next = new HashMap<>();

    private static Path dir() {
        return FabricLoader.getInstance().getGameDir().resolve("mods");
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics").resolve("mods-next.json");
    }

    static boolean ready() {
        return all != null;
    }

    /** The mods, or an empty list while they are still being read. */
    static List<Mod> list() {
        if (all == null && !reading) {
            reading = true;
            try {
                JsonObject o = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
                for (var e : o.entrySet()) next.put(e.getKey(), e.getValue().getAsBoolean());
            } catch (Exception ignored) {
            }
            CompletableFuture.supplyAsync(ProfileMods::read).whenComplete((l, e) -> {
                if (e != null) OnyxCosmetics.LOG.warn("OBI: mods folder: {}", e.toString());
                all = l == null ? List.of() : l;
            });
        }
        return all == null ? List.of() : all;
    }

    private static List<Mod> read() {
        List<Mod> out = new ArrayList<>();
        try (var files = Files.list(dir())) {
            for (Path p : (Iterable<Path>) files::iterator) {
                String n = p.getFileName().toString(), low = n.toLowerCase(Locale.ROOT);
                boolean on = low.endsWith(".jar");
                if (!on && !low.endsWith(".jar.disabled")) continue;
                String base = on ? n : n.substring(0, n.length() - ".disabled".length());
                if (base.equalsIgnoreCase("obi-cosmetics.jar")) continue;
                out.add(read(p, base, on));
            }
        } catch (Exception e) {
            OnyxCosmetics.LOG.info("OBI: no mods folder ({})", e.toString());
        }
        out.sort(Comparator.comparing(m -> m.name().toLowerCase(Locale.ROOT)));
        return out;
    }

    private static Mod read(Path p, String base, boolean on) {
        String plain = base.replaceAll("\\.jar$", "");
        try (ZipFile z = new ZipFile(p.toFile())) {
            ZipEntry e = z.getEntry("fabric.mod.json");
            if (e != null) try (InputStream in = z.getInputStream(e)) {
                JsonReader r = new JsonReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                r.setStrictness(com.google.gson.Strictness.LENIENT);
                JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
                String id = text(o, "id", plain);
                Set<String> needs = new HashSet<>(), gives = new HashSet<>();
                gives.add(id);
                if (o.has("depends")) needs.addAll(o.getAsJsonObject("depends").keySet());
                if (o.has("provides")) for (JsonElement x : o.getAsJsonArray("provides")) gives.add(x.getAsString());
                // old name of the Fabric API, still asked for by many mods
                if (id.equals("fabric-api")) gives.add("fabric");
                StringBuilder by = new StringBuilder();
                if (o.has("authors") && o.get("authors").isJsonArray()) for (JsonElement x : o.getAsJsonArray("authors")) {
                    String a = x.isJsonObject() ? text(x.getAsJsonObject(), "name", "") : x.getAsString();
                    if (!a.isEmpty() && by.length() < 60) by.append(by.length() > 0 ? ", " : "").append(a);
                }
                return new Mod(base, p, id, clean(text(o, "name", id)), clean(text(o, "version", "")), clean(text(o, "description", "")), clean(by.toString()), icon(o), needs, gives, on);
            }
        } catch (Exception | LinkageError e) {
            OnyxCosmetics.LOG.info("OBI: mod {}: {}", base, e.toString());
        }
        return new Mod(base, p, plain, plain, "", "", "", null, Set.of(), Set.of(), on);
    }

    private static String text(JsonObject o, String k, String d) {
        return o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsString() : d;
    }

    private static String clean(String s) {
        return s.replaceAll("§.", "").replaceAll("\\s+", " ").trim();
    }

    private static String icon(JsonObject o) {
        if (!o.has("icon")) return null;
        JsonElement i = o.get("icon");
        if (i.isJsonPrimitive()) return i.getAsString();
        String best = null;
        int size = 0;
        for (var e : i.getAsJsonObject().entrySet()) {
            int n = e.getKey().matches("\\d{1,4}") ? Integer.parseInt(e.getKey()) : 1;
            if (best == null || n > size && n <= 256) {
                best = e.getValue().getAsString();
                size = n;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ on and off

    /** On from the next start (or now, when nothing was changed). */
    static boolean on(Mod m) {
        return next.getOrDefault(m.file(), m.wasOn());
    }

    static boolean changed(Mod m) {
        return on(m) != m.wasOn();
    }

    static int changes() {
        int n = 0;
        for (Mod m : list()) if (changed(m)) n++;
        return n;
    }

    /** Everything stays as it was when the game started. */
    static void discard() {
        next.clear();
        save();
    }

    /** Mods that are on and need this one. */
    static List<Mod> users(Mod m) {
        List<Mod> out = new ArrayList<>();
        for (Mod o : list()) if (o != m && on(o)) for (String id : m.gives()) if (o.needs().contains(id)) {
            out.add(o);
            break;
        }
        return out;
    }

    /** Switches a mod for the next start. Returns what to tell the player. */
    static String set(Mod m, boolean want) {
        if (want == on(m)) return "";
        Set<String> also = new LinkedHashSet<>();
        if (!want) {
            List<Mod> u = users(m);
            if (!u.isEmpty()) return Ui.tr(u.get(0).name() + " braucht " + m.name() + ". Schalte erst " + u.get(0).name() + " aus.", u.get(0).name() + " needs " + m.name() + ". Switch off " + u.get(0).name() + " first.");
        } else also = need(m, new HashSet<>());
        note(m, want);
        for (Mod o : list()) if (also.contains(o.file())) note(o, true);
        save();
        String name = m.name() + (also.isEmpty() ? "" : " (+" + also.size() + ")");
        return !changed(m) ? Ui.tr(name + " bleibt, wie es ist", name + " stays as it is")
            : want ? Ui.tr(name + " ist ab dem nächsten Start an", name + " is on from the next start") : Ui.tr(name + " ist ab dem nächsten Start aus", name + " is off from the next start");
    }

    /** Switched-off mods this one needs (and what those need). */
    private static Set<String> need(Mod m, Set<Mod> seen) {
        Set<String> out = new LinkedHashSet<>();
        if (!seen.add(m)) return out;
        for (Mod o : list()) if (o != m && !on(o)) for (String id : o.gives()) if (m.needs().contains(id)) {
            out.add(o.file());
            out.addAll(need(o, seen));
        }
        return out;
    }

    private static void note(Mod m, boolean want) {
        if (want == m.wasOn()) next.remove(m.file());
        else next.put(m.file(), want);
    }

    private static void save() {
        JsonObject o = new JsonObject();
        next.forEach(o::addProperty);
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), o.toString());
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI: could not note mod switch: {}", e.toString());
        }
    }

    // ------------------------------------------------------------------ settings and pictures

    /** Mod Menu knows the settings pages of other mods. */
    static boolean settingsKnown() {
        return FabricLoader.getInstance().isModLoaded("modmenu");
    }

    /** The mod's own settings page, or null. */
    static Screen settings(Mod m, Screen parent) {
        try {
            return (Screen) Class.forName("com.terraformersmc.modmenu.ModMenu").getMethod("getConfigScreen", String.class, Screen.class).invoke(null, m.id(), parent);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            return null;
        }
    }

    private static final Map<String, ObiImages.Image> PICTURES = new HashMap<>();
    private static long madeAt;
    private static int made;

    /** The mod's picture, or null (none, or not read yet). */
    static ObiImages.Image picture(Mod m) {
        if (m.icon() == null) return null;
        ObiImages.Image i = PICTURES.get(m.file());
        if (i != null) return i.id() == null ? null : i;
        long t = Kit.ms();
        if (t - madeAt < 8) return null;
        madeAt = t;
        ObiImages.Image out = new ObiImages.Image(null, 1, 1);
        try (ZipFile z = new ZipFile(m.path().toFile())) {
            ZipEntry e = z.getEntry(m.icon().replaceFirst("^\\./", ""));
            if (e != null && e.getSize() < 2_000_000) try (InputStream in = z.getInputStream(e)) {
                NativeImage img = NativeImage.read(in);
                if (img.getWidth() > 1024 || img.getHeight() > 1024) img.close();
                else {
                    Identifier id = Identifier.of("obi", "gui/mods/m" + made++);
                    MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "obi_mod", img));
                    out = new ObiImages.Image(id, img.getWidth(), img.getHeight());
                }
            }
        } catch (Exception e) {
            OnyxCosmetics.LOG.info("OBI: picture of {}: {}", m.file(), e.toString());
        }
        PICTURES.put(m.file(), out);
        return out.id() == null ? null : out;
    }
}
