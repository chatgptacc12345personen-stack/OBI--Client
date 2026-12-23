package de.onyx.cosmetics;

import de.onyx.cosmetics.fx.SkyPaint;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import de.onyx.cosmetics.wear.Wardrobe;
import de.onyx.cosmetics.wear.Wear;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ResolvableProfile;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The pictures of features and pages: real items, your own designs, your own skin, sky and crosshair. */
final class MenuPictures {
    private MenuPictures() {}

    /** Turned a little to the side. */
    static final float YAW = -0.55f;
    /** Numbers of the pictures (Still): features, the dock, lists. */
    private static final int FEATURE = 0, DOCK = 100, BIG = 200;
    static final int LIST = 300;
    /** Drawn by scripts/make-menu-items.mjs. */
    static final ItemStack MOD = drawn("puzzle");
    private static final ItemStack LEVER = drawn("lever"), PURPLE_SWORD = drawn("sword"), SLASH = drawn("slash"), LENS = drawn("lens"), SHIELD = drawn("shield"),
        PLAYER_A = drawn("player_a"), PLAYER_B = drawn("player_b"), PLAYER_BACK = drawn("player_back");
    private static final ItemStack GRASS = ObiItems.stack(Items.GRASS_BLOCK), STORE = ObiItems.stack(Items.CHEST), CHEST = ObiItems.stack(Items.DIAMOND_CHESTPLATE),
        JACKET = ObiItems.stack(Items.LEATHER_CHESTPLATE), BOOTS = ObiItems.stack(Items.LEATHER_BOOTS), PAINTING = ObiItems.stack(Items.PAINTING),
        APPLE = ObiItems.stack(Items.GOLDEN_APPLE), SPYGLASS = ObiItems.stack(Items.SPYGLASS), ELYTRA = ObiItems.stack(Items.ELYTRA);

    static {
        JACKET.set(DataComponents.DYED_COLOR, new DyedItemColor(0xE0A0FF));
    }

    private static ItemStack drawn(String name) {
        ItemStack st = ObiItems.stack(Items.STICK);
        st.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("obi", "menu/" + name));
        return st;
    }

    private static ItemStack sword, head;
    private static boolean headOwn;

    /** The menu opens, or a design was chosen: look again what is yours. */
    static void refresh() {
        sword = own("blade");
        head = null;
        Still.version++;
    }

    private static ItemStack own(String slot) {
        String cur = Weapons.current(slot);
        for (Weapons.W w : Weapons.list(slot)) if (w.id().equals(cur)) return Weapons.preview(slot, w);
        return Weapons.preview(slot, null);
    }

    /** Turns while the mouse is over it, else stands still. */
    static float yaw(boolean over) {
        if (!over) return YAW;
        long t = Kit.ms();
        if (t - seen > 100) since = t; // it begins to turn from where it stood
        seen = t;
        return YAW + (t - since) / 1000f;
    }

    private static long since, seen;

    /** The shield of the item guard. */
    static void shield(GuiGraphicsExtractor g, float cx, float cy, float size, float a) {
        Still.draw(g, SHIELD, cx, cy, size, 1f, YAW, BIG + 99, null, a);
    }

    /** Your head, with the skin from OBI Studio if you use one. */
    private static ItemStack head() {
        Minecraft mc = Minecraft.getInstance();
        boolean own = Visuals.current != null && Visuals.current.skin;
        if (head != null && headOwn == own) return head;
        headOwn = own;
        head = ObiItems.stack(Items.PLAYER_HEAD);
        ResolvableProfile p = ResolvableProfile.createResolved(mc.getGameProfile());
        if (own) {
            JsonObject o = new JsonObject();
            o.addProperty("name", mc.getUser().getName());
            o.addProperty("texture", "obi:entity/skin");
            p = ResolvableProfile.CODEC.parse(JsonOps.INSTANCE, o).result().orElse(p);
        }
        head.set(DataComponents.PROFILE, p);
        return head;
    }

    private static void head(GuiGraphicsExtractor g, float cx, float cy, float size, float zoom, float yaw, int number, float a) {
        Still.draw(g, head(), cx, cy, size, zoom, yaw, number, ObiActor.texture(), a);
    }

    // ------------------------------------------------------------------ features

    /** The picture of a feature; k = 1 on the tiles (about 100 high), zoom grows it without drawing it anew. */
    static void feature(GuiGraphicsExtractor g, String id, float cx, float cy, float k, float zoom, boolean over, float a) {
        int n = (k == 1f ? FEATURE : BIG) + 2 * Features.ALL.indexOf(Features.of(id));
        Minecraft mc = Minecraft.getInstance();
        float s = k * zoom;
        Visuals v = Visuals.current;
        switch (id) {
            case "sky" -> sky(g, "feature", cx, cy, 132, 88, s, a);
            case "crosshair" -> crosshair(g, v, cx, cy, 78 * s, a);
            case "outline" -> {
                Still.draw(g, GRASS, cx, cy, 74 * k, zoom, YAW, n, null, a);
                edges(g, cx, cy, 74 * s, YAW, 0xFF000000 | (v != null && v.outline ? v.outlineColor : LiquidGlass.VIOLET), a);
            }
            case "swing" -> {
                Still.draw(g, SLASH, cx - 6 * s, cy - 22 * s, 88 * k, zoom, YAW, n + 1, null, a);
                Still.draw(g, sword, cx, cy + 8 * s, 100 * k, zoom, YAW, n, null, a);
            }
            case "inspect" -> {
                Still.draw(g, sword, cx - 6 * s, cy, 100 * k, zoom, yaw(over), n, null, a);
                Still.draw(g, LENS, cx + 18 * s, cy + 12 * s, 78 * k, zoom, YAW, n + 1, null, a);
            }
            case SelfView.ID -> {
                ItemStack worn = mc.player == null ? ItemStack.EMPTY : mc.player.getItemBySlot(EquipmentSlot.CHEST);
                Still.draw(g, worn.isEmpty() ? CHEST : worn, cx, cy, 104 * k, zoom, YAW, n, null, a);
            }
            case ItemScale.ID -> {
                Still.draw(g, APPLE, cx + 18 * s, cy - 4 * s, 96 * k, zoom, YAW, n, null, a);
                Still.draw(g, APPLE, cx - 42 * s, cy + 26 * s, 42 * k, zoom, YAW, n + 1, null, a);
            }
            case Zoom.ID -> Still.draw(g, SPYGLASS, cx, cy, 100 * k, zoom, YAW, n, null, a);
            case Features.GUARD -> {
                Still.draw(g, ELYTRA, cx - 8 * s, cy - 4 * s, 100 * k, zoom, YAW, n, null, a);
                Still.draw(g, SHIELD, cx + 26 * s, cy + 18 * s, 62 * k, zoom, YAW, n + 1, null, a);
            }
            case "back" -> {
                Still.draw(g, PLAYER_BACK, cx, cy, 108 * k, zoom, YAW, n, null, a);
                Still.draw(g, sword, cx, cy - 6 * s, 66 * k, zoom, YAW, n + 1, null, a);
            }
            case "wings", "cape", "crown" -> worn(g, id, cx, cy, 150 * s, a);
            case "skin" -> head(g, cx, cy, 80 * k, zoom, YAW, n, a);
            case ObiPeers.ID -> {
                Still.draw(g, PLAYER_B, cx + 28 * s, cy - 2 * s, 92 * k, zoom, -YAW, n + 1, null, a);
                Still.draw(g, PLAYER_A, cx - 24 * s, cy + 2 * s, 102 * k, zoom, YAW, n, null, a);
            }
            case "jump" -> circles(g, cx, cy, s, 0xFF000000 | (v != null && v.fx.jump ? v.fx.jumpColor : 0x22D3EE), a);
            case "steps" -> {
                int c = v != null && v.fx.steps ? v.fx.stepsColor : LiquidGlass.VIOLET;
                for (int i = 0; i < 3; i++) flat(g, cx + (i - 1) * 40 * s, cy + (34 - 5 * i) * s, 30 * s, 8 * s, 0xFF000000 | c, a * (0.35f + 0.3f * i));
                Still.draw(g, BOOTS, cx, cy - 8 * s, 84 * k, zoom, YAW, n, null, a);
            }
            default -> {
                ObiImages.Image t = ObiImages.title();
                if (t == null) {
                    Still.draw(g, PAINTING, cx, cy, 104 * k, zoom, YAW, n, null, a);
                    return;
                }
                float w = 128 * s, h = 80 * s, e = 5 * s;
                LiquidGlass.glow(g, cx - w / 2f, cy - h / 2f + 5, w, h, 8, 10, Kit.al(0x80080414, a));
                LiquidGlass.fill(g, cx - w / 2f, cy - h / 2f, w, h, 8 * s, Kit.al(0xFFF3ECFF, a));
                GlassUi.picture(g, t, cx - w / 2f + e, cy - h / 2f + e, w - 2 * e, h - 2 * e, 4 * s, a);
            }
        }
    }

    /** What you wear there, else a simple one of its kind. */
    private static void worn(GuiGraphicsExtractor g, String id, float cx, float cy, float w, float a) {
        Wear.Slot s = Features.wear(id);
        Wear it = Outfit.of(s);
        if (id.equals("crown") && it != null && !crown(it)) it = null;
        if (it == null) {
            List<Wear> all = Wardrobe.of(s);
            it = all.get(0);
            if (id.equals("crown")) for (Wear o : all) if (crown(o)) {
                it = o;
                break;
            }
        }
        ObiImages.Image p = Outfit.picture(it);
        float h = w * Outfit.PH / Outfit.PW;
        if (p != null) GlassUi.picture(g, p, cx - w / 2f, cy - h / 2f, w, h, 0, a);
    }

    private static boolean crown(Wear w) {
        return w.en.toLowerCase(java.util.Locale.ROOT).contains("crown");
    }

    /** Your crosshair, large. */
    private static void crosshair(GuiGraphicsExtractor g, Visuals v, float cx, float cy, float s, float a) {
        LiquidGlass.fill(g, cx - s * 0.62f, cy - s * 0.62f, s * 1.24f, s * 1.24f, s * 0.62f, Kit.al(0x38140A28, a));
        if (a < 0.5f) return; // it cannot fade
        var m = g.pose();
        boolean own = v != null && !v.crosshair.equals("vanilla") && !v.crosshair.equals("none");
        float sf = Soft.sf(), reach = own ? v.crosshair.equals("pixel") ? v.crosshairPixelSize / 2f + 1 : v.crosshairGap + 2f * v.crosshairSize * 0.6f + v.crosshairThickness + 1 : 7.5f;
        if (own && v.crosshairExact) reach /= sf;
        float k = s / 2f * Kit.U / Math.max(1f, reach);
        m.pushMatrix();
        m.translate(cx * Kit.U, cy * Kit.U);
        m.scale(k, k);
        if (own) {
            m.translate(-g.guiWidth() / 2f, -g.guiHeight() / 2f); // it draws itself in the middle of the screen
            Crosshair.draw(g, v);
        } else g.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("hud/crosshair"), -7, -7, 15, 15);
        m.popMatrix();
    }

    /** The edges of a block, as the outline draws them; only those in front. */
    private static void edges(GuiGraphicsExtractor g, float cx, float cy, float size, float yaw, int c, float a) {
        Quaternionf q = Still.turned(yaw);
        Vector3f[] p = new Vector3f[8];
        for (int i = 0; i < 8; i++) p[i] = q.transform(new Vector3f(((i & 1) - 0.5f) * size, ((i >> 1 & 1) - 0.5f) * size, ((i >> 2 & 1) - 0.5f) * size));
        int far = 0;
        for (int i = 1; i < 8; i++) if (p[i].z > p[far].z) far = i;
        var m = g.pose();
        float t = Math.max(2.5f, size * 0.05f);
        for (int i = 0; i < 8; i++) for (int b = 1; b < 8; b <<= 1) {
            int j = i | b;
            if (j == i || i == far || j == far) continue;
            float dx = p[j].x - p[i].x, dy = p[j].y - p[i].y, len = (float) Math.sqrt(dx * dx + dy * dy);
            m.pushMatrix();
            m.translate((cx + p[i].x) * Kit.U, (cy + p[i].y) * Kit.U);
            m.rotate((float) Math.atan2(dy, dx));
            LiquidGlass.fill(g, -t / 2f, -t / 2f, len + t, t, t / 2f, Kit.al(c, a));
            m.popMatrix();
        }
    }

    /** A ring lying on the ground. */
    private static void flat(GuiGraphicsExtractor g, float cx, float cy, float w, float line, int c, float a) {
        var m = g.pose();
        m.pushMatrix();
        m.translate(cx * Kit.U, cy * Kit.U);
        m.scale(1f, 0.45f);
        LiquidGlass.glow(g, -w / 2f, -w / 2f, w, w, w / 2f, line * 1.6f, Kit.al(c, a * 0.35f));
        LiquidGlass.ring(g, -w / 2f, -w / 2f, w, w, w / 2f, line, Kit.al(c, a), Kit.al(Soft.mix(c, 0xFFFFFFFF, 0.45f), a));
        m.popMatrix();
    }

    /** Three rings running outwards, in the colour of your jump circles. */
    private static void circles(GuiGraphicsExtractor g, float cx, float cy, float s, int c, float a) {
        for (int i = 2; i >= 0; i--) flat(g, cx, cy + 6 * s, (42 + 44 * i) * s, (9 - 2 * i) * s, c, a * (1f - 0.28f * i));
    }

    // ------------------------------------------------------------------ skies

    /** The sky that is on, w x h around its middle; place: the spot of the menu. */
    private static void sky(GuiGraphicsExtractor g, String place, float cx, float cy, float w, float h, float zoom, float a) {
        var m = g.pose();
        m.pushMatrix();
        m.translate(cx * Kit.U, cy * Kit.U);
        m.scale(zoom, zoom); // the picture itself keeps its size
        float x = -w / 2f, y = -h / 2f, r = h * 0.2f;
        LiquidGlass.glow(g, x, y + 5, w, h, r, 10, Kit.al(0x80080414, a));
        SkyPictures.draw(g, place, SkyConfig.current, SkyPaint.SKY, x, y, w, h, r, a);
        LiquidGlass.ring(g, x, y, w, h, r, 1.2f, Kit.al(0x70FFFFFF, a), Kit.al(0x40FFFFFF, a));
        m.popMatrix();
    }

    // ------------------------------------------------------------------ the dock

    static void dock(GuiGraphicsExtractor g, int page, float cx, float cy, float zoom, float a) {
        switch (page) {
            case ObiMenu.FUNCTIONS -> Still.draw(g, LEVER, cx, cy, 64, zoom, YAW, DOCK, null, a);
            case ObiMenu.ITEMS -> Still.draw(g, STORE, cx, cy, 44, zoom, YAW, DOCK + 1, null, a);
            case ObiMenu.SKY -> sky(g, "dock", cx, cy, 72, 48, zoom, a);
            case ObiMenu.DESIGNS -> Still.draw(g, PURPLE_SWORD, cx, cy, 62, zoom, YAW, DOCK + 3, null, a);
            case ObiMenu.OUTFIT -> Still.draw(g, JACKET, cx, cy, 60, zoom, YAW, DOCK + 4, null, a);
            default -> Still.draw(g, MOD, cx, cy, 58, zoom, YAW, DOCK + 5, null, a);
        }
    }
}
