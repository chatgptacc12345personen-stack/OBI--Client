package de.onyx.cosmetics.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import de.onyx.cosmetics.ObiFx;
import net.minecraft.client.renderer.LevelRenderer;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws jump circles and step tiles in the main world pass, right where vanilla draws the block
 * outline (same camera-relative matrices). Only the non-translucent call, so once per frame.
 */
@Mixin(LevelRenderer.class)
public class WorldRendererFxMixin {
    @Shadow @Final private LevelRenderState levelRenderState;

    @Inject(method = "executeSolid", at = @At("TAIL"))
    private void obi$ground(CallbackInfo ci, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) RenderPass pass) {
        if (levelRenderState.cameraRenderState != null) ObiFx.renderGround(pass, new PoseStack(), levelRenderState.cameraRenderState.pos);
    }
}
