package de.onyx.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.util.ModelIdentifier;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;

/**
 * 1.21.3 and older have no item model definitions (assets/<ns>/items/*.json, new in 1.21.4) and no special
 * models. The OBI resource pack from the launcher still writes them; this class reads the part of that format
 * the launcher uses and answers, for an item in a display context, what to draw instead of the vanilla model:
 * an OBI 3D mesh (with the display transforms of its base model) or an own block-style model.
 * Supported: minecraft:model, minecraft:special with onyx:mesh, minecraft:select on display_context,
 * minecraft:condition on using_item, minecraft:range_dispatch on use_duration. Anything else stays vanilla.
 */
public final class LegacyItems {
    private LegacyItems() {}

    /** What an item definition gives for one draw. */
    public sealed interface Pick permits Mesh, Model {}

    /** An OBI 3D mesh; base = the vanilla model whose display transforms (hand, GUI …) it uses. */
    public record Mesh(String id, Identifier base) implements Pick {}

    /** A plain block-style model, e.g. onyx:item/<design>. */
    public record Model(Identifier id) implements Pick {}

    /** The holder for this draw: is it using this item right now, and for how many ticks. */
    public record Use(boolean using, int ticks) {
        public static final Use NONE = new Use(false, 0);
    }

    /** The holder of the item drawn right now: first person (entity) or third person (render state and arm). */
    public static final ThreadLocal<net.minecraft.entity.LivingEntity> HOLDER = new ThreadLocal<>();
    public static final ThreadLocal<net.minecraft.client.render.entity.state.LivingEntityRenderState> HOLDER_STATE = new ThreadLocal<>();
    public static final ThreadLocal<net.minecraft.util.Arm> HOLDER_ARM = new ThreadLocal<>();

    /** Is the holder of this draw using the item, and since how many ticks (bow pulling). */
    public static Use use(ItemStack stack) {
        var e = HOLDER.get();
        if (e != null) return e.isUsingItem() && e.getActiveItem() == stack ? new Use(true, e.getItemUseTime()) : Use.NONE;
        if (HOLDER_STATE.get() instanceof net.minecraft.client.render.entity.state.BipedEntityRenderState b && b.isUsingItem && HOLDER_ARM.get() != null) {
            var usingArm = b.activeHand == net.minecraft.util.Hand.MAIN_HAND ? b.mainArm : b.mainArm.getOpposite();
            if (usingArm == HOLDER_ARM.get()) return new Use(true, b.itemUseTime);
        }
        return Use.NONE;
    }

    private interface Node {
        Pick pick(ModelTransformationMode mode, Use use);
    }

    private static Map<Identifier, Node> defs = Map.of();
    private static final Map<String, MeshModel> MESHES = new HashMap<>();
    private static final Map<Identifier, BakedModel> BASES = new HashMap<>();

    /** Reads all item definitions again (called after every resource reload). */
    public static void reload(ResourceManager rm) {
        Map<Identifier, Node> out = new HashMap<>();
        rm.findResources("items", id -> id.getPath().endsWith(".json")).forEach((file, res) -> {
            String path = file.getPath();
            Identifier key = Identifier.of(file.getNamespace(), path.substring("items/".length(), path.length() - ".json".length()));
            try (Reader r = res.getReader()) {
                JsonElement root = JsonParser.parseReader(r);
                if (root.isJsonObject() && root.getAsJsonObject().has("model")) {
                    Node n = node(root.getAsJsonObject().get("model"));
                    if (n != null) out.put(key, n);
                }
            } catch (Exception e) {
                OnyxCosmetics.LOG.warn("OBI: item definition {} not readable: {}", file, e.toString());
            }
        });
        defs = out;
        MESHES.clear();
        BASES.clear();
        if (!out.isEmpty()) OnyxCosmetics.LOG.info("OBI: {} item definitions for this version read", out.size());
    }

    /** The OBI choice for this item, or null for the vanilla model. */
    public static Pick pick(ItemStack stack, ModelTransformationMode mode, Use use) {
        if (stack.isEmpty() || defs.isEmpty()) return null;
        Identifier key = stack.get(DataComponentTypes.ITEM_MODEL);
        Node n = key != null ? defs.get(key) : null;
        if (n == null) return null;
        Pick p = n.pick(mode, use);
        // a vanilla model from the definition is what the game draws anyway (with its own bow pulling)
        if (p instanceof Model m && !m.id().getNamespace().equals("onyx")) return null;
        return p;
    }

    /** The 3D mesh with this id (null if missing or broken, then the vanilla model stays). */
    public static MeshModel mesh(String id) {
        return MESHES.computeIfAbsent(id, MeshModel::load);
    }

    /** The baked model for an item model id like minecraft:item/diamond_sword or onyx:item/<design>. */
    public static BakedModel baked(Identifier modelId) {
        return BASES.computeIfAbsent(modelId, id -> {
            String p = id.getPath();
            if (!p.startsWith("item/")) return null;
            BakedModel m = MinecraftClient.getInstance().getBakedModelManager().getModel(ModelIdentifier.ofInventoryVariant(id.withPath(p.substring(5))));
            return m == MinecraftClient.getInstance().getBakedModelManager().getMissingModel() ? null : m;
        });
    }

    // ------------------------------------------------------------------ format

    private static Node node(JsonElement e) {
        if (e == null || !e.isJsonObject()) return null;
        JsonObject o = e.getAsJsonObject();
        String type = str(o, "type");
        if (type == null) return null;
        switch (type.startsWith("minecraft:") ? type.substring(10) : type) {
            case "model" -> {
                Identifier id = Identifier.tryParse(str(o, "model"));
                if (id == null) return null;
                Pick p = new Model(id);
                return (mode, use) -> p;
            }
            case "special" -> {
                JsonObject m = o.has("model") && o.get("model").isJsonObject() ? o.getAsJsonObject("model") : null;
                Identifier base = Identifier.tryParse(str(o, "base"));
                String id = m != null ? str(m, "id") : null;
                if (m == null || !"onyx:mesh".equals(str(m, "type")) || base == null || id == null || !id.matches("[a-z0-9-]{1,43}")) return null;
                Pick p = new Mesh(id, base);
                return (mode, use) -> p;
            }
            case "select" -> {
                if (!"minecraft:display_context".equals(str(o, "property"))) return null;
                List<Map.Entry<List<String>, Node>> cases = new ArrayList<>();
                if (o.has("cases") && o.get("cases").isJsonArray()) {
                    for (JsonElement c : o.getAsJsonArray("cases")) {
                        if (!c.isJsonObject()) continue;
                        JsonElement when = c.getAsJsonObject().get("when");
                        List<String> names = new ArrayList<>();
                        if (when != null && when.isJsonArray()) for (JsonElement w : (JsonArray) when) names.add(w.getAsString());
                        else if (when != null && when.isJsonPrimitive()) names.add(when.getAsString());
                        cases.add(Map.entry(names, node(c.getAsJsonObject().get("model"))));
                    }
                }
                Node fallback = node(o.get("fallback"));
                return (mode, use) -> {
                    for (var c : cases) if (c.getKey().contains(mode.asString())) return c.getValue() != null ? c.getValue().pick(mode, use) : null;
                    return fallback != null ? fallback.pick(mode, use) : null;
                };
            }
            case "condition" -> {
                if (!"minecraft:using_item".equals(str(o, "property"))) return null;
                Node yes = node(o.get("on_true")), no = node(o.get("on_false"));
                return (mode, use) -> {
                    Node n = use.using() ? yes : no;
                    return n != null ? n.pick(mode, use) : null;
                };
            }
            case "range_dispatch" -> {
                if (!"minecraft:use_duration".equals(str(o, "property"))) return null;
                float scale = o.has("scale") ? o.get("scale").getAsFloat() : 1f;
                List<Map.Entry<Float, Node>> entries = new ArrayList<>();
                if (o.has("entries") && o.get("entries").isJsonArray()) {
                    for (JsonElement c : o.getAsJsonArray("entries")) {
                        if (!c.isJsonObject() || !c.getAsJsonObject().has("threshold")) continue;
                        entries.add(Map.entry(c.getAsJsonObject().get("threshold").getAsFloat(), node(c.getAsJsonObject().get("model"))));
                    }
                }
                entries.sort(Map.Entry.comparingByKey());
                Node fallback = node(o.get("fallback"));
                return (mode, use) -> {
                    // like vanilla: the entry with the highest threshold not above the value, else the fallback
                    float v = (use.using() ? use.ticks() : 0) * scale;
                    Node n = fallback;
                    for (var en : entries) if (en.getKey() <= v) n = en.getValue();
                    return n != null ? n.pick(mode, use) : null;
                };
            }
            default -> {
                return null;
            }
        }
    }

    private static String str(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e != null && e.isJsonPrimitive() ? e.getAsString() : null;
    }
}
