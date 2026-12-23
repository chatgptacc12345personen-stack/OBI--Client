package de.onyx.cosmetics.fx;

/** The numbers behind the item size sliders, without Minecraft classes so they can be tested. */
public final class ItemSize {
    private ItemSize() {}

    public static final float MIN = 0.25f, MAX = 2f, NORMAL = 1f;

    /** Keeps a size inside 25 to 200 %; anything that is no number becomes 100 %. */
    public static float clamp(float size) {
        return Float.isFinite(size) ? Math.max(MIN, Math.min(MAX, size)) : NORMAL;
    }

    /** What to multiply an item with: exactly 1 when it is switched off. */
    public static float factor(boolean on, boolean area, float size) {
        return on && area ? size : NORMAL;
    }
}
