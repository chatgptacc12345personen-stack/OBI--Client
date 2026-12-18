package de.onyx.cosmetics;

import java.util.List;
import java.util.Objects;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** The page of one item in the OBI menu: its styles and colours, your own colours, and the button that uses it. */
final class ObiItems {
    private ObiItems() {}

    private static final int BONE = 0xFFECE8F5, ASH = 0xFFB4AEC6, DIM = 0xFF857F99, INK = 0xFF1A0F2E;
    /** The item that is open, or null. */
    static ItemDesigns.Slot open;
    private static String style = "classic";
    /** Hue, saturation, brightness of both colours. */
    private static final float[][] hsv = {{0.75f, 0.7f, 0.95f}, {0.5f, 0.8f, 0.9f}};
    private static int c1, c2, colour;
    private static boolean move;
    /** The slider that is being dragged, or -1. */
    static int drag = -1;
    private static float barX, barW;
    private static ObiImages.Image last;

    static void open(ItemDesigns.Slot s) {
        if (s != null) {
            ItemDesigns.Design d = ItemDesigns.of(s.id());
            ItemDesigns.Palette p = ItemDesigns.PALETTES.get(0);
            style = d == null ? ItemDesigns.styles(s).stream().anyMatch(x -> x.id().equals(style)) ? style : "classic" : d.own() != null ? "classic" : d.style();
            colours(d == null ? p.c1() : d.c1(), d == null ? p.c2() : d.c2());
            move = d == null || d.move();
            last = null;
        }
        drag = -1;
        open = s;
    }

    private static void colours(int a, int b) {
        c1 = a;
        c2 = b;
        for (int i = 0; i < 2; i++) {
            int c = i == 0 ? a : b;
            float r = (c >> 16 & 255) / 255f, g = (c >> 8 & 255) / 255f, u = (c & 255) / 255f, hi = Math.max(r, Math.max(g, u)), lo = Math.min(r, Math.min(g, u)), k = hi - lo;
            float h = k == 0 ? hsv[i][0] * 6f : hi == r ? (g - u) / k : hi == g ? 2 + (u - r) / k : 4 + (r - g) / k;
            hsv[i][0] = ((h / 6f) % 1f + 1f) % 1f;
            hsv[i][1] = hi == 0 ? 0 : k / hi;
            hsv[i][2] = hi;
        }
    }

    /** The slider follows the mouse. */
    static void drag(float x) {
        if (drag < 0) return;
        float v = Kit.clamp01((x - barX) / barW);
        hsv[colour][drag] = drag == 0 ? Math.min(v, 0.999f) : v;
        int c = ItemPaint.hsv(hsv[colour][0], hsv[colour][1], hsv[colour][2]);
        if (colour == 0) c1 = c;
        else c2 = c;
    }

    private static ItemDesigns.Design draft() {
        ItemDesigns.Style s = ItemDesigns.style(style);
        return new ItemDesigns.Design(style, c1, c2, move && s != null && s.move());
    }

    private static int bright(float k) {
        return 0xFF000000 | Ui.light(Ui.accent(), k);
    }

    static void lockedHint() {
        ObiShop.say(Ui.tr("Item-Designs gehören zu OBI Premium. Das gibt es im Markt in der Lobby.", "Item designs are part of OBI Premium. Find it in the lobby's market."));
    }

    private static void use(ItemDesigns.Design d) {
        if (!ItemDesigns.choose(open, d)) lockedHint();
        else ObiShop.say(d == null ? Ui.tr(open.name() + " sieht wieder aus wie in Minecraft", open.name() + " looks like Minecraft again")
            : Ui.tr("Wird geladen, sobald du das Menü schließt", "Loads as soon as you close the menu"));
    }

    static void draw(ObiMenu m, GuiGraphicsExtractor g, float x, float y, float w, float h, float a) {
        ItemDesigns.Design d = draft(), used = ItemDesigns.of(open.id());
        boolean may = ItemDesigns.allowed();
        left(m, g, x, y, 340, h, a, d, used, may);
        float rx = x + 364, rw = w - 364, cx = rx, cy = y;
        // the styles
        for (ItemDesigns.Style s : ItemDesigns.styles(open)) {
            boolean sel = s.id().equals(style);
            Component t = sel ? Ui.b(s.name()) : Ui.t(s.name());
            float tw = Kit.width(t, 14) + 28;
            if (cx + tw > rx + rw) {
                cx = rx;
                cy += 44;
            }
            float hv = m.soft("st" + s.id(), m.zone(cx, cy, tw, 36, () -> style = s.id()), 70f);
            if (sel) Kit.fill(g, cx, cy, tw, 36, 18, Kit.al(bright(0.35f), a));
            else Kit.field(g, cx, cy, tw, 36, 18, a, hv, 0f);
            Kit.textC(g, t, cx + tw / 2f, cy + 18, 14, Kit.al(sel ? INK : Soft.mix(ASH, 0xFFFFFFFF, hv), a));
            cx += tw + 8;
        }
        // the colours, each with a picture
        float gy = cy + 54, gh = y + h - gy, gap = 14;
        int cols = 5;
        float cw = (rw - (cols - 1) * gap) / cols, ch = 150;
        List<ItemDesigns.Palette> ps = ItemDesigns.PALETTES;
        float max = Math.max(0f, ((ps.size() + cols - 1) / cols) * (ch + gap) + 8 - gh);
        m.scrollTo(max);
        g.enableScissor((int) Math.floor((rx - 14) * Kit.U), (int) Math.floor((gy - 6) * Kit.U), (int) Math.ceil((rx + rw + 14) * Kit.U), (int) Math.ceil((gy + gh) * Kit.U));
        for (int i = 0; i < ps.size(); i++) {
            ItemDesigns.Palette p = ps.get(i);
            float px = rx + (i % cols) * (cw + gap), py = gy + 2 + (i / cols) * (ch + gap) - m.scroll();
            if (py > gy + gh || py + ch < gy) continue;
            ItemDesigns.Design pd = new ItemDesigns.Design(style, p.c1(), p.c2(), d.move());
            boolean sel = pd.like(d), on = pd.like(used);
            float zy = Math.max(py, gy), zh = Math.min(py + ch, gy + gh) - zy;
            float hv = m.soft("pal" + p.id(), zh > 0 && m.zone(px, zy, cw, zh, () -> colours(p.c1(), p.c2())), 70f);
            Kit.field(g, px, py, cw, ch, 20, a, hv, sel ? 0.5f : 0f);
            if (sel) Kit.ring(g, px, py, cw, ch, 20, 2f, Kit.al(bright(0.35f), a), Kit.al(bright(0.1f), a));
            ObiImages.Image im = ItemDesigns.picture(open, pd);
            float s = 92 + 8 * hv;
            if (im != null) Kit.picture(g, im, px + cw / 2f - s / 2f, py + 62 - s / 2f, s, s, 0, 1f, Kit.al(0xFFFFFFFF, a));
            Kit.textC(g, Kit.fit(p.name(), cw - 16, 13, sel), px + cw / 2f, py + ch - 20, 13, Kit.al(sel ? 0xFFFFFFFF : ASH, a));
            if (!may) Kit.icon(g, "lock", px + cw - 18, py + 18, 13, Kit.al(DIM, a));
            else if (on) Kit.fill(g, px + cw - 22, py + 12, 10, 10, 5, Kit.al(bright(0.5f), a));
        }
        g.disableScissor();
        if (max > 1f) {
            float bh = Math.max(50f, gh * gh / (gh + max));
            Kit.fill(g, rx + rw + 16, gy + (gh - bh) * (m.scroll() / max), 5, bh, 2.5f, Kit.al(0x40FFFFFF, a));
        }
    }

    private static void left(ObiMenu m, GuiGraphicsExtractor g, float x, float y, float w, float h, float a, ItemDesigns.Design d, ItemDesigns.Design used, boolean may) {
        Kit.fillV(g, x, y, w, h, 28, Kit.al(0x14FFFFFF, a), Kit.al(0x08FFFFFF, a));
        ObiImages.Image im = ItemDesigns.picture(open, d);
        if (im != null) last = im;
        Kit.glow(g, x + w / 2f - 60, y + 100, 120, 90, 45, 60, Kit.al(0x50000000 | d.c1(), a));
        if (last != null) Kit.picture(g, last, x + w / 2f - 118, y + 26, 236, 236, 0, 1f, Kit.al(0xFFFFFFFF, a));
        String name = Ui.tr("Eigene Farben", "Your colours");
        for (ItemDesigns.Palette p : ItemDesigns.PALETTES) if (p.c1() == c1 && p.c2() == c2) name = p.name();
        Kit.textC(g, Kit.fit(name, w - 40, 19, true), x + w / 2f, y + 290, 19, Kit.al(0xFFFFFFFF, a));
        Kit.textC(g, Ui.t(Objects.requireNonNull(ItemDesigns.style(style)).name()), x + w / 2f, y + 317, 14, Kit.al(ASH, a));
        // your own colours
        for (int i = 0; i < 2; i++) {
            int n = i;
            float bw = (w - 52) / 2f, bx = x + 20 + i * (bw + 12), by = y + 350;
            float hv = m.soft("col" + i, m.zone(bx, by, bw, 46, () -> colour = n), 70f);
            Kit.field(g, bx, by, bw, 46, 18, a, hv, colour == i ? 0.6f : 0f);
            Kit.fill(g, bx + 10, by + 10, 26, 26, 13, Kit.al(0xFF000000 | (i == 0 ? c1 : c2), a));
            Kit.text(g, colour == i ? Ui.b(Ui.tr("Farbe ", "Colour ") + (i + 1)) : Ui.t(Ui.tr("Farbe ", "Colour ") + (i + 1)), bx + 46, by + 23, 14, Kit.al(colour == i ? 0xFFFFFFFF : ASH, a));
        }
        String[] names = {Ui.tr("Farbton", "Hue"), Ui.tr("Kraft", "Strength"), Ui.tr("Licht", "Light")};
        float[] v = hsv[colour];
        barX = x + 102;
        barW = w - 130;
        for (int i = 0; i < 3; i++) {
            int n = i;
            float by = y + 424 + i * 40;
            m.zone(barX - 10, by - 18, barW + 20, 36, () -> {
                drag = n;
                drag(m.mouseX());
            });
            Kit.text(g, Ui.t(names[i]), x + 22, by, 13.5f, Kit.al(DIM, a));
            int parts = i == 0 ? 12 : 1;
            for (int k = 0; k < parts; k++) {
                int from = i == 0 ? ItemPaint.hsv(k / 12.0, 0.85, 1) : i == 1 ? ItemPaint.hsv(v[0], 0, v[2]) : ItemPaint.hsv(v[0], v[1], 0);
                int to = i == 0 ? ItemPaint.hsv((k + 1) / 12.0, 0.85, 1) : i == 1 ? ItemPaint.hsv(v[0], 1, v[2]) : ItemPaint.hsv(v[0], v[1], 1);
                Kit.fillH(g, barX + barW * k / parts, by - 5, barW / parts, 10, i == 0 ? 0 : 5, Kit.al(0xFF000000 | from, a), Kit.al(0xFF000000 | to, a));
            }
            float kx = barX + barW * v[i];
            Kit.fill(g, kx - 10, by - 10, 20, 20, 10, Kit.al(0xFFFFFFFF, a));
            Kit.fill(g, kx - 7, by - 7, 14, 14, 7, Kit.al(0xFF000000 | (colour == 0 ? c1 : c2), a));
        }
        // moving
        ItemDesigns.Style s = ItemDesigns.style(style);
        boolean can = s != null && s.move() && open.tex().stream().anyMatch(ItemPaint.Tex::atlas);
        float ty = y + 546;
        float on = m.soft("onmove", can && move, 100f);
        boolean over = can && m.zone(x + 20, ty, w - 40, 46, () -> move = !move);
        Kit.field(g, x + 20, ty, w - 40, 46, 18, a, m.soft("move", over, 70f), 0f);
        Kit.text(g, Ui.t(can ? Ui.tr("Bewegt sich", "It moves") : Ui.tr("Dieser Stil steht still", "This style stands still")), x + 38, ty + 23, 14.5f, Kit.al(can ? BONE : DIM, a));
        if (can) {
            Kit.fill(g, x + w - 88, ty + 9, 54, 28, 14, Kit.al(Soft.mix(0xFF3A3447, bright(0.2f), on), a));
            Kit.fill(g, x + w - 84 + 26 * on, ty + 13, 20, 20, 10, Kit.al(0xFFFFFFFF, a));
        }
        // use it
        boolean same = Objects.equals(used, d);
        float by = y + h - 140, bw = w - 40;
        float hv = m.soft("use", m.zone(x + 20, by, bw, 54, () -> {
            if (!same) use(d);
        }), 70f);
        if (same) {
            Kit.field(g, x + 20, by, bw, 54, 20, a, 0f, 0.5f);
            Kit.textC(g, Ui.b(Ui.tr("Wird benutzt", "In use")), x + w / 2f, by + 27, 15, Kit.al(BONE, a));
        } else {
            ObiMarket.accent(g, may ? Ui.tr("Benutzen", "Use it") : Ui.tr("Mit Premium benutzen", "Use with Premium"), x + 20, by, bw, 54, hv, a);
            if (!may) Kit.icon(g, "lock", x + 48, by + 27, 18, Kit.al(INK, a));
        }
        float hy = m.soft("vanilla", m.zone(x + 20, by + 68, bw, 46, () -> use(null)), 70f);
        Kit.field(g, x + 20, by + 68, bw, 46, 20, a, hy, used == null ? 0.4f : 0f);
        Kit.textC(g, Ui.b(Ui.tr("Minecraft-Look", "Minecraft look")), x + w / 2f, by + 91, 14, Kit.al(Soft.mix(ASH, 0xFFFFFFFF, hy), a));
    }
}
