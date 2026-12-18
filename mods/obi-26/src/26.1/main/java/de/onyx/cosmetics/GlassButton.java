package de.onyx.cosmetics;

import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/**
 * A button of the OBI main menu in the launcher's style: small, rounded, the OBI font. PRIMARY is the
 * violet main action, NORMAL a quiet dark pill, LINK plain text, ROW a list entry (with a tick when
 * selected), TAB a tab label. Hover eases in and out; position and fade come from the menu's motion.
 */
public final class GlassButton extends AbstractWidget {
    public enum Kind { PRIMARY, NORMAL, LINK, ROW, TAB }

    private final Kind kind;
    private final String label, sub;
    private final Supplier<float[]> motion; // {alpha, dx, dy}
    private final Runnable action;
    boolean selected;
    private float hover;
    private long last = -1L;

    GlassButton(int x, int y, int w, int h, String label, String sub, Kind kind, Supplier<float[]> motion, Runnable action) {
        super(x, y, w, h, Component.literal(label));
        this.kind = kind;
        this.label = label;
        this.sub = sub;
        this.motion = motion;
        this.action = action;
    }

    private static int mix(int a, int b, float t) {
        int r = 0;
        for (int s = 0; s < 32; s += 8) {
            int ca = (a >>> s) & 255, cb = (b >>> s) & 255;
            r |= Math.round(ca + (cb - ca) * t) << s;
        }
        return r;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        float[] mo = motion.get();
        float p = mo[0];
        if (p <= 0.01f) return;
        long now = Util.getMillis();
        float dt = last < 0 ? 0f : Math.min(50f, now - last);
        last = now;
        float target = active && (isHovered() || isFocused()) ? 1f : 0f;
        hover += (target - hover) * Math.min(1f, dt / 70f);

        float x = getX() + mo[1], y = getY() + mo[2], w = getWidth(), h = getHeight();
        int acc = Ui.accent();
        Glass.begin(g);
        switch (kind) {
            case PRIMARY -> Glass.pill(x, y, w, h, h / 2f, Glass.alpha(mix(0xE0000000 | Ui.dark(acc, 0.12f), 0xFF000000 | Ui.light(acc, 0.18f), hover), p));
            case NORMAL -> Glass.pill(x, y, w, h, h / 2f, Glass.alpha(mix(0x8C0E0B16, 0xC4000000 | Ui.dark(acc, 0.7f), hover), p));
            case ROW -> {
                int bg = selected ? 0x50000000 | acc : mix(0x00FFFFFF, 0x1EFFFFFF, hover);
                if ((bg >>> 24) > 0) Glass.pill(x, y, w, h, 4f, Glass.alpha(bg, p));
            }
            case TAB -> {
                if (selected) Glass.pill(x, y, w, h, h / 2f, Glass.alpha(0x30FFFFFF, p));
                else if (hover > 0.02f) Glass.pill(x, y, w, h, h / 2f, Glass.alpha(0x14FFFFFF, p * hover));
            }
            case LINK -> { }
        }
        Glass.end();

        int base = !active ? 0x8C8A96 : kind == Kind.LINK ? mix(0xB8B2C8, 0xFFFFFF, hover) & 0xFFFFFF : 0xFFFFFF;
        int col = Glass.alpha(0xFF000000 | base, p);
        boolean bold = kind == Kind.PRIMARY || kind == Kind.TAB && selected;
        if (kind == Kind.ROW) {
            int tx = Math.round(x) + 6, tw = Math.round(w) - 12 - (selected ? 8 : 0);
            boolean two = sub != null && h >= 20;
            float ty = two ? y + h / 2f - 8f : y + (h - 7f) / 2f;
            Ui.draw(g, Ui.fit(label, tw, false), tx, ty, 1f, col);
            if (two) Ui.draw(g, Ui.fit(sub, Math.round(tw / 0.8f), false), tx, ty + 9f, 0.8f, Glass.alpha(0xFFA9A3BC, p));
            if (selected) Ui.draw(g, Ui.b("✓"), x + w - 11, y + (h - 7f) / 2f, 1f, Glass.alpha(0xFF000000 | Ui.light(acc, 0.55f), p));
        } else {
            Component t = bold ? Ui.b(label) : Ui.t(label);
            float k = kind == Kind.LINK || kind == Kind.TAB ? 0.9f : 1f;
            float tw = Ui.width(t) * k;
            Ui.draw(g, t, x + (w - tw) / 2f, y + (h - 7f * k) / 2f - 0.5f, k, col);
        }
    }

    @Override
    public void onClick(MouseButtonEvent click, boolean doubled) {
        action.run();
    }

    @Override
    public boolean keyPressed(KeyEvent input) {
        if (active && visible && isFocused() && input.isSelection()) {
            playDownSound(Minecraft.getInstance().getSoundManager());
            action.run();
            return true;
        }
        return false;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput builder) {
        defaultButtonNarrationText(builder);
    }
}
