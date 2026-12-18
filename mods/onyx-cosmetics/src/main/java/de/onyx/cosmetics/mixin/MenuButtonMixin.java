package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.MenuStyle;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.PressableWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Flat OBI buttons (only the button body; label, icon and function stay vanilla). */
@Mixin(PressableWidget.class)
public abstract class MenuButtonMixin {
    @Inject(method = "drawButton", at = @At("HEAD"), cancellable = true)
    private void obi$flatButton(DrawContext g, CallbackInfo ci) {
        if (!MenuStyle.on()) return;
        ClickableWidget w = (ClickableWidget) (Object) this;
        MenuStyle.button(g, w.getX(), w.getY(), w.getWidth(), w.getHeight(), w.isSelected(), w.active);
        ci.cancel();
    }
}
