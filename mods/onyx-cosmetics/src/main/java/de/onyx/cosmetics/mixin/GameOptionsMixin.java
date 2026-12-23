package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.Keys;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** OBI's keys join Minecraft's list before options.txt is read. Fabric API does the same with its keys and keeps the others, in either order. */
@Mixin(GameOptions.class)
public class GameOptionsMixin {
    @Mutable @Shadow @Final public KeyBinding[] allKeys;

    @Inject(method = "load", at = @At("HEAD"))
    private void obi$keys(CallbackInfo ci) {
        allKeys = Keys.join(allKeys);
    }
}
