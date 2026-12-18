package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.MenuStyle;
import de.onyx.cosmetics.ObiSplash;
import de.onyx.cosmetics.compat.DrawContext;
import net.minecraft.client.gui.screen.SplashScreen;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * OBI loading screen when the game starts: drawn over Mojang's splash (which keeps doing the actual work and
 * closes itself as usual). 1.15.2: Mojang blits the logo and fills without a MatrixStack. Fades out together with it. Later resource reloads get the plain OBI wait screen.
 */
@Mixin(SplashScreen.class)
public abstract class LoadingScreenMixin {
    @Shadow @Final private boolean reloading;
    @Shadow private float progress;
    @Shadow private long reloadCompleteTime;
    @Unique private long obi$last = -1L;
    @Unique private long obi$clock;

    // Mojang's logo, bar and red/black backdrop are never drawn with the OBI look: while the OBI screen
    // fades out they would shine through for a moment.
    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/SplashScreen;blit(IIIIII)V"))
    private void obi$noMojangLogo(SplashScreen self, int x, int y, int u, int v, int w, int h) {
        if (!MenuStyle.on()) self.blit(x, y, u, v, w, h);
    }

    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/SplashScreen;method_18103(IIIIF)V"))
    private void obi$noMojangBar(SplashScreen self, int x0, int y0, int x1, int y1, float opacity) {
        if (!MenuStyle.on()) ((SplashOverlayInvoker) self).obi$renderProgressBar(x0, y0, x1, y1, opacity);
    }

    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/SplashScreen;fill(IIIII)V"))
    private void obi$backdrop(int x0, int y0, int x1, int y1, int color) {
        // the OBI night colour instead of Mojang's white; at the first start ObiSplash does the fade itself
        if (MenuStyle.on() && !reloading && (color >>> 24) < 255) return;
        DrawableHelper.fill(x0, y0, x1, y1, MenuStyle.on() ? (color & 0xFF000000) | 0x0B0912 : color);
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void obi$loading(int mouseX, int mouseY, float delta, CallbackInfo ci) {
        net.minecraft.client.util.math.MatrixStack obi$m = new net.minecraft.client.util.math.MatrixStack();
        DrawContext g = DrawContext.of(obi$m);
        if (!MenuStyle.on()) return;
        long now = Util.getMeasuringTimeMs();
        if (reloading) {
            // resources reloaded later (a new design picked in the menu, packs changed): OBI wait screen
            // instead of the Mojang logo, until the overlay closes itself
            if (obi$last < 0) obi$clock = 2000L;
            if (obi$last >= 0) obi$clock += Math.min(40L, Math.max(0L, now - obi$last));
            obi$last = now;
            de.onyx.cosmetics.ObiSplash.message(g, g.getScaledWindowWidth(), g.getScaledWindowHeight(),
                de.onyx.cosmetics.Ui.tr("Designs werden geladen", "Loading designs"), null, reloadCompleteTime > -1L ? 1f : progress, obi$clock);
            return;
        }
        // the game hitches while it loads; the animation clock moves at most 40 ms per frame, so it slows
        // down for a moment instead of jumping
        if (obi$last >= 0) obi$clock += Math.min(40L, Math.max(0L, now - obi$last));
        obi$last = now;
        long exit = reloadCompleteTime > -1L ? now - reloadCompleteTime : -1L;
        ObiSplash.start(g, g.getScaledWindowWidth(), g.getScaledWindowHeight(), progress, obi$clock, exit);
    }
}
