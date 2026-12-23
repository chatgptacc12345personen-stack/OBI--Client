package de.onyx.cosmetics.wear;

import de.onyx.cosmetics.fx.WingMotion;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import org.joml.Matrix4f;

/**
 * One thing to wear: a list of painted parts with their movement. Draws itself into any {@link Mesh.Sink},
 * in Minecraft's player model space (blocks, y down, face to -z). No Minecraft classes.
 */
public final class Wear {
    /** Where something hangs. */
    public enum Slot {
        SET("Outfits", "Outfits"), WINGS("Flügel", "Wings"), HALO("Heiligenschein", "Halo"), HAT("Kopf", "Head"), FACE("Gesicht", "Face"), NECK("Hals", "Neck"), CAPE("Umhang", "Cape"),
        BACK("Rücken", "Back"), SHOULDER("Schultern", "Shoulders"), HANDS("Hände", "Hands"), FEET("Schuhe", "Shoes"), PET("Begleiter", "Pet"), AURA("Aura", "Aura");

        public final String de, en;

        Slot(String de, String en) {
            this.de = de;
            this.en = en;
        }
    }

    /** What moves right now. t in seconds, run 0..1 = how fast he walks, air = in the air or gliding,
     *  flap = how far the wings have beaten (radians, {@link WingMotion}). */
    public record Now(float t, float run, float air, double flap, Matrix4f head, Matrix4f body, Matrix4f armL, Matrix4f armR, Matrix4f legL, Matrix4f legR) {
        /** Wings beating as they do while standing. */
        public Now(float t, float run, float air, Matrix4f head, Matrix4f body, Matrix4f armL, Matrix4f armR, Matrix4f legL, Matrix4f legR) {
            this(t, run, air, t * WingMotion.IDLE, head, body, armL, armR, legL, legR);
        }

        /** Standing still with hanging arms. */
        public Now(float t, float run, float air, Matrix4f head, Matrix4f body) {
            this(t, run, air, head, body, off(5f, 2f), off(-5f, 2f), off(1.9f, 12f), off(-1.9f, 12f));
        }

        private static Matrix4f off(float x, float y) {
            return new Matrix4f().translation(x / 16f, y / 16f, 0f);
        }
    }

    /** ARMS and LEGS are painted for the left side and drawn on both. */
    enum At { HEAD, BODY, FEET, ARMS, LEGS }

    /** Puts copy i in its place (model pixels, y up). */
    interface Anim {
        void at(Matrix4f m, Now c, int i);
    }

    static final class Part {
        final At at;
        private final Supplier<Vox> src;
        private Mesh mesh;
        int n = 1;
        boolean both;
        float spinHue;
        Anim anim;
        BiFunction<Now, Mesh, Mesh.Bend> bend;
        BiFunction<Now, Integer, Float> fade;

        Part(At at, Supplier<Vox> src) {
            this.at = at;
            this.src = src;
        }

        Part anim(Anim a) {
            anim = a;
            return this;
        }

        Part copies(int n) {
            this.n = n;
            return this;
        }

        /** Also mirrored on the other side. */
        Part both() {
            both = true;
            return this;
        }

        /** Shining colours run through the rainbow. */
        Part hue(float perSecond) {
            spinHue = perSecond;
            return this;
        }

        Part fade(BiFunction<Now, Integer, Float> f) {
            fade = f;
            return this;
        }

        Mesh mesh() {
            if (mesh == null) mesh = src.get().mesh();
            return mesh;
        }

        private static final float PX = 1 / 16f;
        private final Matrix4f M = new Matrix4f();

        void draw(Now c, boolean glass, Mesh.Sink out) {
            Mesh me = mesh();
            if (!me.has(glass)) return;
            Mesh.Bend b = bend == null ? null : bend.apply(c, me);
            float h = spinHue == 0 ? 0f : (c.t * spinHue) % 1f;
            boolean limb = at == At.ARMS || at == At.LEGS;
            for (int k = 0; k < (limb ? 2 * n : n); k++) {
                int i = k % n;
                boolean right = k >= n;
                float f = fade == null ? 1f : fade.apply(c, i);
                if (f <= 0.02f) continue;
                if (at == At.HEAD) M.set(c.head);
                else if (at == At.BODY) M.set(c.body);
                else if (at == At.ARMS) M.set(right ? c.armR : c.armL);
                else if (at == At.LEGS) M.set(right ? c.legR : c.legL);
                else M.translation(0f, 1.5f, 0f);
                M.scale(right ? -PX : PX, -PX, PX);
                if (anim != null) anim.at(M, c, i);
                me.emit(glass, false, b, h, f, M, out);
                if (both) me.emit(glass, true, b, h, f, M, out);
            }
        }
    }

    public final String id, de, en;
    public final Slot slot;
    private final Supplier<List<Part>> build;
    private List<Part> parts;

    Wear(Slot slot, String id, String de, String en, Supplier<List<Part>> build) {
        this.slot = slot;
        this.id = id;
        this.de = de;
        this.en = en;
        this.build = build;
    }

    private String[] what = {};
    private List<Wear> pieces;

    /** A whole outfit; what = "SLOT/id" of everything that belongs to it. */
    static Wear set(String id, String de, String en, String... what) {
        Wear[] me = new Wear[1];
        me[0] = new Wear(Slot.SET, id, de, en, () -> me[0].pieces().stream().flatMap(w -> w.parts().stream()).toList());
        me[0].what = what;
        return me[0];
    }

    /** What an outfit puts on (nothing for a single thing). */
    public List<Wear> pieces() {
        if (pieces == null) pieces = java.util.Arrays.stream(what).map(w -> {
            Wear it = Wardrobe.get(Slot.valueOf(w.substring(0, w.indexOf('/'))), w.substring(w.indexOf('/') + 1));
            if (it == null) throw new IllegalStateException("outfit " + id + ": no " + w);
            return it;
        }).toList();
        return pieces;
    }

    private List<Part> parts() {
        if (parts == null) parts = build.get();
        return parts;
    }

    public boolean has(boolean glass) {
        for (Part p : parts()) if (p.mesh().has(glass)) return true;
        return false;
    }

    public void draw(Now c, boolean glass, Mesh.Sink out) {
        for (Part p : parts()) p.draw(c, glass, out);
    }

    public int quads() {
        int n = 0;
        for (Part p : parts()) n += p.mesh().quads() * p.n * (p.both || p.at == At.ARMS || p.at == At.LEGS ? 2 : 1);
        return n;
    }
}
