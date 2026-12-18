package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.SkyConfig;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.render.CloudRenderer;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** "ohne Wolken": skips cloud rendering (purely visual). */
@Mixin(CloudRenderer.class)
public abstract class CloudRendererMixin {
    @Inject(method = "renderClouds", at = @At("HEAD"), cancellable = true)
    private void onyx$clouds(int color, CloudRenderMode mode, float height, Vec3d camera, long time, float tickDelta, CallbackInfo ci) {
        SkyConfig sky = SkyConfig.current;
        if (sky != null && !sky.clouds()) ci.cancel();
    }
}
