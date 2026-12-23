package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.onyx.cosmetics.ItemScaleDraw;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** All slots of a window as one group (numbers after all items), and the size of the item at the mouse. 1.21.1 draws the slots in render itself. */
@Mixin(HandledScreen.class)
public class ItemScaleScreenMixin {
    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;push()V", ordinal = 0))
    private void obi$begin(CallbackInfo ci) {
        ItemScaleDraw.slots();
    }

    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/ingame/HandledScreen;drawForeground(Lnet/minecraft/client/gui/DrawContext;II)V"))
    private void obi$end(CallbackInfo ci) {
        ItemScaleDraw.later.end();
    }

    @WrapOperation(method = "drawItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;drawItem(Lnet/minecraft/item/ItemStack;II)V"))
    private void obi$size(DrawContext g, ItemStack stack, int x, int y, Operation<Void> draw) {
        boolean scaled = ItemScaleDraw.slot(g, x, y);
        draw.call(g, stack, x, y);
        if (scaled) g.getMatrices().popMatrix();
    }
}
