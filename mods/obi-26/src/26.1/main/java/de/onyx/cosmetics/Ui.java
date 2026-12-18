package de.onyx.cosmetics;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/**
 * Text in the OBI menu: Instrument Sans, the launcher's own font (assets/obi/font, made by
 * scripts/make-ui-font.mjs), regular and semibold. Characters it lacks fall back to Minecraft's font.
 */
public final class Ui {
    private Ui() {}

    private static final FontDescription REG = new FontDescription.Resource(Identifier.fromNamespaceAndPath("obi", "ui"));
    private static final FontDescription BOLD = new FontDescription.Resource(Identifier.fromNamespaceAndPath("obi", "ui_bold"));

    private static final FontDescription DISPLAY = new FontDescription.Resource(Identifier.fromNamespaceAndPath("obi", "display"));
    private static final FontDescription LIGHT = new FontDescription.Resource(Identifier.fromNamespaceAndPath("obi", "display_light"));

    /** Big headings (Unbounded, bold). */
    public static MutableComponent d(String s) {
        return Component.literal(s).setStyle(Style.EMPTY.withFont(DISPLAY));
    }

    /** Big headings, light. */
    public static MutableComponent dl(String s) {
        return Component.literal(s).setStyle(Style.EMPTY.withFont(LIGHT));
    }

    public static MutableComponent t(String s) {
        return Component.literal(s).setStyle(Style.EMPTY.withFont(REG));
    }

    public static MutableComponent b(String s) {
        return Component.literal(s).setStyle(Style.EMPTY.withFont(BOLD));
    }

    /** Your accent colour from the launcher (RGB, no alpha); OBI violet if none was handed over. */
    public static int accent() {
        if (Kit.styleAccent >= 0) return Kit.styleAccent;
        try {
            var m = ObiImages.actorMeta();
            if (m != null && m.has("accent")) return Integer.parseInt(m.get("accent").getAsString(), 16) & 0xFFFFFF;
        } catch (RuntimeException ignored) {
        }
        return 0x8B5CF6;
    }

    /** The accent mixed towards white (t = 0..1), RGB. */
    public static int light(int rgb, float t) {
        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
        r += Math.round((255 - r) * t);
        g += Math.round((255 - g) * t);
        b += Math.round((255 - b) * t);
        return r << 16 | g << 8 | b;
    }

    /** The accent mixed towards black (t = 0..1), RGB. */
    public static int dark(int rgb, float t) {
        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
        return Math.round(r * (1 - t)) << 16 | Math.round(g * (1 - t)) << 8 | Math.round(b * (1 - t));
    }

    public static boolean de() {
        String code = Minecraft.getInstance().getLanguageManager().getSelected();
        return code != null && code.startsWith("de");
    }

    public static String tr(String de, String en) {
        return de() ? de : en;
    }

    public static Font font() {
        return Minecraft.getInstance().font;
    }

    /** The OBI font is built 12 units tall and always drawn at this scale (narrow letter gaps). */
    public static final float K = 0.75f;

    /** Width in GUI units as drawn by draw(..., 1f, ...). */
    public static float width(Component t) {
        return font().width(t) * K;
    }

    /** Text cut to a width with "…" (in the OBI font). */
    public static MutableComponent fit(String s, int width, boolean bold) {
        MutableComponent full = bold ? b(s) : t(s);
        if (width(full) <= width) return full;
        String cut = s;
        while (!cut.isEmpty() && width(bold ? b(cut + "…") : t(cut + "…")) > width) cut = cut.substring(0, cut.length() - 1);
        return bold ? b(cut + "…") : t(cut + "…");
    }

    /** Draws text scaled (k < 1 = smaller), top left at (x, y). */
    public static void draw(GuiGraphicsExtractor g, Component text, float x, float y, float k, int argb) {
        if ((argb >>> 24) < 6) return;
        var m = g.pose();
        m.pushMatrix();
        m.translate(x, y);
        m.scale(k * K, k * K);
        g.text(font(), text, 0, 0, argb, false);
        m.popMatrix();
    }

    // ------------------------------------------------------------------ the fine fonts

    // The same letters built 48 units tall and drawn at a quarter: Minecraft rounds every letter's width up to
    // whole units, which at 12 units makes the words look spaced out.
    private static final String FINE = " !\"#$%&'()*+,-./0123456789:;<=>?@ABCDEFGHIJKLMNOPQRSTUVWXYZ[\\]^_`abcdefghijklmnopqrstuvwxyz{|}~\u00c4\u00d6\u00dc\u00e4\u00f6\u00fc\u00df\u00e9\u00e8\u00ea\u00e0\u00e2\u00e1\u00e7\u00f1\u00ed\u00f3\u00fa\u00f4\u00fb\u00eb\u00ef\u00c9\u00c8\u00c0\u00c7\u00b7\u2026\u2013\u2014\u201e\u201c\u201d\u2018\u2019\u00ab\u00bb\u20ac\u00b0\u00d7\u2192\u2190\u2191\u2193\u2022\u2713";
    private static final java.util.Map<FontDescription, FontDescription> FINER = java.util.Map.of(REG, x("ui"), BOLD, x("ui_bold"), DISPLAY, x("display"), LIGHT, x("display_light"));

    private static FontDescription x(String n) {
        return new FontDescription.Resource(Identifier.fromNamespaceAndPath("obi", n + "_x"));
    }

    /** The text in the fine font, or null if it has letters that font lacks. */
    static Component fine(Component t) {
        FontDescription f = FINER.get(t.getStyle().getFont());
        if (f == null || !t.getSiblings().isEmpty()) return null;
        String s = t.getString();
        for (int i = 0; i < s.length(); i++) if (FINE.indexOf(s.charAt(i)) < 0) return null;
        return Component.literal(s).setStyle(Style.EMPTY.withFont(f));
    }

    static boolean display(Component t) {
        FontDescription f = t.getStyle().getFont();
        return DISPLAY.equals(f) || LIGHT.equals(f);
    }
}
