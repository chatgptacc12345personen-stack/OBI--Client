package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.MenuStyle;
import net.minecraft.client.option.InactivityFpsLimiter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Minecraft caps menus without a world at 60 FPS. With the OBI menu (it animates) the menus run at your
 * own FPS limit from the video settings instead, at most 240. Minimised or AFK limits stay as they are.
 * 1.21.4: no LimitReason yet; the 60 of the menu case is the only 60 in update().
 */
@Mixin(InactivityFpsLimiter.class)
public abstract class MenuFpsMixin {
    @Shadow private int maxFps;

    @ModifyConstant(method = "update", constant = @Constant(intValue = 60))
    private int obi$menuFps(int vanilla) {
        return MenuStyle.on() ? Math.max(60, Math.min(240, maxFps)) : vanilla;
    }
}
