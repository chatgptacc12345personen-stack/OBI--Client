package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import de.onyx.cosmetics.ItemScaleDraw;
import net.minecraft.client.render.entity.ItemEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Size of items on the ground; hitbox and pick-up range are not touched. */
@Mixin(ItemEntityRenderer.class)
public class ItemScaleGroundMixin {
    @Inject(method = "render(Lnet/minecraft/entity/ItemEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;push()V", ordinal = 0, shift = At.Shift.AFTER))
    private void obi$size(CallbackInfo ci, @Local(argsOnly = true) MatrixStack m) {
        ItemScaleDraw.ground(null, m);
    }
}
