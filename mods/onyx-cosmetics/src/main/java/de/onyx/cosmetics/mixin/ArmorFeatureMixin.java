package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.SelfView;
import de.onyx.cosmetics.fx.ArmorFade;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Leaves out hidden armour and notes how see-through the piece is that comes now. */
@Mixin(ArmorFeatureRenderer.class)
public class ArmorFeatureMixin {
    @Inject(method = "renderArmor", at = @At("HEAD"), cancellable = true)
    private void obi$fade(MatrixStack matrices, OrderedRenderCommandQueue queue, ItemStack stack, EquipmentSlot slot, int light, BipedEntityRenderState state, CallbackInfo ci) {
        float a = SelfView.armor(state, slot);
        ArmorFade.alpha = a;
        if (a < 0.02f) {
            ArmorFade.alpha = 1f;
            ci.cancel();
        }
    }

    @Inject(method = "renderArmor", at = @At("RETURN"))
    private void obi$done(MatrixStack matrices, OrderedRenderCommandQueue queue, ItemStack stack, EquipmentSlot slot, int light, BipedEntityRenderState state, CallbackInfo ci) {
        ArmorFade.alpha = 1f;
    }
}