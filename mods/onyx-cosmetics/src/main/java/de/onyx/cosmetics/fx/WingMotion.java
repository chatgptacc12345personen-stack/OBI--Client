package de.onyx.cosmetics.fx;

/**
 * How one player's wardrobe wings beat: the beat is summed up over real time, so walking off or jumping only
 * changes how fast it goes on, never where it is. The same at every frame rate; drawing a player twice in one
 * frame (world and inventory, shadows) changes nothing. No Minecraft classes, so it can be unit-tested.
 */
public final class WingMotion {
    /** Speed of the beat in radians per second: standing, what running adds, what flying adds. */
    public static final double IDLE = 1.7, RUN = 2.2, AIR = 5;
    /** How fast it follows (per second): walking (old versions tell it only 20 times a second), ground and air. */
    private static final double RUN_EASE = 20, AIR_EASE = 7.7;
    /** After a pause (not drawn, game stuck) it goes on as if only this much time had passed (seconds). */
    private static final double MAX_STEP = 0.25;

    private long last;
    private boolean started;
    private double phase, run, air;

    /** ms: a running clock, toRun 0..1 = how fast he walks, flies = in the air or gliding. */
    public void step(long ms, float toRun, boolean flies) {
        double r = Math.max(0, Math.min(1, toRun)), a = flies ? 1 : 0;
        if (!started) {
            started = true;
            run = r;
            air = a;
            last = ms;
            return;
        }
        double dt = Math.max(0, Math.min(MAX_STEP, (ms - last) / 1000.0));
        last = ms;
        double kr = 1 - Math.exp(-dt * RUN_EASE), ka = 1 - Math.exp(-dt * AIR_EASE);
        // the exact sum over the eased values, so long and short frames end at the same place
        phase += dt * (IDLE + RUN * r + AIR * a) + RUN * (run - r) * kr / RUN_EASE + AIR * (air - a) * ka / AIR_EASE;
        run += (r - run) * kr;
        air += (a - air) * ka;
    }

    public double phase() {
        return phase;
    }

    public float run() {
        return (float) run;
    }

    public float air() {
        return (float) air;
    }
}
