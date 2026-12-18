package de.onyx.cosmetics;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The page "Armour and hand" of the OBI menu: you at the left, then hand and item, then each piece of armour. */
final class SelfPage {
    private SelfPage() {}

    private static final int BONE = 0xFFECE8F5, ASH = 0xFFB4AEC6, DIM = 0xFF857F99;
    /** The slider being dragged: 0-3 hand, 4-7 armour, -1 none. */
    private static int drag = -1;
    private static float barX, barW, peek;

    static boolean dragging() {
        return drag >= 0;
    }

    /** A hand slider is moving: the menu steps aside so you see your hand. */
    static boolean peeking() {
        return drag >= 0 && drag < 4 && Minecraft.getInstance().level != null;
    }

    /** How much of the rest of the menu is left to see. */
    static float aside(float dt) {
        peek += ((peeking() ? 1f : 0f) - peek) * Math.min(1f, dt / 60f);
        return 1f - peek;
    }

    static void drag(float x) {
        if (drag < 0) return;
        float v = Kit.clamp01((x - barX) / barW);
        if (drag >= 4) {
            SelfView.armor[drag - 4] = Math.round(v * 20f) / 20f;
            return;
        }
        float lo = SelfView.HAND_MIN[drag], hi = SelfView.HAND_MAX[drag], n = SelfView.HAND_NORMAL[drag];
        float w = Math.round((lo + (hi - lo) * v) * 100f) / 100f;
        SelfView.hand[drag] = Math.abs(w - n) < (hi - lo) * 0.02f ? n : w; // rests on "normal"
    }

    static void release() {
        if (drag < 0) return;
        drag = -1;
        SelfView.save();
    }

    /** You, looking at mouseX, mouseY (the game's own figure only follows the real mouse). */
    private static void self(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, float size, float mouseX, float mouseY, Minecraft mc) {
        EntityRenderState st = mc.getEntityRenderDispatcher().getRenderer(mc.player).createRenderState(mc.player, 1f);
        st.shadowPieces.clear();
        st.outlineColor = 0;
        float ax = (float) Math.atan(((x0 + x1) / 2f - mouseX) / 40f), ay = (float) Math.atan(((y0 + y1) / 2f - mouseY) / 40f);
        if (st instanceof LivingEntityRenderState l) {
            l.boundingBoxWidth /= l.scale;
            l.boundingBoxHeight /= l.scale;
            l.scale = 1f;
            l.bodyRot = 180f + ax * 20f;
            l.yRot = ax * 20f;
            l.xRot = -ay * 20f;
        }
        Quaternionf tilt = new Quaternionf().rotateX(ay * 20f * (float) (Math.PI / 180));
        g.entity(st, size, new Vector3f(0f, st.boundingBoxHeight / 2f + 0.0625f, 0f), new Quaternionf().rotateZ((float) Math.PI).mul(tilt), tilt, x0, y0, x1, y1);
    }

    /** all: the page with everything; rest: how much is left while the menu steps aside. */
    static void draw(ObiMenu m, GuiGraphicsExtractor g, float x, float y, float w, float h, float all, float rest) {
        float a = all * rest, fw = 300, gap = 24, cw = (w - fw - 2 * gap) / 2f, ch = h - 108;
        Minecraft mc = Minecraft.getInstance();
        Kit.fillV(g, x, y, fw, ch, 28, Kit.al(0x14FFFFFF, a), Kit.al(0x08FFFFFF, a));
        Kit.glow(g, x + fw / 2f - 60, y + ch - 66, 120, 12, 6, 18, Kit.al(0x90000000, a));
        if (mc.player != null && a > 0.85f) self(g, (int) (x * Kit.U), (int) ((y + 20) * Kit.U), (int) ((x + fw) * Kit.U), (int) ((y + ch - 40) * Kit.U),
            210 * Kit.U, m.mouseX() * Kit.U, (y + ch * 0.35f) * Kit.U, mc);
        if (mc.player == null) Kit.textC(g, Ui.t(Ui.tr("In einer Welt siehst du dich hier", "In a world you see yourself here")), x + fw / 2f, y + ch / 2f, 14, Kit.al(DIM, a));

        String[] hn = {Ui.tr("Größe", "Size"), Ui.tr("Abstand vom Körper", "Distance from the body"), Ui.tr("Innen und außen", "Inwards and outwards"), Ui.tr("Höhe", "Height")};
        String[] an = {Ui.tr("Helm", "Helmet"), Ui.tr("Brustplatte", "Chestplate"), Ui.tr("Hose", "Leggings"), Ui.tr("Schuhe", "Boots")};
        column(m, g, x + fw + gap, y, cw, ch, all, rest, 0, Ui.tr("Hand und Waffe", "Hand and weapon"), Ui.tr("Beim Ziehen siehst du deine Hand sofort", "While you drag you see your hand at once"), hn);
        column(m, g, x + fw + 2 * gap + cw, y, cw, ch, all, rest, 4, Ui.tr("Rüstung ausblenden", "Hide armour"), Ui.tr("Nur für dich, sie schützt weiter wie immer", "Only for you, it protects as always"), an);

        float by = y + ch + 24, bw = (w - 2 * gap) / 3f;
        toggle(m, g, x, by, bw, a, "self-on", Ui.tr("Aktiv", "Enabled"), ObiMenu.isOn(SelfView.ID), () -> ObiMenu.set(SelfView.ID, !ObiMenu.isOn(SelfView.ID)));
        toggle(m, g, x + bw + gap, by, bw, a, "self-all", Ui.tr("Rüstung auch bei anderen", "Other players' armour too"), SelfView.everyone, () -> {
            SelfView.everyone = !SelfView.everyone;
            SelfView.save();
        });
        float hv = m.soft("self-reset", m.zone(x + 2 * (bw + gap), by, bw, 64, SelfView::reset), 70f);
        Kit.field(g, x + 2 * (bw + gap), by, bw, 64, 24, a, hv, 0f);
        Kit.textC(g, Ui.b(Ui.tr("Alles wie in Minecraft", "Everything like Minecraft")), x + 2 * (bw + gap) + bw / 2f, by + 32, 15, Kit.al(Soft.mix(ASH, 0xFFFFFFFF, hv), a));
    }

    private static void column(ObiMenu m, GuiGraphicsExtractor g, float x, float y, float w, float h, float all, float rest, int first, String title, String hint, String[] names) {
        float a = all * rest;
        Kit.fillV(g, x, y, w, h, 28, Kit.al(0x14FFFFFF, a), Kit.al(0x08FFFFFF, a));
        Kit.text(g, Ui.b(title), x + 28, y + 40, 19, Kit.al(0xFFFFFFFF, a));
        Kit.text(g, Kit.fit(hint, w - 50, 14, false), x + 28, y + 68, 14, Kit.al(DIM, a));
        float row = (h - 110) / 4f, bx = x + 32, bw = w - 64;
        int acc = Ui.accent();
        for (int i = 0; i < 4; i++) {
            int n = first + i;
            boolean mine = drag == n;
            float sa = mine ? all : a, ry = y + 96 + row * i;
            if (mine && rest < 0.99f) { // alone on the screen: needs its own ground
                Kit.fill(g, x + 10, ry, w - 20, row - 6, 22, Kit.al(0xE0201B2C, all * (1f - rest)));
            }
            float lo = first == 0 ? SelfView.HAND_MIN[i] : 0f, hi = first == 0 ? SelfView.HAND_MAX[i] : 1f, v = first == 0 ? SelfView.hand[i] : SelfView.armor[i];
            float f = (v - lo) / (hi - lo), cy = ry + row * 0.66f;
            boolean over = m.zone(x + 12, ry, w - 24, row - 6, () -> {
                drag = n;
                barX = bx;
                barW = bw;
                drag(m.mouseX());
            });
            float hv = m.soft("sl" + n, over || mine, 70f);
            Kit.text(g, Ui.t(names[i]), bx, ry + row * 0.3f, 16, Kit.al(BONE, sa));
            Kit.textR(g, Ui.b(value(first == 0 ? i : 4, v)), bx + bw, ry + row * 0.3f, 15, Kit.al(ASH, sa));
            Kit.fill(g, bx, cy - 4, bw, 8, 4, Kit.al(0x30FFFFFF, sa));
            float zero = first == 0 ? (SelfView.HAND_NORMAL[i] - lo) / (hi - lo) : 0f, from = Math.min(zero, f), to = Math.max(zero, f);
            if (to - from > 0.001f) Kit.fill(g, bx + bw * from, cy - 4, bw * (to - from), 8, 4, Kit.al(0xFF000000 | Ui.light(acc, 0.25f), sa));
            if (first == 0) Kit.fill(g, bx + bw * zero - 1.5f, cy - 9, 3, 18, 1.5f, Kit.al(0x60FFFFFF, sa));
            float k = 11f + 2f * hv;
            Kit.fill(g, bx + bw * f - k, cy - k, 2 * k, 2 * k, k, Kit.al(0xFFFFFFFF, sa));
        }
    }

    /** What the slider says in words: 100 % is how Minecraft does it. */
    private static String value(int kind, float v) {
        if (kind == 0 || kind == 4) return kind == 4 && v < 0.02f ? Ui.tr("Unsichtbar", "Hidden") : Math.round(v * 100) + " %";
        int p = Math.round(v * 100);
        if (p == 0) return Ui.tr("Normal", "Normal");
        return Math.abs(p) + " " + switch (kind) {
            case 1 -> p > 0 ? Ui.tr("weiter weg", "further away") : Ui.tr("näher", "closer");
            case 2 -> p > 0 ? Ui.tr("nach außen", "outwards") : Ui.tr("zur Mitte", "to the middle");
            default -> p > 0 ? Ui.tr("höher", "higher") : Ui.tr("tiefer", "lower");
        };
    }

    private static void toggle(ObiMenu m, GuiGraphicsExtractor g, float x, float y, float w, float a, String key, String name, boolean is, Runnable act) {
        float on = m.soft("on" + key, is, 100f), hv = m.soft(key, m.zone(x, y, w, 64, act), 70f);
        Kit.field(g, x, y, w, 64, 24, a, hv, on * 0.5f);
        Kit.text(g, Kit.fit(name, w - 120, 15, true), x + 24, y + 32, 15, Kit.al(BONE, a));
        Kit.fill(g, x + w - 82, y + 17, 58, 30, 15, Kit.al(Soft.mix(0xFF3A3447, 0xFF000000 | Ui.light(Ui.accent(), 0.2f), on), a));
        Kit.fill(g, x + w - 78 + 28 * on, y + 21, 22, 22, 11, Kit.al(0xFFFFFFFF, a));
    }

    /** Game tests: as if this slider were held. */
    static void testDrag(int n) {
        drag = n;
    }
}