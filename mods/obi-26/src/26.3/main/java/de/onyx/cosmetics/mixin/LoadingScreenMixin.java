package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.MenuStyle;
import de.onyx.cosmetics.ObiSplash;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * OBI loading screen when the game starts: drawn over Mojang's splash (which keeps doing the actual work and
 * closes itself as usual). Fades out together with it. Later resource reloads get the plain OBI wait screen.
 */
@Mixin(LoadingOverlay.class)
public abstract class LoadingScreenMixin {
    @Shadow @Final private boolean fadeIn;
    @Shadow private float currentProgress;
    @Shadow private long fadeOutStart;
    @Unique private long obi$last = -1L;
    @Unique private long obi$clock;

    // Mojang's logo, bar and red/black backdrop are never drawn with the OBI look: while the OBI screen
    // fades out they would shine through for a moment.
    @Redirect(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIIIIII)V"))
    private void obi$noMojangLogo(GuiGraphicsExtractor g, RenderPipeline p, Identifier id, int x, int y, float u, float v, int w, int h, int rw, int rh, int tw, int th, int color) {
        if (!MenuStyle.on()) g.blit(p, id, x, y, u, v, w, h, rw, rh, tw, th, color);
    }

    @Redirect(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/LoadingOverlay;extractProgressBar(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIIIF)V"))
    private void obi$noMojangBar(LoadingOverlay self, GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, float opacity) {
        if (!MenuStyle.on()) ((SplashOverlayInvoker) self).obi$renderProgressBar(g, x0, y0, x1, y1, opacity);
    }

    @Redirect(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"))
    private void obi$backdrop(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int color) {
        // the OBI night colour instead of Mojang red; at the first start ObiSplash does the fade itself
        if (MenuStyle.on() && !fadeIn && (color >>> 24) < 255) return;
        g.fill(x0, y0, x1, y1, MenuStyle.on() ? (color & 0xFF000000) | 0x0B0912 : color);
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void obi$loading(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!MenuStyle.on()) return;
        long now = Util.getMillis();
        if (fadeIn) {
            // resources reloaded later (a new design picked in the menu, packs changed): OBI wait screen
            // instead of the Mojang logo, until the overlay closes itself
            if (obi$last < 0) obi$clock = 2000L;
            if (obi$last >= 0) obi$clock += Math.min(40L, Math.max(0L, now - obi$last));
            obi$last = now;
            de.onyx.cosmetics.ObiSplash.message(g, g.guiWidth(), g.guiHeight(),
                de.onyx.cosmetics.Ui.tr("Designs werden geladen", "Loading designs"), null, fadeOutStart > -1L ? 1f : currentProgress, obi$clock);
            return;
        }
        // the game hitches while it loads; the animation clock moves at most 40 ms per frame, so it slows
        // down for a moment instead of jumping
        if (obi$last >= 0) obi$clock += Math.min(40L, Math.max(0L, now - obi$last));
        obi$last = now;
        long exit = fadeOutStart > -1L ? now - fadeOutStart : -1L;
        ObiSplash.start(g, g.guiWidth(), g.guiHeight(), currentProgress, obi$clock, exit);
    }
}
