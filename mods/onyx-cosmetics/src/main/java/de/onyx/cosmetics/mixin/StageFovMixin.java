package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.ObiStage;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The live menu scene uses the field of view it was recorded with. */
@Mixin(GameRenderer.class)
public class StageFovMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void obi$stageFov(Camera camera, float tickProgress, boolean changingFov, CallbackInfoReturnable<Float> cir) {
        if (ObiStage.live()) cir.setReturnValue(ObiStage.fov());
    }
}
