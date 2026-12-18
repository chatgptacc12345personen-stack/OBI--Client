package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.api.textures.GpuSampler;
import net.minecraft.resources.Identifier;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.gui.font.FontTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The OBI fonts are drawn smoothly at any size; Minecraft's own font keeps its hard pixels. */
@Mixin(FontTexture.class)
public abstract class GlyphAtlasMixin {
    @ModifyExpressionValue(method = "<init>", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/SamplerCache;getRepeat(Lcom/mojang/renderpearl/api/textures/FilterMode;)Lcom/mojang/renderpearl/api/textures/GpuSampler;"))
    private GpuSampler obi$smooth(GpuSampler vanilla, @Local(argsOnly = true) Identifier id) {
        return id.toString().contains("obi:") ? RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR) : vanilla;
    }
}
