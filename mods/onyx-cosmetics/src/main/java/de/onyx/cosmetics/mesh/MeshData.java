package de.onyx.cosmetics.mesh;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/**
 * A checked triangle mesh from the OBI Studio (no Minecraft classes, unit-testable).
 * v1: one mesh (3D swords). v2 (tool kit): plus an optional fake first-person hand and an idle
 * motion. Purely visual data; the launcher already checked it, this checks again.
 */
public final class MeshData {
    public static final int MAX_TRIANGLES = 40_000;

    public final float[] pos, nrm, uv;
    public final int[] idx;
    /** first-person arm, drawn only in first person; null = none */
    public final MeshData hand;
    /** the same arm for slim (3 px) skins; null = use {@link #hand} */
    public MeshData handSlim;
    /** true: the arm uvs point into the player's 64x64 skin (normal Minecraft arm), else into the atlas */
    public boolean handSkin;
    /** "none", "breathe" (slow float) or "pulse" (glow breathes) */
    public final String idle;
    public final boolean glow;
    /** point and unit axis (item space) the held model spins around in the fingers; null = none given */
    public float[] spinAt, spinAxis;

    private MeshData(float[] pos, float[] nrm, float[] uv, int[] idx, MeshData hand, String idle, boolean glow) {
        this.pos = pos;
        this.nrm = nrm;
        this.uv = uv;
        this.idx = idx;
        this.hand = hand;
        this.idle = idle;
        this.glow = glow;
    }

    public int triangles() {
        return idx.length / 3 + (hand == null ? 0 : hand.idx.length / 3) + (handSlim == null ? 0 : handSlim.idx.length / 3);
    }

    static float[] floats(JsonArray a) {
        float[] out = new float[a.size()];
        for (int i = 0; i < out.length; i++) {
            float f = a.get(i).getAsFloat();
            if (!Float.isFinite(f) || Math.abs(f) >= 64f) throw new IllegalArgumentException("bad number");
            out[i] = f;
        }
        return out;
    }

    private static MeshData part(JsonObject o, MeshData hand, String idle, boolean glow) {
        if (o == null || !o.has("pos") || !o.has("nrm") || !o.has("uv") || !o.has("idx")) throw new IllegalArgumentException("missing arrays");
        float[] pos = floats(o.getAsJsonArray("pos")), nrm = floats(o.getAsJsonArray("nrm")), uv = floats(o.getAsJsonArray("uv"));
        JsonArray ia = o.getAsJsonArray("idx");
        int n = pos.length / 3;
        if (pos.length == 0 || pos.length % 3 != 0 || nrm.length != pos.length || uv.length != n * 2 || ia.size() % 3 != 0 || ia.size() == 0 || ia.size() > 3 * MAX_TRIANGLES) {
            throw new IllegalArgumentException("inconsistent mesh");
        }
        int[] idx = new int[ia.size()];
        for (int i = 0; i < idx.length; i++) {
            idx[i] = ia.get(i).getAsInt();
            if (idx[i] < 0 || idx[i] >= n) throw new IllegalArgumentException("index out of range");
        }
        return new MeshData(pos, nrm, uv, idx, hand, idle, glow);
    }

    /** Reads and checks a mesh file; throws IllegalArgumentException (or a gson exception) if broken. */
    public static MeshData parse(JsonObject o) {
        boolean v2 = o.has("v") && o.get("v").getAsInt() == 2;
        boolean glow = o.has("glow") && o.get("glow").getAsBoolean();
        String idle = "none";
        MeshData hand = null;
        if (v2) {
            if (o.has("idle")) {
                String s = o.get("idle").getAsString();
                if (s.equals("breathe") || s.equals("pulse")) idle = s;
            }
            if (o.has("hand") && o.get("hand").isJsonObject()) hand = part(o.getAsJsonObject("hand"), null, "none", false);
        }
        MeshData m = part(o, hand, idle, glow);
        if (v2 && hand != null) {
            if (o.has("handSlim") && o.get("handSlim").isJsonObject()) m.handSlim = part(o.getAsJsonObject("handSlim"), null, "none", false);
            m.handSkin = o.has("handSkin") && o.get("handSkin").getAsBoolean();
        }
        if (v2 && o.has("spin") && o.get("spin").isJsonObject()) {
            JsonObject sp = o.getAsJsonObject("spin");
            try {
                float[] at = floats(sp.getAsJsonArray("at")), ax = floats(sp.getAsJsonArray("axis"));
                float l = (float) Math.sqrt(ax.length == 3 ? ax[0] * ax[0] + ax[1] * ax[1] + ax[2] * ax[2] : 0);
                if (at.length == 3 && l > 1e-4f) {
                    m.spinAt = at;
                    m.spinAxis = new float[]{ax[0] / l, ax[1] / l, ax[2] / l};
                }
            } catch (RuntimeException ignored) {
                // a broken pivot only means: no own spin
            }
        }
        if (m.triangles() > MAX_TRIANGLES * 2) throw new IllegalArgumentException("too many triangles");
        return m;
    }

    // ---------------------------------------------------------------- idle motion (first person)
    /** Slow up/down float in item units: ±0.012 over 3.2 s. Gentle on purpose (no motion sickness). */
    public static float breatheOffset(long ms) {
        return (float) (Math.sin((ms % 3200L) / 3200.0 * Math.PI * 2) * 0.012);
    }

    /** Glow strength 0.45..1 over 2.4 s for "pulse". */
    public static float pulse(long ms) {
        return (float) (0.725 + 0.275 * Math.sin((ms % 2400L) / 2400.0 * Math.PI * 2));
    }

    /** White with the given alpha (0..1) as ARGB, for the glow layer. */
    public static int whiteAlpha(float a) {
        int al = Math.max(0, Math.min(255, Math.round(a * 255f)));
        return (al << 24) | 0xFFFFFF;
    }
}
