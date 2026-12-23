package de.onyx.cosmetics;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SkyStoreTest {
    private static JsonObject json(String s) {
        return JsonParser.parseString(s.replace('\'', '"')).getAsJsonObject();
    }

    @Test
    void changesLieOverTheOriginal() {
        JsonObject o = json("{'zenith':'000010','mid':'101010','horizon':'000000','fog':'000000','stars':0.8,'layers':[{'type':'web'}],'odd':7}");
        String before = o.toString();
        JsonObject n = SkyStore.apply(o, json("{'horizon':'ffffff','stars':0,'planets':true,'layers':[],'photo':null}"));
        SkyConfig c = SkyConfig.parse(n.toString());
        assertEquals(before, o.toString(), "the original stays");
        assertEquals(0xFFFFFF, c.horizon());
        assertEquals(0x999999, c.fog(), "the fog follows to six tenths");
        assertEquals(0f, c.stars());
        assertTrue(c.planets() && c.dark());
        assertEquals(1, c.layers().size(), "only parts and colours can be changed");
        assertEquals(7, n.get("odd").getAsInt());
    }

    @Test
    void theTopColourDecidesAboutNight() {
        JsonObject o = json("{'zenith':'97b5ee','horizon':'f4c3da','dark':false}");
        assertTrue(SkyConfig.parse(SkyStore.apply(o, json("{'zenith':'0b1030'}")).toString()).dark());
        assertFalse(SkyConfig.parse(SkyStore.apply(o, json("{'mid':'0b1030'}")).toString()).dark());
        assertTrue(SkyConfig.parse(SkyStore.apply(json("{'zenith':'97b5ee','dark':true}"), json("{'stars':1}")).toString()).dark(), "as the launcher said");
    }

    @Test
    void anOldSkyKeepsItsColours() {
        JsonObject o = json("{'top':'102030','horizon':'405060'}");
        SkyConfig was = SkyConfig.parse(o.toString()), c = SkyConfig.parse(SkyStore.apply(o, json("{'horizon':'ffffff'}")).toString());
        assertEquals(was.zenith(), c.zenith());
        assertEquals(was.mid(), c.mid());
    }

    @Test
    void everyPartAndColourHasAValue() {
        SkyConfig c = SkyConfig.parse("{\"stars\":0,\"moon\":true}");
        assertFalse(SkyStore.has(c, "stars"));
        assertTrue(SkyStore.has(c, "moon"));
        for (String f : SkyStore.PARTS) assertFalse(SkyStore.value(c, f).isString(), f);
        for (String f : SkyStore.COLOURS) assertEquals(6, SkyStore.value(c, f).getAsString().length(), f);
    }
}
