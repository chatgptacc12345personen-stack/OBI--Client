package de.onyx.cosmetics;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.BlendFactor;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import de.onyx.cosmetics.fx.SkyMath;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.OptionalDouble;

/**
 * The OBI sky: a smooth 4-color gradient dome (same formula as the launcher preview) or a photo dome,
 * plus milky way and nebulae that turn with the stars, lit 3D planets and animated northern lights in
 * real perspective. All shapes come from fx.SkyMath, the twin of the launcher's skyMath.ts. A few small
 * vertex buffers, one draw call each; the aurora is rebuilt about ten times per second. Purely visual.
 */
public final class SkyDome {
    private SkyDome() {}

    /** Two of each: [1] with a depth test for the second drawing after a shader pack (ShaderSky). */
    private static final RenderPipeline[] PIPELINE = new RenderPipeline[2], GLOW = new RenderPipeline[2], PATTERN = new RenderPipeline[2];

    private static int kind() {
        return ShaderSky.drawing ? 1 : 0;
    }

    private static java.util.Optional<com.mojang.renderpearl.api.pipeline.DepthStencilState> depth() {
        return ShaderSky.drawing ? java.util.Optional.of(new com.mojang.renderpearl.api.pipeline.DepthStencilState(com.mojang.renderpearl.api.pipeline.CompareOp.GREATER_THAN_OR_EQUAL, false)) : java.util.Optional.empty();
    }

    private static GpuBuffer dome, milky, dust, field, nebula, aurora, planets, meteors, objBack, objBody, objFront, figure;
    private static int domeCount, milkyCount, dustCount, fieldCount, nebulaCount, auroraCount, planetCount, meteorCount, objBackCount, objBodyCount, objFrontCount, figureCount;
    private static SkyConfig builtFor;
    private static long auroraBuiltAt;
    /** Fixed shooting-star clock in seconds (client gametest only); null = real time. */
    public static volatile Double meteorClock;
    /** Look direction (azimuth) of the player when each shooting star started: it shows up in view and then stays put. */
    private static final java.util.Map<Long, Double> METEOR_FACING = new java.util.LinkedHashMap<>();
    /** For tests: fixed azimuth instead of the camera. */
    public static volatile Double meteorFacingOverride;

    private static double meteorFacing(long slot) {
        if (meteorFacingOverride != null) return meteorFacingOverride;
        Double az = METEOR_FACING.get(slot);
        if (az == null) {
            if (METEOR_FACING.size() > 8) METEOR_FACING.remove(METEOR_FACING.keySet().iterator().next());
            az = Math.toRadians(Minecraft.getInstance().gameRenderer.mainCamera().yRot() + 90.0);
            METEOR_FACING.put(slot, az);
        }
        return az;
    }

    private static RenderPipeline pipeline() {
        if (PIPELINE[kind()] == null) {
            PIPELINE[kind()] = RenderPipeline.builder().withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.PROJECTION).withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.DYNAMIC_TRANSFORMS)
                    .withLocation(Identifier.fromNamespaceAndPath("onyx", "pipeline/sky" + (ShaderSky.drawing ? "_behind" : "")))
                    .withVertexShader("core/position_color")
                    .withFragmentShader("core/position_color")
                    .withColorTargetState(new com.mojang.renderpearl.api.pipeline.ColorTargetState(BlendFunction.TRANSLUCENT))
                    .withDepthStencilState(depth())
                    .withCull(false)
                    .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR).withPrimitiveTopology(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.TRIANGLES)
                    .build();
        }
        return PIPELINE[kind()];
    }

    /** Same, but light adds up (src·alpha + dst), like the preview's additive layers: aurora, milky way, nebulae, extra stars. */
    private static RenderPipeline glowPipeline() {
        if (GLOW[kind()] == null) {
            GLOW[kind()] = RenderPipeline.builder().withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.PROJECTION).withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.DYNAMIC_TRANSFORMS)
                    .withLocation(Identifier.fromNamespaceAndPath("onyx", "pipeline/sky_glow" + (ShaderSky.drawing ? "_behind" : "")))
                    .withVertexShader("core/position_color")
                    .withFragmentShader("core/position_color")
                    .withColorTargetState(new com.mojang.renderpearl.api.pipeline.ColorTargetState(new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ONE)))
                    .withDepthStencilState(depth())
                    .withCull(false)
                    .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR).withPrimitiveTopology(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.TRIANGLES)
                    .build();
        }
        return GLOW[kind()];
    }

    /** Moving patterns, drawn per pixel by assets/obi/shaders/core/sky_pattern. */
    private static RenderPipeline patternPipeline() {
        if (PATTERN[kind()] == null) {
            PATTERN[kind()] = RenderPipeline.builder().withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.PROJECTION).withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.DYNAMIC_TRANSFORMS)
                    .withLocation(Identifier.fromNamespaceAndPath("obi", "pipeline/sky_pattern" + (ShaderSky.drawing ? "_behind" : "")))
                    .withVertexShader(Identifier.fromNamespaceAndPath("obi", "core/sky_pattern"))
                    .withFragmentShader(Identifier.fromNamespaceAndPath("obi", "core/sky_pattern"))
                    .withColorTargetState(new com.mojang.renderpearl.api.pipeline.ColorTargetState(BlendFunction.TRANSLUCENT))
                    .withDepthStencilState(depth())
                    .withCull(false)
                    .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR).withPrimitiveTopology(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.TRIANGLES)
                    .build();
        }
        return PATTERN[kind()];
    }
    private static Boolean patternsUsable;
    /** Without the shader files (resources missing) the plain sky stays instead of the game failing. */
    private static boolean patternsUsable() {
        if (patternsUsable == null) {
            var rm = Minecraft.getInstance().getResourceManager();
            patternsUsable = rm.getResource(Identifier.fromNamespaceAndPath("obi", "shaders/core/sky_pattern.fsh")).isPresent() && rm.getResource(Identifier.fromNamespaceAndPath("obi", "shaders/include/sky_patterns.glsl")).isPresent();
            if (!patternsUsable) OnyxCosmetics.LOG.warn("OBI: sky pattern shaders are missing");
        }
        return patternsUsable;
    }
    /** For tests: fixed pattern time in seconds; null = real time. */
    public static volatile Double patternClock;

    private static void drawPattern(PoseStack.Pose entry, SkyConfig.Layer l, Vector4f modulator) {
        // starts anew once an hour: a shader loses precision with very large times
        double t = (patternClock != null ? patternClock : (Util.getMillis() % 3_600_000L) / 1000.0) * l.speed();
        Matrix4f p = new Matrix4f().zero();
        p.setColumn(0, new Vector4f(((l.color() >> 16) & 255) / 255f, ((l.color() >> 8) & 255) / 255f, (l.color() & 255) / 255f, l.type()));
        p.setColumn(1, new Vector4f(((l.color2() >> 16) & 255) / 255f, ((l.color2() >> 8) & 255) / 255f, (l.color2() & 255) / 255f, l.scale()));
        p.setColumn(2, new Vector4f((float) t, l.strength(), 0f, 0f));
        draw(entry, dome, domeCount, modulator, "OBI sky pattern", patternPipeline(), p);
    }

    // ---------------------------------------------------------------- colors
    private static float smooth(float a, float b, float x) {
        float t = Math.max(0f, Math.min(1f, (x - a) / (b - a)));
        return t * t * (3f - 2f * t);
    }

    private static int add(int rgb, int other, float k) {
        int r = Math.min(255, ((rgb >> 16) & 255) + Math.round(((other >> 16) & 255) * k));
        int g = Math.min(255, ((rgb >> 8) & 255) + Math.round(((other >> 8) & 255) * k));
        int b = Math.min(255, (rgb & 255) + Math.round((other & 255) * k));
        return (r << 16) | (g << 8) | b;
    }

    /** Same as gradient() in the launcher preview shader. e = height of the direction (-1..1). */
    public static int gradient(SkyConfig s, float e) {
        if (e < 0f) return SkyConfig.mix(s.horizon(), s.fog(), smooth(0f, 0.25f, -e));
        int c = SkyConfig.mix(s.horizon(), s.mid(), smooth(0f, 0.28f, e));
        c = SkyConfig.mix(c, s.zenith(), (float) Math.pow(smooth(0.22f, 1f, e), 0.85));
        return add(c, s.horizon(), 0.10f * (float) Math.exp(-e * 18f));
    }

    private static int argb(int rgb, float a) {
        return (Math.round(Math.max(0f, Math.min(1f, a)) * 255f) << 24) | (rgb & 0xFFFFFF);
    }

    // ---------------------------------------------------------------- geometry
    private static final float R = 100f;
    private static final float[] RINGS = {-1f, -0.5f, -0.3f, -0.2f, -0.12f, -0.06f, -0.02f, 0f, 0.02f, 0.05f, 0.09f, 0.14f, 0.2f, 0.27f, 0.35f, 0.45f, 0.56f, 0.68f, 0.8f, 0.9f, 0.97f, 1f};
    private static final int SEG = 48;

    private interface Fill { void run(BufferBuilder b); }

    private static GpuBuffer upload(String name, int vertices, Fill fill) {
        try (ByteBufferBuilder alloc = ByteBufferBuilder.exactlySized(Math.max(1, vertices) * DefaultVertexFormat.POSITION_COLOR.getVertexSize())) {
            BufferBuilder b = new BufferBuilder(alloc, com.mojang.renderpearl.api.pipeline.PrimitiveTopology.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
            fill.run(b);
            try (MeshData built = b.buildOrThrow()) {
                return RenderSystem.getDevice().createBuffer(() -> name, GpuBuffer.USAGE_VERTEX, built.vertexBuffer());
            }
        }
    }

    private static void tri(BufferBuilder b, float[] p, int[] c, int i, int j, int k) {
        b.addVertex(p[i * 3], p[i * 3 + 1], p[i * 3 + 2]).setColor(c[i]);
        b.addVertex(p[j * 3], p[j * 3 + 1], p[j * 3 + 2]).setColor(c[j]);
        b.addVertex(p[k * 3], p[k * 3 + 1], p[k * 3 + 2]).setColor(c[k]);
    }

    private static void buildDome(SkyConfig s) {
        if (s.photo() != null) {
            SkyMath.Mesh m = SkyMath.photoDomeMesh(s.photo(), s.fog());
            domeCount = m.size();
            dome = upload("OBI photo sky", m);
            return;
        }
        int rings = RINGS.length, cols = SEG + 1;
        float[] p = new float[rings * cols * 3];
        int[] c = new int[rings * cols];
        for (int r = 0; r < rings; r++) {
            float e = RINGS[r], h = (float) Math.sqrt(Math.max(0f, 1f - e * e));
            int col = argb(gradient(s, e), 1f);
            for (int i = 0; i < cols; i++) {
                double a = 2 * Math.PI * i / SEG;
                int v = r * cols + i;
                p[v * 3] = (float) Math.cos(a) * h * R;
                p[v * 3 + 1] = e * R;
                p[v * 3 + 2] = (float) Math.sin(a) * h * R;
                c[v] = col;
            }
        }
        domeCount = (rings - 1) * SEG * 6;
        dome = upload("ONYX sky dome", domeCount, b -> {
            for (int r = 0; r + 1 < rings; r++) {
                for (int i = 0; i < SEG; i++) {
                    int a = r * cols + i, bb = a + 1, cc = a + cols, d = cc + 1;
                    tri(b, p, c, a, bb, d);
                    tri(b, p, c, a, d, cc);
                }
            }
        });
    }

    /** Uploads a mesh from SkyMath (same vertices and colors as the launcher preview). */
    private static GpuBuffer upload(String name, SkyMath.Mesh m) {
        return upload(name, m.size(), b -> {
            for (int i = 0; i < m.size(); i++) {
                double[] p = m.pos.get(i);
                b.addVertex((float) p[0], (float) p[1], (float) p[2]).setColor(m.argb(i, 1));
            }
        });
    }

    private static void buildAurora(SkyConfig s, float t) {
        auroraCount = SkyMath.auroraVertexCount();
        if (aurora != null) aurora.close();
        aurora = upload("OBI aurora", auroraCount, b -> SkyMath.aurora(s.auroraA(), s.auroraB(), t, s.auroraAcross(),
                (x, y, z, c, a) -> b.addVertex((float) x, (float) y, (float) z).setColor((Math.round((float) a * 255f) << 24) | (c & 0xFFFFFF))));
    }

    // ---------------------------------------------------------------- drawing
    /** The pass the sky is being drawn in. */
    public static RenderPass into;

    private static void draw(PoseStack.Pose entry, GpuBuffer buffer, int count, Vector4f modulator, String name) {
        draw(entry, buffer, count, modulator, name, false);
    }

    private static void draw(PoseStack.Pose entry, GpuBuffer buffer, int count, Vector4f modulator, String name, boolean glow) {
        draw(entry, buffer, count, modulator, name, glow ? glowPipeline() : pipeline(), new Matrix4f());
    }

    private static void draw(PoseStack.Pose entry, GpuBuffer buffer, int count, Vector4f modulator, String name, RenderPipeline with, Matrix4f extra) {
        Minecraft mc = Minecraft.getInstance();
        Matrix4fStack mv = RenderSystem.getModelViewStack();
        mv.pushMatrix();
        mv.mul(entry.pose());
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(new Matrix4f(mv), modulator, new Vector3f(), extra);
        RenderPass pass = into;
            pass.setPipeline(RenderSystem.getCompiledPipeline(with, pass.activeSubpass()));
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.setVertexBuffer(0, buffer.slice());
            pass.draw(count, 1, 0, 0);
        mv.popMatrix();
    }

    /** Called at the start of vanilla's celestial pass (before sun, moon and stars). */
    public static void render(SkyConfig s, PoseStack matrices, float starAngle, float alpha, float starBrightness) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (builtFor != s) {
            // only what is different is built again: colours are changed while the menu is open
            SkyConfig was = builtFor;
            dome = free(dome);
            buildDome(s);
            boolean stars = s.milkyway() || s.stars() >= 1f;
            if (was != null && was.milkyway() != s.milkyway()) {
                milky = free(milky);
                dust = free(dust);
            }
            if (!stars) field = free(field);
            if (was != null && (was.nebula() != s.nebula() || was.auroraA() != s.auroraA() || was.auroraB() != s.auroraB())) nebula = free(nebula);
            if (!s.planets()) planets = free(planets);
            boolean objects = was == null || !was.objects().equals(s.objects());
            if (objects) {
                objBack = free(objBack);
                objBody = free(objBody);
                objFront = free(objFront);
            }
            boolean cut = was == null || was.figure() == null || s.figure() == null || was.figure().size() != s.figure().size() || !java.util.Arrays.equals(was.figure().px(), s.figure().px());
            if (cut) figure = free(figure);
            aurora = free(aurora);
            if (s.milkyway() && milky == null) {
                SkyMath.Mesh m = SkyMath.milkyWayMesh(); milkyCount = m.size(); milky = upload("OBI milky way", m);
                SkyMath.Mesh d = SkyMath.milkyDustMesh(); dustCount = d.size(); dust = upload("OBI milky way dust", d);
            }
            if (stars && field == null) { SkyMath.Mesh m = SkyMath.starFieldMesh(); fieldCount = m.size(); field = upload("OBI star field", m); }
            if (s.nebula() && nebula == null) { SkyMath.Mesh m = SkyMath.nebulaMesh(s.auroraA(), s.auroraB()); nebulaCount = m.size(); nebula = upload("OBI nebula", m); }
            if (s.planets() && planets == null) { SkyMath.Mesh m = SkyMath.planetsMesh(); planetCount = m.size(); planets = upload("OBI planets", m); }
            if (objects && !s.objects().isEmpty()) {
                SkyMath.ObjectLayers L = SkyMath.objectsMesh(s.objects());
                if (L.back().size() > 0) { objBackCount = L.back().size(); objBack = upload("OBI sky objects glow", L.back()); }
                if (L.body().size() > 0) { objBodyCount = L.body().size(); objBody = upload("OBI sky objects", L.body()); }
                if (L.front().size() > 0) { objFrontCount = L.front().size(); objFront = upload("OBI sky objects front", L.front()); }
            }
            if (cut && s.figure() != null) {
                SkyMath.Mesh m = SkyMath.figureMesh(s.figure().w(), s.figure().h(), s.figure().px(), s.figure().size());
                if (m.size() > 0) { figureCount = m.size(); figure = upload("OBI sky figure", m); }
            }
            builtFor = s;
        }
        float day = s.dark() ? 1f : (float) SkyMath.daylight(mc.level.getOverworldClockTime());
        float dim = s.dark() ? 1f : 0.08f + 0.92f * day;
        float rain = mc.level.getRainLevel(1f);
        // dome: full cover, darkened at night for bright designs, greyed by rain
        draw(matrices.last(), dome, domeCount, new Vector4f(dim, dim, dim, alpha), "ONYX sky dome");
        // moving patterns glow on their own: they stay bright at night, rain takes a part away
        if (!s.layers().isEmpty() && patternsUsable()) {
            for (SkyConfig.Layer l : s.layers()) drawPattern(matrices.last(), l, new Vector4f(1f, 1f, 1f, alpha * (1f - 0.6f * rain)));
        }

        float night = s.dark() ? 1f : Math.max(0f, Math.min(1f, (1f - day) * 1.4f));
        float clear = alpha * (1f - rain);
        // milky way and nebulae live in star space and turn with vanilla's stars (SkyMath.starToWorld)
        if ((milky != null || nebula != null || field != null) && night * clear > 0.01f) {
            matrices.pushPose();
            matrices.rotate(Axis.YP.rotationDegrees(-90f));
            matrices.rotate(Axis.XP.rotationDegrees(starAngle * 360f));
            Vector4f mod = new Vector4f(1f, 1f, 1f, night * clear);
            if (nebula != null) draw(matrices.last(), nebula, nebulaCount, mod, "OBI nebula", true);
            if (milky != null) draw(matrices.last(), milky, milkyCount, mod, "OBI milky way", true);
            if (dust != null) draw(matrices.last(), dust, dustCount, mod, "OBI milky way dust", false);
            if (field != null) draw(matrices.last(), field, fieldCount, mod, "OBI star field", true);
            matrices.popPose();
        }
    }

    /**
     * Called at the end of vanilla's celestial pass (after sun, moon and stars): planets and own objects
     * cover the stars like real bodies, the northern lights and shooting stars stay in front of them.
     */
    public static void renderFront(SkyConfig s, PoseStack matrices, float alpha) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || builtFor != s) return;
        float day = s.dark() ? 1f : (float) SkyMath.daylight(mc.level.getOverworldClockTime());
        float rain = mc.level.getRainLevel(1f);
        float night = s.dark() ? 1f : Math.max(0f, Math.min(1f, (1f - day) * 1.4f));
        float clear = alpha * (1f - rain);
        if (planets != null && clear > 0.01f) {
            float vis = clear * (s.dark() ? 1f : 0.55f + 0.45f * night);
            draw(matrices.last(), planets, planetCount, new Vector4f(1f, 1f, 1f, vis), "ONYX planets");
        }
        // the figure from the player's picture: covers the stars, a little darker at night under a bright sky
        if (figure != null && clear > 0.01f) {
            float k = s.dark() ? 1f : 0.55f + 0.45f * day;
            for (int i = 0; i < s.figure().copies(); i++) {
                matrices.pushPose();
                matrices.rotate(Axis.YP.rotationDegrees(-360f * i / s.figure().copies()));
                draw(matrices.last(), figure, figureCount, new Vector4f(k, k, k, clear), "OBI sky figure");
                matrices.popPose();
            }
        }
        // AI-placed objects (black hole, galaxy, comet, star): glow behind, dark body, light in front
        if ((objBack != null || objBody != null || objFront != null) && clear > 0.01f) {
            float vis = clear * (s.dark() ? 1f : 0.55f + 0.45f * night);
            Vector4f mod = new Vector4f(1f, 1f, 1f, vis);
            if (objBack != null) draw(matrices.last(), objBack, objBackCount, mod, "OBI sky objects glow", true);
            if (objBody != null) draw(matrices.last(), objBody, objBodyCount, mod, "OBI sky objects", false);
            if (objFront != null) draw(matrices.last(), objFront, objFrontCount, mod, "OBI sky objects front", true);
        }
        // shooting stars now and then (rebuilt only while one is flying: a dozen triangles)
        if (s.meteors() > 0f && night * clear > 0.05f) {
            SkyMath.Mesh m = SkyMath.meteorMesh(meteorClock != null ? meteorClock : Util.getMillis() / 1000.0, s.meteors(), SkyDome::meteorFacing);
            if (meteors != null) { meteors.close(); meteors = null; }
            if (m.size() > 0) {
                meteorCount = m.size();
                meteors = upload("OBI shooting stars", m);
                draw(matrices.last(), meteors, meteorCount, new Vector4f(1f, 1f, 1f, night * clear), "OBI shooting stars", true);
            }
        }
        if (s.aurora() > 0f) {
            float strength = s.aurora() * Math.max(night, s.dark() ? 1f : 0f) * clear;
            if (strength > 0.01f) {
                long now = Util.getMillis();
                if (aurora == null || now - auroraBuiltAt > 100) {
                    buildAurora(s, (now % 3_600_000L) / 1000f);
                    auroraBuiltAt = now;
                }
                draw(matrices.last(), aurora, auroraCount, new Vector4f(1f, 1f, 1f, Math.min(1f, strength)), "ONYX aurora", true);
            }
        }
    }

    private static GpuBuffer free(GpuBuffer b) {
        if (b != null) b.close();
        return null;
    }

    public static void close() {
        if (dome != null) dome.close();
        if (milky != null) milky.close();
        if (dust != null) dust.close();
        if (field != null) field.close();
        if (nebula != null) nebula.close();
        if (aurora != null) aurora.close();
        if (planets != null) planets.close();
        if (meteors != null) meteors.close();
        if (objBack != null) objBack.close();
        if (objBody != null) objBody.close();
        if (objFront != null) objFront.close();
        if (figure != null) figure.close();
        dome = milky = dust = field = nebula = aurora = planets = meteors = objBack = objBody = objFront = figure = null;
        builtFor = null;
    }
}
