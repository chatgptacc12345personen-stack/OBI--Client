package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.ItemGuard;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Item guard: the drop key in the world (since 26.3 no longer in LocalPlayer). */
@Mixin(MultiPlayerGameMode.class)
abstract class ItemGuardDropMixin {
    @Inject(method = "dropItem", at = @At("HEAD"), cancellable = true)
    private void obi$guardDrop(LocalPlayer player, boolean entireStack, CallbackInfo ci) {
        if (ItemGuard.blocksDrop(player)) ci.cancel();
    }
}
