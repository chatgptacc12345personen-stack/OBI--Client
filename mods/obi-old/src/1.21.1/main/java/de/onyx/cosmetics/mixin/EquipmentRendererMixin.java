package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.onyx.cosmetics.fx.ArmorFade;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.TexturedRenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws a see-through piece of armour with blending layers; everything else stays exactly as it is.
 * 1.21.1: armour is drawn by ArmorFeatureRenderer itself (no EquipmentRenderer, no armour translucent layer yet).
 */
@Mixin(ArmorFeatureRenderer.class)
public class EquipmentRendererMixin {
    @WrapOperation(method = "renderArmorParts", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/RenderLayer;getArmorCutoutNoCull(Lnet/minecraft/util/Identifier;)Lnet/minecraft/client/render/RenderLayer;"))
    private RenderLayer obi$layer(Identifier texture, Operation<RenderLayer> vanilla) {
        return ArmorFade.alpha < 1f ? RenderLayer.getEntityTranslucent(texture) : vanilla.call(texture);
    }

    @WrapOperation(method = "renderArmorParts", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/model/BipedEntityModel;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;III)V"))
    private void obi$piece(BipedEntityModel<?> model, MatrixStack matrices, VertexConsumer vc, int light, int overlay, int color, Operation<Void> vanilla) {
        vanilla.call(model, matrices, vc, light, overlay, ArmorFade.alpha < 1f ? ArmorFade.tint(color) : color);
    }

    @WrapOperation(method = "renderTrim", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/TexturedRenderLayers;getArmorTrims(Z)Lnet/minecraft/client/render/RenderLayer;"))
    private RenderLayer obi$trims(boolean decal, Operation<RenderLayer> vanilla) {
        return ArmorFade.alpha < 1f ? RenderLayer.getEntityTranslucent(TexturedRenderLayers.ARMOR_TRIMS_ATLAS_TEXTURE) : vanilla.call(decal);
    }

    @WrapOperation(method = "renderTrim", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/model/BipedEntityModel;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;II)V"))
    private void obi$trim(BipedEntityModel<?> model, MatrixStack matrices, VertexConsumer vc, int light, int overlay, Operation<Void> vanilla) {
        if (ArmorFade.alpha < 1f) model.render(matrices, vc, light, overlay, ArmorFade.tint(-1));
        else vanilla.call(model, matrices, vc, light, overlay);
    }

    /** The enchantment glint cannot be see-through: it goes as soon as the piece does. */
    @Inject(method = "renderGlint", at = @At("HEAD"), cancellable = true)
    private void obi$glint(MatrixStack matrices, VertexConsumerProvider vcp, int light, BipedEntityModel<?> model, CallbackInfo ci) {
        if (ArmorFade.alpha < 1f) ci.cancel();
    }
}
