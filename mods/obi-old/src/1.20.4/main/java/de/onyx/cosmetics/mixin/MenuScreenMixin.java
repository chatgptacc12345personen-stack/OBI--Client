package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.MenuStyle;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** OBI gradient instead of the dirt texture behind menus without a world. 1.20.4 has no panorama behind menus yet. */
@Mixin(Screen.class)
public abstract class MenuScreenMixin {
    @Inject(method = "renderBackgroundTexture", at = @At("HEAD"), cancellable = true)
    private void obi$menuBackground(DrawContext g, CallbackInfo ci) {
        if (!MenuStyle.on()) return;
        MenuStyle.background(g, g.getScaledWindowWidth(), g.getScaledWindowHeight());
        ci.cancel();
    }
}
