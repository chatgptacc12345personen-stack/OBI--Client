package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.onyx.cosmetics.fx.ArmorFade;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Draws a see-through piece of armour with blending layers; everything else stays exactly as it is.
 * 1.19.3: like 1.20.6, but there are no armour trims yet. 1.15: armour uses the plain entity cutout layer.
 */
@Mixin(ArmorFeatureRenderer.class)
public class EquipmentRendererMixin {
    private static final String RENDER = "Lnet/minecraft/client/render/entity/model/BipedEntityModel;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;IIFFFF)V";

    @WrapOperation(method = "renderArmorParts", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/RenderLayer;getEntityCutoutNoCull(Lnet/minecraft/util/Identifier;)Lnet/minecraft/client/render/RenderLayer;"))
    private RenderLayer obi$layer(Identifier texture, Operation<RenderLayer> vanilla) {
        return ArmorFade.alpha < 1f ? RenderLayer.getEntityTranslucent(texture) : vanilla.call(texture);
    }

    @WrapOperation(method = "renderArmorParts", at = @At(value = "INVOKE", target = RENDER))
    private void obi$piece(BipedEntityModel<?> model, MatrixStack matrices, VertexConsumer vc, int light, int overlay, float r, float g, float b, float a, Operation<Void> vanilla) {
        vanilla.call(model, matrices, vc, light, overlay, r, g, b, ArmorFade.alpha < 1f ? a * ArmorFade.alpha : a);
    }
}
