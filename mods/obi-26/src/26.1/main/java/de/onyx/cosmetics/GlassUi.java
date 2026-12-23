package de.onyx.cosmetics;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * What lies on the glass (LiquidGlass) in every OBI menu: tiles, switches, sliders, buttons, pills, the search
 * field, the X, the bubble of the dock. Only drawing and "is the mouse on it": the menus keep state and actions.
 * Places are Kit pixels. hover, on, sel are eased 0..1 by the caller, a = how visible.
 */
final class GlassUi {
    private GlassUi() {}

    static final int WHITE = 0xFFFFFFFF;
    /** Sizes from the design. */
    static final float TILE_H = 192f, TILE_R = 34f, TILE_GAP = 16f, BUTTON_H = 50f, PILL_H = 48f, CLOSE = 52f,
        TOGGLE_W = 44f, TOGGLE_H = 26f, BIG_TOGGLE_W = 54f, BIG_TOGGLE_H = 32f, SLIDER_H = 87f, SLIDER_GAP = 21f, CELL_W = 58f;
    private static final float KNOB_W = 46f, KNOB_H = 30f, SLIDER_PAD = 24f;

    // ------------------------------------------------------------------ hit tests

    static boolean over(double mx, double my, float x, float y, float w, float h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    /** The same for a shape with round corners. */
    static boolean over(double mx, double my, float x, float y, float w, float h, float r) {
        if (!over(mx, my, x, y, w, h)) return false;
        r = Math.min(r, Math.min(w, h) / 2f);
        double dx = Math.max(0, Math.max(x + r - mx, mx - (x + w - r))), dy = Math.max(0, Math.max(y + r - my, my - (y + h - r)));
        return dx * dx + dy * dy <= r * r;
    }

    // ------------------------------------------------------------------ text

    private static int shade(int argb, float a) {
        return Kit.al(0x8C0A0519, a * (argb >>> 24) / 255f);
    }

    /** Text with a small dark shadow, so it is readable in front of snow as well. */
    static void text(GuiGraphicsExtractor g, Component t, float x, float y, float px, int argb, float a) {
        Kit.text(g, t, x, y + Math.min(1.6f, px * 0.09f), px, shade(argb, a));
        Kit.text(g, t, x, y, px, Kit.al(argb, a));
    }

    static void textC(GuiGraphicsExtractor g, Component t, float x, float y, float px, int argb, float a) {
        text(g, t, x - Kit.width(t, px) / 2f, y, px, argb, a);
    }

    static void textR(GuiGraphicsExtractor g, Component t, float x, float y, float px, int argb, float a) {
        text(g, t, x - Kit.width(t, px), y, px, argb, a);
    }

    /** A name in one or two lines and the size of its letters. */
    record Lines(net.minecraft.network.chat.Component[] text, float px) {}

    /** Names under small pictures, never cut off: smaller letters, then two lines, long German words at their seam. */
    static final class Names {
        private static final String[] SEAMS = {"untergang", "schmetterling", "flügel", "umhang", "schein", "krone", "drache", "handschuh", "schuh", "stiefel", "rucksack", "mütze", "helm", "maske", "brille", "blüte", "blumen", "kranz", "kette", "ritter", "kreis", "falter", "fledermaus", "schwanz", "splitter", "hütchen", "torte", "kapuze", "sprossen", "marke", "mann", "panzer", "flaschen", "schultern", "scheiben", "socken", "helix", "schwarm", "ringe", "kugeln"};
        private final float w, px;
        private final java.util.Map<String, Lines> known = new java.util.HashMap<>();

        Names(float w, float px) {
            this.w = w;
            this.px = px;
        }

        Lines of(String s) {
            Lines l = known.get(s);
            if (l == null) known.put(s, l = lines(s));
            return l;
        }

        private Lines lines(String s) {
            float one = size(s, px);
            if (one >= px * 0.92f) return new Lines(new Component[]{Ui.b(s)}, one);
            String[] best = null;
            float most = 0f;
            for (int i = 1; i < s.length() - 1; i++) {
                boolean gap = s.charAt(i) == ' ', dash = s.charAt(i - 1) == '-';
                if (!gap && !dash && !seam(s, i)) continue;
                String a = s.substring(0, i) + (gap || dash ? "" : "-"), b = s.substring(gap ? i + 1 : i);
                float p = Math.min(size(a, px), size(b, px)) - (gap || dash ? 0f : 0.4f);
                if (p > most + 0.01f || p > most - 0.01f && best != null && Math.abs(a.length() - b.length()) < Math.abs(best[0].length() - best[1].length())) {
                    most = p;
                    best = new String[]{a, b};
                }
            }
            return best == null || most <= one ? new Lines(new Component[]{Ui.b(s)}, one) : new Lines(new Component[]{Ui.b(best[0]), Ui.b(best[1])}, most);
        }

        private float size(String s, float px) {
            return fitPx(s, w, px, 1f);
        }

        private static boolean seam(String s, int i) {
            if (s.charAt(i - 1) == ' ') return false;
            for (String e : SEAMS) if (s.startsWith(e, i)) return true;
            return false;
        }
    }

    /** y: the middle of all lines. */
    static void lines(GuiGraphicsExtractor g, Lines l, float cx, float y, float a) {
        float step = l.px() * 1.13f;
        for (int i = 0; i < l.text().length; i++) textC(g, l.text()[i], cx, y + (i - (l.text().length - 1) / 2f) * step, l.px(), WHITE, a);
    }

    // ------------------------------------------------------------------ surfaces

    /** A brighter field on the glass with a thin edge of light; it does not bend the light again. */
    static void tile(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float hover, float sel, float a) {
        LiquidGlass.fill(g, x, y, w, h, r, Kit.al(Soft.mix(Soft.mix(0x18FFFFFF, 0x30FFFFFF, hover), 0x4DFFFFFF, sel), a));
        LiquidGlass.ring(g, x, y, w, h, r, 1.2f, Kit.al(Soft.mix(0x78FFFFFF, 0xC8FFFFFF, Math.max(hover, sel)), a), Kit.al(Soft.mix(0x48FFFFFF, 0x78FFFFFF, Math.max(hover, sel)), a));
    }

    /** The bubble that glides to the chosen page of the dock. */
    static void bubble(GuiGraphicsExtractor g, float x, float y, float w, float h, float a) {
        float r = h / 2f;
        LiquidGlass.glow(g, x, y + 8, w, h, r, 20, Kit.al(0x500A0519, a));
        LiquidGlass.fillV(g, x, y, w, h, r, Kit.al(0x52FFFFFF, a), Kit.al(0x3AFFFFFF, a));
        LiquidGlass.ring(g, x + 1, y + 1, w - 2, h - 2, r - 1, 4f, Kit.al(0x24FFFFFF, a), Kit.al(0x14FFFFFF, a));
        LiquidGlass.ring(g, x, y, w, h, r, 1.6f, Kit.al(0xE0FFFFFF, a), Kit.al(0x90FFFFFF, a));
    }

    // ------------------------------------------------------------------ controls

    /** The switch alone; normally TOGGLE_W x TOGGLE_H, in the head of the settings BIG_TOGGLE_W x BIG_TOGGLE_H. */
    static void toggle(GuiGraphicsExtractor g, float x, float y, float w, float h, float on, float a) {
        float pad = h * 0.12f, k = h - 2 * pad;
        LiquidGlass.fill(g, x, y, w, h, h / 2f, Kit.al(Soft.mix(0x8C1C1230, 0xFF000000 | LiquidGlass.VIOLET, on), a));
        LiquidGlass.ring(g, x, y, w, h, h / 2f, 1.2f, Kit.al(0x60FFFFFF, a), Kit.al(0x48FFFFFF, a));
        LiquidGlass.fill(g, x + pad + (w - 2 * pad - k) * on, y + pad, k, k, k / 2f, Kit.al(WHITE, a));
    }

    /** The size (px, at least min) at which this bold text fits into w. */
    static float fitPx(String s, float w, float px, float min) {
        float is = Kit.width(Ui.b(s), px);
        return is <= w ? px : Math.max(min, px * w / is - 0.01f);
    }

    /** Width of a button with this text. */
    static float buttonW(String label) {
        return Kit.width(Ui.b(label), 17) + 48;
    }

    /** A long button (BUTTON_H high, or as high as the place is). */
    static void button(GuiGraphicsExtractor g, float x, float y, float w, float h, String label, float hover, float a) {
        tile(g, x, y, w, h, Math.min(30f, h / 2f), hover, 0f, a);
        textC(g, Kit.fit(label, w - 36, 17, true), x + w / 2f, y + h / 2f, 17, WHITE, a);
    }

    /** The one button that matters most, in OBI violet. */
    static void accent(GuiGraphicsExtractor g, float x, float y, float w, float h, String label, float hover, float a) {
        LiquidGlass.fillV(g, x, y, w, h, h / 2f, Kit.al(Soft.mix(0xFF9B73FA, 0xFFAE8CFF, hover), a), Kit.al(Soft.mix(0xFF7440E0, 0xFF8655F0, hover), a));
        LiquidGlass.ring(g, x, y, w, h, h / 2f, 1.4f, Kit.al(0xE0FFFFFF, a), Kit.al(0x90FFFFFF, a));
        textC(g, Kit.fit(label, w - 30, 17, true), x + w / 2f, y + h / 2f, 17, WHITE, a);
    }

    /** What it costs in credits, its right upper corner at right, top. */
    static void price(GuiGraphicsExtractor g, int credits, float right, float top, float a) {
        Component t = Ui.b(ObiShop.num(credits));
        float w = Kit.width(t, 15) + 36, x = right - w;
        LiquidGlass.fill(g, x, top, w, 24, 12, Kit.al(0xFF6D3BD8, a));
        LiquidGlass.ring(g, x, top, w, 24, 12, 1f, Kit.al(0x90FFFFFF, a), Kit.al(0x50FFFFFF, a));
        icon(g, "star", x + 15, top + 12, 13, a);
        text(g, t, x + 26, top + 12, 15, WHITE, a);
    }

    /** Width of a button with this text and a switch in it. */
    static float switchButtonW(String label) {
        return Kit.width(Ui.b(label), 17) + 22 + 14 + BIG_TOGGLE_W + 10;
    }

    /** A button with a switch in it: "An" in the head of the settings. */
    static void switchButton(GuiGraphicsExtractor g, float x, float y, String label, float on, float hover, float a) {
        float w = switchButtonW(label);
        tile(g, x, y, w, BUTTON_H, BUTTON_H / 2f, hover, 0f, a);
        text(g, Ui.b(label), x + 22, y + BUTTON_H / 2f, 17, WHITE, a);
        toggle(g, x + w - 10 - BIG_TOGGLE_W, y + (BUTTON_H - BIG_TOGGLE_H) / 2f, BIG_TOGGLE_W, BIG_TOGGLE_H, on, a);
    }

    /** A round button with one of the menu icons. */
    static void round(GuiGraphicsExtractor g, float x, float y, float size, String icon, float hover, float a) {
        round(g, x, y, size, icon, hover, 0f, a);
    }

    /** sel: it is the chosen one. */
    static void round(GuiGraphicsExtractor g, float x, float y, float size, String icon, float hover, float sel, float a) {
        tile(g, x, y, size, size, size / 2f, hover, sel, a);
        icon(g, icon, x + size / 2f, y + size / 2f, size * 0.46f * (1f + 0.1f * hover), a);
    }

    /** The X that closes a menu, CLOSE wide and high. */
    static void close(GuiGraphicsExtractor g, float x, float y, float hover, float a) {
        round(g, x, y, CLOSE, "close", hover, a);
    }

    /** One of the menu icons, also where the Soft shaders do not work. */
    static void icon(GuiGraphicsExtractor g, String name, float cx, float cy, float size, float a) {
        picture(g, Identifier.fromNamespaceAndPath("obi", "textures/gui/icon/" + name + ".png"), 1, 1, cx - size / 2f, cy - size / 2f, size, size, 0f, a);
    }

    static void picture(GuiGraphicsExtractor g, ObiImages.Image i, float x, float y, float w, float h, float r, float a) {
        picture(g, i.id(), i.w(), i.h(), x, y, w, h, r, a);
    }

    /** A picture that fills the place (cropped, never stretched); without the Soft shaders with square corners. */
    private static void picture(GuiGraphicsExtractor g, Identifier id, int tw, int th, float x, float y, float w, float h, float r, float a) {
        float u = Kit.U;
        int c = Kit.al(WHITE, a);
        if (c >>> 24 == 0) return;
        if (LiquidGlass.level() > LiquidGlass.PLAIN) {
            Soft.cover(g, id, tw, th, x * u, y * u, w * u, h * u, r * u, 1f, c);
            return;
        }
        float k = Math.max(w / tw, h / th), du = w / (tw * k), dv = h / (th * k), s = Soft.sf();
        var m = g.pose();
        m.pushMatrix();
        m.scale(1f / s, 1f / s);
        int pw = Math.round(w * u * s), ph = Math.round(h * u * s), n = 4096; // the texture counted in steps of 1/4096
        g.blit(RenderPipelines.GUI_TEXTURED, id, Math.round(x * u * s), Math.round(y * u * s), (0.5f - du / 2f) * n, (0.5f - dv / 2f) * n, pw, ph, Math.round(du * n), Math.round(dv * n), n, n, c);
        m.popMatrix();
    }

    static float pillW(String label) {
        return pillW(label, PILL_H);
    }

    /** Lower pills have smaller letters. */
    static float pillW(String label, float h) {
        return Kit.width(Ui.b(label), pillPx(h)) + h * 0.8f;
    }

    private static float pillPx(float h) {
        return h >= PILL_H ? 17f : 15f;
    }

    /** A filter, PILL_H high; sel = chosen. */
    static void pill(GuiGraphicsExtractor g, float x, float y, String label, float hover, float sel, float a) {
        pill(g, x, y, PILL_H, label, hover, sel, a);
    }

    static void pill(GuiGraphicsExtractor g, float x, float y, float h, String label, float hover, float sel, float a) {
        float w = pillW(label, h);
        tile(g, x, y, w, h, h / 2f, hover, sel, a);
        textC(g, Ui.b(label), x + w / 2f, y + h / 2f, pillPx(h), WHITE, a);
    }

    /** The search field, BUTTON_H high; hint while nothing is typed. active: shows the cursor. */
    static void search(GuiGraphicsExtractor g, float x, float y, float w, String query, String hint, boolean active, float hover, float a) {
        tile(g, x, y, w, BUTTON_H, BUTTON_H / 2f, active ? 1f : hover, 0f, a);
        float cy = y + BUTTON_H / 2f, end = x + 22;
        if (query.isEmpty()) {
            text(g, Ui.b(hint), x + 22, cy, 17, 0xE6FFFFFF, a);
        } else {
            String s = query; // the end of a long text stays in view
            while (s.length() > 1 && Kit.width(Ui.b(s), 17) > w - 50) s = s.substring(1);
            text(g, Ui.b(s), x + 22, cy, 17, WHITE, a);
            end += Kit.width(Ui.b(s), 17) + 3;
        }
        if (active && Kit.ms() % 1000 < 550) LiquidGlass.fill(g, end, cy - 10, 2, 20, 1, Kit.al(WHITE, a));
    }

    /** A line with a switch at its end; room: how much stays free at its left for a picture. */
    static void switchRow(GuiGraphicsExtractor g, float x, float y, float w, float h, String label, float room, float on, float hover, float a) {
        tile(g, x, y, w, h, h / 2f, hover, 0f, a);
        text(g, Kit.fit(label, w - 44 - room - TOGGLE_W, 17, true), x + 20 + room, y + h / 2f, 17, WHITE, a);
        toggle(g, x + w - 16 - TOGGLE_W, y + (h - TOGGLE_H) / 2f, TOGGLE_W, TOGGLE_H, on, a);
    }

    /** A round spot of colour around cx, cy; sel: a bright, thicker edge. */
    static void dot(GuiGraphicsExtractor g, float cx, float cy, float d, int rgb, float hover, float sel, float a) {
        float s = d * (1f + 0.08f * hover);
        LiquidGlass.fill(g, cx - s / 2f, cy - s / 2f, s, s, s / 2f, Kit.al(0xFF000000 | rgb, a));
        int c = Kit.al(Soft.mix(0x90FFFFFF, 0xFFFFFFFF, Math.max(hover, sel)), a);
        LiquidGlass.ring(g, cx - s / 2f, cy - s / 2f, s, s, s / 2f, 1.5f + 2f * sel, c, c);
    }

    /** Cuts off what is drawn from now on around this place; ends with disableScissor. */
    static void clip(GuiGraphicsExtractor g, float x, float y, float w, float h) {
        g.enableScissor((int) Math.floor(x * Kit.U), (int) Math.floor(y * Kit.U), (int) Math.ceil((x + w) * Kit.U), (int) Math.ceil((y + h) * Kit.U));
    }

    /** How far a list is scrolled: h of its total height can be seen from y down. Nothing if all of it fits. */
    static void bar(GuiGraphicsExtractor g, float x, float y, float h, float total, float at, float a) {
        if (total - h <= 1f) return;
        float b = Math.max(40f, h * h / total);
        LiquidGlass.fill(g, x, y + (h - b) * (at / (total - h)), 6, b, 3, Kit.al(0x70FFFFFF, a));
    }

    /** A list inside a page that scrolls on its own and follows the wheel softly. */
    static final class Scroll {
        private float at, goal;

        float at() {
            return at;
        }

        void by(float wheel) {
            goal -= wheel;
        }

        void to(float y) {
            goal = y;
        }

        void zero() {
            at = goal = 0f;
        }

        void run(float max, float dt) {
            max = Math.max(0f, max);
            goal = Math.max(0f, Math.min(goal, max));
            at = Math.min(max, at + (goal - at) * Math.min(1f, dt / 70f));
            if (Math.abs(goal - at) < 0.3f) at = goal;
        }
    }

    /** A narrow field beside a slider with only a switch in it, SLIDER_H high. */
    static void switchCell(GuiGraphicsExtractor g, float x, float y, float on, float hover, float a) {
        tile(g, x, y, CELL_W, SLIDER_H, 29, hover, 0f, a);
        toggle(g, x + (CELL_W - TOGGLE_W) / 2f, y + (SLIDER_H - TOGGLE_H) / 2f, TOGGLE_W, TOGGLE_H, on, a);
    }

    /** An item as in a slot around cx, cy, size wide; it cannot fade. */
    static void item(GuiGraphicsExtractor g, ItemStack stack, float cx, float cy, float size) {
        in(g, cx, cy, size, () -> g.item(stack, -8, -8));
    }

    /** Its count and durability bar, in the size of the slot. */
    static void numbers(GuiGraphicsExtractor g, ItemStack stack, float cx, float cy, float size) {
        in(g, cx, cy, size, () -> g.itemDecorations(Minecraft.getInstance().font, stack, -8, -8));
    }

    private static void in(GuiGraphicsExtractor g, float cx, float cy, float size, Runnable draw) {
        var m = g.pose();
        float k = size * Kit.U / 16f;
        m.pushMatrix();
        m.translate(cx * Kit.U, cy * Kit.U);
        m.scale(k, k);
        draw.run();
        m.popMatrix();
    }

    // ------------------------------------------------------------------ slider

    /** A slider in its own field, SLIDER_H high: name, value in words, track. v = 0..1. */
    static void slider(GuiGraphicsExtractor g, float x, float y, float w, String name, String value, float v, float hover, float a) {
        v = Kit.clamp01(v);
        tile(g, x, y, w, SLIDER_H, 30, hover * 0.5f, 0f, a);
        Component val = Ui.b(value);
        textR(g, val, x + w - SLIDER_PAD, y + 28, 18, WHITE, a);
        text(g, Kit.fit(name, w - 3 * SLIDER_PAD - Kit.width(val, 18), 18, true), x + SLIDER_PAD, y + 28, 18, WHITE, a);
        float tx = x + SLIDER_PAD, tw = w - 2 * SLIDER_PAD, cy = y + 57, kx = tx + (tw - KNOB_W) * v;
        LiquidGlass.fill(g, tx, cy - 6, tw, 12, 6, Kit.al(0x40FFFFFF, a));
        if (v > 0.001f) LiquidGlass.fill(g, tx, cy - 6, kx + KNOB_W / 2f - tx, 12, 6, Kit.al(0xFFC4B0FF, a));
        LiquidGlass.glow(g, kx + 2, cy - KNOB_H / 2f + 4, KNOB_W - 4, KNOB_H, KNOB_H / 2f, 9, Kit.al(0x900A0519, a));
        LiquidGlass.fillV(g, kx, cy - KNOB_H / 2f, KNOB_W, KNOB_H, KNOB_H / 2f, Kit.al(0xFFFFFFFF, a), Kit.al(0xFFE9DFFF, a));
    }

    /** The value (0..1) of a slider at x with this width when the mouse is at mx. */
    static float sliderAt(double mx, float x, float w) {
        return Kit.clamp01((float) (mx - x - SLIDER_PAD - KNOB_W / 2f) / (w - 2 * SLIDER_PAD - KNOB_W));
    }
}
