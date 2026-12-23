package de.onyx.cosmetics.compat;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexFormats;
import org.lwjgl.opengl.GL11;

/**
 * Coloured quads, see-through, both sides (RenderLayer.getDebugQuads of newer versions).
 * 1.16.5: fixed-function GL, so no texture and smooth colours instead of a shader.
 */
public final class QuadLayer {
    private static final RenderLayer QUADS = new RenderLayer("obi_quads", VertexFormats.POSITION_COLOR, GL11.GL_QUADS,
            256, false, true,
            () -> {
                RenderSystem.disableTexture();
                RenderSystem.shadeModel(GL11.GL_SMOOTH);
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
                RenderSystem.shadeModel(GL11.GL_FLAT);
                RenderSystem.enableTexture();
            }) { };

    private QuadLayer() { }

    public static RenderLayer get() { return QUADS; }
}
