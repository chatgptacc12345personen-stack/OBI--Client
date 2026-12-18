package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.SkyConfig;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** "ohne Wolken": skips cloud rendering (purely visual). */
@Mixin(CloudRenderer.class)
public abstract class CloudRendererMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void onyx$clouds(int color, CloudStatus mode, float height, int range, Vec3 camera, long time, float tickDelta, CallbackInfo ci) {
        SkyConfig sky = SkyConfig.current;
        if (sky != null && !sky.clouds()) ci.cancel();
    }
}
