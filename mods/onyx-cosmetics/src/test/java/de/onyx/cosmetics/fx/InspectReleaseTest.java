package de.onyx.cosmetics.fx;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InspectReleaseTest {
    private static float angle(InspectAnim.Pose p) {
        return Math.abs(p.rx()) + Math.abs(p.ry()) + Math.abs(p.rz());
    }

    @Test
    void interruptedShowGlidesBackInsteadOfSnapping() {
        InspectAnim a = new InspectAnim();
        a.start(0, "show", 1f);
        InspectAnim.Pose mid = a.pose(500);
        assertTrue(angle(mid) > 30f, "the show is well under way");
        a.release(500);
        InspectAnim.Pose next = a.pose(508); // one frame later
        assertNotNull(next);
        assertTrue(angle(mid) - angle(next) < 10f, "no snap to rest");
        assertNull(a.pose(500 + (long) InspectAnim.RELEASE_MS + 1), "back at rest after the release");
    }

    @Test
    void restartingMidShowDoesNotJump() {
        InspectAnim a = new InspectAnim();
        a.start(0, "show", 1f);
        InspectAnim.Pose before = a.pose(600);
        a.start(600, "show", 1f);
        InspectAnim.Pose after = a.pose(608);
        assertTrue(Math.abs(angle(before) - angle(after)) < 10f);
    }

    @Test
    void hardStopIsImmediate() {
        InspectAnim a = new InspectAnim();
        a.start(0, "show", 1f);
        a.stop();
        assertNull(a.pose(10));
    }
}
