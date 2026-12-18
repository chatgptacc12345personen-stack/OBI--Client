package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import de.onyx.cosmetics.ObiStage;
import net.minecraft.client.render.GameRenderer;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 1.17.1: the far plane follows the same capped view distance as StageViewMixin. */
@Mixin(GameRenderer.class)
public class StageViewGameMixin {
    @ModifyExpressionValue(method = "renderWorld",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/option/GameOptions;viewDistance:I", opcode = Opcodes.GETFIELD))
    private int obi$stageView(int distance) {
        return ObiStage.owning() && distance > 12 ? 12 : distance;
    }
}
