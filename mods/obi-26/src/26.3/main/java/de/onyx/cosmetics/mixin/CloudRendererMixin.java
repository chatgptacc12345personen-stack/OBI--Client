package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.SkyConfig;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** An OBI sky without clouds: invisible clouds are not drawn at all. */
@Mixin(LevelRenderer.class)
public abstract class CloudRendererMixin {
    @Shadow @Final private LevelRenderState levelRenderState;

    @Inject(method = "render", at = @At("HEAD"))
    private void onyx$clouds(CallbackInfo ci) {
        SkyConfig sky = SkyConfig.current;
        if (sky != null && !sky.clouds()) levelRenderState.cloudColor = 0;
    }
}
