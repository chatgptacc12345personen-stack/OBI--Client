package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.ObiStage;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The live menu scene uses the field of view it was recorded with. */
@Mixin(Camera.class)
public class StageFovMixin {
    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void obi$stageFov(float tickProgress, CallbackInfoReturnable<Float> cir) {
        if (ObiStage.live()) cir.setReturnValue(ObiStage.fov());
    }
}
