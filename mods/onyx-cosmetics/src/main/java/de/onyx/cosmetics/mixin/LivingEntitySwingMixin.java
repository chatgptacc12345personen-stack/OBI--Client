package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.Visuals;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Length of your own arm-swing animation on this client (purely visual; attacks are unchanged). */
@Mixin(LivingEntity.class)
public class LivingEntitySwingMixin {
    @Inject(method = "getHandSwingDuration", at = @At("RETURN"), cancellable = true)
    private void obi$duration(CallbackInfoReturnable<Integer> cir) {
        Visuals v = Visuals.current;
        if (v == null || v.swing.equals("vanilla") || (Object) this != MinecraftClient.getInstance().player) return;
        float speed = v.swing.equals("slow") ? Math.min(v.swingSpeed, 0.7f) : v.swingSpeed;
        cir.setReturnValue(Math.max(2, Math.round(cir.getReturnValue() / speed)));
    }
}
