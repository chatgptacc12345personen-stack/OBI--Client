package de.onyx.cosmetics.fx;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MeteorTest {
    private static double[] centre(SkyMath.Mesh m) {
        double x = 0, y = 0, z = 0;
        for (double[] p : m.pos) { x += p[0]; y += p[1]; z += p[2]; }
        return new double[]{x / m.size(), y / m.size(), z / m.size()};
    }

    @Test
    void shootingStarsComeNowAndThenHighUpAndFallDown() {
        int frames = 0, flying = 0;
        double lastY = Double.NaN;
        boolean fell = false;
        for (double t = 0; t < 300; t += 0.05) {
            SkyMath.Mesh m = SkyMath.meteorMesh(t, 0.5);
            frames++;
            if (m.size() == 0) { lastY = Double.NaN; continue; }
            flying++;
            assertEquals(0, m.size() % 3);
            for (int i = 0; i < m.size(); i++) {
                double[] p = m.pos.get(i);
                assertTrue(Double.isFinite(p[0] + p[1] + p[2]));
                double r = Math.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]);
                assertTrue(r > 90 && r < 100, "on the sky sphere " + r);
                assertTrue(p[1] > 8, "well above the horizon " + p[1]);
            }
            double y = centre(m)[1];
            if (!Double.isNaN(lastY) && y < lastY - 0.01) fell = true;
            lastY = y;
        }
        double share = flying / (double) frames;
        assertTrue(share > 0.05 && share < 0.3, "share " + share);
        assertTrue(fell, "they fly downward");
        assertEquals(0, SkyMath.meteorMesh(42, 0).size());
        assertEquals(SkyMath.meteorMesh(123.4, 1).size(), SkyMath.meteorMesh(123.4, 1).size(), "deterministic");
    }

    @Test
    void oneFlightMovesSmoothlyAndAppearsWhereThePlayerLooks() {
        java.util.function.LongToDoubleFunction look = k -> Math.toRadians(90); // looking toward +z
        double t = 0;
        while (SkyMath.meteorMesh(t, 1, look).size() == 0) t += 0.01;
        double[] prev = null;
        int steps = 0, moved = 0;
        double maxJump = 0;
        for (double a = 0.02; ; a += 1 / 60.0) {
            SkyMath.Mesh m = SkyMath.meteorMesh(t + a, 1, look);
            if (m.size() == 0) break;
            double[] c = centre(m);
            assertTrue(c[2] > 0, "in front of the player");
            if (prev != null) {
                double jump = Math.sqrt(Math.pow(c[0] - prev[0], 2) + Math.pow(c[1] - prev[1], 2) + Math.pow(c[2] - prev[2], 2));
                maxJump = Math.max(maxJump, jump);
                if (jump > 1e-4) moved++;
            }
            prev = c;
            steps++;
        }
        double secs = steps / 60.0;
        assertTrue(secs > SkyMath.METEOR_MIN_LIFE && secs < SkyMath.METEOR_MAX_LIFE + SkyMath.METEOR_LINGER + 0.1, "lasts " + secs);
        assertTrue(moved > steps * 0.8, "moves every frame");
        assertTrue(maxJump < 2.5, "no jumps between frames " + maxJump);
    }
}
