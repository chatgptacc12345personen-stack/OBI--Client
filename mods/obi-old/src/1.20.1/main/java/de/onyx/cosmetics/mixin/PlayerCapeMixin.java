package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.Visuals;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Your own OBI cape and skin (textures from the OBI-Designs pack). Only you see them on this client;
 * other players stay vanilla and the server is not told anything.
 * 1.20.1: skin, cape and model are three methods instead of one SkinTextures record.
 */
@Mixin(AbstractClientPlayerEntity.class)
public class PlayerCapeMixin {
    private static final Identifier CAPE = Identifier.of("obi", "textures/entity/cape.png");
    private static final Identifier SKIN = Identifier.of("obi", "textures/entity/skin.png");

    /** Your player in the live menu scene wears what you wear. */
    private AbstractClientPlayerEntity obi$wearer() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (de.onyx.cosmetics.ObiStage.isActor(this) && mc.player != null && (Object) mc.player != this) return mc.player;
        return null;
    }

    private boolean obi$mine() {
        return (Object) this == MinecraftClient.getInstance().player;
    }

    @Inject(method = "getSkinTexture", at = @At("RETURN"), cancellable = true)
    private void obi$skin(CallbackInfoReturnable<Identifier> cir) {
        AbstractClientPlayerEntity w = obi$wearer();
        if (w != null) {
            cir.setReturnValue(w.getSkinTexture());
            return;
        }
        Visuals v = Visuals.current;
        if (v != null && v.skin && obi$mine()) cir.setReturnValue(SKIN);
    }

    @Inject(method = "getCapeTexture", at = @At("RETURN"), cancellable = true)
    private void obi$cape(CallbackInfoReturnable<Identifier> cir) {
        AbstractClientPlayerEntity w = obi$wearer();
        if (w != null) {
            cir.setReturnValue(w.getCapeTexture());
            return;
        }
        Visuals v = Visuals.current;
        if (v != null && v.cape && obi$mine()) cir.setReturnValue(CAPE);
    }

    @Inject(method = "canRenderCapeTexture", at = @At("RETURN"), cancellable = true)
    private void obi$hasCape(CallbackInfoReturnable<Boolean> cir) {
        AbstractClientPlayerEntity w = obi$wearer();
        if (w != null) {
            cir.setReturnValue(w.canRenderCapeTexture());
            return;
        }
        Visuals v = Visuals.current;
        if (v != null && v.cape && obi$mine()) cir.setReturnValue(true);
    }

    @Inject(method = "getModel", at = @At("RETURN"), cancellable = true)
    private void obi$model(CallbackInfoReturnable<String> cir) {
        AbstractClientPlayerEntity w = obi$wearer();
        if (w != null) {
            cir.setReturnValue(w.getModel());
            return;
        }
        Visuals v = Visuals.current;
        if (v != null && v.skin && obi$mine()) cir.setReturnValue(v.skinSlim ? "slim" : "default");
    }
}
