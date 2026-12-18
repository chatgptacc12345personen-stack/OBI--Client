package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.Visuals;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Your own OBI cape and skin (textures from the OBI-Designs pack). Only you see them on this client;
 * other players stay vanilla and the server is not told anything.
 */
@Mixin(AbstractClientPlayer.class)
public class PlayerCapeMixin {
    private static final ClientAsset.ResourceTexture CAPE = new ClientAsset.ResourceTexture(Identifier.fromNamespaceAndPath("obi", "entity/cape"));
    private static final ClientAsset.ResourceTexture SKIN = new ClientAsset.ResourceTexture(Identifier.fromNamespaceAndPath("obi", "entity/skin"));

    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void obi$cape(CallbackInfoReturnable<PlayerSkin> cir) {
        Minecraft mc = Minecraft.getInstance();
        if (de.onyx.cosmetics.ObiStage.isActor(this) && mc.player != null) {
            // your player in the live menu scene wears what you wear: OBI skin and cape, or your Minecraft skin
            cir.setReturnValue(mc.player.getSkin());
            return;
        }
        Visuals v = Visuals.current;
        if (v == null || !(v.cape || v.skin) || (Object) this != Minecraft.getInstance().player) return;
        PlayerSkin s = cir.getReturnValue();
        cir.setReturnValue(new PlayerSkin(
                v.skin ? SKIN : s.body(),
                v.cape ? CAPE : s.cape(),
                s.elytra(),
                v.skin ? PlayerModelType.byLegacyServicesName(v.skinSlim ? "slim" : "default") : s.model(),
                s.secure()));
    }
}
