package de.onyx.cosmetics.fx;

/**
 * Block outline styles (color and brightness over time). Same math as outlineLook() in the launcher's
 * visuals.ts preview. No Minecraft classes, so it can be unit-tested.
 */
public final class OutlineFx {
    private OutlineFx() {}

    static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
        int g = Math.round(((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
        int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
        return (r << 16) | (g << 8) | bl;
    }

    /** Color at this time: "gradient" flows from color to color2 and back every 3 seconds. */
    public static int rgb(String style, int color, int color2, long timeMs) {
        if ("gradient".equals(style)) return mix(color, color2, 0.5f - 0.5f * (float) Math.cos((timeMs % 3000L) / 3000.0 * Math.PI * 2));
        return color & 0xFFFFFF;
    }

    /** Brightness factor 0..1: "heartbeat" beats twice per second and a half, "flicker" wavers like a torch. */
    public static float alpha(String style, long timeMs) {
        if ("heartbeat".equals(style)) {
            float t = (timeMs % 1400L) / 1400f;
            float beat = Math.max(bump(t, 0.06f), 0.7f * bump(t, 0.26f));
            return 0.45f + 0.55f * beat;
        }
        if ("flicker".equals(style)) {
            double s = timeMs / 1000.0;
            float n = (float) (0.5 * Math.sin(s * 7.3) + 0.3 * Math.sin(s * 13.1 + 1.7) + 0.2 * Math.sin(s * 23.9 + 0.4));
            return 0.72f + 0.28f * n;
        }
        return 1f;
    }

    /** Short smooth bump centred at c (width ~0.16 of the cycle). */
    static float bump(float t, float c) {
        float d = Math.abs(t - c) / 0.08f;
        return d >= 1f ? 0f : 1f - d * d * (3f - 2f * d);
    }
}
