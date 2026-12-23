package de.onyx.cosmetics.fx;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WingMotionTest {
    /** Draws until the given time (ms) at this frame rate, the last frame exactly at the end. */
    private static void play(WingMotion m, long from, long to, int fps, float run, boolean flies) {
        for (int i = 1; from + i * 1000L / fps < to; i++) m.step(from + i * 1000L / fps, run, flies);
        m.step(to, run, flies);
    }

    private static WingMotion standing(long at) {
        WingMotion m = new WingMotion();
        m.step(at, 0f, false);
        return m;
    }

    @Test
    void beatsEquallyFastAtLowAndHighFps() {
        WingMotion[] m = {standing(0), standing(0)};
        int[] fps = {30, 240};
        for (int i = 0; i < 2; i++) {
            play(m[i], 0, 1000, fps[i], 0f, false);
            play(m[i], 1000, 3000, fps[i], 1f, false);
            play(m[i], 3000, 4000, fps[i], 1f, true);
            play(m[i], 4000, 5000, fps[i], 0f, false);
        }
        assertEquals(m[0].phase(), m[1].phase(), 1e-6);
        assertTrue(m[0].phase() > 5 * WingMotion.IDLE);
    }

    @Test
    void standingBeatsAsBefore() {
        WingMotion m = standing(500);
        play(m, 500, 5500, 60, 0f, false);
        assertEquals(5 * WingMotion.IDLE, m.phase(), 1e-6);
    }

    @Test
    void takingOffAfterHoursDoesNotJump() {
        WingMotion m = standing(0);
        long t = 0;
        while (t < 4 * 3_600_000L) m.step(t += 100, 0f, false); // also past the full hour
        double most = 0.016 * (WingMotion.IDLE + WingMotion.RUN + WingMotion.AIR) + 1e-9;
        for (int i = 0; i < 600; i++) {
            double before = m.phase();
            m.step(t += 16, i / 40 % 2, i / 25 % 2 == 0);
            double d = m.phase() - before;
            assertTrue(d > 0 && d <= most, "frame " + i + ": " + d);
        }
    }

    @Test
    void drawnTwiceInOneFrameChangesNothing() {
        WingMotion once = standing(0), twice = standing(0);
        for (long t = 16; t < 3000; t += 16) {
            boolean flies = t > 1000;
            once.step(t, 1f, flies);
            twice.step(t, 1f, flies);
            twice.step(t, 1f, flies);
        }
        assertEquals(once.phase(), twice.phase());
        assertEquals(once.air(), twice.air());
        assertEquals(once.run(), twice.run());
    }

    @Test
    void leavesTheGroundEquallyFastAtLowAndHighFps() {
        WingMotion low = standing(0), high = standing(0);
        play(low, 0, 200, 30, 1f, true);
        play(high, 0, 200, 240, 1f, true);
        assertEquals(low.air(), high.air(), 1e-5);
        assertEquals(low.run(), high.run(), 1e-5);
        assertEquals(1 - Math.exp(-0.2 * 7.7), low.air(), 1e-5);
    }

    @Test
    void firstFrameAndLongPausesDoNotJump() {
        WingMotion m = new WingMotion();
        m.step(7_200_000L, 0.5f, true); // hours into the game, already flying
        assertEquals(0, m.phase());
        assertEquals(1f, m.air());
        assertEquals(0.5f, m.run());
        m.step(10_800_000L, 0.5f, true);
        assertTrue(m.phase() < 0.25 * (WingMotion.IDLE + WingMotion.RUN + WingMotion.AIR), "pause: " + m.phase());
    }
}
