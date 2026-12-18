package de.onyx.cosmetics.mixin;

import net.minecraft.client.font.FontStorage;
import net.minecraft.client.font.Glyph;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Minecraft 1.18 has no "space" font provider: every font gets a 4 unit wide space. The OBI fonts drawn
 * at a quarter (the _x fonts, 48 units tall) need 13.6 units, the normal ones 3.4, as in their newer JSONs. 1.15: getGlyph is method_2011(char).
 */
@Mixin(FontStorage.class)
public abstract class FontSpaceMixin {
    private static final Glyph OBI_SPACE = () -> 3.4F;
    private static final Glyph OBI_SPACE_X = () -> 13.6F;

    @Shadow @Final private Identifier id;

    @Inject(method = "method_2011", at = @At("HEAD"), cancellable = true)
    private void obi$space(char codePoint, CallbackInfoReturnable<Glyph> cir) {
        if (codePoint == 32 && "obi".equals(id.getNamespace())) cir.setReturnValue(id.getPath().endsWith("_x") ? OBI_SPACE_X : OBI_SPACE);
    }
}
