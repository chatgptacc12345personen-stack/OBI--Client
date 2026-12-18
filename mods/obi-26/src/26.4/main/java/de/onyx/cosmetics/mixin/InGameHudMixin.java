package de.onyx.cosmetics.mixin;

import net.minecraft.client.gui.GuiPipeline;
import de.onyx.cosmetics.Crosshair;
import de.onyx.cosmetics.Visuals;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Swaps only the crosshair sprite; the attack-cooldown indicator below it stays vanilla. */
@Mixin(Hud.class)
public class InGameHudMixin {
    @Redirect(method = "extractCrosshair", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
    private void obi$crosshair(GuiGraphicsExtractor g, GuiPipeline pipeline, Identifier sprite, int x, int y, int w, int h) {
        Visuals v = Visuals.current;
        if (v == null || v.crosshair.equals("vanilla")) g.blitSprite(pipeline, sprite, x, y, w, h);
        else if (!v.crosshair.equals("none")) Crosshair.draw(g, v);
    }
}
