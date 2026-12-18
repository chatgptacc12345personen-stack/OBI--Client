package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.MenuStyle;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Minecraft caps menus without a world at 60 FPS. With the OBI menu (it animates) the menus run at your
 * own FPS limit from the video settings instead, at most 240. 1.21.1: the cap is in MinecraftClient.getFramerateLimit.
 */
@Mixin(MinecraftClient.class)
public abstract class MenuFpsMixin {
    @ModifyConstant(method = "getFramerateLimit", constant = @Constant(intValue = 60))
    private int obi$menuFps(int vanilla) {
        return MenuStyle.on() ? Math.max(60, Math.min(240, ((MinecraftClient) (Object) this).getWindow().getFramerateLimit())) : vanilla;
    }
}
