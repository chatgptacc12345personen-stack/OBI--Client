package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.ShaderSky;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Between world and hand: the own sky once more when a shader pack has painted over it. */
@Mixin(GameRenderer.class)
public abstract class ShaderSkyMixin {
    @Inject(method = "renderLevel", at = @At(value = "INVOKE_STRING", target = "Lnet/minecraft/util/profiling/ProfilerFiller;popPush(Ljava/lang/String;)V", args = "ldc=hand"), require = 0)
    private void obi$sky(net.minecraft.client.DeltaTracker counter, CallbackInfo ci) {
        ShaderSky.afterLevel();
    }
}