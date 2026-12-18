package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.MenuStyle;
import de.onyx.cosmetics.ObiSplash;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Joining a world: OBI lockup and a progress line instead of the dirt/chunk screen. Portal travel stays vanilla. */
@Mixin(LevelLoadingScreen.class)
public abstract class WorldLoadingScreenMixin {
    @Shadow private float loadProgress;
    @Shadow private LevelLoadingScreen.WorldEntryReason reason;
    @Unique private long obi$last = -1L;
    @Unique private long obi$clock;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void obi$render(DrawContext g, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!MenuStyle.on() || reason != LevelLoadingScreen.WorldEntryReason.OTHER) return;
        long now = Util.getMeasuringTimeMs();
        if (obi$last >= 0) obi$clock += Math.min(40L, Math.max(0L, now - obi$last));
        obi$last = now;
        ObiSplash.world(g, g.getScaledWindowWidth(), g.getScaledWindowHeight(), loadProgress, obi$clock);
        ci.cancel();
    }

    @Inject(method = "renderBackground", at = @At("HEAD"), cancellable = true)
    private void obi$background(DrawContext g, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (MenuStyle.on() && reason == LevelLoadingScreen.WorldEntryReason.OTHER) ci.cancel();
    }
}
