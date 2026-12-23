package de.onyx.cosmetics;

import de.onyx.cosmetics.wear.Wardrobe;
import de.onyx.cosmetics.wear.Wear;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;
import com.mojang.blaze3d.platform.InputConstants;

/**
 * What you wear: every place with its switch, you in the middle, your armour at the right. A place opens its things as
 * small tiles; the search goes through all places at once. What is not yours yet is only tried on.
 */
final class OutfitPage extends MenuPage {
    private static final Wear.Slot[] PLACES = {Wear.Slot.SET, Wear.Slot.WINGS, Wear.Slot.CAPE, Wear.Slot.HAT, Wear.Slot.HALO, Wear.Slot.FACE, Wear.Slot.NECK, Wear.Slot.BACK, Wear.Slot.SHOULDER, Wear.Slot.HANDS, Wear.Slot.FEET, Wear.Slot.PET, Wear.Slot.AURA};
    /** Launcher features that belong to the look as well. */
    private static final String[] MORE = {"back", "skin"};
    private static final float ROW = 74, ROW_STEP = 84, LIST = 380, TW = 128, TH = 136, GAP = 16, GRID = 154, GRID_H = 478, ALL = 844, PH = 40;
    private static final int COLS = 6;
    /** 0 all, 1 yours, 2 to buy; kept while the game runs. */
    private static int filter;
    private static boolean cheap;

    private final GlassUi.Names names = new GlassUi.Names(TW - 14, 15);
    private boolean things;
    private float spin, turn = Float.NaN, gx, gy;
    private long pressed;
    private List<Wear> shown = List.of();
    private String shownFor;
    /** The width of the button of every place, and where the second row begins. */
    private final float[] wide = new float[PLACES.length];
    private int second;

    OutfitPage(ObiMenu m) {
        super(m);
    }

    /** "Outfits" would stand in the outfit. */
    private static String name(Wear.Slot s) {
        return s == Wear.Slot.SET ? "Sets" : Outfit.name(s);
    }

    @Override
    String title() {
        return things ? name(ObiWardrobe.slot) : "Outfit";
    }

    @Override
    String sub() {
        return things ? null : Ui.tr("Zieh an deiner Figur, um sie zu drehen", "Drag your figure to turn it");
    }

    /** The place that is open or was open last. */
    @Override
    String tab() {
        return ObiWardrobe.slot.name();
    }

    @Override
    void tab(String id) {
        place(Wear.Slot.valueOf(id));
    }

    @Override
    boolean searches() {
        return true;
    }

    /** The places keep their order; only things can be sorted. */
    @Override
    boolean sorts() {
        return list();
    }

    @Override
    boolean inside() {
        return things;
    }

    @Override
    float toast() {
        return Outfit.trying != null ? Float.NaN : list() ? 811 : 700;
    }

    @Override
    void open() {
        shownFor = null;
        // two rows as even as possible, each as wide as the tiles
        float all = 0, first = 0, best = Float.MAX_VALUE;
        for (int i = 0; i < PLACES.length; i++) all += wide[i] = Kit.width(Ui.b(name(PLACES[i])), 15) + 48;
        for (int i = 0; i < PLACES.length; i++) {
            first += wide[i];
            float most = Math.max(first + i * 6, all - first + (PLACES.length - i - 2) * 6);
            if (most >= best) continue;
            best = most;
            second = i + 1;
        }
        for (int r = 0; r < 2; r++) {
            int from = r == 0 ? 0 : second, to = r == 0 ? second : PLACES.length;
            float sum = (to - from - 1) * 6;
            for (int i = from; i < to; i++) sum += wide[i];
            for (int i = from; i < to; i++) wide[i] += (ALL - sum) / (to - from);
        }
    }

    @Override
    void leave() {
        things = false;
        Outfit.stopTrying();
    }

    /** Opens the things of a place. */
    void place(Wear.Slot s) {
        ObiWardrobe.slot = s;
        things = true;
        Outfit.stopTrying();
        m.clear();
        m.fresh();
    }

    /** The tiles are shown: a place is open, or something is searched. */
    private boolean list() {
        return things || !m.query().isBlank();
    }

    @Override
    boolean key(int key) {
        if (!list()) return false;
        float page = 3 * (TH + GAP);
        switch (key) {
            case InputConstants.KEY_PAGEUP -> m.scrollBy(-page);
            case InputConstants.KEY_PAGEDOWN -> m.scrollBy(page);
            case InputConstants.KEY_HOME -> m.scrollBy(-1e6f);
            case InputConstants.KEY_END -> m.scrollBy(1e6f);
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    void draw(GuiGraphicsExtractor g, float x, float y, float w, float h, float a) {
        if (list()) {
            things(g, x, y, a);
            fitting(g, x + 888, y, a);
        } else {
            Outfit.stopTrying(); // the search was emptied
            places(g, x, y, h - 8, a);
            figure(g, x + 396, y, 542, 566, false, a);
            both(g, x + 457, y + 582, 200, 20, a);
            undo(g, x + 667, y + 520, a);
            Minecraft mc = Minecraft.getInstance();
            if (LiveFigure.possible() && mc.player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA) && (Outfit.has(Wear.Slot.WINGS) || Outfit.has(Wear.Slot.CAPE)))
                GlassUi.textC(g, Ui.t(Ui.tr("Mit Elytra sind Flügel und Umhang ausgeblendet", "Wings and cape are hidden while you wear an elytra")), x + 667, y + 12, 15, GlassUi.WHITE, a);
            armour(g, x + 954, y, 370, a);
        }
    }

    // ------------------------------------------------------------------ all places

    private void places(GuiGraphicsExtractor g, float x, float y, float h, float a) {
        int n = PLACES.length + MORE.length;
        float total = n * ROW_STEP - (ROW_STEP - ROW);
        m.scrollTo(Math.max(0f, total - h));
        gx = x;
        gy = y;
        GlassUi.clip(g, x - 4, y - 2, LIST + 8, h + 4);
        for (int i = 0; i < n; i++) {
            float ry = y + i * ROW_STEP - m.scroll();
            if (ry > y + h || ry + ROW < y) continue;
            if (i < PLACES.length) place(g, PLACES[i], x, ry, y, y + h, a);
            else feature(g, MORE[i - PLACES.length], x, ry, y, y + h, a);
        }
        g.disableScissor();
        GlassUi.bar(g, x + LIST + 6, y, h, total, m.scroll(), a);
    }

    private void place(GuiGraphicsExtractor g, Wear.Slot s, float x, float y, float top, float bottom, float a) {
        Wear w = Outfit.of(s);
        row(g, "place" + s, x, y, top, bottom, a, () -> place(s));
        ObiImages.Image p = w == null ? null : Outfit.picture(w);
        if (p != null) GlassUi.picture(g, p, x + 16, y + (ROW - 57) / 2f, 72, 57, 0, a);
        else GlassUi.icon(g, Outfit.icon(s), x + 52, y + ROW / 2f, 30, a * 0.75f);
        String id = s == Wear.Slot.WINGS ? "wings" : s == Wear.Slot.CAPE ? "cape" : s == Wear.Slot.HAT ? "crown" : null;
        String now = w != null ? Outfit.name(w) : id != null && Features.isOn(id) ? Ui.tr("Aus dem Launcher", "From the launcher")
            : s == Wear.Slot.SET ? Ui.tr("Fertig kombiniert", "Ready-made looks") : Ui.tr("Nichts", "Nothing");
        text(g, name(s), now, x, y, a);
        if (s == Wear.Slot.SET) {
            // the icon points down
            var at = g.pose();
            at.pushMatrix();
            at.translate((x + LIST - 38) * Kit.U, (y + ROW / 2f) * Kit.U);
            at.rotate((float) -Math.PI / 2f);
            GlassUi.icon(g, "chevron", 0, 0, 20, a);
            at.popMatrix();
        }
        else flip(g, "place" + s, x, y, top, bottom, w != null, a, () -> {
            Wear last = Outfit.last.get(s);
            if (Outfit.has(s)) Outfit.wear(s, null);
            else if (last != null && ObiShop.may(last)) Outfit.wear(s, last);
            else place(s);
        });
    }

    private void feature(GuiGraphicsExtractor g, String id, float x, float y, float top, float bottom, float a) {
        Features.Feature f = Features.of(id);
        boolean ready = Features.setUp(id), on = Features.isOn(id);
        row(g, "place" + id, x, y, top, bottom, a, () -> m.settings(SettingsPanel.of(m, f)));
        MenuPictures.feature(g, id, x + 52, y + ROW / 2f, 0.56f, 1f, false, a);
        text(g, f.name(), !ready ? Ui.tr("Im Launcher einrichten", "Set up in the launcher") : on ? Ui.tr("An", "On") : Ui.tr("Aus", "Off"), x, y, a);
        if (!ready) GlassUi.icon(g, "lock", x + LIST - 38, y + ROW / 2f, 18, a * 0.9f);
        else flip(g, "place" + id, x, y, top, bottom, on, a, () -> m.flip(id));
    }

    private void row(GuiGraphicsExtractor g, String key, float x, float y, float top, float bottom, float a, Runnable act) {
        float zy = Math.max(y, top);
        GlassUi.tile(g, x, y, LIST, ROW, 28, m.soft(key, m.zone(x, zy, LIST, Math.min(y + ROW, bottom) - zy, act), 70f), 0f, a);
    }

    private static void text(GuiGraphicsExtractor g, String name, String now, float x, float y, float a) {
        GlassUi.text(g, Kit.fit(name, 196, 18, true), x + 104, y + 26, 18, GlassUi.WHITE, a);
        GlassUi.text(g, Kit.fit(now, 206, 15, false), x + 104, y + 50, 15, GlassUi.WHITE, a);
    }

    private void flip(GuiGraphicsExtractor g, String key, float x, float y, float top, float bottom, boolean on, float a, Runnable act) {
        float tx = x + LIST - 18 - GlassUi.TOGGLE_W, zy = Math.max(y + 6, top);
        m.zone(tx - 10, zy, GlassUi.TOGGLE_W + 28, Math.min(y + ROW - 6, bottom) - zy, act);
        GlassUi.toggle(g, tx, y + (ROW - GlassUi.TOGGLE_H) / 2f, GlassUi.TOGGLE_W, GlassUi.TOGGLE_H, m.soft("on" + key, on, 90f), a);
    }

    // ------------------------------------------------------------------ you

    /** You, wearing it: turns to show what you are choosing, or drag him around; a double click turns him back. */
    private void figure(GuiGraphicsExtractor g, float x, float y, float w, float h, boolean back, float a) {
        m.zone(x, y, w, h, () -> {
            long t = Kit.ms();
            if (t - pressed < 350) spin = 0f;
            pressed = t;
            m.grab((mx, dx, dy) -> spin += dx * 0.5f);
        });
        float want = back ? 157f : -20f;
        turn = Float.isNaN(turn) || Math.abs(want - turn) < 0.2f ? want : turn + (want - turn) * Math.min(1f, m.dt() / 130f);
        if (a > 0.85f) LiveFigure.draw(g, x - 18, y, w + 36, h, turn + spin); // it cannot fade
    }

    private void press(GuiGraphicsExtractor g, String key, float x, float y, float w, String label, float a, Runnable act) {
        GlassUi.button(g, x, y, w, 50, label, m.soft(key, m.zone(x, y, w, 50, act), 70f), a);
    }

    private void both(GuiGraphicsExtractor g, float x, float y, float w, float gap, float a) {
        press(g, "random", x, y, w, Ui.tr("Zufall", "Surprise me"), a, Outfit::random);
        press(g, "clear", x + w + gap, y, w, Ui.tr("Alles ablegen", "Take all off"), a, Outfit::clear);
    }

    private void undo(GuiGraphicsExtractor g, float cx, float y, float a) {
        if (Outfit.undoable()) press(g, "undo", cx - 90, y, 180, Ui.tr("Rückgängig", "Undo"), a, Outfit::undo);
    }

    // ------------------------------------------------------------------ armour

    private void armour(GuiGraphicsExtractor g, float x, float y, float w, float a) {
        boolean is = Features.isOn(SelfView.ID);
        Runnable flip = () -> Features.set(SelfView.ID, !Features.isOn(SelfView.ID));
        GlassUi.switchRow(g, x, y, w, 64, Ui.tr("Rüstung anpassen", "Adjust armour"), 0, m.soft("onarmour", is, 90f), m.soft("armour", m.zone(x, y, w, 64, flip), 70f), a);
        String[] n = {Ui.tr("Helm", "Helmet"), Ui.tr("Brustplatte", "Chestplate"), Ui.tr("Hose", "Leggings"), Ui.tr("Schuhe", "Boots")};
        float dim = a * (0.5f + 0.5f * m.soft("onarmour", is, 90f));
        for (int i = 0; i < 4; i++) {
            int k = i;
            float v = SelfView.hide[i] ? 0f : SelfView.armor[i];
            SettingsPanel.slider(m, g, x, y + 80 + i * 99, w, n[i], v < 0.02f ? Ui.tr("Unsichtbar", "Hidden") : Math.round(v * 100) + " %", v, true, dim, to -> {
                if (!Features.isOn(SelfView.ID)) Features.set(SelfView.ID, true);
                SelfView.setArmor(k, to);
            }, SelfView::save);
        }
        GlassUi.switchRow(g, x, y + 476, w, 56, Ui.tr("Auch bei anderen", "Other players too"), 0, m.soft("oneveryone", SelfView.everyone, 90f), m.soft("everyone", is && m.zone(x, y + 476, w, 56, () -> {
            SelfView.everyone = !SelfView.everyone;
            SelfView.save();
        }), 70f), dim);
        GlassUi.text(g, Ui.t(Ui.tr("Nur du siehst das. Die Rüstung schützt", "Only you see this. Armour protects")), x + 8, y + 547, 15, GlassUi.WHITE, a);
        GlassUi.text(g, Ui.t(Ui.tr("weiter wie immer.", "as always.")), x + 8, y + 566, 15, GlassUi.WHITE, a);
        press(g, "armourreset", x, y + 582, 177, Ui.tr("Zurücksetzen", "Reset"), a, SelfView::resetArmor);
        press(g, "hand", x + 193, y + 582, 177, Ui.tr("Hand …", "Hand …"), a, () -> {
            SelfSettings s = new SelfSettings(m, Features.of(SelfView.ID));
            m.settings(s);
            s.hand(true);
        });
    }

    // ------------------------------------------------------------------ the things of a place

    /** What the tiles show; null = nothing in this place. Made anew only when something about it changed. */
    private List<Wear> shown() {
        String q = m.query().trim().toLowerCase(Locale.ROOT), k = q + '/' + ObiWardrobe.slot + filter + cheap + m.sorted() + ObiShop.version;
        if (k.equals(shownFor)) return shown;
        shownFor = k;
        List<Wear> out = new ArrayList<>();
        for (Wear.Slot s : q.isEmpty() ? new Wear.Slot[]{ObiWardrobe.slot} : PLACES) for (Wear w : Wardrobe.of(s))
            if ((q.isEmpty() || Outfit.name(w).toLowerCase(Locale.ROOT).contains(q)) && (filter == 0 || ObiShop.may(w) == (filter == 1))) out.add(w);
        if (m.sorted()) out.sort(Comparator.comparing(w -> Outfit.name(w).toLowerCase(Locale.ROOT)));
        if (cheap) out.sort(Comparator.comparingInt(w -> ObiShop.may(w) ? 0 : ObiShop.price(w)));
        if (q.isEmpty() && filter != 2) out.add(0, null);
        return shown = out;
    }

    private void things(GuiGraphicsExtractor g, float x, float y, float a) {
        String told = null;
        boolean all = !m.query().isBlank();
        float bx = x;
        for (int i = 0; i < PLACES.length; i++) {
            Wear.Slot s = PLACES[i];
            if (i == second) bx = x;
            float by = i < second ? y : y + PH + 8, w = wide[i];
            GlassUi.tile(g, bx, by, w, PH, PH / 2f, m.soft("slot" + s, m.zone(bx, by, w, PH, () -> place(s)), 70f), m.soft("onslot" + s, !all && s == ObiWardrobe.slot, 80f), a);
            Component t = Ui.b(name(s));
            float tx = bx + (w - Kit.width(t, 15) - 22) / 2f;
            GlassUi.icon(g, Outfit.icon(s), tx + 8, by + PH / 2f, 17, a);
            GlassUi.text(g, t, tx + 22, by + PH / 2f, 15, GlassUi.WHITE, a);
            if (Outfit.has(s)) LiquidGlass.fill(g, bx + w - 14, by + 1, 9, 9, 4.5f, Kit.al(0xFFC4B0FF, a));
            bx += w + 6;
        }
        String[] n = {Ui.tr("Alle", "All"), Ui.tr("Gehört dir", "Yours"), Ui.tr("Zu kaufen", "To buy"), Ui.tr("Nach Preis", "By price")};
        float px = x;
        for (int i = 0; i < 4; i++) {
            int k = i;
            float w = GlassUi.pillW(n[i], PH);
            if (i == 3) px += 16;
            GlassUi.pill(g, px, y + 100, PH, n[i], m.soft("wear" + i, m.zone(px, y + 100, w, PH, () -> {
                if (k == 3) cheap = !cheap;
                else filter = k;
                m.fresh();
            }), 70f), m.soft("onwear" + i, i == 3 ? cheap : filter == i, 80f), a);
            px += w + 8;
        }
        List<Wear> list = shown();
        float top = y + GRID, bottom = top + GRID_H, step = TH + GAP, total = (list.size() + COLS - 1) / COLS * step - GAP;
        m.scrollTo(Math.max(0f, total - GRID_H));
        gx = x;
        gy = top;
        GlassUi.clip(g, x - 4, top - 2, 856, GRID_H + 4);
        for (int i = (int) (m.scroll() / step) * COLS; i < list.size(); i++) {
            float ty = top + i / COLS * step - m.scroll();
            if (ty > bottom) break;
            if (tile(g, list.get(i), x + i % COLS * (TW + GAP), ty, top, bottom, all, a)) told = list.get(i) == null ? null : Outfit.name(list.get(i));
        }
        g.disableScissor();
        GlassUi.bar(g, x + 858, top, GRID_H, total, m.scroll(), a);
        if (list.isEmpty()) GlassUi.textC(g, Ui.t(m.query().isBlank() ? Ui.tr("Hier ist gerade nichts", "Nothing here right now") : Ui.tr("Nichts gefunden", "Nothing found")), x + 424, top + GRID_H / 2f, 19, GlassUi.WHITE, a);
        int count = list.size() - (list.isEmpty() || list.get(0) != null ? 0 : 1);
        if (told == null) told = count + (count == 1 ? Ui.tr(" Teil", " piece") : Ui.tr(" Teile", " pieces"));
        GlassUi.textR(g, Kit.fit(told, x + 844 - px - 10, 17, true), x + 844, y + 120, 17, GlassUi.WHITE, a);
    }

    private boolean tile(GuiGraphicsExtractor g, Wear w, float x, float y, float top, float bottom, boolean all, float a) {
        Wear.Slot s = w == null ? ObiWardrobe.slot : w.slot;
        String key = "wear" + s + (w == null ? "" : w.id);
        boolean on = w == null ? !Outfit.has(s) : Outfit.of(s) == w || Outfit.trying == w;
        float zy = Math.max(y, top);
        boolean over = m.zone(x, zy, TW, Math.min(y + TH, bottom) - zy, () -> Outfit.wear(s, Outfit.of(s) == w ? null : w));
        float hv = m.soft(key, over, 80f), cx = x + TW / 2f, k = 1f + 0.08f * hv;
        GlassUi.tile(g, x, y, TW, TH, 26, hv, m.soft("on" + key, on, 90f), a);
        if (w == null) GlassUi.icon(g, "close", cx, y + 48, 34 * k, a * 0.8f);
        else {
            ObiImages.Image p = Outfit.picture(w, !m.flying());
            if (p != null) GlassUi.picture(g, p, cx - 54 * k, y + 48 - 43 * k, 108 * k, 86 * k, 0, a);
            else GlassUi.icon(g, Outfit.icon(s), cx, y + 48, 34, a * 0.4f);
            if (!ObiShop.may(w)) GlassUi.price(g, ObiShop.price(w), x + TW - 7, y + 7, a);
        }
        String name = w != null ? Outfit.name(w) : s == Wear.Slot.SET ? Ui.tr("Alles ablegen", "Take all off") : Ui.tr("Nichts", "Nothing");
        if (all) {
            float px = GlassUi.fitPx(name, TW - 14, 15, 12);
            GlassUi.textC(g, Kit.fit(name, TW - 14, px, true), cx, y + 101, px, GlassUi.WHITE, a);
            GlassUi.textC(g, Ui.t(name(s)), cx, y + 120, 14, GlassUi.WHITE, a);
        } else GlassUi.lines(g, names.of(name), cx, y + 110, a);
        return over;
    }

    /** You at the right of the tiles, and what the thing you try on costs. */
    private void fitting(GuiGraphicsExtractor g, float x, float y, float a) {
        Wear t = Outfit.trying;
        figure(g, x, y, 436, 486, ObiWardrobe.back(t != null ? t.slot : ObiWardrobe.slot), a);
        float cx = x + 218;
        if (t == null) {
            undo(g, cx, y + 520, a);
            both(g, x, y + 582, 210, 16, a);
            return;
        }
        GlassUi.textC(g, Kit.fit(Outfit.name(t), 420, 20, true), cx, y + 506, 20, GlassUi.WHITE, a);
        List<String> l = ObiNews.wrap(ObiShop.line(t), 420, 15, 2);
        for (int i = 0; i < l.size(); i++) GlassUi.textC(g, Ui.t(l.get(i)), cx, y + 534 + i * 20, 15, GlassUi.WHITE, a);
        press(g, "tryback", x, y + 582, 210, Ui.tr("Zurück", "Back"), a, Outfit::stopTrying);
        float bx = x + 226;
        GlassUi.accent(g, bx, y + 582, 210, 50, ObiShop.verb(t), m.soft("buy", m.zone(bx, y + 582, 210, 50, () -> ObiShop.press(t, () -> ObiShop.say(Ui.tr("Credits gibt es im Markt in der Lobby", "Find credits in the lobby's market")))), 70f), a);
    }

    // ------------------------------------------------------------------ game tests

    /** The middle of the row of this place, {x, y, x of its switch}; scrolled into view. */
    float[] row(int i) {
        float to = i * ROW_STEP, max = (PLACES.length + MORE.length) * ROW_STEP - 10 - 632;
        m.scrollBy(-1e6f);
        m.scrollTo(max);
        m.scrollBy(Math.min(to, max));
        return new float[]{gx + 180, gy + to - Math.min(to, max) + ROW / 2f, gx + LIST - 40};
    }

    /** The middle of the tile of this thing right now, or null. */
    float[] at(Wear w) {
        int i = shown().indexOf(w);
        return i < 0 ? null : new float[]{gx + i % COLS * (TW + GAP) + TW / 2f, gy + i / COLS * (TH + GAP) - m.scroll() + TH / 2f};
    }

    /** The middle of the button of this place above the tiles. */
    float[] button(Wear.Slot s) {
        float bx = gx;
        for (int i = 0; ; i++) {
            if (i == second) bx = gx;
            if (PLACES[i] == s) return new float[]{bx + wide[i] / 2f, gy - GRID + (i < second ? 0 : PH + 8) + PH / 2f};
            bx += wide[i] + 6;
        }
    }

    /** Do the buttons of the places fit in their rows? */
    boolean fits() {
        for (int i = 0; i < PLACES.length; i++) if (wide[i] < Kit.width(Ui.b(name(PLACES[i])), 15) + 40) return false;
        return true;
    }

    int count() {
        return shown().size();
    }

    static void testFilter(int f) {
        filter = f;
    }

    /** All names of tiles, whether they fit. */
    GlassUi.Names names() {
        return names;
    }
}
