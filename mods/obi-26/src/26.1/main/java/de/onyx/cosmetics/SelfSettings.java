package de.onyx.cosmetics;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** "Rüstung & Hand": how visible each piece of armour is, and the size and place of your hand; seen at once in the game beside it. */
final class SelfSettings extends SettingsPanel {
    private static boolean hand; // which half is open, kept while the game runs
    private final Features.Feature f;

    SelfSettings(ObiMenu m, Features.Feature f) {
        super(m);
        this.f = f;
    }

    @Override
    LiveView.Look look() {
        return hand ? LiveView.Look.HAND : LiveView.Look.FRONT;
    }

    @Override
    boolean tall() {
        return true;
    }

    @Override
    String name() {
        return f.name();
    }

    @Override
    String about() {
        return Features.about(SelfView.ID);
    }

    @Override
    Boolean on() {
        return Features.isOn(SelfView.ID);
    }

    @Override
    void flip() {
        Features.set(SelfView.ID, !Features.isOn(SelfView.ID));
    }

    @Override
    void picture(GuiGraphicsExtractor g, float cx, float cy, float a) {
        MenuPictures.feature(g, SelfView.ID, cx, cy, 1.15f, 1f, false, a);
    }

    /** Game tests and the two pills. */
    void hand(boolean h) {
        hand = h;
        LiveView.show(look());
    }

    @Override
    float lift() {
        return 14f;
    }

    /** The slider's place: {x, y, width}; beside those of the armour is a switch. */
    static float[] slider(int i) {
        return new float[]{left(), ObiMenu.top() + 80 + 280 + i * (GlassUi.SLIDER_H + 7), hand ? IN : IN - GlassUi.CELL_W - 10};
    }

    /** The line with the switch of the elytra: {x, y}. */
    static float[] elytra() {
        return new float[]{left(), slider(4)[1] + 2};
    }

    @Override
    void body(GuiGraphicsExtractor g, float x, float y, float a) {
        y = ObiMenu.top() + 80 + 220;
        String[] tabs = {Ui.tr("Rüstung", "Armour"), Ui.tr("Hand und Item", "Hand and item")};
        float px = x;
        for (int i = 0; i < 2; i++) {
            boolean h = i == 1;
            float w = GlassUi.pillW(tabs[i]);
            GlassUi.pill(g, px, y, tabs[i], m.soft("half" + i, m.zone(px, y, w, GlassUi.PILL_H, () -> hand(h)), 70f), m.soft("onhalf" + i, hand == h, 80f), a);
            px += w + 8;
        }
        String[] n = hand ? new String[]{Ui.tr("Größe", "Size"), Ui.tr("Abstand", "Distance"), Ui.tr("Innen und außen", "Inwards and outwards"), Ui.tr("Höhe", "Height")}
            : new String[]{Ui.tr("Helm", "Helmet"), Ui.tr("Brustplatte", "Chestplate"), Ui.tr("Hose", "Leggings"), Ui.tr("Schuhe", "Boots")};
        // switched off nothing here would do anything: it is dimmed and cannot be pressed
        boolean is = Features.isOn(SelfView.ID);
        float dim = dim(is, a);
        for (int i = 0; i < 4; i++) {
            int k = i;
            float[] s = slider(i);
            float lo = hand ? SelfView.HAND_MIN[i] : 0f, hi = hand ? SelfView.HAND_MAX[i] : 1f, v = hand ? SelfView.hand[i] : SelfView.armor[i];
            boolean gone = !hand && SelfView.hide[i];
            slider(g, s[0], s[1], s[2], n[i], gone ? Ui.tr("Unsichtbar", "Hidden") : value(hand ? i : 4, v), (v - lo) / (hi - lo), is, dim, to -> set(k, to), SelfView::save);
            if (!hand) cell(g, s[0] + s[2] + 10, s[1], "" + i, !gone, is, dim, () -> {
                SelfView.hide[k] = !SelfView.hide[k];
                if (!SelfView.hide[k] && SelfView.armor[k] < 0.02f) SelfView.armor[k] = 1f; // switched on it has to be seen
                SelfView.save();
            });
        }
        y = elytra()[1];
        if (!hand) {
            y = line(g, x, y, "Elytra", Ui.tr("Aus: Umhang und OBI-Flügel fehlen dann auch", "Off: cape and OBI wings are gone as well"), !SelfView.hide[SelfView.ELYTRA], dim, !is ? null : () -> {
                SelfView.hide[SelfView.ELYTRA] = !SelfView.hide[SelfView.ELYTRA];
                SelfView.save();
            }) - 6;
            y = line(g, x, y, Ui.tr("Rüstung auch bei anderen", "Other players' armour too"), SelfView.everyone, dim, !is ? null : () -> {
                SelfView.everyone = !SelfView.everyone;
                SelfView.save();
            });
        } else {
            boolean seen = LiveView.active();
            GlassUi.text(g, Ui.t(seen ? Ui.tr("Zum Einstellen steht deine Hand etwas weiter links,", "While you set it up your hand stands further left,") : Ui.tr("In einer Welt siehst du deine Hand", "In a world you see your hand")), x + 6, y + 20, 17, GlassUi.WHITE, a);
            GlassUi.text(g, Ui.t(seen ? Ui.tr("im Spiel dann wieder an ihrem Platz.", "in the game it is back in its place.") : Ui.tr("hier sofort mit.", "here at once.")), x + 6, y + 44, 17, GlassUi.WHITE, a);
            y = button(g, x, y + 68, IN, Ui.tr("Nur das Item ändern: Item-Größe", "Change only the item: Item size"), a, () -> m.settings(of(m, Features.of(ItemScale.ID))));
        }
        float w = (IN - 14) / 2f;
        button(g, x, y, w, Ui.tr("Zurücksetzen", "Reset"), dim, is ? SelfView::reset : null);
        button(g, x + w + 14, y, w, Ui.tr("Zum Outfit", "To the outfit"), a, () -> m.show(ObiMenu.OUTFIT));
    }

    private static void set(int i, float v) {
        if (!hand) {
            SelfView.setArmor(i, v);
            return;
        }
        float lo = SelfView.HAND_MIN[i], hi = SelfView.HAND_MAX[i], n = SelfView.HAND_NORMAL[i], w = Math.round((lo + (hi - lo) * v) * 100f) / 100f;
        SelfView.hand[i] = Math.abs(w - n) < (hi - lo) * 0.02f ? n : w; // rests on "normal"
    }

    /** What the slider says in words: 100 % is how Minecraft does it. */
    private static String value(int kind, float v) {
        int p = Math.round(v * 100);
        if (kind == 0 || kind == 4) return kind == 4 && p < 2 ? Ui.tr("Unsichtbar", "Hidden") : p + " %";
        if (p == 0) return Ui.tr("Normal", "Normal");
        return Math.abs(p) + " " + switch (kind) {
            case 1 -> p > 0 ? Ui.tr("weiter weg", "further away") : Ui.tr("näher", "closer");
            case 2 -> p > 0 ? Ui.tr("nach außen", "outwards") : Ui.tr("zur Mitte", "to the middle");
            default -> p > 0 ? Ui.tr("höher", "higher") : Ui.tr("tiefer", "lower");
        };
    }
}
