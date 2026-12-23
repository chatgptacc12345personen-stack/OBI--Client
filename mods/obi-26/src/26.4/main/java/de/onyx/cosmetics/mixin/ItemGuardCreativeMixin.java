package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.ItemGuard;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.world.inventory.ContainerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Item guard: the creative inventory drops on its own, without MultiPlayerGameMode.handleContainerInput. */
@Mixin(CreativeModeInventoryScreen.class)
abstract class ItemGuardCreativeMixin {
    @Inject(method = "slotClicked", at = @At("HEAD"), cancellable = true)
    private void obi$guardCreative(SlotWidget slot, int slotId, int button, ContainerInput type, CallbackInfo ci) {
        if (ItemGuard.blocksCreative(slot == null ? null : slot.slot(), slotId, type, ((CreativeModeInventoryScreen) (Object) this).getMenu().getCarried())) ci.cancel();
    }
}
