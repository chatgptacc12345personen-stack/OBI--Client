package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.MenuStyle;
import de.onyx.cosmetics.ObiSplash;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.FocusableTextWidget;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** "Saving world", "Preparing…" and similar waits: the OBI loading screen instead of Minecraft's. */
@Mixin(GenericMessageScreen.class)
public abstract class MessageScreenMixin extends Screen {
    @Shadow private FocusableTextWidget textWidget;
    @Unique private long obi$start = -1L;

    protected MessageScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void obi$hideText(CallbackInfo ci) {
        if (MenuStyle.on() && textWidget != null) textWidget.visible = false;
    }

    @Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
    private void obi$background(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!MenuStyle.on()) return;
        long now = Util.getMillis();
        if (obi$start < 0) obi$start = now - 2000L; // logo already settled: no second entrance
        ObiSplash.message(g, width, height, getTitle().getString(), null, -1f, now - obi$start);
        ci.cancel();
    }
}
