package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.compat.Programs;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.resource.ResourceFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 1.21.1: loads the OBI core shaders together with Minecraft's own on every resource reload (see compat.Programs). */
@Mixin(GameRenderer.class)
public abstract class GameRendererProgramsMixin {
    @Inject(method = "loadPrograms", at = @At("TAIL"))
    private void obi$programs(ResourceFactory factory, CallbackInfo ci) {
        Programs.load(factory);
    }
}
