package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.LiquidGlass;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The glass of the OBI menus copies the world once in every frame it is seen in. */
@Mixin(GameRenderer.class)
public class GlassFrameMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void obi$glass(CallbackInfo ci) {
        if (LiquidGlass.active) LiquidGlass.frame();
    }
}
