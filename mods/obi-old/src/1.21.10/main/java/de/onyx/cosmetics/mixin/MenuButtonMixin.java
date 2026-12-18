package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.MenuStyle;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.PressableWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Flat OBI buttons (only the button body; label, icon and function stay vanilla). */
@Mixin(PressableWidget.class)
public abstract class MenuButtonMixin {
    @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "renderWidget", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIIII)V"))
    private void obi$flatButton(DrawContext g, com.mojang.blaze3d.pipeline.RenderPipeline p, net.minecraft.util.Identifier id, int x, int y, int width, int height, int color,
                                com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> vanilla) {
        if (!MenuStyle.on()) {
            vanilla.call(g, p, id, x, y, width, height, color);
            return;
        }
        ClickableWidget w = (ClickableWidget) (Object) this;
        MenuStyle.button(g, w.getX(), w.getY(), w.getWidth(), w.getHeight(), w.isSelected(), w.active);
    }
}
