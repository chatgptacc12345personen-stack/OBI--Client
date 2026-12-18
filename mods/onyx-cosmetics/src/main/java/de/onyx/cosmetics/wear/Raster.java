package de.onyx.cosmetics.wear;

import org.joml.Matrix4f;

/** Draws cosmetics into a little picture without the game: for the cards of the wardrobe. */
public final class Raster {
    private final int w, h;
    public final int[] px;
    private final float[] z;
    private final float[] xs = new float[4], ys = new float[4], zs = new float[4];
    private int k;
    private Matrix4f cam;
    private float nx, ny, nz;
    private float minX, minY, maxX, maxY;
    private boolean measure;

    public Raster(int w, int h) {
        this.w = w;
        this.h = h;
        px = new int[w * h];
        z = new float[w * h];
        java.util.Arrays.fill(z, Float.MAX_VALUE);
    }

    /** Looks at a point in model space (blocks, y down), turned by yaw (180 = from behind) and pitch; scale in pixels per block. */
    public Raster look(float yaw, float pitch, float cx, float cy, float scale) {
        cam = new Matrix4f().translate(w / 2f, h / 2f, 0).scale(scale, scale, scale).rotateX((float) Math.toRadians(pitch)).rotateY((float) Math.toRadians(yaw)).translate(-cx, -cy, 0);
        return this;
    }

    /** Looks so that the thing fills the picture. */
    public Raster frame(Wear it, Wear.Now c, float yaw, float pitch, float margin) {
        cam = new Matrix4f().rotateX((float) Math.toRadians(pitch)).rotateY((float) Math.toRadians(yaw));
        minX = minY = Float.MAX_VALUE;
        maxX = maxY = -Float.MAX_VALUE;
        measure = true;
        draw(it, c);
        measure = false;
        if (maxX < minX) return look(yaw, pitch, 0, 0, 40);
        float s = Math.min((w - 2 * margin) / (maxX - minX), (h - 2 * margin) / (maxY - minY));
        cam = new Matrix4f().translate(w / 2f, h / 2f, 0).scale(s, s, s).translate(-(minX + maxX) / 2f, -(minY + maxY) / 2f, 0).mul(cam);
        return this;
    }

    public void draw(Wear it, Wear.Now c) {
        it.draw(c, false, this::corner);
        it.draw(c, true, this::corner);
    }

    /** A plain figure for scale. */
    public void dummy() {
        float[][] b = {{-4, -8, -4, 4, 0, 4, 0xC99A78}, {-4, 0, -2, 4, 12, 2, 0x4A5568}, {-8, 0, -2, -4, 12, 2, 0xB98A68}, {4, 0, -2, 8, 12, 2, 0xB98A68}, {-4, 12, -2, 0, 24, 2, 0x2F3646}, {0, 12, -2, 4, 24, 2, 0x2A3040},
            {-3, -5, -4.05f, -1, -4, -4, 0x22222A}, {1, -5, -4.05f, 3, -4, -4, 0x22222A}};
        for (float[] q : b) {
            float x0 = q[0] / 16, y0 = q[1] / 16, z0 = q[2] / 16, x1 = q[3] / 16, y1 = q[4] / 16, z1 = q[5] / 16;
            int c = 0xFF000000 | (int) q[6];
            for (int d = 0; d < 6; d++) for (int i = 0; i < 4; i++) {
                boolean a = i == 1 || i == 2, e = i > 1;
                float x = d == 0 ? x1 : d == 1 ? x0 : a ? x1 : x0, y = d == 2 ? y1 : d == 3 ? y0 : d < 2 ? (a ? y1 : y0) : e ? y1 : y0, zz = d == 4 ? z1 : d == 5 ? z0 : e ? z1 : z0;
                corner(x, y, zz, d == 0 ? 1 : d == 1 ? -1 : 0, d == 2 ? 1 : d == 3 ? -1 : 0, d == 4 ? 1 : d == 5 ? -1 : 0, c, false);
            }
        }
    }

    private void corner(float x, float y, float zz, float a, float b, float c, int argb, boolean glow) {
        float sx = cam.m00() * x + cam.m10() * y + cam.m20() * zz + cam.m30(), sy = cam.m01() * x + cam.m11() * y + cam.m21() * zz + cam.m31();
        if (measure) {
            minX = Math.min(minX, sx);
            maxX = Math.max(maxX, sx);
            minY = Math.min(minY, sy);
            maxY = Math.max(maxY, sy);
            return;
        }
        xs[k] = sx;
        ys[k] = sy;
        zs[k] = cam.m02() * x + cam.m12() * y + cam.m22() * zz + cam.m32();
        if (k == 0) {
            nx = cam.m00() * a + cam.m10() * b + cam.m20() * c;
            ny = cam.m01() * a + cam.m11() * b + cam.m21() * c;
            nz = cam.m02() * a + cam.m12() * b + cam.m22() * c;
        }
        if (++k < 4) return;
        k = 0;
        float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        float li = glow ? 1f : Math.min(1f, 0.55f + 0.5f * Math.max(0, (-nx * 0.35f - ny * 0.75f - nz * 0.55f) / l) + 0.12f * Math.abs(nz / l));
        tri(0, 1, 2, argb, li);
        tri(0, 2, 3, argb, li);
    }

    private void tri(int a, int b, int c, int argb, float li) {
        float ax = xs[a], ay = ys[a], bx = xs[b], by = ys[b], cx = xs[c], cy = ys[c], ar = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax);
        if (Math.abs(ar) < 1e-5f) return;
        int x0 = Math.max(0, (int) Math.floor(Math.min(ax, Math.min(bx, cx)))), x1 = Math.min(w - 1, (int) Math.ceil(Math.max(ax, Math.max(bx, cx))));
        int y0 = Math.max(0, (int) Math.floor(Math.min(ay, Math.min(by, cy)))), y1 = Math.min(h - 1, (int) Math.ceil(Math.max(ay, Math.max(by, cy))));
        int al = argb >>> 24, s = Art.shade(argb | 0xFF000000, li);
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
            float qx = x + 0.5f, qy = y + 0.5f;
            float u = ((bx - qx) * (cy - qy) - (by - qy) * (cx - qx)) / ar, v = ((cx - qx) * (ay - qy) - (cy - qy) * (ax - qx)) / ar, t = 1 - u - v;
            if (u < 0 || v < 0 || t < 0) continue;
            float d = u * zs[a] + v * zs[b] + t * zs[c];
            int n = y * w + x;
            if (d >= z[n]) continue;
            if (al >= 0xFE) {
                z[n] = d;
                px[n] = s;
            } else {
                int o = px[n], oa = o >>> 24, na = al + oa * (255 - al) / 255;
                if (na == 0) continue;
                int r = 0;
                for (int sh = 0; sh <= 16; sh += 8) r |= Math.min(255, ((s >> sh & 255) * al + (o >> sh & 255) * oa * (255 - al) / 255) / na) << sh;
                px[n] = na << 24 | r;
            }
        }
    }
}
