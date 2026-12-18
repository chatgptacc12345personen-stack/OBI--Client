package de.onyx.cosmetics.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LoadingOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Mojang's own progress bar, still drawn when the OBI look is off. */
@Mixin(LoadingOverlay.class)
public interface SplashOverlayInvoker {
    @Invoker("extractProgressBar")
    void obi$renderProgressBar(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, float opacity);
}
