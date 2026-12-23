package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import de.onyx.cosmetics.Zoom;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Zoom key and a number: switch the slot instead of saving the creative hotbar (the first key asked for is the one that saves). */
@Mixin(Minecraft.class)
public class ZoomToolbarMixin {
    @ModifyExpressionValue(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;isDown()Z", ordinal = 0))
    private boolean obi$zoomNoSave(boolean pressed) {
        return Zoom.savesToolbar(pressed);
    }
}
