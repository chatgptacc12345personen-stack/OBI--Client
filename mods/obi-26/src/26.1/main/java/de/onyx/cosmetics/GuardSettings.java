package de.onyx.cosmetics;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** "Item-Schutz": all items as a list to search, a click protects one or lets it go; beside it your inventory with the protected ones marked. */
final class GuardSettings extends SettingsPanel {
    private static final int COLS = 3;
    private static final float GAP = 11.5f, CW = (IN - (COLS - 1) * GAP) / COLS, CH = 162, STEP = CH + GAP, LIST = 336, END = 890;
    private final Features.Feature f;
    private String query = "";
    private boolean only;
    private float scroll, goal;
    /** The first click on the reset asks, until then the second one counts. */
    private long sure;

    /** What the list shows and in which order: only sorted anew for another search, so nothing jumps under the mouse. */
    private List<Line> list;
    private Language language;

    private record Line(ItemGuard.Entry item, ItemStack stack, List<String> name) {}

    GuardSettings(ObiMenu m, Features.Feature f) {
        super(m);
        this.f = f;
    }

    @Override
    boolean tall() {
        return true;
    }

    @Override
    float lift() {
        return 14f;
    }

    @Override
    String name() {
        return f.name();
    }

    @Override
    String about() {
        return Features.about(f.id());
    }

    @Override
    Boolean on() {
        return ItemGuard.isOn();
    }

    @Override
    void flip() {
        ItemGuard.setOn(!ItemGuard.isOn());
    }

    @Override
    void picture(GuiGraphicsExtractor g, float cx, float cy, float a) {
        MenuPictures.feature(g, f.id(), cx, cy, 1f, 1f, false, a);
    }

    // ------------------------------------------------------------------ search and list

    @Override
    boolean searches() {
        return true;
    }

    @Override
    String query() {
        return query;
    }

    @Override
    void query(String q) {
        query = q;
        anew();
    }

    void only(boolean o) {
        only = o;
        anew();
    }

    private void anew() {
        list = null;
        scroll = goal = 0;
    }

    @Override
    void scrolled(float by) {
        goal -= by;
    }

    private List<Line> list() {
        if (list != null && language == Language.getInstance()) return list;
        language = Language.getInstance();
        Set<String> mine = new HashSet<>();
        var player = Minecraft.getInstance().player;
        if (player != null) for (int i = 0; i < player.getInventory().getContainerSize(); i++) if (!player.getInventory().getItem(i).isEmpty()) mine.add(id(player.getInventory().getItem(i)));
        List<ItemGuard.Entry> hits = new ArrayList<>(ItemGuard.search(query, only));
        Map<String, Integer> rank = new HashMap<>();
        for (ItemGuard.Entry e : hits) rank.put(e.id(), ItemGuard.has(e.id()) ? 0 : mine.contains(e.id()) ? 1 : 2);
        hits.sort(Comparator.comparing(e -> rank.get(e.id())));
        list = new ArrayList<>(hits.size());
        for (ItemGuard.Entry e : hits) list.add(new Line(e, e.item() == null ? ItemStack.EMPTY : ObiItems.stack(e.item()), null));
        return list;
    }

    private static String id(ItemStack s) {
        return BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
    }

    private static void toggle(String id) {
        if (!ItemGuard.remove(id)) ItemGuard.add(id);
    }

    /** Where the tile of this item is right now, {x, y}, or null (game tests click there). */
    float[] at(String id) {
        List<Line> l = list();
        for (int i = 0; i < l.size(); i++) if (l.get(i).item().id().equals(id)) return new float[]{left() + i % COLS * (CW + GAP), ObiMenu.top() + 80 + LIST + i / COLS * STEP - scroll};
        return null;
    }

    /** Game tests: the ids in their order. */
    List<String> ids() {
        return list().stream().map(l -> l.item().id()).toList();
    }

    // ------------------------------------------------------------------ drawing

    @Override
    void body(GuiGraphicsExtractor g, float x, float y, float a) {
        float top = ObiMenu.top() + 80;
        boolean is = ItemGuard.isOn();
        float dim = dim(is, a);
        boolean typing = m.shows(this) && (m.typing() || !query.isEmpty());
        GlassUi.search(g, x, top + 212, IN, query, Ui.tr("Item suchen", "Search item"), typing, m.soft("guardsearch", m.zone(x, top + 212, IN, GlassUi.BUTTON_H, m::startTyping), 70f), a);

        String[] tabs = {Ui.tr("Alle", "All"), Ui.tr("Geschützt", "Protected") + " (" + ItemGuard.items().size() + ")"};
        float px = x, py = top + 273;
        for (int i = 0; i < 2; i++) {
            boolean o = i == 1;
            float w = GlassUi.pillW(tabs[i]);
            GlassUi.pill(g, px, py, tabs[i], m.soft("guard" + i, m.zone(px, py, w, GlassUi.PILL_H, () -> only(o)), 70f), m.soft("onguard" + i, only == o, 80f), a);
            px += w + 8;
        }
        boolean ask = Kit.ms() < sure;
        String s = ask ? Ui.tr("Wirklich?", "Sure?") : Ui.tr("Zurücksetzen", "Reset");
        float w = GlassUi.buttonW(Ui.tr("Zurücksetzen", "Reset"));
        GlassUi.button(g, x + IN - w, py, w, GlassUi.PILL_H, s, m.soft("guardreset", is && m.zone(x + IN - w, py, w, GlassUi.PILL_H, () -> reset(ask)), 70f), dim);

        tiles(g, x, top + LIST, top + END, is, a, dim);
        if (a > 0.5f && LiveView.possible()) inventory(g, is, a);
    }

    /** Only the elytra again; asks first when more than one would be lost. */
    private void reset(boolean asked) {
        if (!asked && ItemGuard.items().size() > 1) {
            sure = Kit.ms() + 3000;
            return;
        }
        sure = 0;
        boolean was = ItemGuard.isOn();
        ItemGuard.reset();
        ItemGuard.setOn(was);
        anew();
    }

    private void tiles(GuiGraphicsExtractor g, float x, float top, float bottom, boolean is, float a, float dim) {
        List<Line> l = list();
        float h = bottom - top, total = (l.size() + COLS - 1) / COLS * STEP - GAP, max = Math.max(0f, total - h);
        goal = Math.max(0f, Math.min(goal, max));
        scroll = Math.min(max, scroll + (goal - scroll) * Math.min(1f, m.dt() / 70f));
        if (Math.abs(goal - scroll) < 0.3f) scroll = goal;
        if (l.isEmpty()) {
            GlassUi.textC(g, Ui.t(only && query.isEmpty() ? Ui.tr("Noch nichts geschützt", "Nothing protected yet") : Ui.tr("Nichts gefunden", "Nothing found")), x + IN / 2f, top + h / 2f, 19, GlassUi.WHITE, a);
            return;
        }
        g.enableScissor((int) Math.floor((x - 6) * Kit.U), (int) Math.floor(top * Kit.U), (int) Math.ceil((x + IN + 6) * Kit.U), (int) Math.ceil(bottom * Kit.U));
        // only the rows that can be seen
        int from = Math.max(0, (int) (scroll / STEP)) * COLS, to = Math.min(l.size(), ((int) ((scroll + h) / STEP) + 1) * COLS);
        for (int i = from; i < to; i++) {
            Line o = l.get(i);
            if (o.name() == null) l.set(i, o = new Line(o.item(), o.stack(), ObiNews.wrap(o.item().name(), CW - 14, 15, 2)));
            String id = o.item().id();
            float tx = x + i % COLS * (CW + GAP), ty = top + i / COLS * STEP - scroll, zy = Math.max(ty, top), cx = tx + CW / 2f;
            boolean has = ItemGuard.has(id), over = is && m.zone(tx, zy, CW, Math.min(ty + CH, bottom) - zy, () -> toggle(id));
            float on = m.soft("onitem" + id, has, 90f);
            GlassUi.tile(g, tx, ty, CW, CH, 30, m.soft("item" + id, over, 70f), on, dim);
            if (a > 0.5f && !o.stack().isEmpty()) GlassUi.item(g, o.stack(), cx, ty + 46, 60);
            for (int k = 0; k < o.name().size(); k++) {
                String t = o.name().get(k);
                float size = GlassUi.fitPx(t, CW - 14, 15, 11);
                GlassUi.textC(g, Kit.fit(t, CW - 14, size, true), cx, ty + (o.name().size() == 1 ? 102 : 93 + 18 * k), size, GlassUi.WHITE, dim);
            }
            GlassUi.textC(g, Ui.t(has ? Ui.tr("Geschützt", "Protected") : Ui.tr("Droppbar", "Can be dropped")), cx, ty + 140, 15, GlassUi.WHITE, dim);
            if (on > 0.01f) GlassUi.icon(g, "lock", tx + CW - 24, ty + 24, 20, dim * on);
        }
        g.disableScissor();
        if (max > 1f) {
            float bar = Math.max(50f, h * h / total);
            LiquidGlass.fill(g, x + IN + 13, top + (h - bar) * (scroll / max), 6, bar, 3, Kit.al(0x70FFFFFF, a));
        }
    }

    /** Your own inventory, only to look at and to choose from: nothing in it is moved. */
    private void inventory(GuiGraphicsExtractor g, boolean is, float a) {
        float free = Kit.WM - RIGHT, k = Math.min(1f, (free - 40) / 909f), w = 909 * k, h = 486 * k, x = (free - w) / 2f, y = (Kit.HM - h) / 2f, slot = 78 * k, step = 86 * k;
        LiquidGlass.pane(g, x, y, w, h, 44 * k, a);
        float ax = x + 24 * k, ix = x + 119 * k, oy = y + 24 * k, iy = oy + 95 * k, hot = iy + 3 * step + 6 * k;
        GlassUi.text(g, Ui.b(Ui.tr("Dein Inventar", "Your inventory")), ix + 4, oy + 24 * k, 22 * k, GlassUi.WHITE, a);
        GlassUi.text(g, Ui.t(is ? Ui.tr("Klick ein Item an, um es zu schützen oder freizugeben.", "Click an item to protect it or let it go.") : Ui.tr("Schalte den Item-Schutz oben rechts ein.", "Switch on the item guard at the top right.")), ix + 4, oy + 54 * k, 17 * k, GlassUi.WHITE, a);
        var player = Minecraft.getInstance().player;
        slot(g, player.getOffhandItem(), ax, oy, slot, is, a, 40);
        EquipmentSlot[] worn = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int i = 0; i < 4; i++) slot(g, player.getItemBySlot(worn[i]), ax, i == 3 ? hot : iy + i * step, slot, is, a, 36 + i);
        for (int i = 0; i < 36; i++) slot(g, player.getInventory().getItem(i), ix + i % 9 * step, i < 9 ? hot : iy + (i / 9 - 1) * step, slot, is, a, i);
    }

    private void slot(GuiGraphicsExtractor g, ItemStack s, float x, float y, float size, boolean is, float a, int i) {
        String id = s.isEmpty() ? null : id(s);
        boolean over = is && id != null && m.zone(x, y, size, size, () -> toggle(id)), mark = is && ItemGuard.guarded(s);
        GlassUi.tile(g, x, y, size, size, size * 0.24f, m.soft("slot" + i, over, 70f), 0f, a);
        if (id == null) return;
        GlassUi.item(g, s, x + size / 2f, y + size / 2f, size * 0.77f);
        GlassUi.numbers(g, s, x + size / 2f, y + size / 2f, size * 0.77f);
        if (!mark) return;
        int c = 0xFF000000 | LiquidGlass.VIOLET;
        LiquidGlass.ring(g, x, y, size, size, size * 0.24f, 3f, Kit.al(c, a), Kit.al(c, a));
        float r = size * 0.32f;
        LiquidGlass.fill(g, x + size - r - 3, y + 3, r, r, r / 2f, Kit.al(c, a));
        GlassUi.icon(g, "lock", x + size - r / 2f - 3, y + 3 + r / 2f, r * 0.62f, a);
    }
}
