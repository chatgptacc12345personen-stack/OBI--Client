package de.onyx.cosmetics.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import de.onyx.cosmetics.Crosshair;
import de.onyx.cosmetics.Visuals;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Swaps only the crosshair sprite; the attack-cooldown indicator below it stays vanilla. */
@Mixin(InGameHud.class)
public class InGameHudMixin {
    @Redirect(method = "renderCrosshair", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIII)V"))
    private void obi$crosshair(DrawContext g, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h) {
        Visuals v = Visuals.current;
        if (v == null || v.crosshair.equals("vanilla")) g.drawGuiTexture(pipeline, sprite, x, y, w, h);
        else if (!v.crosshair.equals("none")) Crosshair.draw(g, v);
    }
}
