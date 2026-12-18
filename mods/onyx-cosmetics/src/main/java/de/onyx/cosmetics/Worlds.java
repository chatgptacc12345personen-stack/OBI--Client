package de.onyx.cosmetics;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

/**
 * The six OBI designs as backgrounds of the lobby. The launcher hands over the one you chose there; the
 * strip in the lobby switches to another one right away (kept in config/obi-cosmetics/lobby.json until you
 * choose a different design in the launcher).
 */
public final class Worlds {
    private Worlds() {}

    record D(String name, String key, String de, String en) {}

    static final List<D> ALL = List.of(
        new D("Amethyst", "amethyst", "Polarlicht und Funken", "Northern lights and sparks"),
        new D("Dunes", "dunes", "Sonnenstrahlen und Sand", "Sun shafts and sand"),
        new D("Alpine", "alpine", "Schneefall und Nebel", "Snowfall and mist"),
        new D("Golden Hour", "golden-hour", "Sonne und Glühwürmchen", "Sun and fireflies"),
        new D("Ocean", "ocean", "Lichtstrahlen und Luftblasen", "Light rays and bubbles"),
        new D("Obsidian", "obsidian", "Glut und Lavaschein", "Embers and lava glow"));

    private static String picked;
    private static boolean read;
    private static final Map<String, ObiImages.Image> full = new HashMap<>(), blur = new HashMap<>(), thumbs = new HashMap<>();
    private static ObiImages.Image old;
    private static long switchedAt = -100000L;

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics").resolve("lobby.json");
    }

    /** Name of the design the launcher handed over, "" if unknown. */
    static String launcher() {
        try {
            var m = ObiImages.actorMeta();
            return m != null && m.has("world") ? m.get("world").getAsString() : "";
        } catch (RuntimeException e) {
            return "";
        }
    }

    /** The design switched to in the lobby, or null (then the launcher's one shows). */
    static String picked() {
        if (!read) {
            read = true;
            try {
                JsonObject o = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
                String world = o.get("world").getAsString();
                if (o.get("base").getAsString().equals(launcher()) && index(world) >= 0 && !world.equals(launcher())) picked = world;
            } catch (Exception ignored) {
            }
        }
        return picked;
    }

    static void reset() {
        read = false;
        picked = null;
    }

    /** Name of the design on screen; "" if the launcher gave a picture without saying which. */
    static String current() {
        String p = picked();
        if (p != null) return p;
        String l = launcher();
        return l.isEmpty() && !ObiImages.hasOwnTitle() ? "Amethyst" : l;
    }

    static int index(String name) {
        for (int i = 0; i < ALL.size(); i++) if (ALL.get(i).name().equals(name)) return i;
        return -1;
    }

    static void pick(D d) {
        if (d.name().equals(current())) return;
        old = ObiImages.title();
        String base = launcher();
        picked = d.name().equals(base) ? null : d.name();
        read = true;
        switchedAt = Util.getMeasuringTimeMs();
        try {
            JsonObject o = new JsonObject();
            o.addProperty("base", base);
            o.addProperty("world", d.name());
            Files.createDirectories(file().getParent());
            Files.writeString(file(), o.toString());
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI: could not save the design: {}", e.toString());
        }
    }

    /** The picture before the last switch, fading out over the new one. */
    static void fade(DrawContext g, int w, int h) {
        float a = 1f - (Util.getMeasuringTimeMs() - switchedAt) / 700f;
        if (a <= 0f || old == null) return;
        float[] f = MenuStyle.frame(w, h, old);
        Soft.image(g, old.id(), f[0], f[1], f[2], f[3], 0f, 0f, 0f, 1f, 1f, true, Glass.alpha(0xFFFFFFFF, a * a * (3f - 2f * a)));
    }

    private static BufferedImage jpg(String key) throws Exception {
        try (InputStream in = Worlds.class.getResourceAsStream("/assets/obi/lobby/" + key + ".jpg")) {
            return ImageIO.read(in);
        }
    }

    private static NativeImage pixels(BufferedImage b) {
        NativeImage n = new NativeImage(b.getWidth(), b.getHeight(), false);
        int[] row = new int[b.getWidth()];
        for (int y = 0; y < b.getHeight(); y++) {
            b.getRGB(0, y, row.length, 1, row, 0, row.length);
            for (int x = 0; x < row.length; x++) n.setColorArgb(x, y, 0xFF000000 | row[x]);
        }
        return n;
    }

    private static ObiImages.Image register(NativeImage n, String name) {
        Identifier id = Identifier.of("obi", "gui/design/" + name);
        MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "obi_" + name, n));
        return new ObiImages.Image(id, n.getWidth(), n.getHeight());
    }

    static ObiImages.Image image(String name) {
        int i = index(name);
        if (i < 0) return null;
        if (!full.containsKey(name)) {
            try {
                full.put(name, register(pixels(jpg(ALL.get(i).key())), ALL.get(i).key()));
            } catch (Exception | LinkageError e) {
                OnyxCosmetics.LOG.warn("OBI: design picture missing: {}", e.toString());
                full.put(name, null);
            }
        }
        return full.get(name);
    }

    static ObiImages.Image blurred(String name) {
        int i = index(name);
        if (i < 0) return null;
        if (!blur.containsKey(name)) {
            try {
                blur.put(name, ObiImages.blurred(pixels(scaled(jpg(ALL.get(i).key()), 480, 270)), "design_blur/" + ALL.get(i).key()));
            } catch (Exception | LinkageError e) {
                blur.put(name, null);
            }
        }
        return blur.get(name);
    }

    private static BufferedImage scaled(BufferedImage src, int w, int h) {
        // two steps look better than one big one
        BufferedImage half = new BufferedImage(src.getWidth() / 3, src.getHeight() / 3, BufferedImage.TYPE_INT_RGB);
        Graphics2D hg = half.createGraphics();
        hg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        hg.drawImage(src, 0, 0, half.getWidth(), half.getHeight(), null);
        hg.dispose();
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        double k = Math.max(w / (double) src.getWidth(), h / (double) src.getHeight());
        int dw = (int) Math.ceil(src.getWidth() * k), dh = (int) Math.ceil(src.getHeight() * k);
        g.drawImage(half, (w - dw) / 2, (h - dh) / 2, dw, dh, null);
        g.dispose();
        return out;
    }

    private static boolean started;

    /** Small picture for the strip; null while it is still being read. */
    static ObiImages.Image thumb(D d) {
        if (!started) {
            started = true;
            for (D x : ALL) {
                Util.getIoWorkerExecutor().execute(() -> {
                    try {
                        NativeImage n = pixels(scaled(jpg(x.key()), 144, 160));
                        MinecraftClient.getInstance().execute(() -> thumbs.put(x.key(), register(n, "thumb/" + x.key())));
                    } catch (Exception | LinkageError e) {
                        OnyxCosmetics.LOG.warn("OBI: design picture missing: {}", e.toString());
                    }
                });
            }
        }
        return thumbs.get(d.key());
    }
}
