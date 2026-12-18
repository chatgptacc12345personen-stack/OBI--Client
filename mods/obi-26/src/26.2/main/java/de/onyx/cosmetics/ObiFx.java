package de.onyx.cosmetics;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import de.onyx.cosmetics.fx.FxConfig;
import de.onyx.cosmetics.fx.GroundFx;
import de.onyx.cosmetics.fx.InspectAnim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.OptionalDouble;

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
    public static void tick(Minecraft mc) {
        FxConfig f = config();
        LocalPlayer p = mc.player;
        if (f == null || p == null || mc.level == null) {
            GROUND.reset();
            INSPECT.stop();
            return;
        }
        long now = Util.getMillis();
        GROUND.tick(f, now, p.getX(), p.getY(), p.getZ(), p.onGround(), p.getDeltaMovement().y);

        ItemStack held = p.getMainHandItem();
        // an OBI tool brings its own inspect (karambit finger spin …) even if the effect is off
        String own = held.isEmpty() ? null : Visuals.current.toolInspect.get(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(held.getItem()).getPath());
        boolean on = own != null ? !own.equals("none") : f.inspect;
        if (!on) {
            INSPECT.stop();
            keyWasDown = false;
            return;
        }
        boolean down = mc.gui.screen() == null && InputConstants.isKeyDown(mc.getWindow(), f.inspectKey);
        if (down && !keyWasDown && !held.isEmpty()) {
            INSPECT.start(now, own != null ? own : f.inspectStyle, f.inspectSpeed);
            inspected = held;
        }
        keyWasDown = down;
        // a swing or another item ends the show at once, so it never hides what you are doing
        if ((p.swinging || held != inspected) && INSPECT.active(now)) INSPECT.release(now);
    }

    /** Starts the inspect for this held item (used by the client gametest). */
    public static void inspect(ItemStack held, String style) {
        INSPECT.start(Util.getMillis(), style, 1f);
        inspected = held;
    }

    /** Pose for the main-hand item this frame, or null. */
    public static InspectAnim.Pose inspectPose() {
        return config() != null ? INSPECT.pose(Util.getMillis()) : null;
    }

    /** Degrees the first-person item turns in the fingers right now (set around each hand's render). */
    public static float spin;

    // ------------------------------------------------------------------ ground drawing
    private static RenderPipeline pipeline;

    private static RenderPipeline pipeline() {
        if (pipeline == null) {
            pipeline = RenderPipeline.builder().withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.MATRICES_PROJECTION)
                    .withLocation(Identifier.fromNamespaceAndPath("obi", "pipeline/ground_fx"))
                    .withVertexShader("core/position_color")
                    .withFragmentShader("core/position_color")
                    .withColorTargetState(new com.mojang.blaze3d.pipeline.ColorTargetState(BlendFunction.TRANSLUCENT))
                    .withDepthStencilState(new com.mojang.blaze3d.pipeline.DepthStencilState(com.mojang.blaze3d.platform.CompareOp.GREATER_THAN_OR_EQUAL, false))
                    .withCull(false)
                    .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR).withPrimitiveTopology(com.mojang.blaze3d.PrimitiveTopology.TRIANGLES)
                    .build();
        }
        return pipeline;
    }

    /** Called once per frame inside the main world pass (camera-relative matrices, like the block outline). */
    public static void renderGround(PoseStack matrices, Vec3 camera) {
        if (GROUND.isEmpty() || camera == null) return;
        long now = Util.getMillis();
        double cx = camera.x, cy = camera.y, cz = camera.z;
        int count = GROUND.mesh(now, cx, cy, cz, (x, y, z, c) -> {});
        if (count == 0) return;
        Minecraft mc = Minecraft.getInstance();
        try (ByteBufferBuilder alloc = ByteBufferBuilder.exactlySized(count * DefaultVertexFormat.POSITION_COLOR.getVertexSize())) {
            BufferBuilder b = new BufferBuilder(alloc, com.mojang.blaze3d.PrimitiveTopology.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
            GROUND.mesh(now, cx, cy, cz, (x, y, z, c) -> b.addVertex(x, y, z).setColor(c));
            try (MeshData built = b.buildOrThrow()) {
                GpuBuffer buffer = RenderSystem.getDevice().createBuffer(() -> "OBI ground fx", GpuBuffer.USAGE_VERTEX, built.vertexBuffer());
                try {
                    Matrix4fStack mv = RenderSystem.getModelViewStack();
                    mv.pushMatrix();
                    mv.mul(matrices.last().pose());
                    GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(new Matrix4f(mv), new Vector4f(1f, 1f, 1f, 1f), new Vector3f(), new Matrix4f());
                    var fb = mc.gameRenderer.mainRenderTarget();
                    try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                            () -> "OBI ground fx", fb.getColorTextureView(), java.util.Optional.empty(), fb.getDepthTextureView(), OptionalDouble.empty())) {
                        pass.setPipeline(pipeline());
                        RenderSystem.bindDefaultUniforms(pass);
                        pass.setUniform("DynamicTransforms", transforms);
                        pass.setVertexBuffer(0, buffer.slice());
                        pass.draw(count, 1, 0, 0);
                    }
                    mv.popMatrix();
                } finally {
                    buffer.close();
                }
            }
        }
    }
}
