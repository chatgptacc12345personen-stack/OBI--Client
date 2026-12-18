package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.SkyConfig;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.render.CloudRenderer;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** "ohne Wolken": skips cloud rendering (purely visual). 1.21.4: the public renderClouds also takes both matrices. */
@Mixin(CloudRenderer.class)
public abstract class CloudRendererMixin {
    @Inject(method = "renderClouds(ILnet/minecraft/client/option/CloudRenderMode;FLorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lnet/minecraft/util/math/Vec3d;F)V",
            at = @At("HEAD"), cancellable = true)
    private void onyx$clouds(int color, CloudRenderMode mode, float height, Matrix4f view, Matrix4f projection, Vec3d camera, float time, CallbackInfo ci) {
        SkyConfig sky = SkyConfig.current;
        if (sky != null && !sky.clouds()) ci.cancel();
    }
}
