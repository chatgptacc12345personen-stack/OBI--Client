package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.ObiStage;
import net.minecraft.client.option.GameOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The scene world is a small cut-out: in the menu the game draws at most 12 chunks far, so the fog
 * hides where the copy ends. Your own setting is not changed.
 */
@Mixin(GameOptions.class)
public class StageViewMixin {
    @Inject(method = "getClampedViewDistance", at = @At("RETURN"), cancellable = true)
    private void obi$stageView(CallbackInfoReturnable<Integer> cir) {
        if (ObiStage.owning() && cir.getReturnValue() > 12) cir.setReturnValue(12);
    }
}
