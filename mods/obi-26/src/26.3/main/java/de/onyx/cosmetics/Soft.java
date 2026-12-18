package de.onyx.cosmetics;

import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.renderpearl.api.GpuFormat;
import de.onyx.cosmetics.mixin.DrawContextAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;

/**
 * Smooth shapes for the OBI menus, drawn by a small shader (assets/obi/shaders/core): rounded rectangles
 * with colour gradients, thin rings, soft shadows and glows, rounded pictures, and the living light behind
 * the lobby. Coordinates are GUI units, edges are exact to the screen pixel at every GUI scale. One quad each.
 */
public final class Soft {
    private Soft() {}

    private static RenderPipeline shape, picture, lobby;
    private static VertexFormat format;
    private static Boolean usable;

    private static RenderPipeline make(String name, boolean tex) {
        if (format == null) {
            format = VertexFormat.builder(0).addAttribute("Position", GpuFormat.RGB32_FLOAT).addAttribute("Color", GpuFormat.RGBA8_UNORM)
                .addAttribute("UV0", GpuFormat.RG32_FLOAT).addAttribute("UV1", GpuFormat.RG16_SINT).addAttribute("UV2", GpuFormat.RG16_SINT)
                .addAttribute("Normal", GpuFormat.RGBA8_SNORM).addAttribute("LineWidth", GpuFormat.R32_FLOAT).build();
        }
        RenderPipeline.Builder b = RenderPipeline.builder().withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.PROJECTION).withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withLocation(Identifier.fromNamespaceAndPath("obi", "pipeline/" + name))
            .withVertexShader(Identifier.fromNamespaceAndPath("obi", "core/soft"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("obi", "core/" + name))
            .withColorTargetState(new com.mojang.renderpearl.api.pipeline.ColorTargetState(BlendFunction.TRANSLUCENT))
            .withCull(false)
            .withDepthStencilState(java.util.Optional.empty())
            .withVertexBinding(0, format).withPrimitiveTopology(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS);
        if (tex) b.withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.SAMPLER0);
        return b.build();
    }

    /** Without the mod's resources (no shader files) nothing is drawn rather than the game failing. */
    static boolean usable() {
        if (usable == null) {
            var rm = Minecraft.getInstance().getResourceManager();
            usable = rm.getResource(Identifier.fromNamespaceAndPath("obi", "shaders/core/soft.fsh")).isPresent() && rm.getResource(Identifier.fromNamespaceAndPath("obi", "shaders/core/soft.vsh")).isPresent();
            if (!usable) OnyxCosmetics.LOG.warn("OBI: menu shaders are missing");
        }
        return usable;
    }

    private record Quad(RenderPipeline pipeline, TextureSetup textureSetup, Matrix3x2f pose, int x0, int y0, int x1, int y1, int pad,
                        float radius, int blur, int ring, int extra, float u0, float v0, float u1, float v1,
                        int tl, int tr, int br, int bl, ScreenRectangle bounds, ScreenRectangle clip) implements GuiElementRenderState {
        @Override
        public ScreenRectangle scissorArea() {
            return clip;
        }

        private void at(VertexConsumer vc, int x, int y, float u, float v, int color) {
            vc.addVertexWith2DPose(pose, x, y).setColor(color).setUv(u, v).setUv1(2 * x - x0 - x1, 2 * y - y0 - y1).setUv2(x1 - x0, y1 - y0)
                .setNormal((blur + 0.1f) / 127f, (ring + 0.1f) / 127f, (extra + 0.1f) / 127f).setLineWidth(radius);
        }

        @Override
        public void buildVertices(VertexConsumer vc) {
            at(vc, x0 - pad, y0 - pad, u0, v0, tl);
            at(vc, x0 - pad, y1 + pad, u0, v1, bl);
            at(vc, x1 + pad, y1 + pad, u1, v1, br);
            at(vc, x1 + pad, y0 - pad, u1, v0, tr);
        }
    }

    static float sf() {
        return (float) Minecraft.getInstance().getWindow().getGuiScale();
    }

    private static void add(GuiGraphicsExtractor g, RenderPipeline p, TextureSetup tex, float x, float y, float w, float h, int pad, float radiusPx, int blur, int ring, int extra,
                            float u0, float v0, float u1, float v1, int tl, int tr, int br, int bl) {
        float s = sf();
        int x0 = Math.round(x * s), y0 = Math.round(y * s), x1 = Math.round((x + w) * s), y1 = Math.round((y + h) * s);
        if (x1 <= x0 || y1 <= y0 || !usable()) return;
        if (((tl | tr | br | bl) >>> 24) == 0) return;
        Matrix3x2f pose = new Matrix3x2f(g.pose()).scale(1f / s, 1f / s);
        ScreenRectangle r = new ScreenRectangle(x0 - pad, y0 - pad, x1 - x0 + 2 * pad, y1 - y0 + 2 * pad).transformMaxBounds(pose);
        ScreenRectangle clip = g.scissorStack.peek();
        if (clip != null) r = clip.intersection(r);
        if (r == null) return;
        ((DrawContextAccessor) g).obi$state().addGuiElement(new Quad(p, tex, pose, x0, y0, x1, y1, pad, radiusPx, blur, ring, extra, u0, v0, u1, v1, tl, tr, br, bl, r, clip));
    }

    private static RenderPipeline shape() {
        if (shape == null) shape = make("soft", false);
        return shape;
    }

    static int mix(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int r = 0;
        for (int s = 0; s < 32; s += 8) {
            int ca = (a >>> s) & 255, cb = (b >>> s) & 255;
            r |= Math.round(ca + (cb - ca) * t) << s;
        }
        return r;
    }

    private static void plain(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int ring, int tl, int tr, int br, int bl) {
        add(g, shape(), TextureSetup.noTexture(), x, y, w, h, 1, r * sf(), 0, ring, 0, 0, 0, 1, 1, tl, tr, br, bl);
    }

    static void fill(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int argb) {
        plain(g, x, y, w, h, r, 0, argb, argb, argb, argb);
    }

    /** Colour from top to bottom. */
    static void fillV(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int top, int bottom) {
        plain(g, x, y, w, h, r, 0, top, top, bottom, bottom);
    }

    /** Colour from left to right. */
    static void fillH(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int left, int right) {
        plain(g, x, y, w, h, r, 0, left, right, right, left);
    }

    /** Colour from the top left to the bottom right corner. */
    static void fillD(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int tl, int mid, int br) {
        plain(g, x, y, w, h, r, 0, tl, mid, br, mid);
    }

    /** A thin line along the inside of the shape; px = width in screen pixels. */
    static void ring(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int px, int top, int bottom) {
        plain(g, x, y, w, h, r, Math.max(1, px), top, top, bottom, bottom);
    }

    /** Soft light or shadow in the form of the shape; blur in GUI units. */
    static void glow(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float blur, int argb) {
        int b = Math.max(1, Math.min(120, Math.round(blur * sf())));
        add(g, shape(), TextureSetup.noTexture(), x, y, w, h, b + 1, r * sf(), b, 0, 0, 0, 0, 1, 1, argb, argb, argb, argb);
    }

    /** A picture (or a part of it, u/v 0..1) cut to a rounded shape. */
    static void image(GuiGraphicsExtractor g, Identifier id, float x, float y, float w, float h, float r, float u0, float v0, float u1, float v1, boolean smooth, int argb) {
        if (picture == null) picture = make("soft_tex", true);
        AbstractTexture t = Minecraft.getInstance().getTextureManager().getTexture(id);
        if (t == null) return;
        TextureSetup ts = TextureSetup.singleTexture(t.getTextureView(), RenderSystem.getSamplerCache().getClampToEdge(smooth ? FilterMode.LINEAR : FilterMode.NEAREST));
        add(g, picture, ts, x, y, w, h, 0, r * sf(), 0, 0, 0, u0, v0, u1, v1, argb, argb, argb, argb);
    }

    /** A picture covering the shape (cropped, never stretched); zoom 1 = exactly covering. */
    static void cover(GuiGraphicsExtractor g, Identifier id, int tw, int th, float x, float y, float w, float h, float r, float zoom, int argb) {
        float k = Math.max(w / tw, h / th) * zoom, du = w / (tw * k), dv = h / (th * k);
        image(g, id, x, y, w, h, r, 0.5f - du / 2f, 0.5f - dv / 2f, 0.5f + du / 2f, 0.5f + dv / 2f, true, argb);
    }

    /** A menu icon (assets/obi/textures/gui/icon), tinted. */
    static void icon(GuiGraphicsExtractor g, String name, float x, float y, float size, int argb) {
        image(g, Identifier.fromNamespaceAndPath("obi", "textures/gui/icon/" + name + ".png"), x, y, size, size, 0f, 0f, 0f, 1f, 1f, true, argb);
    }

    /** The living light of a design over the whole screen; seconds = its clock, a = strength. */
    static void lobby(GuiGraphicsExtractor g, int w, int h, int design, float seconds, int rgb, float a) {
        if (lobby == null) lobby = make("lobby", false);
        int c = Glass.alpha(0xFF000000 | rgb, a);
        add(g, lobby, TextureSetup.noTexture(), 0, 0, w, h, 0, seconds, 0, 0, design, 0, 0, 1, 1, c, c, c, c);
    }
}
