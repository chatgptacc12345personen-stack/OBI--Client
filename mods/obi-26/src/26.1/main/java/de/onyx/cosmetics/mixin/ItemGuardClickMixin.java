package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.ItemGuard;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Item guard: dropping out of a window. */
@Mixin(MultiPlayerGameMode.class)
abstract class ItemGuardClickMixin {
    @Inject(method = "handleContainerInput", at = @At("HEAD"), cancellable = true)
    private void obi$guardClick(int syncId, int slotId, int button, ContainerInput type, Player player, CallbackInfo ci) {
        if (ItemGuard.blocksClick(player, syncId, slotId, button, type)) ci.cancel();
    }
}
