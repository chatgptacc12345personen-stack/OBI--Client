package de.onyx.cosmetics;

import net.minecraft.world.item.ItemDisplayContext;

/** Where the item that is being drawn right now is shown (set by ItemContextMixin). */
public final class ItemContext {
    public static ItemDisplayContext current = ItemDisplayContext.NONE;
    private ItemContext() {}
}
