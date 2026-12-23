package de.onyx.cosmetics.fx;

/** The numbers behind the zoom, without Minecraft classes. Zoom is how many times bigger things look, 1 = as always. */
public final class ZoomMath {
    private ZoomMath() {}

    public static final float MIN = 1.5f, MAX = 10f, NORMAL = 4f;
    /** One notch of the mouse wheel. */
    static final double NOTCH = 1.2;
    /** Seconds after which about two thirds of the way are done; the whole way takes roughly 0.3 s. */
    static final double TAU = 0.045;
    /** Closer than this (0.2 %) counts as there, so the way back ends at exactly 1. */
    static final double NEAR = 0.002;

    /** A strength within the limits; anything that is not a number becomes the normal one. */
    public static float strength(float v) {
        return Float.isFinite(v) ? Math.max(MIN, Math.min(MAX, v)) : NORMAL;
    }

    /** 0..1; anything that is not a number becomes the fallback. */
    public static float share(float v, float fallback) {
        return Float.isFinite(v) ? Math.max(0f, Math.min(1f, v)) : fallback;
    }

    /** The zoom after this many seconds on the way to the target. By time, so equally fast at every frame rate. */
    public static float approach(float zoom, float target, double seconds) {
        if (zoom == target) return target;
        double left = Math.log(zoom / (double) target) * Math.exp(-Math.max(0, seconds) / TAU);
        return Math.abs(left) < NEAR ? target : (float) (target * Math.exp(left));
    }

    /** Field of view in degrees that makes everything look zoom times as big. */
    public static float fov(float fov, float zoom) {
        if (zoom == 1f) return fov;
        return (float) Math.toDegrees(2 * Math.atan(Math.tan(Math.toRadians(fov) / 2) / zoom));
    }

    /** Factor for mouse movement: slow 0 = as always, 1 = slowed as much as the picture is enlarged. */
    public static double mouse(float zoom, float slow) {
        return zoom == 1f || slow == 0f ? 1 : Math.pow(zoom, -slow);
    }

    /** The strength after turning the mouse wheel; up zooms in. */
    public static float wheel(float level, double notches) {
        return Double.isFinite(notches) ? strength((float) (level * Math.pow(NOTCH, Math.max(-20, Math.min(20, notches))))) : level;
    }
}
