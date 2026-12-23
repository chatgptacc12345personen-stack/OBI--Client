package de.onyx.cosmetics;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** One page of the OBI menu. The frame (ObiMenu) draws title, filters and search; the page draws what is under them. */
abstract class MenuPage {
    /** A filter over the page. */
    record Tab(String id, String name) {}

    final ObiMenu m;

    MenuPage(ObiMenu m) {
        this.m = m;
    }

    abstract String title();

    /** What the page is about, beside the title: the filters then get a row of their own. Or null. */
    String sub() {
        return null;
    }

    /** Where the middle of a message stands (Kit pixels in a 1080 high window); NaN: the page tells it itself. */
    float toast() {
        return 811;
    }

    /** A key nobody else wanted; true if the page used it. */
    boolean key(int key) {
        return false;
    }

    /** Filters; one alone is not shown. */
    List<Tab> tabs() {
        return List.of();
    }

    /** The chosen filter, kept while the game runs. */
    String tab() {
        return "";
    }

    void tab(String id) {}

    /** Has a list that can be searched and sorted. */
    boolean searches() {
        return !inside();
    }

    /** The order from A to Z changes something here. */
    boolean sorts() {
        return searches();
    }

    /** One step deeper than the list: "Zurück" leads out of it. */
    boolean inside() {
        return false;
    }

    /** No logo and a short search field in the head: the many filters need the room. */
    boolean slim() {
        return false;
    }

    /** A narrow pane at the right, so the game stays in view; the page then draws all of it but title and X. */
    boolean narrow() {
        return false;
    }

    /** What this page shows of the running game beside it. */
    LiveView.Look look() {
        return LiveView.Look.OFF;
    }

    /** The mouse wheel at this place; false: the page itself scrolls. */
    boolean scrolled(float by, float mx, float my) {
        return false;
    }

    /** The page is shown, or its filter changed. */
    void open() {}

    /** Another page is shown, or "Zurück" from inside. */
    void leave() {}

    abstract void draw(GuiGraphicsExtractor g, float x, float y, float w, float h, float a);
}
