package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.ObiFx;
import de.onyx.cosmetics.ObiStage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Feeds jump circles, step tiles, the inspect key and the OBI menu key (right shift) once per client tick,
 * and runs the live menu scene (its clock, and the title screen staying in front while its world loads).
 */
@Mixin(Minecraft.class)
public class MinecraftClientMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void obi$stageTick(CallbackInfo ci) {
        ObiStage.tickStart((Minecraft) (Object) this);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void obi$fxTick(CallbackInfo ci) {
        ObiFx.tick((Minecraft) (Object) this);
        de.onyx.cosmetics.OnyxCosmetics.tick();
        de.onyx.cosmetics.ObiMenu.tick((Minecraft) (Object) this);
        de.onyx.cosmetics.EssentialCompat.tick((Minecraft) (Object) this);
        ObiStage.tickEnd((Minecraft) (Object) this);
    }

    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void obi$stageScreen(Screen screen, CallbackInfo ci) {
        if (ObiStage.blockScreen(screen)) ci.cancel();
    }
}
