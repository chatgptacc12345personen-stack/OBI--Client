package de.onyx.cosmetics.compat;

import de.onyx.cosmetics.Outfit;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.RotationAxis;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 1.21.5 and older: what 1.21.6+ does with "picture in picture" render states (players and models in menus) and a few
 * calls that were renamed. The GUI of these versions draws at once, so everything is drawn right here.
 */
public final class V {
    private V() {}

    /** Like DrawContext.addPlayerSkin of 1.21.6+: the model in the box (x1, y1)-(x2, y2), feet 0.1 blocks above its bottom edge. */
    public static void playerSkin(DrawContext g, PlayerEntityModel m, Identifier tex, float scale, float xRot, float yRot, float yPivot, int x1, int y1, int x2, int y2) {
        g.draw();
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
        DiffuseLighting.enableGuiShaderLighting();
        g.draw(vcp -> {
            m.render(ms, vcp.getBuffer(m.getLayer(tex)), LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV);
            Outfit.figure(m, ms, (net.minecraft.client.render.VertexConsumerProvider.Immediate) vcp);
        });
        g.draw();
        DiffuseLighting.enableGuiDepthLighting();
        ms.pop();
    }

    /** The model bounds of an item like ItemRenderState.getModelBoundingBox of 1.21.6+ (special models count as one block). */
    public static Box box(ItemRenderState s) {
        float[] b = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        s.load(v -> {
            b[0] = Math.min(b[0], v.x()); b[1] = Math.min(b[1], v.y()); b[2] = Math.min(b[2], v.z());
            b[3] = Math.max(b[3], v.x()); b[4] = Math.max(b[4], v.y()); b[5] = Math.max(b[5], v.z());
        });
        if (b[0] > b[3]) return new Box(0, 0, 0, 1, 1, 1);
        return new Box(b[0], b[1], b[2], b[3], b[4], b[5]);
    }

    /** Like DrawContext.addEntity of 1.21.6+ for an item: drawn in the box, turned by rot, moved by offset (both in model space). */
    public static void item(DrawContext g, net.minecraft.client.render.entity.state.ItemEntityRenderState st, float scale, Vector3f offset, Quaternionf rot, Object light, int x1, int y1, int x2, int y2) {
        g.draw();
        MatrixStack ms = g.getMatrices();
        ms.push();
        // like the picture-in-picture of 1.21.6+: the box is in screen GUI units, the current pose does not apply
        ms.loadIdentity();
        ms.translate((x1 + x2) / 2f, (y1 + y2) / 2f, 150f);
        ms.scale(scale, scale, -scale);
        ms.translate(offset.x(), offset.y(), offset.z());
        ms.multiply(rot);
        // the item entity draws the item standing on its lower edge, lifted a little (ItemEntityRenderer: -minY + 0.0625 + bob 0.1)
        ms.translate(0f, 0.1625f - (float) box(st.itemRenderState).minY, 0f);
        DiffuseLighting.enableGuiShaderLighting();
        g.draw(vcp -> st.itemRenderState.render(ms, vcp, LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV));
        g.draw();
        DiffuseLighting.enableGuiDepthLighting();
        ms.pop();
    }

    /** Leave the world like the pause menu of this version; the caller opens the next screen. */
    public static void leave(MinecraftClient mc, boolean own) {
        if (mc.world != null) mc.world.disconnect();
        if (own) mc.disconnect(new net.minecraft.client.gui.screen.MessageScreen(net.minecraft.text.Text.translatable("menu.savingLevel")));
        else mc.disconnect();
    }
}
