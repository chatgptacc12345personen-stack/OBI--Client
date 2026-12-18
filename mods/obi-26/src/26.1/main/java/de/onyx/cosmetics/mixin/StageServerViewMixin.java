package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.ObiStage;
import net.minecraft.client.server.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * The scene world loads at most 12 chunks around the camera, which stays inside the copied part of the
 * world, so nothing new is generated in the menu.
 */
@Mixin(IntegratedServer.class)
public class StageServerViewMixin {
    @ModifyArg(method = "tickServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/players/PlayerList;setViewDistance(I)V"))
    private int obi$stageServerView(int distance) {
        return ObiStage.owning() ? Math.min(distance, 12) : distance;
    }
}
