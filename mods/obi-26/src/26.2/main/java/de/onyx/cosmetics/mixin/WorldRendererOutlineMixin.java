package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.Visuals;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Colored, thicker, optionally pulsing or rainbow outline of the block you look at. */
@Mixin(LevelRenderer.class)
public class WorldRendererOutlineMixin {

    @ModifyArg(method = "submitBlockOutline", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;submitHitOutline(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/rendertype/RenderType;Lnet/minecraft/client/renderer/state/level/BlockOutlineRenderState;IFZ)V", ordinal = 1), index = 4)
    private int obi$color(int color) {
        Visuals v = Visuals.current;
        return v != null && v.outline ? v.outlineArgb(Util.getMillis()) : color;
    }

    @ModifyArg(method = "submitBlockOutline", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;submitHitOutline(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/rendertype/RenderType;Lnet/minecraft/client/renderer/state/level/BlockOutlineRenderState;IFZ)V", ordinal = 1), index = 5)
    private float obi$width(float width) {
        Visuals v = Visuals.current;
        return v != null && v.outline ? Math.max(width, v.outlineWidth) : width;
    }
}
