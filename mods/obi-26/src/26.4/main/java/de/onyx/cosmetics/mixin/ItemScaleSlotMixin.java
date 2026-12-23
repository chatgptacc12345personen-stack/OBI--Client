package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.onyx.cosmetics.ItemScaleDraw;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Size of the items in slots; the slot itself, its number and its durability bar stay. */
@Mixin(SlotWidget.class)
public class ItemScaleSlotMixin {
    @Shadow @Final protected static Identifier SLOT_HIGHLIGHT_FRONT_SPRITE;

    @WrapOperation(method = "extractWidgetRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;item(Lnet/minecraft/world/item/ItemStack;III)V"))
    private void obi$size(GuiGraphicsExtractor g, ItemStack stack, int x, int y, int seed, Operation<Void> draw) {
        boolean scaled = ItemScaleDraw.slot(g, x, y);
        draw.call(g, stack, x, y, seed);
        if (scaled) g.pose().popMatrix();
    }

    @WrapOperation(method = "extractWidgetRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fakeItem(Lnet/minecraft/world/item/ItemStack;III)V"))
    private void obi$fakeSize(GuiGraphicsExtractor g, ItemStack stack, int x, int y, int seed, Operation<Void> draw) {
        boolean scaled = ItemScaleDraw.slot(g, x, y);
        draw.call(g, stack, x, y, seed);
        if (scaled) g.pose().popMatrix();
    }

    @WrapOperation(method = "extractWidgetRenderState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;itemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V"))
    private void obi$numbers(GuiGraphicsExtractor g, Font font, ItemStack stack, int x, int y, String count, Operation<Void> draw) {
        if (ItemScaleDraw.later.active()) ItemScaleDraw.later.add(() -> draw.call(g, font, stack, x, y, count));
        else draw.call(g, font, stack, x, y, count);
    }

    /** Each slot draws its own marking here, so it has to wait too or the next item covers it. */
    @WrapOperation(method = "extractSlotHighlight", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
    private void obi$marking(GuiGraphicsExtractor g, GuiPipeline pipeline, Identifier sprite, int x, int y, int w, int h, Operation<Void> draw) {
        if (sprite == SLOT_HIGHLIGHT_FRONT_SPRITE && ItemScaleDraw.later.active()) ItemScaleDraw.later.addTop(() -> draw.call(g, pipeline, sprite, x, y, w, h));
        else draw.call(g, pipeline, sprite, x, y, w, h);
    }
}
