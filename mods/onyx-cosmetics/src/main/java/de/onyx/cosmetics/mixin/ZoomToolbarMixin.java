package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import de.onyx.cosmetics.Zoom;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Zoom key and a number: switch the slot instead of saving the creative hotbar (the first key asked for is the one that saves). */
@Mixin(MinecraftClient.class)
public class ZoomToolbarMixin {
    @ModifyExpressionValue(method = "handleInputEvents", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/option/KeyBinding;isPressed()Z", ordinal = 0))
    private boolean obi$zoomNoSave(boolean pressed) {
        return Zoom.savesToolbar(pressed);
    }
}
