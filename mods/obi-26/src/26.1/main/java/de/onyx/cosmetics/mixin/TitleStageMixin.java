package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.ObiStage;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** With the live scene behind it the title screen does not pause the world and draws no panorama or blur. */
@Mixin(TitleScreen.class)
public class TitleStageMixin {
    @Inject(method = "isPauseScreen", at = @At("HEAD"), cancellable = true)
    private void obi$noPause(CallbackInfoReturnable<Boolean> cir) {
        if (ObiStage.owning()) cir.setReturnValue(false);
    }

    @Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
    private void obi$noBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (ObiStage.owning()) ci.cancel();
    }
}
