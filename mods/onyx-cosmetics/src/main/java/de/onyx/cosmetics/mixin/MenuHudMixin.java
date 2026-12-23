package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.ObiMenu;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No hotbar and no crosshair behind the glass of the OBI menu; the player's own F1 setting stays as it is. */
@Mixin(InGameHud.class)
public class MenuHudMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void obi$hide(DrawContext g, RenderTickCounter t, CallbackInfo ci) {
        if (MinecraftClient.getInstance().currentScreen instanceof ObiMenu) ci.cancel();
    }
}
