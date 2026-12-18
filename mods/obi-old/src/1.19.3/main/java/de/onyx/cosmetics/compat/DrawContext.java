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
 * 1.19.3 has no DrawContext yet: the GUI draws with a MatrixStack and the static methods of DrawableHelper.
 * This is the part of the DrawContext of 1.20 that OBI uses, on top of one MatrixStack, so the shared GUI code
 * stays the same. Fills and textures are drawn right away; getVertexConsumers() collects until draw().
 */
public final class DrawContext {
    /** fillGradient is protected in DrawableHelper; in 1.19.3 only the variant with a z level is static. */
    private static final class Helper extends DrawableHelper {
        static void gradient(MatrixStack m, int x1, int y1, int x2, int y2, int top, int bottom) { fillGradient(m, x1, y1, x2, y2, top, bottom, 0); }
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

    /** 1.19.3 has no fill with a z level: the matrices are moved to it for this one fill. */
    public void fill(int x1, int y1, int x2, int y2, int z, int color) {
        matrices.push();
        matrices.translate(0, 0, z);
        DrawableHelper.fill(matrices, x1, y1, x2, y2, color);
        matrices.pop();
    }

    /** 1.19.3 fills only with the GUI layer. */
    public void fill(RenderLayer layer, int x1, int y1, int x2, int y2, int color) { DrawableHelper.fill(matrices, x1, y1, x2, y2, color); }

    public void fillGradient(int x1, int y1, int x2, int y2, int top, int bottom) { Helper.gradient(matrices, x1, y1, x2, y2, top, bottom); }

    public void setShaderColor(float r, float g, float b, float a) { RenderSystem.setShaderColor(r, g, b, a); }

    public void enableScissor(int x1, int y1, int x2, int y2) { DrawableHelper.enableScissor(x1, y1, x2, y2); }

    public void disableScissor() { DrawableHelper.disableScissor(); }

    public void drawTexture(Identifier id, int x, int y, int u, int v, int w, int h) {
        RenderSystem.setShaderTexture(0, id);
        DrawableHelper.drawTexture(matrices, x, y, 0, (float) u, (float) v, w, h, 256, 256);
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
        return shadow ? tr.drawWithShadow(matrices, text, (float) x, (float) y, color) : tr.draw(matrices, text, (float) x, (float) y, color);
    }

    public int drawText(TextRenderer tr, OrderedText text, int x, int y, int color, boolean shadow) {
        return shadow ? tr.drawWithShadow(matrices, text, x, y, color) : tr.draw(matrices, text, x, y, color);
    }

    public int drawText(TextRenderer tr, String text, int x, int y, int color, boolean shadow) {
        return shadow ? tr.drawWithShadow(matrices, text, x, y, color) : tr.draw(matrices, text, x, y, color);
    }

    public int drawTextWithShadow(TextRenderer tr, Text text, int x, int y, int color) { return drawText(tr, text, x, y, color, true); }

    public void drawCenteredTextWithShadow(TextRenderer tr, Text text, int x, int y, int color) {
        DrawableHelper.drawCenteredText(matrices, tr, text, x, y, color); // 1.19.3: drawCenteredText draws with shadow
    }
}
