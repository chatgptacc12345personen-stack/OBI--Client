package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.MenuStyle;
import de.onyx.cosmetics.ObiSplash;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.MessageScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * "Saving world", "Preparing…" and similar waits: the OBI loading screen instead of Minecraft's.
 * 1.20.4: MessageScreen draws its title itself in render (no text widget), so the whole render is replaced.
 */
@Mixin(MessageScreen.class)
public abstract class MessageScreenMixin extends Screen {
    @Unique private long obi$start = -1L;

    protected MessageScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void obi$render(DrawContext g, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!MenuStyle.on()) return;
        long now = Util.getMeasuringTimeMs();
        if (obi$start < 0) obi$start = now - 2000L; // logo already settled: no second entrance
        ObiSplash.message(g, width, height, getTitle().getString(), null, -1f, now - obi$start);
        ci.cancel();
    }
}
