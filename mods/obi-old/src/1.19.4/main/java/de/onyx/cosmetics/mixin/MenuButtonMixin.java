package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.MenuStyle;
import de.onyx.cosmetics.compat.DrawContext;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Flat OBI buttons (only the button body; label, icon and function stay vanilla). 1.19.4: a nine-sliced piece of widgets.png on a MatrixStack. */
@Mixin(PressableWidget.class)
public abstract class MenuButtonMixin {
    @Redirect(method = "renderButton", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/widget/PressableWidget;drawNineSlicedTexture(Lnet/minecraft/client/util/math/MatrixStack;IIIIIIIIII)V"))
    private void obi$flatButton(MatrixStack m, int x, int y, int width, int height, int a, int b, int c, int d, int u, int v) {
        if (!MenuStyle.on()) {
            DrawableHelper.drawNineSlicedTexture(m, x, y, width, height, a, b, c, d, u, v);
            return;
        }
        ClickableWidget w = (ClickableWidget) (Object) this;
        MenuStyle.button(DrawContext.of(m), w.getX(), w.getY(), w.getWidth(), w.getHeight(), w.isSelected(), w.active);
    }
}
