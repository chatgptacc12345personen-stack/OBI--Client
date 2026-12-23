package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.Zoom;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Zoom: a smaller field of view for the world; the hand has its own (calculateHudFov) and stays as it is. */
@Mixin(Camera.class)
public class ZoomFovMixin {
    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void obi$zoomFov(float tickProgress, CallbackInfoReturnable<Float> cir) {
        if (((Camera) (Object) this).isPanoramicMode()) return;
        float fov = cir.getReturnValueF(), zoomed = Zoom.fov(fov);
        if (zoomed != fov) cir.setReturnValue(zoomed);
    }
}
