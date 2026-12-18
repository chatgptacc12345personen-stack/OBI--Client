package de.onyx.cosmetics.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import de.onyx.cosmetics.Outfit;
import net.minecraft.client.gui.render.pip.GuiSkinRenderer;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.state.gui.pip.GuiSkinRenderState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Your figure in the OBI menus wears what you chose in the wardrobe. */
@Mixin(GuiSkinRenderer.class)
public abstract class PlayerSkinGuiMixin extends PictureInPictureRenderer<GuiSkinRenderState> {
    @Inject(method = "renderToTexture(Lnet/minecraft/client/renderer/state/gui/pip/GuiSkinRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;)V", at = @At("TAIL"))
    private void obi$outfit(GuiSkinRenderState s, PoseStack m, SubmitNodeCollector out, CallbackInfo ci) {
        if (s.playerModel() instanceof de.onyx.cosmetics.Figure f) Outfit.figure(f.of, m, out);
    }
}
