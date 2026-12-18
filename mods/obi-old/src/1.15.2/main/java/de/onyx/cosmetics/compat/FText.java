package de.onyx.cosmetics.compat;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.text.LiteralText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * 1.15.2: a text has no font in its style yet and no RGB colour. OBI's texts carry both here: the font as a
 * TextRenderer of the FontManager (one per font file, like 1.16's Style.withFont), the colour as RGB that
 * replaces the colour of the call. Parts appended with append() keep their own font and colour.
 */
public class FText extends LiteralText {
    public final Identifier font;
    /** RGB of this part, or -1 for the colour the text is drawn with. */
    public int rgb = -1;
    public boolean bold;

    public FText(String s, Identifier font) {
        super(s);
        this.font = font;
    }

    public static Identifier font(Text t) {
        return t instanceof FText f ? f.font : null;
    }

    public FText withRgb(int rgb) {
        this.rgb = rgb & 0xFFFFFF;
        return this;
    }

    public FText append(Text t) {
        method_10852(t);
        return this;
    }

    @Override
    public FText copy() {
        FText c = new FText(getRawString(), font);
        c.rgb = rgb;
        c.bold = bold;
        return c;
    }

    public static TextRenderer renderer(Identifier font) {
        MinecraftClient mc = MinecraftClient.getInstance();
        return font == null ? mc.textRenderer : mc.method_1568().method_2019(font);
    }

    /** This text and its appended parts, each once, in reading order. */
    private static List<Text> parts(Text t) {
        List<Text> out = new ArrayList<>();
        collect(t, out);
        return out;
    }

    private static void collect(Text t, List<Text> out) {
        out.add(t);
        for (Text s : t.getSiblings()) collect(s, out);
    }

    private static TextRenderer renderer(Text part, TextRenderer fallback) {
        Identifier f = font(part);
        return f == null ? fallback : renderer(f);
    }

    public static int width(TextRenderer fallback, Text t) {
        int w = 0;
        for (Text p : parts(t)) w += renderer(p, fallback).getWidth(p.asString());
        return w;
    }

    /** Draws the text part by part; returns the x after the last letter like TextRenderer.draw. */
    public static int draw(TextRenderer fallback, Matrix4f m, Text t, float x, float y, int color, boolean shadow) {
        VertexConsumerProvider.Immediate vc = VertexConsumerProvider.immediate(Tessellator.getInstance().getBuffer());
        float at = x;
        for (Text p : parts(t)) {
            String s = p.asString();
            if (s.isEmpty()) continue;
            int c = p instanceof FText f && f.rgb >= 0 ? (color & 0xFF000000) | f.rgb : color;
            TextRenderer r = renderer(p, fallback);
            r.method_22942(s, at, y, c, shadow, m, vc, false, 0, 15728880);
            at += r.getWidth(s);
        }
        vc.draw();
        return (int) Math.ceil(at);
    }

    /** Lines of at most the width, broken between words; every word keeps the font and colour of its part. */
    public static List<FText> wrap(TextRenderer fallback, Text t, int width) {
        List<FText> out = new ArrayList<>();
        FText line = null;
        int used = 0;
        for (Text p : parts(t)) {
            String s = p.asString();
            TextRenderer r = renderer(p, fallback);
            int i = 0;
            while (i < s.length()) {
                int j = s.indexOf(' ', i);
                j = j < 0 ? s.length() : j + 1;
                String word = s.substring(i, j);
                int w = r.getWidth(word);
                if (line != null && used + w > width && used > 0) {
                    out.add(line);
                    line = null;
                    used = 0;
                    word = word.stripLeading();
                    w = r.getWidth(word);
                }
                FText piece = new FText(word, font(p));
                if (p instanceof FText f) piece.rgb = f.rgb;
                if (line == null) line = piece;
                else line.append(piece);
                used += w;
                i = j;
            }
        }
        if (line != null) out.add(line);
        return out;
    }
}
