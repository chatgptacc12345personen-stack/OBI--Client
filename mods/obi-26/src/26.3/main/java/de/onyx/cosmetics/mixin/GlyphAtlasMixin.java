package de.onyx.cosmetics.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import java.util.function.Supplier;
import net.minecraft.client.gui.font.FontTexture;
import net.minecraft.client.gui.font.GlyphRenderTypes;
import net.minecraft.client.renderer.texture.AbstractTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The OBI fonts are drawn smoothly at any size; Minecraft's own font keeps its hard pixels. */
@Mixin(FontTexture.class)
public abstract class GlyphAtlasMixin extends AbstractTexture {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void obi$smooth(Supplier<String> name, GlyphRenderTypes layers, boolean hasColor, CallbackInfo ci) {
        String n = name.get();
        if (n != null && n.contains("obi:")) this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
    }
}
