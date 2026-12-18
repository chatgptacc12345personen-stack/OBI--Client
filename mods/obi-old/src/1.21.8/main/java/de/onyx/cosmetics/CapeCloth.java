package de.onyx.cosmetics;

import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

/**
 * Your OBI cape as soft cloth instead of a stiff board: 16 strips hanging from the shoulders. The top
 * follows Minecraft's own cape swing (walking, falling, turning), every strip below lags a little behind
 * the one above it, and while you move a gentle wave runs down the cloth. Only your own player, only
 * with the OBI cape on; anyone else and every vanilla cape stay as they are. Own code, no other mod.
 */
public final class CapeCloth {
    private CapeCloth() {}

    static final Identifier TEXTURE = Identifier.of("obi", "textures/entity/cape.png");
    private static final int N = 16;
    /** Set by the dev test to compare with the stiff vanilla cape. */
    public static boolean off = false;

    private static final float[] bend = new float[N];
    private static float side;
    private static long last = -1;
    private static double phase;

    /** True when this cape is drawn by us (and the vanilla board must be skipped). */
    public static boolean active(PlayerEntityRenderState s) {
        Visuals v = Visuals.current;
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        return !off && v != null && v.cape && mc.player != null && s.id == mc.player.getId()
                && !s.equippedChestStack.contains(DataComponentTypes.GLIDER);
    }

    static void render(MatrixStack matrices, VertexConsumerProvider queue, int light, PlayerEntityRenderState s, PlayerEntityModel model) {
        if (!active(s) || s.invisible || !s.capeVisible) return;
        // Minecraft's own cape angles (degrees): lean from moving forward/back, lift from falling, sway from turning
        float lean = 6f + s.field_53537 / 2f + s.field_53536;
        float sway = s.field_53538 / 2f;
        long now = Util.getMeasuringTimeMs();
        float dt = last < 0 ? 1f : Math.min(0.1f, (now - last) / 1000f);
        if (last < 0) for (int i = 0; i < N; i++) bend[i] = lean;
        last = now;
        float speed = Math.min(1f, Math.max(0f, (lean - 6f) / 40f));
        phase += dt * (2.2 + 5.0 * speed);
        // each strip follows the one above with a delay; lower strips hang a bit more (gravity)
        for (int i = 0; i < N; i++) {
            float target = i == 0 ? lean : bend[i - 1] * (1f - 0.012f * i) + 2.2f * speed; // air lifts the hem while running
            float k = 1f - (float) Math.exp(-dt * (i == 0 ? 22f : 14f - i * 0.45f));
            bend[i] += (target - bend[i]) * k;
        }
        side += (sway - side) * (1f - (float) Math.exp(-dt * 8f));

        matrices.push();
        model.body.applyTransform(matrices);
        if (s.isInSneakingPose) matrices.translate(0f, 0.053125f, 0.06875f);
        int overlay = OverlayTexture.DEFAULT_UV;
        float[] ys = new float[N + 1], zs = new float[N + 1];
        // top edge sits on the back of the body: 2 px behind the centre, at shoulder height
        float y = 0f, z = 2f / 16f, seg = 1f / 16f;
        ys[0] = y; zs[0] = z;
        for (int i = 0; i < N; i++) {
            float t = i / (float) (N - 1);
            float wave = (float) Math.sin(phase * 2.0 - i * 0.55) * (1.2f + 9f * speed) * t;
            float a = (float) Math.toRadians(Math.max(0f, bend[i] + wave));
            y += (float) Math.cos(a) * seg;
            z += (float) Math.sin(a) * seg;
            ys[i + 1] = y; zs[i + 1] = z;
        }
        // outside surface: offset at every joint along the averaged normal, so bent strips leave no cracks
        float[] oys = new float[N + 1], ozs = new float[N + 1];
        for (int j = 0; j <= N; j++) {
            int a = Math.max(0, j - 1), b = Math.min(N, j + 1);
            float dy = ys[b] - ys[a], dz = zs[b] - zs[a], len = (float) Math.sqrt(dy * dy + dz * dz);
            oys[j] = ys[j] - dz / len / 16f;
            ozs[j] = zs[j] + dy / len / 16f;
        }
        float tilt = (float) Math.toRadians(side);
        de.onyx.cosmetics.Lines.draw(queue, matrices, RenderLayer.getEntitySolid(TEXTURE), (entry, vc) -> {
            float hw = 5f / 16f, th = 1f / 16f;
            for (int i = 0; i < N; i++) {
                float y0 = ys[i], z0 = zs[i], y1 = ys[i + 1], z1 = zs[i + 1];
                // outward normal of this strip (away from the body)
                float dy = y1 - y0, dz = z1 - z0, len = (float) Math.sqrt(dy * dy + dz * dz);
                float ny = -dz / len, nz = dy / len;
                // turning swings the lower cloth sideways a little
                float x0 = (float) Math.sin(tilt) * (y0 - ys[0]), x1 = (float) Math.sin(tilt) * (y1 - ys[0]);
                float v0 = (1f + i) / 32f, v1 = (2f + i) / 32f;
                float oy0 = oys[i], oz0 = ozs[i], oy1 = oys[i + 1], oz1 = ozs[i + 1];
                // outside (seen from behind): texture 1..11
                quad(vc, entry, x0 + hw, oy0, oz0, x0 - hw, oy0, oz0, x1 - hw, oy1, oz1, x1 + hw, oy1, oz1,
                        1f / 64f, 11f / 64f, v0, v1, 0f, ny, nz, light, overlay);
                // inside (against your back): texture 12..22
                quad(vc, entry, x1 + hw, y1, z1, x1 - hw, y1, z1, x0 - hw, y0, z0, x0 + hw, y0, z0,
                        12f / 64f, 22f / 64f, v1, v0, 0f, -ny, -nz, light, overlay);
                // both side edges, 1 px thick
                edge(vc, entry, x0 + hw, x1 + hw, y0, z0, y1, z1, oy0, oz0, oy1, oz1, 0f, v0, v1, 1f, light, overlay);
                edge(vc, entry, x0 - hw, x1 - hw, y0, z0, y1, z1, oy0, oz0, oy1, oz1, 11f / 64f, v0, v1, -1f, light, overlay);
                if (i == N - 1) {
                    // bottom edge
                    float u0 = 11f / 64f, u1 = 21f / 64f, vb0 = 0f, vb1 = 1f / 32f;
                    vert(vc, entry, x1 + hw, oy1, oz1, u0, vb1, 0f, 1f, 0f, light, overlay);
                    vert(vc, entry, x1 - hw, oy1, oz1, u1, vb1, 0f, 1f, 0f, light, overlay);
                    vert(vc, entry, x1 - hw, y1, z1, u1, vb0, 0f, 1f, 0f, light, overlay);
                    vert(vc, entry, x1 + hw, y1, z1, u0, vb0, 0f, 1f, 0f, light, overlay);
                }
            }
            // top edge, on the shoulders
            float oy = ys[0] + 0f, oz = zs[0] + 1f / 16f;
            vert(vc, entry, -hw, ys[0], zs[0], 11f / 64f, 0f, 0f, -1f, 0f, light, overlay);
            vert(vc, entry, -hw, oy, oz, 11f / 64f, 1f / 32f, 0f, -1f, 0f, light, overlay);
            vert(vc, entry, hw, oy, oz, 1f / 64f, 1f / 32f, 0f, -1f, 0f, light, overlay);
            vert(vc, entry, hw, ys[0], zs[0], 1f / 64f, 0f, 0f, -1f, 0f, light, overlay);
        });
        matrices.pop();
    }

    private static void quad(VertexConsumer vc, MatrixStack.Entry e, float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             float u0, float u1, float v0, float v1, float nx, float ny, float nz, int light, int overlay) {
        // counter-clockwise as seen from the side the normal points to
        vert(vc, e, dx, dy, dz, u0, v1, nx, ny, nz, light, overlay);
        vert(vc, e, cx, cy, cz, u1, v1, nx, ny, nz, light, overlay);
        vert(vc, e, bx, by, bz, u1, v0, nx, ny, nz, light, overlay);
        vert(vc, e, ax, ay, az, u0, v0, nx, ny, nz, light, overlay);
    }

    private static void edge(VertexConsumer vc, MatrixStack.Entry e, float xa, float xb, float y0, float z0, float y1, float z1,
                             float oy0, float oz0, float oy1, float oz1, float u, float v0, float v1, float nx, int light, int overlay) {
        float u1 = u + 1f / 64f;
        if (nx < 0) {
            vert(vc, e, xa, y0, z0, u, v0, nx, 0f, 0f, light, overlay);
            vert(vc, e, xa, oy0, oz0, u1, v0, nx, 0f, 0f, light, overlay);
            vert(vc, e, xb, oy1, oz1, u1, v1, nx, 0f, 0f, light, overlay);
            vert(vc, e, xb, y1, z1, u, v1, nx, 0f, 0f, light, overlay);
        } else {
            vert(vc, e, xb, y1, z1, u, v1, nx, 0f, 0f, light, overlay);
            vert(vc, e, xb, oy1, oz1, u1, v1, nx, 0f, 0f, light, overlay);
            vert(vc, e, xa, oy0, oz0, u1, v0, nx, 0f, 0f, light, overlay);
            vert(vc, e, xa, y0, z0, u, v0, nx, 0f, 0f, light, overlay);
        }
    }

    private static void vert(VertexConsumer vc, MatrixStack.Entry e, float x, float y, float z, float u, float v,
                             float nx, float ny, float nz, int light, int overlay) {
        vc.vertex(e, x, y, z).color(0xFFFFFFFF).texture(u, v).overlay(overlay).light(light).normal(e, nx, ny, nz);
    }
}
