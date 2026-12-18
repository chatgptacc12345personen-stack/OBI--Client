package de.onyx.cosmetics.compat;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * 1.19.4 has no DrawContext yet: the GUI draws with a MatrixStack and the static methods of DrawableHelper.
 * This is the part of the DrawContext of 1.20 that OBI uses, on top of one MatrixStack, so the shared GUI code
 * stays the same. Fills and textures are drawn right away; getVertexConsumers() collects until draw().
 */
public final class DrawContext {
    /** fillGradient is protected in DrawableHelper. */
    private static final class Helper extends DrawableHelper {
        static void gradient(MatrixStack m, int x1, int y1, int x2, int y2, int top, int bottom) { fillGradient(m, x1, y1, x2, y2, top, bottom); }
    }

    private final MinecraftClient client;
    private final MatrixStack matrices;
    private final VertexConsumerProvider.Immediate vertexConsumers;

    public DrawContext(MinecraftClient client, MatrixStack matrices) {
        this.client = client;
        this.matrices = matrices;
        this.vertexConsumers = client.getBufferBuilders().getEntityVertexConsumers();
    }

    /** The context for the matrices Minecraft hands to a screen or widget. */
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

    public void fill(int x1, int y1, int x2, int y2, int color) { DrawableHelper.fill(matrices, x1, y1, x2, y2, color); }

    public void fill(int x1, int y1, int x2, int y2, int z, int color) { DrawableHelper.fill(matrices, x1, y1, x2, y2, z, color); }

    /** 1.19.4 fills only with the GUI layer. */
    public void fill(RenderLayer layer, int x1, int y1, int x2, int y2, int color) { DrawableHelper.fill(matrices, x1, y1, x2, y2, color); }

    public void fillGradient(int x1, int y1, int x2, int y2, int top, int bottom) { Helper.gradient(matrices, x1, y1, x2, y2, top, bottom); }

    public void setShaderColor(float r, float g, float b, float a) { RenderSystem.setShaderColor(r, g, b, a); }

    public void enableScissor(int x1, int y1, int x2, int y2) { DrawableHelper.enableScissor(x1, y1, x2, y2); }

    public void disableScissor() { DrawableHelper.disableScissor(); }

    public void drawTexture(Identifier id, int x, int y, int u, int v, int w, int h) {
        RenderSystem.setShaderTexture(0, id);
        DrawableHelper.drawTexture(matrices, x, y, u, v, w, h);
    }

    public void drawTexture(Identifier id, int x, int y, float u, float v, int w, int h, int texW, int texH) {
        RenderSystem.setShaderTexture(0, id);
        DrawableHelper.drawTexture(matrices, x, y, u, v, w, h, texW, texH);
    }

    public void drawTexture(Identifier id, int x, int y, int w, int h, float u, float v, int regionW, int regionH, int texW, int texH) {
        RenderSystem.setShaderTexture(0, id);
        DrawableHelper.drawTexture(matrices, x, y, w, h, u, v, regionW, regionH, texW, texH);
    }

    public int drawText(TextRenderer tr, Text text, int x, int y, int color, boolean shadow) {
        return shadow ? tr.drawWithShadow(matrices, text, x, y, color) : tr.draw(matrices, text, x, y, color);
    }

    public int drawText(TextRenderer tr, OrderedText text, int x, int y, int color, boolean shadow) {
        return shadow ? tr.drawWithShadow(matrices, text, x, y, color) : tr.draw(matrices, text, x, y, color);
    }

    public int drawText(TextRenderer tr, String text, int x, int y, int color, boolean shadow) {
        return shadow ? tr.drawWithShadow(matrices, text, x, y, color) : tr.draw(matrices, text, x, y, color);
    }

    public int drawTextWithShadow(TextRenderer tr, Text text, int x, int y, int color) { return drawText(tr, text, x, y, color, true); }

    public void drawCenteredTextWithShadow(TextRenderer tr, Text text, int x, int y, int color) {
        DrawableHelper.drawCenteredTextWithShadow(matrices, tr, text, x, y, color);
    }
}
