package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import de.onyx.cosmetics.ItemScaleDraw;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Size of the item in the own hand. 1.21.1 draws it here in first person and on every body: other players, mobs and what is worn on a head stay. */
@Mixin(HeldItemRenderer.class)
public class ItemScaleHandMixin {
    private static final String M = "renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/render/model/json/ModelTransformationMode;ZLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V";

    @Inject(method = M, at = @At("HEAD"))
    private void obi$size(CallbackInfo ci, @Local(argsOnly = true) LivingEntity who, @Local(argsOnly = true) ModelTransformationMode mode, @Local(argsOnly = true) MatrixStack m, @Share("scaled") LocalBooleanRef scaled) {
        boolean hand = mode.isFirstPerson() || mode == ModelTransformationMode.THIRD_PERSON_LEFT_HAND || mode == ModelTransformationMode.THIRD_PERSON_RIGHT_HAND;
        scaled.set(hand && who == MinecraftClient.getInstance().player && ItemScaleDraw.hand(m));
    }

    @Inject(method = M, at = @At("RETURN"))
    private void obi$back(CallbackInfo ci, @Local(argsOnly = true) MatrixStack m, @Share("scaled") LocalBooleanRef scaled) {
        if (scaled.get()) m.pop();
    }
}
