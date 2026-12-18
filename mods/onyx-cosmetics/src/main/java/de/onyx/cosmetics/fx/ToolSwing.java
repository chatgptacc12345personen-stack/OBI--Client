package de.onyx.cosmetics.fx;

/**
 * Own first-person swing for OBI tool kit models, one style per kind of weapon (OBI design, own
 * curves). Replaces only how the held model moves while you swing; attack timing, reach and hit box
 * stay vanilla. Every curve starts and ends at rest, so it blends into idle without a jump.
 * No Minecraft classes, so it can be unit-tested.
 */
public final class ToolSwing {
    private ToolSwing() {}

    static float smooth(float t) {
        t = Math.max(0f, Math.min(1f, t));
        return t * t * (3f - 2f * t);
    }

    /** Time a restarted swing takes to catch up with the new curve (milliseconds). */
    public static final float BLEND_MS = 90f;

    /** Mix of two poses, k = 0 → a, 1 → b. */
    public static InspectAnim.Pose mix(InspectAnim.Pose a, InspectAnim.Pose b, float k) {
        float j = 1f - k;
        // a full turn (360°) looks like rest: take the short way round, never spin backwards
        float d = ((b.spin() - a.spin()) % 360f + 540f) % 360f - 180f;
        return new InspectAnim.Pose(a.x() * j + b.x() * k, a.y() * j + b.y() * k, a.z() * j + b.z() * k,
                a.rx() * j + b.rx() * k, a.ry() * j + b.ry() * k, a.rz() * j + b.rz() * k, a.spin() + d * k);
    }

    /**
     * Smooths swings that restart before they are finished (holding the mouse while mining or
     * clicking fast): vanilla restarts the swing at about half way, which would snap the tool from the
     * middle of the hit back to rest. Instead the old pose flows into the new curve within BLEND_MS.
     * One instance per hand; not thread-safe (render thread only).
     */
    public static final class Smoother {
        private InspectAnim.Pose last, from;
        private float lastP;
        private long fromAt;

        public InspectAnim.Pose apply(InspectAnim.Pose target, float p, long nowMs) {
            if (last != null && p + 0.05f < lastP) { from = last; fromAt = nowMs; }
            InspectAnim.Pose out = target;
            if (from != null) {
                float k = (nowMs - fromAt) / BLEND_MS;
                if (k >= 1f) from = null;
                else out = mix(from, target, smooth(k));
            }
            last = out;
            lastP = p;
            return out;
        }

        /** Swing ended or another item: forget everything. */
        public void reset() { last = from = null; lastP = 0f; }
    }

    // axes: wind up over the shoulder, heavy diagonal cut to the lower left
    static final String CLEAVE = "keys:0,0,0,0,0,0,0,0|0.2,0.04,0.1,0.02,26,-14,10,0|0.58,-0.24,-0.15,-0.11,-56,22,-30,0|0.72,-0.21,-0.13,-0.09,-50,19,-27,0|1,0,0,0,0,0,0,0";
    // shovels: jab down and forward into the ground, then lever the blade up like a scoop of dirt
    static final String SCOOP = "keys:0,0,0,0,0,0,0,0|0.3,-0.02,-0.14,-0.3,-38,0,0,0|0.55,-0.04,0.06,-0.22,28,-10,-12,0|0.75,-0.02,0.04,-0.08,12,-6,-6,0|1,0,0,0,0,0,0,0";
    // maces and hammers: big lift, slam straight down, small bounce on the hit
    static final String SMASH = "keys:0,0,0,0,0,0,0,0|0.26,0.02,0.15,0.05,40,0,-6,0|0.56,-0.06,-0.24,-0.13,-72,0,-12,0|0.64,-0.06,-0.2,-0.12,-62,0,-10,0|0.7,-0.06,-0.23,-0.13,-68,0,-11,0|1,0,0,0,0,0,0,0";

    /** Pose for swing progress p (0..1); null for unknown styles (vanilla swing). */
    public static InspectAnim.Pose pose(String style, float p) {
        if (style == null) return null;
        p = Math.max(0f, Math.min(1f, p));
        if (style.startsWith(AnimKeys.PREFIX)) return AnimKeys.pose(style, p);
        float env = (float) Math.sin(Math.PI * p); // 0 → 1 → 0
        switch (style) {
            case "stab": {
                // short thrust forward and a touch inward, blade tilts down into the hit
                float k = p < 0.35f ? smooth(p / 0.35f) : 1f - smooth((p - 0.35f) / 0.65f);
                return new InspectAnim.Pose(-0.10f * k, 0.04f * k, -0.42f * k, -14f * k, 6f * k, 0f);
            }
            case "hook": {
                // karambit: the hand rolls in and rips across, the curved blade leads
                float a = smooth(p);
                return new InspectAnim.Pose(-0.30f * env, -0.04f * env, -0.12f * env, -10f * env, 28f * env, -75f * env + 20f * a * env);
            }
            case "flip": {
                // butterfly: the knife spins once in the fingers while the arm cuts across
                float spin = 360f * smooth(Math.min(1f, p / 0.8f));
                return new InspectAnim.Pose(-0.22f * env, 0.06f * env, -0.18f * env, 0f, 22f * env, -18f * env, spin);
            }
            case "slash": {
                // long blades: wind up to the right, wide diagonal cut to the lower left
                float sweep = -45f + 110f * smooth(p);
                return new InspectAnim.Pose(-0.34f * env, 0.10f * env, -0.10f * env, -12f * env, sweep * env, -38f * env);
            }
            case "chop": {
                // tools: lift back, smash down hard, settle (big and readable, like a pickaxe hit)
                float rx, y;
                if (p < 0.22f) { float t = smooth(p / 0.22f); rx = 38f * t; y = 0.12f * t; }
                else if (p < 0.55f) { float t = smooth((p - 0.22f) / 0.33f); rx = 38f - 118f * t; y = 0.12f - 0.34f * t; }
                else { float t = smooth((p - 0.55f) / 0.45f); rx = -80f * (1f - t); y = -0.22f * (1f - t); }
                return new InspectAnim.Pose(-0.08f * env, y, -0.10f * env, rx, 0f, -10f * env);
            }
            case "cleave": return AnimKeys.pose(CLEAVE, p);
            case "scoop": return AnimKeys.pose(SCOOP, p);
            case "smash": return AnimKeys.pose(SMASH, p);
            case "thrust": {
                float k = p < 0.4f ? smooth(p / 0.4f) : 1f - smooth((p - 0.4f) / 0.6f);
                return new InspectAnim.Pose(-0.06f * k, 0.02f * k, -0.60f * k, -4f * k, 0f, 0f);
            }
            default:
                return null;
        }
    }
}
