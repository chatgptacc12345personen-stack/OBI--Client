package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.onyx.cosmetics.fx.ArmorFade;
import net.minecraft.client.model.Model;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.TexturedRenderLayers;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.client.render.command.RenderCommandQueue;
import net.minecraft.client.render.entity.equipment.EquipmentRenderer;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Draws a see-through piece of armour with blending layers; everything else stays exactly as it is. */
@Mixin(EquipmentRenderer.class)
public class EquipmentRendererMixin {
    private static final String RENDER = "render(Lnet/minecraft/client/render/entity/equipment/EquipmentModel$LayerType;Lnet/minecraft/registry/RegistryKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/util/Identifier;II)V";

    @WrapOperation(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/RenderLayer;getArmorCutoutNoCull(Lnet/minecraft/util/Identifier;)Lnet/minecraft/client/render/RenderLayer;"))
    private RenderLayer obi$layer(Identifier texture, Operation<RenderLayer> vanilla) {
        return ArmorFade.alpha < 1f ? RenderLayer.createArmorTranslucent(texture) : vanilla.call(texture);
    }

    @WrapOperation(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/TexturedRenderLayers;getArmorTrims(Z)Lnet/minecraft/client/render/RenderLayer;"))
    private RenderLayer obi$trims(boolean decal, Operation<RenderLayer> vanilla) {
        return ArmorFade.alpha < 1f ? RenderLayer.createArmorTranslucent(TexturedRenderLayers.ARMOR_TRIMS_ATLAS_TEXTURE) : vanilla.call(decal);
    }

    @WrapOperation(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/command/RenderCommandQueue;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/RenderLayer;IIILnet/minecraft/client/texture/Sprite;ILnet/minecraft/client/render/command/ModelCommandRenderer$CrumblingOverlayCommand;)V"))
    private void obi$submit(RenderCommandQueue queue, Model<?> model, Object state, MatrixStack matrices, RenderLayer layer, int light, int overlay, int color, Sprite sprite, int outline, ModelCommandRenderer.CrumblingOverlayCommand crumbling, Operation<Void> vanilla) {
        // the enchantment glint cannot be see-through: it goes as soon as the piece does
        if (ArmorFade.alpha < 1f && layer == RenderLayer.getArmorEntityGlint()) return;
        vanilla.call(queue, model, state, matrices, layer, light, overlay, ArmorFade.alpha < 1f ? ArmorFade.tint(color) : color, sprite, outline, crumbling);
    }
}