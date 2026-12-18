package de.onyx.cosmetics.mixin;

import net.minecraft.client.font.GlyphAtlasTexture;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The OBI fonts are drawn smoothly at any size; Minecraft's own font keeps its hard pixels.
 * 1.15: the atlas is named after its font (obi:font/0), so OBI sets the filter when the atlas is made. Newer versions
 * do it where the atlas is registered, but registerTexture returns a boolean in 1.15 and 1.15.1 and nothing in 1.15.2,
 * which share this jar.
 */
@Mixin(GlyphAtlasTexture.class)
public abstract class GlyphAtlasMixin {
    @Shadow @Final private Identifier id;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void obi$smooth(Identifier id, boolean hasColor, CallbackInfo ci) {
        if ("obi".equals(this.id.getNamespace())) ((AbstractTexture) (Object) this).setFilter(true, false);
    }
}
