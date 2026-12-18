package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.LegacyItems;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.HeldItemFeatureRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.Arm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 1.21.3 and older: tells LegacyItems whose item (third person) is drawn, for "using item" and bow pulling. */
@Mixin(HeldItemFeatureRenderer.class)
public abstract class LegacyHeldItemFeatureMixin {
    @Inject(method = "renderItem", at = @At("HEAD"))
    private void obi$holder(LivingEntityRenderState state, BakedModel model, ItemStack stack, ModelTransformationMode mode, Arm arm,
                            MatrixStack matrices, VertexConsumerProvider vcp, int light, CallbackInfo ci) {
        LegacyItems.HOLDER_STATE.set(state);
        LegacyItems.HOLDER_ARM.set(arm);
    }

    @Inject(method = "renderItem", at = @At("RETURN"))
    private void obi$holderDone(LivingEntityRenderState state, BakedModel model, ItemStack stack, ModelTransformationMode mode, Arm arm,
                                MatrixStack matrices, VertexConsumerProvider vcp, int light, CallbackInfo ci) {
        LegacyItems.HOLDER_STATE.remove();
        LegacyItems.HOLDER_ARM.remove();
    }
}
