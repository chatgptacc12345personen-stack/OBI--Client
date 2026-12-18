package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.ObiHome;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The OBI main menu replaces the Minecraft title screen completely (see ObiHome). The screen keeps its
 * class, so everything that waits for the title screen still finds it. Off with the menu switch.
 */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {
    protected TitleScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("HEAD"), cancellable = true)
    private void obi$init(CallbackInfo ci) {
        if (!ObiHome.active()) return;
        ObiHome.build(this, this.width, this.height, w -> this.addRenderableWidget(w), this::rebuildWidgets);
        ci.cancel();
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void obi$back(CallbackInfo ci) {
        if (ObiHome.away()) this.addRenderableWidget(ObiHome.backButton());
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void obi$render(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!ObiHome.active()) return;
        ObiHome.render(g, this.width, this.height, mouseX, mouseY);
        super.extractRenderState(g, mouseX, mouseY, delta);
        ObiHome.overlay(g, this.width, this.height);
        ci.cancel();
    }
}
