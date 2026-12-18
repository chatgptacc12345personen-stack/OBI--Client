package de.onyx.cosmetics.mixin;

import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Vanilla's protected addFeature, so the player renderer can get the OBI accessories layer. */
@Mixin(LivingEntityRenderer.class)
public interface LivingEntityRendererInvoker {
    @Invoker("addFeature")
    boolean obi$addFeature(FeatureRenderer<?, ?> feature);
}
