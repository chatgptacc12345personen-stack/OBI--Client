package de.onyx.cosmetics.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.SplashOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Mojang's own progress bar, still drawn when the OBI look is off. */
@Mixin(SplashOverlay.class)
public interface SplashOverlayInvoker {
    @Invoker("renderProgressBar")
    void obi$renderProgressBar(DrawContext g, int x0, int y0, int x1, int y1, float opacity);
}
