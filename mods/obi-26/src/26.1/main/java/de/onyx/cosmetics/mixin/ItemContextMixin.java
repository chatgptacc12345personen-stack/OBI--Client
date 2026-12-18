package de.onyx.cosmetics.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import de.onyx.cosmetics.ItemContext;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tells the OBI models whether they are in your hand, in a frame or on the ground. */
@Mixin(ItemStackRenderState.class)
public abstract class ItemContextMixin {
    @Shadow ItemDisplayContext displayContext;

    @Inject(method = "submit", at = @At("HEAD"))
    private void obi$context(PoseStack matrices, SubmitNodeCollector queue, int light, int overlay, int outline, CallbackInfo ci) {
        ItemContext.current = displayContext;
    }

    @Inject(method = "submit", at = @At("RETURN"))
    private void obi$done(PoseStack matrices, SubmitNodeCollector queue, int light, int overlay, int outline, CallbackInfo ci) {
        ItemContext.current = ItemDisplayContext.NONE;
    }
}
