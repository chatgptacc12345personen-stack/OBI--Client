package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.MenuStyle;
import de.onyx.cosmetics.compat.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Flat OBI buttons (only the button body; label, icon and function stay vanilla). 1.19.3: ClickableWidget.renderButton
 * draws the body of every button as two halves of widgets.png; for buttons (PressableWidget) OBI draws the whole body
 * in place of the first half and leaves out the second one.
 */
@Mixin(ClickableWidget.class)
public abstract class MenuButtonMixin {
    private static final String HALF = "Lnet/minecraft/client/gui/widget/ClickableWidget;drawTexture(Lnet/minecraft/client/util/math/MatrixStack;IIIIII)V";

    @Redirect(method = "renderButton", at = @At(value = "INVOKE", ordinal = 0, target = HALF))
    private void obi$flatButton(ClickableWidget w, MatrixStack m, int x, int y, int u, int v, int width, int height) {
        if (!(w instanceof PressableWidget) || !MenuStyle.on()) {
            w.drawTexture(m, x, y, u, v, width, height);
            return;
        }
        MenuStyle.button(DrawContext.of(m), w.getX(), w.getY(), w.getWidth(), w.getHeight(), w.isHovered(), w.active);
    }

    @Redirect(method = "renderButton", at = @At(value = "INVOKE", ordinal = 1, target = HALF))
    private void obi$flatButtonRest(ClickableWidget w, MatrixStack m, int x, int y, int u, int v, int width, int height) {
        if (!(w instanceof PressableWidget) || !MenuStyle.on()) w.drawTexture(m, x, y, u, v, width, height);
    }
}
