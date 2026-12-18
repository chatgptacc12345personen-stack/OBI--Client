package de.onyx.cosmetics.compat;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Matrix4f;
import org.lwjgl.opengl.GL11;

/**
 * 1.15.2: screens draw without a MatrixStack, DrawableHelper's textures and gradients use only the GL matrix.
 * This is the part of the DrawContext of 1.20 that OBI uses, on one MatrixStack (new for every screen frame,
 * identity on top of the GL matrix), drawing fills, gradients and textures itself with its matrix so that
 * moves and scales of the OBI menus apply. Text goes through compat.FText (fonts per text part).
 */
public final class DrawContext {
    private final MinecraftClient client;
    private final MatrixStack matrices;
    private final VertexConsumerProvider.Immediate vertexConsumers;

    public DrawContext(MinecraftClient client, MatrixStack matrices) {
        this.client = client;
        this.matrices = matrices;
        this.vertexConsumers = client.getBufferBuilders().getEntityVertexConsumers();
    }

    public static DrawContext of(MatrixStack matrices) {
        return new DrawContext(MinecraftClient.getInstance(), matrices);
    }

    public MatrixStack getMatrices() { return matrices; }

    public VertexConsumerProvider.Immediate getVertexConsumers() { return vertexConsumers; }

    public void draw() {
        RenderSystem.disableDepthTest();
        vertexConsumers.draw();
        RenderSystem.enableDepthTest();
    }

    public int getScaledWindowWidth() { return client.getWindow().getScaledWidth(); }

    public int getScaledWindowHeight() { return client.getWindow().getScaledHeight(); }

    private Matrix4f model() { return matrices.peek().getModel(); }

    public void fill(int x1, int y1, int x2, int y2, int color) { DrawableHelper.fill(model(), x1, y1, x2, y2, color); }

    public void fill(int x1, int y1, int x2, int y2, int z, int color) {
        matrices.push();
        matrices.translate(0, 0, z);
        DrawableHelper.fill(model(), x1, y1, x2, y2, color);
        matrices.pop();
    }

    public void fill(RenderLayer layer, int x1, int y1, int x2, int y2, int color) { fill(x1, y1, x2, y2, color); }

    /** Like 1.16's DrawableHelper.fillGradient: top colour above, bottom colour below, with the matrix. */
    public void fillGradient(int x1, int y1, int x2, int y2, int top, int bottom) {
        RenderSystem.disableTexture();
        RenderSystem.enableBlend();
        RenderSystem.disableAlphaTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.shadeModel(GL11.GL_SMOOTH);
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        b.begin(GL11.GL_QUADS, VertexFormats.POSITION_COLOR);
        Matrix4f m = model();
        b.vertex(m, x2, y1, 0).color(top >> 16 & 255, top >> 8 & 255, top & 255, top >>> 24).next();
        b.vertex(m, x1, y1, 0).color(top >> 16 & 255, top >> 8 & 255, top & 255, top >>> 24).next();
        b.vertex(m, x1, y2, 0).color(bottom >> 16 & 255, bottom >> 8 & 255, bottom & 255, bottom >>> 24).next();
        b.vertex(m, x2, y2, 0).color(bottom >> 16 & 255, bottom >> 8 & 255, bottom & 255, bottom >>> 24).next();
        Tessellator.getInstance().draw();
        RenderSystem.shadeModel(GL11.GL_FLAT);
        RenderSystem.disableBlend();
        RenderSystem.enableAlphaTest();
        RenderSystem.enableTexture();
    }

    public void setShaderColor(float r, float g, float b, float a) { RenderSystem.color4f(r, g, b, a); }

    public void enableScissor(int x1, int y1, int x2, int y2) { J.scissor(x1, y1, x2, y2); }

    public void disableScissor() { J.noScissor(); }

    /** A textured rectangle with the matrix (like 1.16's DrawableHelper.drawTexturedQuad). */
    private void quad(int x1, int x2, int y1, int y2, float u1, float u2, float v1, float v2) {
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        b.begin(GL11.GL_QUADS, VertexFormats.POSITION_TEXTURE);
        Matrix4f m = model();
        b.vertex(m, x1, y2, 0).texture(u1, v2).next();
        b.vertex(m, x2, y2, 0).texture(u2, v2).next();
        b.vertex(m, x2, y1, 0).texture(u2, v1).next();
        b.vertex(m, x1, y1, 0).texture(u1, v1).next();
        b.end();
        RenderSystem.enableAlphaTest();
        BufferRenderer.draw(b);
    }

    public void drawTexture(Identifier id, int x, int y, int u, int v, int w, int h) {
        drawTexture(id, x, y, w, h, (float) u, (float) v, w, h, 256, 256);
    }

    public void drawTexture(Identifier id, int x, int y, float u, float v, int w, int h, int texW, int texH) {
        drawTexture(id, x, y, w, h, u, v, w, h, texW, texH);
    }

    public void drawTexture(Identifier id, int x, int y, int w, int h, float u, float v, int regionW, int regionH, int texW, int texH) {
        client.getTextureManager().bindTexture(id);
        quad(x, x + w, y, y + h, u / texW, (u + regionW) / texW, v / texH, (v + regionH) / texH);
    }

    public int drawText(TextRenderer tr, Text text, int x, int y, int color, boolean shadow) {
        return FText.draw(tr, model(), text, x, y, color, shadow);
    }

    public int drawText(TextRenderer tr, String text, int x, int y, int color, boolean shadow) {
        VertexConsumerProvider.Immediate vc = VertexConsumerProvider.immediate(Tessellator.getInstance().getBuffer());
        int end = tr.method_22942(text, x, y, color, shadow, model(), vc, false, 0, 15728880);
        vc.draw();
        return end;
    }

    public int drawTextWithShadow(TextRenderer tr, Text text, int x, int y, int color) { return drawText(tr, text, x, y, color, true); }

    public void drawCenteredTextWithShadow(TextRenderer tr, Text text, int x, int y, int color) {
        drawText(tr, text, x - FText.width(tr, text) / 2, y, color, true);
    }
}
