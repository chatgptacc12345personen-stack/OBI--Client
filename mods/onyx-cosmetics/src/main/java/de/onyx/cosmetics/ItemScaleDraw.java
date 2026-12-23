package de.onyx.cosmetics;

import de.onyx.cosmetics.fx.DrawLater;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;

/** Draws items in the sizes of ItemScale; called by the ItemScale mixins. */
public final class ItemScaleDraw {
    private ItemScaleDraw() {}

    /** Counts, durability bars and cooldowns wait here until all items of the slots or the hotbar are drawn. */
    public static final DrawLater later = new DrawLater();

    /** Begins a group of slots; only items above 100 % reach into the slot next to them. */
    public static void slots() {
        later.begin(ItemScale.inventory.factor() > 1f);
    }

    /** Item in the own hand, seen in first person. True: scaled, pop the matrices after drawing. */
    public static boolean hand(MatrixStack m) {
        return scaled(m, ItemScale.hand.factor());
    }

    /** Item in the hand of a body: only the own one changes. True: scaled, pop the matrices after drawing. */
    public static boolean hand(EntityRenderState state, MatrixStack m) {
        float f = ItemScale.hand.factor();
        if (f == 1f || !(state instanceof PlayerEntityRenderState p)) return false;
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.player != null && p.id == mc.player.getId() && scaled(m, f);
    }

    private static boolean scaled(MatrixStack m, float f) {
        if (f == 1f) return false;
        m.push();
        m.scale(f, f, f);
        return true;
    }

    /** Item on the ground, before its height is set: it grows from the ground up. The items in OBI menus stay. */
    public static void ground(EntityRenderState state, MatrixStack m) {
        float f = ItemScale.ground.factor();
        if (f != 1f && !(state instanceof ObiModel || state instanceof Still.Model)) m.scale(f, f, f);
    }

    /** Item at x, y in a slot, in the hotbar or at the mouse: around its middle. True: scaled, pop the matrices after drawing. */
    public static boolean slot(DrawContext g, int x, int y) {
        float f = ItemScale.inventory.factor();
        if (f == 1f) return false;
        g.getMatrices().pushMatrix();
        g.getMatrices().translate(x + 8, y + 8);
        g.getMatrices().scale(f, f);
        g.getMatrices().translate(-(x + 8), -(y + 8));
        return true;
    }
}
