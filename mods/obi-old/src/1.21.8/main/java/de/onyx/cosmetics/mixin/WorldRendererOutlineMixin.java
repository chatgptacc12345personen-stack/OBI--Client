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
    private static final String DRAW = "Lnet/minecraft/client/render/WorldRenderer;drawBlockOutline(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;Lnet/minecraft/entity/Entity;DDDLnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;I)V";

    @ModifyArg(method = "renderTargetBlockOutline", at = @At(value = "INVOKE", target = DRAW, ordinal = 1), index = 8)
    private int obi$color(int color) {
        Visuals v = Visuals.current;
        return v != null && v.outline ? v.outlineArgb(Util.getMeasuringTimeMs()) : color;
    }

    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "renderTargetBlockOutline", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/RenderLayer;getLines()Lnet/minecraft/client/render/RenderLayer;"))
    private net.minecraft.client.render.RenderLayer obi$width(net.minecraft.client.render.RenderLayer lines) {
        Visuals v = Visuals.current;
        float usual = Math.max(2.5f, net.minecraft.client.MinecraftClient.getInstance().getWindow().getFramebufferWidth() / 1920f * 2.5f);
        return v != null && v.outline && v.outlineWidth > usual ? de.onyx.cosmetics.Lines.wide(v.outlineWidth) : lines;
    }
}
