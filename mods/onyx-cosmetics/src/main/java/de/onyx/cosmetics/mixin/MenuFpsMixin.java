package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.MenuStyle;
import net.minecraft.client.option.InactivityFpsLimiter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Minecraft caps menus without a world at 60 FPS. With the OBI menu (it animates) the menus run at your
 * own FPS limit from the video settings instead, at most 240. Minimised or AFK limits stay as they are.
 */
@Mixin(InactivityFpsLimiter.class)
public abstract class MenuFpsMixin {
    @Shadow private int maxFps;

    @Shadow
    public abstract InactivityFpsLimiter.LimitReason getLimitReason();

    @Inject(method = "update", at = @At("RETURN"), cancellable = true)
    private void obi$menuFps(CallbackInfoReturnable<Integer> cir) {
        if (MenuStyle.on() && getLimitReason() == InactivityFpsLimiter.LimitReason.OUT_OF_LEVEL_MENU) {
            cir.setReturnValue(Math.max(60, Math.min(240, maxFps)));
        }
    }
}
