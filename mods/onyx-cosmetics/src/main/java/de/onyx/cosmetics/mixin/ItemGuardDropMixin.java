package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.ItemGuard;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Item guard: the drop key in the world. */
@Mixin(ClientPlayerEntity.class)
abstract class ItemGuardDropMixin {
    @Inject(method = "dropSelectedItem(Z)Z", at = @At("HEAD"), cancellable = true)
    private void obi$guardDrop(boolean entireStack, CallbackInfoReturnable<Boolean> cir) {
        if (ItemGuard.blocksDrop((ClientPlayerEntity) (Object) this)) cir.setReturnValue(false);
    }
}
