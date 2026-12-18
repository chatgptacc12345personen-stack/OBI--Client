package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.MenuStyle;
import de.onyx.cosmetics.ObiSplash;
import de.onyx.cosmetics.compat.DrawContext;
import net.minecraft.client.gui.screen.ProgressScreen;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Progress waits (downloading a pack, converting a world): the OBI loading screen with its line. 1.15: title and task are unnamed strings. */
@Mixin(ProgressScreen.class)
public abstract class ProgressScreenMixin {
    @Shadow private String field_2541;
    @Shadow private String field_2544;
    @Shadow private int progress;
    @Shadow private boolean done;
    @Unique private long obi$start = -1L;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void obi$render(int mouseX, int mouseY, float delta, CallbackInfo ci) {
        net.minecraft.client.util.math.MatrixStack obi$m = new net.minecraft.client.util.math.MatrixStack();
        DrawContext g = DrawContext.of(obi$m);
        if (!MenuStyle.on() || done) return;
        long now = Util.getMeasuringTimeMs();
        if (obi$start < 0) obi$start = now - 2000L;
        ObiSplash.message(g, g.getScaledWindowWidth(), g.getScaledWindowHeight(),
            field_2541 == null ? "" : field_2541, field_2544 == null ? "" : field_2544,
            progress > 0 ? progress / 100f : -1f, now - obi$start);
        ci.cancel();
    }
}
