package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.ItemGuard;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Item guard: the creative inventory drops on its own, without ClientPlayerInteractionManager.clickSlot. */
@Mixin(CreativeInventoryScreen.class)
abstract class ItemGuardCreativeMixin {
    @Inject(method = "onMouseClick(Lnet/minecraft/screen/slot/Slot;IILnet/minecraft/screen/slot/SlotActionType;)V", at = @At("HEAD"), cancellable = true)
    private void obi$guardCreative(Slot slot, int slotId, int button, SlotActionType type, CallbackInfo ci) {
        if (ItemGuard.blocksCreative(slot, slotId, type, ((CreativeInventoryScreen) (Object) this).getScreenHandler().getCursorStack())) ci.cancel();
    }
}
