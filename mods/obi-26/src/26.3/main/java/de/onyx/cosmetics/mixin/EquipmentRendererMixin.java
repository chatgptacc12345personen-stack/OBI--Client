package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import de.onyx.cosmetics.fx.ArmorFade;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Draws a see-through piece of armour with blending layers; everything else stays exactly as it is. */
@Mixin(EquipmentLayerRenderer.class)
public class EquipmentRendererMixin {
    private static final String RENDER = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)V";

    @WrapOperation(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/rendertype/RenderTypes;armorCutoutNoCull(Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/renderer/rendertype/RenderType;"))
    private RenderType obi$layer(Identifier texture, Operation<RenderType> vanilla) {
        return ArmorFade.alpha < 1f ? RenderTypes.entityTranslucent(texture) : vanilla.call(texture);
    }

    /** The enchantment glint cannot be see-through: it goes as soon as the piece does. */
    @WrapOperation(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/rendertype/RenderTypes;armorCutoutNoCullGlint(Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/renderer/rendertype/RenderType;"))
    private RenderType obi$glintLayer(Identifier texture, Operation<RenderType> vanilla) {
        return ArmorFade.alpha < 1f ? RenderTypes.entityTranslucent(texture) : vanilla.call(texture);
    }

    @WrapOperation(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/rendertype/RenderTypes;armorTrim(Lnet/minecraft/resources/Identifier;Z)Lnet/minecraft/client/renderer/rendertype/RenderType;"))
    private RenderType obi$trims(Identifier texture, boolean decal, Operation<RenderType> vanilla) {
        return ArmorFade.alpha < 1f ? RenderTypes.entityTranslucent(texture) : vanilla.call(texture, decal);
    }

    @WrapOperation(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/OrderedSubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/texture/UvMapping;I)V"))
    private void obi$submit(OrderedSubmitNodeCollector queue, Model<?> model, Object state, PoseStack matrices, RenderType layer, int light, int overlay, int color, UvMapping uv, int outline, Operation<Void> vanilla) {
        if (ArmorFade.alpha < 1f && layer == RenderTypes.trimmedArmorGlint()) return;
        vanilla.call(queue, model, state, matrices, layer, light, overlay, ArmorFade.alpha < 1f ? ArmorFade.tint(color) : color, uv, outline);
    }
}
