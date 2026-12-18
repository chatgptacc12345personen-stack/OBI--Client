package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.MenuStyle;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.PressableWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Flat OBI buttons (only the button body; label, icon and function stay vanilla). 1.21.1: drawGuiTexture without layer and colour. */
@Mixin(PressableWidget.class)
public abstract class MenuButtonMixin {
    @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "renderWidget", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lnet/minecraft/util/Identifier;IIII)V"))
    private void obi$flatButton(DrawContext g, net.minecraft.util.Identifier id, int x, int y, int width, int height,
                                com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> vanilla) {
        if (!MenuStyle.on()) {
            vanilla.call(g, id, x, y, width, height);
            return;
        }
        ClickableWidget w = (ClickableWidget) (Object) this;
        MenuStyle.button(g, w.getX(), w.getY(), w.getWidth(), w.getHeight(), w.isSelected(), w.active);
    }
}
