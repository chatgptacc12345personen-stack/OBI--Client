package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import de.onyx.cosmetics.ObiStage;
import net.minecraft.client.render.WorldRenderer;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The scene world is a small cut-out: in the menu the game draws at most 12 chunks far, so the fog
 * hides where the copy ends. Your own setting is not changed.
 * 1.17.1: GameOptions has no getViewDistance yet, the renderers read the field (see also StageViewGameMixin).
 */
@Mixin(WorldRenderer.class)
public class StageViewMixin {
    @ModifyExpressionValue(method = {"setupTerrain", "reload", "render", "renderWorldBorder", "method_34808"},
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/option/GameOptions;viewDistance:I", opcode = Opcodes.GETFIELD))
    private int obi$stageView(int distance) {
        return ObiStage.owning() && distance > 12 ? 12 : distance;
    }
}
