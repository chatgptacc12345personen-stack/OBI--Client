package de.onyx.cosmetics;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The parts the OBI lobby and the pause menu share: panels, texts, the rail on the left, the account chip,
 * the loadout card. Everything is laid out in "Kit pixels": the design is drawn for 1920 x 1080, and U turns
 * that into GUI units, so it looks the same in every window and at every GUI scale. The screen is WM x HM
 * Kit pixels (at least 1920 x 1080); what hangs on the right or bottom edge is placed from there.
 */
final class Kit {
    private Kit() {}

    static float U = 0.25f, WM = 1920f, HM = 1080f;
    static int W, H;
    /** Panels show the blurred title picture behind them (only where that picture is the background). */
    static boolean frost;

    /** The launcher's surface (Designs, Interface): obsidian, carbon, nebula, crystal, block or contrast. */
    static String style = "obsidian";
    /** The launcher's accent colour, -1 = not handed over. */
    static int styleAccent = -1;

    /** Reads what the launcher handed over (config/obi-cosmetics/style.json). */
    static void loadStyle() {
        try {
            var o = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(
                net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics").resolve("style.json"))).getAsJsonObject();
            String s = o.get("ui").getAsString();
            if (List.of("obsidian", "carbon", "nebula", "crystal", "block", "contrast").contains(s)) style = s;
            styleAccent = Integer.parseInt(o.get("accent").getAsString(), 16) & 0xFFFFFF;
        } catch (Exception e) {
            // started without a new launcher: the standard look
        }
    }

    /** How round a corner is in the chosen surface. */
    static float rad(float r, float w, float h) {
        float half = Math.min(w, h) / 2f;
        return switch (style) {
            case "block" -> 0f;
            case "carbon" -> half <= 7 ? r : Math.min(r * 0.32f, 9f);
            case "contrast" -> half <= 7 ? r : Math.min(r * 0.4f, 11f);
            case "nebula" -> Math.min(half, r * 1.35f);
            default -> r;
        };
    }

    static void fit(int w, int h) {
        W = w;
        H = h;
        U = Math.min(w / 1920f, h / 1080f);
        WM = w / U;
        HM = h / U;
    }

    static long ms() {
        return Util.getMillis();
    }

    static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    static float ease(float t) {
        t = clamp01(t);
        return t * t * (3f - 2f * t);
    }

    static float easeOut(float t) {
        float u = 1f - clamp01(t);
        return 1f - u * u * u * u;
    }

    /** Overshoots a little before it settles. */
    static float back(float t) {
        t = clamp01(t);
        float c = 1.25f, u = t - 1f;
        return 1f + (c + 1f) * u * u * u + c * u * u;
    }

    static int acc(int alpha) {
        return alpha << 24 | Ui.accent();
    }

    static int al(int argb, float a) {
        return Glass.alpha(argb, a);
    }

    // ------------------------------------------------------------------ drawing in Kit pixels

    static void fill(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int c) {
        Soft.fill(g, x * U, y * U, w * U, h * U, rad(r, w, h) * U, c);
    }

    static void fillV(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int top, int bottom) {
        Soft.fillV(g, x * U, y * U, w * U, h * U, rad(r, w, h) * U, top, bottom);
    }

    static void fillH(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int left, int right) {
        Soft.fillH(g, x * U, y * U, w * U, h * U, rad(r, w, h) * U, left, right);
    }

    static void fillD(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int tl, int mid, int br) {
        Soft.fillD(g, x * U, y * U, w * U, h * U, rad(r, w, h) * U, tl, mid, br);
    }

    static void ring(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float px, int top, int bottom) {
        Soft.ring(g, x * U, y * U, w * U, h * U, rad(r, w, h) * U, Math.max(1, Math.round(px * U * Soft.sf())), top, bottom);
    }

    static void glow(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float blur, int c) {
        Soft.glow(g, x * U, y * U, w * U, h * U, rad(r, w, h) * U, blur * U, c);
    }

    static void icon(GuiGraphicsExtractor g, String name, float cx, float cy, float size, int c) {
        Soft.icon(g, name, (cx - size / 2f) * U, (cy - size / 2f) * U, size * U, c);
    }

    static void picture(GuiGraphicsExtractor g, ObiImages.Image i, float x, float y, float w, float h, float r, float zoom, int c) {
        Soft.cover(g, i.id(), i.w(), i.h(), x * U, y * U, w * U, h * U, rad(r, w, h) * U, zoom, c);
    }

    /** Width of a text at a letter size (both Kit pixels). */
    static float width(Component t, float px) {
        Component f = Ui.fine(t);
        return (f == null ? Ui.width(t) : Ui.width(f) / 4f) * px / 7f;
    }

    /** Text with its left end at x, the capital letters centred on y. */
    static void text(GuiGraphicsExtractor g, Component t, float x, float y, float px, int c) {
        float k = px * U / 7f;
        Component f = Ui.fine(t);
        float up = Ui.display(t) ? 2.7f : 3.1f;
        if (f == null) Ui.draw(g, t, x * U, y * U - up * k, k, c);
        else Ui.draw(g, f, x * U, y * U + (3.94f - up) * k, k / 4f, c);
    }

    static void textR(GuiGraphicsExtractor g, Component t, float x, float y, float px, int c) {
        text(g, t, x - width(t, px), y, px, c);
    }

    static void textC(GuiGraphicsExtractor g, Component t, float x, float y, float px, int c) {
        text(g, t, x - width(t, px) / 2f, y, px, c);
    }

    /** Small heading with wide letters. Returns where it ends. */
    static float spaced(GuiGraphicsExtractor g, String s, float x, float y, float px, float gap, int c) {
        for (int i = 0; i < s.length(); i++) {
            Component t = Ui.t(s.substring(i, i + 1));
            text(g, t, x, y, px, c);
            x += width(t, px) + gap;
        }
        return x;
    }

    /** Text cut to a width with "…". */
    static Component fit(String s, float w, float px, boolean bold) {
        Component full = bold ? Ui.b(s) : Ui.t(s);
        if (width(full, px) <= w) return full;
        String cut = s;
        while (!cut.isEmpty() && width(full, px) > w) {
            cut = cut.substring(0, cut.length() - 1);
            full = bold ? Ui.b(cut + "…") : Ui.t(cut + "…");
        }
        return full;
    }

    /** A dark, softly rounded pane with a shadow and a thin light edge. */
    static void panel(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float a) {
        if (a <= 0.01f) return;
        boolean block = style.equals("block"), crystal = style.equals("crystal");
        if (style.equals("contrast")) {
            fill(g, x, y, w, h, r, al(0xF8000000, a));
            ring(g, x, y, w, h, r, 2f, al(0xA0FFFFFF, a), al(0xA0FFFFFF, a));
            return;
        }
        if (block) {
            fill(g, x + 7, y + 7, w, h, 0, al(0xB0000000, a));
            fill(g, x, y, w, h, 0, al(0xF417161C, a));
            fill(g, x, y, w, 3, 0, al(0x1CFFFFFF, a));
            ring(g, x, y, w, h, 0, 2f, al(0x48FFFFFF, a), al(0x30FFFFFF, a));
            return;
        }
        if (style.equals("carbon")) {
            glow(g, x + 6, y + 10, w - 12, h - 6, r, 16, al(0x50000000, a));
            fill(g, x, y, w, h, r, al(0xF2121214, a));
            ring(g, x, y, w, h, r, 1f, al(0x1EFFFFFF, a), al(0x14FFFFFF, a));
            return;
        }
        glow(g, x + 6, y + 16, w - 12, h - 6, r, 34, al(0x66000000, a));
        if (style.equals("nebula")) glow(g, x + 10, y + 14, w - 20, h - 20, r, 40, al(acc(0x38), a));
        ObiImages.Image t = frost ? ObiImages.title() : null, b = frost ? ObiImages.titleBlur() : null;
        if (t != null && b != null) {
            float[] f = MenuStyle.frame(W, H, t);
            Soft.image(g, b.id(), x * U, y * U, w * U, h * U, r * U, (x * U - f[0]) / f[2], (y * U - f[1]) / f[3], ((x + w) * U - f[0]) / f[2], ((y + h) * U - f[1]) / f[3], true, al(0xFFFFFFFF, a));
            fillV(g, x, y, w, h, r, al(crystal ? 0x9C1A1826 : 0xC0131019, a), al(crystal ? 0xAC100E18 : 0xCC0F0C16, a));
        } else {
            fillV(g, x, y, w, h, r, al(crystal ? 0x8A1A1826 : 0xBE14111C, a), al(crystal ? 0xA0100E18 : 0xD00F0C16, a));
        }
        if (crystal) {
            fillD(g, x, y, w, h, r, al(0x1CFFFFFF, a), al(0x06FFFFFF, a), al(0x0EFFFFFF, a));
            ring(g, x, y, w, h, r, 1.5f, al(0x78FFFFFF, a), al(0x38FFFFFF, a));
        } else if (style.equals("nebula")) {
            fillD(g, x, y, w, h, r, al(acc(0x3A), a), al(acc(0x12), a), al(acc(0x08), a));
            int e = Ui.light(Ui.accent(), 0.25f);
            ring(g, x, y, w, h, r, 1f, al(0x78000000 | e, a), al(0x38000000 | e, a));
        } else ring(g, x, y, w, h, r, 1f, al(0x30E8E0FF, a), al(0x12E8E0FF, a));
    }

    /** A quieter field inside a panel. */
    static void field(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float a, float hover, float sel) {
        int acc = Ui.accent();
        fill(g, x, y, w, h, r, al(Soft.mix(0x08FFFFFF, 0x14FFFFFF, hover), a));
        if (sel > 0.01f) fill(g, x, y, w, h, r, al(0x30000000 | acc, a * sel));
        int e = Soft.mix(Soft.mix(0x18E8E0FF, 0x48E8E0FF, hover), 0x80000000 | acc, sel);
        boolean hard = style.equals("block") || style.equals("contrast");
        if (hard) e = Soft.mix(Soft.mix(0x50FFFFFF, 0xB0FFFFFF, hover), 0xFF000000 | acc, sel);
        ring(g, x, y, w, h, r, hard ? 2f : 1f, al(e, a), al(e, hard ? a : a * 0.7f));
    }

    static void lockBadge(GuiGraphicsExtractor g, float cx, float cy, float size, int c) {
        icon(g, "lock", cx, cy, size, c);
    }

    // ------------------------------------------------------------------ the rail

    record Item(String label, String icon, boolean locked, Runnable act) {}

    private static float barY = Float.NaN;

    static void rail(Consumer<AbstractWidget> add, List<Item> top, List<Item> bottom, int active, Supplier<float[]> motion) {
        for (int i = 0; i < top.size(); i++) railItem(add, top.get(i), 127 + i * 72f, i == active, i, motion);
        for (int i = 0; i < bottom.size(); i++) railItem(add, bottom.get(i), HM - 103 - (bottom.size() - 1 - i) * 72f, false, 8 + i, motion);
        if (Float.isNaN(barY)) barY = 127 + Math.max(0, active) * 72f;
    }

    private static void railItem(Consumer<AbstractWidget> add, Item it, float y, boolean on, int n, Supplier<float[]> motion) {
        Tap t = new Tap(35, y, 66, 62, it.label(), motion, (g, b, x, yy, w, h, a) -> {
            int acc = Ui.accent();
            float hv = b.locked ? b.hover * 0.4f : b.hover;
            if (hv > 0.01f && !b.on) fill(g, x, yy, w, h, 22, al(0x16FFFFFF, a * hv));
            if (b.sel > 0.01f) {
                fill(g, x, yy, w, h, 22, al(0x34000000 | acc, a * b.sel));
                ring(g, x, yy, w, h, 22, 1f, al(0x80000000 | acc, a * b.sel), al(0x50000000 | acc, a * b.sel));
            }
            int c = b.locked ? Soft.mix(0xFF7F7992, 0xFFA7A1BC, b.hover) : Soft.mix(0xFFB4AEC6, 0xFFFFFFFF, Math.max(hv, b.sel));
            float s = 22f * (1f + 0.16f * hv);
            icon(g, it.icon(), x + w / 2f, yy + 22 - 2f * hv, s, al(c, a));
            Component tx = b.on ? Ui.b(it.label()) : Ui.t(it.label());
            textC(g, tx, x + w / 2f, yy + 45, Math.min(12f, 12f * 70f / Math.max(1f, width(tx, 12f))), al(c, a));
            if (b.locked) lockBadge(g, x + w - 14, yy + 13, 10f, al(c, a * 0.9f));
        }, it.act()).on(on);
        if (it.locked()) t.lock();
        add.accept(t);
    }

    /** The pane behind the rail, the logo, and the light bar that glides to the active entry. */
    static void drawRail(GuiGraphicsExtractor g, int active, float[] m) {
        float a = m[0], dx = m[1];
        panel(g, 22 + dx, 22, 92, HM - 44, 44, a);
        ObiImages.Image logo = ObiImages.logo();
        float t = ms() / 1000f, pulse = 0.5f + 0.5f * (float) Math.sin(t * 1.4);
        glow(g, 48 + dx, 47, 40, 40, 20, 18, al(acc(0x70), a * (0.5f + 0.5f * pulse)));
        if (logo != null) picture(g, logo, 46 + dx, 45, 44, 44, 0, 1f, al(0xFFFFFFFF, a));
        float want = 127 + Math.max(0, active) * 72f;
        barY += (want - barY) * 0.22f;
        glow(g, 23 + dx, barY + 18, 3, 26, 2, 9, al(acc(0xC0), a));
        fill(g, 22.5f + dx, barY + 16, 3.5f, 30, 2, al(0xFF000000 | Ui.light(Ui.accent(), 0.2f), a));
    }

    // ------------------------------------------------------------------ the account chip

    /** The chip carries the two icon buttons (lobby), or only who you are (pause). */
    static boolean icons = true;

    private static float chipW() {
        float n = Math.max(width(Ui.b(name()), 16), width(Ui.t(status()), 12.5f) + 14);
        return (icons ? 150 : 24) + 64 + Math.min(220f, n);
    }

    static String name() {
        return Minecraft.getInstance().getUser().getName();
    }

    private static String status() {
        // a real Microsoft sign-in always brings a long token
        String tk = Minecraft.getInstance().getUser().getAccessToken();
        return tk != null && tk.length() > 40 ? "Microsoft · online" : Ui.tr("Ohne Anmeldung", "Not signed in");
    }

    static void account(Consumer<AbstractWidget> add, Supplier<float[]> motion, Runnable chat, Runnable sky, int openPanel) {
        float x = WM - 30 - chipW();
        add.accept(new Tap(x + 16, 39, 46, 42, Ui.tr("OBI-Chat", "OBI chat"), motion, chipIcon("chat"), chat).on(openPanel == 0));
        add.accept(new Tap(x + 68, 39, 46, 42, Ui.tr("Himmel", "Sky"), motion, chipIcon("picture"), sky).on(openPanel == 1));
    }

    private static Tap.Paint chipIcon(String icon) {
        return (g, b, x, y, w, h, a) -> {
            float k = Math.max(b.hover, b.sel);
            fill(g, x, y, w, h, 21, al(Soft.mix(0x12FFFFFF, 0x3C000000 | Ui.accent(), b.sel), a * k));
            icon(g, icon, x + w / 2f, y + h / 2f, 20f * (1f + 0.12f * b.hover), al(Soft.mix(0xFFB6B0C9, 0xFFFFFFFF, k), a));
        };
    }

    static void drawAccount(GuiGraphicsExtractor g, float[] m) {
        float a = m[0], w = chipW(), x = WM - 30 - w + m[1], y = 30 + m[2];
        panel(g, x, y, w, 60, 30, a);
        if (icons) fill(g, x + 126, y + 15, 1.5f, 30, 0, al(0x24E8E0FF, a));
        float hx = x + w - 53, rx = hx - 11;
        textR(g, fit(name(), 220, 16, true), rx, y + 23, 16, al(0xFFECE8F5, a));
        boolean online = status().startsWith("M");
        int c = online ? 0xFF9FDCBF : 0xFFA59FB9;
        Component st = Ui.t(status());
        textR(g, st, rx, y + 41, 12.5f, al(c, a));
        float pulse = 0.5f + 0.5f * (float) Math.sin(ms() / 700.0), dx = rx - width(st, 12.5f) - 12;
        if (online) glow(g, dx, y + 37.5f, 7, 7, 3.5f, 6, al(c, a * 0.5f * pulse));
        fill(g, dx, y + 37.5f, 7, 7, 3.5f, al(c, a));
        head(g, hx, y + 9, 42, a);
    }

    /** Your face, round. */
    static void head(GuiGraphicsExtractor g, float x, float y, float s, float a) {
        face(g, ObiActor.texture(), x, y, s, a);
    }

    /** A friend's face. */
    static void face(GuiGraphicsExtractor g, String id, float x, float y, float s, float a) {
        face(g, ObiParty.skin(id).body().texturePath(), x, y, s, a);
    }

    private static void face(GuiGraphicsExtractor g, Identifier skin, float x, float y, float s, float a) {
        Soft.image(g, skin, x * U, y * U, s * U, s * U, rad(s / 2f, s, s) * U, 8 / 64f, 8 / 64f, 16 / 64f, 16 / 64f, false, al(0xFFFFFFFF, a));
        Soft.image(g, skin, x * U, y * U, s * U, s * U, rad(s / 2f, s, s) * U, 40 / 64f, 8 / 64f, 48 / 64f, 16 / 64f, false, al(0xFFFFFFFF, a));
        ring(g, x, y, s, s, s / 2f, 1.5f, al(0x40FFFFFF, a), al(0x20FFFFFF, a));
    }

    /** "Spieler Du" over his head. */
    static void tag(GuiGraphicsExtractor g, float cx, float cy, float a) {
        tag(g, cx, cy, a, name(), Ui.tr("Du", "You"));
    }

    static void tag(GuiGraphicsExtractor g, float cx, float cy, float a, String who, String what) {
        Component n = Ui.b(who), d = Ui.t(what);
        float wn = width(n, 17), wd = width(d, 17), w = wn + wd + 44;
        glow(g, cx - w / 2f, cy - 10, w, 26, 13, 12, al(0x80000000, a));
        fill(g, cx - w / 2f, cy - 17, w, 34, 17, al(0xB8110F18, a));
        ring(g, cx - w / 2f, cy - 17, w, 34, 17, 1f, al(acc(0x70), a), al(acc(0x40), a));
        text(g, n, cx - w / 2f + 18, cy, 17, al(0xFFECE8F5, a));
        text(g, d, cx - w / 2f + 26 + wn, cy, 17, al(0xFF000000 | Ui.light(Ui.accent(), 0.25f), a));
    }

    // ------------------------------------------------------------------ the loadout card

    private static final String[] SHOWN = {"blade", "pickaxe", "axe", "bow"};
    private static String slot = "blade";
    private static long flipAt = -10000L;
    private static Weapons.W shown, lastShown;
    private static String shownFor;
    /** The list of your designs is open. */
    static boolean picking;
    private static Weapons.W peek;
    private static boolean peeking;

    static net.minecraft.world.item.Item tool(String slot) {
        return switch (slot) {
            case "pickaxe" -> Items.DIAMOND_PICKAXE;
            case "axe" -> Items.DIAMOND_AXE;
            case "bow" -> Items.BOW;
            case "shovel" -> Items.DIAMOND_SHOVEL;
            case "mace" -> Items.MACE;
            default -> Items.DIAMOND_SWORD;
        };
    }

    private static Weapons.W design() {
        Weapons.W d = chosen();
        if (peeking) d = peek;
        peeking = false; // set again every frame by the row under the mouse
        if (d != lastShown) {
            lastShown = d;
            flipAt = ms() - 120;
        }
        return d;
    }

    private static Weapons.W chosen() {
        if (!slot.equals(shownFor)) {
            shownFor = slot;
            shown = null;
            String cur = Weapons.current(slot);
            if (cur != null) for (Weapons.W w : Weapons.list(slot)) if (w.id().equals(cur)) shown = w;
        }
        return shown;
    }

    /** Designs may have changed (menu opened again). */
    static void refresh() {
        shownFor = null;
        Weapons.forget();
    }

    private static String slotLabel(String s) {
        return switch (s) {
            case "blade" -> Ui.tr("Messer", "Knife");
            case "pickaxe" -> Ui.tr("Spitzhacke", "Pickaxe");
            case "axe" -> Ui.tr("Axt", "Axe");
            case "shovel" -> Ui.tr("Schaufel", "Shovel");
            case "mace" -> Ui.tr("Streitkolben", "Mace");
            case "spear" -> Ui.tr("Speer", "Spear");
            default -> Ui.tr("Bogen", "Bow");
        };
    }

    // ------------------------------------------------------------------ the list of your designs

    private static int from;

    private static void choose(String s) {
        if (slot.equals(s)) return;
        flipAt = ms();
        slot = s;
        from = 0;
    }

    /** Everything you made for the chosen tool, by the names you saved it under; the mouse over one previews it. */
    static void picker(Consumer<AbstractWidget> add, float y, float h, Supplier<float[]> motion, Runnable close, Runnable reinit) {
        float x = WM - 410;
        add.accept(closeTap(x + 328, y + 12, motion, close));
        add.accept(new Tap(x + 21, y + 56, 338, 196, Ui.tr("Vorschau", "Preview"), motion, Kit::weapon, () -> {}).plain());
        List<String> slots = ObiHome.slots();
        for (String s : SHOWN) if (!slots.contains(s)) slots.add(s);
        float cw = (338f - (slots.size() - 1) * 7f) / slots.size();
        for (int i = 0; i < slots.size(); i++) {
            String s = slots.get(i);
            add.accept(new Tap(x + 21 + i * (cw + 7), y + 264, cw, 50, slotLabel(s), motion, (g, b, bx, by, w, hh, a) -> {
                b.on = slot.equals(s);
                field(g, bx, by, w, hh, 18, a, b.hover, b.sel);
                icon(g, s, bx + w / 2f, by + hh / 2f, 24 * (1f + 0.12f * b.hover), al(Soft.mix(Soft.mix(0xFFA59FB9, 0xFFFFFFFF, b.hover), 0xFF000000 | Ui.light(Ui.accent(), 0.3f), b.sel), a));
            }, () -> {
                choose(s);
                reinit.run();
            }));
        }
        List<Weapons.W> all = new java.util.ArrayList<>();
        all.add(null);
        all.addAll(Weapons.list(slot));
        int rows = Math.max(1, (int) ((h - 366) / 56f));
        from = Math.max(0, Math.min(from, all.size() - rows));
        String cur = Weapons.current(slot);
        for (int i = 0; i < rows && from + i < all.size(); i++) {
            Weapons.W d = all.get(from + i);
            String name = d == null ? Ui.tr("Minecraft-Look", "Minecraft look") : d.name();
            Tap t = new Tap(x + 21, y + 358 + i * 56f, 338, 50, name, motion, (g, b, bx, by, w, hh, a) -> {
                if (b.isHovered()) {
                    peek = d;
                    peeking = true;
                }
                b.on = java.util.Objects.equals(Weapons.currentCached(slot), d == null ? null : d.id());
                field(g, bx, by, w, hh, 20, a, b.hover, b.sel);
                fill(g, bx + 10, by + 9, 32, 32, 12, al(Soft.mix(0x10FFFFFF, acc(0x50), b.sel), a));
                icon(g, d == null ? "grass" : slot, bx + 26, by + 25, d == null ? 20 : 18, al(d == null ? 0xFFFFFFFF : 0xFFECE8F5, a));
                text(g, fit(name, 220, 16, true), bx + 54 + 3 * b.hover, by + hh / 2f, 16, al(0xFFECE8F5, a));
                if (b.sel > 0.02f) textR(g, Ui.t(Ui.tr("Aktiv", "Active")), bx + w - 16, by + hh / 2f, 12.5f, al(0xFF000000 | Ui.light(Ui.accent(), 0.35f), a * b.sel));
            }, () -> {
                Weapons.choose(slot, d);
                refresh();
            }).on(java.util.Objects.equals(cur, d == null ? null : d.id()));
            t.wheel = v -> {
                from -= v;
                reinit.run();
            };
            add.accept(t);
        }
        if (all.size() > rows) pager(add, x + 264, y + 322, rows, motion, d -> {
            from += d;
            reinit.run();
        });
    }

    /** Two small buttons that page through a list. */
    static void pager(Consumer<AbstractWidget> add, float x, float y, int page, Supplier<float[]> motion, java.util.function.IntConsumer go) {
        for (int k = 0; k < 2; k++) {
            int d = k == 0 ? -page : page;
            add.accept(new Tap(x + k * 50, y, 45, 28, d < 0 ? Ui.tr("Zurück", "Back") : Ui.tr("Weiter", "More"), motion, (g, b, bx, by, w, hh, a) -> {
                field(g, bx, by, w, hh, 14, a, b.hover, 0f);
                textC(g, Ui.b(d < 0 ? "‹" : "›"), bx + w / 2f, by + hh / 2f, 16, al(0xFFECE8F5, a));
            }, () -> go.accept(d)));
        }
    }

    static Tap closeTap(float x, float y, Supplier<float[]> motion, Runnable close) {
        return new Tap(x, y, 36, 36, Ui.tr("Schließen", "Close"), motion, (g, b, bx, by, w, hh, a) -> {
            fill(g, bx, by, w, hh, 18, al(0x18FFFFFF, a * b.hover));
            icon(g, "close", bx + w / 2f, by + hh / 2f, 18, al(Soft.mix(0xFFA59FB9, 0xFFFFFFFF, b.hover), a));
        }, close);
    }

    static void drawPicker(GuiGraphicsExtractor g, float y, float h, float[] m) {
        float x = WM - 410 + m[1], a = m[0];
        panel(g, x, y, 380, h, 30, a);
        spaced(g, Ui.tr("DEINE DESIGNS", "YOUR DESIGNS"), x + 24, y + 31, 13, 2.2f, al(0xFF9A94AD, a));
        int n = Weapons.count(slot);
        text(g, Ui.t(slotLabel(slot) + " · " + (n == 0 ? Ui.tr("noch nichts gespeichert", "nothing saved yet") : n + " " + Ui.tr("gespeichert", "saved"))), x + 24, y + 336, 13.5f, al(0xFFA59FB9, a));
        if (n == 0) textC(g, Ui.t(Ui.tr("Eigene Designs machst du im Launcher (AI Studio).", "Make your own designs in the launcher (AI Studio).")), x + 190, y + h - 34, 13, al(0xFF8F89A3, a));
    }

    static void loadout(Consumer<AbstractWidget> add, Screen sc, Supplier<float[]> motion, Runnable designs) {
        float x = WM - 410, y = 116;
        Component link = Ui.t(Ui.tr("Ändern →", "Change →"));
        float lw = width(link, 13.5f) + 16;
        add.accept(new Tap(x + 367 - lw, y + 14, lw, 30, Ui.tr("Loadout ändern", "Change loadout"), motion, (g, b, bx, by, w, h, a) ->
            textR(g, link, bx + w - 8 + 3 * b.hover, by + h / 2f, 13.5f, al(Soft.mix(0xFF000000 | Ui.light(Ui.accent(), 0.1f), 0xFFFFFFFF, b.hover), a)), designs));
        add.accept(new Tap(x + 21, y + 51, 338, 196, Ui.tr("Deine Waffe", "Your weapon"), motion, Kit::weapon, designs));
        for (int i = 0; i < 4; i++) {
            String s = SHOWN[i];
            Tap[] self = new Tap[1];
            self[0] = new Tap(x + 21 + i * 87f, y + 259, 77, 78, slotLabel(s), motion, (g, b, bx, by, w, h, a) -> {
                b.on = slot.equals(s);
                field(g, bx, by - 2 * b.hover, w, h, 22, a, b.hover, b.sel);
                int c = Soft.mix(Soft.mix(0xFFA59FB9, 0xFFFFFFFF, b.hover), 0xFF000000 | Ui.light(Ui.accent(), 0.3f), b.sel);
                icon(g, s, bx + w / 2f, by + 29 - 2 * b.hover, 30 * (1f + 0.12f * b.hover), al(c, a));
                textC(g, b.on ? Ui.b(b.getMessage().getString()) : Ui.t(b.getMessage().getString()), bx + w / 2f, by + 57 - 2 * b.hover, 12, al(Soft.mix(0xFFA59FB9, 0xFFFFFFFF, Math.max(b.sel, b.hover)), a));
            }, () -> choose(s));
            add.accept(self[0]);
        }
        mini(add, x + 21, y + 349, Ui.tr("Umhang", "Cape"), "cape", motion);
        mini(add, x + 195, y + 349, Ui.tr("Fadenkreuz", "Crosshair"), "crosshair", motion);
    }

    /** Cape and crosshair: what is on, a click switches it. */
    private static void mini(Consumer<AbstractWidget> add, float x, float y, String label, String feature, Supplier<float[]> motion) {
        Tap t = new Tap(x, y, 164, 62, label, motion, (g, b, bx, by, w, h, a) -> {
            boolean set = ObiMenu.setUp(feature);
            b.on = set && ObiMenu.isOn(feature);
            field(g, bx, by, w, h, 22, a, b.hover, b.sel * 0.35f);
            float k = 0.4f + 0.6f * b.sel;
            if (feature.equals("cape")) {
                float sway = (float) Math.sin(ms() / 500.0) * (0.6f + 1.6f * b.hover);
                if (b.sel > 0.01f) glow(g, bx + 15, by + 14, 24, 34, 8, 9, al(acc(0x70), a * b.sel));
                fillV(g, bx + 14 + sway, by + 13, 26, 36, 8, al(0xFF000000 | Ui.light(Ui.accent(), 0.15f), a * k), al(0xFF000000 | Ui.dark(Ui.accent(), 0.45f), a * k));
            } else {
                float s = 1f + 0.15f * b.hover;
                fill(g, bx + 27 - 1, by + 31 - 11 * s, 2.4f, 22 * s, 1, al(0xFFECE8F5, a * k));
                fill(g, bx + 28 - 11 * s, by + 31 - 1, 22 * s, 2.4f, 1, al(0xFFECE8F5, a * k));
            }
            text(g, Ui.b(label), bx + 52, by + 23, 14, al(0xFFECE8F5, a));
            text(g, Ui.t(!set ? Ui.tr("Im Launcher", "In the launcher") : b.on ? Ui.tr("An", "On") : Ui.tr("Aus", "Off")), bx + 52, by + 41, 12, al(Soft.mix(0xFF8F89A3, 0xFF000000 | Ui.light(Ui.accent(), 0.2f), b.sel), a));
        }, () -> {
            if (ObiMenu.setUp(feature)) ObiMenu.set(feature, !ObiMenu.isOn(feature));
        });
        add.accept(t);
    }

    static void drawLoadout(GuiGraphicsExtractor g, float[] m) {
        float x = WM - 410 + m[1], y = 116 + m[2];
        panel(g, x, y, 380, 431, 30, m[0]);
        spaced(g, Ui.tr("DEIN LOADOUT", "YOUR LOADOUT"), x + 21, y + 29, 12.5f, 2.2f, al(0xFF9A94AD, m[0]));
    }


    private static void weapon(GuiGraphicsExtractor g, Tap b, float x, float y, float w, float h, float a) {
        int acc = Ui.accent();
        fillD(g, x, y, w, h, 24, al(0xE01D1830, a), al(0xE0151122, a), al(0xE00D0B15, a));
        float t = ms() / 1000f, pulse = 0.5f + 0.5f * (float) Math.sin(t * 1.1);
        glow(g, x + w / 2f - 70, y + 50, 140, 70, 35, 60, al(0x000000 | (0x66 + Math.round(0x30 * (pulse * 0.6f + b.hover * 0.6f))) << 24 | acc, a));
        ring(g, x, y, w, h, 24, 1f, al(Soft.mix(0x28E8E0FF, 0x90000000 | acc, b.hover), a), al(Soft.mix(0x12E8E0FF, 0x50000000 | acc, b.hover), a));
        Weapons.W d = design();
        float f = clamp01((ms() - flipAt) / 420f);
        // the real thing, turning slowly; it pops in when you choose another tool
        if (a > 0.85f) model(g, Weapons.preview(slot, d), x + w / 2f, y + 82 + (float) Math.sin(t * 1.6) * 4f, 112f * (0.55f + 0.45f * back(f)) * (1f + 0.07f * b.hover),
            (float) Math.sin(t * 0.8) * 0.6f + (1f - easeOut(f)) * 6.28f + b.hover * 0.4f);
        String name = d == null ? Ui.tr("Minecraft-Look", "Minecraft look") : d.name();
        float na = a * easeOut(f);
        Component nt = Ui.d(name);
        float px = Math.min(17f, 17f * 300f / Math.max(1f, width(nt, 17)));
        text(g, nt, x + 17 - 10 * (1f - easeOut(f)), y + h - 44, px, al(0xFFECE8F5, na));
        text(g, Ui.t(d == null ? Ui.tr("Noch kein Design gewählt", "No design chosen yet") : Weapons.slotName(slot)), x + 17 - 10 * (1f - easeOut(f)), y + h - 23, 13, al(0xFFA59FB9, na));
    }

    /** An item as a real turning 3D model; cx, cy its middle, size in Kit pixels per block, yaw in radians. */
    static void model(GuiGraphicsExtractor g, ItemStack stack, float cx, float cy, float size, float yaw) {
        model(g, stack, cx, cy, size, yaw, 0);
    }

    /** number: which of the models of this picture it is. */
    static void model(GuiGraphicsExtractor g, ItemStack stack, float cx, float cy, float size, float yaw, int number) {
        Minecraft mc = Minecraft.getInstance();
        ItemEntityRenderState st = new ObiModel(number);
        st.entityType = net.minecraft.world.entity.EntityTypes.ITEM;
        st.lightCoords = 0xF000F0;
        st.count = 1;
        mc.getItemModelResolver().updateForTopItem(st.item, stack, ItemDisplayContext.FIXED, mc.level, null, 0);
        if (st.item.isEmpty()) return;
        var box = st.item.getModelBoundingBox();
        // every design fills the picture the same, however big it was modelled
        float big = (float) Math.max(box.getYsize(), Math.max(box.getXsize(), box.getZsize()));
        if (big > 0.01f) size /= Math.max(0.5f, Math.min(2.5f, big));
        int half = Math.round(size * Math.max(1.6f, big * 1.2f) * U), x = Math.round(cx * U), y = Math.round(cy * U);
        // the item's own middle in the middle of the picture (it is drawn standing on its lower edge)
        Vector3f mid = new Vector3f((float) box.getCenter().x, 0.1625f + (float) box.getYsize() / 2f, (float) box.getCenter().z);
        Quaternionf rot = new Quaternionf().rotateZ((float) Math.PI).rotateX(-0.12f).rotateY(yaw);
        g.entity(st, size * U, rot.transform(mid, new Vector3f()).negate(), rot, null, x - half, y - half, x + half, y + half);
    }

    // ------------------------------------------------------------------ numbers

    static String num(double v, int digits) {
        return String.format(Ui.de() ? Locale.GERMANY : Locale.ROOT, "%." + digits + "f", v);
    }
}
