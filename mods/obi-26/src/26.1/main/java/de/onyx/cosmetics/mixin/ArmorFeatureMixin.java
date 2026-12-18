package de.onyx.cosmetics.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import de.onyx.cosmetics.SelfView;
import de.onyx.cosmetics.fx.ArmorFade;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Leaves out hidden armour and notes how see-through the piece is that comes now. */
@Mixin(HumanoidArmorLayer.class)
public class ArmorFeatureMixin {
    @Inject(method = "renderArmorPiece", at = @At("HEAD"), cancellable = true)
    private void obi$fade(PoseStack matrices, SubmitNodeCollector queue, ItemStack stack, EquipmentSlot slot, int light, HumanoidRenderState state, CallbackInfo ci) {
        float a = SelfView.armor(state, slot);
        ArmorFade.alpha = a;
        if (a < 0.02f) {
            ArmorFade.alpha = 1f;
            ci.cancel();
        }
    }

    @Inject(method = "renderArmorPiece", at = @At("RETURN"))
    private void obi$done(PoseStack matrices, SubmitNodeCollector queue, ItemStack stack, EquipmentSlot slot, int light, HumanoidRenderState state, CallbackInfo ci) {
        ArmorFade.alpha = 1f;
    }
}