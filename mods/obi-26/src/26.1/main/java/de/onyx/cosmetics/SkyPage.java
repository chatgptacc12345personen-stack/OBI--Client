package de.onyx.cosmetics;

import com.google.gson.JsonPrimitive;
import de.onyx.cosmetics.fx.SkyMath;
import de.onyx.cosmetics.fx.SkyPaint;
import java.util.List;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.level.Level;

/** Choosing a sky and changing what is in it, on a narrow pane: the real sky stays in view beside it and changes at once. */
final class SkyPage extends MenuPage {
    private static final float IN = 524, TW = 166, SX = 179, SKY_H = 98, SKY_Y = 88, SKIES = 208, PART_Y = 336, PART_H = 60, FIELD_Y = 548;
    private static final int[] COLOURS = {0x0b1030, 0x2a1a5e, 0x7c3aed, 0xec4899, 0xc2321f, 0xffb347, 0x22e6a0, 0x38bdf8};
    /** Which colour is being set: top, middle, bottom, northern lights; and which of the two of these. */
    private static int which;
    private static boolean second;
    private final GlassUi.Scroll scroll = new GlassUi.Scroll();
    private final ColourSliders sliders = new ColourSliders();
    private List<SkyStore.Look> list = List.of();
    private boolean own, waitNight;
    private long moved;
    private float px, py;

    SkyPage(ObiMenu m) {
        super(m);
    }

    @Override
    String title() {
        return Ui.tr("Himmel", "Sky");
    }

    @Override
    boolean searches() {
        return false;
    }

    @Override
    boolean narrow() {
        return true;
    }

    @Override
    LiveView.Look look() {
        return LiveView.Look.FREE;
    }

    @Override
    void open() {
        own = waitNight = false;
        changed();
        for (int i = 0; i < list.size(); i++) if (list.get(i).key().equals(SkyStore.picked())) scroll.to((i / 3 - 1) * (SKY_H + 12));
    }

    private void changed() {
        list = SkyStore.list();
        SkyConfig c = SkyStore.look(SkyStore.picked());
        if (c != null) sliders.of(SkyStore.colour(c, field()));
        else own = false;
    }

    private static String field() {
        return which < 3 ? SkyStore.COLOURS.get(which) : second ? "auroraB" : "auroraA";
    }

    @Override
    boolean scrolled(float by, float mx, float my) {
        if (GlassUi.over(mx, my, px, py + SKY_Y, ObiMenu.NARROW, SKIES)) scroll.by(by);
        return true;
    }

    // ------------------------------------------------------------------ drawing

    @Override
    void draw(GuiGraphicsExtractor g, float x, float y, float w, float h, float a) {
        px = x;
        py = y;
        String key = SkyStore.picked();
        SkyConfig c = SkyStore.look(key);
        float in = x + 28;
        skies(g, in, y + SKY_Y, key, a);
        GlassUi.text(g, Ui.b(Ui.tr("Was soll am Himmel sein?", "What should be in the sky?")), in, y + 318, 16, GlassUi.WHITE, a);
        String hint = hint(c);
        if (hint != null) GlassUi.textR(g, Ui.t(hint), in + IN, y + 318, GlassUi.fitPx(hint, 286, 15, 13), GlassUi.WHITE, a);
        if (own && c != null) mix(g, in, y + PART_Y, a);
        else parts(g, in, y + PART_Y, c, a);
        colours(g, in, y + FIELD_Y, c, a);
        SkyStore.Reset r = SkyStore.reset();
        GlassUi.button(g, in, y + 692, IN, 50, r == SkyStore.Reset.LAUNCHER ? Ui.tr("Himmel aus dem Launcher", "Sky from launcher") : Ui.tr("Zurücksetzen", "Reset"),
            m.soft("skyreset", r != SkyStore.Reset.NOTHING && m.zone(in, y + 692, IN, 50, () -> {
                SkyStore.doReset();
                changed();
            }), 70f), r == SkyStore.Reset.NOTHING ? a * 0.45f : a);
        if (!inWorld()) preview(g, x, y, c, a);
    }

    private static boolean inWorld() {
        return Minecraft.getInstance().level != null && !ObiStage.owning();
    }

    /** What the player should know right now, or null. */
    private String hint(SkyConfig c) {
        if (c == null) return Ui.tr("Wähle zuerst einen Himmel", "Pick a sky first");
        Minecraft mc = Minecraft.getInstance();
        if (!inWorld()) return null;
        if (mc.level.dimension() != Level.OVERWORLD) return Ui.tr("Nur in der Oberwelt", "Overworld only");
        if (ShaderSky.packInUse()) return Ui.tr("Mit Shader-Paket nicht sichtbar", "Hidden by shader pack");
        if (c.clouds() && mc.options.cloudStatus().get() == CloudStatus.OFF) return Ui.tr("Wolken sind in den Optionen aus", "Clouds are off in options");
        if (waitNight && !c.dark() && SkyMath.daylight(mc.level.getOverworldClockTime()) > 0.5) return Ui.tr("Nachts zu sehen", "Visible at night");
        return null;
    }

    private void skies(GuiGraphicsExtractor g, float x, float y, String key, float a) {
        float total = (list.size() + 2) / 3 * (SKY_H + 12) - 12;
        scroll.run(total - SKIES, m.dt());
        GlassUi.clip(g, x - 4, y - 2, IN + 8, SKIES + 4);
        for (int i = 0; i < list.size(); i++) {
            SkyStore.Look s = list.get(i);
            float tx = x + i % 3 * SX, ty = y + i / 3 * (SKY_H + 12) - scroll.at(), zy = Math.max(ty, y);
            if (ty >= y + SKIES || ty + SKY_H <= y) continue;
            float hv = m.soft("sky" + s.key(), m.zone(tx, zy, TW, Math.min(ty + SKY_H, y + SKIES) - zy, () -> {
                SkyStore.pick(s.key());
                waitNight = false;
                changed();
            }), 70f);
            picture(g, "sky" + s.key(), s.sky(), SkyPaint.SKY, tx, ty, SKY_H, s.name(), hv, m.soft("onsky" + s.key(), s.key().equals(key), 80f), 1f, a);
            if (SkyStore.changed(s.key())) GlassUi.dot(g, tx + TW - 18, ty + 18, 12, 0xFFFFFF, 0f, 0f, a);
        }
        g.disableScissor();
        GlassUi.bar(g, x + IN + 9, y, SKIES, total, scroll.at(), a);
    }

    /** A picture with its name at the bottom left; sel: a bright edge. */
    private static void picture(GuiGraphicsExtractor g, String place, SkyConfig c, SkyPaint.View v, float x, float y, float h, String name, float hover, float sel, float light, float a) {
        SkyPictures.draw(g, place, c, v, x, y, TW, h, 22, a * light);
        LiquidGlass.fillV(g, x, y + h - 48, TW, 48, 22, 0, Kit.al(0xB4080414, a * light));
        GlassUi.text(g, Kit.fit(name, TW - 18, 15, true), x + 10, y + h - 17, 15, GlassUi.WHITE, a * (0.4f + 0.6f * light));
        int e = Kit.al(Soft.mix(Soft.mix(0x60FFFFFF, 0xC0FFFFFF, hover), 0xFFFFFFFF, sel), a);
        LiquidGlass.ring(g, x, y, TW, h, 22, 1.2f + 2.3f * sel, e, e);
    }

    // ------------------------------------------------------------------ the parts

    private record Part(String de, String en, SkyConfig sky, SkyPaint.View view, boolean night) {}

    private static Part part(String de, String en, boolean day, String json, double az, double el, double wide, boolean night) {
        String off = "{\"stars\":0,\"sun\":false,\"moon\":false,\"clouds\":false,\"meteors\":0,\"dark\":" + !day
            + (day ? ",\"zenith\":\"3f78dc\",\"mid\":\"6fa3f0\",\"horizon\":\"b5d3ff\"" : ",\"zenith\":\"0a0c22\",\"mid\":\"141a40\",\"horizon\":\"27305f\"");
        var o = com.google.gson.JsonParser.parseString(off + "}").getAsJsonObject();
        com.google.gson.JsonParser.parseString("{" + json + "}").getAsJsonObject().entrySet().forEach(e -> o.add(e.getKey(), e.getValue()));
        return new Part(de, en, SkyConfig.parse(o.toString()), new SkyPaint.View(az, el, wide), night);
    }

    /** In the order of SkyStore.PARTS. */
    private static final List<Part> PARTS = List.of(
        part("Sterne", "Stars", false, "\"stars\":0.7", 4, 30, 90, true),
        part("Nordlicht", "Aurora", false, "\"aurora\":1.3", 4, 22, 100, true),
        part("Planeten", "Planets", false, "\"planets\":true", -21, 17, 48, false),
        part("Mond", "Moon", false, "\"moon\":true", 0, 40, 60, false),
        part("Sonne", "Sun", true, "\"sun\":true", 0, 40, 60, false),
        part("Wolken", "Clouds", true, "\"clouds\":true", 0, 25, 60, false),
        part("Milchstraße", "Milky Way", false, "\"milkyway\":true", 4, 20, 90, true),
        part("Nebel", "Nebula", false, "\"nebula\":true,\"auroraA\":\"8b5cf6\",\"auroraB\":\"ec4899\"", 42, 37, 62, true),
        part("Schnuppen", "Meteors", false, "\"meteors\":1", 0, 40, 60, true));

    private void parts(GuiGraphicsExtractor g, float x, float y, SkyConfig c, float a) {
        for (int i = 0; i < PARTS.size(); i++) {
            Part p = PARTS.get(i);
            String id = SkyStore.PARTS.get(i);
            float tx = x + i % 3 * SX, ty = y + i / 3 * (PART_H + 10);
            boolean has = c != null && SkyStore.has(c, id);
            float hv = m.soft("part" + id, c != null && m.zone(tx, ty, TW, PART_H, () -> {
                SkyStore.flip(id);
                waitNight = p.night() && !has;
                if (which == 3 && !lights()) which = 0; // nothing left to colour
                changed();
            }), 70f), on = m.soft("onpart" + id, has, 90f);
            picture(g, "part" + id, p.sky(), p.view(), tx, ty, PART_H, Ui.tr(p.de(), p.en()), hv, on * 0.8f, 0.45f + 0.55f * on, c == null ? a * 0.6f : a);
        }
    }

    // ------------------------------------------------------------------ the colours

    private static boolean lights() {
        SkyConfig c = SkyStore.look(SkyStore.picked());
        return c != null && (c.aurora() > 0f || c.nebula());
    }

    private void choose(int i, boolean b) {
        which = i;
        second = b;
        changed();
    }

    private static String[] names() {
        return new String[]{Ui.tr("Oben", "Top"), Ui.tr("Mitte", "Middle"), Ui.tr("Unten", "Bottom"), Ui.tr("Nordlicht", "Aurora")};
    }

    private void colours(GuiGraphicsExtractor g, float x, float y, SkyConfig c, float a) {
        GlassUi.tile(g, x, y, IN, 132, 30, 0f, 0f, a);
        boolean fixed = c != null && c.photo() != null, lights = lights();
        if (fixed && lights) which = 3;
        else if (which == 3 && !lights) which = 0;
        String[] names = names();
        float bx = x + 14;
        for (int i = 0; i < 4; i++) {
            int n = i;
            boolean can = c != null && (i < 3 ? !fixed : lights);
            float w = GlassUi.pillW(names[i], 40);
            GlassUi.pill(g, bx, y + 14, 40, names[i], m.soft("skycol" + i, can && m.zone(bx, y + 14, w, 40, () -> choose(n, second)), 70f), m.soft("onskycol" + i, can && which == i, 80f), can ? a : a * 0.4f);
            bx += w + 6;
        }
        boolean can = c != null && (which < 3 ? !fixed : lights);
        if (can && which == 3) for (int i = 0; i < 2; i++) {
            boolean b = i == 1;
            float cx = x + IN - 72 + 44 * i;
            GlassUi.dot(g, cx, y + 34, 32, b ? c.auroraB() : c.auroraA(), m.soft("ab" + i, m.zone(cx - 20, y + 14, 40, 40, () -> choose(3, b)), 70f), m.soft("onab" + i, second == b, 80f), a);
        }
        if (!can && c != null) {
            GlassUi.textC(g, Ui.t(Ui.tr("Foto-Himmel: Farben sind fest", "Photo sky: colours are fixed")), x + IN / 2f, y + 94, 16, GlassUi.WHITE, a);
            return;
        }
        int now = can ? SkyStore.colour(c, field()) : -1;
        if (!can) a *= 0.4f;
        for (int i = 0; i <= COLOURS.length; i++) {
            float cx = dotX(x, i), cy = y + 94;
            boolean plus = i == COLOURS.length;
            int rgb = plus ? now : COLOURS[i];
            float hv = m.soft("dot" + i, can && m.zone(cx - 27, cy - 27, 54, 54, plus ? () -> own = !own : () -> {
                SkyStore.set(field(), SkyStore.hex(rgb));
                SkyStore.save();
                changed();
            }), 70f), sel = m.soft("ondot" + i, plus ? own : now == rgb, 80f);
            if (!plus) GlassUi.dot(g, cx, cy, 46, rgb, hv, sel, a);
            else {
                GlassUi.tile(g, cx - 23, cy - 23, 46, 46, 23, hv, sel, a);
                LiquidGlass.fill(g, cx - 9, cy - 1.5f, 18, 3, 1.5f, Kit.al(GlassUi.WHITE, a));
                LiquidGlass.fill(g, cx - 1.5f, cy - 9, 3, 18, 1.5f, Kit.al(GlassUi.WHITE, a));
            }
        }
    }

    private static float dotX(float x, int i) {
        return x + 38 + 56 * i;
    }

    /** Your own colour instead of the parts. */
    private void mix(GuiGraphicsExtractor g, float x, float y, float a) {
        GlassUi.tile(g, x, y, IN, 200, 30, 0f, 0f, a);
        sliders.draw(m, g, x + 18, y + 14, IN - 36, a, () -> {
            // every change builds the sky anew: ten times a second is enough
            if (Kit.ms() - moved < 100) return;
            moved = Kit.ms();
            SkyStore.set(field(), SkyStore.hex(sliders.rgb()));
        }, () -> {
            SkyStore.set(field(), SkyStore.hex(sliders.rgb()));
            SkyStore.save();
            list = SkyStore.list();
        });
        String done = Ui.tr("Fertig", "Done");
        GlassUi.button(g, x + 18, y + 142, IN - 36, 46, done, m.soft("skydone", m.zone(x + 18, y + 142, IN - 36, 46, () -> own = false), 70f), a);
    }

    // ------------------------------------------------------------------ without a world

    private static void preview(GuiGraphicsExtractor g, float right, float y, SkyConfig c, float a) {
        float w = Math.min(900, right - 60), h = w * 506 / 900f, x = (right - w) / 2f, t = y + (ObiMenu.H - h) / 2f;
        LiquidGlass.glow(g, x, t + 8, w, h, 34, 24, Kit.al(0x90080414, a));
        SkyPictures.draw(g, "preview", c, SkyPaint.SKY, x, t, w, h, 34, a);
        LiquidGlass.ring(g, x, t, w, h, 34, 1.5f, Kit.al(0xA0FFFFFF, a), Kit.al(0x60FFFFFF, a));
    }

    // ------------------------------------------------------------------ game tests

    /** The middle of a sky (by key), a part, a colour ("dot0".."dot8"), "col0".."col3", "done" or "reset". */
    float[] at(String what) {
        float x = px + 28;
        for (int i = 0; i < list.size(); i++) if (list.get(i).key().equals(what)) {
            scroll.to(i / 3 * (SKY_H + 12));
            scroll.run((list.size() + 2) / 3 * (SKY_H + 12) - 12 - SKIES, 10000);
            return new float[]{x + i % 3 * SX + TW / 2f, py + SKY_Y + i / 3 * (SKY_H + 12) - scroll.at() + SKY_H / 2f};
        }
        int p = SkyStore.PARTS.indexOf(what);
        if (p >= 0) return new float[]{x + p % 3 * SX + TW / 2f, py + PART_Y + p / 3 * (PART_H + 10) + PART_H / 2f};
        if (what.startsWith("dot")) return new float[]{dotX(x, what.charAt(3) - '0'), py + FIELD_Y + 94};
        if (what.startsWith("col")) {
            float bx = x + 14;
            for (int i = 0; i < what.charAt(3) - '0'; i++) bx += GlassUi.pillW(names()[i], 40) + 6;
            return new float[]{bx + 20, py + FIELD_Y + 34};
        }
        return new float[]{x + IN / 2f, py + (what.equals("done") ? PART_Y + 165 : 717)};
    }

    /** x of a slider at this value, y of its row. */
    float[] slider(int row, float v) {
        return new float[]{ColourSliders.at(px + 46, IN - 36, v), py + PART_Y + 14 + ColourSliders.ROW * (row + 0.5f)};
    }
}
