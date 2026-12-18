package de.onyx.cosmetics;

import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;

/** An item turning in a menu; the number picks its own renderer, so many of them fit in one picture. */
public final class ObiModel extends ItemEntityRenderState {
    public final int number;

    ObiModel(int number) {
        this.number = number;
    }
}
