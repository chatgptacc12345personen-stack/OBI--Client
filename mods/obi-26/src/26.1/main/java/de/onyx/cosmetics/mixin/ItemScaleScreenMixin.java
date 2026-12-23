package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.onyx.cosmetics.ItemScaleDraw;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** All slots of a window as one group (numbers after all items), and the size of the item at the mouse. */
@Mixin(AbstractContainerScreen.class)
public class ItemScaleScreenMixin {
    @Inject(method = "extractSlots", at = @At("HEAD"))
    private void obi$begin(CallbackInfo ci) {
        ItemScaleDraw.slots();
    }

    @Inject(method = "extractSlots", at = @At("RETURN"))
    private void obi$end(CallbackInfo ci) {
        ItemScaleDraw.later.end();
    }

    @WrapOperation(method = "extractFloatingItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;item(Lnet/minecraft/world/item/ItemStack;II)V"))
    private void obi$size(GuiGraphicsExtractor g, ItemStack stack, int x, int y, Operation<Void> draw) {
        boolean scaled = ItemScaleDraw.slot(g, x, y);
        draw.call(g, stack, x, y);
        if (scaled) g.pose().popMatrix();
    }
}
