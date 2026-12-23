package de.onyx.cosmetics.compat;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;

/** Up to 1.21.5 a window draws its slots 100 further in front; what waits for the items has to keep that depth. */
public final class SlotDepth {
    private SlotDepth() {}

    /** The same drawing later, in the depth of now. */
    public static Runnable keep(DrawContext g, Runnable draw) {
        float z = g.getMatrices().peek().getPositionMatrix().m32();
        return () -> {
            MatrixStack m = g.getMatrices();
            m.push();
            m.translate(0f, 0f, z - m.peek().getPositionMatrix().m32());
            draw.run();
            m.pop();
        };
    }
}
