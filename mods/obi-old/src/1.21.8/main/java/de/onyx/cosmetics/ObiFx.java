package de.onyx.cosmetics;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import de.onyx.cosmetics.fx.FxConfig;
import de.onyx.cosmetics.fx.GroundFx;
import de.onyx.cosmetics.fx.InspectAnim;
import de.onyx.cosmetics.mixin.RenderPipelinesAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * Runtime of the OBI effects that need state: jump circles and step tiles (fed once per tick, drawn
 * once per frame in one draw call) and the inspect animation (started by a key, read by the held-item
 * renderer). Everything only on this client and only for your own player; nothing is sent anywhere.
 */
public final class ObiFx {
    private ObiFx() {}

    public static final GroundFx GROUND = new GroundFx();
    public static final InspectAnim INSPECT = new InspectAnim();
    private static boolean keyWasDown;
    private static ItemStack inspected = ItemStack.EMPTY;

    private static FxConfig config() {
        Visuals v = Visuals.current;
        return v == null ? null : v.fx;
    }

    /** End of every client tick. */
    public static void tick(MinecraftClient mc) {
        FxConfig f = config();
        ClientPlayerEntity p = mc.player;
        if (f == null || p == null || mc.world == null) {
            GROUND.reset();
            INSPECT.stop();
            return;
        }
        long now = Util.getMeasuringTimeMs();
        GROUND.tick(f, now, p.getX(), p.getY(), p.getZ(), p.isOnGround(), p.getVelocity().y);

        ItemStack held = p.getMainHandStack();
        // an OBI tool brings its own inspect (karambit finger spin …) even if the effect is off
        String own = held.isEmpty() ? null : Visuals.current.toolInspect.get(net.minecraft.registry.Registries.ITEM.getId(held.getItem()).getPath());
        boolean on = own != null ? !own.equals("none") : f.inspect;
        if (!on) {
            INSPECT.stop();
            keyWasDown = false;
            return;
        }
        boolean down = mc.currentScreen == null && InputUtil.isKeyPressed(mc.getWindow().getHandle(), f.inspectKey);
        if (down && !keyWasDown && !held.isEmpty()) {
            INSPECT.start(now, own != null ? own : f.inspectStyle, f.inspectSpeed);
            inspected = held;
        }
        keyWasDown = down;
        // a swing or another item ends the show at once, so it never hides what you are doing
        if ((p.handSwinging || held != inspected) && INSPECT.active(now)) INSPECT.release(now);
    }

    /** Starts the inspect for this held item (used by the client gametest). */
    public static void inspect(ItemStack held, String style) {
        INSPECT.start(Util.getMeasuringTimeMs(), style, 1f);
        inspected = held;
    }

    /** Pose for the main-hand item this frame, or null. */
    public static InspectAnim.Pose inspectPose() {
        return config() != null ? INSPECT.pose(Util.getMeasuringTimeMs()) : null;
    }

    /** Degrees the first-person item turns in the fingers right now (set around each hand's render). */
    public static float spin;

    // ------------------------------------------------------------------ ground drawing
    private static RenderPipeline pipeline;

    private static RenderPipeline pipeline() {
        if (pipeline == null) {
            pipeline = RenderPipeline.builder(RenderPipelinesAccessor.onyx$transforms())
                    .withLocation(Identifier.of("obi", "pipeline/ground_fx"))
                    .withVertexShader("core/position_color")
                    .withFragmentShader("core/position_color")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthWrite(false)
                    .withCull(false)
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.TRIANGLES)
                    .build();
        }
        return pipeline;
    }

    /** Called once per frame inside the main world pass (camera-relative matrices, like the block outline). */
    public static void renderGround(MatrixStack matrices, Vec3d camera) {
        if (GROUND.isEmpty() || camera == null) return;
        long now = Util.getMeasuringTimeMs();
        double cx = camera.x, cy = camera.y, cz = camera.z;
        int count = GROUND.mesh(now, cx, cy, cz, (x, y, z, c) -> {});
        if (count == 0) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        try (BufferAllocator alloc = BufferAllocator.method_72201(count * VertexFormats.POSITION_COLOR.getVertexSize())) {
            BufferBuilder b = new BufferBuilder(alloc, VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
            GROUND.mesh(now, cx, cy, cz, (x, y, z, c) -> b.vertex(x, y, z).color(c));
            try (BuiltBuffer built = b.end()) {
                GpuBuffer buffer = RenderSystem.getDevice().createBuffer(() -> "OBI ground fx", GpuBuffer.USAGE_VERTEX, built.getBuffer());
                try {
                    Matrix4fStack mv = RenderSystem.getModelViewStack();
                    mv.pushMatrix();
                    mv.mul(matrices.peek().getPositionMatrix());
                    GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().write(new Matrix4f(mv), new Vector4f(1f, 1f, 1f, 1f), new Vector3f(), new Matrix4f(), 1f);
                    var fb = mc.getFramebuffer();
                    try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                            () -> "OBI ground fx", fb.getColorAttachmentView(), OptionalInt.empty(), fb.getDepthAttachmentView(), OptionalDouble.empty())) {
                        pass.setPipeline(pipeline());
                        RenderSystem.bindDefaultUniforms(pass);
                        pass.setUniform("DynamicTransforms", transforms);
                        pass.setVertexBuffer(0, buffer);
                        pass.draw(0, count);
                    }
                    mv.popMatrix();
                } finally {
                    buffer.close();
                }
            }
        }
    }
}
