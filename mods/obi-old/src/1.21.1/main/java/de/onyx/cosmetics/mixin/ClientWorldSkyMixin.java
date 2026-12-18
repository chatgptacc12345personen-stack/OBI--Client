package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.SkyTint;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sky colour and star brightness of the active sky design. 1.21.1: the sky colour is a Vec3d (r, g, b 0..1), not an int. */
@Mixin(ClientWorld.class)
public abstract class ClientWorldSkyMixin {
    @Inject(method = "getSkyColor", at = @At("RETURN"), cancellable = true)
    private void onyx$sky(Vec3d cameraPos, float tickDelta, CallbackInfoReturnable<Vec3d> cir) {
        Vec3d v = cir.getReturnValue();
        int c = 0xFF000000 | channel(v.x) << 16 | channel(v.y) << 8 | channel(v.z);
        int t = SkyTint.sky(c);
        if (t != c) cir.setReturnValue(new Vec3d(((t >> 16) & 255) / 255.0, ((t >> 8) & 255) / 255.0, (t & 255) / 255.0));
    }

    private static int channel(double d) {
        return (int) Math.round(Math.max(0.0, Math.min(1.0, d)) * 255.0);
    }

    @Inject(method = "getStarBrightness", at = @At("RETURN"), cancellable = true)
    private void onyx$stars(CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(SkyTint.stars(cir.getReturnValueF()));
    }
}
