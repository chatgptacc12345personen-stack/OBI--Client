package de.onyx.cosmetics.compat;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;

/** The 2D matrix calls of 1.21.6+ (Matrix3x2fStack) on the GUI MatrixStack of 1.21.5 and older. */
public final class M2 {
    public final MatrixStack stack;
    private M2(MatrixStack stack) { this.stack = stack; }
    public static M2 of(DrawContext g) { return new M2(g.getMatrices()); }
    public MatrixStack.Entry peek() { return stack.peek(); }
    public M2 pushMatrix() { stack.push(); return this; }
    public M2 popMatrix() { stack.pop(); return this; }
    public M2 translate(float x, float y) { stack.translate(x, y, 0f); return this; }
    public M2 scale(float x, float y) { stack.scale(x, y, 1f); return this; }
    public M2 scale(float s) { stack.scale(s, s, 1f); return this; }
    public M2 rotate(float radians) { stack.multiply(RotationAxis.POSITIVE_Z.rotation(radians)); return this; }
}
