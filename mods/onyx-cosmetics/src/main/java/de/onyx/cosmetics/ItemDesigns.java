package de.onyx.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/**
 * Item designs: end crystals, totems, obsidian and many more in your own style and colours, one
 * design per item. They are painted here from the game's own textures and put into the OBI-Designs resource
 * pack, so only you see them. The launcher and this menu share config/obi-cosmetics/items.json.
 */
final class ItemDesigns {
    private ItemDesigns() {}

    /** own: pixels painted by hand in the launcher (style "own"), by texture path; null for a painted style. */
    record Design(String style, int c1, int c2, boolean move, Map<String, ItemPaint.Img> own) {
        Design(String style, int c1, int c2, boolean move) {
            this(style, c1, c2, move, null);
        }

        String text() {
            return String.format("%s|%06x|%06x|%s", style, c1, c2, move ? "1" : "0");
        }

        /** The same look, moving or not. */
        boolean like(Design o) {
            return o != null && style.equals(o.style) && c1 == o.c1 && c2 == o.c2;
        }
    }

    record Slot(String id, String de, String en, String group, JsonObject icon, List<ItemPaint.Tex> tex) {
        String name() {
            return Ui.tr(de, en);
        }

        boolean tile() {
            return tex.stream().anyMatch(t -> t.tile() > 0);
        }
    }

    record Style(String id, String de, String en, boolean move, boolean tile) {
        String name() {
            return Ui.tr(de, en);
        }
    }

    record Palette(String id, String de, String en, int c1, int c2) {
        String name() {
            return Ui.tr(de, en);
        }
    }

    static final List<Slot> SLOTS = new ArrayList<>();
    static final List<Style> STYLES = new ArrayList<>();
    static final List<Palette> PALETTES = new ArrayList<>();
    static final Map<String, String[]> GROUPS = new LinkedHashMap<>();
    private static final Map<String, String[]> EMBLEMS = new HashMap<>();

    static {
        try (var in = ItemDesigns.class.getResourceAsStream("/assets/obi/items.json")) {
            JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            for (JsonElement e : o.getAsJsonArray("groups")) GROUPS.put(str(e, "id"), new String[]{str(e, "de"), str(e, "en")});
            for (JsonElement e : o.getAsJsonArray("slots")) {
                List<ItemPaint.Tex> tex = new ArrayList<>();
                for (JsonElement t : e.getAsJsonObject().getAsJsonArray("tex")) {
                    JsonObject j = t.getAsJsonObject();
                    JsonArray ps = j.has("parts") ? j.getAsJsonArray("parts") : new JsonArray();
                    int[][] parts = new int[ps.size()][];
                    for (int i = 0; i < parts.length; i++) parts[i] = ints(ps.get(i).getAsJsonArray());
                    tex.add(new ItemPaint.Tex(str(t, "path"), j.has("tile") ? j.get("tile").getAsInt() : 0, j.has("split") ? str(t, "split") : null, j.has("atlas"), j.has("bright"), parts));
                }
                SLOTS.add(new Slot(str(e, "id"), str(e, "de"), str(e, "en"), str(e, "group"), e.getAsJsonObject().getAsJsonObject("icon"), tex));
            }
            for (JsonElement e : o.getAsJsonArray("styles")) STYLES.add(new Style(str(e, "id"), str(e, "de"), str(e, "en"), e.getAsJsonObject().has("move"), e.getAsJsonObject().has("tile")));
            for (JsonElement e : o.getAsJsonArray("palettes")) PALETTES.add(new Palette(str(e, "id"), str(e, "de"), str(e, "en"), Integer.parseInt(str(e, "c1"), 16), Integer.parseInt(str(e, "c2"), 16)));
            for (var e : o.getAsJsonObject("emblems").entrySet()) {
                JsonArray a = e.getValue().getAsJsonArray();
                String[] rows = new String[a.size()];
                for (int i = 0; i < rows.length; i++) rows[i] = a.get(i).getAsString();
                EMBLEMS.put(e.getKey(), rows);
            }
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI items: {}", e.toString());
        }
    }

    private static String str(JsonElement e, String k) {
        return e.getAsJsonObject().get(k).getAsString();
    }

    private static int[] ints(JsonArray a) {
        int[] o = new int[a.size()];
        for (int i = 0; i < o.length; i++) o[i] = a.get(i).getAsInt();
        return o;
    }

    static List<Style> styles(Slot s) {
        List<Style> out = new ArrayList<>();
        for (Style x : STYLES) if (!x.tile() || s.tile()) out.add(x);
        return out;
    }

    static Style style(String id) {
        for (Style s : STYLES) if (s.id().equals(id)) return s;
        return null;
    }

    static Slot slot(String id) {
        for (Slot s : SLOTS) if (s.id().equals(id)) return s;
        return null;
    }

    // ------------------------------------------------------------------ what you chose

    private static final Map<String, Design> chosen = new LinkedHashMap<>();
    private static boolean dirty, wrote;
    /** Changed, but the game still shows the look before. */
    private static final java.util.Set<String> waiting = new java.util.HashSet<>();

    static boolean waits(Slot s) {
        return waiting.contains(s.id());
    }

    private static Path cfg(String n) {
        return FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics").resolve(n);
    }

    private static Path pack() {
        return FabricLoader.getInstance().getGameDir().resolve("resourcepacks").resolve("OBI-Designs");
    }

    static Design of(String slot) {
        return chosen.get(slot);
    }

    static final String OWN = "own";

    /** Pixels from the launcher: one AARRGGBB hex group per pixel. */
    private static Design parseOwn(JsonObject j, Slot s) {
        if (!j.has("own") || !j.get("own").isJsonObject()) return null;
        Map<String, ItemPaint.Img> own = new HashMap<>();
        JsonObject o = j.getAsJsonObject("own");
        for (ItemPaint.Tex t : s.tex()) {
            if (!o.has(t.path()) || !o.get(t.path()).isJsonObject()) continue;
            JsonObject x = o.getAsJsonObject(t.path());
            int w = x.get("w").getAsInt(), h = x.get("h").getAsInt();
            String px = str(x, "px");
            if (w < 1 || h < 1 || w > 128 || h > 128 || px.length() != w * h * 8) continue;
            int[] p = new int[w * h];
            for (int i = 0; i < p.length; i++) p[i] = (int) Long.parseLong(px.substring(i * 8, i * 8 + 8), 16);
            own.put(t.path(), new ItemPaint.Img(w, h, p));
        }
        return own.isEmpty() ? null : new Design(OWN, 0, 0, false, own);
    }

    private static Design parse(JsonObject j, Slot s) {
        try {
            if (OWN.equals(str(j, "style"))) return parseOwn(j, s);
            Style st = style(str(j, "style"));
            if (st == null || st.tile() && !s.tile() || !str(j, "c1").matches("[0-9a-fA-F]{6}") || !str(j, "c2").matches("[0-9a-fA-F]{6}")) return null;
            return new Design(st.id(), Integer.parseInt(str(j, "c1"), 16), Integer.parseInt(str(j, "c2"), 16), j.has("move") && j.get("move").getAsBoolean());
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Before the game loads its textures: the pack gets what you chose. */
    static void boot() {
        chosen.clear();
        try {
            JsonObject o = JsonParser.parseString(Files.readString(cfg("items.json"))).getAsJsonObject();
            JsonObject items = o.getAsJsonObject("items");
            for (Slot s : SLOTS) {
                Design d = items.has(s.id()) && items.get(s.id()).isJsonObject() ? parse(items.getAsJsonObject(s.id()), s) : null;
                if (d != null) chosen.put(s.id(), d);
            }
        } catch (Exception e) {
            // nothing chosen yet
        }
        if (!Files.isDirectory(pack()) && chosen.isEmpty()) return;
        for (Slot s : SLOTS) write(s, chosen.get(s.id()));
        if (wrote) enable(FabricLoader.getInstance().getGameDir().resolve("options.txt"));
    }

    /** Uses a design (null: the Minecraft look). The textures load once the menu is closed. */
    static void choose(Slot s, Design d) {
        if (Objects.equals(chosen.get(s.id()), d)) return;
        if (d == null) chosen.remove(s.id());
        else chosen.put(s.id(), d);
        write(s, d);
        waiting.add(s.id());
        save();
        ObiHome.choice("item." + s.id(), d == null ? "none" : d.text());
        dirty = true;
    }

    private static void save() {
        JsonObject items = new JsonObject();
        chosen.forEach((k, d) -> {
            JsonObject j = new JsonObject();
            j.addProperty("style", d.style());
            j.addProperty("c1", String.format("%06x", d.c1()));
            j.addProperty("c2", String.format("%06x", d.c2()));
            j.addProperty("move", d.move());
            if (d.own() != null) {
                JsonObject o = new JsonObject();
                d.own().forEach((path, im) -> {
                    StringBuilder b = new StringBuilder(im.px().length * 8);
                    for (int p : im.px()) b.append(String.format("%08x", p));
                    JsonObject x = new JsonObject();
                    x.addProperty("w", im.w());
                    x.addProperty("h", im.h());
                    x.addProperty("px", b.toString());
                    o.add(path, x);
                });
                j.add("own", o);
            }
            items.add(k, j);
        });
        JsonObject o = new JsonObject();
        o.addProperty("version", 1);
        o.add("items", items);
        try {
            Files.createDirectories(cfg("items.json").getParent());
            Files.writeString(cfg("items.json"), o.toString());
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI: could not save item designs: {}", e.toString());
        }
    }

    /** Once per tick: new designs load when no OBI menu is open any more. */
    static void tick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!dirty || mc.currentScreen instanceof ObiMenu || mc.getOverlay() != null) return;
        dirty = false;
        waiting.clear();
        var packs = mc.getResourcePackManager();
        packs.scanPacks();
        String id = "file/OBI-Designs";
        if (packs.getIds().contains(id) && !packs.getEnabledIds().contains(id)) {
            List<String> on = new ArrayList<>(packs.getEnabledIds());
            on.add(id);
            packs.setEnabledProfiles(on);
            if (!mc.options.resourcePacks.contains(id)) mc.options.resourcePacks.add(id);
            mc.options.write();
        }
        mc.reloadResources();
    }

    // ------------------------------------------------------------------ painting into the pack

    /** Textures Minecraft keeps elsewhere in some versions; what you chose is saved under the first name everywhere. */
    private static final Map<String, String> MOVED = Map.of(
        "entity/shield_base", "entity/shield/shield_base",
        "entity/shield_base_nopattern", "entity/shield/shield_base_nopattern",
        "entity/trident", "entity/trident/trident",
        "entity/equipment/wings/elytra", "entity/elytra",
        "entity/equipment/humanoid/diamond", "models/armor/diamond_layer_1",
        "entity/equipment/humanoid_leggings/diamond", "models/armor/diamond_layer_2",
        "entity/equipment/humanoid/netherite", "models/armor/netherite_layer_1",
        "entity/equipment/humanoid_leggings/netherite", "models/armor/netherite_layer_2");
    private static final Map<String, String> FILES = new HashMap<>();

    /** Where this Minecraft version keeps a texture. */
    private static String file(String path) {
        return FILES.computeIfAbsent(path, p -> {
            String to = MOVED.get(p);
            return to != null && MinecraftClient.class.getResource("/assets/minecraft/textures/" + p + ".png") == null ? to : p;
        });
    }

    private static ItemPaint.Img texture(String path) {
        try (InputStream in = MinecraftClient.class.getResourceAsStream("/assets/minecraft/textures/" + file(path) + ".png")) {
            if (in == null) return null;
            try (NativeImage n = NativeImage.read(in)) {
                int w = n.getWidth(), h = n.getHeight();
                int[] px = new int[w * h];
                for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) px[y * w + x] = n.getColorArgb(x, y);
                return new ItemPaint.Img(w, h, px);
            }
        } catch (Exception | LinkageError e) {
            OnyxCosmetics.LOG.warn("OBI: texture {}: {}", path, e.toString());
            return null;
        }
    }

    private static NativeImage image(int w, int h, int[] px) {
        NativeImage n = new NativeImage(w, h, false);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) n.setColorArgb(x, y, px[y * w + x]);
        return n;
    }

    private static ItemPaint.Img paint(ItemPaint.Img base, ItemPaint.Tex t, Design d, boolean moving) {
        if (d.own() != null) {
            // own pixels where the player drew them, the Minecraft look elsewhere; twice as fine like every design
            ItemPaint.Img o = d.own().get(t.path());
            if (o == null) o = base.h() > base.w() && base.h() % base.w() == 0 && t.atlas() ? new ItemPaint.Img(base.w(), base.w(), Arrays.copyOf(base.px(), base.w() * base.w())) : base;
            int[] px = new int[o.w() * o.h() * 4];
            for (int y = 0; y < o.h() * 2; y++) for (int x = 0; x < o.w() * 2; x++) px[y * o.w() * 2 + x] = o.px()[(y >> 1) * o.w() + (x >> 1)];
            return new ItemPaint.Img(o.w() * 2, o.h() * 2, px);
        }
        Style st = style(d.style());
        return ItemPaint.paint(base, t, d.style(), d.c1(), d.c2(), moving && d.move() && st != null && st.move(), d.style().startsWith("e_") ? EMBLEMS.get(d.style().substring(2)) : null);
    }

    /** The pack version, for 1.21 and everything after it; mods/obi-old/build.gradle puts in the one of older versions. */
    private static final String FORMAT = "\"pack_format\":34,\"supported_formats\":[34,999],\"min_format\":34,\"max_format\":999";

    /** The textures of one item into the pack (null: gone again). */
    private static void write(Slot s, Design d) {
        Path dir = pack().resolve("assets").resolve("minecraft").resolve("textures");
        for (ItemPaint.Tex t : s.tex()) {
            Path png = dir.resolve(file(t.path()) + ".png"), meta = dir.resolve(file(t.path()) + ".png.mcmeta");
            try {
                if (d == null) {
                    Files.deleteIfExists(png);
                    Files.deleteIfExists(meta);
                    continue;
                }
                if (d.own() != null) {
                    // the player's own pixels as they are; textures without own pixels keep the Minecraft look
                    ItemPaint.Img o = d.own().get(t.path());
                    if (o == null) {
                        Files.deleteIfExists(png);
                        Files.deleteIfExists(meta);
                        continue;
                    }
                    Files.createDirectories(png.getParent());
                    try (NativeImage n = image(o.w(), o.h(), o.px())) {
                        n.writeTo(png);
                    }
                    Files.deleteIfExists(meta);
                    wrote = true;
                    continue;
                }
                ItemPaint.Img base = texture(t.path());
                if (base == null) continue;
                ItemPaint.Img out = paint(base, t, d, true);
                Files.createDirectories(png.getParent());
                try (NativeImage n = image(out.w(), out.h(), out.px())) {
                    n.writeTo(png);
                }
                if (out.frames() > 1) Files.writeString(meta, "{\"animation\":{\"frametime\":3}}");
                else try (InputStream in = MinecraftClient.class.getResourceAsStream("/assets/minecraft/textures/" + file(t.path()) + ".png.mcmeta")) {
                    if (in != null) Files.write(meta, in.readAllBytes());
                    else Files.deleteIfExists(meta);
                }
                wrote = true;
            } catch (Exception | LinkageError e) {
                OnyxCosmetics.LOG.warn("OBI: could not write item design {}: {}", t.path(), e.toString());
            }
        }
        if (d != null) try {
            // like the launcher writes it (cosmetics.rs, pack_meta): a pack marked for another version is switched off by the game
            Path m = pack().resolve("pack.mcmeta");
            if (!Files.isRegularFile(m) || !Files.readString(m).replaceAll("\\s", "").contains(FORMAT))
                Files.writeString(m, "{\"pack\":{\"description\":\"OBI Client designs (generated)\"," + FORMAT + "}}");
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI: pack: {}", e.toString());
        }
    }

    /** The pack is switched on in options.txt (the launcher does this too). */
    private static void enable(Path options) {
        try {
            List<String> l = Files.isRegularFile(options) ? new ArrayList<>(Files.readAllLines(options)) : new ArrayList<>();
            for (int i = 0; i < l.size(); i++) {
                if (!l.get(i).startsWith("resourcePacks:")) continue;
                JsonArray a = JsonParser.parseString(l.get(i).substring(14)).getAsJsonArray();
                for (JsonElement e : a) if (e.getAsString().equals("file/OBI-Designs")) return;
                a.add("file/OBI-Designs");
                l.set(i, "resourcePacks:" + a);
                Files.write(options, l);
                return;
            }
            l.add("resourcePacks:[\"vanilla\",\"file/OBI-Designs\"]");
            Files.write(options, l);
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI: could not switch the pack on: {}", e.toString());
        }
    }

    // ------------------------------------------------------------------ pictures

    private static final Map<String, ObiImages.Image> PICTURES = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, ObiImages.Image> e) {
            if (size() <= 260) return false;
            MinecraftClient.getInstance().getTextureManager().destroyTexture(e.getValue().id());
            return true;
        }
    };
    private static final Map<String, ItemPaint.Img> BASE = new HashMap<>();
    private static long spentAt, spent;
    private static int made;

    /** The picture of an item in a design (null: Minecraft look), or null while it is not painted yet. */
    static ObiImages.Image picture(Slot s, Design d) {
        String key = s.id() + "/" + (d == null ? "" : d.style() + d.c1() + "-" + d.c2() + (d.own() != null ? "-" + System.identityHashCode(d.own()) : ""));
        ObiImages.Image i = PICTURES.get(key);
        if (i != null) return i;
        // a few milliseconds per frame, so nothing stutters
        long now = System.nanoTime();
        if (now - spentAt > 8_000_000L) {
            spentAt = now;
            spent = 0;
        }
        if (spent > 4_000_000L) return null;
        int[] px = icon(s, d);
        Identifier id = Identifier.of("obi", "gui/items/p" + made++);
        NativeImage n = image(ItemPaint.ICON, ItemPaint.ICON, px);
        MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "obi_item", n));
        i = new ObiImages.Image(id, ItemPaint.ICON, ItemPaint.ICON);
        PICTURES.put(key, i);
        spent += System.nanoTime() - now;
        return i;
    }

    private static int[] icon(Slot s, Design d) {
        int[] out = new int[ItemPaint.ICON * ItemPaint.ICON];
        String kind = s.icon().get("kind").getAsString();
        ItemPaint.Img a = look(s, kind.equals("cube") ? num(s, "top") : 0, d);
        if (a == null) return out;
        int k = d == null ? 1 : 2;
        switch (kind) {
            case "crystal" -> ItemPaint.crystal(out, a, k);
            case "cube" -> {
                ItemPaint.Img b = look(s, num(s, "side"), d);
                if (b != null) ItemPaint.cube(out, 64, 34, 54, 58, face(s, a, "topCrop", k), face(s, b, "sideCrop", k));
            }
            default -> ItemPaint.flat(out, face(s, a, "crop", k));
        }
        return out;
    }

    private static int num(Slot s, String k) {
        return s.icon().has(k) ? s.icon().get(k).getAsInt() : 0;
    }

    private static ItemPaint.Face face(Slot s, ItemPaint.Img t, String crop, int k) {
        if (!s.icon().has(crop)) return new ItemPaint.Face(t, new int[]{0, 0, t.w(), Math.min(t.w(), t.h())});
        int[] r = ints(s.icon().getAsJsonArray(crop));
        for (int i = 0; i < 4; i++) r[i] *= k;
        return new ItemPaint.Face(t, r);
    }

    /** One texture for a picture: the first frame, painted. */
    private static ItemPaint.Img look(Slot s, int n, Design d) {
        ItemPaint.Tex t = s.tex().get(n);
        ItemPaint.Img b = BASE.computeIfAbsent(t.path(), p -> {
            ItemPaint.Img i = texture(p);
            return i != null && t.atlas() && i.h() > i.w() && i.h() % i.w() == 0 ? new ItemPaint.Img(i.w(), i.w(), Arrays.copyOf(i.px(), i.w() * i.w())) : i;
        });
        return b == null || d == null ? b : paint(b, t, d, false);
    }
}
