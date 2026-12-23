package de.onyx.cosmetics.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import de.onyx.cosmetics.LiveView;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While you set up your hand it stands a little further left, or the menu would cover it. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public class LiveHandMixin {
    private static final String M = "submitHandsWithItems";

    @Inject(method = M, at = @At("HEAD"))
    private void obi$aside(float tick, PoseStack m, SubmitNodeCollector queue, PlayerRenderState player, FirstPersonHandsAndItemsRenderState hands, CallbackInfo ci) {
        m.pushPose();
        if (LiveView.active()) m.translate(-LiveView.handAside(), 0f, 0f);
    }

    @Inject(method = M, at = @At("RETURN"))
    private void obi$back(float tick, PoseStack m, SubmitNodeCollector queue, PlayerRenderState player, FirstPersonHandsAndItemsRenderState hands, CallbackInfo ci) {
        m.popPose();
    }
}
