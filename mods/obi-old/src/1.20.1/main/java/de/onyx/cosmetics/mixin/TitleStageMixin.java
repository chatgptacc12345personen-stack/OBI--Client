package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.ObiStage;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * With the live scene behind it the title screen does not pause the world.
 * 1.20.1: the title screen has no renderBackground of its own; the panorama is part of render, which the OBI menu replaces.
 */
@Mixin(TitleScreen.class)
public class TitleStageMixin {
    @Inject(method = "shouldPause", at = @At("HEAD"), cancellable = true)
    private void obi$noPause(CallbackInfoReturnable<Boolean> cir) {
        if (ObiStage.owning()) cir.setReturnValue(false);
    }
}
