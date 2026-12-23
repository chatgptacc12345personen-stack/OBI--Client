package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.Zoom;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Zoom: a smaller field of view for the world; the hand (changingFov false) stays as it is. */
@Mixin(GameRenderer.class)
public class ZoomFovMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void obi$zoomFov(Camera camera, float tickProgress, boolean changingFov, CallbackInfoReturnable<Float> cir) {
        if (!changingFov || ((GameRenderer) (Object) this).isRenderingPanorama()) return;
        float fov = cir.getReturnValueF(), zoomed = Zoom.fov(fov);
        if (zoomed != fov) cir.setReturnValue(zoomed);
    }
}
