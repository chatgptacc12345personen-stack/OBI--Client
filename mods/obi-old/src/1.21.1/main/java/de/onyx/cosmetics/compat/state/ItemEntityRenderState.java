package de.onyx.cosmetics.compat.state;

/** See {@link EntityRenderState}: the item and its model, like ItemEntityRenderState of 1.21.2 and 1.21.3. */
public class ItemEntityRenderState extends EntityRenderState {
    public net.minecraft.item.ItemStack stack = net.minecraft.item.ItemStack.EMPTY;
    public net.minecraft.client.render.model.BakedModel model;
    public float uniqueOffset;
}
