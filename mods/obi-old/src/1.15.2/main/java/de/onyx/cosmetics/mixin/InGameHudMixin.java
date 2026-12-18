package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.Crosshair;
import de.onyx.cosmetics.Visuals;
import de.onyx.cosmetics.compat.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Swaps only the crosshair; the attack-cooldown indicator below it stays vanilla. 1.15.2: renderCrosshair (method_1736) blits from icons.png. */
@Mixin(InGameHud.class)
public class InGameHudMixin {
    @Redirect(method = "method_1736", at = @At(value = "INVOKE", ordinal = 0, target = "Lnet/minecraft/client/gui/hud/InGameHud;blit(IIIIII)V"))
    private void obi$crosshair(InGameHud hud, int x, int y, int u, int v, int w, int h) {
        Visuals vis = Visuals.current;
        if (vis == null || vis.crosshair.equals("vanilla")) hud.blit(x, y, u, v, w, h);
        else if (!vis.crosshair.equals("none")) Crosshair.draw(DrawContext.of(new MatrixStack()), vis);
    }
}
