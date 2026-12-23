package de.onyx.cosmetics;

import static org.junit.jupiter.api.Assertions.*;

import de.onyx.cosmetics.ItemGuardRules.Source;
import java.util.List;
import org.junit.jupiter.api.Test;

class ItemGuardRulesTest {
    @Test
    void whatAClickDrops() {
        for (boolean creative : new boolean[]{false, true}) {
            assertEquals(Source.SLOT, ItemGuardRules.source(true, false, 0, creative));
            assertEquals(Source.SLOT, ItemGuardRules.source(true, false, 36, creative));
            assertEquals(Source.CURSOR, ItemGuardRules.source(false, true, -999, creative));
            assertEquals(Source.NONE, ItemGuardRules.source(false, true, 5, creative), "moving, wearing, storing");
            assertEquals(Source.NONE, ItemGuardRules.source(false, false, 5, creative), "swapping, copying, collecting");
            assertEquals(Source.NONE, ItemGuardRules.source(false, false, -999, creative), "spreading by dragging");
            assertEquals(Source.NONE, ItemGuardRules.source(false, true, -1, creative), "window background");
            assertEquals(Source.NONE, ItemGuardRules.source(true, false, -1, creative));
        }
        assertEquals(Source.NONE, ItemGuardRules.source(true, false, -999, false));
        assertEquals(Source.CURSOR, ItemGuardRules.source(true, false, -999, true));
    }

    @Test
    void normallyOffWithTheElytra() {
        var n = ItemGuardRules.normal();
        assertFalse(n.on());
        assertEquals(List.of("minecraft:elytra"), List.copyOf(n.items()));
    }

    @Test
    void savedAndLoadedAgain() {
        var ids = List.of("minecraft:elytra", "othermod:thing", "minecraft:from_the_future");
        var s = ItemGuardRules.parse(ItemGuardRules.write(true, ids));
        assertTrue(s.on());
        assertEquals(ids, List.copyOf(s.items()), "order and unknown ids stay");
        assertTrue(ItemGuardRules.parse(ItemGuardRules.write(true, List.of())).items().isEmpty(), "an emptied list stays empty");
    }

    @Test
    void brokenFilesDoNoHarm() {
        for (String json : new String[]{"", "{", "[]", "null", "7", "{}", "{\"on\":\"yes\",\"items\":5}", "{\"on\":[],\"items\":{}}", "{\"on\":null,\"items\":null}"}) {
            assertEquals(ItemGuardRules.normal(), ItemGuardRules.parse(json), json);
        }
        var s = ItemGuardRules.parse("{\"new\":{\"a\":1},\"on\":true,\"items\":[null,4,[],{},\"\",\" Diamond \",\"minecraft:diamond\"]}");
        assertTrue(s.on());
        assertEquals(List.of("minecraft:diamond"), List.copyOf(s.items()));
        assertEquals(List.of("minecraft:elytra"), List.copyOf(ItemGuardRules.parse("{\"on\":true}").items()));
    }

    @Test
    void damagedFilesAreNoticed() {
        for (String json : new String[]{"", "{", "[]", "null", "7", "{\"on\":true,\"items\":5}"}) assertTrue(ItemGuardRules.broken(json), json);
        for (String json : new String[]{"{}", "{\"on\":true}", ItemGuardRules.write(true, List.of("minecraft:elytra"))}) assertFalse(ItemGuardRules.broken(json), json);
    }

    @Test
    void aNumberKeyDropsOnlyFromAFullInventory() {
        assertTrue(ItemGuardRules.swapDrops(5, 1, false));
        assertFalse(ItemGuardRules.swapDrops(5, 1, true), "the helmet goes to the inventory");
        assertFalse(ItemGuardRules.swapDrops(1, 1, false), "the two change places");
    }

    @Test
    void searchByNameAndId() {
        assertTrue(ItemGuardRules.matches("", "Diamantschwert", "minecraft:diamond_sword"));
        assertTrue(ItemGuardRules.matches(" DIAMANT", "Diamantschwert", "minecraft:diamond_sword"));
        assertTrue(ItemGuardRules.matches("diamond sword", "Diamantschwert", "minecraft:diamond_sword"));
        assertTrue(ItemGuardRules.matches("minecraft:diamond_sword", "Diamantschwert", "minecraft:diamond_sword"));
        assertFalse(ItemGuardRules.matches("diamond axe", "Diamantschwert", "minecraft:diamond_sword"));
    }

    @Test
    void hintsAreRare() {
        assertTrue(ItemGuardRules.hintDue(0, -ItemGuardRules.HINT_EVERY_MS));
        assertFalse(ItemGuardRules.hintDue(1999, 0));
        assertTrue(ItemGuardRules.hintDue(2000, 0));
    }
}
