package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.onyx.cosmetics.fx.ArmorFade;
import net.minecraft.client.model.Model;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.TexturedRenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.equipment.EquipmentRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Draws a see-through piece of armour with blending layers; everything else stays exactly as it is. */
@Mixin(EquipmentRenderer.class)
public class EquipmentRendererMixin {
    private static final String RENDER = "render(Lnet/minecraft/client/render/entity/equipment/EquipmentModel$LayerType;Lnet/minecraft/registry/RegistryKey;Lnet/minecraft/client/model/Model;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/util/Identifier;)V";

    @WrapOperation(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/RenderLayer;getArmorCutoutNoCull(Lnet/minecraft/util/Identifier;)Lnet/minecraft/client/render/RenderLayer;"))
    private RenderLayer obi$layer(Identifier texture, Operation<RenderLayer> vanilla) {
        return ArmorFade.alpha < 1f ? RenderLayer.createArmorTranslucent(texture) : vanilla.call(texture);
    }

    /** The enchantment glint cannot be see-through: it goes as soon as the piece does. */
    @WrapOperation(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/item/ItemRenderer;getArmorGlintConsumer(Lnet/minecraft/client/render/VertexConsumerProvider;Lnet/minecraft/client/render/RenderLayer;Z)Lnet/minecraft/client/render/VertexConsumer;"))
    private VertexConsumer obi$glint(VertexConsumerProvider to, RenderLayer layer, boolean glint, Operation<VertexConsumer> vanilla) {
        return vanilla.call(to, layer, glint && ArmorFade.alpha >= 1f);
    }

    @WrapOperation(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/TexturedRenderLayers;getArmorTrims(Z)Lnet/minecraft/client/render/RenderLayer;"))
    private RenderLayer obi$trims(boolean decal, Operation<RenderLayer> vanilla) {
        return ArmorFade.alpha < 1f ? RenderLayer.createArmorTranslucent(TexturedRenderLayers.ARMOR_TRIMS_ATLAS_TEXTURE) : vanilla.call(decal);
    }

    @WrapOperation(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/Model;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;III)V"))
    private void obi$piece(Model model, MatrixStack matrices, VertexConsumer vc, int light, int overlay, int color, Operation<Void> vanilla) {
        vanilla.call(model, matrices, vc, light, overlay, ArmorFade.alpha < 1f ? ArmorFade.tint(color) : color);
    }

    @WrapOperation(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/Model;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;II)V"))
    private void obi$trim(Model model, MatrixStack matrices, VertexConsumer vc, int light, int overlay, Operation<Void> vanilla) {
        if (ArmorFade.alpha < 1f) model.render(matrices, vc, light, overlay, ArmorFade.tint(-1));
        else vanilla.call(model, matrices, vc, light, overlay);
    }
}
