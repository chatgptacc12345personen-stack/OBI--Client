package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.WorldShot;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Right after the world is drawn and before any menu covers it: the picture of your world for the lobby. */
@Mixin(GameRenderer.class)
public abstract class WorldShotMixin {
    @Inject(method = "renderWorld", at = @At("TAIL"))
    private void obi$shot(RenderTickCounter t, CallbackInfo ci) {
        WorldShot.afterWorld();
    }
}
