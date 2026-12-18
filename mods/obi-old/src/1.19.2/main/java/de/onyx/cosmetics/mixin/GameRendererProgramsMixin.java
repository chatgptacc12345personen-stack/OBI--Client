package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.compat.Programs;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.resource.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Loads the OBI core shaders together with Minecraft's own on every resource reload (see compat.Programs). 1.19.2: loadShaders. */
@Mixin(GameRenderer.class)
public abstract class GameRendererProgramsMixin {
    @Inject(method = "loadShaders", at = @At("TAIL"))
    private void obi$programs(ResourceManager manager, CallbackInfo ci) {
        Programs.load(manager);
    }
}
