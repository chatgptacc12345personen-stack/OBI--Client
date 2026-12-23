package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.onyx.cosmetics.ItemScaleDraw;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Size of the item in the own hand in first person: only the item, not the arm and not a map. */
@Mixin(HeldItemRenderer.class)
public class ItemScaleHandMixin {
    @WrapOperation(method = "renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemDisplayContext;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/item/ItemRenderState;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;III)V"))
    private void obi$size(ItemRenderState item, MatrixStack m, OrderedRenderCommandQueue queue, int light, int overlay, int outline, Operation<Void> draw) {
        boolean scaled = ItemScaleDraw.hand(m);
        draw.call(item, m, queue, light, overlay, outline);
        if (scaled) m.pop();
    }
}
