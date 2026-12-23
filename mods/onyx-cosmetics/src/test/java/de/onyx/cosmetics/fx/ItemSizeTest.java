package de.onyx.cosmetics.fx;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ItemSizeTest {
    @Test
    void sizeStaysInsideTheLimits() {
        assertEquals(0.25f, ItemSize.clamp(0f));
        assertEquals(0.25f, ItemSize.clamp(-3f));
        assertEquals(2f, ItemSize.clamp(9f));
        assertEquals(1.37f, ItemSize.clamp(1.37f));
        assertEquals(1f, ItemSize.clamp(Float.NaN));
        assertEquals(1f, ItemSize.clamp(Float.POSITIVE_INFINITY));
    }

    @Test
    void bothSwitchesAreNeeded() {
        assertEquals(1f, ItemSize.factor(false, true, 2f));
        assertEquals(1f, ItemSize.factor(true, false, 2f));
        assertEquals(2f, ItemSize.factor(true, true, 2f));
    }

    @Test
    void numbersComeAfterAllItemsAndTheMarkingLast() {
        List<String> drawn = new ArrayList<>();
        DrawLater later = new DrawLater();
        later.begin(true);
        for (int i = 0; i < 2; i++) {
            String n = "" + i;
            drawn.add("item" + n);
            later.addTop(() -> drawn.add("mark" + n));
            later.add(() -> drawn.add("count" + n));
        }
        later.end();
        assertEquals(List.of("item0", "item1", "count0", "count1", "mark0", "mark1"), drawn);
        assertFalse(later.active());
        later.end();
        assertEquals(6, drawn.size());
    }

    @Test
    void aGroupThatNeverEndedIsForgotten() {
        List<String> drawn = new ArrayList<>();
        DrawLater later = new DrawLater();
        later.begin(true);
        later.add(() -> drawn.add("old"));
        later.begin(true);
        later.add(() -> drawn.add("new"));
        later.end();
        assertEquals(List.of("new"), drawn);
        later.begin(false);
        assertFalse(later.active());
    }
}
