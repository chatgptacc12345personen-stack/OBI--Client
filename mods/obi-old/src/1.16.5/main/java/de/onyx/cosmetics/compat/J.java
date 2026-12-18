package de.onyx.cosmetics.compat;

import net.minecraft.util.math.Quaternion;

/**
 * Before 1.19.3 Minecraft has its own math types (Matrix4f, Matrix3f, Quaternion in net.minecraft.util.math); OBI computes
 * with JOML (brought along in the jar) and converts where its numbers meet Minecraft's.
 * 1.16.5: Minecraft's matrices cannot read or write column-major buffers yet; their fields (aRC = row R, column C) are
 * opened by the access widener and copied directly.
 */
public final class J {
    private J() { }

    public static org.joml.Matrix4f of(net.minecraft.util.math.Matrix4f m) {
        return new org.joml.Matrix4f(m.a00, m.a10, m.a20, m.a30, m.a01, m.a11, m.a21, m.a31, m.a02, m.a12, m.a22, m.a32, m.a03, m.a13, m.a23, m.a33);
    }

    public static org.joml.Matrix3f of(net.minecraft.util.math.Matrix3f m) {
        return new org.joml.Matrix3f(m.a00, m.a10, m.a20, m.a01, m.a11, m.a21, m.a02, m.a12, m.a22);
    }

    public static net.minecraft.util.math.Matrix4f mc(org.joml.Matrix4fc m) {
        net.minecraft.util.math.Matrix4f out = new net.minecraft.util.math.Matrix4f();
        out.a00 = m.m00();
        out.a01 = m.m10();
        out.a02 = m.m20();
        out.a03 = m.m30();
        out.a10 = m.m01();
        out.a11 = m.m11();
        out.a12 = m.m21();
        out.a13 = m.m31();
        out.a20 = m.m02();
        out.a21 = m.m12();
        out.a22 = m.m22();
        out.a23 = m.m32();
        out.a30 = m.m03();
        out.a31 = m.m13();
        out.a32 = m.m23();
        out.a33 = m.m33();
        return out;
    }

    public static Quaternion q(org.joml.Quaternionfc q) { return new Quaternion(q.x(), q.y(), q.z(), q.w()); }

    public static org.joml.Quaternionf of(Quaternion q) { return new org.joml.Quaternionf(q.getX(), q.getY(), q.getZ(), q.getW()); }

    /** DrawableHelper.enableScissor of 1.19.1+: GUI coordinates to window pixels, origin at the bottom. 1.16.x: plain GL scissor. */
    public static void scissor(int x1, int y1, int x2, int y2) {
        net.minecraft.client.util.Window w = net.minecraft.client.MinecraftClient.getInstance().getWindow();
        double s = w.getScaleFactor();
        // plain GL for both switching on and off (RenderSystem has scissor calls only from 1.16.4; mixing the two
        // left the scissor on, because GlStateManager remembers its own state)
        org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_SCISSOR_TEST);
        org.lwjgl.opengl.GL11.glScissor((int) (x1 * s), (int) (w.getFramebufferHeight() - y2 * s),
                Math.max(0, (int) ((x2 - x1) * s)), Math.max(0, (int) ((y2 - y1) * s)));
    }

    public static void noScissor() {
        org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_SCISSOR_TEST);
    }

    /**
     * 1.16.5: OBI's sky layers end with Minecraft's default GL state (no blending, depth writes on). Vanilla's
     * renderSky goes on with its own state, so it is set back: before sun and moon additive blending, textures,
     * no depth writes; after the celestial pass no blending, alpha test and fog, still no depth writes.
     */
    public static void skyBack() {
        com.mojang.blaze3d.systems.RenderSystem.enableTexture();
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        com.mojang.blaze3d.systems.RenderSystem.blendFuncSeparate(com.mojang.blaze3d.platform.GlStateManager.SrcFactor.SRC_ALPHA,
                com.mojang.blaze3d.platform.GlStateManager.DstFactor.ONE, com.mojang.blaze3d.platform.GlStateManager.SrcFactor.ONE,
                com.mojang.blaze3d.platform.GlStateManager.DstFactor.ZERO);
        com.mojang.blaze3d.systems.RenderSystem.disableAlphaTest();
        com.mojang.blaze3d.systems.RenderSystem.disableFog();
        com.mojang.blaze3d.systems.RenderSystem.depthMask(false);
        com.mojang.blaze3d.systems.RenderSystem.shadeModel(org.lwjgl.opengl.GL11.GL_FLAT);
    }

    public static void skyFront() {
        com.mojang.blaze3d.systems.RenderSystem.disableTexture();
        com.mojang.blaze3d.systems.RenderSystem.disableBlend();
        com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
        com.mojang.blaze3d.systems.RenderSystem.enableAlphaTest();
        com.mojang.blaze3d.systems.RenderSystem.enableFog();
        com.mojang.blaze3d.systems.RenderSystem.depthMask(false);
        com.mojang.blaze3d.systems.RenderSystem.shadeModel(org.lwjgl.opengl.GL11.GL_FLAT);
    }

    /** The inverse turn of a unit quaternion, as a new one. */
    public static Quaternion conjugate(Quaternion q) {
        Quaternion c = q.copy();
        c.conjugate();
        return c;
    }
}
