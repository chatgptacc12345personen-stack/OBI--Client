package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.ObiPeers;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** "OBI" before the names of players who use the OBI Client. Only OBI players see it. */
@Mixin(PlayerTabOverlay.class)
public class PlayerListHudMixin {
    @Inject(method = "getNameForDisplay", at = @At("RETURN"), cancellable = true)
    private void obi$badge(PlayerInfo entry, CallbackInfoReturnable<Component> cir) {
        cir.setReturnValue(ObiPeers.tab(entry, cir.getReturnValue()));
    }
}