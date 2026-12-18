package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.MenuStyle;
import de.onyx.cosmetics.ObiSplash;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Progress waits (downloading a pack, converting a world): the OBI loading screen with its line. */
@Mixin(ProgressScreen.class)
public abstract class ProgressScreenMixin {
    @Shadow private Component header;
    @Shadow private Component stage;
    @Shadow private int progress;
    @Shadow private boolean stop;
    @Unique private long obi$start = -1L;

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void obi$render(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!MenuStyle.on() || stop) return;
        long now = Util.getMillis();
        if (obi$start < 0) obi$start = now - 2000L;
        ObiSplash.message(g, g.guiWidth(), g.guiHeight(),
            header == null ? "" : header.getString(), stage == null ? "" : stage.getString(),
            progress > 0 ? progress / 100f : -1f, now - obi$start);
        ci.cancel();
    }
}
