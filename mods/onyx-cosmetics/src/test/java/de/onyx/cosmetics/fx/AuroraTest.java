package de.onyx.cosmetics.fx;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AuroraTest {
    @Test
    void sinkGivesTheSameTrianglesAsTheMesh() {
        double t = 123.4;
        SkyMath.Mesh m = SkyMath.auroraMesh(0x3fae4f, 0x7a3fd1, t);
        assertEquals(SkyMath.auroraVertexCount(), m.size());
        int[] n = {0};
        SkyMath.aurora(0x3fae4f, 0x7a3fd1, t, (x, y, z, c, a) -> {
            int i = n[0]++;
            double[] p = m.pos.get(i);
            assertEquals(p[0], x, 1e-9);
            assertEquals(p[1], y, 1e-9);
            assertEquals(p[2], z, 1e-9);
            assertEquals((int) m.rgb.get(i), c);
            assertEquals(m.a.get(i), a, 1e-12);
            assertTrue(a >= 0 && a <= 1);
        });
        assertEquals(m.size(), n[0]);
    }

    @Test
    void auroraStaysOnTheSkySphere() {
        SkyMath.aurora(0xffffff, 0x00ff00, 5, (x, y, z, c, a) ->
                assertEquals(SkyMath.SKY_R * 0.92, Math.sqrt(x * x + y * y + z * z), 1e-6));
    }
}
