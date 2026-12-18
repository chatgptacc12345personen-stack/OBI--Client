package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.MenuStyle;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.PressableWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Flat OBI buttons (only the button body; label, icon and function stay vanilla). 1.20.1: the body is a nine-sliced piece of widgets.png. */
@Mixin(PressableWidget.class)
public abstract class MenuButtonMixin {
    @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "renderButton", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;drawNineSlicedTexture(Lnet/minecraft/util/Identifier;IIIIIIIIII)V"))
    private void obi$flatButton(DrawContext g, net.minecraft.util.Identifier id, int x, int y, int width, int height, int a, int b, int c, int d, int u, int v,
                                com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> vanilla) {
        if (!MenuStyle.on()) {
            vanilla.call(g, id, x, y, width, height, a, b, c, d, u, v);
            return;
        }
        ClickableWidget w = (ClickableWidget) (Object) this;
        MenuStyle.button(g, w.getX(), w.getY(), w.getWidth(), w.getHeight(), w.isSelected(), w.active);
    }
}
