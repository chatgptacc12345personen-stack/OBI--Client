package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.SkyTint;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sky colour and star brightness of the active sky design. */
@Mixin(ClientWorld.class)
public abstract class ClientWorldSkyMixin {
    @Inject(method = "getSkyColor", at = @At("RETURN"), cancellable = true)
    private void onyx$sky(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(SkyTint.sky(cir.getReturnValueI()));
    }

    @Inject(method = "getStarBrightness", at = @At("RETURN"), cancellable = true)
    private void onyx$stars(CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(SkyTint.stars(cir.getReturnValueF()));
    }
}
