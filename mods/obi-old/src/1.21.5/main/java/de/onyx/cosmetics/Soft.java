package de.onyx.cosmetics;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import de.onyx.cosmetics.mixin.RenderPipelinesAccessor;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.Identifier;
import net.minecraft.util.TriState;
import org.joml.Matrix4f;

/**
 * Smooth shapes for the OBI menus, drawn by a small shader (assets/obi/shaders/core): rounded rectangles
 * with colour gradients, thin rings, soft shadows and glows, rounded pictures, and the living light behind
 * the lobby. Coordinates are GUI units, edges are exact to the screen pixel at every GUI scale. One quad each.
 * 1.21.5: the GUI draws at once (no render state yet), so every quad goes through a RenderLayer right away;
 * the scissor of the DrawContext applies by itself.
 */
public final class Soft {
    private Soft() {}

    private static RenderPipeline shape, picture, lobby;
    private static VertexFormat format;
    private static Boolean usable;
    private static final Map<String, RenderLayer> LAYERS = new HashMap<>();

    private static RenderPipeline make(String name, boolean tex) {
        if (format == null) {
            format = VertexFormat.builder().add("Position", VertexFormatElement.POSITION).add("Color", VertexFormatElement.COLOR)
                .add("UV0", VertexFormatElement.UV0).add("UV1", VertexFormatElement.UV1).add("UV2", VertexFormatElement.UV2)
                .add("Normal", VertexFormatElement.NORMAL).padding(1).build();
        }
        RenderPipeline.Builder b = RenderPipeline.builder(RenderPipelinesAccessor.onyx$transforms())
            .withLocation(Identifier.of("obi", "pipeline/" + name))
            .withVertexShader(Identifier.of("obi", "core/soft"))
            .withFragmentShader(Identifier.of("obi", "core/" + name))
            .withBlend(BlendFunction.TRANSLUCENT)
            .withCull(false)
            .withDepthWrite(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withVertexFormat(format, VertexFormat.DrawMode.QUADS);
        if (tex) b.withSampler("Sampler0");
        return b.build();
    }

    /** Without the mod's resources (no shader files) nothing is drawn rather than the game failing. */
    static boolean usable() {
        if (usable == null) {
            var rm = MinecraftClient.getInstance().getResourceManager();
            usable = rm.getResource(Identifier.of("obi", "shaders/core/soft.fsh")).isPresent() && rm.getResource(Identifier.of("obi", "shaders/core/soft.vsh")).isPresent();
            if (!usable) OnyxCosmetics.LOG.warn("OBI: menu shaders are missing");
        }
        return usable;
    }

    private static RenderLayer layer(RenderPipeline p, Identifier tex, boolean smooth) {
        String key = p.getLocation() + "|" + tex + "|" + smooth;
        return LAYERS.computeIfAbsent(key, k -> {
            var params = RenderLayer.MultiPhaseParameters.builder();
            if (tex != null) params.texture(new RenderPhase.Texture(tex, smooth ? TriState.TRUE : TriState.FALSE, false));
            return RenderLayer.of("obi_" + p.getLocation().getPath().replace('/', '_'), 1536, p, params.build(false));
        });
    }

    static float sf() {
        return (float) MinecraftClient.getInstance().getWindow().getScaleFactor();
    }

    private static void add(DrawContext g, RenderPipeline p, Identifier tex, boolean smooth, float x, float y, float w, float h, int pad, float radiusPx, int blur, int ring, int extra,
                            float u0, float v0, float u1, float v1, int tl, int tr, int br, int bl) {
        float s = sf();
        int x0 = Math.round(x * s), y0 = Math.round(y * s), x1 = Math.round((x + w) * s), y1 = Math.round((y + h) * s);
        if (x1 <= x0 || y1 <= y0 || !usable()) return;
        if (((tl | tr | br | bl) >>> 24) == 0) return;
        Matrix4f pose = new Matrix4f(g.getMatrices().peek().getPositionMatrix()).scale(1f / s, 1f / s, 1f);
        RenderLayer layer = layer(p, tex, smooth);
        // whatever was drawn before lies below: draw it first, and this quad right away
        g.draw();
        g.draw(vcp -> {
            VertexConsumer vc = vcp.getBuffer(layer);
            at(vc, pose, x0 - pad, y0 - pad, u0, v0, tl, x0, y0, x1, y1, radiusPx, blur, ring, extra);
            at(vc, pose, x0 - pad, y1 + pad, u0, v1, bl, x0, y0, x1, y1, radiusPx, blur, ring, extra);
            at(vc, pose, x1 + pad, y1 + pad, u1, v1, br, x0, y0, x1, y1, radiusPx, blur, ring, extra);
            at(vc, pose, x1 + pad, y0 - pad, u1, v0, tr, x0, y0, x1, y1, radiusPx, blur, ring, extra);
        });
        g.draw();
    }

    private static void at(VertexConsumer vc, Matrix4f m, int x, int y, float u, float v, int color, int x0, int y0, int x1, int y1, float radius, int blur, int ring, int extra) {
        // the corner radius travels as the depth of the corner: the shader (1.21.5 soft.vsh) takes it out again
        float px = m.m00() * x + m.m10() * y + m.m30(), py = m.m01() * x + m.m11() * y + m.m31();
        vc.vertex(px, py, radius).color(color).texture(u, v).overlay(2 * x - x0 - x1, 2 * y - y0 - y1).light(x1 - x0, y1 - y0)
            .normal((blur + 0.1f) / 127f, (ring + 0.1f) / 127f, (extra + 0.1f) / 127f);
    }

    private static RenderPipeline shape() {
        if (shape == null) shape = make("soft", false);
        return shape;
    }

    private static RenderPipeline glass;

    /** Do the shaders work? Compiled once, then a look into Minecraft's cache. */
    static boolean works(boolean withGlass) {
        if (withGlass && glass == null) glass = make("glass", true);
        return com.mojang.blaze3d.systems.RenderSystem.getDevice().precompilePipeline(withGlass ? glass : shape()).isValid();
    }

    /** A pane of LiquidGlass: rim and unit see glass.fsh, sw x sh = pixels of the screen. */
    static void glass(DrawContext g, Identifier world, float x, float y, float w, float h, float radiusPx, int rim, int unit, int sw, int sh, int top, int bottom) {
        add(g, glass, world, true, x, y, w, h, 1, radiusPx, rim, unit, 0, sw, sh, sw, sh, top, top, bottom, bottom);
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

    private static void plain(DrawContext g, float x, float y, float w, float h, float r, int ring, int tl, int tr, int br, int bl) {
        add(g, shape(), null, false, x, y, w, h, 1, r * sf(), 0, ring, 0, 0, 0, 1, 1, tl, tr, br, bl);
    }

    static void fill(DrawContext g, float x, float y, float w, float h, float r, int argb) {
        plain(g, x, y, w, h, r, 0, argb, argb, argb, argb);
    }

    /** Colour from top to bottom. */
    static void fillV(DrawContext g, float x, float y, float w, float h, float r, int top, int bottom) {
        plain(g, x, y, w, h, r, 0, top, top, bottom, bottom);
    }

    /** Colour from left to right. */
    static void fillH(DrawContext g, float x, float y, float w, float h, float r, int left, int right) {
        plain(g, x, y, w, h, r, 0, left, right, right, left);
    }

    /** Colour from the top left to the bottom right corner. */
    static void fillD(DrawContext g, float x, float y, float w, float h, float r, int tl, int mid, int br) {
        plain(g, x, y, w, h, r, 0, tl, mid, br, mid);
    }

    /** A thin line along the inside of the shape; px = width in screen pixels. */
    static void ring(DrawContext g, float x, float y, float w, float h, float r, int px, int top, int bottom) {
        plain(g, x, y, w, h, r, Math.max(1, px), top, top, bottom, bottom);
    }

    /** Soft light or shadow in the form of the shape; blur in GUI units. */
    static void glow(DrawContext g, float x, float y, float w, float h, float r, float blur, int argb) {
        int b = Math.max(1, Math.min(120, Math.round(blur * sf())));
        add(g, shape(), null, false, x, y, w, h, b + 1, r * sf(), b, 0, 0, 0, 0, 1, 1, argb, argb, argb, argb);
    }

    /** A picture (or a part of it, u/v 0..1) cut to a rounded shape. */
    static void image(DrawContext g, Identifier id, float x, float y, float w, float h, float r, float u0, float v0, float u1, float v1, boolean smooth, int argb) {
        if (picture == null) picture = make("soft_tex", true);
        add(g, picture, id, smooth, x, y, w, h, 0, r * sf(), 0, 0, 0, u0, v0, u1, v1, argb, argb, argb, argb);
    }

    /** A picture covering the shape (cropped, never stretched); zoom 1 = exactly covering. */
    static void cover(DrawContext g, Identifier id, int tw, int th, float x, float y, float w, float h, float r, float zoom, int argb) {
        float k = Math.max(w / tw, h / th) * zoom, du = w / (tw * k), dv = h / (th * k);
        image(g, id, x, y, w, h, r, 0.5f - du / 2f, 0.5f - dv / 2f, 0.5f + du / 2f, 0.5f + dv / 2f, true, argb);
    }

    /** A menu icon (assets/obi/textures/gui/icon), tinted. */
    static void icon(DrawContext g, String name, float x, float y, float size, int argb) {
        image(g, Identifier.of("obi", "textures/gui/icon/" + name + ".png"), x, y, size, size, 0f, 0f, 0f, 1f, 1f, true, argb);
    }

    /** The living light of a design over the whole screen; seconds = its clock, a = strength. */
    static void lobby(DrawContext g, int w, int h, int design, float seconds, int rgb, float a) {
        if (lobby == null) lobby = make("lobby", false);
        int c = Glass.alpha(0xFF000000 | rgb, a);
        add(g, lobby, null, false, 0, 0, w, h, 0, seconds, 0, 0, design, 0, 0, 1, 1, c, c, c, c);
    }
}
