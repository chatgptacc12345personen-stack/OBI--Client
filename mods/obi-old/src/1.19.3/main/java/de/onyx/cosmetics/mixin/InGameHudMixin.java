package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.Crosshair;
import de.onyx.cosmetics.Visuals;
import de.onyx.cosmetics.compat.DrawContext;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Swaps only the crosshair; the attack-cooldown indicator below it stays vanilla. 1.19.3: drawTexture is a method of the HUD itself. */
@Mixin(InGameHud.class)
public class InGameHudMixin {
    @Redirect(method = "renderCrosshair", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/gui/hud/InGameHud;drawTexture(Lnet/minecraft/client/util/math/MatrixStack;IIIIII)V"))
    private void obi$crosshair(InGameHud hud, MatrixStack m, int x, int y, int u, int v, int w, int h) {
        Visuals vis = Visuals.current;
        if (vis == null || vis.crosshair.equals("vanilla")) ((DrawableHelper) hud).drawTexture(m, x, y, u, v, w, h);
        else if (!vis.crosshair.equals("none")) Crosshair.draw(DrawContext.of(m), vis);
    }
}
