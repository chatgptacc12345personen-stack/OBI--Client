package de.onyx.cosmetics.fx;

/** How see-through the piece of armour is that is being drawn right now (render thread only). */
public final class ArmorFade {
    private ArmorFade() {}

    public static float alpha = 1f;

    /** This colour (ARGB) with the piece's transparency. */
    public static int tint(int argb) {
        return Math.round((argb >>> 24) * alpha) << 24 | argb & 0xFFFFFF;
    }
}