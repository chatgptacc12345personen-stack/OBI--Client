package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.ObiMenu;
import de.onyx.cosmetics.ObiPause;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The OBI pause menu replaces what Minecraft's one shows (see ObiPause); the screen keeps its class. With
 * the menu switch off, Minecraft's pause menu gets one "OBI" button in the top left corner.
 */
@Mixin(PauseScreen.class)
public abstract class GameMenuScreenMixin extends Screen {
    protected GameMenuScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("HEAD"), cancellable = true)
    private void obi$init(CallbackInfo ci) {
        PauseScreen self = (PauseScreen) (Object) this;
        if (!ObiPause.active(self.showsPauseMenu())) return;
        ObiPause.build(this, this.width, this.height, w -> this.addRenderableWidget(w), this::rebuildWidgets);
        ci.cancel();
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void obi$menuButton(CallbackInfo ci) {
        PauseScreen self = (PauseScreen) (Object) this;
        if (!self.showsPauseMenu()) return;
        this.addRenderableWidget(ObiMenu.pauseButton(self));
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void obi$render(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        PauseScreen self = (PauseScreen) (Object) this;
        if (!ObiPause.active(self.showsPauseMenu())) return;
        ObiPause.render(g, this.width, this.height, mouseX, mouseY);
        super.extractRenderState(g, mouseX, mouseY, delta);
        ci.cancel();
    }
}
