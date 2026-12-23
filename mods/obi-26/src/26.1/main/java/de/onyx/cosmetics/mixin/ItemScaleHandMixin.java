package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import de.onyx.cosmetics.ItemScaleDraw;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Size of the item in the own hand in first person: only the item, not the arm and not a map. */
@Mixin(ItemInHandRenderer.class)
public class ItemScaleHandMixin {
    @WrapOperation(method = "renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
    private void obi$size(ItemStackRenderState item, PoseStack m, SubmitNodeCollector queue, int light, int overlay, int outline, Operation<Void> draw) {
        boolean scaled = ItemScaleDraw.hand(m);
        draw.call(item, m, queue, light, overlay, outline);
        if (scaled) m.popPose();
    }
}
