package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.onyx.cosmetics.Visuals;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Util;
import net.minecraft.util.shape.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Colored, thicker, optionally pulsing or rainbow outline of the block you look at.
 * 1.21.1: the colour is four floats of drawCuboidShapeOutline inside drawBlockOutline, the lines layer is the
 * first getLines() of WorldRenderer.render.
 */
@Mixin(WorldRenderer.class)
public class WorldRendererOutlineMixin {
    @WrapOperation(method = "drawBlockOutline", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/WorldRenderer;drawCuboidShapeOutline(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;Lnet/minecraft/util/shape/VoxelShape;DDDFFFF)V"))
    private void obi$color(MatrixStack matrices, VertexConsumer lines, VoxelShape shape, double x, double y, double z,
                           float r, float g, float b, float a, Operation<Void> draw) {
        Visuals v = Visuals.current;
        if (v != null && v.outline) {
            int c = v.outlineArgb(Util.getMeasuringTimeMs());
            r = ((c >> 16) & 255) / 255f;
            g = ((c >> 8) & 255) / 255f;
            b = (c & 255) / 255f;
            a = ((c >>> 24) & 255) / 255f;
        }
        draw.call(matrices, lines, shape, x, y, z, r, g, b, a);
    }

    @ModifyExpressionValue(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/RenderLayer;getLines()Lnet/minecraft/client/render/RenderLayer;", ordinal = 0))
    private RenderLayer obi$width(RenderLayer lines) {
        Visuals v = Visuals.current;
        float usual = Math.max(2.5f, MinecraftClient.getInstance().getWindow().getFramebufferWidth() / 1920f * 2.5f);
        return v != null && v.outline && v.outlineWidth > usual ? de.onyx.cosmetics.Lines.wide(v.outlineWidth) : lines;
    }
}
