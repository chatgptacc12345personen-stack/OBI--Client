package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.SkyTint;
import net.minecraft.client.render.DimensionEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The glow of sunrise and sunset in the colour of the active sky design. */
@Mixin(DimensionEffects.Overworld.class)
public abstract class DimensionEffectsMixin {
    @Inject(method = "getSkyColor", at = @At("RETURN"), cancellable = true)
    private void onyx$glow(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(SkyTint.sunset(cir.getReturnValueI()));
    }
}
