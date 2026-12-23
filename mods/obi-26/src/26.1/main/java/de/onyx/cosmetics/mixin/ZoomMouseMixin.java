package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.Zoom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Zoom: its step once per frame, slower turning, and the wheel changes the zoom instead of the hotbar slot. */
@Mixin(MouseHandler.class)
public class ZoomMouseMixin {
    @Inject(method = "handleAccumulatedMovement", at = @At("HEAD"))
    private void obi$zoomFrame(CallbackInfo ci) {
        Zoom.frame();
    }

    @ModifyArg(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"), index = 0)
    private double obi$zoomTurnX(double x) {
        return Zoom.turn(x);
    }

    @ModifyArg(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"), index = 1)
    private double obi$zoomTurnY(double y) {
        return Zoom.turn(y);
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void obi$zoomScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (window != mc.getWindow().handle() || !Zoom.scroll(horizontal, vertical)) return;
        mc.getFramerateLimitTracker().onInputReceived(); // Minecraft would have noted the input here
        ci.cancel();
    }
}
