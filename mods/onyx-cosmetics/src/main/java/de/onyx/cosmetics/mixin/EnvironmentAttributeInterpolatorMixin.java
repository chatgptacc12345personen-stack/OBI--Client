package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.SkyConfig;
import net.minecraft.world.World;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeInterpolator;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Every visual sky value (sky color, fog color, sunrise glow, stars) is read through the camera's
 * attribute interpolator. Swapping the values here changes the sky without touching any rendering code.
 * Only the overworld and only on the client; gameplay attributes are never changed.
 */
@Mixin(EnvironmentAttributeInterpolator.class)
public abstract class EnvironmentAttributeInterpolatorMixin {
    @Shadow
    World world;

    @Inject(method = "get", at = @At("RETURN"), cancellable = true)
    private <V> void onyx$sky(EnvironmentAttribute<V> attribute, float tickDelta, CallbackInfoReturnable<V> cir) {
        SkyConfig sky = SkyConfig.current;
        if (sky == null || world == null || !world.isClient() || world.getRegistryKey() != World.OVERWORLD) return;
        Object original = cir.getReturnValue();
        Object replaced = null;
        if (attribute == EnvironmentAttributes.SKY_COLOR_VISUAL && original instanceof Integer c) {
            replaced = 0xFF000000 | scale(sky.top(), dayFactor(sky, c));
        } else if (attribute == EnvironmentAttributes.FOG_COLOR_VISUAL && original instanceof Integer c) {
            replaced = (c & 0xFF000000) | scale(sky.fog(), dayFactor(sky, c));
        } else if (attribute == EnvironmentAttributes.SUNRISE_SUNSET_COLOR_VISUAL && original instanceof Integer c) {
            // keep vanilla timing (alpha), tint the glow with the design's horizon color
            replaced = (c & 0xFF000000) | (sky.horizon() & 0xFFFFFF);
        } else if (attribute == EnvironmentAttributes.STAR_BRIGHTNESS_VISUAL && original instanceof Float f) {
            float base = sky.dark() ? Math.max(f, 0.5f) : f;
            replaced = sky.stars() <= 0f ? 0f : Math.min(1f, base * (0.4f + 1.2f * sky.stars()));
        }
        if (replaced != null) {
            @SuppressWarnings("unchecked") V v = (V) replaced;
            cir.setReturnValue(v);
        }
    }

    /** 1 at noon, low at night: taken from how bright vanilla's own color is right now. */
    private static float dayFactor(SkyConfig sky, int vanilla) {
        if (sky.dark()) return 1f;
        return Math.max(0.12f, Math.min(1f, SkyConfig.luminance(vanilla) / 0.55f));
    }

    private static int scale(int rgb, float f) {
        int r = Math.round(((rgb >> 16) & 255) * f), g = Math.round(((rgb >> 8) & 255) * f), b = Math.round((rgb & 255) * f);
        return (r << 16) | (g << 8) | b;
    }
}
