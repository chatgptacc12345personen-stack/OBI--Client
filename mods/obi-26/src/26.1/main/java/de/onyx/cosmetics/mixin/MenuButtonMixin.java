package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.MenuStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Flat OBI buttons (only the button body; label, icon and function stay vanilla). */
@Mixin(AbstractButton.class)
public abstract class MenuButtonMixin {
    @Inject(method = "extractDefaultSprite", at = @At("HEAD"), cancellable = true)
    private void obi$flatButton(GuiGraphicsExtractor g, CallbackInfo ci) {
        if (!MenuStyle.on()) return;
        AbstractWidget w = (AbstractWidget) (Object) this;
        MenuStyle.button(g, w.getX(), w.getY(), w.getWidth(), w.getHeight(), w.isHoveredOrFocused(), w.active);
        ci.cancel();
    }
}
