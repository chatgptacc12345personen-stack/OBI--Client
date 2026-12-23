package de.onyx.cosmetics;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/** The items that can have a design as tiles; beside them the chosen one with its styles, colours and its protection. */
final class ItemsPage extends CardPage {
    static final float LIST = 900, DX = 924, DW = 400, DH = 628, IN = 368;
    private static final float TW = 114, TH = 84, GX = 13, GY = 10;
    static final float NAME_W = TW - 10;
    private static String group = "all";
    /** 0 styles, 1 colours, 2 your own colours. */
    private static int part;
    private static int colour;
    private final GlassUi.Scroll scroll = new GlassUi.Scroll();
    private ObiImages.Image last;
    private boolean told;
    private final GlassUi.Names names = new GlassUi.Names(NAME_W, 15);
    /** Where the open item is drawn, and the end of its choices. */
    private float dx, dy, end;

    ItemsPage(ObiMenu m) {
        super(m);
    }

    @Override
    String title() {
        return "Items";
    }

    @Override
    boolean slim() {
        return true;
    }

    @Override
    int columns() {
        return 4;
    }

    @Override
    List<Tab> tabs() {
        List<Tab> out = new ArrayList<>();
        out.add(new Tab("all", Ui.tr("Alle", "All")));
        ItemDesigns.GROUPS.forEach((id, n) -> {
            if (ItemDesigns.SLOTS.stream().anyMatch(s -> s.group().equals(id))) out.add(new Tab(id, Ui.tr(n[0], n[1])));
        });
        out.add(new Tab("guard", Ui.tr("Geschützt", "Protected")));
        return out;
    }

    @Override
    String tab() {
        return group;
    }

    @Override
    void tab(String id) {
        group = id;
    }

    @Override
    String none() {
        return group.equals("guard") ? Ui.tr("Noch nichts geschützt", "Nothing protected yet") : null;
    }

    @Override
    void open() {
        super.open();
        if (!ItemDesigns.SLOTS.isEmpty()) item(ObiItems.open != null ? ObiItems.open : ItemDesigns.slot("totem"));
    }

    void item(ItemDesigns.Slot s) {
        ObiItems.open(s);
        last = null;
        scroll.zero();
    }

    void part(int p) {
        part = p;
        scroll.zero();
    }

    private static String look(ItemDesigns.Design d) {
        ItemDesigns.Style s = d == null ? null : ItemDesigns.style(d.style());
        return d == null ? "Minecraft" : s == null ? Ui.tr("Selbst gemalt", "Hand-painted") : s.name();
    }

    private static String second(ItemDesigns.Slot s) {
        List<String> ids = ObiItems.ids(s);
        if (ids.isEmpty()) return look(ItemDesigns.of(s.id()));
        return switch (ItemGuard.state(ids)) {
            case ON -> Ui.tr("Geschützt", "Protected");
            case PART -> Ui.tr("Teilweise", "Partly");
            case OFF -> Ui.tr("Droppbar", "Droppable");
        };
    }

    /** The real item with the player's resource pack while it has no design; false: not painted yet. */
    private static boolean picture(GuiGraphicsExtractor g, ItemDesigns.Slot s, ItemDesigns.Design d, float cx, float cy, float size, float a) {
        ItemStack st = ObiItems.stack(s);
        if (d == null && !st.isEmpty() && !ItemDesigns.waits(s)) {
            if (a > 0.5f) {
                GlassUi.clip(g, cx - size / 2f + 2.5f, cy - size / 2f + 2.5f, size - 5, size - 5); // drawn this large, pixels of its neighbour in the item atlas show at the edge
                GlassUi.item(g, st, cx, cy, size);
                g.disableScissor();
            }
            return true;
        }
        ObiImages.Image p = ItemDesigns.picture(s, d);
        if (p != null) GlassUi.picture(g, p, cx - size / 2f, cy - size / 2f, size, size, 0, a);
        return p != null;
    }

    @Override
    List<Card> cards() {
        List<Card> out = new ArrayList<>();
        for (ItemDesigns.Slot s : ItemDesigns.SLOTS) {
            if (!group.equals("all") && !group.equals(s.group()) && !(group.equals("guard") && ItemGuard.state(ObiItems.ids(s)) != ItemGuard.Share.OFF)) continue;
            out.add(new Card("item" + s.id(), s.name(), (g, cx, cy, zoom, over, i, a) -> picture(g, s, ItemDesigns.of(s.id()), cx, cy, 96 * zoom, a),
                () -> ObiItems.open == s, () -> item(s), null, false, () -> second(s)));
        }
        return out;
    }

    @Override
    boolean scrolled(float by, float mx, float my) {
        if (!GlassUi.over(mx, my, dx, dy, DW, DH)) return false;
        scroll.by(by);
        return true;
    }

    @Override
    void draw(GuiGraphicsExtractor g, float x, float y, float w, float h, float a) {
        super.draw(g, x, y, LIST, DH, a);
        if (ObiItems.open != null) detail(g, x + DX, y, a);
    }

    // ------------------------------------------------------------------ the chosen item

    /** Something was changed: it works, but the game loads its textures only when the menu is closed. */
    private void used(String choice, Runnable r) {
        ObiItems.change(choice, () -> {
            r.run();
            if (!told) ObiShop.say(Ui.tr("Im Spiel zu sehen, sobald du das Menü schließt", "Visible in game once you close the menu"));
            told = true;
        });
    }

    private static String name(ItemDesigns.Design d) {
        if (d == null) return Ui.tr("Minecraft-Look", "Minecraft look");
        if (d.own() != null) return look(d);
        String c = Ui.tr("Eigene Farben", "Your colours");
        for (ItemDesigns.Palette p : ItemDesigns.PALETTES) if (p.c1() == d.c1() && p.c2() == d.c2()) c = p.name();
        return look(d) + " · " + c;
    }

    private void detail(GuiGraphicsExtractor g, float x, float y, float a) {
        dx = x;
        dy = y;
        ItemDesigns.Slot s = ObiItems.open;
        ItemDesigns.Design used = ObiItems.used(), d = ObiItems.dragging ? ObiItems.draft() : used;
        GlassUi.tile(g, x, y, DW, DH, GlassUi.TILE_R, 0f, 0f, a);
        float cx = x + DW / 2f, in = x + 16;
        if (d == null && !ObiItems.stack(s).isEmpty() && !ItemDesigns.waits(s)) picture(g, s, null, cx, y + 70, 112, a);
        else {
            ObiImages.Image p = ItemDesigns.picture(s, d);
            if (p != null) last = p;
            if (last != null) GlassUi.picture(g, last, cx - 56, y + 14, 112, 112, 0, a);
        }
        GlassUi.textC(g, Kit.fit(s.name(), IN, 20, true), cx, y + 146, 20, GlassUi.WHITE, a);
        String state = name(d);
        GlassUi.textC(g, Kit.fit(state, IN, 15, false), cx, y + 168, 15, GlassUi.WHITE, a);
        String[] parts = {Ui.tr("Stil", "Style"), Ui.tr("Farben", "Colours"), Ui.tr("Eigene", "Custom")};
        float sum = -8;
        for (String p : parts) sum += GlassUi.pillW(p) + 8;
        float px = cx - sum / 2f;
        for (int i = 0; i < 3; i++) {
            int n = i;
            float w = GlassUi.pillW(parts[i]);
            GlassUi.pill(g, px, y + 186, parts[i], m.soft("part" + i, m.zone(px, y + 186, w, GlassUi.PILL_H, () -> part(n)), 70f), m.soft("onpart" + i, part == i, 80f), a);
            px += w + 8;
        }
        // from the bottom up: what is not there gives its place to the choices
        boolean ask = ObiItems.asking();
        String reset = ask ? Ui.tr("Eigenes Bild löschen?", "Delete own picture?") : Ui.tr("Minecraft-Look", "Minecraft look");
        float ry = y + 562, dim = used == null ? a * 0.45f : a;
        GlassUi.button(g, in, ry, IN, 50, reset, m.soft("itemreset", used != null && m.zone(in, ry, IN, 50, () -> {
            if (ObiItems.asking()) ObiItems.reset();
            else used("minecraft", () -> ItemDesigns.choose(s, null));
        }), 70f), dim);
        float row = y + 502;
        List<String> ids = ObiItems.ids(s);
        if (!ids.isEmpty()) {
            ItemGuard.Share is = ItemGuard.state(ids);
            String label = is == ItemGuard.Share.PART ? Ui.tr("Teilweise gesperrt", "Partly locked") : Ui.tr("Droppen sperren", "Lock dropping");
            GlassUi.switchRow(g, in, row, IN, 50, label, 34, m.soft("onlock", is == ItemGuard.Share.ON, 90f), m.soft("lock", m.zone(in, row, IN, 50, () -> lock(ids, is != ItemGuard.Share.ON)), 70f), a);
            MenuPictures.shield(g, in + 28, row + 25, 34, a);
            row -= 60;
        }
        if (ObiItems.moves()) {
            GlassUi.switchRow(g, in, row, IN, 50, Ui.tr("Bewegt sich", "It moves"), 0, m.soft("onmove", used.move(), 90f), m.soft("move", m.zone(in, row, IN, 50, () -> used("move", () -> {
                ObiItems.move = !used.move();
                ObiItems.use();
            })), 70f), a);
            row -= 60;
        }
        end = row + 48;
        if (part == 2) own(g, in, y + 246, a);
        else choices(g, in, y + 246, end, a);
    }

    private static void lock(List<String> ids, boolean on) {
        boolean was = ItemGuard.isOn();
        ItemGuard.set(ids, on);
        if (on && !was) ObiShop.say(Ui.tr("Item-Schutz ist jetzt an", "Item protection is now on"));
    }

    private void own(GuiGraphicsExtractor g, float x, float y, float a) {
        for (int i = 0; i < 2; i++) {
            int n = i;
            float bx = x + i * 190;
            GlassUi.tile(g, bx, y, 178, 44, 22, m.soft("col" + i, m.zone(bx, y, 178, 44, () -> colour = n), 70f), m.soft("oncol" + i, colour == i, 70f), a);
            GlassUi.dot(g, bx + 26, y + 22, 26, ObiItems.COLOURS[i].rgb(), 0f, 0f, a);
            GlassUi.text(g, Ui.b(Ui.tr("Farbe ", "Colour ") + (i + 1)), bx + 50, y + 22, 16, GlassUi.WHITE, a);
        }
        ObiItems.COLOURS[colour].draw(m, g, x, y + 56, IN, a, () -> ObiItems.dragging = true, () -> {
            ObiItems.dragging = false;
            used("own" + ObiItems.COLOURS[0].rgb() + '/' + ObiItems.COLOURS[1].rgb(), ObiItems::use);
        });
    }

    /** Styles or colours, each with this item in it. */
    private void choices(GuiGraphicsExtractor g, float x, float top, float bottom, float a) {
        ItemDesigns.Slot s = ObiItems.open;
        ItemDesigns.Design used = ObiItems.used(), d = ObiItems.draft();
        List<ItemDesigns.Style> styles = part == 0 ? ItemDesigns.styles(s) : null;
        int n = part == 0 ? styles.size() : ItemDesigns.PALETTES.size();
        float h = bottom - top, total = (n + 2) / 3 * (TH + GY) - GY;
        scroll.run(total - h, m.dt());
        GlassUi.clip(g, x - 4, top - 2, IN + 8, h + 4);
        for (int i = 0; i < n; i++) {
            float tx = x + i % 3 * (TW + GX), ty = top + i / 3 * (TH + GY) - scroll.at();
            if (ty > bottom || ty + TH < top) continue;
            String id, name;
            boolean sel;
            ItemDesigns.Design look;
            Runnable act;
            if (part == 0) {
                ItemDesigns.Style st = styles.get(i);
                id = st.id();
                name = st.name();
                sel = used != null && used.style().equals(id);
                look = new ItemDesigns.Design(id, d.c1(), d.c2(), false);
                act = () -> ObiItems.style = st.id();
            } else {
                ItemDesigns.Palette p = ItemDesigns.PALETTES.get(i);
                id = p.id();
                name = p.name();
                look = new ItemDesigns.Design(d.style(), p.c1(), p.c2(), false);
                sel = look.like(used);
                act = () -> ObiItems.colours(p.c1(), p.c2());
            }
            float zy = Math.max(ty, top), hv = m.soft("choice" + part + id, m.zone(tx, zy, TW, Math.min(ty + TH, bottom) - zy, () -> used(part + id, () -> {
                act.run();
                ObiItems.use();
            })), 70f);
            GlassUi.tile(g, tx, ty, TW, TH, 22, hv, m.soft("onchoice" + part + id, sel, 80f), a);
            ObiImages.Image im = ItemDesigns.picture(s, look);
            GlassUi.Lines l = names.of(name);
            boolean two = l.text().length > 1;
            float k = (two ? 42 : 50) + 5 * hv;
            if (im != null) GlassUi.picture(g, im, tx + TW / 2f - k / 2f, ty + (two ? 28 : 33) - k / 2f, k, k, 0, a);
            GlassUi.lines(g, l, tx + TW / 2f, ty + (two ? 66 : 70), a);
        }
        g.disableScissor();
        GlassUi.bar(g, x + IN + 5, top, h, total, scroll.at(), a);
    }

    // ------------------------------------------------------------------ game tests

    /** Where this style or palette is right now, {x, y}, scrolled into view. */
    float[] choice(int i) {
        float ty = i / 3 * (TH + GY);
        scroll.to(ty);
        scroll.run((((part == 0 ? ItemDesigns.styles(ObiItems.open).size() : ItemDesigns.PALETTES.size()) + 2) / 3) * (TH + GY) - GY - (end - dy - 246), 10000);
        return new float[]{dx + 16 + i % 3 * (TW + GX) + TW / 2f, dy + 246 + ty - scroll.at() + TH / 2f};
    }

    /** The left upper corner of the open item. */
    float[] corner() {
        return new float[]{dx, dy};
    }
}
