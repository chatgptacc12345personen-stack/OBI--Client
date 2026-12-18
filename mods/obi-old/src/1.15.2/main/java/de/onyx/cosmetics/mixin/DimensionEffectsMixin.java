package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.SkyTint;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The glow of sunrise and sunset in the colour of the active sky design. 1.15.2: Dimension.getBackgroundColor (class_2869.method_12446), r, g, b, a or null. */
@Mixin(net.minecraft.class_2869.class)
public abstract class DimensionEffectsMixin {
    @Inject(method = "method_12446", at = @At("RETURN"), cancellable = true)
    private void onyx$glow(float skyAngle, float tickDelta, CallbackInfoReturnable<float[]> cir) {
        float[] c = cir.getReturnValue();
        if (c == null || c.length < 4) return;
        int a = Math.round(Math.max(0f, Math.min(1f, c[3])) * 255f);
        int rgb = ((int) (c[0] * 255f) & 255) << 16 | ((int) (c[1] * 255f) & 255) << 8 | ((int) (c[2] * 255f) & 255);
        int t = SkyTint.sunset(a << 24 | rgb);
        if (t == (a << 24 | rgb)) return;
        // a new array: vanilla hands out its one shared array
        cir.setReturnValue(new float[] {((t >> 16) & 255) / 255f, ((t >> 8) & 255) / 255f, (t & 255) / 255f, c[3]});
    }
}
