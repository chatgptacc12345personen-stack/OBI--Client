package de.onyx.cosmetics;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** "Item-Größe": a slider with its own switch for the hand, the ground and the slots; beside it your hand in the game, an item on the ground and a hotbar. */
final class ScaleSettings extends SettingsPanel {
    private static final ItemStack[] EXAMPLES = {ObiItems.stack(Items.DIAMOND_SWORD), ObiItems.stack(Items.IRON_PICKAXE), ObiItems.stack(Items.GRASS_BLOCK, 64), ObiItems.stack(Items.GOLDEN_APPLE, 8), ObiItems.stack(Items.ENDER_PEARL, 16), ObiItems.stack(Items.TORCH, 64)};
    private final Features.Feature f;
    private final List<ItemStack> shown = new ArrayList<>();

    ScaleSettings(ObiMenu m, Features.Feature f) {
        super(m);
        this.f = f;
        var player = Minecraft.getInstance().player;
        if (player != null) for (int i = 0; i < 9 && shown.size() < EXAMPLES.length; i++) if (!player.getInventory().getItem(i).isEmpty()) shown.add(player.getInventory().getItem(i).copy());
        for (ItemStack e : EXAMPLES) if (shown.size() < EXAMPLES.length && shown.stream().noneMatch(s -> s.is(e.getItem()))) shown.add(e);
    }

    /** Without a world there is no hand to look at. */
    @Override
    LiveView.Look look() {
        return LiveView.possible() ? LiveView.Look.HAND : LiveView.Look.OFF;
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
        return ItemScale.on;
    }

    @Override
    void flip() {
        Features.set(f.id(), !ItemScale.on);
    }

    @Override
    void picture(GuiGraphicsExtractor g, float cx, float cy, float a) {
        MenuPictures.feature(g, f.id(), cx, cy, 1.05f, 1f, false, a);
    }

    @Override
    void gone() {
        ItemScale.save();
    }

    private static final float SLIDER_W = 384;

    /** The place of a slider: {x, y, width}; its switch follows 10 to the right, then the button for 100 %. */
    static float[] slider(int i) {
        return new float[]{left(), ObiMenu.top() + 190 + 248 + i * (GlassUi.SLIDER_H + GlassUi.SLIDER_GAP), SLIDER_W};
    }

    @Override
    void body(GuiGraphicsExtractor g, float x, float y, float a) {
        ItemScale.Area[] areas = {ItemScale.hand, ItemScale.ground, ItemScale.inventory};
        String[] n = {Ui.tr("In der Hand", "In your hand"), Ui.tr("Auf dem Boden", "On the ground"), Ui.tr("Im Inventar", "In the inventory")};
        boolean is = ItemScale.on;
        float dim = dim(is, a), lo = 0.25f, hi = 2f;
        boolean normal = true;
        for (int i = 0; i < 3; i++) {
            ItemScale.Area o = areas[i];
            float[] s = slider(i);
            slider(g, s[0], s[1], s[2], n[i], Math.round(o.size() * 100) + " %", (o.size() - lo) / (hi - lo), is, dim, v -> {
                o.size(Math.round((lo + (hi - lo) * v) * 20f) / 20f);
                o.on = true;
            }, ItemScale::save);
            cell(g, s[0] + s[2] + 10, s[1], o.key, o.on, is, dim, () -> {
                o.on = !o.on;
                ItemScale.save();
            });
            boolean same = Math.abs(o.size() - 1f) < 0.001f;
            normal &= same;
            float rx = s[0] + s[2] + 10 + GlassUi.CELL_W + 10, ry = s[1] + (GlassUi.SLIDER_H - 50) / 2f, show = m.soft("onreset" + i, !same, 90f);
            boolean over = is && !same && m.zone(rx, ry, 50, 50, o::reset);
            if (show > 0.01f) GlassUi.round(g, rx, ry, 50, "reset", m.soft("reset" + i, over, 70f), dim * show);
        }
        button(g, x, slider(3)[1] + 8, IN, Ui.tr("Alles auf 100 %", "All to 100 %"), dim, !is || normal ? null : () -> {
            for (ItemScale.Area o : areas) o.size(1f);
            ItemScale.save();
        });
        if (a > 0.5f) beside(g, a);
    }

    /** What the camera cannot show: something lying on the ground, and slots. */
    private void beside(GuiGraphicsExtractor g, float a) {
        float free = Kit.WM - RIGHT, big = 240, k = ItemScale.ground.factor() / 2f, cx = free * 0.22f, bottom = Kit.HM * 0.6f + 60;
        LiquidGlass.glow(g, cx - 70 * k - 20, bottom - 8, 140 * k + 40, 10, 5, 16, Kit.al(0x90080414, a));
        Still.draw(g, shown.get(0), cx, bottom - big * k / 2f, big, k, MenuPictures.YAW, 290, null, a); // drawn as large as it can get
        caption(g, Ui.tr("Auf dem Boden", "On the ground"), cx, bottom + 34, a);
        float x = 100, y = Kit.HM - 162, step = 88, f = ItemScale.inventory.factor();
        caption(g, Ui.tr("Im Inventar", "In the inventory"), x + 272, y - 30, a);
        LiquidGlass.pane(g, x, y, 545, 105, 36, a);
        for (int i = 0; i < 6; i++) GlassUi.tile(g, x + 13.5f + i * step, y + 13.5f, 78, 78, 20, 0f, 0f, a);
        for (int i = 0; i < 6; i++) GlassUi.item(g, shown.get(i), x + 52.5f + i * step, y + 52.5f, 64 * f);
        for (int i = 0; i < 6; i++) GlassUi.numbers(g, shown.get(i), x + 52.5f + i * step, y + 52.5f, 64);
        var player = Minecraft.getInstance().player;
        if (!LiveView.possible()) say(g, Ui.tr("In einer Welt siehst du auch deine Hand", "In a world you see your hand as well"), Kit.HM * 0.3f, a);
        else if (player.getMainHandItem().isEmpty()) say(g, Ui.tr("Nimm ein Item in die Hand, dann siehst du es hier", "Hold an item to see it here"), Kit.HM * 0.3f, a);
    }

    private static void caption(GuiGraphicsExtractor g, String s, float cx, float cy, float a) {
        GlassUi.textC(g, Ui.b(s), cx, cy, 18, GlassUi.WHITE, a);
    }
}
