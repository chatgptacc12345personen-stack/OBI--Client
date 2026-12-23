package de.onyx.cosmetics.compat;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.OptionalInt;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.util.Identifier;

/** The soft picture of the world behind the glass (LiquidGlass), half as wide and high as the screen. */
public final class Blur {
    private Blur() {}

    /** The texture to draw with. */
    public static final Identifier ID = Identifier.of("obi", "glass_world");

    private static RenderPipeline blurX, blurY;
    private static Framebuffer half, soft;
    private static Picture picture;

    /** Belongs to the framebuffer, so it is never closed on its own. */
    private static final class Picture extends AbstractTexture {
        void show(GpuTexture t) {
            glTexture = t;
        }

        @Override
        public void close() {}
    }

    private static RenderPipeline make(String name, boolean vertical) {
        RenderPipeline.Builder b = RenderPipeline.builder()
            .withLocation(Identifier.of("obi", "pipeline/" + name))
            .withVertexShader(Identifier.of("obi", "core/glass_blur"))
            .withFragmentShader(Identifier.of("obi", "core/glass_blur"))
            .withSampler("InSampler")
            .withCull(false)
            .withDepthWrite(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES);
        return (vertical ? b.withShaderDefine("VERTICAL") : b).build();
    }

    public static boolean works() {
        if (blurX == null) {
            blurX = make("glass_blur_x", false);
            blurY = make("glass_blur_y", true);
        }
        var d = RenderSystem.getDevice();
        return d.precompilePipeline(blurX).isValid() && d.precompilePipeline(blurY).isValid();
    }

    public static void copy(Framebuffer screen) {
        int w = Math.max(1, screen.textureWidth / 2), h = Math.max(1, screen.textureHeight / 2);
        if (soft == null || soft.textureWidth != w || soft.textureHeight != h) {
            free();
            half = new SimpleFramebuffer("OBI glass half", w, h, false);
            soft = new SimpleFramebuffer("OBI glass", w, h, false);
            half.setFilter(FilterMode.LINEAR);
            soft.setFilter(FilterMode.LINEAR);
            if (picture == null) MinecraftClient.getInstance().getTextureManager().registerTexture(ID, picture = new Picture());
            picture.show(soft.getColorAttachment());
        }
        FilterMode was = screen.filterMode;
        screen.setFilter(FilterMode.LINEAR);
        try {
            pass(blurX, screen, half);
            pass(blurY, half, soft);
        } finally {
            screen.setFilter(was);
        }
    }

    private static void pass(RenderPipeline p, Framebuffer from, Framebuffer to) {
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(to.getColorAttachment(), OptionalInt.empty())) {
            pass.setPipeline(p);
            pass.bindSampler("InSampler", from.getColorAttachment());
            pass.setVertexBuffer(0, RenderSystem.getQuadVertexBuffer()); // a draw needs one, the shader does not read it
            pass.draw(0, 3);
        }
    }

    public static void free() {
        if (soft == null) return;
        half.delete();
        soft.delete();
        half = soft = null;
    }

    public static boolean allocated() {
        return soft != null;
    }
}
