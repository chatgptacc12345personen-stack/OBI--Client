package de.onyx.cosmetics.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gl.RenderPipelines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The vanilla camera-transform snippet, so the ONYX sky pipeline uses the same uniforms as the sky. */
@Mixin(RenderPipelines.class)
public interface RenderPipelinesAccessor {
    @Accessor("TRANSFORMS_AND_PROJECTION_SNIPPET")
    static RenderPipeline.Snippet onyx$transforms() {
        throw new AssertionError();
    }
}
