package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import de.onyx.cosmetics.ItemScaleDraw;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Size of the item in the own hand seen from outside; other players and mobs stay as they are. */
@Mixin(ItemInHandLayer.class)
public class ItemScaleBodyMixin {
    @WrapOperation(method = "submitArmWithItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
    private void obi$size(ItemStackRenderState item, PoseStack m, SubmitNodeCollector queue, int light, int overlay, int outline, Operation<Void> draw,
                          @Local(argsOnly = true) ArmedEntityRenderState state) {
        boolean scaled = ItemScaleDraw.hand(state, m);
        draw.call(item, m, queue, light, overlay, outline);
        if (scaled) m.popPose();
    }
}
