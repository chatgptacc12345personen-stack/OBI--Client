package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import de.onyx.cosmetics.SkyTint;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The fog colour of the active sky design (1.21.1: the biome fog colour inside BackgroundRenderer.render). */
@Mixin(BackgroundRenderer.class)
public abstract class FogColorMixin {
    @ModifyExpressionValue(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/CubicSampler;sampleColor(Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/CubicSampler$RgbFetcher;)Lnet/minecraft/util/math/Vec3d;"))
    private static Vec3d onyx$fog(Vec3d c) {
        int argb = 0xFF000000 | channel(c.x) << 16 | channel(c.y) << 8 | channel(c.z);
        return Vec3d.unpackRgb(SkyTint.fog(argb));
    }

    private static int channel(double v) {
        return (int) Math.round(Math.max(0.0, Math.min(1.0, v)) * 255.0);
    }
}
