package de.onyx.cosmetics;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;

/** Game test only (GlassTest): the glass and all its parts at the places of the design. Not a menu, the game never opens it. */
final class GlassScreen extends Screen {
    /** The head of the settings instead of the big pane and the dock. */
    final boolean settings;
    /** Measuring: the same parts without glass under them, or without the items. */
    boolean noGlass, noItems;
    float[] sliders = {0f, 0.4f, 1f, 1f};
    boolean[] on = new boolean[18];
    boolean master = true, closed;
    private int dragging = -1;
    private double mx = -1, my = -1;

    private static final Item[] SHOW = {Items.SPYGLASS, Items.GRASS_BLOCK, Items.SHIELD, Items.DIAMOND_CHESTPLATE, Items.ENDER_EYE, Items.TARGET,
        Items.CHISELED_BOOKSHELF, Items.DIAMOND_SWORD, Items.EMERALD, Items.BOW, Items.ELYTRA, Items.RED_BANNER,
        Items.GOLDEN_HELMET, Items.PLAYER_HEAD, Items.CREEPER_HEAD, Items.HEART_OF_THE_SEA, Items.LEATHER_BOOTS, Items.PAINTING};

    GlassScreen(boolean settings) {
        super(Text.literal("Glass"));
        this.settings = settings;
        for (int i = 0; i < on.length; i++) on[i] = i != 8 && i != 9 && i != 11 && i != 16;
    }

    @Override
    protected void init() {
        Kit.fit(width, height);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void renderBackground(DrawContext g, int mouseX, int mouseY, float delta) {
    }

    private void pane(DrawContext g, float x, float y, float w, float h, float r) {
        if (!noGlass) LiquidGlass.pane(g, x, y, w, h, r, 1f);
    }

    private float px() {
        return settings ? Kit.WM - 650 : (Kit.WM - 1400) / 2f;
    }

    private float[] tile(int i) {
        float w = (1400 - 76 - 5 * GlassUi.TILE_GAP) / 6f;
        return new float[]{px() + 38 + i % 6 * (w + GlassUi.TILE_GAP), 70 + 114 + i / 6 * (GlassUi.TILE_H + GlassUi.TILE_GAP), w};
    }

    @Override
    public void render(DrawContext g, int mouseX, int mouseY, float delta) {
        float x = px();
        if (settings) settings(g, x);
        else page(g, x);
    }

    private float hover(float x, float y, float w, float h, float r) {
        return GlassUi.over(mx, my, x, y, w, h, r) ? 1f : 0f;
    }

    private void page(DrawContext g, float x) {
        float y = 70;
        pane(g, x, y, 1400, 780, 56);
        GlassUi.text(g, Ui.d("Funktionen"), x + 38, y + 62, 28, GlassUi.WHITE, 1f);
        float cx = x + 330;
        String[] f = {"Alle", "Neu", "Optik", "Spieler", "Effekte", "HUD"};
        for (int i = 0; i < f.length; i++) {
            float w = GlassUi.pillW(f[i]);
            GlassUi.pill(g, cx, y + 38, f[i], hover(cx, y + 38, w, GlassUi.PILL_H, 24), i == 0 ? 1f : 0f, 1f);
            cx += w + 8;
        }
        GlassUi.search(g, x + 1400 - 38 - 52 - 14 - 210, y + 37, 210, "", "Suchen", false, 0f, 1f);
        GlassUi.close(g, x + 1400 - 38 - 52, y + 36, hover(x + 1400 - 90, y + 36, 52, 52, 26), 1f);
        for (int i = 0; i < 18; i++) {
            float[] t = tile(i);
            float hv = hover(t[0], t[1], t[2], GlassUi.TILE_H, GlassUi.TILE_R);
            GlassUi.tile(g, t[0], t[1], t[2], GlassUi.TILE_H, GlassUi.TILE_R, hv, 0f, 1f);
            if (!noItems) Kit.model(g, new ItemStack(SHOW[i]), t[0] + t[2] / 2f, t[1] + 88, (SHOW[i] instanceof net.minecraft.item.BlockItem ? 66f : 88f) * (1f + 0.12f * hv), -0.5f, 40 + i);
            GlassUi.textC(g, Ui.b(new ItemStack(SHOW[i]).getName().getString()), t[0] + t[2] / 2f, t[1] + GlassUi.TILE_H - 28, 17, GlassUi.WHITE, 1f);
            GlassUi.toggle(g, t[0] + t[2] - 15 - GlassUi.TOGGLE_W, t[1] + 13, GlassUi.TOGGLE_W, GlassUi.TOGGLE_H, on[i] ? 1f : 0f, 1f);
        }
        float dx = (Kit.WM - 912) / 2f, dy = 894;
        pane(g, dx, dy, 912, 128, 64);
        GlassUi.bubble(g, dx + 10, dy + 10, 148, 108, 1f);
        String[] n = {"Funktionen", "Items", "Himmel", "Designs", "Outfit", "Mods"};
        Item[] it = {Items.GRASS_BLOCK, Items.TOTEM_OF_UNDYING, Items.ENDER_EYE, Items.DIAMOND_SWORD, Items.PLAYER_HEAD, Items.AMETHYST_BLOCK};
        for (int i = 0; i < 6; i++) {
            float c = dx + 10 + 148.7f * (i + 0.5f);
            if (!noItems) Kit.model(g, new ItemStack(it[i]), c, dy + 50, 50, -0.5f, 60 + i);
            GlassUi.textC(g, Ui.b(n[i]), c, dy + 99, 16, GlassUi.WHITE, 1f);
        }
    }

    private void settings(DrawContext g, float x) {
        float y = 80, ix = x + 34, iw = 580 - 68;
        pane(g, x, y, 580, 920, 56);
        GlassUi.button(g, ix, y + 34, GlassUi.buttonW("Zurück"), GlassUi.BUTTON_H, "Zurück", hover(ix, y + 34, GlassUi.buttonW("Zurück"), 50, 25), 1f);
        String word = master ? "An" : "Aus";
        GlassUi.switchButton(g, ix + iw - GlassUi.switchButtonW(word), y + 34, word, master ? 1f : 0f, 0f, 1f);
        if (!noItems) Kit.model(g, new ItemStack(Items.DIAMOND_CHESTPLATE), ix + 60, y + 166, 96, -0.5f, 70);
        GlassUi.text(g, Ui.d("Rüstung"), ix + 140, y + 150, 25, GlassUi.WHITE, 1f);
        GlassUi.text(g, Ui.t("Blende deine Rüstung aus."), ix + 140, y + 182, 17, GlassUi.WHITE, 1f);
        GlassUi.text(g, Ui.t("Nur du siehst das."), ix + 140, y + 206, 17, GlassUi.WHITE, 1f);
        String[] n = {"Helm", "Brustplatte", "Hose", "Schuhe"};
        for (int i = 0; i < 4; i++) {
            float sy = sliderY(i);
            GlassUi.slider(g, ix, sy, iw, n[i], sliders[i] < 0.01f ? "Unsichtbar" : Math.round(sliders[i] * 100) + " %", sliders[i], hover(ix, sy, iw, GlassUi.SLIDER_H, 30), 1f);
        }
        GlassUi.button(g, ix, sliderY(4), iw, 68, "Zum ganzen Outfit", hover(ix, sliderY(4), iw, 68, 30), 1f);
        GlassUi.search(g, ix, sliderY(4) + 89, iw - 66, "Diamant", "Suchen", true, 0f, 1f);
        GlassUi.round(g, ix + iw - 50, sliderY(4) + 89, 50, "plus", 0f, 1f);
    }

    private static float sliderY(int i) {
        return 80 + 248 + i * (GlassUi.SLIDER_H + GlassUi.SLIDER_GAP);
    }

    @Override
    public void mouseMoved(double x, double y) {
        mx = x / Kit.U;
        my = y / Kit.U;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        mouseMoved(click.x(), click.y());
        float x = px(), ix = x + 34, iw = 580 - 68;
        if (!settings) {
            if (GlassUi.over(mx, my, x + 1400 - 90, 106, 52, 52, 26)) closed = true;
            for (int i = 0; i < 18; i++) {
                float[] t = tile(i);
                if (GlassUi.over(mx, my, t[0] + t[2] - 22 - GlassUi.TOGGLE_W, t[1] + 4, 58, 44)) on[i] = !on[i];
            }
            return true;
        }
        for (int i = 0; i < 4; i++) if (GlassUi.over(mx, my, ix, sliderY(i), iw, GlassUi.SLIDER_H, 30)) dragging = i;
        float w = GlassUi.switchButtonW(master ? "An" : "Aus");
        if (GlassUi.over(mx, my, ix + iw - w, 114, w, GlassUi.BUTTON_H, 25)) master = !master;
        if (dragging >= 0) sliders[dragging] = GlassUi.sliderAt(mx, ix, iw);
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        dragging = -1;
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        mouseMoved(click.x(), click.y());
        if (dragging >= 0) sliders[dragging] = GlassUi.sliderAt(mx, px() + 34, 580 - 68);
        return true;
    }

    /** Where to click, in Kit pixels. */
    float[] toggleAt(int i) {
        float[] t = tile(i);
        return new float[]{t[0] + t[2] - 15 - GlassUi.TOGGLE_W / 2f, t[1] + 13 + GlassUi.TOGGLE_H / 2f};
    }

    float[] sliderMiddle(int i) {
        return new float[]{px() + 34 + (580 - 68) / 2f, sliderY(i) + 57};
    }
}
