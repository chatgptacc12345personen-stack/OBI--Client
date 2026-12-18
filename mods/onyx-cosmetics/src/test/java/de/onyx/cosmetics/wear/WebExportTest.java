package de.onyx.cosmetics.wear;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPOutputStream;
import javax.imageio.ImageIO;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

/**
 * For the website (OBI_WEB = folder to write): a picture of everything to wear and its moving 3D model.
 * Model file (gzip, little endian): int quads, int solidQuads, byte frames, byte colorFrames, byte mode (0 still,
 * 1 back and forth, 2 forward), byte 0, float seconds per frame; per quad byte onHead; per color frame and quad
 * rgba (solid: alpha 254 = shines); per frame and corner short x, y, z (1/2048 block; after the first frame
 * what was added to the frame before).
 */
class WebExportTest {
    private static final float PX = 1 / 16f;

    private static final class Frame {
        final List<float[]> solid = new ArrayList<>(), glass = new ArrayList<>(); // 12 floats, argb bits, head
    }

    private static final class Take implements Mesh.Sink {
        List<float[]> to;
        float head, fade;
        private float[] q;
        private int k;

        @Override
        public void corner(float x, float y, float z, float nx, float ny, float nz, int argb, boolean glow) {
            if (k == 0) q = new float[14];
            q[k * 3] = x;
            q[k * 3 + 1] = y;
            q[k * 3 + 2] = z;
            if (++k < 4) return;
            k = 0;
            int a = argb >>> 24;
            if (a == 255 && glow) a = 254;
            q[12] = Float.intBitsToFloat(0);
            q[13] = head;
            int c = a << 24 | argb & 0xFFFFFF;
            float[] full = java.util.Arrays.copyOf(q, 16);
            full[14] = c >>> 16 & 0xFFFF;
            full[15] = c & 0xFFFF;
            to.add(full);
        }
    }

    @SuppressWarnings("unchecked")
    private static List<Wear.Part> parts(Wear w) throws ReflectiveOperationException {
        var m = Wear.class.getDeclaredMethod("parts");
        m.setAccessible(true);
        return (List<Wear.Part>) m.invoke(w);
    }

    /** Like Wear.Part.draw, but what is faded out stays in the list, so every frame has the same corners. */
    private static Frame frame(Wear w, float t) throws ReflectiveOperationException {
        Wear.Now c = new Wear.Now(t, 0f, 0f, new Matrix4f(), new Matrix4f());
        Frame f = new Frame();
        Take out = new Take();
        Matrix4f m = new Matrix4f();
        for (int g = 0; g < 2; g++) {
            boolean glass = g == 1;
            out.to = glass ? f.glass : f.solid;
            for (Wear.Part p : parts(w)) {
                Mesh me = p.mesh();
                if (!me.has(glass)) continue;
                Mesh.Bend b = p.bend == null ? null : p.bend.apply(c, me);
                float h = p.spinHue == 0 ? 0f : (t * p.spinHue) % 1f;
                boolean limb = p.at == Wear.At.ARMS || p.at == Wear.At.LEGS;
                out.head = p.at == Wear.At.HEAD ? 1 : 0;
                for (int k = 0; k < (limb ? 2 * p.n : p.n); k++) {
                    int i = k % p.n;
                    boolean right = k >= p.n;
                    float fade = p.fade == null ? 1f : Math.max(0f, p.fade.apply(c, i));
                    if (p.at == Wear.At.HEAD) m.set(c.head());
                    else if (p.at == Wear.At.BODY) m.set(c.body());
                    else if (p.at == Wear.At.ARMS) m.set(right ? c.armR() : c.armL());
                    else if (p.at == Wear.At.LEGS) m.set(right ? c.legR() : c.legL());
                    else m.translation(0f, 1.5f, 0f);
                    m.scale(right ? -PX : PX, -PX, PX);
                    if (p.anim != null) p.anim.at(m, c, i);
                    // a faded out solid thing: nothing left of it
                    if (!glass && fade <= 0.02f) m.scale(0f);
                    me.emit(glass, false, b, h, fade, m, out);
                    if (p.both) me.emit(glass, true, b, h, fade, m, out);
                }
            }
        }
        return f;
    }

    private static byte[] model(Wear w) throws ReflectiveOperationException, IOException {
        boolean forward = w.slot == Wear.Slot.AURA || w.slot == Wear.Slot.HALO || w.slot == Wear.Slot.PET;
        int n = forward ? 18 : 8;
        float dt = forward ? 0.28f : 0.3f;
        List<Frame> fs = new ArrayList<>();
        for (int i = 0; i < n; i++) fs.add(frame(w, 2.6f + i * dt));
        Frame a = fs.get(0);
        int solid = a.solid.size(), quads = solid + a.glass.size();
        boolean moves = false, shines = false;
        for (Frame f : fs) {
            if (f.solid.size() != solid || f.glass.size() != a.glass.size()) throw new IllegalStateException(w.id);
            for (int q = 0; q < quads; q++) {
                float[] x = q < solid ? a.solid.get(q) : a.glass.get(q - solid), y = q < solid ? f.solid.get(q) : f.glass.get(q - solid);
                for (int k = 0; k < 12; k++) moves |= Math.abs(x[k] - y[k]) > 0.002f;
                shines |= x[14] != y[14] || x[15] != y[15];
            }
        }
        int frames = moves || shines ? n : 1, colors = shines ? n : 1;
        ByteBuffer b = ByteBuffer.allocate(16 + quads + colors * quads * 4 + frames * quads * 24).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(quads).putInt(solid).put((byte) frames).put((byte) colors).put((byte) (frames == 1 ? 0 : forward ? 2 : 1)).put((byte) 0).putFloat(dt);
        for (int q = 0; q < quads; q++) b.put((byte) (q < solid ? a.solid.get(q) : a.glass.get(q - solid))[13]);
        for (int f = 0; f < colors; f++) for (int q = 0; q < quads; q++) {
            float[] x = q < solid ? fs.get(f).solid.get(q) : fs.get(f).glass.get(q - solid);
            int c = (int) x[14] << 16 | (int) x[15];
            b.put((byte) (c >> 16)).put((byte) (c >> 8)).put((byte) c).put((byte) (c >>> 24));
        }
        int[] last = new int[quads * 12];
        for (int f = 0; f < frames; f++) for (int q = 0; q < quads; q++) {
            float[] x = q < solid ? fs.get(f).solid.get(q) : fs.get(f).glass.get(q - solid);
            for (int k = 0; k < 12; k++) {
                int v = Math.round(x[k] * 2048f);
                b.putShort((short) (v - last[q * 12 + k]));
                last[q * 12 + k] = v;
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (GZIPOutputStream z = new GZIPOutputStream(out)) {
            z.write(b.array());
        }
        return out.toByteArray();
    }

    /** The same picture the game paints for its cards (Outfit.picture), twice as big. */
    private static BufferedImage picture(Wear w) {
        Wear.Now c = new Wear.Now(2.6f, 0f, 0f, new Matrix4f(), new Matrix4f());
        int pw = 464, ph = 368, s = 2;
        Raster r = new Raster(pw * s, ph * s);
        boolean back = w.slot == Wear.Slot.WINGS || w.slot == Wear.Slot.CAPE || w.slot == Wear.Slot.BACK;
        switch (w.slot) {
            case SHOULDER -> r.look(25, -14, 0, 0.12f, 250 * s);
            case HANDS -> r.look(25, -10, 0, 0.5f, 250 * s);
            case SET -> r.look(25, -14, 0, 0.45f, 124 * s);
            case AURA -> r.look(25, -14, 0, 0.45f, 158 * s);
            default -> r.frame(w, c, back ? 205 : 28, w.slot == Wear.Slot.HALO ? -22 : -12, 28 * s);
        }
        if (w.slot == Wear.Slot.SHOULDER || w.slot == Wear.Slot.HANDS || w.slot == Wear.Slot.SET || w.slot == Wear.Slot.AURA) r.dummy();
        r.draw(w, c);
        BufferedImage img = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < ph; y++) for (int x = 0; x < pw; x++) {
            int a = 0, red = 0, green = 0, blue = 0;
            for (int k = 0; k < s * s; k++) {
                int p = r.px[(y * s + k / s) * pw * s + x * s + k % s], q = p >>> 24;
                a += q;
                red += (p >> 16 & 255) * q;
                green += (p >> 8 & 255) * q;
                blue += (p & 255) * q;
            }
            if (a > 0) img.setRGB(x, y, (a / (s * s)) << 24 | (red / a) << 16 | (green / a) << 8 | blue / a);
        }
        return img;
    }

    @Test
    void export() throws Exception {
        String to = System.getenv("OBI_WEB");
        if (to == null) return;
        Path pics = Files.createDirectories(Path.of(to, "pics")), models = Files.createDirectories(Path.of(to, "models"));
        StringBuilder names = new StringBuilder();
        for (Wear.Slot s : Wear.Slot.values()) for (Wear w : Wardrobe.of(s)) {
            String file = (s + "-" + w.id).toLowerCase(java.util.Locale.ROOT);
            names.append(s).append('\t').append(w.id).append('\t').append(w.de).append('\t').append(w.en).append('\t');
            for (Wear p : s == Wear.Slot.SET ? w.pieces() : List.<Wear>of()) names.append(p.slot).append('/').append(p.id).append(' ');
            names.append('\n');
            ImageIO.write(picture(w), "png", pics.resolve(file + ".png").toFile());
            if (s != Wear.Slot.SET) Files.write(models.resolve(file + ".bin"), model(w));
        }
        Files.writeString(Path.of(to, "names.tsv"), names);
    }
}
