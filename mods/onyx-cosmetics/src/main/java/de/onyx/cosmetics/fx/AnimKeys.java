package de.onyx.cosmetics.fx;

import java.util.concurrent.ConcurrentHashMap;

/**
 * Keyframe tracks for swings and inspects, written as text so the launcher (and the Studio AI) can
 * send its own animations: "keys:at,x,y,z,rx,ry,rz,spin|at,…". The launcher checks the numbers and
 * makes every track start at rest (at 0) and end on a pose that looks like rest (at 1); between two
 * keys the pose eases in and out. The same math runs in the Studio preview (animPose.ts).
 * No Minecraft classes, so it can be unit-tested.
 */
public final class AnimKeys {
    private AnimKeys() {}

    public static final String PREFIX = "keys:";
    private static final int MAX_KEYS = 10;
    private static final ConcurrentHashMap<String, float[][]> CACHE = new ConcurrentHashMap<>();

    /** Parsed track (rows of at, x, y, z, rx, ry, rz, spin), or null when the text is not a valid track. */
    static float[][] parse(String text) {
        if (text == null || !text.startsWith(PREFIX) || text.length() > 600) return null;
        float[][] hit = CACHE.get(text);
        if (hit != null) return hit;
        String[] rows = text.substring(PREFIX.length()).split("\\|");
        if (rows.length < 2 || rows.length > MAX_KEYS) return null;
        float[][] keys = new float[rows.length][];
        float last = -1f;
        try {
            for (int i = 0; i < rows.length; i++) {
                String[] v = rows[i].split(",");
                if (v.length != 8) return null;
                float[] k = new float[8];
                for (int j = 0; j < 8; j++) {
                    k[j] = Float.parseFloat(v[j]);
                    if (!Float.isFinite(k[j])) return null;
                }
                if (k[0] <= last || k[0] < 0f || k[0] > 1f) return null;
                last = k[0];
                keys[i] = k;
            }
        } catch (NumberFormatException e) {
            return null;
        }
        if (keys[0][0] != 0f || keys[keys.length - 1][0] != 1f) return null;
        if (CACHE.size() > 64) CACHE.clear();
        CACHE.put(text, keys);
        return keys;
    }

    static float smooth(float t) {
        t = Math.max(0f, Math.min(1f, t));
        return t * t * (3f - 2f * t);
    }

    /** Pose of a parsed track at progress t (0..1). */
    static InspectAnim.Pose at(float[][] keys, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int i = 1;
        while (i < keys.length - 1 && t > keys[i][0]) i++;
        float[] a = keys[i - 1], b = keys[i];
        float k = smooth((t - a[0]) / (b[0] - a[0]));
        float[] o = new float[7];
        for (int j = 0; j < 7; j++) o[j] = a[j + 1] + (b[j + 1] - a[j + 1]) * k;
        return new InspectAnim.Pose(o[0], o[1], o[2], o[3], o[4], o[5], o[6]);
    }

    /** Pose of a "keys:" text at progress t; null when the text is not a valid track. */
    public static InspectAnim.Pose pose(String text, float t) {
        float[][] keys = parse(text);
        return keys == null ? null : at(keys, t);
    }
}
