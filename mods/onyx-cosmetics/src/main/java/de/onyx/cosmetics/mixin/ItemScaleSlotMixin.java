package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.onyx.cosmetics.ItemScaleDraw;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Size of the items in slots; the slot itself, its number and its durability bar stay. */
@Mixin(HandledScreen.class)
public class ItemScaleSlotMixin {
    @WrapOperation(method = "drawSlot", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;drawItem(Lnet/minecraft/item/ItemStack;III)V"))
    private void obi$size(DrawContext g, ItemStack stack, int x, int y, int seed, Operation<Void> draw) {
        boolean scaled = ItemScaleDraw.slot(g, x, y);
        draw.call(g, stack, x, y, seed);
        if (scaled) g.getMatrices().popMatrix();
    }

    @WrapOperation(method = "drawSlot", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;drawItemWithoutEntity(Lnet/minecraft/item/ItemStack;III)V"))
    private void obi$fakeSize(DrawContext g, ItemStack stack, int x, int y, int seed, Operation<Void> draw) {
        boolean scaled = ItemScaleDraw.slot(g, x, y);
        draw.call(g, stack, x, y, seed);
        if (scaled) g.getMatrices().popMatrix();
    }

    @WrapOperation(method = "drawSlot", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/DrawContext;drawStackOverlay(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/item/ItemStack;IILjava/lang/String;)V"))
    private void obi$numbers(DrawContext g, TextRenderer font, ItemStack stack, int x, int y, String count, Operation<Void> draw) {
        if (ItemScaleDraw.later.active()) ItemScaleDraw.later.add(() -> draw.call(g, font, stack, x, y, count));
        else draw.call(g, font, stack, x, y, count);
    }
}
