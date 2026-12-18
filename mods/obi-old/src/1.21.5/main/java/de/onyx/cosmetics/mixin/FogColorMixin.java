package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import de.onyx.cosmetics.SkyTint;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.util.math.ColorHelper;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The fog colour of the active sky design (1.21.5: the biome fog colour after the dimension's own adjustment). */
@Mixin(BackgroundRenderer.class)
public abstract class FogColorMixin {
    @ModifyExpressionValue(method = "getFogColor", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/CubicSampler;sampleColor(Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/CubicSampler$RgbFetcher;)Lnet/minecraft/util/math/Vec3d;"))
    private static Vec3d onyx$fog(Vec3d c) {
        return Vec3d.unpackRgb(SkyTint.fog(ColorHelper.getArgb(c)));
    }
}
