package de.onyx.cosmetics.compat;

import java.nio.FloatBuffer;
import net.minecraft.util.math.Quaternion;

/**
 * Before 1.19.3 Minecraft has its own math types (Matrix4f, Matrix3f, Quaternion in net.minecraft.util.math); OBI computes
 * with JOML (brought along in the jar) and converts where its numbers meet Minecraft's. Both store matrices column-major.
 */
public final class J {
    /** Direct memory: JOML reads and writes buffers through their native address (a heap buffer crashes the game). */
    private static final ThreadLocal<FloatBuffer> BUF = ThreadLocal.withInitial(() ->
            java.nio.ByteBuffer.allocateDirect(16 * Float.BYTES).order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer());

    private J() { }

    public static org.joml.Matrix4f of(net.minecraft.util.math.Matrix4f m) {
        FloatBuffer b = BUF.get();
        b.clear();
        m.writeColumnMajor(b);
        return new org.joml.Matrix4f().set(0, b);
    }

    public static org.joml.Matrix3f of(net.minecraft.util.math.Matrix3f m) {
        FloatBuffer b = BUF.get();
        b.clear();
        m.writeColumnMajor(b);
        return new org.joml.Matrix3f().set(0, b);
    }

    public static net.minecraft.util.math.Matrix4f mc(org.joml.Matrix4fc m) {
        FloatBuffer b = BUF.get();
        b.clear();
        m.get(0, b);
        net.minecraft.util.math.Matrix4f out = new net.minecraft.util.math.Matrix4f();
        out.readColumnMajor(b);
        return out;
    }

    public static Quaternion q(org.joml.Quaternionfc q) { return new Quaternion(q.x(), q.y(), q.z(), q.w()); }

    public static org.joml.Quaternionf of(Quaternion q) { return new org.joml.Quaternionf(q.getX(), q.getY(), q.getZ(), q.getW()); }

    /** DrawableHelper.enableScissor of 1.19.1+ (1.19 has none): GUI coordinates to window pixels, origin at the bottom. */
    public static void scissor(int x1, int y1, int x2, int y2) {
        net.minecraft.client.util.Window w = net.minecraft.client.MinecraftClient.getInstance().getWindow();
        double s = w.getScaleFactor();
        com.mojang.blaze3d.systems.RenderSystem.enableScissor((int) (x1 * s), (int) (w.getFramebufferHeight() - y2 * s),
                Math.max(0, (int) ((x2 - x1) * s)), Math.max(0, (int) ((y2 - y1) * s)));
    }

    /** The inverse turn of a unit quaternion, as a new one. */
    public static Quaternion conjugate(Quaternion q) {
        Quaternion c = q.copy();
        c.conjugate();
        return c;
    }
}
