package de.onyx.cosmetics.compat;

import de.onyx.cosmetics.Outfit;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.TexturedRenderLayers;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.math.RotationAxis;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 1.21.3 and older: what 1.21.6+ does with "picture in picture" render states (players and models in menus) and a few
 * calls that were renamed. The GUI of these versions draws at once, so everything is drawn right here.
 */
public final class V {
    private V() {}

    /**
     * A picture in picture of 1.21.6+ has its own depth buffer. Here the model draws straight into the screen, whose depth
     * still holds the live 3D scene behind the menus: parts of a turning model ended up behind it and were cut away
     * (1.21.4 loadout sword). Everything before is already drawn, so a clear depth changes nothing else.
     */
    private static void freshDepth() {
        com.mojang.blaze3d.systems.RenderSystem.clear(org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT);
    }

    /** Like DrawContext.addPlayerSkin of 1.21.6+: the model in the box (x1, y1)-(x2, y2), feet 0.1 blocks above its bottom edge. */
    public static void playerSkin(DrawContext g, PlayerEntityModel m, Identifier tex, float scale, float xRot, float yRot, float yPivot, int x1, int y1, int x2, int y2) {
        g.draw();
        freshDepth();
        MatrixStack ms = g.getMatrices();
        ms.push();
        // like the picture-in-picture of 1.21.6+: the box is in screen GUI units, the current pose does not apply
        ms.loadIdentity();
        ms.translate((x1 + x2) / 2f, y2 - 0.1f * scale, 150f);
        ms.scale(scale, scale, scale);
        ms.translate(0f, -1.501f - yPivot, 0f);
        ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(xRot));
        ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-yRot));
        ms.translate(0f, yPivot, 0f);
        ms.scale(1f, 1f, -1f);
        DiffuseLighting.method_34742();
        g.draw(vcp -> {
            m.render(ms, vcp.getBuffer(m.getLayer(tex)), LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV);
            Outfit.figure(m, ms, (net.minecraft.client.render.VertexConsumerProvider.Immediate) vcp);
        });
        g.draw();
        DiffuseLighting.enableGuiDepthLighting();
        ms.pop();
    }

    /**
     * The model bounds of an item like getModelBoundingBox of 1.21.6+: the model's vertices as drawn (moved by -0.5, then turned by its display
     * transformation for FIXED; 1.21.5+ bake the -0.5 into the model) (an OBI mesh by its own vertices).
     */
    public static Box box(net.minecraft.client.render.entity.state.ItemEntityRenderState st) {
        float[] b = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        MatrixStack t = new MatrixStack();
        if (st.model != null) st.model.getTransformation().getTransformation(net.minecraft.item.ModelTransformationMode.FIXED).apply(false, t);
        org.joml.Matrix4f m = t.peek().getPositionMatrix();
        Vector3f v = new Vector3f();
        if (de.onyx.cosmetics.LegacyItems.pick(st.stack, net.minecraft.item.ModelTransformationMode.FIXED, de.onyx.cosmetics.LegacyItems.Use.NONE)
                instanceof de.onyx.cosmetics.LegacyItems.Mesh mm && de.onyx.cosmetics.LegacyItems.mesh(mm.id()) != null) {
            java.util.Set<Vector3f> all = new java.util.HashSet<>();
            de.onyx.cosmetics.LegacyItems.mesh(mm.id()).collectVertices(all);
            for (Vector3f p : all) { v.set(p).sub(0.5f, 0.5f, 0.5f).mulPosition(m); grow(b, v.x, v.y, v.z); }
        } else if (st.model != null) {
            Random random = Random.create(42L);
            for (Direction side : SIDES) {
                random.setSeed(42L);
                for (BakedQuad q : st.model.getQuads(null, side, random)) {
                    int[] d = q.getVertexData();
                    int stride = d.length / 4;
                    for (int k = 0; k < 4; k++) {
                        v.set(Float.intBitsToFloat(d[k * stride]), Float.intBitsToFloat(d[k * stride + 1]), Float.intBitsToFloat(d[k * stride + 2])).sub(0.5f, 0.5f, 0.5f).mulPosition(m);
                        grow(b, v.x, v.y, v.z);
                    }
                }
            }
        }
        // chest, shield and the like draw themselves: one block
        if (b[0] > b[3]) for (int k = 0; k < 8; k++) { v.set((k & 1) - 0.5f, ((k >> 1) & 1) - 0.5f, ((k >> 2) & 1) - 0.5f).mulPosition(m); grow(b, v.x, v.y, v.z); }
        return new Box(b[0], b[1], b[2], b[3], b[4], b[5]);
    }

    private static final Direction[] SIDES = {null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    private static void grow(float[] b, float x, float y, float z) {
        b[0] = Math.min(b[0], x); b[1] = Math.min(b[1], y); b[2] = Math.min(b[2], z);
        b[3] = Math.max(b[3], x); b[4] = Math.max(b[4], y); b[5] = Math.max(b[5], z);
    }

    /** Like DrawContext.addEntity of 1.21.6+ for an item: drawn in the box, turned by rot, moved by offset (both in model space). */
    public static void item(DrawContext g, net.minecraft.client.render.entity.state.ItemEntityRenderState st, float scale, Vector3f offset, Quaternionf rot, Object light, int x1, int y1, int x2, int y2) {
        g.draw();
        freshDepth();
        MatrixStack ms = g.getMatrices();
        ms.push();
        // like the picture-in-picture of 1.21.6+: the box is in screen GUI units, the current pose does not apply
        ms.loadIdentity();
        ms.translate((x1 + x2) / 2f, (y1 + y2) / 2f, 150f);
        ms.scale(scale, scale, -scale);
        ms.translate(offset.x(), offset.y(), offset.z());
        ms.multiply(rot);
        // the item entity draws the item standing on its lower edge, lifted a little (ItemEntityRenderer: -minY + 0.0625 + bob 0.1)
        ms.translate(0f, 0.1625f - (float) box(st).minY, 0f);
        DiffuseLighting.method_34742();
        g.draw(vcp -> MinecraftClient.getInstance().getItemRenderer().renderItem(st.stack, net.minecraft.item.ModelTransformationMode.FIXED, false, ms, vcp,
                LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV, st.model));
        g.draw();
        DiffuseLighting.enableGuiDepthLighting();
        ms.pop();
    }

    /** An item in the menu (Still) around cx, cy in the current pose, turned by rot, moved by offset; a = how visible. */
    public static void still(DrawContext g, net.minecraft.client.render.entity.state.ItemEntityRenderState st, Quaternionf rot, Vector3f offset, float cx, float cy, float scale, float a) {
        g.draw();
        freshDepth();
        MatrixStack ms = g.getMatrices();
        ms.push();
        ms.translate(cx, cy, FAR);
        ms.scale(scale, scale, -scale);
        ms.translate(offset.x(), offset.y(), offset.z());
        ms.multiply(rot);
        DiffuseLighting.method_34742();
        if (a < 1f) RenderSystem.setShaderColor(1f, 1f, 1f, a);
        g.draw(vcp -> MinecraftClient.getInstance().getItemRenderer().renderItem(st.stack, net.minecraft.item.ModelTransformationMode.FIXED, false, ms, a < 1f ? fading(vcp) : vcp,
                LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV, st.model));
        g.draw();
        if (a < 1f) RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        DiffuseLighting.enableGuiDepthLighting();
        ms.pop();
    }

    /** Far behind the texts that follow, in front of nothing: the depth is empty when a model is drawn. */
    private static final float FAR = -5000f;

    /** Blocks are drawn without blending; while they fade they take the layer of the other items. */
    private static VertexConsumerProvider fading(VertexConsumerProvider vcp) {
        return layer -> vcp.getBuffer(layer == TexturedRenderLayers.getEntityCutout() ? TexturedRenderLayers.getItemEntityTranslucentCull() : layer);
    }

    /** Like DrawContext.addEntity of 1.21.6+: somebody in the box, cut off at its edges. */
    public static void entity(DrawContext g, EntityRenderState st, float scale, Vector3f offset, Quaternionf rot, Object light, int x1, int y1, int x2, int y2) {
        g.enableScissor(x1, y1, x2, y2);
        g.draw();
        freshDepth();
        MatrixStack ms = g.getMatrices();
        ms.push();
        ms.loadIdentity();
        ms.translate((x1 + x2) / 2f, (y1 + y2) / 2f, FAR);
        ms.scale(scale, scale, -scale);
        ms.translate(offset.x(), offset.y(), offset.z());
        ms.multiply(rot);
        DiffuseLighting.method_34742();
        g.draw(vcp -> renderer(st).render(st, ms, vcp, LightmapTextureManager.MAX_LIGHT_COORDINATE));
        g.draw();
        DiffuseLighting.enableGuiDepthLighting();
        ms.pop();
        g.disableScissor();
    }

    @SuppressWarnings("unchecked")
    private static EntityRenderer<?, EntityRenderState> renderer(EntityRenderState st) {
        MinecraftClient mc = MinecraftClient.getInstance();
        return (EntityRenderer<?, EntityRenderState>) (EntityRenderer<?, ?>) mc.getEntityRenderDispatcher().getRenderer(mc.player);
    }

    /** Leave the world like the pause menu of this version; the caller opens the next screen. */
    public static void leave(MinecraftClient mc, boolean own) {
        if (mc.world != null) mc.world.disconnect();
        if (own) mc.disconnect(new net.minecraft.client.gui.screen.MessageScreen(net.minecraft.text.Text.translatable("menu.savingLevel")));
        else mc.disconnect();
    }
}
