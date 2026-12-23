package de.onyx.cosmetics;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The dock under the big pane: the six pages, and a bubble of glass that glides to the chosen one and rests there. */
final class MenuDock {
    private static final float W = 912, H = 128, BW = 148, BH = 108, STEP = 148.7f, GLIDE = 380f;
    private static final int[] ORDER = {ObiMenu.FUNCTIONS, ObiMenu.ITEMS, ObiMenu.SKY, ObiMenu.DESIGNS, ObiMenu.OUTFIT, ObiMenu.MODS};
    private final ObiMenu m;
    private float from = -1, to = -1;
    private long at;

    MenuDock(ObiMenu m) {
        this.m = m;
    }

    private static String name(int page) {
        return switch (page) {
            case ObiMenu.FUNCTIONS -> Ui.tr("Funktionen", "Features");
            case ObiMenu.ITEMS -> "Items";
            case ObiMenu.SKY -> Ui.tr("Himmel", "Sky");
            case ObiMenu.DESIGNS -> "Designs";
            case ObiMenu.OUTFIT -> "Outfit";
            default -> "Mods";
        };
    }

    /** The middle of this page's place, Kit pixels. */
    static float[] middle(int page) {
        int i = 0;
        while (ORDER[i] != page) i++;
        return new float[]{(Kit.WM - W) / 2f + 10 + STEP * i + BW / 2f, ObiMenu.top() + 894 + H / 2f};
    }

    private float place() {
        return from + (to - from) * Kit.back((Kit.ms() - at) / GLIDE);
    }

    void draw(GuiGraphicsExtractor g, float a) {
        float x = (Kit.WM - W) / 2f, y = ObiMenu.top() + 894;
        LiquidGlass.pane(g, x, y, W, H, 64, a);
        for (int i = 0; i < ORDER.length; i++) {
            if (ORDER[i] != m.number() || to == i) continue;
            from = to < 0 ? i : place();
            to = i;
            at = Kit.ms();
        }
        // it springs a little, but never out of the dock
        GlassUi.bubble(g, Math.max(x + 4, Math.min(x + W - BW - 4, x + 10 + STEP * place())), y + 10, BW, BH, a);
        for (int i = 0; i < ORDER.length; i++) {
            int p = ORDER[i];
            float cx = x + 10 + STEP * i + BW / 2f;
            float hv = m.soft("dock" + p, m.zone(cx - BW / 2f, y + 8, BW, H - 16, () -> m.show(p)), 70f);
            MenuPictures.dock(g, p, cx, y + 50, 1f + 0.14f * hv, a);
            GlassUi.textC(g, Ui.b(name(p)), cx, y + 99, 16, GlassUi.WHITE, a);
        }
    }
}
