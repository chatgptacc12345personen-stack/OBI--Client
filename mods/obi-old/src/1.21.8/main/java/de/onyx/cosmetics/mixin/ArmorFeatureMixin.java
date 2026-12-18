package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.SelfView;
import de.onyx.cosmetics.fx.ArmorFade;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Leaves out hidden armour and notes how see-through the piece is that comes now. */
@Mixin(ArmorFeatureRenderer.class)
public class ArmorFeatureMixin {
    @org.spongepowered.asm.mixin.Unique
    private BipedEntityRenderState obi$state;

    @Inject(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/client/render/entity/state/BipedEntityRenderState;FF)V", at = @At("HEAD"))
    private void obi$who(MatrixStack matrices, VertexConsumerProvider queue, int light, BipedEntityRenderState state, float limbAngle, float limbDistance, CallbackInfo ci) {
        obi$state = state;
    }

    @Inject(method = "renderArmor", at = @At("HEAD"), cancellable = true)
    private void obi$fade(MatrixStack matrices, VertexConsumerProvider queue, ItemStack stack, EquipmentSlot slot, int light, net.minecraft.client.render.entity.model.BipedEntityModel<?> model, CallbackInfo ci) {
        float a = SelfView.armor(obi$state, slot);
        ArmorFade.alpha = a;
        if (a < 0.02f) {
            ArmorFade.alpha = 1f;
            ci.cancel();
        }
    }

    @Inject(method = "renderArmor", at = @At("RETURN"))
    private void obi$done(MatrixStack matrices, VertexConsumerProvider queue, ItemStack stack, EquipmentSlot slot, int light, net.minecraft.client.render.entity.model.BipedEntityModel<?> model, CallbackInfo ci) {
        ArmorFade.alpha = 1f;
    }
}