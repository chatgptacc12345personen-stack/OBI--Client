package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.ObiFx;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.state.WorldRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws jump circles and step tiles in the main world pass, right where vanilla draws the block
 * outline (same camera-relative matrices). Only the non-translucent call, so once per frame.
 */
@Mixin(WorldRenderer.class)
public class WorldRendererFxMixin {
    @Inject(method = "renderTargetBlockOutline", at = @At("HEAD"))
    private void obi$ground(VertexConsumerProvider.Immediate immediate, MatrixStack matrices, boolean translucent, WorldRenderState state, CallbackInfo ci) {
        if (!translucent && state.cameraRenderState != null) ObiFx.renderGround(matrices, state.cameraRenderState.pos);
    }
}
