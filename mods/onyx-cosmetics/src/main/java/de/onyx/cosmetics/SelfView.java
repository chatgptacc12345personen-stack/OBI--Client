package de.onyx.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;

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
            float v = a.get(i).getAsFloat();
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
        System.arraycopy(HAND_NORMAL, 0, hand, 0, hand.length);
        everyone = false;
        save();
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
        if (i < 0 || armor[i] >= 0.995f || !(state instanceof PlayerEntityRenderState p) || !ObiMenu.isOn(ID)) return 1f;
        MinecraftClient mc = MinecraftClient.getInstance();
        return everyone || mc.player != null && p.id == mc.player.getId() ? armor[i] : 1f;
    }

    /** Moves hand and item in first person; side is 1 for the right arm and -1 for the left. */
    public static void place(MatrixStack m, float side) {
        if (java.util.Arrays.equals(hand, HAND_NORMAL) || !ObiMenu.isOn(ID)) return;
        m.translate(hand[2] * side, hand[3], -hand[1]);
        if (hand[0] == 1f) return;
        // bigger and smaller around the usual spot of the item, not around the camera
        m.translate(0.56f * side, -0.52f, -0.72f);
        m.scale(hand[0], hand[0], hand[0]);
        m.translate(-0.56f * side, 0.52f, 0.72f);
    }
}