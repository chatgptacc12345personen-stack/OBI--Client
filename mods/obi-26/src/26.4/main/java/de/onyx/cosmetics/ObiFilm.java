package de.onyx.cosmetics;

import com.mojang.blaze3d.platform.NativeImage;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryUtil;

/**
 * The film of your OBI world behind the main menu (film.obif, put there by the launcher): your own
 * recording of the camera flying into the scene, then the still camera with water, clouds and light still
 * moving, looped without a seam. The frames are JPEG pictures decoded one at a time on a helper thread into
 * one texture, so the film costs little memory. Time is the menu's own clock (ObiTitle.tick), the same one
 * the player in the picture uses, so the player always comes in once the camera has stopped.
 *
 * File: "OBIF", version, width, height, fps, main count, blend count, loopFrom, rest frame (int32 BE), then
 * offset and length of every frame (main, then blend), then the JPEGs. Playback: main[0..n), then forever
 * blend[0..b), main[loopFrom..n).
 */
public final class ObiFilm {
    private ObiFilm() {}

    private static final Identifier ID = Identifier.fromNamespaceAndPath("obi", "gui/film");
    private static boolean tried;
    private static RandomAccessFile file;
    private static int w, h, fps, main, blend, loopFrom, rest;
    private static long[] off;
    private static int[] len;
    private static TextureResources tex;
    private static NativeImage picture;
    private static ObiImages.Image image;
    private static Thread worker;
    private static volatile float clockMs;
    private static volatile int shown = -1, readyIndex = -1;
    private static volatile int[] ready;
    private static volatile boolean alive;
    /** when the menu first asked for a picture (0: not yet); the first one must come within a few seconds of that */
    private static volatile long firstAsk;

    /** The film as a texture to draw like the title picture, or null (no film, or it could not be read). */
    public static ObiImages.Image image() {
        if (!Worlds.current().isEmpty()) return null; // the lobby draws the designs itself
        open();
        return image != null && (alive || shown >= 0) ? image : null;
    }

    /** Milliseconds after which the camera stands still (the player comes in then); 0 without a film. */
    public static float restMs() {
        open();
        return image() == null ? 0f : rest * 1000f / fps;
    }

    /** True while the first picture is not there yet: the menu's clock waits (at most four seconds). */
    static boolean waiting() {
        return image != null && shown < 0 && alive;
    }

    private static void open() {
        if (tried) return;
        tried = true;
        Path p = FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics").resolve("film.obif");
        if (!Files.isRegularFile(p)) return;
        try {
            RandomAccessFile f = new RandomAccessFile(p.toFile(), "r");
            byte[] magic = new byte[4];
            f.readFully(magic);
            if (magic[0] != 'O' || magic[1] != 'B' || magic[2] != 'I' || magic[3] != 'F' || f.readInt() != 1) throw new IllegalStateException("not an OBI film");
            w = f.readInt();
            h = f.readInt();
            fps = f.readInt();
            main = f.readInt();
            blend = f.readInt();
            loopFrom = f.readInt();
            rest = f.readInt();
            if (w < 16 || h < 16 || w > 4096 || h > 4096 || fps < 1 || fps > 120 || main < 1 || blend < 0 || main + blend > 20000
                    || loopFrom < 0 || loopFrom >= main || rest < 0 || rest >= main) throw new IllegalStateException("bad header");
            int n = main + blend;
            off = new long[n];
            len = new int[n];
            for (int i = 0; i < n; i++) {
                off[i] = f.readInt() & 0xFFFFFFFFL;
                len[i] = f.readInt();
                if (len[i] <= 0 || len[i] > 8 * 1024 * 1024 || off[i] + len[i] > f.length()) throw new IllegalStateException("bad frame " + i);
            }
            file = f;
            picture = new NativeImage(w, h, false);
            tex = Pictures.keep(ID, "obi_film", picture, false);
            
            image = new ObiImages.Image(ID, w, h);
            alive = true;
            worker = new Thread(ObiFilm::decodeLoop, "OBI world film");
            worker.setDaemon(true);
            worker.start();
        } catch (Exception | LinkageError e) {
            OnyxCosmetics.LOG.warn("OBI: world film unavailable: {}", e.toString());
            close();
        }
    }

    /** Which stored picture belongs to this moment of the film. */
    static int index(float ms) {
        int i = Math.max(0, (int) (ms * fps / 1000f));
        if (i < main) return i;
        int loop = blend + (main - loopFrom), k = (i - main) % loop;
        return k < blend ? main + k : loopFrom + (k - blend);
    }

    private static byte[] read(int i) throws Exception {
        byte[] b = new byte[len[i]];
        synchronized (ObiFilm.class) {
            file.seek(off[i]);
            file.readFully(b);
        }
        return b;
    }

    private static void decodeLoop() {
        int done = -1;
        try {
            while (alive) {
                // a frame ahead, so the picture is ready when its moment comes
                int want = index(clockMs + 1000f / fps);
                if (shown < 0) want = 0;
                if (want != done && ready == null) {
                    BufferedImage img = ImageIO.read(new ByteArrayInputStream(read(want)));
                    if (img == null || img.getWidth() != w || img.getHeight() != h) throw new IllegalStateException("bad picture " + want);
                    int[] px = img.getRGB(0, 0, w, h, null, 0, w);
                    // ARGB → the texture's ABGR, opaque
                    for (int k = 0; k < px.length; k++) {
                        int c = px[k];
                        px[k] = 0xFF000000 | (c & 0x00FF00) | ((c >> 16) & 0xFF) | ((c & 0xFF) << 16);
                    }
                    readyIndex = want;
                    ready = px;
                    done = want;
                } else {
                    Thread.sleep(3);
                }
                long asked = firstAsk;
                if (shown < 0 && asked > 0 && System.currentTimeMillis() - asked > 4000) throw new IllegalStateException("first picture too slow");
            }
        } catch (Exception | LinkageError e) {
            OnyxCosmetics.LOG.warn("OBI: world film stopped: {}", e.toString());
            alive = false;
        }
    }

    /** Before drawing (render thread): tells the helper the time and puts its newest picture into the texture. */
    static void update(float ms) {
        clockMs = ms;
        if (firstAsk == 0) firstAsk = System.currentTimeMillis();
        int[] px = ready;
        if (px == null || tex == null) return;
        NativeImage img = picture;
        if (img != null) {
            MemoryUtil.memIntBuffer(img.getPointer(), w * h).put(px);
            img.writeToGpuTexture(com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder(), tex.texture());
            shown = readyIndex;
        }
        ready = null;
    }

    private static void close() {
        alive = false;
        image = null;
        if (file != null) {
            try { file.close(); } catch (Exception ignored) {}
            file = null;
        }
        if (tex != null) {
            Pictures.release(ID);
            picture.close();
            picture = null;
            tex = null;
        }
    }

    /** Read the file again on next use (dev tests). */
    static void reset() {
        close();
        tried = false;
        shown = readyIndex = -1;
        firstAsk = 0;
        ready = null;
        clockMs = 0f;
    }
}
