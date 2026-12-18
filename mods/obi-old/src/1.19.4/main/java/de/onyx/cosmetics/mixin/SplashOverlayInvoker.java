package de.onyx.cosmetics.mixin;

import net.minecraft.client.gui.screen.SplashOverlay;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Mojang's own progress bar, still drawn when the OBI look is off. 1.19.4: drawn on a MatrixStack. */
@Mixin(SplashOverlay.class)
public interface SplashOverlayInvoker {
    @Invoker("renderProgressBar")
    void obi$renderProgressBar(MatrixStack m, int x0, int y0, int x1, int y1, float opacity);
}
