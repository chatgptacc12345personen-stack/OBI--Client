package de.onyx.cosmetics.fx;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Pure logic of jump circles, step tiles, inspect animation and accessories (no game needed). */
class FxTest {
    private static FxConfig cfg(String json) {
        return FxConfig.parse(json);
    }

    // ------------------------------------------------------------------ config
    @Test
    void configDefaultsAreAllOff() {
        FxConfig f = cfg("{}");
        assertFalse(f.any());
        assertEquals("karambit", f.inspectStyle);
        assertEquals('G', f.inspectKey);
        assertEquals("feather", f.wingStyle);
        assertEquals("crown", f.crownStyle);
    }

    @Test
    void configIsClampedAndUnknownValuesFallBack() {
        FxConfig f = cfg("{\"jump\":{\"on\":true,\"size\":99,\"color\":\"zzzzzz\"},\"steps\":{\"on\":true,\"fade\":-4},"
                + "\"inspect\":{\"on\":true,\"style\":\"aimbot\",\"key\":\"F1\",\"speed\":\"fast\"},"
                + "\"wings\":{\"on\":true,\"style\":\"crystal\",\"size\":0.1,\"a\":\"FF00AA\"},\"crown\":{\"on\":true,\"style\":\"halo\"}}");
        assertTrue(f.any());
        assertEquals(2f, f.jumpSize);
        assertEquals(0xB07CF0, f.jumpColor);
        assertEquals(0.5f, f.stepsFade);
        assertEquals("karambit", f.inspectStyle);
        assertEquals('G', f.inspectKey);
        assertEquals(1f, f.inspectSpeed);
        assertEquals("crystal", f.wingStyle);
        assertEquals(0.6f, f.wingSize);
        assertEquals(0xFF00AA, f.wingColorA);
        assertEquals("halo", f.crownStyle);
        assertEquals('V', cfg("{\"inspect\":{\"key\":\"v\"}}").inspectKey);
    }

    // ------------------------------------------------------------------ ground effects
    private static final FxConfig BOTH = cfg("{\"jump\":{\"on\":true},\"steps\":{\"on\":true,\"fade\":1}}");

    @Test
    void jumpSpawnsOneRingAndFallingDoesNot() {
        GroundFx g = new GroundFx();
        g.tick(BOTH, 0, 0.5, 64, 0.5, true, 0); // first tick: only remembers, plus nothing to compare
        int afterStand = g.size();
        g.tick(BOTH, 50, 0.5, 64.4, 0.5, false, 0.42); // jump
        assertEquals(afterStand + 1, g.size());
        assertEquals(GroundFx.Kind.RING, g.decals.peekLast().kind);
        assertEquals(64.0 + GroundFx.LIFT, g.decals.peekLast().y, 1e-6); // at the take-off height
        GroundFx h = new GroundFx();
        h.tick(BOTH, 0, 0.5, 64, 0.5, true, 0);
        h.tick(BOTH, 50, 0.5, 63.9, 0.5, false, -0.08); // walked off an edge
        assertTrue(h.decals.stream().noneMatch(d -> d.kind == GroundFx.Kind.RING));
    }

    @Test
    void stepsSpawnOnePerBlockAndFadeAway() {
        FxConfig steps = cfg("{\"steps\":{\"on\":true,\"fade\":1}}");
        GroundFx g = new GroundFx();
        g.tick(steps, 0, 0.2, 64, 0.2, true, 0);
        g.tick(steps, 50, 0.6, 64, 0.2, true, 0);   // same block
        assertEquals(0, g.size());
        g.tick(steps, 100, 1.1, 64, 0.2, true, 0);  // next block
        g.tick(steps, 150, 2.1, 64, 0.2, true, 0);
        assertEquals(2, g.size());
        assertEquals(1.0, g.decals.peekFirst().x); // tile sits on the block grid
        g.tick(steps, 1200, 2.1, 64, 0.2, true, 0);
        assertEquals(0, g.size()); // 1 s fade: all gone
    }

    @Test
    void teleportAndSwitchingOffDoNotSpawn() {
        GroundFx g = new GroundFx();
        g.tick(BOTH, 0, 0, 64, 0, true, 0);
        g.tick(BOTH, 50, 500, 64, 0, true, 0);
        assertEquals(0, g.size());
        g.tick(BOTH, 100, 501, 64, 0, true, 0);
        assertEquals(1, g.size());
        g.tick(cfg("{}"), 150, 502, 64, 0, true, 0);
        assertTrue(g.isEmpty());
    }

    @Test
    void neverMoreThanMaxShapes() {
        GroundFx g = new GroundFx();
        for (int i = 0; i < 500; i++) g.tick(BOTH, i, i, 64, 0, true, 0);
        assertEquals(GroundFx.MAX, g.size());
    }

    @Test
    void meshIsCameraRelativeAndFades() {
        GroundFx g = new GroundFx();
        g.tick(BOTH, 0, 10.5, 64, 10.5, true, 0);
        g.tick(BOTH, 50, 10.5, 64.4, 10.5, false, 0.42);
        List<float[]> v = new ArrayList<>();
        int n = g.mesh(100, 10.5, 65.62, 10.5, (x, y, z, c) -> v.add(new float[]{x, y, z, c >>> 24}));
        assertEquals(GroundFx.RING_SEGMENTS * 6, n);
        assertEquals(n, v.size());
        for (float[] p : v) {
            assertEquals(-1.6f, p[1], 1e-3); // 64.02 - 65.62
            assertTrue(Math.hypot(p[0], p[2]) <= 1.2);
        }
        assertTrue(GroundFx.ringAlpha(0.5f) > GroundFx.ringAlpha(0.95f));
        assertTrue(GroundFx.ringRadius(0.9f, 1f) > GroundFx.ringRadius(0.1f, 1f));
        assertEquals(0, g.mesh(10_000, 0, 0, 0, (x, y, z, c) -> {}));
    }

    @Test
    void rainbowGivesSaturatedColors() {
        for (float h = 0; h < 1; h += 0.1f) {
            int c = GroundFx.hsv(h);
            int max = Math.max((c >> 16) & 255, Math.max((c >> 8) & 255, c & 255));
            int min = Math.min((c >> 16) & 255, Math.min((c >> 8) & 255, c & 255));
            assertEquals(255, max);
            assertTrue(min < 80);
        }
    }

    // ------------------------------------------------------------------ inspect
    static final String[] ALL_INSPECTS = {"karambit", "flip", "spin", "fingerspin", "show", "toss", "heft", "edge"};

    @Test
    void fingerspinTurnsTheKnifeTwiceWithoutTwistingTheArm() {
        InspectAnim.Pose mid = InspectAnim.pose("fingerspin", 0.3f), end = InspectAnim.pose("fingerspin", 0.5f);
        assertTrue(mid.spin() > 90f && mid.spin() < 690f);
        assertEquals(720f, end.spin(), 1e-3);
        for (float t = 0; t <= 1f; t += 0.01f) assertTrue(Math.abs(InspectAnim.pose("fingerspin", t).rz()) < 30f);
    }

    @Test
    void everyInspectStyleStartsAndEndsAtRest() {
        for (String s : ALL_INSPECTS) {
            for (float t : new float[]{0f, 1f}) {
                InspectAnim.Pose p = InspectAnim.pose(s, t);
                assertEquals(0f, p.x(), 1e-5, s);
                assertEquals(0f, p.y(), 1e-5, s);
                assertEquals(0f, p.z(), 1e-5, s);
                for (float a : new float[]{p.rx(), p.ry(), p.rz(), p.spin()}) assertEquals(0f, a % 360f, 1e-3, s + " angle " + a);
            }
        }
    }

    @Test
    void inspectPosesAreSmoothAndStayNearTheHand() {
        for (String s : ALL_INSPECTS) {
            InspectAnim.Pose prev = InspectAnim.pose(s, 0);
            for (int i = 1; i <= 400; i++) {
                InspectAnim.Pose p = InspectAnim.pose(s, i / 400f);
                double reach = s.equals("toss") ? 0.45 : 0.35; // toss throws the item up on purpose
                assertTrue(Math.abs(p.x()) < reach && Math.abs(p.y()) < reach && Math.abs(p.z()) < reach, s);
                // no jumps between two frames at 400 steps (~6 ms each)
                assertTrue(Math.abs(p.rx() - prev.rx()) < 12 && Math.abs(p.ry() - prev.ry()) < 12 && Math.abs(p.rz() - prev.rz()) < 12 && Math.abs(p.spin() - prev.spin()) < 12, s + " at " + i);
                prev = p;
            }
        }
    }

    @Test
    void inspectRunsForItsLengthAndCanBeStopped() {
        InspectAnim a = new InspectAnim();
        assertNull(a.pose(0));
        a.start(1000, "karambit", 1f);
        assertNotNull(a.pose(1000 + InspectAnim.BASE_MS / 2));
        assertNull(a.pose(1000 + InspectAnim.BASE_MS));
        a.start(0, "flip", 2f);
        assertNull(a.pose(InspectAnim.BASE_MS / 2)); // twice as fast: already over
        a.start(0, "spin", 1f);
        a.stop();
        assertFalse(a.active(1));
    }

    // ------------------------------------------------------------------ accessories
    @Test
    void wingsAreSymmetricBehindTheBack() {
        for (String style : FxConfig.WING_STYLES) {
            List<float[]> v = new ArrayList<>();
            int n = AccessoryMesh.wings((x, y, z, c) -> v.add(new float[]{x, y, z}), style, 0xFFFFFF, 0x7CC6F5, 1f, 0f);
            assertEquals(n, v.size());
            assertEquals(0, n % 8); // quads, written both ways round
            double sumX = 0;
            for (float[] p : v) {
                sumX += p[0];
                assertTrue(p[2] > 0.1f, "behind the back"); // +Z = back
                assertTrue(Math.abs(p[0]) < 1.0 && p[1] > -0.8 && p[1] < 1.0);
            }
            assertEquals(0, sumX, 1e-3); // left and right mirror each other
        }
        int big = AccessoryMesh.wings((x, y, z, c) -> {}, "feather", 0, 0, 1.4f, 0f);
        assertEquals(AccessoryMesh.wings((x, y, z, c) -> {}, "feather", 0, 0, 0.6f, 0f), big); // size changes shape, not cost
    }

    @Test
    void crownAndHaloSitAboveTheHead() {
        for (String style : FxConfig.CROWN_STYLES) {
            List<float[]> v = new ArrayList<>();
            AccessoryMesh.crown((x, y, z, c) -> v.add(new float[]{x, y, z, c >>> 24}), style, 0xF2C33D, 0xD23A3A, 0f);
            assertFalse(v.isEmpty());
            for (float[] p : v) {
                assertTrue(p[1] <= -0.48f, style + " below the head top: " + p[1]); // Y points down; head top is -0.5
                assertTrue(Math.hypot(p[0], p[2]) < 0.45);
                assertTrue(p[3] > 0);
            }
        }
    }
}
