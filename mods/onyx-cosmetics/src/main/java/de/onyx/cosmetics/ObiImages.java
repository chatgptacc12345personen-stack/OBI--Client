package de.onyx.cosmetics;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/**
 * Pictures the launcher puts into config/obi-cosmetics: title.png (your OBI world with your skin, title
 * screen) and logo.png (loading screen). Loaded once from disk as plain textures; missing files simply
 * mean the gradient / no logo.
 */
public final class ObiImages {
    private ObiImages() {}

    public record Image(Identifier id, int w, int h) {}

    private static Image title, titleBlur, logo, actor, front;
    private static com.google.gson.JsonObject actorMeta;
    private static boolean tried;

    private static Image read(Path file, String name) {
        if (!Files.isRegularFile(file)) return null;
        try (InputStream in = Files.newInputStream(file)) {
            NativeImage img = NativeImage.read(in);
            Identifier id = Identifier.of("obi", "gui/" + name);
            MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "obi_" + name, img));
            return new Image(id, img.getWidth(), img.getHeight());
        } catch (Exception | LinkageError e) {
            OnyxCosmetics.LOG.warn("OBI: could not load {}: {}", file.getFileName(), e.toString());
            return null;
        }
    }

    /**
     * A small, strongly blurred and slightly richer copy of the title picture: the frosted glass behind the
     * menu panels. Made once when the picture is loaded (box blur, three passes, at most 480 px wide).
     */
    private static Image blur(Path file) {
        try (InputStream in = Files.newInputStream(file)) {
            return blurred(NativeImage.read(in), "title_blur");
        } catch (Exception | LinkageError e) {
            OnyxCosmetics.LOG.warn("OBI: could not blur title: {}", e.toString());
            return null;
        }
    }

    /** The same for any picture (closed afterwards), registered as gui/name. */
    static Image blurred(NativeImage picture, String name) {
        try (NativeImage src = picture) {
            int f = Math.max(1, (int) Math.ceil(src.getWidth() / 480.0));
            int w = Math.max(1, src.getWidth() / f), h = Math.max(1, src.getHeight() / f);
            float[][] c = new float[3][w * h];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    float r = 0, gr = 0, b = 0;
                    for (int j = 0; j < f; j++) {
                        for (int i = 0; i < f; i++) {
                            int p = src.getColorArgb(x * f + i, y * f + j);
                            r += (p >> 16) & 255;
                            gr += (p >> 8) & 255;
                            b += p & 255;
                        }
                    }
                    int k = y * w + x, n = f * f;
                    c[0][k] = r / n;
                    c[1][k] = gr / n;
                    c[2][k] = b / n;
                }
            }
            int rad = Math.max(2, w / 60);
            for (float[] ch : c) {
                for (int pass = 0; pass < 3; pass++) {
                    boxBlur(ch, w, h, rad, true);
                    boxBlur(ch, w, h, rad, false);
                }
            }
            NativeImage out = new NativeImage(w, h, false);
            for (int k = 0; k < w * h; k++) {
                float r = c[0][k], gr = c[1][k], b = c[2][k], l = 0.299f * r + 0.587f * gr + 0.114f * b;
                // a bit more colour, like light through real glass
                r = l + (r - l) * 1.25f;
                gr = l + (gr - l) * 1.25f;
                b = l + (b - l) * 1.25f;
                out.setColorArgb(k % w, k / w, 0xFF000000 | clamp(r) << 16 | clamp(gr) << 8 | clamp(b));
            }
            Identifier id = Identifier.of("obi", "gui/" + name);
            MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "obi_" + name, out));
            return new Image(id, w, h);
        } catch (Exception | LinkageError e) {
            OnyxCosmetics.LOG.warn("OBI: could not blur title: {}", e.toString());
            return null;
        }
    }

    private static int clamp(float v) {
        return Math.max(0, Math.min(255, Math.round(v)));
    }

    /** One running-sum box blur pass along rows (or columns), edges clamped. */
    private static void boxBlur(float[] ch, int w, int h, int rad, boolean rows) {
        int len = rows ? w : h, lines = rows ? h : w;
        float[] line = new float[len];
        for (int l = 0; l < lines; l++) {
            for (int i = 0; i < len; i++) line[i] = ch[rows ? l * w + i : i * w + l];
            float sum = 0;
            for (int i = -rad; i <= rad; i++) sum += line[Math.max(0, Math.min(len - 1, i))];
            for (int i = 0; i < len; i++) {
                ch[rows ? l * w + i : i * w + l] = sum / (2 * rad + 1);
                sum += line[Math.min(len - 1, i + rad + 1)] - line[Math.max(0, i - rad)];
            }
        }
    }

    private static void load() {
        if (tried) return;
        tried = true;
        Path dir = FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics");
        title = read(dir.resolve("title.png"), "title");
        titleBlur = title == null ? null : blur(dir.resolve("title.png"));
        logo = read(dir.resolve("logo.png"), "logo");
        actor = read(dir.resolve("actor.png"), "actor");
        front = read(dir.resolve("front.png"), "front");
        actorMeta = null;
        if (actor != null) {
            try {
                actorMeta = com.google.gson.JsonParser.parseString(Files.readString(dir.resolve("actor.json"))).getAsJsonObject();
            } catch (Exception e) {
                actor = null;
            }
        }
    }

    /** Read the files again on next use (dev tests). */
    static void reset() {
        tried = false;
        ObiFilm.reset();
        Worlds.reset();
        ObiTitle.reset();
    }

    public static Image title() {
        load();
        String p = Worlds.current();
        if (p.isEmpty()) p = null;
        Image own = p == null ? null : Worlds.image(p);
        return own != null ? own : title;
    }

    /** Frosted copy of the title picture (same framing, lower resolution), or null. */
    public static Image titleBlur() {
        load();
        String p = Worlds.current();
        if (p.isEmpty()) p = null;
        Image own = p == null ? null : Worlds.blurred(p);
        return own != null ? own : titleBlur;
    }

    /** Sprite sheet of your player moving into the title picture (frames side by side), or null. */
    public static Image actor() {
        load();
        return actor;
    }

    /** The part of the still picture in front of the scene player (film size), or null. */
    public static Image front() {
        load();
        return front;
    }

    /** True if the launcher put a title picture there. */
    static boolean hasOwnTitle() {
        load();
        return title != null;
    }

    public static com.google.gson.JsonObject actorMeta() {
        load();
        return actorMeta;
    }

    public static Image logo() {
        load();
        return logo;
    }
}
