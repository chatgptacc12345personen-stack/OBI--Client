package de.onyx.cosmetics;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.onyx.cosmetics.fx.WingMotion;
import de.onyx.cosmetics.wear.Mesh;
import de.onyx.cosmetics.wear.Raster;
import de.onyx.cosmetics.wear.Wardrobe;
import de.onyx.cosmetics.wear.Wear;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * What you wear from the wardrobe (config/obi-cosmetics/wardrobe.json): drawn on your own player in the
 * world and in the inventory, and on your figure in the OBI menus. Other OBI players see it too ({@link ObiPeers}).
 */
public final class Outfit {
    private Outfit() {}

    private static final Identifier WHITE = Identifier.of("obi", "textures/entity/white.png");
    private static final int FULL = 0xF000F0;
    private static EnumMap<Wear.Slot, Wear> worn;

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics").resolve("wardrobe.json");
    }

    private static EnumMap<Wear.Slot, Wear> worn() {
        if (worn == null) {
            worn = new EnumMap<>(Wear.Slot.class);
            try {
                if (Files.isRegularFile(file())) {
                    JsonObject o = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
                    for (Wear.Slot s : Wear.Slot.values()) {
                        Wear w = o.has(s.name()) ? Wardrobe.get(s, o.get(s.name()).getAsString()) : null;
                        if (w != null) worn.put(s, w);
                    }
                }
            } catch (Exception e) {
                OnyxCosmetics.LOG.warn("OBI: could not read the wardrobe: {}", e.toString());
            }
        }
        return worn;
    }

    static Wear of(Wear.Slot s) {
        if (s == Wear.Slot.SET) {
            for (Wear w : Wardrobe.of(s)) if (w.pieces().size() == worn().size() && w.pieces().stream().allMatch(p -> worn().get(p.slot) == p)) return w;
            return null;
        }
        return worn().get(s);
    }

    /** Tried on in the menus, without owning it. */
    static Wear trying;

    static void stopTrying() {
        if (trying == null) return;
        trying = null;
        ObiShop.calm();
        ObiShop.version++;
    }

    /** What your figure in the menus wears. */
    private static Iterable<Wear> shown() {
        EnumMap<Wear.Slot, Wear> m = trying != null && trying.slot == Wear.Slot.SET ? new EnumMap<>(Wear.Slot.class) : new EnumMap<>(worn());
        m.values().removeIf(w -> !ObiShop.may(w));
        if (trying != null) for (Wear w : trying.slot == Wear.Slot.SET ? trying.pieces() : List.of(trying)) m.put(w.slot, w);
        return m.values();
    }

    /** What you wore there last, until the game ends: the switch of a place puts it on again. */
    static final EnumMap<Wear.Slot, Wear> last = new EnumMap<>(Wear.Slot.class);
    private static EnumMap<Wear.Slot, Wear> before;
    private static long beforeUntil;

    /** All of it is about to change: can be taken back for a few seconds. */
    private static void remember() {
        last.putAll(worn());
        before = worn().isEmpty() ? null : new EnumMap<>(worn());
        beforeUntil = Util.getMeasuringTimeMs() + 5000;
    }

    /** Game tests: reads the file again, as after a restart. */
    static void forget() {
        worn = null;
    }

    static boolean undoable() {
        return before != null && Util.getMeasuringTimeMs() < beforeUntil;
    }

    static void undo() {
        if (!undoable()) return;
        stopTrying();
        worn = before;
        before = null;
        save();
    }

    static boolean has(Wear.Slot s) {
        return of(s) != null;
    }

    /** Your wardrobe cape hangs there, so no other cape is drawn. */
    public static boolean cape(PlayerEntityRenderState s) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ObiPeers.Peer peer = ObiPeers.of(s);
        if (peer != null) return peer.look.containsKey(Wear.Slot.CAPE);
        if (mc.player == null || s.id != mc.player.getId()) return false;
        if (trying != null) for (Wear w : shown()) if (w.slot == Wear.Slot.CAPE) return true;
        return has(Wear.Slot.CAPE) && ObiShop.may(of(Wear.Slot.CAPE));
    }

    /** Puts something on (null = takes it off) and remembers it; what is not yours is only tried on. */
    static void wear(Wear.Slot s, Wear w) {
        if (w != null && !ObiShop.may(w)) {
            if (trying == w) stopTrying();
            else {
                trying = w;
                ObiShop.calm();
                ObiShop.version++;
            }
            return;
        }
        stopTrying();
        if (s == Wear.Slot.SET) remember();
        else {
            before = null;
            if (worn().containsKey(s)) last.put(s, worn().get(s));
        }
        if (s == Wear.Slot.SET) {
            worn().clear();
            if (w != null) for (Wear p : w.pieces()) worn().put(p.slot, p);
        } else if (w == null) worn().remove(s);
        else worn().put(s, w);
        save();
    }

    static void clear() {
        stopTrying();
        remember();
        worn().clear();
        save();
    }

    /** A surprise: something in most places, wings or something else on the back. */
    static void random() {
        Random r = new Random();
        stopTrying();
        remember();
        worn().clear();
        Wear.Slot behind = new Wear.Slot[]{Wear.Slot.WINGS, Wear.Slot.WINGS, Wear.Slot.CAPE, Wear.Slot.BACK}[r.nextInt(4)];
        for (Wear.Slot s : Wear.Slot.values()) {
            boolean onBack = s == Wear.Slot.WINGS || s == Wear.Slot.CAPE || s == Wear.Slot.BACK;
            if (s == Wear.Slot.SET || (onBack ? s != behind : r.nextInt(5) < 2)) continue;
            List<Wear> l = new java.util.ArrayList<>(Wardrobe.of(s));
            l.removeIf(w -> !ObiShop.may(w));
            if (!l.isEmpty()) worn().put(s, l.get(r.nextInt(l.size())));
        }
        save();
    }

    /** What others may see on you: {SLOT: id}. */
    static JsonObject look() {
        JsonObject o = new JsonObject();
        worn().forEach((s, w) -> {
            if (ObiShop.may(w)) o.addProperty(s.name(), w.id);
        });
        return o;
    }

    private static void save() {
        try {
            JsonObject o = new JsonObject();
            worn().forEach((s, w) -> o.addProperty(s.name(), w.id));
            Files.createDirectories(file().getParent());
            Files.writeString(file(), o.toString());
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI: could not save the wardrobe: {}", e.toString());
        }
    }

    // ------------------------------------------------------------------ drawing

    private static RenderLayer layer(boolean glass) {
        return glass ? RenderLayers.entityTranslucentEmissive(WHITE) : RenderLayers.entityCutoutNoCull(WHITE);
    }

    /** For flat coloured quads (wings, crown) under a shader pack: packs drop the layer without a texture, this one they draw. */
    static RenderLayer packLayer() {
        return layer(false);
    }

    static void packCorner(MatrixStack.Entry e, VertexConsumer vc, float x, float y, float z, int argb) {
        boolean lit = true;
        int light = FULL;
        Vector3f v = new Vector3f();
        e.transformNormal(0f, -1f, 0f, v);
        float vx = v.x, vy = v.y, vz = v.z;
        Matrix4f here = e.getPositionMatrix();
        here.transformPosition(x, y, z, v);
        vc.vertex(v.x, v.y, v.z, argb, 0.5f, 0.5f, OverlayTexture.DEFAULT_UV, lit ? FULL : light, vx, vy, vz);
    }

    private static float time() {
        return Util.getMeasuringTimeMs() % 3_600_000L / 1000f;
    }

    /** Draws quads with their corners turning the right way (Minecraft lights the back of a quad from the other side). */
    private static final class Pen implements Mesh.Sink {
        private final MatrixStack.Entry e;
        private final VertexConsumer vc;
        private final int light;
        private final boolean glass, menu, cull;
        private final float[] p = new float[12];
        private final Vector3f v = new Vector3f(), up = new Vector3f();
        private int k;

        Pen(MatrixStack.Entry e, VertexConsumer vc, int light, boolean glass, boolean menu) {
            this.e = e;
            this.vc = vc;
            this.light = light;
            this.glass = glass;
            this.menu = menu;
            cull = !menu && !glass && MinecraftClient.getInstance().currentScreen == null;
            e.transformNormal(0f, -1f, 0f, up);
        }

        @Override
        public void corner(float x, float y, float z, float nx, float ny, float nz, int argb, boolean glow) {
            p[k++] = x;
            p[k++] = y;
            p[k++] = z;
            if (k < 12) return;
            k = 0;
            if (cull) {
                // turned away from the camera (which is at 0): the near side covers it anyway
                e.getPositionMatrix().transformPosition(p[0], p[1], p[2], v);
                float cx = v.x, cy = v.y, cz = v.z;
                e.transformNormal(nx, ny, nz, v);
                if (cx * v.x + cy * v.y + cz * v.z > 0.02f) return;
            }
            float ax = p[3] - p[0], ay = p[4] - p[1], az = p[5] - p[2], bx = p[6] - p[3], by = p[7] - p[4], bz = p[8] - p[5];
            boolean turn = (ay * bz - az * by) * nx + (az * bx - ax * bz) * ny + (ax * by - ay * bx) * nz < 0;
            // what shines by itself is lit like a top side, so Minecraft's shading never darkens it
            boolean lit = glow || glass;
            if (menu && !lit) {
                // Minecraft's menu light leaves fronts and backs very dark: friendlier light of its own
                e.transformNormal(nx, ny, nz, v);
                float q = Math.min(1f, 0.6f + 0.3f * Math.abs(v.z) + 0.3f * Math.max(0f, -v.y) + 0.08f * Math.max(0f, -v.x));
                argb = argb & 0xFF000000 | (int) ((argb >> 16 & 255) * q) << 16 | (int) ((argb >> 8 & 255) * q) << 8 | (int) ((argb & 255) * q);
                lit = true;
            }
            // whole corners in one call: Minecraft writes those several times faster, an outfit has thousands
            if (lit) v.set(up);
            else e.transformNormal(nx, ny, nz, v);
            float vx = v.x, vy = v.y, vz = v.z;
            Matrix4f m = e.getPositionMatrix();
            for (int i = 0; i < 4; i++) {
                int o = (turn ? 3 - i : i) * 3;
                m.transformPosition(p[o], p[o + 1], p[o + 2], v);
                vc.vertex(v.x, v.y, v.z, argb, 0.5f, 0.5f, OverlayTexture.DEFAULT_UV, lit ? FULL : light, vx, vy, vz);
            }
        }
    }

    private static Matrix4f joint(net.minecraft.client.model.ModelPart p) {
        MatrixStack m = new MatrixStack();
        p.applyTransform(m);
        return new Matrix4f(m.peek().getPositionMatrix());
    }

    private static Wear.Now now(PlayerEntityModel m, float run, float air, double flap) {
        return new Wear.Now(time(), run, air, flap, joint(m.head), joint(m.body), joint(m.leftArm), joint(m.rightArm), joint(m.leftLeg), joint(m.rightLeg));
    }

    private static final WingMotion wings = new WingMotion();

    /** On your own player (world, inventory) and on other OBI players near you. */
    static void world(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState s, PlayerEntityModel model) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || s.invisible || s.spectator) return;
        boolean mine = s.id == mc.player.getId();
        ObiPeers.Peer peer = mine ? null : ObiPeers.of(s);
        // what you try on in the menu is on you as well, for your eyes only
        Iterable<Wear> look = mine ? trying != null ? shown() : worn().values() : peer == null ? null : peer.look.values();
        if (look == null || !look.iterator().hasNext()) return;
        boolean flies = s.isGliding || !s.hasVehicle && !(mine ? mc.player : mc.world.getEntityById(s.id)).isOnGround();
        WingMotion move = mine ? wings : peer.wings;
        move.step(Util.getMeasuringTimeMs(), s.limbSwingAmplitude, flies);
        Wear.Now c = now(model, move.run(), move.air(), move.phase());
        boolean lying = s.isGliding || s.isSwimming || s.usingRiptide || s.sleepingDirection != null || s.deathTime > 0;
        boolean elytra = s.equippedChestStack.isOf(Items.ELYTRA);
        for (Wear w : look) {
            if (mine && trying == null && !ObiShop.may(w)) continue;
            boolean ground = w.slot == Wear.Slot.AURA || w.slot == Wear.Slot.PET;
            if (ground && lying || elytra && (w.slot == Wear.Slot.WINGS || w.slot == Wear.Slot.CAPE)) continue;
            matrices.push();
            if (ground && s.isInSneakingPose) matrices.translate(0f, -0.125f, 0f); // a sneaking player is drawn a bit lower
            for (int g = 0; g < 2; g++) {
                boolean glass = g == 1;
                if (w.has(glass)) queue.submitCustom(matrices, layer(glass), (entry, vc) -> w.draw(c, glass, new Pen(entry, vc, light, glass, false)));
            }
            matrices.pop();
        }
    }

    /** On your figure in the OBI menus (other figures stay as they are). */
    public static void figure(PlayerEntityModel m, MatrixStack matrices, VertexConsumerProvider.Immediate out) {
        if (!ObiActor.own(m) || worn().isEmpty() && trying == null) return;
        Iterable<Wear> shown = shown();
        Wear.Now c = now(m, 0f, 0f, Util.getMeasuringTimeMs() / 1000.0 * WingMotion.IDLE);
        for (int g = 0; g < 2; g++) {
            VertexConsumer vc = out.getBuffer(layer(g == 1));
            for (Wear w : shown) w.draw(c, g == 1, new Pen(matrices.peek(), vc, FULL, g == 1, true));
        }
    }

    // ------------------------------------------------------------------ pictures

    static final int PW = 232, PH = 184;
    /** The last pictures that were looked at; older ones free their memory. */
    private static final Map<Wear, ObiImages.Image> PICTURES = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Wear, ObiImages.Image> e) {
            if (size() <= 140) return false;
            MinecraftClient.getInstance().getTextureManager().destroyTexture(e.getValue().id());
            return true;
        }
    };
    private static long madeAt;

    /** A picture of it for the cards, or null while it is not painted yet (one at a time, so nothing stutters). */
    static ObiImages.Image picture(Wear w) {
        return picture(w, true);
    }

    /** paint false: only if it is there already. */
    static ObiImages.Image picture(Wear w, boolean paint) {
        ObiImages.Image i = PICTURES.get(w);
        if (i != null || !paint) return i;
        long t = Util.getMeasuringTimeMs();
        if (t - madeAt < 12) return null;
        Matrix4f head = new Matrix4f(), body = new Matrix4f();
        Wear.Now c = new Wear.Now(2.6f, 0f, 0f, head, body);
        boolean back = ObiWardrobe.back(w.slot);
        Raster r = new Raster(PW * 2, PH * 2);
        float yaw = back ? 205 : 28;
        if (w.slot == Wear.Slot.AURA || w.slot == Wear.Slot.SET || w.slot == Wear.Slot.SHOULDER || w.slot == Wear.Slot.HANDS) {
            switch (w.slot) {
                case SHOULDER -> r.look(25, -14, 0, 0.12f, 250);
                case HANDS -> r.look(25, -10, 0, 0.5f, 250);
                default -> r.look(25, -14, 0, 0.45f, w.slot == Wear.Slot.SET ? 140 : 158);
            }
            r.dummy();
        } else r.frame(w, c, yaw, w.slot == Wear.Slot.HALO ? -22 : -12, 14);
        r.draw(w, c);
        NativeImage img = new NativeImage(PW, PH, false);
        for (int y = 0; y < PH; y++) for (int x = 0; x < PW; x++) {
            int a = 0, red = 0, green = 0, blue = 0;
            for (int k = 0; k < 4; k++) {
                int p = r.px[(y * 2 + k / 2) * PW * 2 + x * 2 + k % 2], q = p >>> 24;
                a += q;
                red += (p >> 16 & 255) * q;
                green += (p >> 8 & 255) * q;
                blue += (p & 255) * q;
            }
            img.setColorArgb(x, y, a == 0 ? 0 : (a / 4) << 24 | (red / a) << 16 | (green / a) << 8 | blue / a);
        }
        Identifier id = Identifier.of("obi", "gui/wear/" + w.slot.name().toLowerCase(Locale.ROOT) + "_" + w.id);
        MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "obi_wear", img));
        i = new ObiImages.Image(id, PW, PH);
        PICTURES.put(w, i);
        madeAt = Util.getMeasuringTimeMs();
        return i;
    }

    static String name(Wear w) {
        return Ui.tr(w.de, w.en);
    }

    static String name(Wear.Slot s) {
        return Ui.tr(s.de, s.en);
    }

    static String icon(Wear.Slot s) {
        return switch (s) {
            case SET -> "shirt";
            case NECK -> "necklace";
            case CAPE -> "cape";
            case SHOULDER -> "pauldron";
            case HANDS -> "glove";
            case FEET -> "shoe";
            case WINGS -> "wings";
            case HALO -> "halo";
            case HAT -> "crown";
            case FACE -> "eye";
            case BACK -> "backpack";
            case PET -> "paw";
            case AURA -> "ripple";
        };
    }
}
