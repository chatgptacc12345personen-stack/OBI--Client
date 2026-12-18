package de.onyx.cosmetics.wear;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

class WardrobeTest {
    @Test
    void everyPlaceHasSomethingToWear() {
        for (Wear.Slot s : Wear.Slot.values()) assertFalse(Wardrobe.of(s).isEmpty(), s.name());
        assertTrue(Wardrobe.count() > 800);
    }

    @Test
    void namesAreUniqueInTheirPlace() {
        Set<String> twice = new HashSet<>();
        for (Wear.Slot s : Wear.Slot.values()) {
            Set<String> de = new HashSet<>(), en = new HashSet<>();
            for (Wear w : Wardrobe.of(s)) {
                assertTrue(w.id.matches("[a-z0-9_]+"), w.id);
                if (!de.add(w.de)) twice.add(s + " " + w.de);
                if (!en.add(w.en)) twice.add(s + " " + w.en);
            }
        }
        assertEquals(Set.of(), twice);
    }

    /** Every thing can be drawn at rest, running and in the air, and stays small enough for high fps. */
    @Test
    void everythingDraws() {
        for (Wear.Slot s : Wear.Slot.values()) for (Wear w : Wardrobe.of(s)) {
            assertTrue(w.quads() > 10, s + " " + w.id + " is empty");
            assertTrue(w.quads() < (s == Wear.Slot.SET ? 20000 : 10000), s + " " + w.id + " has " + w.quads() + " quads");
            for (float[] k : new float[][]{{0, 0, 0}, {1.3f, 1, 0}, {3599, 0.5f, 1}}) {
                int[] n = {0};
                Wear.Now c = new Wear.Now(k[0], k[1], k[2], new Matrix4f(), new Matrix4f());
                for (boolean glass : new boolean[]{false, true}) w.draw(c, glass, (x, y, z, nx, ny, nz, argb, glow) -> {
                    n[0]++;
                    if (!Float.isFinite(x + y + z + nx + ny + nz) || Math.abs(x) + Math.abs(y) + Math.abs(z) > 12) throw new AssertionError(w.slot + " " + w.id + " at " + x + " " + y + " " + z);
                });
                assertEquals(0, n[0] % 4, w.id);
            }
        }
    }

    @Test
    void outfitsUseEveryPlaceOnce() {
        for (Wear w : Wardrobe.of(Wear.Slot.SET)) {
            Set<Wear.Slot> places = new HashSet<>();
            for (Wear p : w.pieces()) assertTrue(p.slot != Wear.Slot.SET && places.add(p.slot), w.id + " " + p.slot);
            assertTrue(places.size() > 3, w.id);
        }
    }

    @Test
    void limbsAreDrawnOnBothSides() {
        float[] range = {9, -9};
        Wardrobe.get(Wear.Slot.HANDS, "boxing").draw(new Wear.Now(0, 0, 0, new Matrix4f(), new Matrix4f()), false, (x, y, z, nx, ny, nz, argb, glow) -> {
            range[0] = Math.min(range[0], x);
            range[1] = Math.max(range[1], x);
        });
        assertTrue(range[0] < -0.4f && range[1] > 0.4f);
        assertEquals(-range[0], range[1], 1e-4);
    }

    /** scripts/shop-catalog.mjs knows everything there is to wear. */
    @Test
    void everythingHasAPrice() {
        var shop = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(WardrobeTest.class.getResourceAsStream("/assets/obi/shop.json"))).getAsJsonObject();
        Set<String> items = new HashSet<>(), sets = new HashSet<>();
        for (Wear.Slot s : Wear.Slot.values()) for (Wear w : Wardrobe.of(s)) (s == Wear.Slot.SET ? sets : items).add(s + "/" + w.id);
        assertEquals(items, shop.getAsJsonObject("items").keySet());
        assertEquals(sets, shop.getAsJsonObject("sets").keySet());
        for (String k : sets) {
            Set<String> a = new HashSet<>(), b = new HashSet<>();
            for (Wear p : Wardrobe.get(Wear.Slot.SET, k.substring(4)).pieces()) a.add(p.slot + "/" + p.id);
            shop.getAsJsonObject("sets").getAsJsonArray(k).forEach(e -> b.add(e.getAsString()));
            assertEquals(a, b, k);
        }
    }
    /** For scripts/shop-catalog.mjs (OBI_DUMP = file to write): every thing with its size and, for outfits, its pieces. */
    @Test
    void dumpForTheShop() throws java.io.IOException {
        String to = System.getenv("OBI_DUMP");
        if (to == null) return;
        StringBuilder b = new StringBuilder();
        for (Wear.Slot s : Wear.Slot.values()) for (Wear w : Wardrobe.of(s)) {
            b.append(s).append('\t').append(w.id).append('\t').append(w.de).append('\t').append(w.quads()).append('\t');
            if (s == Wear.Slot.SET) for (Wear p : w.pieces()) b.append(p.slot).append('/').append(p.id).append(' ');
            b.append('\n');
        }
        java.nio.file.Files.writeString(java.nio.file.Path.of(to), b.toString());
    }
}