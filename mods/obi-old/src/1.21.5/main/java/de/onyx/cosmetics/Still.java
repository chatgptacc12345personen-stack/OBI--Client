package de.onyx.cosmetics;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.entity.EntityType;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Real 3D items in the menu that stand still. 1.21.5 and older draw their menus at once, so there is no picture to keep:
 * the item is drawn every frame, but its model and measure are only looked up again when something about it changed.
 */
public final class Still {
    private Still() {}

    /** Counts up when textures may have changed: every model is looked up again. */
    static int version;
    /** Game tests: how many models were looked up. */
    static int drawn;

    private static final Map<Integer, Model> MODELS = new HashMap<>();

    /** One item; its number picks the place it is kept in. */
    static final class Model extends ItemEntityRenderState {
        private ItemStack stack0;
        private int made;
        private Object extra;
        private boolean empty;
        /** Blocks it is high or wide, and its middle. */
        private float big;
        private Vector3f mid;
    }

    /**
     * cx, cy: its middle, size: Kit pixels per block, zoom: how much bigger right now (1 = as drawn), a: how visible.
     * extra: what else decides how it looks (a skin that is still loading), or null.
     */
    static void draw(DrawContext g, ItemStack stack, float cx, float cy, float size, float zoom, float yaw, int number, Object extra, float a) {
        if (a <= 0.01f || stack.isEmpty()) return;
        Model st = MODELS.get(number);
        if (st == null || st.made != version || !java.util.Objects.equals(extra, st.extra) || !ItemStack.areItemsAndComponentsEqual(stack, st.stack0)) {
            MODELS.put(number, st = look(stack.copy()));
            st.extra = extra;
        }
        if (st.empty) return;
        // everything fills its place the same, however big it was modelled
        if (st.big > 0.01f) size /= Math.max(0.5f, Math.min(2.5f, st.big));
        Quaternionf rot = turned(yaw);
        de.onyx.cosmetics.compat.V.still(g, st, rot, rot.transform(st.mid, new Vector3f()).negate(), cx * Kit.U, cy * Kit.U, size * zoom * Kit.U, Math.min(1f, a));
    }

    private static Model look(ItemStack stack) {
        Model st = new Model();
        st.stack0 = stack;
        st.made = version;
        st.empty = !fill(st, stack);
        drawn++;
        if (st.empty) return st;
        if (stack.isOf(Items.PLAYER_HEAD)) {
            // its model does not tell its measure: half a block and the hat, hung in the middle
            st.big = 0.53f;
            st.mid = new Vector3f();
            return st;
        }
        var box = st.itemRenderState.getModelBoundingBox();
        st.big = (float) Math.max(box.getLengthY(), Math.max(box.getLengthX(), box.getLengthZ()));
        st.mid = new Vector3f((float) box.getCenter().x, (float) box.getCenter().y, (float) box.getCenter().z);
        return st;
    }

    private static boolean fill(Model st, ItemStack stack) {
        MinecraftClient mc = MinecraftClient.getInstance();
        st.entityType = EntityType.ITEM;
        st.renderedAmount = 1;
        mc.getItemModelManager().clearAndUpdate(st.itemRenderState, stack, ItemDisplayContext.FIXED, mc.world, null, 0);
        if (st.itemRenderState.isEmpty()) return false;
        return true;
    }

    /** A little from above, turned around its own axis. */
    static Quaternionf turned(float yaw) {
        return new Quaternionf().rotateZ((float) Math.PI).rotateX(-0.35f).rotateY(yaw);
    }
}
