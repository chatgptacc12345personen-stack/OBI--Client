package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import de.onyx.cosmetics.ItemScaleDraw;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.HeldItemFeatureRenderer;
import net.minecraft.client.render.entity.state.ArmedEntityRenderState;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Size of the item in the own hand seen from outside; other players and mobs stay as they are. */
@Mixin(HeldItemFeatureRenderer.class)
public class ItemScaleBodyMixin {
    @WrapOperation(method = "renderItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/item/ItemRenderState;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;III)V"))
    private void obi$size(ItemRenderState item, MatrixStack m, OrderedRenderCommandQueue queue, int light, int overlay, int outline, Operation<Void> draw,
                          @Local(argsOnly = true) ArmedEntityRenderState state) {
        boolean scaled = ItemScaleDraw.hand(state, m);
        draw.call(item, m, queue, light, overlay, outline);
        if (scaled) m.pop();
    }
}
