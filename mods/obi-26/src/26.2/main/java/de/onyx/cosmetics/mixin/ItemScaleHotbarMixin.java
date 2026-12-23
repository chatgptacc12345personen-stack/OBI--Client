package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.onyx.cosmetics.ItemScaleDraw;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Size of the items in the hotbar and the off hand slot, numbers after all items. */
@Mixin(Hud.class)
public class ItemScaleHotbarMixin {
    @Inject(method = "extractItemHotbar", at = @At("HEAD"))
    private void obi$begin(CallbackInfo ci) {
        ItemScaleDraw.slots();
    }

    @Inject(method = "extractItemHotbar", at = @At("RETURN"))
    private void obi$end(CallbackInfo ci) {
        ItemScaleDraw.later.end();
    }

    @WrapOperation(method = "extractSlot", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;item(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;III)V"))
    private void obi$size(GuiGraphicsExtractor g, LivingEntity who, ItemStack stack, int x, int y, int seed, Operation<Void> draw) {
        boolean scaled = ItemScaleDraw.slot(g, x, y);
        draw.call(g, who, stack, x, y, seed);
        if (scaled) g.pose().popMatrix();
    }

    @WrapOperation(method = "extractSlot", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;itemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;II)V"))
    private void obi$numbers(GuiGraphicsExtractor g, Font font, ItemStack stack, int x, int y, Operation<Void> draw) {
        if (ItemScaleDraw.later.active()) ItemScaleDraw.later.add(() -> draw.call(g, font, stack, x, y));
        else draw.call(g, font, stack, x, y);
    }
}
