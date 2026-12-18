package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.SelfView;
import de.onyx.cosmetics.compat.state.BipedEntityRenderState;
import de.onyx.cosmetics.compat.state.PlayerEntityRenderState;
import de.onyx.cosmetics.fx.ArmorFade;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Leaves out hidden armour and notes how see-through the piece is that comes now. 1.21.1: the feature gets the entity. 1.15: renderArmor has no name (method_4169) and gets the limb values. */
@Mixin(ArmorFeatureRenderer.class)
public class ArmorFeatureMixin {
    @org.spongepowered.asm.mixin.Unique
    private BipedEntityRenderState obi$state;

    @Inject(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/entity/LivingEntity;FFFFFF)V", at = @At("HEAD"))
    private void obi$who(MatrixStack matrices, VertexConsumerProvider queue, int light, LivingEntity entity, float limbAngle, float limbDistance,
                         float tickDelta, float age, float headYaw, float headPitch, CallbackInfo ci) {
        obi$state = PlayerEntityRenderState.living(entity, tickDelta);
    }

    @Inject(method = "method_4169", at = @At("HEAD"), cancellable = true)
    private void obi$fade(MatrixStack matrices, VertexConsumerProvider queue, LivingEntity entity, float limbAngle, float limbDistance,
                          float tickDelta, float age, float headYaw, float headPitch, EquipmentSlot slot, int light, CallbackInfo ci) {
        float a = SelfView.armor(obi$state, slot);
        ArmorFade.alpha = a;
        if (a < 0.02f) {
            ArmorFade.alpha = 1f;
            ci.cancel();
        }
    }

    @Inject(method = "method_4169", at = @At("RETURN"))
    private void obi$done(MatrixStack matrices, VertexConsumerProvider queue, LivingEntity entity, float limbAngle, float limbDistance,
                          float tickDelta, float age, float headYaw, float headPitch, EquipmentSlot slot, int light, CallbackInfo ci) {
        ArmorFade.alpha = 1f;
    }
}
