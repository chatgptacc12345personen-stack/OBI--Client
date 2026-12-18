package de.onyx.cosmetics.mixin;

import net.minecraft.client.font.FontStorage;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * The OBI fonts are drawn smoothly at any size; Minecraft's own font keeps its hard pixels.
 * 1.21.4: an atlas has no name yet, so the font it belongs to (FontStorage id) decides, when the atlas is registered.
 */
@Mixin(FontStorage.class)
public abstract class GlyphAtlasMixin {
    @Shadow @Final private Identifier id;

    @ModifyArg(method = "bake(Lnet/minecraft/client/font/RenderableGlyph;)Lnet/minecraft/client/font/BakedGlyph;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/texture/TextureManager;registerTexture(Lnet/minecraft/util/Identifier;Lnet/minecraft/client/texture/AbstractTexture;)V"),
            index = 1)
    private AbstractTexture obi$smooth(AbstractTexture atlas) {
        if ("obi".equals(id.getNamespace())) atlas.setFilter(true, false);
        return atlas;
    }
}
