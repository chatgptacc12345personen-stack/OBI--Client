package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.Zoom;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Zoom: its step once per frame, slower turning, and the wheel changes the zoom instead of the hotbar slot. */
@Mixin(Mouse.class)
public class ZoomMouseMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void obi$zoomFrame(CallbackInfo ci) {
        Zoom.frame();
    }

    @ModifyArg(method = "updateMouse", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;changeLookDirection(DD)V"), index = 0)
    private double obi$zoomTurnX(double x) {
        return Zoom.turn(x);
    }

    @ModifyArg(method = "updateMouse", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;changeLookDirection(DD)V"), index = 1)
    private double obi$zoomTurnY(double y) {
        return Zoom.turn(y);
    }

    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
    private void obi$zoomScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (window != mc.getWindow().getHandle() || !Zoom.scroll(horizontal, vertical)) return;
        mc.getInactivityFpsLimiter().onInput(); // Minecraft would have noted the input here
        ci.cancel();
    }
}
