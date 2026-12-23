package de.onyx.cosmetics.mixin;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The finished picture of a 3D element, so the OBI menu can show it again without drawing it anew (see Still). */
@Mixin(PictureInPictureRenderer.class)
public interface SpecialGuiElementRendererAccessor {
    @Accessor("textureView")
    GpuTextureView obi$picture();
}
