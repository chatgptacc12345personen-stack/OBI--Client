package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import de.onyx.cosmetics.ItemScaleDraw;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.HeldItemFeatureRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Size of the item in the own hand seen from outside; other players and mobs stay as they are. */
@Mixin(HeldItemFeatureRenderer.class)
public class ItemScaleBodyMixin {
    @WrapOperation(method = "renderItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/item/ItemRenderer;renderItem(Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemDisplayContext;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;IILnet/minecraft/client/render/model/BakedModel;)V"))
    private void obi$size(ItemRenderer items, ItemStack stack, ItemDisplayContext mode, boolean left, MatrixStack m, VertexConsumerProvider queue, int light, int overlay, BakedModel model,
                          Operation<Void> draw, @Local(argsOnly = true) LivingEntityRenderState state) {
        boolean scaled = ItemScaleDraw.hand(state, m);
        draw.call(items, stack, mode, left, m, queue, light, overlay, model);
        if (scaled) m.pop();
    }
}
