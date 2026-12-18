package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.AccessoryFeature;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds the wings/crown layer. It draws nothing unless enabled, and only on your own player. */
@Mixin(PlayerEntityRenderer.class)
public class PlayerEntityRendererMixin {
    @SuppressWarnings("unchecked")
    @Inject(method = "<init>", at = @At("TAIL"))
    private void obi$accessories(EntityRendererFactory.Context ctx, boolean slim, CallbackInfo ci) {
        var context = (FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel>) (Object) this;
        ((LivingEntityRendererInvoker) (Object) this).obi$addFeature(new AccessoryFeature(context));
    }
}
