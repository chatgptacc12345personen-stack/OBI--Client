package de.onyx.cosmetics.fx;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ZoomMathTest {
    /** Zoom after some time at a frame rate. */
    static float run(float from, float to, int fps, int frames) {
        float z = from;
        for (int i = 0; i < frames; i++) z = ZoomMath.approach(z, to, 1.0 / fps);
        return z;
    }

    @Test
    void equallyFastAt30And240Fps() {
        for (int f = 1; f <= 12; f++) {
            assertEquals(run(1, 4, 30, f), run(1, 4, 240, f * 8), 0.01f, "in, frame " + f);
            assertEquals(run(4, 1, 30, f), run(4, 1, 240, f * 8), 0.01f, "out, frame " + f);
        }
    }

    @Test
    void endsExactlyAndSoon() {
        for (int fps : new int[]{10, 30, 60, 144, 240, 1000}) for (float s : new float[]{1.5f, 4, 10}) {
            assertEquals(s, run(1, s, fps, fps / 2), "in at " + fps);
            float back = run(s, 1, fps, fps / 2);
            assertEquals(1f, back, 0f, "out at " + fps);
            assertEquals(1.0, ZoomMath.mouse(back, 1f), 0.0);
            for (float fov : new float[]{30, 70, 77.3f, 110}) assertEquals(fov, ZoomMath.fov(fov, back), 0f);
        }
    }

    @Test
    void neverOvershootsAndTurnsAroundWithoutJump() {
        float z = 1, before;
        for (int i = 0; i < 6; i++) { before = z; z = ZoomMath.approach(z, 10, 1 / 60.0); assertTrue(z > before && z <= 10); }
        float turned = ZoomMath.approach(z, 1, 1 / 1000.0);
        assertTrue(turned < z && turned > z * 0.9f);
        assertEquals(z, ZoomMath.approach(z, 10, 0), 1e-4f);
        assertEquals(z, ZoomMath.approach(z, 10, -5), 1e-4f, "a clock running backwards changes nothing");
    }

    @Test
    void fovEnlargesByTheStrength() {
        double normal = Math.tan(Math.toRadians(70) / 2), zoomed = Math.tan(Math.toRadians(ZoomMath.fov(70, 4)) / 2);
        assertEquals(4, normal / zoomed, 1e-4);
        assertTrue(ZoomMath.fov(30, ZoomMath.MAX) > 1);
    }

    @Test
    void mouseSlowsDown() {
        assertEquals(0.25, ZoomMath.mouse(4, 1), 1e-9);
        assertEquals(0.5, ZoomMath.mouse(4, 0.5f), 1e-9);
        assertEquals(1, ZoomMath.mouse(4, 0), 0);
    }

    @Test
    void limits() {
        assertEquals(1.5f, ZoomMath.strength(-3));
        assertEquals(10f, ZoomMath.strength(99));
        assertEquals(4f, ZoomMath.strength(Float.NaN));
        assertEquals(4f, ZoomMath.strength(Float.POSITIVE_INFINITY));
        assertEquals(1f, ZoomMath.share(7, 0));
        assertEquals(0f, ZoomMath.share(-7, 1));
        assertEquals(1f, ZoomMath.share(Float.NaN, 1));
        assertEquals(4.8f, ZoomMath.wheel(4, 1), 1e-4f);
        assertEquals(4f, ZoomMath.wheel(ZoomMath.wheel(4, 2), -2), 1e-4f);
        assertEquals(10f, ZoomMath.wheel(4, 1000));
        assertEquals(1.5f, ZoomMath.wheel(4, -1000));
        assertEquals(4f, ZoomMath.wheel(4, Double.NaN));
    }
}
