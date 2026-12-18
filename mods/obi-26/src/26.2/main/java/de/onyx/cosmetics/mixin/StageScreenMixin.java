package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.ObiStage;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While the lobby's world loads, its loading screens stay away. */
@Mixin(Gui.class)
public class StageScreenMixin {
    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void obi$stageScreen(Screen screen, CallbackInfo ci) {
        if (ObiStage.blockScreen(screen)) ci.cancel();
    }
}
