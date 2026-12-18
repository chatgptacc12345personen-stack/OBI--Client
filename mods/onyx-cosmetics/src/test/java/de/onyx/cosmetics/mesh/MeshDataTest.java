package de.onyx.cosmetics.mesh;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MeshDataTest {
    private static final String TRI = "\"pos\":[0,0,0.5,1,0,0.5,0,1,0.5],\"nrm\":[0,0,1,0,0,1,0,0,1],\"uv\":[0,0,1,0,0,1],\"idx\":[0,1,2]";

    private static JsonObject json(String s) {
        return JsonParser.parseString(s).getAsJsonObject();
    }

    @Test
    void v1SwordMeshHasNoHand() {
        MeshData m = MeshData.parse(json("{\"v\":1,\"glow\":true," + TRI + ",\"hand\":{" + TRI + "},\"idle\":\"pulse\"}"));
        assertNull(m.hand, "v1 never carries a hand");
        assertEquals("none", m.idle);
        assertTrue(m.glow);
        assertEquals(1, m.triangles());
    }

    @Test
    void v2ToolMeshReadsHandAndIdle() {
        MeshData m = MeshData.parse(json("{\"v\":2,\"glow\":false,\"idle\":\"breathe\"," + TRI + ",\"hand\":{" + TRI + "}}"));
        assertNotNull(m.hand);
        assertEquals("breathe", m.idle);
        assertEquals(2, m.triangles());
        assertEquals("none", MeshData.parse(json("{\"v\":2,\"idle\":\"spin\"," + TRI + "}")).idle, "unknown motion falls back to none");
    }

    @Test
    void spinPivotIsReadNormalizedOrIgnored() {
        MeshData m = MeshData.parse(json("{\"v\":2," + TRI + ",\"spin\":{\"at\":[0.5,0.4,0.5],\"axis\":[0,0,3]}}"));
        assertArrayEquals(new float[]{0.5f, 0.4f, 0.5f}, m.spinAt);
        assertArrayEquals(new float[]{0f, 0f, 1f}, m.spinAxis, 1e-6f);
        assertNull(MeshData.parse(json("{\"v\":2," + TRI + ",\"spin\":{\"at\":[0.5,0.4],\"axis\":[0,0,1]}}")).spinAt);
        assertNull(MeshData.parse(json("{\"v\":2," + TRI + ",\"spin\":{\"at\":[0.5,0.4,0.5],\"axis\":[0,0,0]}}")).spinAt);
        assertNull(MeshData.parse(json("{\"v\":1," + TRI + ",\"spin\":{\"at\":[0.5,0.4,0.5],\"axis\":[0,0,1]}}")).spinAt);
    }

    @Test
    void brokenMeshesAreRejected() {
        for (String bad : new String[]{
                "{\"v\":2,\"pos\":[0,0,0],\"nrm\":[0,0,1],\"uv\":[0,0],\"idx\":[0,1,2]}", // index out of range
                "{\"v\":2," + TRI.replace("0.5,1,0", "0.5,1") + "}", // positions not in threes
                "{\"v\":2," + TRI + ",\"hand\":{\"pos\":[1e9,0,0],\"nrm\":[0,0,1],\"uv\":[0,0],\"idx\":[0,0,0]}}", // absurd number in the hand
                "{\"v\":2," + TRI + ",\"hand\":{" + TRI.replace("\"idx\":[0,1,2]", "\"idx\":[0,1,-1]") + "}}",
                "{\"v\":2}"}) {
            assertThrows(RuntimeException.class, () -> MeshData.parse(json(bad)), bad);
        }
    }

    @Test
    void idleMotionStaysGentle() {
        for (long t = 0; t < 10_000; t += 37) {
            assertTrue(Math.abs(MeshData.breatheOffset(t)) <= 0.0121f);
            float p = MeshData.pulse(t);
            assertTrue(p >= 0.449f && p <= 1.001f, "pulse " + p);
        }
        assertEquals(0xFFFFFFFF, MeshData.whiteAlpha(1f));
        assertEquals(0x00FFFFFF, MeshData.whiteAlpha(0f));
        assertEquals(0x80FFFFFF, MeshData.whiteAlpha(0.5f), "half alpha = 0x80");
    }
}
