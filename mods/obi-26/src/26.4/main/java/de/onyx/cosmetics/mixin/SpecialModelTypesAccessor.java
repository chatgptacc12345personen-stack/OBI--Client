package de.onyx.cosmetics.mixin;

import com.mojang.serialization.MapCodec;
import de.onyx.cosmetics.MeshModel;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderers;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.WritableRegistry;
import net.minecraft.resources.ResourceKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 3D sword models: item definitions in the OBI resource pack refer to "onyx:mesh" (no Fabric API needed). */
@Mixin(SpecialModelRenderers.class)
public abstract class SpecialModelTypesAccessor {
    @Inject(method = "bootstrap", at = @At("TAIL"))
    private static void onyx$mesh(WritableRegistry<MapCodec<? extends SpecialModelRenderer.Unbaked<?>>> registry, CallbackInfo ci) {
        registry.register(ResourceKey.create(registry.key(), MeshModel.TYPE), MeshModel.Unbaked.CODEC, RegistrationInfo.BUILT_IN);
    }
}
