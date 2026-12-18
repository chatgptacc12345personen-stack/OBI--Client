package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.ObiModel;
import de.onyx.cosmetics.ObiParty;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.pip.GuiEntityRenderer;
import net.minecraft.client.gui.render.pip.GuiSkinRenderer;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.pip.GuiEntityRenderState;
import net.minecraft.client.renderer.state.gui.pip.GuiSkinRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Minecraft draws only one player per menu: every party member gets a renderer of their own. */
@Mixin(GuiRenderer.class)
public class GuiRendererMixin {
    @Shadow @Final private MultiBufferSource.BufferSource bufferSource;
    @Shadow @Final GuiRenderState renderState;
    @Unique private final Map<Integer, GuiSkinRenderer> obi$party = new HashMap<>();
    @Unique private final Map<Integer, GuiEntityRenderer> obi$models = new HashMap<>();

    @Inject(method = "preparePictureInPictureState", at = @At("HEAD"), cancellable = true)
    private void obi$party(PictureInPictureRenderState e, int scale, CallbackInfo ci) {
        if (e instanceof GuiEntityRenderState s && s.renderState() instanceof ObiModel m) {
            obi$models.computeIfAbsent(m.number, k -> new GuiEntityRenderer(bufferSource, Minecraft.getInstance().getEntityRenderDispatcher())).prepare(s, renderState, scale);
            ci.cancel();
            return;
        }
        if (!(e instanceof GuiSkinRenderState p)) return;
        int i = ObiParty.rendererOf(p.playerModel());
        if (i < 0) return;
        obi$party.computeIfAbsent(i, k -> new GuiSkinRenderer(bufferSource)).prepare(p, renderState, scale);
        ci.cancel();
    }

    @Inject(method = "close", at = @At("TAIL"))
    private void obi$close(CallbackInfo ci) {
        obi$party.values().forEach(GuiSkinRenderer::close);
        obi$models.values().forEach(GuiEntityRenderer::close);
    }
}
