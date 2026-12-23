package de.onyx.cosmetics;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** You in a menu, turned as the menu likes: the real player with armour and item, or the drawn figure without a world. The player never turns. */
final class LiveFigure {
    private LiveFigure() {}

    /** There is a player of your own to show. */
    static boolean possible() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.player != null && mc.world != null && !ObiStage.owning();
    }

    /** You in this place (Kit pixels); turn: -20 = from the front, 157 = your back. */
    static void draw(DrawContext g, float x, float y, float w, float h, float turn) {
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
    static void world(DrawContext g, float cx, float cy, float s, float yaw, float x1, float y1, float x2, float y2) {
        MinecraftClient mc = MinecraftClient.getInstance();
        // the picture has its middle in the middle of these edges
        float mx = (x1 + x2) / 2f, my = (y1 + y2) / 2f;
        de.onyx.cosmetics.compat.V.player(g, mc.player, s * Kit.U / mc.player.getScale(), new Vector3f((cx - mx) / s, mc.player.getHeight() / mc.player.getScale() / 2f + (cy - my) / s, 0f).mul(mc.player.getScale()), new Quaternionf().rotateZ((float) Math.PI), yaw,
            Math.round(x1 * Kit.U), Math.round(y1 * Kit.U), Math.round(x2 * Kit.U), Math.round(y2 * Kit.U));
    }
}
