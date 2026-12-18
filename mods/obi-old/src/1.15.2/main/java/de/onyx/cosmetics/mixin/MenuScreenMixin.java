package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.MenuStyle;
import de.onyx.cosmetics.compat.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** OBI gradient instead of the dirt texture behind menus without a world. 1.19.3: the dirt is drawn without matrices, so OBI starts a fresh stack. 1.15: the method is renderDirtBackground. */
@Mixin(Screen.class)
public abstract class MenuScreenMixin {
    @Inject(method = "renderDirtBackground", at = @At("HEAD"), cancellable = true)
    private void obi$menuBackground(int vOffset, CallbackInfo ci) {
        if (!MenuStyle.on()) return;
        DrawContext g = DrawContext.of(new MatrixStack());
        MenuStyle.background(g, g.getScaledWindowWidth(), g.getScaledWindowHeight());
        ci.cancel();
    }
}
