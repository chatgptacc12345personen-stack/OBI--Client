package de.onyx.cosmetics.mixin;

import net.minecraft.client.gui.screen.SplashScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Mojang's own progress bar, still drawn when the OBI look is off. 1.15.2: renderProgressBar (method_18103) without MatrixStack. */
@Mixin(SplashScreen.class)
public interface SplashOverlayInvoker {
    @Invoker("method_18103")
    void obi$renderProgressBar(int x0, int y0, int x1, int y1, float opacity);
}
