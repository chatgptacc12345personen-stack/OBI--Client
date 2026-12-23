package de.onyx.cosmetics;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.resources.Identifier;

/**
 * The one glass of all OBI menus: a thick violet pane showing the running world behind it, softened, bent at the
 * rim and tinted (assets/obi/shaders/core/glass.fsh). Places are Kit pixels. Always OBI violet, and independent of
 * the surface chosen in the launcher (Kit.style).
 *
 * How it works: the first pane of a frame asks for the world. Before Minecraft draws the collected menu
 * (GuiRendererMixin), the finished world is copied softly into a texture of half the size, and the panes read from
 * that. A frame without a pane frees the textures again; without glass on screen all of this is one comparison.
 *
 * It never fails: without a world or when shader or copy do not work, the pane is a plain violet gradient (Soft),
 * and if those shaders do not work either, plain rectangles. fill, ring, glow follow the same rule, so whatever
 * is drawn with them stays visible. Everything that depends on the Minecraft version is in this class.
 */
public final class LiquidGlass {
    private LiquidGlass() {}

    /** The colour of OBI, for glass and everything on it. */
    static final int VIOLET = 0x8B5CF6;

    /** What works right now: rectangles only, Soft shapes, real glass. */
    static final int PLAIN = 0, SOFT = 1, GLASS = 2;

    private static final int TOP = 0x7C46DC, BOTTOM = 0x34166E;
    /** How far the light is bent, Kit pixels from the edge. */
    private static final float RIM = 60f;

    private static final GuiPipeline glass = GuiPipeline.of(() -> Soft.make("glass", true));
    private static RenderPipeline blurX, blurY;
    /** One of Minecraft's own: a new one means that the shaders were loaded again. */
    private static CompiledRenderPipeline checked;
    /** They do not work: not tried again (that would cost time in every frame) until the shaders are loaded again. */
    private static final Set<RenderPipeline> BROKEN = new HashSet<>();
    private static boolean copyFailed;
    private static int warned = GLASS;
    private static RenderTarget half, soft;

    /** A pane was drawn in this or the last frame. Read once a frame by GuiRendererMixin. */
    public static boolean active;
    /** In this frame: a pane was drawn, and it needs the world. */
    private static boolean seen, wanted;
    /** level() of this frame, -1 = not checked yet. */
    private static int known = -1;

    private static RenderPipeline blur(String name, boolean vertical) {
        RenderPipeline.Builder b = RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath("obi", "pipeline/" + name))
            .withVertexShader(Identifier.withDefaultNamespace("core/screentriangle"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("obi", "core/glass_blur"))
            .withBindGroupLayout(BindGroupLayouts.IN_SAMPLER)
            .withColorTargetState(com.mojang.renderpearl.api.pipeline.ColorTargetState.DEFAULT) // without it nothing is written
            .withCull(false)
            .withDepthStencilState(java.util.Optional.empty())
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES);
        return (vertical ? b.withShaderDefine("VERTICAL") : b).build();
    }

    private static boolean works(RenderPipeline p) {
        if (BROKEN.contains(p)) return false;
        try {
            if (RenderSystem.getCompiledPipelineNullable(p, RenderPassLayouts.COLOR_ONLY.subpass(0)) != null) return true; // compiles once, then a look into Minecraft's cache
        } catch (RuntimeException e) {
            OnyxCosmetics.LOG.warn("OBI: the shader {} does not work", p.getLocation(), e);
        }
        BROKEN.add(p);
        return false;
    }

    /** What can be drawn right now. Minecraft empties its shader cache when resources are reloaded, so this checks again then. */
    static int level() {
        if (active && known >= 0) return known;
        return known = check();
    }

    private static int check() {
        int l = PLAIN;
        try {
            CompiledRenderPipeline c = RenderSystem.getCompiledPipelineNullable(GuiPipeline.DEFAULT.pipeline(), RenderPassLayouts.COLOR_ONLY.subpass(0));
            if (c != checked) { // first time, or reloaded: everything gets another chance
                checked = c;
                BROKEN.clear();
                copyFailed = false;
                warned = GLASS;
            }
            if (Soft.usable() && works(Soft.shape().pipeline())) l = SOFT;
            if (l == SOFT) {
                if (blurX == null) {
                    blurX = blur("glass_blur_x", false);
                    blurY = blur("glass_blur_y", true);
                }
                if (!copyFailed && works(glass.pipeline()) && works(blurX) && works(blurY)) l = GLASS;
            }
        } catch (RuntimeException e) {
            if (l < warned) OnyxCosmetics.LOG.warn("OBI: checking the glass shaders failed", e);
        }
        if (l < warned) {
            warned = l;
            OnyxCosmetics.LOG.warn("OBI: no glass on this system, menus use {}", l == SOFT ? "a violet gradient" : "plain rectangles");
        }
        return l;
    }

    /** The place the soft world will be in when the menu is drawn; null = not possible. */
    private static GpuTextureView world(RenderTarget screen) {
        int w = Math.max(1, screen.width / 2), h = Math.max(1, screen.height / 2);
        try {
            if (soft == null || soft.width != w || soft.height != h) {
                free();
                half = new TextureTarget("OBI glass half", w, h, GpuFormat.RGBA8_UNORM, null);
                soft = new TextureTarget("OBI glass", w, h, GpuFormat.RGBA8_UNORM, null);
            }
            wanted = true;
            return soft.getColorTextureView();
        } catch (RuntimeException e) {
            failed(e);
            free();
            return null;
        }
    }

    private static void failed(RuntimeException e) {
        copyFailed = true;
        known = SOFT;
        warned = SOFT;
        OnyxCosmetics.LOG.warn("OBI: copying the world for the glass failed, menus use a violet gradient", e);
    }

    /** Before the menu is drawn, only while active: the screen holds the finished world with your hand, no HUD. */
    public static void frame() {
        boolean copy = wanted;
        active = seen;
        seen = wanted = false;
        known = -1;
        if (!copy) {
            free();
            return;
        }
        try {
            if ("nocopy".equals(System.getProperty("obi.glass"))) throw new IllegalStateException("obi.glass=nocopy"); // game test
            pass(blurX, Minecraft.getInstance().gameRenderer.mainRenderTarget(), half);
            pass(blurY, half, soft);
        } catch (RuntimeException e) {
            failed(e); // the panes of this one frame show an empty picture, the next ones the gradient
        }
    }

    private static void pass(RenderPipeline p, RenderTarget from, RenderTarget to) {
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "OBI glass", RenderPassLayouts.COLOR_ONLY, to.getColorTextureView(), Optional.empty())) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(p, pass.activeSubpass()));
            pass.setUniform("InSampler", from.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            pass.draw(3, 1, 0, 0);
        }
    }

    private static void free() {
        if (half != null) half.destroyBuffers();
        if (soft != null) soft.destroyBuffers();
        half = soft = null;
    }

    /** Game tests: are there textures right now? */
    static boolean allocated() {
        return soft != null;
    }

    // ------------------------------------------------------------------ drawing in Kit pixels

    /** A pane of glass with its shadow; r = corner radius, a = how visible (0..1). */
    static void pane(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float a) {
        if (a <= 0.01f) return;
        Minecraft mc = Minecraft.getInstance();
        if (!active) known = -1;
        seen = active = true;
        int l = level();
        glow(g, l, x + 6, y + 30, w - 12, h - 6, r, 60, Kit.al(0x78080414, a));
        RenderTarget screen = mc.gameRenderer.mainRenderTarget();
        GpuTextureView world = l == GLASS && mc.level != null ? world(screen) : null;
        if (world != null) {
            float u = Kit.U, k = u * Soft.sf();
            int rim = Math.max(1, Math.min(127, Math.round(Math.min(RIM, Math.min(w, h) * 0.4f) * k)));
            int top = Kit.al(0xFF000000 | TOP, a), bottom = Kit.al(0xFF000000 | BOTTOM, a), sw = screen.width, sh = screen.height;
            Soft.add(g, glass, TextureSetup.singleTexture(world, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR)), x * u, y * u, w * u, h * u, 1, r * k,
                rim, Math.max(1, Math.min(127, Math.round(k * 32f))), 0, sw, sh, sw, sh, top, top, bottom, bottom);
            return;
        }
        fillV(g, l, x, y, w, h, r, Kit.al(0xD0482A8C, a), Kit.al(0xE0281254, a));
        ring(g, l, x + 9, y + 9, w - 18, h - 18, r - 9, 1.5f, Kit.al(0x40C4A8FF, a), Kit.al(0x28C4A8FF, a));
        ring(g, l, x, y, w, h, r, 2f, Kit.al(0xC0F0E8FF, a), Kit.al(0x70E2D2FF, a));
    }

    static void fill(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int c) {
        fillV(g, level(), x, y, w, h, r, c, c);
    }

    /** Colour from top to bottom. */
    static void fillV(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int top, int bottom) {
        fillV(g, level(), x, y, w, h, r, top, bottom);
    }

    /** A line along the inside of the shape. */
    static void ring(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float px, int top, int bottom) {
        ring(g, level(), x, y, w, h, r, px, top, bottom);
    }

    /** Soft light or shadow around the shape (left out where only rectangles work). */
    static void glow(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float blur, int c) {
        glow(g, level(), x, y, w, h, r, blur, c);
    }

    private static void fillV(GuiGraphicsExtractor g, int l, float x, float y, float w, float h, float r, int top, int bottom) {
        float u = Kit.U;
        if (l > PLAIN) {
            Soft.fillV(g, x * u, y * u, w * u, h * u, r * u, top, bottom);
            return;
        }
        float s = Soft.sf(), k = u * s;
        var m = g.pose();
        m.pushMatrix();
        m.scale(1f / s, 1f / s); // rectangles exact to the screen pixel
        g.fillGradient(Math.round(x * k), Math.round(y * k), Math.round((x + w) * k), Math.round((y + h) * k), top, bottom);
        m.popMatrix();
    }

    private static void ring(GuiGraphicsExtractor g, int l, float x, float y, float w, float h, float r, float px, int top, int bottom) {
        float u = Kit.U, one = 1f / (u * Soft.sf());
        if (l > PLAIN) {
            Soft.ring(g, x * u, y * u, w * u, h * u, r * u, Math.max(1, Math.round(px / one)), top, bottom);
            return;
        }
        float t = Math.max(px, one);
        fillV(g, l, x, y, w, t, 0, top, top);
        fillV(g, l, x, y + h - t, w, t, 0, bottom, bottom);
        fillV(g, l, x, y + t, t, h - 2 * t, 0, top, bottom);
        fillV(g, l, x + w - t, y + t, t, h - 2 * t, 0, top, bottom);
    }

    private static void glow(GuiGraphicsExtractor g, int l, float x, float y, float w, float h, float r, float blur, int c) {
        float u = Kit.U;
        if (l > PLAIN) Soft.glow(g, x * u, y * u, w * u, h * u, r * u, blur * u, c);
    }
}
