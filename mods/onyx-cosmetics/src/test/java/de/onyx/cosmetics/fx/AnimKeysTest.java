package de.onyx.cosmetics.fx;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AnimKeysTest {
    static final String OWN = "keys:0,0,0,0,0,0,0,0|0.4,-0.2,0.1,-0.1,-30,40,10,180|1,0,0,0,0,0,0,360";

    @Test
    void ownTrackHitsItsKeysAndEasesBetween() {
        InspectAnim.Pose a = AnimKeys.pose(OWN, 0.4f);
        assertEquals(-0.2f, a.x(), 1e-6);
        assertEquals(40f, a.ry(), 1e-4);
        assertEquals(180f, a.spin(), 1e-4);
        assertEquals(0f, AnimKeys.pose(OWN, 0f).x(), 1e-6);
        assertEquals(360f, AnimKeys.pose(OWN, 1f).spin(), 1e-4);
        // eased: at a quarter of the first segment less than a quarter of the way
        assertTrue(Math.abs(AnimKeys.pose(OWN, 0.1f).ry()) < 10f);
    }

    @Test
    void brokenTracksAreRefused() {
        assertNull(AnimKeys.pose("keys:", 0.5f));
        assertNull(AnimKeys.pose("keys:0,0,0,0,0,0,0,0", 0.5f));
        assertNull(AnimKeys.pose("keys:0,0,0,0,0,0,0,0|0.5,1,1,1,1,1,1,1", 0.5f)); // no end at 1
        assertNull(AnimKeys.pose("keys:0,0,0,0,0,0,0,0|0.6,0,0,0,0,0,0,0|0.5,0,0,0,0,0,0,0|1,0,0,0,0,0,0,0", 0.5f));
        assertNull(AnimKeys.pose("keys:0,0,0,0,0,0,0,0|1,x,0,0,0,0,0,0", 0.5f));
        assertNull(AnimKeys.pose("keys:0,0,0,0,0,0,0,0|1,NaN,0,0,0,0,0,0", 0.5f));
        assertNull(AnimKeys.pose("slash", 0.5f));
    }

    @Test
    void swingAndInspectPlayOwnTracks() {
        assertEquals(AnimKeys.pose(OWN, 0.3f), ToolSwing.pose(OWN, 0.3f));
        assertEquals(AnimKeys.pose(OWN, 0.3f), InspectAnim.pose(OWN, 0.3f));
        // a broken own inspect falls back to "show" instead of doing nothing
        assertEquals(InspectAnim.pose("show", 0.3f), InspectAnim.pose("keys:broken", 0.3f));
    }
}
