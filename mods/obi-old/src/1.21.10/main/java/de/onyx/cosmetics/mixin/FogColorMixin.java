package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import de.onyx.cosmetics.SkyTint;
import net.minecraft.client.render.fog.StandardFogModifier;
import net.minecraft.util.math.ColorHelper;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The fog colour of the active sky design. */
@Mixin(StandardFogModifier.class)
public abstract class FogColorMixin {
    @ModifyExpressionValue(method = "getFogColor", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/DimensionEffects;adjustFogColor(Lnet/minecraft/util/math/Vec3d;F)Lnet/minecraft/util/math/Vec3d;"))
    private Vec3d onyx$fog(Vec3d c) {
        return Vec3d.unpackRgb(SkyTint.fog(ColorHelper.getArgb(c)));
    }
}
