package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.LiveView;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While you set up your hand it stands a little further left, or the menu would cover it. */
@Mixin(HeldItemRenderer.class)
public class LiveHandMixin {
    private static final String M = "renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/network/ClientPlayerEntity;I)V";

    @Inject(method = M, at = @At("HEAD"))
    private void obi$aside(float tick, MatrixStack m, OrderedRenderCommandQueue queue, ClientPlayerEntity player, int light, CallbackInfo ci) {
        m.push();
        if (LiveView.active()) m.translate(-LiveView.handAside(), 0f, 0f);
    }

    @Inject(method = M, at = @At("RETURN"))
    private void obi$back(float tick, MatrixStack m, OrderedRenderCommandQueue queue, ClientPlayerEntity player, int light, CallbackInfo ci) {
        m.pop();
    }
}
