package de.onyx.cosmetics.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The list of things the GUI draws this frame, so OBI can add its own smooth shapes (see Soft). */
@Mixin(GuiGraphicsExtractor.class)
public interface DrawContextAccessor {
    @Accessor("guiRenderState")
    GuiRenderState obi$state();
}
