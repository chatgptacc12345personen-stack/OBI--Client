package de.onyx.cosmetics.mixin;

import com.mojang.blaze3d.platform.FramerateLimitTracker;
import de.onyx.cosmetics.MenuStyle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Minecraft caps menus without a world at 60 FPS. With the OBI menu (it animates) the menus run at your
 * own FPS limit from the video settings instead, at most 240. Minimised or AFK limits stay as they are.
 */
@Mixin(FramerateLimitTracker.class)
public abstract class MenuFpsMixin {
    @Shadow private int framerateLimit;

    @Shadow
    public abstract FramerateLimitTracker.FramerateThrottleReason getThrottleReason();

    @Inject(method = "getFramerateLimit", at = @At("RETURN"), cancellable = true)
    private void obi$menuFps(CallbackInfoReturnable<Integer> cir) {
        if (MenuStyle.on() && getThrottleReason() == FramerateLimitTracker.FramerateThrottleReason.OUT_OF_LEVEL_MENU) {
            cir.setReturnValue(Math.max(60, Math.min(240, framerateLimit)));
        }
    }
}
