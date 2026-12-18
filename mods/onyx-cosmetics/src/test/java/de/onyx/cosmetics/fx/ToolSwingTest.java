package de.onyx.cosmetics.fx;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ToolSwingTest {
    static final String[] STYLES = {"stab", "hook", "flip", "slash", "chop", "thrust", "cleave", "scoop", "smash"};

    @Test
    void everyStyleStartsAndEndsAtRestAndMovesInBetween() {
        for (String s : STYLES) {
            for (float p : new float[]{0f, 1f}) {
                InspectAnim.Pose a = ToolSwing.pose(s, p);
                assertNotNull(a, s);
                float spin = Math.abs(a.ry()) % 360f;
                assertTrue(Math.abs(a.x()) < 1e-3 && Math.abs(a.y()) < 1e-3 && Math.abs(a.z()) < 1e-3, s + " offset at " + p);
                assertTrue(Math.abs(a.rx()) < 1e-2 && Math.abs(a.rz()) < 1e-2 && (spin < 1e-2 || 360f - spin < 1e-2), s + " angle at " + p);
            }
            InspectAnim.Pose mid = ToolSwing.pose(s, 0.4f);
            float move = Math.abs(mid.x()) + Math.abs(mid.y()) + Math.abs(mid.z()) + (Math.abs(mid.rx()) + Math.abs(mid.ry()) + Math.abs(mid.rz())) / 100f;
            assertTrue(move > 0.1f, s + " should move");
        }
    }

    @Test
    void restartedSwingFlowsInsteadOfSnapping() {
        // holding the mouse while mining: vanilla restarts the swing at about half way
        for (String s : STYLES) {
            ToolSwing.Smoother sm = new ToolSwing.Smoother();
            long t = 0;
            InspectAnim.Pose prev = null;
            float maxJump = 0;
            for (int cycle = 0; cycle < 3; cycle++) {
                for (float p = 0.05f; p <= 0.5f; p += 0.05f, t += 8) { // ~120 fps
                    InspectAnim.Pose now = sm.apply(ToolSwing.pose(s, p), p, t);
                    if (prev != null) maxJump = Math.max(maxJump, Math.abs(now.rx() - prev.rx()) + Math.abs(now.ry() - prev.ry()) + Math.abs(now.rz() - prev.rz()));
                    prev = now;
                }
            }
            // without the smoother the restart snaps by up to ~95 degrees in one frame
            assertTrue(maxJump < 40f, s + " jumps " + maxJump + " degrees in one frame");
        }
    }

    @Test
    void blendTakesTheShortWayRoundForSpins() {
        InspectAnim.Pose a = new InspectAnim.Pose(0, 0, 0, 0, 0, 0, 350f), b = new InspectAnim.Pose(0, 0, 0, 0, 0, 0, 10f);
        assertEquals(360f, ToolSwing.mix(a, b, 0.5f).spin(), 1e-3);
        assertEquals(b.x(), ToolSwing.mix(a, b, 1f).x(), 1e-6);
    }

    @Test
    void unknownStyleKeepsVanilla() {
        assertNull(ToolSwing.pose(null, 0.5f));
        assertNull(ToolSwing.pose("bow", 0.5f));
    }
}
