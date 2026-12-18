package de.onyx.cosmetics.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import de.onyx.cosmetics.Outfit;
import net.minecraft.client.gui.render.pip.GuiSkinRenderer;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.state.gui.pip.GuiSkinRenderState;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Your figure in the OBI menus wears what you chose in the wardrobe. */
@Mixin(GuiSkinRenderer.class)
public abstract class PlayerSkinGuiMixin extends PictureInPictureRenderer<GuiSkinRenderState> {
    private PlayerSkinGuiMixin(MultiBufferSource.BufferSource v) {
        super(v);
    }

    @Inject(method = "renderToTexture(Lnet/minecraft/client/renderer/state/gui/pip/GuiSkinRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;endBatch()V"))
    private void obi$outfit(GuiSkinRenderState s, PoseStack m, CallbackInfo ci) {
        Outfit.figure(s.playerModel(), m, bufferSource);
    }
}
