package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.ObiMenu;
import de.onyx.cosmetics.ObiPause;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The OBI pause menu replaces what Minecraft's one shows (see ObiPause); the screen keeps its class. With
 * the menu switch off, Minecraft's pause menu gets one "OBI" button in the top left corner.
 */
@Mixin(GameMenuScreen.class)
public abstract class GameMenuScreenMixin extends Screen {
    protected GameMenuScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = "init", at = @At("HEAD"), cancellable = true)
    private void obi$init(CallbackInfo ci) {
        GameMenuScreen self = (GameMenuScreen) (Object) this;
        if (!ObiPause.active(self.shouldShowMenu())) return;
        ObiPause.build(this, this.width, this.height, w -> this.addDrawableChild(w), this::clearAndInit);
        ci.cancel();
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void obi$menuButton(CallbackInfo ci) {
        GameMenuScreen self = (GameMenuScreen) (Object) this;
        if (!self.shouldShowMenu()) return;
        this.addDrawableChild(ObiMenu.pauseButton(self));
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void obi$render(DrawContext g, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        GameMenuScreen self = (GameMenuScreen) (Object) this;
        if (!ObiPause.active(self.shouldShowMenu())) return;
        ObiPause.render(g, this.width, this.height, mouseX, mouseY);
        super.render(g, mouseX, mouseY, delta);
        ci.cancel();
    }
}
