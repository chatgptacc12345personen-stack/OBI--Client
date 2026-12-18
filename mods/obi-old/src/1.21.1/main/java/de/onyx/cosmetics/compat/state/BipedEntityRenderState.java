package de.onyx.cosmetics.compat.state;

import net.minecraft.item.ItemStack;

/** See {@link EntityRenderState}. */
public class BipedEntityRenderState extends LivingEntityRenderState {
    public boolean isUsingItem;
    public net.minecraft.util.Hand activeHand = net.minecraft.util.Hand.MAIN_HAND;
    public int itemUseTime;
    public ItemStack equippedChestStack = ItemStack.EMPTY;
}
