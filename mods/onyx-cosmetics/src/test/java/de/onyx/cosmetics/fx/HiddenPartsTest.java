package de.onyx.cosmetics.fx;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The switches for hidden armour (no game needed). */
class HiddenPartsTest {
    private static boolean[] read(String json) {
        boolean[] into = {true, true, true, true, true};
        HiddenParts.read(JsonParser.parseString(json).getAsJsonObject(), into);
        return into;
    }

    @Test
    void theSwitchLeavesTheSliderAlone() {
        assertEquals(0f, HiddenParts.shown(true, 0.4f));
        assertEquals(0.4f, HiddenParts.shown(false, 0.4f));
        assertTrue(HiddenParts.gone(HiddenParts.shown(true, 1f)));
        assertTrue(HiddenParts.gone(HiddenParts.shown(false, 0f)));
        assertFalse(HiddenParts.gone(HiddenParts.shown(false, 0.05f)));
    }

    @Test
    void oldAndBrokenFilesShowEverything() {
        boolean[] all = new boolean[5];
        assertArrayEquals(all, read("{\"armor\":[1,0.35,1,1],\"everyone\":false}"));
        for (String bad : new String[]{"null", "true", "\"x\"", "{}", "[]", "[null,1,\"true\",[],{}]"}) assertArrayEquals(all, read("{\"hide\":" + bad + "}"), bad);
        assertArrayEquals(new boolean[]{true, false, false, false, false}, read("{\"hide\":[true]}"));
        assertArrayEquals(new boolean[]{false, false, false, false, true}, read("{\"hide\":[false,false,false,false,true,true,true]}"));
    }

    @Test
    void writtenSwitchesComeBack() {
        boolean[] some = {true, false, true, false, true};
        JsonObject o = new JsonObject();
        o.add("hide", HiddenParts.write(some));
        assertArrayEquals(some, read(o.toString()));
    }
}
