package de.onyx.cosmetics;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.onyx.cosmetics.mesh.MeshData;
import net.minecraft.client.Minecraft;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.NoDataSpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.io.Reader;
import java.util.function.Consumer;

/**
 * Real 3D models from OBI Studio (swords and the tool kit), drawn in the hand instead of the flat
 * vanilla sprite. Item definition: {"type":"minecraft:special","base":"minecraft:item/diamond_sword","model":{"type":"onyx:mesh","id":"<design>"}}.
 * The mesh lives in the generated resource pack: assets/onyx/meshes/<id>.json, texture in
 * assets/onyx/textures/item/mesh/<id>.png (+ <id>_glow.png). Tool kit meshes may carry a fake hand
 * that is drawn only in first person (the vanilla arm is not drawn while an item is held).
 * Purely visual, client-side only.
 */
public final class MeshModel implements NoDataSpecialModelRenderer {
    public static final Identifier TYPE = Identifier.fromNamespaceAndPath("onyx", "mesh");

    private final MeshData mesh;
    private final Identifier texture, glowTexture;

    private MeshModel(MeshData mesh, Identifier texture, Identifier glowTexture) {
        this.mesh = mesh;
        this.texture = texture;
        this.glowTexture = glowTexture;
    }

    @Override
    public void submit(PoseStack matrices, SubmitNodeCollector queue, int light, int overlay, boolean glint, int outline) {
        ItemDisplayContext context = ItemContext.current;
        boolean firstPerson = context.firstPerson();
        long now = Util.getMillis();
        matrices.pushPose();
        if (firstPerson && mesh.hand != null && context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND) {
            // the hand is a right hand: mirror the whole model for the off hand (item space 0..1)
            matrices.translate(1f, 0f, 0f);
            matrices.scale(-1f, 1f, 1f);
        }
        if (firstPerson && "breathe".equals(mesh.idle)) matrices.translate(0f, MeshData.breatheOffset(now), 0f);
        boolean skinArm = firstPerson && mesh.hand != null && mesh.handSkin;
        if (firstPerson && mesh.hand != null && !mesh.handSkin)
            queue.submitCustomGeometry(matrices, RenderTypes.entityCutout(texture), (entry, vc) -> emit(mesh.hand, entry, vc, light, overlay, -1));
        if (skinArm) {
            // the normal Minecraft arm, with your own skin (OBI skin, Mojang skin or default)
            var player = Minecraft.getInstance().player;
            if (player != null) {
                var skin = player.getSkin();
                MeshData arm = skin.model() == net.minecraft.world.entity.player.PlayerModelType.SLIM && mesh.handSlim != null ? mesh.handSlim : mesh.hand;
                queue.submitCustomGeometry(matrices, RenderTypes.entityTranslucent(skin.body().texturePath()), (entry, vc) -> emit(arm, entry, vc, light, overlay, -1));
            }
        }
        // inspect / swing spins turn only the model in the fingers; the arm above stays where it is
        float spin = firstPerson ? ObiFx.spin : 0f;
        boolean spun = spin != 0f && mesh.spinAt != null;
        if (spun) {
            float[] at = mesh.spinAt, ax = mesh.spinAxis;
            matrices.pushPose();
            matrices.translate(at[0], at[1], at[2]);
            matrices.mulPose(new org.joml.Quaternionf().fromAxisAngleDeg(ax[0], ax[1], ax[2], spin));
            matrices.translate(-at[0], -at[1], -at[2]);
        }
        queue.submitCustomGeometry(matrices, RenderTypes.entityCutout(texture), (entry, vc) -> emit(mesh, entry, vc, light, overlay, -1));
        if (glowTexture != null) {
            int color = "pulse".equals(mesh.idle) ? MeshData.whiteAlpha(MeshData.pulse(now)) : -1;
            queue.submitCustomGeometry(matrices, RenderTypes.entityTranslucentEmissive(glowTexture), (entry, vc) -> emit(mesh, entry, vc, LightCoordsUtil.FULL_BRIGHT, overlay, color));
        }
        if (glint) queue.submitCustomGeometry(matrices, RenderTypes.entityGlint(), (entry, vc) -> emit(mesh, entry, vc, light, overlay, -1));
        if (spun) matrices.popPose();
        matrices.popPose();
    }

    /** Entity layers draw quads: each triangle becomes a quad with its last corner repeated. */
    private static void emit(MeshData m, PoseStack.Pose entry, VertexConsumer vc, int light, int overlay, int color) {
        float[] pos = m.pos, nrm = m.nrm, uv = m.uv;
        int[] idx = m.idx;
        for (int t = 0; t < idx.length; t += 3) {
            for (int k = 0; k < 4; k++) {
                int v = idx[t + Math.min(k, 2)];
                vc.addVertex(entry, pos[v * 3], pos[v * 3 + 1], pos[v * 3 + 2])
                        .setColor(color)
                        .setUv(uv[v * 2], uv[v * 2 + 1])
                        .setOverlay(overlay)
                        .setLight(light)
                        .setNormal(entry, nrm[v * 3], nrm[v * 3 + 1], nrm[v * 3 + 2]);
            }
        }
    }

    @Override
    public void getExtents(Consumer<Vector3fc> consumer) {
        float[] pos = mesh.pos;
        for (int i = 0; i < pos.length; i += 3) consumer.accept(new Vector3f(pos[i], pos[i + 1], pos[i + 2]));
    }

    // ---------------------------------------------------------------- loading
    private record Parsed(String text, MeshData mesh) {}
    /** Minecraft bakes a model once for every item that uses it: they all share one mesh. */
    private static final java.util.Map<String, java.lang.ref.SoftReference<Parsed>> PARSED = new java.util.concurrent.ConcurrentHashMap<>();

    private static MeshData parse(String id, String text) {
        MeshData[] out = new MeshData[1];
        PARSED.compute(id, (k, ref) -> {
            Parsed p = ref == null ? null : ref.get();
            if (p != null && p.text.equals(text)) {
                out[0] = p.mesh;
                return ref;
            }
            MeshData m = MeshData.parse(JsonParser.parseString(text).getAsJsonObject());
            out[0] = m;
            OnyxCosmetics.LOG.info("OBI 3D model '{}' loaded: {} triangles{}", id, m.triangles(), m.hand != null ? (m.handSkin ? " (with Minecraft arm)" : " (with fake hand)") : "");
            return new java.lang.ref.SoftReference<>(new Parsed(text, m));
        });
        return out[0];
    }

    /** Reads and checks the mesh; null if missing or broken (the game then shows its "missing" model). */
    static MeshModel load(String id) {
        var rm = Minecraft.getInstance().getResourceManager();
        Identifier file = Identifier.fromNamespaceAndPath("onyx", "meshes/" + id + ".json");
        try (Reader r = rm.getResourceOrThrow(file).openAsReader()) {
            java.io.StringWriter all = new java.io.StringWriter();
            r.transferTo(all);
            String text = all.toString();
            MeshData m = parse(id, text);
            // bow pull meshes ("<id>-p1") share the texture of their design
            String tex = id.matches(".*-p[1-3]") ? id.substring(0, id.length() - 3) : id;
            Identifier texId = Identifier.fromNamespaceAndPath("onyx", "textures/item/mesh/" + tex + ".png");
            Identifier glowTex = Identifier.fromNamespaceAndPath("onyx", "textures/item/mesh/" + tex + "_glow.png");
            boolean glow = m.glow && rm.getResource(glowTex).isPresent();
            return new MeshModel(m, texId, glow ? glowTex : null);
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI 3D model '{}' could not be loaded: {}", id, e.toString());
            return null;
        }
    }

    public record Unbaked(String id) implements SpecialModelRenderer.Unbaked {
        public static final MapCodec<de.onyx.cosmetics.MeshModel.Unbaked> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.validate(s -> s.matches("[a-z0-9-]{1,43}")
                        ? com.mojang.serialization.DataResult.success(s)
                        : com.mojang.serialization.DataResult.error(() -> "bad ONYX mesh id " + s)).fieldOf("id").forGetter(de.onyx.cosmetics.MeshModel.Unbaked::id)
        ).apply(i, de.onyx.cosmetics.MeshModel.Unbaked::new));

        @Override
        public SpecialModelRenderer<?> bake(SpecialModelRenderer.BakingContext context) {
            return load(id);
        }

        @Override
        public MapCodec<? extends SpecialModelRenderer.Unbaked> type() {
            return CODEC;
        }
    }
}
