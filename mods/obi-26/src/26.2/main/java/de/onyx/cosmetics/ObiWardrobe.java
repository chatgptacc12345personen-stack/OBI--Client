package de.onyx.cosmetics;

import de.onyx.cosmetics.wear.Wardrobe;
import de.onyx.cosmetics.wear.Wear;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;

/** The wardrobe in the lobby: wings, halos, hats, pets ... as little pictures; a click puts them on your figure beside it. */
final class ObiWardrobe {
    private ObiWardrobe() {}

    static Wear.Slot slot = Wear.Slot.WINGS;
    private static int from;
    private static String query = "";
    private static Input field;
    private static final float TOP = 216, TW = 106, TH = 110, GAP = 9;

    /** Things on the back: the figure turns around. */
    static boolean back() {
        return back(Outfit.trying != null ? Outfit.trying.slot : slot);
    }

    static boolean back(Wear.Slot s) {
        return s == Wear.Slot.WINGS || s == Wear.Slot.BACK || s == Wear.Slot.CAPE;
    }

    static void build(Consumer<AbstractWidget> add, float y, float h, Supplier<float[]> motion, Runnable close, Runnable reinit, Runnable market) {
        float x = Kit.WM - 410;
        add.accept(Kit.closeTap(x + 328, y + 12, motion, close));
        Wear.Slot[] slots = Wear.Slot.values();
        int per = (slots.length + 1) / 2; // two rows
        float cw = (338f - (per - 1) * 6f) / per;
        for (int i = 0; i < slots.length; i++) {
            Wear.Slot s = slots[i];
            add.accept(new Tap(x + 21 + (i % per) * (cw + 6), y + 56 + (i / per) * 52, cw, 46, Outfit.name(s), motion, (g, b, bx, by, w, hh, a) -> {
                b.on = slot == s;
                Kit.field(g, bx, by, w, hh, 16, a, b.hover, b.sel);
                Kit.icon(g, Outfit.icon(s), bx + w / 2f, by + hh / 2f, 22 * (1f + 0.12f * b.hover), Kit.al(Soft.mix(Soft.mix(0xFFA59FB9, 0xFFFFFFFF, b.hover), 0xFF000000 | Ui.light(Ui.accent(), 0.3f), b.sel), a));
                if (Outfit.has(s)) Kit.fill(g, bx + w - 11, by + 6, 5, 5, 2.5f, Kit.al(0xFF000000 | Ui.light(Ui.accent(), 0.3f), a));
            }, () -> {
                if (slot != s) from = 0;
                slot = s;
                query = "";
                field = null;
                reinit.run();
            }));
        }
        // the search looks through every place at once
        Input f = new Input(x + 21, y + 162, 338, 42, Outfit.name(slot) + " · " + Wardrobe.of(slot).size() + Ui.tr(" zur Wahl, hier suchen …", " to choose from, search …"), query, 24, motion, q -> {
            query = q;
            from = 0;
            reinit.run();
            // everything was built anew: keep typing in the new field
            Screen sc = Minecraft.getInstance().gui.screen();
            if (sc != null) sc.setFocused(field);
        }, () -> {});
        field = f;
        add.accept(f);
        String q = query.trim().toLowerCase(Locale.ROOT);
        List<Wear> all = new ArrayList<>();
        if (q.isEmpty()) {
            all.add(null);
            all.addAll(Wardrobe.of(slot));
        } else for (Wear.Slot s : slots) for (Wear w : Wardrobe.of(s)) if (Outfit.name(w).toLowerCase(Locale.ROOT).contains(q)) all.add(w);
        int rows = Math.max(1, (int) ((h - TOP - 70) / (TH + GAP)));
        from = Math.max(0, Math.min(from, ((all.size() + 2) / 3 - rows) * 3));
        for (int i = 0; i < rows * 3 && from + i < all.size(); i++) {
            Wear it = all.get(from + i);
            Wear.Slot at = it == null ? slot : it.slot;
            String name = it == null ? Ui.tr("Nichts", "Nothing") : Outfit.name(it);
            Tap t = new Tap(x + 21 + (i % 3) * (TW + 10), y + TOP + (i / 3) * (TH + GAP), TW, TH, name, motion, (g, b, bx, by, w, hh, a) -> {
                b.on = Outfit.of(at) == it || it != null && Outfit.trying == it;
                Kit.field(g, bx, by, w, hh, 20, a, b.hover, b.sel);
                ObiImages.Image p = it == null ? null : Outfit.picture(it);
                float k = 1f + 0.08f * b.hover, pw = 96 * k, ph = pw * Outfit.PH / Outfit.PW;
                if (p != null) Kit.picture(g, p, bx + (w - pw) / 2f, by + 45 - ph / 2f, pw, ph, 0, 1f, Kit.al(0xFFFFFFFF, a));
                else if (it == null) Kit.icon(g, "close", bx + w / 2f, by + 45, 26, Kit.al(0xFF8F89A3, a));
                ObiMarket.tag(g, it, bx + w - 7, by + 7, a);
                Kit.textC(g, Kit.fit(name, w - 12, 12, b.on), bx + w / 2f, by + hh - 15, 12, Kit.al(Soft.mix(0xFFB4AEC6, 0xFFFFFFFF, Math.max(b.hover, b.sel)), a));
            }, () -> Outfit.wear(at, Outfit.of(at) == it ? null : it)).on(Outfit.of(at) == it);
            t.wheel = v -> {
                from -= v * 3;
                reinit.run();
            };
            add.accept(t);
        }
        if (all.size() > rows * 3) Kit.pager(add, x + 222, y + 16, rows * 3, motion, d -> {
            from += d;
            reinit.run();
        });
        Wear t = Outfit.trying;
        if (t != null) {
            button(add, x + 21, y + h - 60, Ui.tr("Zurück", "Back"), motion, Outfit::stopTrying);
            add.accept(new Tap(x + 195, y + h - 60, 164, 42, ObiShop.verb(t), motion, (g, b, bx, by, w, hh, a) -> ObiMarket.accent(g, ObiShop.verb(t), bx, by, w, hh, b.hover, a), () -> ObiShop.press(t, market)));
            return;
        }
        button(add, x + 21, y + h - 60, Ui.tr("Zufall", "Surprise me"), motion, Outfit::random);
        button(add, x + 195, y + h - 60, Ui.tr("Alles ablegen", "Take all off"), motion, Outfit::clear);
    }

    private static void button(Consumer<AbstractWidget> add, float x, float y, String name, Supplier<float[]> motion, Runnable act) {
        add.accept(new Tap(x, y, 164, 42, name, motion, (g, b, bx, by, w, hh, a) -> {
            Kit.field(g, bx, by, w, hh, 21, a, b.hover, 0f);
            Kit.textC(g, Ui.b(name), bx + w / 2f, by + hh / 2f, 14, Kit.al(Soft.mix(0xFFC9C4DA, 0xFFFFFFFF, b.hover), a));
        }, act));
    }

    static void draw(GuiGraphicsExtractor g, float y, float h, float[] m) {
        float x = Kit.WM - 410 + m[1], a = m[0];
        Kit.panel(g, x, y, 380, h, 30, a);
        Kit.spaced(g, Ui.tr("GARDEROBE", "WARDROBE"), x + 24, y + 31, 13, 2.2f, Kit.al(0xFF9A94AD, a));
        Wear t = Outfit.trying;
        if (t == null) return;
        Kit.textC(g, Kit.fit(Outfit.name(t), 330, 16, true), x + 190, y + h - 106, 16, Kit.al(0xFFECE8F5, a));
        Kit.textC(g, Kit.fit(ObiShop.line(t), 340, 13, false), x + 190, y + h - 82, 13, Kit.al(0xFFB4AEC6, a));
    }
}
