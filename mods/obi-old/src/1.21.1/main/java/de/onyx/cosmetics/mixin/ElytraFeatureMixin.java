package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.SelfView;
import de.onyx.cosmetics.compat.state.PlayerEntityRenderState;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.ElytraFeatureRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Leaves out your elytra when it is switched off; what the player wears stays known, so cape and wings do not change. 1.21.1: the feature gets the entity. */
@Mixin(ElytraFeatureRenderer.class)
public class ElytraFeatureMixin {
    @Inject(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/entity/LivingEntity;FFFFFF)V", at = @At("HEAD"), cancellable = true)
    private void obi$hide(MatrixStack matrices, VertexConsumerProvider queue, int light, LivingEntity entity, float limbAngle, float limbDistance,
                          float tickDelta, float age, float headYaw, float headPitch, CallbackInfo ci) {
        if (entity instanceof AbstractClientPlayerEntity p && SelfView.elytraHidden(PlayerEntityRenderState.of(p, tickDelta))) ci.cancel();
    }
}
