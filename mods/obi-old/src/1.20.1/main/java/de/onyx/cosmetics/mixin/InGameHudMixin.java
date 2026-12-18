package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.Crosshair;
import de.onyx.cosmetics.Visuals;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Swaps only the crosshair; the attack-cooldown indicator below it stays vanilla. 1.20.1: no GUI sprites, the crosshair is the first piece of icons.png. */
@Mixin(InGameHud.class)
public class InGameHudMixin {
    @Redirect(method = "renderCrosshair", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/gui/DrawContext;drawTexture(Lnet/minecraft/util/Identifier;IIIIII)V"))
    private void obi$crosshair(DrawContext g, Identifier texture, int x, int y, int u, int v, int w, int h) {
        Visuals vis = Visuals.current;
        if (vis == null || vis.crosshair.equals("vanilla")) g.drawTexture(texture, x, y, u, v, w, h);
        else if (!vis.crosshair.equals("none")) Crosshair.draw(g, vis);
    }
}
