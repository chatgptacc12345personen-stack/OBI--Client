package de.onyx.cosmetics.fx;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OutlineFxTest {
    @Test
    void gradientFlowsBetweenBothColors() {
        assertEquals(0xFF0000, OutlineFx.rgb("gradient", 0xFF0000, 0x0000FF, 0));
        assertEquals(0x0000FF, OutlineFx.rgb("gradient", 0xFF0000, 0x0000FF, 1500));
        assertEquals(0x123456, OutlineFx.rgb("solid", 0x123456, 0x0000FF, 777));
    }

    @Test
    void heartbeatAndFlickerStayVisible() {
        float lo = 1f, hi = 0f;
        for (long t = 0; t < 5000; t += 7) {
            for (String s : new String[]{"heartbeat", "flicker"}) {
                float a = OutlineFx.alpha(s, t);
                assertTrue(a >= 0.4f && a <= 1.0001f, s + " " + a);
                if (s.equals("heartbeat")) { lo = Math.min(lo, a); hi = Math.max(hi, a); }
            }
        }
        assertTrue(hi > 0.95f && lo < 0.5f, "heartbeat should beat");
        assertEquals(1f, OutlineFx.alpha("solid", 123), 0f);
    }
}
