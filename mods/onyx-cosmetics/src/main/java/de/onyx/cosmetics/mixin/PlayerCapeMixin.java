package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.Visuals;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Your own OBI cape and skin (textures from the OBI-Designs pack). Only you see them on this client;
 * other players stay vanilla and the server is not told anything.
 */
@Mixin(AbstractClientPlayerEntity.class)
public class PlayerCapeMixin {
    private static final AssetInfo.TextureAssetInfo CAPE = new AssetInfo.TextureAssetInfo(Identifier.of("obi", "entity/cape"));
    private static final AssetInfo.TextureAssetInfo SKIN = new AssetInfo.TextureAssetInfo(Identifier.of("obi", "entity/skin"));

    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void obi$cape(CallbackInfoReturnable<SkinTextures> cir) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (de.onyx.cosmetics.ObiStage.isActor(this) && mc.player != null) {
            // your player in the live menu scene wears what you wear: OBI skin and cape, or your Minecraft skin
            cir.setReturnValue(mc.player.getSkin());
            return;
        }
        Visuals v = Visuals.current;
        if (v == null || !(v.cape || v.skin) || (Object) this != MinecraftClient.getInstance().player) return;
        SkinTextures s = cir.getReturnValue();
        cir.setReturnValue(new SkinTextures(
                v.skin ? SKIN : s.body(),
                v.cape ? CAPE : s.cape(),
                s.elytra(),
                v.skin ? PlayerSkinType.byModelMetadata(v.skinSlim ? "slim" : "default") : s.model(),
                s.secure()));
    }
}
