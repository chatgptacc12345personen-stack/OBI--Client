package de.onyx.cosmetics.compat;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.util.Identifier;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * 1.20.1 has no SkinTextures record yet (skin, cape and model come one by one from the player or the skin provider).
 * The same shape as the record of 1.20.2, so the shared code reads skins the same way.
 */
public record SkinTextures(Identifier texture, String textureUrl, Identifier capeTexture, Identifier elytraTexture, Model model, boolean secure) {
    public enum Model { SLIM, WIDE }

    private static Model model(String name) {
        return "slim".equals(name) ? Model.SLIM : Model.WIDE;
    }

    /** What this player wears now. */
    public static SkinTextures of(AbstractClientPlayerEntity p) {
        return new SkinTextures(p.getSkinTexture(), null, p.getCapeTexture(), p.getElytraTexture(), model(p.getModel()), true);
    }

    /** Steve, Alex and the others: the default skin for this id. */
    public static SkinTextures byDefault(UUID id) {
        return new SkinTextures(DefaultSkinHelper.getTexture(id), null, null, null, model(DefaultSkinHelper.getModel(id)), false);
    }

    /** The skin of this profile: the default one until Minecraft has loaded the real one. */
    public static Supplier<SkinTextures> supplier(GameProfile profile) {
        UUID id = profile.getId() != null ? profile.getId() : new UUID(0L, 0L);
        SkinTextures[] now = {byDefault(id)};
        MinecraftClient.getInstance().getSkinProvider().loadSkin(profile, (type, tex, texture) -> {
            SkinTextures s = now[0];
            if (type == MinecraftProfileTexture.Type.SKIN) {
                String m = texture.getMetadata("model");
                now[0] = new SkinTextures(tex, texture.getUrl(), s.capeTexture(), s.elytraTexture(), model(m == null ? "default" : m), s.secure());
            } else if (type == MinecraftProfileTexture.Type.CAPE) {
                now[0] = new SkinTextures(s.texture(), s.textureUrl(), tex, s.elytraTexture(), s.model(), s.secure());
            } else if (type == MinecraftProfileTexture.Type.ELYTRA) {
                now[0] = new SkinTextures(s.texture(), s.textureUrl(), s.capeTexture(), tex, s.model(), s.secure());
            }
        }, false);
        return () -> now[0];
    }
}
