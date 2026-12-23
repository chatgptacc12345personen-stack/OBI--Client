package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.Keys;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** OBI's keys join Minecraft's list before options.txt is read. Fabric API does the same with its keys and keeps the others, in either order. */
@Mixin(Options.class)
public class GameOptionsMixin {
    @Mutable @Shadow @Final public KeyMapping[] keyMappings;

    @Inject(method = "load", at = @At("HEAD"))
    private void obi$keys(CallbackInfo ci) {
        keyMappings = Keys.join(keyMappings);
    }
}
