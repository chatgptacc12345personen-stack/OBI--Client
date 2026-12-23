package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.SelfView;
import de.onyx.cosmetics.compat.state.PlayerEntityRenderState;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.HeadFeatureRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Leaves out a head, pumpkin or block worn as a helmet together with the helmet. 1.21.1: the feature gets the entity. */
@Mixin(HeadFeatureRenderer.class)
public class HeadFeatureMixin {
    @Inject(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/entity/LivingEntity;FFFFFF)V", at = @At("HEAD"), cancellable = true)
    private void obi$hide(MatrixStack matrices, VertexConsumerProvider queue, int light, LivingEntity entity, float limbAngle, float limbDistance,
                          float tickDelta, float age, float headYaw, float headPitch, CallbackInfo ci) {
        if (entity instanceof AbstractClientPlayerEntity p && SelfView.headItemHidden(PlayerEntityRenderState.of(p, tickDelta))) ci.cancel();
    }
}
