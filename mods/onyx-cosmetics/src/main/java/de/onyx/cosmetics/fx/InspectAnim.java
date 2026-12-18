package de.onyx.cosmetics.fx;

/**
 * Inspect animation for the item in your main hand (first person only): on a key press the arm lifts
 * the item, and the item itself turns in the fingers (spin), so the arm never twists. Styles:
 * "fingerspin" (karambit: two fast turns around the finger in the ring), "flip" (toss and catch),
 * "spin" (one turn), "show"/"karambit" (lift, show both sides, one twirl), "toss" (knives: thrown up
 * with two flips, caught with a dip), "heft" (heavy tools: onto the shoulder, look at the head, twirl),
 * "edge" (long blades: run the eye along the edge, then the other side), "raise" (blade held upright, both sides shown), "twirl" (fast triple spin, caught with a dip), or an own track
 * ("keys:…", see AnimKeys) that the Studio AI made.
 * Own keyframes (OBI design). Purely visual: attacks, cooldown and hit box are not touched; any swing
 * or item switch stops it at once. No Minecraft classes, so the poses can be unit-tested.
 */
public final class InspectAnim {
    /** Length at speed 1. */
    public static final long BASE_MS = 2400;

    /**
     * x, y, z offset (blocks, camera space) and rotations around x, y, z in degrees for arm and item;
     * spin = degrees the item alone turns around its own pivot (ring or grip) in the fingers.
     */
    public record Pose(float x, float y, float z, float rx, float ry, float rz, float spin) {
        public static final Pose REST = new Pose(0, 0, 0, 0, 0, 0, 0);

        public Pose(float x, float y, float z, float rx, float ry, float rz) {
            this(x, y, z, rx, ry, rz, 0f);
        }

        Pose lerp(Pose b, float t) {
            return new Pose(x + (b.x - x) * t, y + (b.y - y) * t, z + (b.z - z) * t,
                    rx + (b.rx - rx) * t, ry + (b.ry - ry) * t, rz + (b.rz - rz) * t, spin + (b.spin - spin) * t);
        }
    }

    private record Key(float at, Pose pose) {}

    // Every track starts at rest and ends on a pose that looks like rest (full turns only).
    private static final Key[] SHOW = {
            new Key(0f, Pose.REST),
            new Key(0.14f, new Pose(-0.10f, 0.10f, 0.04f, -12f, 18f, 12f, 0f)),     // lift towards the middle
            new Key(0.34f, new Pose(-0.16f, 0.13f, 0.05f, -8f, 62f, 18f, 0f)),      // show the flat side
            new Key(0.56f, new Pose(-0.16f, 0.15f, 0.05f, -8f, 62f, 18f, 360f)),    // full twirl in the fingers
            new Key(0.76f, new Pose(-0.12f, 0.11f, 0.03f, -4f, -40f, 10f, 360f)),   // turn to the other side
            new Key(1f, new Pose(0f, 0f, 0f, 0f, 0f, 0f, 360f)),
    };
    /** Karambit: index finger in the ring, the knife whips around it twice, then a short look. */
    private static final Key[] FINGERSPIN = {
            new Key(0f, Pose.REST),
            new Key(0.10f, new Pose(-0.20f, 0.20f, 0.02f, -14f, 30f, 10f, -20f)),   // lift into view, small wind-up
            new Key(0.50f, new Pose(-0.22f, 0.24f, 0.02f, -16f, 36f, 14f, 720f)),   // two turns around the finger
            new Key(0.62f, new Pose(-0.20f, 0.21f, 0.04f, -10f, 62f, 18f, 720f)),   // catch, show the flat
            new Key(0.82f, new Pose(-0.18f, 0.20f, 0.04f, -12f, 40f, 14f, 360f)),   // whip one turn back
            new Key(1f, new Pose(0f, 0f, 0f, 0f, 0f, 0f, 360f)),
    };
    private static final Key[] FLIP = {
            new Key(0f, Pose.REST),
            new Key(0.18f, new Pose(-0.10f, 0.04f, 0.02f, 10f, 25f, 6f, 0f)),       // wind up
            new Key(0.45f, new Pose(-0.21f, 0.27f, 0.02f, -14f, 36f, 12f, -200f)),  // toss: the item flips up
            new Key(0.62f, new Pose(-0.20f, 0.21f, 0.03f, -10f, 40f, 10f, -360f)),  // catch
            new Key(0.82f, new Pose(-0.19f, 0.19f, 0.04f, -8f, 62f, 16f, -360f)),   // short look
            new Key(1f, new Pose(0f, 0f, 0f, 0f, 0f, 0f, -360f)),
    };
    private static final Key[] SPIN = {
            new Key(0f, Pose.REST),
            new Key(0.2f, new Pose(-0.12f, 0.10f, 0.02f, -10f, 20f, 8f, 0f)),
            new Key(0.75f, new Pose(-0.12f, 0.10f, 0.02f, -10f, 20f, 8f, 360f)),    // one turn in the fingers
            new Key(1f, new Pose(0f, 0f, 0f, 0f, 0f, 0f, 360f)),
    };

    // built-in tracks in the same text format as the AI's own ones (twins in animPose.ts)
    public static final String TOSS = "keys:0,0,0,0,0,0,0,0|0.08,-0.04,-0.06,0.02,16,8,4,0|0.2,-0.14,0.3,0,-20,22,8,-360|0.34,-0.18,0.42,0,-24,28,10,-720|0.48,-0.18,0.18,0.02,-12,30,10,-1080|0.54,-0.17,0.1,0.04,6,32,12,-1080|0.6,-0.17,0.14,0.03,-4,32,12,-1080|0.74,-0.2,0.16,0.05,-10,68,18,-1080|0.86,-0.18,0.15,0.05,-8,-36,12,-1080|1,0,0,0,0,0,0,-1080";
    public static final String HEFT = "keys:0,0,0,0,0,0,0,0|0.16,-0.1,0.08,0.06,-34,22,18,0|0.3,-0.12,0.1,0.06,-40,26,22,0|0.5,-0.18,0.06,0.02,-10,80,14,0|0.62,-0.18,0.07,0.02,-12,86,14,0|0.8,-0.1,0.04,0.02,6,-24,6,360|1,0,0,0,0,0,0,360";
    public static final String EDGE = "keys:0,0,0,0,0,0,0,0|0.08,-0.03,-0.04,0.02,8,0,0,0|0.2,-0.14,0.1,0.02,-8,34,32,0|0.38,-0.2,0.12,-0.04,-10,72,42,0|0.52,-0.22,0.13,-0.06,-12,76,44,0|0.66,-0.16,0.12,0,-6,-32,24,0|0.8,-0.12,0.1,0.02,-4,-38,20,0|0.9,-0.04,0.02,0.01,2,-6,4,0|1,0,0,0,0,0,0,0";
    public static final String RAISE = "keys:0,0,0,0,0,0,0,0|0.08,-0.04,-0.04,0.02,10,0,4,0|0.2,-0.16,0.2,0.02,-38,12,-8,0|0.34,-0.18,0.22,0,-44,62,-10,0|0.48,-0.18,0.22,0,-44,62,-10,0|0.62,-0.18,0.22,0,-40,-52,-6,0|0.72,-0.18,0.22,0,-40,-52,-6,0|0.86,-0.14,0.14,0.02,-24,10,0,-360|0.93,-0.04,0.02,0.01,-6,2,0,-360|1,0,0,0,0,0,0,-360";
    public static final String TWIRL = "keys:0,0,0,0,0,0,0,0|0.08,-0.06,-0.03,0.02,12,10,6,0|0.2,-0.16,0.12,0.02,-20,40,30,-180|0.34,-0.18,0.16,0.02,-24,50,36,-540|0.46,-0.18,0.16,0.02,-24,50,36,-900|0.54,-0.16,0.06,0.04,4,30,14,-1080|0.6,-0.16,0.09,0.03,-6,32,14,-1080|0.76,-0.14,0.1,0.03,-10,58,16,-1080|1,0,0,0,0,0,0,-1080";

    private long start = -1, length = BASE_MS;
    private String style = "show";

    /** How long an interrupted show takes to glide back (milliseconds). */
    public static final float RELEASE_MS = 120f;
    private Pose from;
    private long fromAt;

    public void start(long now, String style, float speed) {
        Pose cur = pose(now);
        if (cur != null) { from = cur; fromAt = now; } // started again mid-show: no jump back to rest
        this.style = style;
        this.length = Math.max(400, Math.round(BASE_MS / Math.max(0.5f, Math.min(2f, speed))));
        this.start = now;
    }

    /** Ends at once (no world, effect turned off). */
    public void stop() {
        start = -1;
        from = null;
    }

    /** Ends, but glides back to rest within RELEASE_MS instead of snapping (a swing, another item). */
    public void release(long now) {
        Pose cur = pose(now);
        start = -1;
        if (cur != null) { from = cur; fromAt = now; }
    }

    public boolean active(long now) {
        if (start < 0) return false;
        if (now - start >= length) start = -1;
        return start >= 0;
    }

    /** Current pose, or null when not inspecting. */
    public Pose pose(long now) {
        Pose cur = active(now) ? pose(style, (now - start) / (float) length) : null;
        if (from != null) {
            float k = (now - fromAt) / RELEASE_MS;
            if (k >= 1f || k < 0f) from = null;
            else return ToolSwing.mix(from, cur != null ? cur : Pose.REST, smooth(k));
        }
        return cur;
    }

    static float smooth(float t) {
        return t * t * (3f - 2f * t);
    }

    /** Pose of a style at progress t (0..1). Unknown styles fall back to "show". */
    public static Pose pose(String style, float t) {
        if (style != null && style.startsWith(AnimKeys.PREFIX)) {
            Pose own = AnimKeys.pose(style, t);
            if (own != null) return own;
            style = "show";
        }
        switch (style == null ? "" : style) {
            case "toss": return AnimKeys.pose(TOSS, t);
            case "heft": return AnimKeys.pose(HEFT, t);
            case "edge": return AnimKeys.pose(EDGE, t);
            case "raise": return AnimKeys.pose(RAISE, t);
            case "twirl": return AnimKeys.pose(TWIRL, t);
            default: break;
        }
        Key[] keys = switch (style == null ? "show" : style) {
            case "flip" -> FLIP;
            case "spin" -> SPIN;
            case "fingerspin" -> FINGERSPIN;
            default -> SHOW;
        };
        t = Math.max(0f, Math.min(1f, t));
        for (int i = 1; i < keys.length; i++) {
            if (t <= keys[i].at) {
                Key a = keys[i - 1], b = keys[i];
                return a.pose.lerp(b.pose, smooth((t - a.at) / (b.at - a.at)));
            }
        }
        return keys[keys.length - 1].pose;
    }
}
