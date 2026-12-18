package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import de.onyx.cosmetics.ObiFx;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws jump circles and step tiles in the main world pass, right where vanilla draws the block outline.
 * 1.21.1: no renderTargetBlockOutline yet; the outline is part of WorldRenderer.render, right after the block
 * breaking overlay (third checkEmpty). Same camera-relative matrices, once per frame.
 */
@Mixin(WorldRenderer.class)
public class WorldRendererFxMixin {
    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/WorldRenderer;checkEmpty(Lnet/minecraft/client/util/math/MatrixStack;)V", ordinal = 2, shift = At.Shift.AFTER))
    private void obi$ground(RenderTickCounter ticks, boolean blockOutlines, Camera camera, GameRenderer gameRenderer, LightmapTextureManager lightmap,
                            Matrix4f view, Matrix4f projection, CallbackInfo ci, @Local(ordinal = 0) MatrixStack matrices) {
        ObiFx.renderGround(matrices, camera.getPos());
    }
}
