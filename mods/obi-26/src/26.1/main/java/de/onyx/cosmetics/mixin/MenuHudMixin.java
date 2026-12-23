package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.ObiMenu;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No hotbar and no crosshair behind the glass of the OBI menu; the player's own F1 setting stays as it is. */
@Mixin(Gui.class)
public class MenuHudMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void obi$hide(GuiGraphicsExtractor g, DeltaTracker t, CallbackInfo ci) {
        if (Minecraft.getInstance().screen instanceof ObiMenu) ci.cancel();
    }
}
