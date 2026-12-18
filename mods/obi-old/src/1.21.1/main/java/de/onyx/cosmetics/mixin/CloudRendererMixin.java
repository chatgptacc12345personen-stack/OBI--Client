package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.SkyConfig;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** "ohne Wolken": skips cloud rendering (purely visual). 1.21.1: clouds are drawn by WorldRenderer itself. */
@Mixin(WorldRenderer.class)
public abstract class CloudRendererMixin {
    @Inject(method = "renderClouds(Lnet/minecraft/client/util/math/MatrixStack;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;FDDD)V", at = @At("HEAD"), cancellable = true)
    private void onyx$clouds(MatrixStack matrices, Matrix4f view, Matrix4f projection, float tickDelta, double x, double y, double z, CallbackInfo ci) {
        SkyConfig sky = SkyConfig.current;
        if (sky != null && !sky.clouds()) ci.cancel();
    }
}
