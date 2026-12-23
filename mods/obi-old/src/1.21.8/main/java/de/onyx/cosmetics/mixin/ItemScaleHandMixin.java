package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import de.onyx.cosmetics.ItemScaleDraw;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Size of the item in the own hand in first person: only the item, not the arm and not a map. */
@Mixin(HeldItemRenderer.class)
public class ItemScaleHandMixin {
    private static final String M = "renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemDisplayContext;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V";

    @Inject(method = M, at = @At("HEAD"))
    private void obi$size(CallbackInfo ci, @Local(argsOnly = true) MatrixStack m, @Share("scaled") LocalBooleanRef scaled) {
        scaled.set(ItemScaleDraw.hand(m));
    }

    @Inject(method = M, at = @At("RETURN"))
    private void obi$back(CallbackInfo ci, @Local(argsOnly = true) MatrixStack m, @Share("scaled") LocalBooleanRef scaled) {
        if (scaled.get()) m.pop();
    }
}
