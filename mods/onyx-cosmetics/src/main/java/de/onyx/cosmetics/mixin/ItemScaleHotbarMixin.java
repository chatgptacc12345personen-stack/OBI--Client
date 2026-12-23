package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.onyx.cosmetics.ItemScaleDraw;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Size of the items in the hotbar and the off hand slot, numbers after all items. */
@Mixin(InGameHud.class)
public class ItemScaleHotbarMixin {
    @Inject(method = "renderHotbar", at = @At("HEAD"))
    private void obi$begin(CallbackInfo ci) {
        ItemScaleDraw.slots();
    }

    @Inject(method = "renderHotbar", at = @At("RETURN"))
    private void obi$end(CallbackInfo ci) {
        ItemScaleDraw.later.end();
    }

    @WrapOperation(method = "renderHotbarItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;drawItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;III)V"))
    private void obi$size(DrawContext g, LivingEntity who, ItemStack stack, int x, int y, int seed, Operation<Void> draw) {
        boolean scaled = ItemScaleDraw.slot(g, x, y);
        draw.call(g, who, stack, x, y, seed);
        if (scaled) g.getMatrices().popMatrix();
    }

    @WrapOperation(method = "renderHotbarItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/DrawContext;drawStackOverlay(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/item/ItemStack;II)V"))
    private void obi$numbers(DrawContext g, TextRenderer font, ItemStack stack, int x, int y, Operation<Void> draw) {
        if (ItemScaleDraw.later.active()) ItemScaleDraw.later.add(() -> draw.call(g, font, stack, x, y));
        else draw.call(g, font, stack, x, y);
    }
}
