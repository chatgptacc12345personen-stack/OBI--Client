package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.ObiModel;
import de.onyx.cosmetics.ObiParty;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.render.EntityGuiElementRenderer;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.PlayerSkinGuiElementRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.render.state.special.EntityGuiElementRenderState;
import net.minecraft.client.gui.render.state.special.PlayerSkinGuiElementRenderState;
import net.minecraft.client.gui.render.state.special.SpecialGuiElementRenderState;
import net.minecraft.client.render.VertexConsumerProvider;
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
    @Shadow @Final private VertexConsumerProvider.Immediate vertexConsumers;
    @Shadow @Final GuiRenderState state;
    @Unique private final Map<Integer, PlayerSkinGuiElementRenderer> obi$party = new HashMap<>();
    @Unique private final Map<Integer, EntityGuiElementRenderer> obi$models = new HashMap<>();

    @Inject(method = "prepareSpecialElement", at = @At("HEAD"), cancellable = true)
    private void obi$party(SpecialGuiElementRenderState e, int scale, CallbackInfo ci) {
        if (e instanceof EntityGuiElementRenderState s && s.renderState() instanceof ObiModel m) {
            obi$models.computeIfAbsent(m.number, k -> new EntityGuiElementRenderer(vertexConsumers, MinecraftClient.getInstance().getEntityRenderDispatcher())).render(s, state, scale);
            ci.cancel();
            return;
        }
        if (!(e instanceof PlayerSkinGuiElementRenderState p)) return;
        int i = ObiParty.rendererOf(p.playerModel());
        if (i < 0) return;
        obi$party.computeIfAbsent(i, k -> new PlayerSkinGuiElementRenderer(vertexConsumers)).render(p, state, scale);
        ci.cancel();
    }

    @Inject(method = "close", at = @At("TAIL"))
    private void obi$close(CallbackInfo ci) {
        obi$party.values().forEach(PlayerSkinGuiElementRenderer::close);
        obi$models.values().forEach(EntityGuiElementRenderer::close);
    }
}
