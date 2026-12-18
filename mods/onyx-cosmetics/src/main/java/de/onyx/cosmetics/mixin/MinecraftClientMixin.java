package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.ObiFx;
import de.onyx.cosmetics.ObiStage;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Feeds jump circles, step tiles, the inspect key and the OBI menu key (right shift) once per client tick,
 * and runs the live menu scene (its clock, and the title screen staying in front while its world loads).
 */
@Mixin(MinecraftClient.class)
public class MinecraftClientMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void obi$stageTick(CallbackInfo ci) {
        ObiStage.tickStart((MinecraftClient) (Object) this);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void obi$fxTick(CallbackInfo ci) {
        ObiFx.tick((MinecraftClient) (Object) this);
        de.onyx.cosmetics.OnyxCosmetics.tick();
        de.onyx.cosmetics.ObiMenu.tick((MinecraftClient) (Object) this);
        de.onyx.cosmetics.EssentialCompat.tick((MinecraftClient) (Object) this);
        ObiStage.tickEnd((MinecraftClient) (Object) this);
    }

    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void obi$stageScreen(Screen screen, CallbackInfo ci) {
        if (ObiStage.blockScreen(screen)) ci.cancel();
    }
}
