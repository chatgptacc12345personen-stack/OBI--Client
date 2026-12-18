package de.onyx.cosmetics.wear;

/**
 * A small block of coloured cubes a cosmetic is painted into. Measured in model pixels (16 = one block):
 * x to the side, y up, z to the back of the player (the face looks to -z). Colours are ARGB; alpha 255 is
 * lit like everything else, {@link Art#glow} shines by itself, anything below is see-through and shines.
 * No Minecraft classes, so it can be drawn and tested without the game.
 */
final class Vox {
    /** Paints one cube: its middle in model pixels to a colour, 0 = leave it, ERASE = take it away. */
    interface F {
        int at(float x, float y, float z);
    }

    static final int ERASE = 0x00FFFFFF;

    final float x0, y0, z0, u;
    final int w, h, d;
    final int[] c;

    Vox(double x0, double y0, double z0, double x1, double y1, double z1, double u) {
        this.x0 = (float) x0;
        this.y0 = (float) y0;
        this.z0 = (float) z0;
        this.u = (float) u;
        w = (int) Math.round((x1 - x0) / u);
        h = (int) Math.round((y1 - y0) / u);
        d = Math.max(1, (int) Math.round((z1 - z0) / u));
        c = new int[w * h * d];
    }

    int get(int i, int j, int k) {
        return i < 0 || j < 0 || k < 0 || i >= w || j >= h || k >= d ? 0 : c[(k * h + j) * w + i];
    }

    Vox fill(F f) {
        int n = 0;
        for (int k = 0; k < d; k++) for (int j = 0; j < h; j++) for (int i = 0; i < w; i++, n++) {
            int v = f.at(x0 + (i + 0.5f) * u, y0 + (j + 0.5f) * u, z0 + (k + 0.5f) * u);
            if (v != 0) c[n] = v == ERASE ? 0 : v;
        }
        return this;
    }

    /** Colours again what is already there. */
    Vox tint(F f) {
        return fill((x, y, z) -> at(x, y, z) == 0 ? 0 : f.at(x, y, z));
    }

    int at(float x, float y, float z) {
        return get((int) Math.floor((x - x0) / u), (int) Math.floor((y - y0) / u), (int) Math.floor((z - z0) / u));
    }

    /** Copies the right half over to the left (x to -x). */
    Vox mirror() {
        for (int k = 0; k < d; k++) for (int j = 0; j < h; j++) for (int i = 0; i < w / 2; i++) c[(k * h + j) * w + i] = get(w - 1 - i, j, k);
        return this;
    }

    Vox box(double ax, double ay, double az, double bx, double by, double bz, int col) {
        return fill((x, y, z) -> x > ax && x < bx && y > ay && y < by && z > az && z < bz ? col : 0);
    }

    Vox ball(double cx, double cy, double cz, double rx, double ry, double rz, int col) {
        return fill((x, y, z) -> Art.ell(x - cx, y - cy, z - cz, rx, ry, rz) < 1 ? col : 0);
    }

    Vox ball(double cx, double cy, double cz, double r, int col) {
        return ball(cx, cy, cz, r, r, r, col);
    }

    /** Standing cylinder, or a cone when the radii differ. */
    Vox cyl(double cx, double cz, double ya, double yb, double ra, double rb, int col) {
        return fill((x, y, z) -> {
            if (y < ya || y > yb) return 0;
            double r = ra + (rb - ra) * (y - ya) / (yb - ya);
            return Math.hypot(x - cx, z - cz) < r ? col : 0;
        });
    }

    /** A thick line. */
    Vox rod(double ax, double ay, double az, double bx, double by, double bz, double ra, double rb, int col) {
        return fill((x, y, z) -> {
            double t = Art.along(x, y, z, ax, ay, az, bx, by, bz);
            double dx = x - ax - (bx - ax) * t, dy = y - ay - (by - ay) * t, dz = z - az - (bz - az) * t;
            double r = ra + (rb - ra) * t;
            return dx * dx + dy * dy + dz * dz < r * r ? col : 0;
        });
    }

    /** A lying ring. */
    Vox ring(double cx, double cy, double cz, double R, double r, int col) {
        return fill((x, y, z) -> Math.hypot(Math.hypot(x - cx, z - cz) - R, y - cy) < r ? col : 0);
    }

    private static boolean solid(int col) {
        return col >>> 24 >= 0xFE;
    }

    /** The outside of the cubes as quads; equal neighbours along y (or z) are one quad, never along x, so it can bend. */
    Mesh mesh() {
        Mesh m = new Mesh(x0, u, w);
        for (int dir = 0; dir < 6; dir++) {
            int dx = dir == 0 ? 1 : dir == 1 ? -1 : 0, dy = dir == 2 ? 1 : dir == 3 ? -1 : 0, dz = dir == 4 ? 1 : dir == 5 ? -1 : 0;
            boolean alongZ = dy != 0;
            int na = alongZ ? h : d, nb = alongZ ? d : h;
            for (int i = 0; i < w; i++) for (int a = 0; a < na; a++) for (int b = 0; b < nb; b++) {
                int col = face(i, a, b, alongZ, dx, dy, dz);
                if (col == 0) continue;
                int e = b + 1;
                while (e < nb && face(i, a, e, alongZ, dx, dy, dz) == col) e++;
                float xa = x0 + i * u, xb = xa + u, ya, yb, za, zb;
                if (alongZ) {
                    ya = y0 + a * u;
                    yb = ya + u;
                    za = z0 + b * u;
                    zb = z0 + e * u;
                } else {
                    ya = y0 + b * u;
                    yb = y0 + e * u;
                    za = z0 + a * u;
                    zb = za + u;
                }
                if (dx != 0) {
                    float x = dx > 0 ? xb : xa;
                    m.quad(dir, col, x, ya, za, x, yb, za, x, yb, zb, x, ya, zb);
                } else if (dy != 0) {
                    float y = dy > 0 ? yb : ya;
                    m.quad(dir, col, xa, y, za, xb, y, za, xb, y, zb, xa, y, zb);
                } else {
                    float z = dz > 0 ? zb : za;
                    m.quad(dir, col, xa, ya, z, xb, ya, z, xb, yb, z, xa, yb, z);
                }
                b = e - 1;
            }
        }
        return m;
    }

    private int face(int i, int a, int b, boolean alongZ, int dx, int dy, int dz) {
        int j = alongZ ? a : b, k = alongZ ? b : a, col = get(i, j, k);
        if (col == 0) return 0;
        int n = get(i + dx, j + dy, k + dz);
        return n == 0 || solid(col) && !solid(n) ? col : 0;
    }
}
