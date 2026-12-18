package de.onyx.cosmetics.wear;

import java.util.Arrays;
import org.joml.Matrix4f;

/** Quads of a cosmetic in model pixels (y up). */
public final class Mesh {
    /** Receives one corner: place and normal, as the matrix put them. */
    public interface Sink {
        void corner(float x, float y, float z, float nx, float ny, float nz, int argb, boolean glow);
    }

    /** How a flat thing bends along x: where each column edge lies and how it is turned. */
    static final class Bend {
        final float[] x, z, c, s;

        /** angle(0..1) in radians along the length, 0 = straight to the side, positive = to the back. */
        Bend(Mesh m, double base, double curl) {
            int n = m.columns + 1;
            x = new float[n];
            z = new float[n];
            c = new float[n];
            s = new float[n];
            float px = m.x0, pz = 0;
            for (int i = 0; i < n; i++) {
                double a = base + curl * i / n;
                c[i] = (float) Math.cos(a);
                s[i] = (float) Math.sin(a);
                x[i] = px;
                z[i] = pz;
                px += c[i] * m.u;
                pz += s[i] * m.u;
            }
        }
    }

    final float x0, u;
    final int columns;
    private float[] p = new float[12 * 64];
    private int[] col = new int[64];
    private byte[] dir = new byte[64];
    private int n;

    Mesh(float x0, float u, int columns) {
        this.x0 = x0;
        this.u = u;
        this.columns = columns;
    }

    int quads() {
        return n;
    }

    void quad(int d, int color, float... v) {
        if (n == col.length) {
            p = Arrays.copyOf(p, p.length * 2);
            col = Arrays.copyOf(col, n * 2);
            dir = Arrays.copyOf(dir, n * 2);
        }
        System.arraycopy(v, 0, p, n * 12, 12);
        col[n] = color;
        dir[n++] = (byte) d;
    }

    /** Counted once: asked several times a frame. */
    private int solid = -1;

    boolean has(boolean glass) {
        if (solid < 0) {
            solid = 0;
            for (int i = 0; i < n; i++) if (col[i] >>> 24 >= 0xFE) solid++;
        }
        return glass ? solid < n : solid > 0;
    }

    private final float[] nm = new float[18];

    /**
     * glass = the see-through quads, otherwise the solid ones. M brings model pixels to where they are drawn;
     * flip mirrors to the other side; hue turns shining colours.
     */
    void emit(boolean glass, boolean flip, Bend b, float hue, float fade, Matrix4f M, Sink out) {
        float f = flip ? -1f : 1f;
        if (b == null) for (int d = 0; d < 6; d++) normal(M, d == 0 ? f : d == 1 ? -f : 0, d == 2 ? 1 : d == 3 ? -1 : 0, d == 4 ? 1 : d == 5 ? -1 : 0, d * 3);
        float m00 = M.m00(), m10 = M.m10(), m20 = M.m20(), m30 = M.m30(), m01 = M.m01(), m11 = M.m11(), m21 = M.m21(), m31 = M.m31(), m02 = M.m02(), m12 = M.m12(), m22 = M.m22(), m32 = M.m32();
        for (int q = 0; q < n; q++) {
            int argb = col[q], al = argb >>> 24, d = dir[q];
            if (al < 0xFE != glass) continue;
            boolean glow = al <= 0xFE;
            if (hue != 0f && glow) argb = Art.hue(argb, hue);
            if (al == 0xFE) argb |= 0xFF000000;
            if (glass && fade < 1f) argb = argb & 0xFFFFFF | Math.round(al * fade) << 24;
            for (int k = 0; k < 4; k++) {
                float x = p[q * 12 + k * 3], y = p[q * 12 + k * 3 + 1], z = p[q * 12 + k * 3 + 2];
                int o = d * 3;
                if (b != null) {
                    int i = Math.max(0, Math.min(columns, Math.round((x - x0) / u)));
                    float c = b.c[i], s = b.s[i];
                    if (k == 0) {
                        float nx = d == 0 ? 1 : d == 1 ? -1 : 0, nz = d == 4 ? 1 : d == 5 ? -1 : 0;
                        normal(M, f * (nx * c - nz * s), d == 2 ? 1 : d == 3 ? -1 : 0, nx * s + nz * c, 0);
                    }
                    o = 0;
                    x = b.x[i] - z * s;
                    z = b.z[i] + z * c;
                }
                x *= f;
                out.corner(m00 * x + m10 * y + m20 * z + m30, m01 * x + m11 * y + m21 * z + m31, m02 * x + m12 * y + m22 * z + m32, nm[o], nm[o + 1], nm[o + 2], argb, glow);
            }
        }
    }

    private void normal(Matrix4f M, float x, float y, float z, int o) {
        float a = M.m00() * x + M.m10() * y + M.m20() * z, b = M.m01() * x + M.m11() * y + M.m21() * z, c = M.m02() * x + M.m12() * y + M.m22() * z;
        float l = (float) Math.sqrt(a * a + b * b + c * c);
        if (l < 1e-6f) l = 1;
        nm[o] = a / l;
        nm[o + 1] = b / l;
        nm[o + 2] = c / l;
    }
}
