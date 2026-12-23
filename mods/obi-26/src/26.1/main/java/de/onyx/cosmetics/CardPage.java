package de.onyx.cosmetics;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** A page of tiles: picture, name, and either a switch or a mark on what is chosen. */
abstract class CardPage extends MenuPage {
    /** Draws the picture of a tile around cx, cy; zoom grows under the mouse, i = which of the visible tiles. */
    interface Picture {
        void draw(GuiGraphicsExtractor g, float cx, float cy, float zoom, boolean over, int i, float a);
    }

    /** flip: the switch, null = none; locked: not set up, a lock stands in for the switch; more: a smaller line under the name, or null. */
    record Card(String key, String name, Picture pic, BooleanSupplier on, Runnable click, Runnable flip, boolean locked, Supplier<String> more) {
        Card(String key, String name, Picture pic, BooleanSupplier on, Runnable click, Runnable flip, boolean locked) {
            this(key, name, pic, on, click, flip, locked, null);
        }
    }

    private List<Card> cards = List.of(), shown = List.of();
    private String shownFor;

    CardPage(ObiMenu m) {
        super(m);
    }

    abstract List<Card> cards();

    int columns() {
        return 6;
    }

    /** How high a tile is. */
    float cardH() {
        return GlassUi.TILE_H;
    }

    /** What to say when the list is empty, or null. */
    String none() {
        return null;
    }

    /** A line under a short list, or null. */
    String hint() {
        return null;
    }

    @Override
    void open() {
        cards = cards();
        shownFor = null;
    }

    int count() {
        return cards.size();
    }

    private List<Card> shown() {
        String q = m.query().trim().toLowerCase(Locale.ROOT), k = q + m.sorted();
        if (k.equals(shownFor)) return shown;
        shownFor = k;
        List<Card> out = new ArrayList<>();
        for (Card c : cards) if (c.name().toLowerCase(Locale.ROOT).contains(q)) out.add(c);
        if (m.sorted()) out.sort(Comparator.comparing(c -> c.name().toLowerCase(Locale.ROOT)));
        return shown = out;
    }

    /** Where the tile with this name is right now: {x, y, width}, or null (game tests click there). */
    float[] at(String key) {
        for (int i = 0; i < shown().size(); i++) if (shown().get(i).key().equals(key)) return new float[]{gx + i % columns() * (cw + GlassUi.TILE_GAP), gy + i / columns() * (cardH() + GlassUi.TILE_GAP) - m.scroll(), cw};
        return null;
    }

    /** Game tests: the tiles in their order. */
    List<String> keys() {
        return shown().stream().map(Card::key).toList();
    }

    private float gx, gy, cw;

    @Override
    void draw(GuiGraphicsExtractor g, float x, float y, float w, float h, float a) {
        List<Card> list = shown();
        int cols = columns();
        float ch = cardH(), step = ch + GlassUi.TILE_GAP, total = (list.size() + cols - 1) / cols * step - GlassUi.TILE_GAP, max = Math.max(0f, total - h);
        gx = x;
        gy = y;
        cw = (w - (cols - 1) * GlassUi.TILE_GAP) / cols;
        m.scrollTo(max);
        // only what sticks out is cut off, so growing pictures at the edge stay whole
        g.enableScissor((int) Math.floor((x - 20) * Kit.U), (int) Math.floor((y - 6) * Kit.U), (int) Math.ceil((x + w + 20) * Kit.U), (int) Math.ceil((y + h + 6) * Kit.U));
        for (int i = 0; i < list.size(); i++) {
            float ty = y + i / cols * step - m.scroll();
            if (ty > y + h || ty + ch < y) continue;
            tile(g, list.get(i), i, x + i % cols * (cw + GlassUi.TILE_GAP), ty, cw, a, y, y + h);
        }
        String s = list.isEmpty() ? cards.isEmpty() && none() != null ? none() : Ui.tr("Nichts gefunden", "Nothing found") : m.query().isEmpty() ? hint() : null;
        if (s != null) {
            List<String> l = ObiNews.wrap(s, w - 80, 19, 3);
            float sy = list.isEmpty() ? y + h / 2f - 20 : y + total + 60;
            for (int i = 0; i < l.size(); i++) GlassUi.textC(g, Ui.t(l.get(i)), x + w / 2f, sy + i * 28, 19, GlassUi.WHITE, a);
        }
        g.disableScissor();
        GlassUi.bar(g, x + w + 14, y, h, total, m.scroll(), a);
    }

    /** One tile; only what lies between top and bottom can be seen and pressed. */
    void tile(GuiGraphicsExtractor g, Card c, int i, float x, float y, float w, float a, float top, float bottom) {
        float zy = Math.max(y, top), zh = Math.min(y + GlassUi.TILE_H, bottom) - zy;
        boolean over = m.zone(x, zy, w, zh, c.click()), is = c.on().getAsBoolean();
        float hv = m.soft("card" + c.key(), over, 80f), on = m.soft("on" + c.key(), is, 90f), cx = x + w / 2f;
        GlassUi.tile(g, x, y, w, GlassUi.TILE_H, GlassUi.TILE_R, hv, c.flip() == null && !c.locked() ? on : 0f, a);
        boolean two = c.more() != null;
        c.pic().draw(g, cx, y + (two ? 70 : 86), 1f + (two ? 0.08f : 0.12f) * hv, over, i, a * (c.locked() ? 0.7f : c.flip() != null ? 0.62f + 0.38f * on : 1f));
        float px = GlassUi.fitPx(c.name(), w - 20, 17, 13);
        GlassUi.textC(g, Kit.fit(c.name(), w - 20, px, true), cx, y + (two ? 142 : GlassUi.TILE_H - 28), px, GlassUi.WHITE, a);
        if (two) GlassUi.textC(g, Kit.fit(c.more().get(), w - 20, 15, false), cx, y + 166, 15, GlassUi.WHITE, a);
        if (c.locked()) GlassUi.icon(g, "lock", x + w - 28, y + 28, 18, a * 0.9f);
        else if (c.flip() != null) {
            float tx = x + w - 15 - GlassUi.TOGGLE_W, ty = y + 13, cy = Math.max(ty - 9, top);
            m.zone(tx - 9, cy, GlassUi.TOGGLE_W + 20, Math.min(ty + GlassUi.TOGGLE_H + 9, bottom) - cy, c.flip());
            GlassUi.toggle(g, tx, ty, GlassUi.TOGGLE_W, GlassUi.TOGGLE_H, on, a);
        }
    }
}
