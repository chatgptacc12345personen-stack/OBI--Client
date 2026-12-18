package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.Outfit;
import net.minecraft.client.gui.render.PlayerSkinGuiElementRenderer;
import net.minecraft.client.gui.render.SpecialGuiElementRenderer;
import net.minecraft.client.gui.render.state.special.PlayerSkinGuiElementRenderState;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Your figure in the OBI menus wears what you chose in the wardrobe. */
@Mixin(PlayerSkinGuiElementRenderer.class)
public abstract class PlayerSkinGuiMixin extends SpecialGuiElementRenderer<PlayerSkinGuiElementRenderState> {
    private PlayerSkinGuiMixin(VertexConsumerProvider.Immediate v) {
        super(v);
    }

    @Inject(method = "render(Lnet/minecraft/client/gui/render/state/special/PlayerSkinGuiElementRenderState;Lnet/minecraft/client/util/math/MatrixStack;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/VertexConsumerProvider$Immediate;draw()V"))
    private void obi$outfit(PlayerSkinGuiElementRenderState s, MatrixStack m, CallbackInfo ci) {
        Outfit.figure(s.playerModel(), m, vertexConsumers);
    }
}
