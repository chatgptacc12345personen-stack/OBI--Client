package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.CapeCloth;
import de.onyx.cosmetics.compat.state.PlayerEntityRenderState;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.CapeFeatureRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Skips Minecraft's stiff cape board when your OBI cape is drawn as cloth (CapeCloth). 1.21.1: the feature gets the player. */
@Mixin(CapeFeatureRenderer.class)
public class CapeFeatureMixin {
    @Inject(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/client/network/AbstractClientPlayerEntity;FFFFFF)V", at = @At("HEAD"), cancellable = true)
    private void obi$cloth(MatrixStack matrices, VertexConsumerProvider queue, int light, AbstractClientPlayerEntity player, float limbAngle, float limbDistance,
                           float tickDelta, float age, float headYaw, float headPitch, CallbackInfo ci) {
        PlayerEntityRenderState state = PlayerEntityRenderState.of(player, tickDelta);
        if (CapeCloth.active(state) || de.onyx.cosmetics.Outfit.cape(state)) ci.cancel();
    }
}
