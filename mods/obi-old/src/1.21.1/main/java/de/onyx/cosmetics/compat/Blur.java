package de.onyx.cosmetics.compat;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.util.Identifier;
import org.lwjgl.opengl.GL11;

/** The soft picture of the world behind the glass (LiquidGlass), half as wide and high as the screen. */
public final class Blur {
    private Blur() {}

    /** The texture to draw with. */
    public static final Identifier ID = Identifier.of("obi", "glass_world");

    private static final String X = "obi_glass_blur_x", Y = "obi_glass_blur_y";
    private static Framebuffer half, soft;
    private static Picture picture;

    /** Belongs to the framebuffer, so it is never closed on its own. */
    private static final class Picture extends AbstractTexture {
        void show(int id) {
            glId = id;
        }

        /** Asked for by 1.21.3 and older. */
        public void load(net.minecraft.resource.ResourceManager files) {}

        @Override
        public void clearGlId() {}

        @Override
        public void close() {}
    }

    public static boolean works() {
        return Programs.get(X) != null && Programs.get(Y) != null;
    }

    public static void copy(Framebuffer screen) {
        int w = Math.max(1, screen.textureWidth / 2), h = Math.max(1, screen.textureHeight / 2);
        if (soft == null || soft.textureWidth != w || soft.textureHeight != h) {
            free();
            half = new SimpleFramebuffer(w, h, false, MinecraftClient.IS_SYSTEM_MAC);
            soft = new SimpleFramebuffer(w, h, false, MinecraftClient.IS_SYSTEM_MAC);
            half.setTexFilter(GL11.GL_LINEAR);
            soft.setTexFilter(GL11.GL_LINEAR);
            if (picture == null) MinecraftClient.getInstance().getTextureManager().registerTexture(ID, picture = new Picture());
            picture.show(soft.getColorAttachment());
        }
        int was = screen.texFilter;
        screen.setTexFilter(GL11.GL_LINEAR);
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        try {
            pass(X, screen, half);
            pass(Y, half, soft);
        } finally {
            screen.setTexFilter(was);
            screen.beginWrite(true);
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.enableDepthTest();
        }
    }

    private static void pass(String name, Framebuffer from, Framebuffer to) {
        to.beginWrite(true);
        ShaderProgram p = Programs.get(name);
        p.addSampler("InSampler", from.getColorAttachment());
        RenderSystem.setShader(() -> p);
        // three corners are drawn, the shader does not read where they are
        BufferBuilder b = Tessellator.getInstance().begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION);
        for (int i = 0; i < 3; i++) b.vertex(0f, 0f, 0f);
        BufferRenderer.drawWithGlobalProgram(b.end());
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
