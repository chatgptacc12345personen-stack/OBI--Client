package de.onyx.cosmetics;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** You in a menu, turned as the menu likes: the real player with armour and item, or the drawn figure without a world. The player never turns. */
final class LiveFigure {
    private LiveFigure() {}

    /** There is a player of your own to show. */
    static boolean possible() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.level != null && !ObiStage.owning();
    }

    /** You in this place (Kit pixels); turn: -20 = from the front, 157 = your back. */
    static void draw(GuiGraphicsExtractor g, float x, float y, float w, float h, float turn) {
        float cx = x + w / 2f;
        if (possible()) {
            world(g, cx, y + h * 0.54f, h * 0.29f, 180f - turn, x, y, x + w, y + h);
            return;
        }
        ObiActor.Pose p = new ObiActor.Pose();
        p.bodyYaw = turn;
        p.rightArmRoll = 0.06f;
        p.leftArmRoll = -0.06f;
        ObiActor.draw(g, cx * Kit.U, (y + h * 0.87f) * Kit.U, h * 0.29f * Kit.U, p);
    }

    /** The real player around cx, cy, s Kit pixels per block, cut off at the given edges. */
    static void world(GuiGraphicsExtractor g, float cx, float cy, float s, float yaw, float x1, float y1, float x2, float y2) {
        Minecraft mc = Minecraft.getInstance();
        EntityRenderState st = mc.getEntityRenderDispatcher().getRenderer(mc.player).createRenderState(mc.player, 1f);
        st.lightCoords = 0xF000F0;
        st.shadowPieces.clear();
        st.outlineColor = 0;
        if (st instanceof LivingEntityRenderState l) {
            l.bodyRot = yaw;
            l.yRot = 0f;
            l.xRot = 0f;
            l.boundingBoxWidth /= l.scale;
            l.boundingBoxHeight /= l.scale;
            l.scale = 1f;
        }
        // the picture has its middle in the middle of these edges
        float mx = (x1 + x2) / 2f, my = (y1 + y2) / 2f;
        g.entity(st, s * Kit.U, new Vector3f((cx - mx) / s, st.boundingBoxHeight / 2f + (cy - my) / s, 0f), new Quaternionf().rotateZ((float) Math.PI), null,
            Math.round(x1 * Kit.U), Math.round(y1 * Kit.U), Math.round(x2 * Kit.U), Math.round(y2 * Kit.U));
    }
}
