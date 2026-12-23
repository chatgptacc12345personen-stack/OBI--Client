package de.onyx.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import de.onyx.cosmetics.fx.HiddenParts;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * How you see yourself: how visible each piece of armour is, and the size and place of your hand and what you
 * hold in first person. Only drawing on this PC; armour protects as always and nobody else sees a difference.
 * Set in the OBI menu in-game, kept in config/obi-cosmetics/selfview.json.
 */
public final class SelfView {
    private SelfView() {}

    /** Id of its card and switch in the OBI menu. */
    static final String ID = "selfview";
    /** Helmet, chestplate, leggings, boots: 0 = hidden, 1 = as always. */
    static final float[] armor = {1f, 1f, 1f, 1f};
    /** Places in {@link #hide}; the first four are the ones of {@link #armor}. */
    static final int HELMET = 0, CHESTPLATE = 1, LEGGINGS = 2, BOOTS = 3, ELYTRA = 4;
    /** Switched off as a whole, whatever its slider says; the slider keeps its value. The helmet takes heads, pumpkins and blocks along. */
    static final boolean[] hide = new boolean[5];
    /** Size, distance, sideways, height of hand and item. */
    static final float[] hand = {1f, 0f, 0f, 0f};
    static final float[] HAND_MIN = {0.4f, -0.3f, -0.4f, -0.4f}, HAND_MAX = {1.6f, 0.7f, 0.4f, 0.4f}, HAND_NORMAL = {1f, 0f, 0f, 0f};
    /** Armour of other players too. */
    static boolean everyone;

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics").resolve("selfview.json");
    }

    static void load() {
        try {
            if (!Files.isRegularFile(file())) return;
            JsonObject o = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
            HiddenParts.read(o, hide);
            read(o, "armor", armor, new float[]{0, 0, 0, 0}, new float[]{1, 1, 1, 1});
            read(o, "hand", hand, HAND_MIN, HAND_MAX);
            everyone = SkyConfig.bool(o, "everyone", false);
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI: armour and hand settings could not be read: {}", e.toString());
        }
    }

    private static void read(JsonObject o, String k, float[] into, float[] lo, float[] hi) {
        if (!o.has(k) || !o.get(k).isJsonArray()) return;
        JsonArray a = o.getAsJsonArray(k);
        for (int i = 0; i < into.length && i < a.size(); i++) {
            float v;
            try {
                v = a.get(i).getAsFloat();
            } catch (RuntimeException e) {
                continue; // not a number: this one stays as it is
            }
            if (Float.isFinite(v)) into[i] = Math.max(lo[i], Math.min(hi[i], v));
        }
    }

    static void save() {
        JsonObject o = new JsonObject();
        JsonArray a = new JsonArray(), h = new JsonArray();
        for (float v : armor) a.add(v);
        for (float v : hand) h.add(v);
        o.add("armor", a);
        o.add("hand", h);
        o.add("hide", HiddenParts.write(hide));
        o.addProperty("everyone", everyone);
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), o.toString());
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI: armour and hand settings could not be saved: {}", e.toString());
        }
    }

    static void reset() {
        java.util.Arrays.fill(armor, 1f);
        java.util.Arrays.fill(hide, false);
        System.arraycopy(HAND_NORMAL, 0, hand, 0, hand.length);
        everyone = false;
        save();
    }

    /** Only the armour as Minecraft shows it; the hand stays. */
    static void resetArmor() {
        java.util.Arrays.fill(armor, 1f);
        java.util.Arrays.fill(hide, false);
        everyone = false;
        save();
    }

    /** A slider of the armour: in steps of 5 %, and what was hidden comes back. */
    static void setArmor(int i, float v) {
        armor[i] = Math.round(v * 20f) / 20f;
        if (v > 0f) hide[i] = false;
    }

    /** 0..1: how visible this piece is drawn; 1 for everyone it does not concern. */
    public static float armor(EntityRenderState state, EquipmentSlot slot) {
        int i = switch (slot) {
            case HEAD -> 0;
            case CHEST -> 1;
            case LEGS -> 2;
            case FEET -> 3;
            default -> -1;
        };
        if (i < 0) return 1f;
        float a = HiddenParts.shown(hide[i], armor[i]);
        return a >= 0.995f || !concerns(state) ? 1f : a;
    }

    /** True when the elytra on this back is not drawn. */
    public static boolean elytraHidden(EntityRenderState state) {
        return hide[ELYTRA] && concerns(state);
    }

    /** True when the head, pumpkin or block worn as a helmet is not drawn: it cannot be see-through, so it goes with the switch and at 0 %. */
    public static boolean headItemHidden(EntityRenderState state) {
        return HiddenParts.gone(armor(state, EquipmentSlot.HEAD));
    }

    /** Yourself, or every player with "everyone"; never armour stands and mobs. */
    private static boolean concerns(EntityRenderState state) {
        if (!(state instanceof AvatarRenderState p) || !ObiMenu.isOn(ID)) return false;
        Minecraft mc = Minecraft.getInstance();
        return everyone || mc.player != null && p.id == mc.player.getId();
    }

    /** Moves hand and item in first person; side is 1 for the right arm and -1 for the left. */
    public static void place(PoseStack m, float side) {
        if (java.util.Arrays.equals(hand, HAND_NORMAL) || !ObiMenu.isOn(ID)) return;
        m.translate(hand[2] * side, hand[3], -hand[1]);
        if (hand[0] == 1f) return;
        // bigger and smaller around the usual spot of the item, not around the camera
        m.translate(0.56f * side, -0.52f, -0.72f);
        m.scale(hand[0], hand[0], hand[0]);
        m.translate(-0.56f * side, 0.52f, 0.72f);
    }
}