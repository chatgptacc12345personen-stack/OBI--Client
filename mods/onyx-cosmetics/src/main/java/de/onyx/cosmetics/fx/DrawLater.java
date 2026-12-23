package de.onyx.cosmetics.fx;

import java.util.ArrayList;
import java.util.List;

/**
 * Collects drawing steps of a group of slots and runs them once all items are drawn, so an enlarged item never
 * covers the count or durability bar of its neighbour. Outside of a group nothing is held back.
 */
public final class DrawLater {
    private final List<Runnable> steps = new ArrayList<>(), top = new ArrayList<>();
    private boolean active;

    /** Starts a group; with wanted = false everything is drawn at once as usual. */
    public void begin(boolean wanted) {
        active = wanted;
        if (steps.isEmpty() && top.isEmpty()) return;
        // left over from a group another mod cut short
        steps.clear();
        top.clear();
    }

    public boolean active() {
        return active;
    }

    public void add(Runnable step) {
        steps.add(step);
    }

    /** Drawn after all other steps (the marking of the slot under the mouse). */
    public void addTop(Runnable step) {
        top.add(step);
    }

    /** Ends the group and draws what was held back, in the order it came. */
    public void end() {
        if (!active) return;
        active = false;
        for (Runnable r : steps) r.run();
        for (Runnable r : top) r.run();
        steps.clear();
        top.clear();
    }
}
