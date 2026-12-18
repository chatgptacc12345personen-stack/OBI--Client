package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import de.onyx.cosmetics.SkyTint;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The fog colour of the active sky design. 1.15.2: BackgroundRenderer.render takes it from ClientWorld.getFogColor (method_23786). */
@Mixin(BackgroundRenderer.class)
public abstract class FogColorMixin {
    @ModifyExpressionValue(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/world/ClientWorld;method_23786(F)Lnet/minecraft/util/math/Vec3d;"))
    private static Vec3d onyx$fog(Vec3d c) {
        int argb = 0xFF000000 | channel(c.x) << 16 | channel(c.y) << 8 | channel(c.z);
        int t = SkyTint.fog(argb);
        return t == argb ? c : new Vec3d(((t >> 16) & 255) / 255.0, ((t >> 8) & 255) / 255.0, (t & 255) / 255.0);
    }

    private static int channel(double v) {
        return (int) Math.round(Math.max(0.0, Math.min(1.0, v)) * 255.0);
    }
}
