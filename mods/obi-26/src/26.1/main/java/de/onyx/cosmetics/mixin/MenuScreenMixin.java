package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.MenuStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** OBI gradient instead of the panorama behind the title screen and menus without a world. */
@Mixin(Screen.class)
public abstract class MenuScreenMixin {
    @Inject(method = "extractPanorama", at = @At("HEAD"), cancellable = true)
    private void obi$menuBackground(GuiGraphicsExtractor g, float delta, CallbackInfo ci) {
        if (!MenuStyle.on()) return;
        MenuStyle.background(g, g.guiWidth(), g.guiHeight());
        ci.cancel();
    }
}
