package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.AccessoryFeature;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds the wings/crown layer. It draws nothing unless enabled, and only on your own player. */
@Mixin(AvatarRenderer.class)
public class PlayerEntityRendererMixin {
    @SuppressWarnings("unchecked")
    @Inject(method = "<init>", at = @At("TAIL"))
    private void obi$accessories(EntityRendererProvider.Context ctx, boolean slim, CallbackInfo ci) {
        var context = (RenderLayerParent<AvatarRenderState, PlayerModel>) (Object) this;
        ((LivingEntityRendererInvoker) (Object) this).obi$addFeature(new AccessoryFeature(context));
    }
}
