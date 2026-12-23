package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.ItemGuard;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.screen.slot.SlotActionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Item guard: dropping out of a window. */
@Mixin(ClientPlayerInteractionManager.class)
abstract class ItemGuardClickMixin {
    @Inject(method = "clickSlot", at = @At("HEAD"), cancellable = true)
    private void obi$guardClick(int syncId, int slotId, int button, SlotActionType type, PlayerEntity player, CallbackInfo ci) {
        if (ItemGuard.blocksClick(player, syncId, slotId, button, type)) ci.cancel();
    }
}
