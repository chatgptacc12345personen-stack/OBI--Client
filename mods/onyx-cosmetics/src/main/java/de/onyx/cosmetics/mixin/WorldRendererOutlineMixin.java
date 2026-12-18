package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.Visuals;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Colored, thicker, optionally pulsing or rainbow outline of the block you look at. */
@Mixin(WorldRenderer.class)
public class WorldRendererOutlineMixin {
    private static final String DRAW = "Lnet/minecraft/client/render/WorldRenderer;drawBlockOutline(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;DDDLnet/minecraft/client/render/state/OutlineRenderState;IF)V";

    @ModifyArg(method = "renderTargetBlockOutline", at = @At(value = "INVOKE", target = DRAW, ordinal = 1), index = 6)
    private int obi$color(int color) {
        Visuals v = Visuals.current;
        return v != null && v.outline ? v.outlineArgb(Util.getMeasuringTimeMs()) : color;
    }

    @ModifyArg(method = "renderTargetBlockOutline", at = @At(value = "INVOKE", target = DRAW, ordinal = 1), index = 7)
    private float obi$width(float width) {
        Visuals v = Visuals.current;
        return v != null && v.outline ? Math.max(width, v.outlineWidth) : width;
    }
}
