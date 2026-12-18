package de.onyx.cosmetics.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import de.onyx.cosmetics.ObiFx;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws jump circles and step tiles in the main world pass, right where vanilla draws the block
 * outline (same camera-relative matrices). Only the non-translucent call, so once per frame.
 */
@Mixin(LevelRenderer.class)
public class WorldRendererFxMixin {
    @Inject(method = "renderBlockOutline", at = @At("HEAD"))
    private void obi$ground(MultiBufferSource.BufferSource immediate, PoseStack matrices, boolean translucent, LevelRenderState state, CallbackInfo ci) {
        if (!translucent && state.cameraRenderState != null) ObiFx.renderGround(matrices, state.cameraRenderState.pos);
    }
}
