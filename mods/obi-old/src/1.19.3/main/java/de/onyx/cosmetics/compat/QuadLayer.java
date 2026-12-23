package de.onyx.cosmetics.compat;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;

/**
 * 1.19.3 has no RenderLayer.getDebugQuads(): the same layer (coloured quads, see-through, both sides) built with
 * the public RenderLayer constructor and its own setup and clear steps.
 */
public final class QuadLayer {
    private static final RenderLayer QUADS = new RenderLayer("obi_quads", VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS,
            256, false, true,
            () -> {
                RenderSystem.setShader(GameRenderer::getPositionColorProgram);
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                RenderSystem.disableCull();
                RenderSystem.enableDepthTest(); // or wings show through the body
                RenderSystem.depthFunc(515);
            },
            () -> {
                RenderSystem.disableDepthTest();
                RenderSystem.enableCull();
                RenderSystem.disableBlend();
            }) { };

    private QuadLayer() { }

    public static RenderLayer get() { return QUADS; }
}
