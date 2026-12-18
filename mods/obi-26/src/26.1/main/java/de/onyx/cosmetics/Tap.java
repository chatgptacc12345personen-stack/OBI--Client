package de.onyx.cosmetics;

import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/**
 * Anything clickable in the OBI lobby and pause menu: the look comes from a painter, this class brings the
 * motion (hover eases in and out, a press squeezes it a little, locked ones shake their head). Places are
 * in the menu's own pixels (see Kit).
 */
final class Tap extends AbstractWidget {
    interface Paint {
        /** x, y, w, h in Kit pixels, a = how visible. */
        void draw(GuiGraphicsExtractor g, Tap t, float x, float y, float w, float h, float a);
    }

    final float x, y, w, h;
    /** Eased 0..1: mouse over it, pressed, switched on. */
    float hover, press, sel = -1f;
    boolean on, locked, plain;
    /** Mouse wheel over it: 1 = up, -1 = down. */
    java.util.function.IntConsumer wheel;
    private final Paint paint;
    private final Runnable action;
    private final Supplier<float[]> motion;
    private long last = -1L, shakeAt = -10000L;

    Tap(float x, float y, float w, float h, String name, Supplier<float[]> motion, Paint paint, Runnable action) {
        super(Math.round(x * Kit.U), Math.round(y * Kit.U), Math.max(1, Math.round(w * Kit.U)), Math.max(1, Math.round(h * Kit.U)), Component.literal(name));
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        this.paint = paint;
        this.action = action;
        this.motion = motion;
    }

    Tap lock() {
        locked = true;
        return this;
    }

    Tap on(boolean v) {
        on = v;
        return this;
    }

    /** No squeeze when pressed (the player, for example). */
    Tap plain() {
        plain = true;
        return this;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        long now = Util.getMillis();
        float dt = last < 0 ? 0f : Math.min(50f, now - last);
        last = now;
        boolean keys = isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard();
        hover += ((active && (isHovered() || keys) ? 1f : 0f) - hover) * Math.min(1f, dt / 80f);
        press += (0f - press) * Math.min(1f, dt / 110f);
        if (sel < 0f) sel = on ? 1f : 0f;
        sel += ((on ? 1f : 0f) - sel) * Math.min(1f, dt / 90f);
        float[] m = motion.get();
        if (m[0] <= 0.01f) return;
        float dx = m[1];
        float q = (now - shakeAt) / 420f;
        if (q < 1f) dx += (float) Math.sin(q * Math.PI * 5) * 4f * (1f - q);
        if (press > 0.01f && !plain) {
            float k = 1f - 0.045f * press, cx = (x + dx + w / 2f) * Kit.U, cy = (y + m[2] + h / 2f) * Kit.U;
            var mat = g.pose();
            mat.pushMatrix();
            mat.translate(cx, cy);
            mat.scale(k, k);
            mat.translate(-cx, -cy);
            paint.draw(g, this, x + dx, y + m[2], w, h, m[0]);
            mat.popMatrix();
        } else {
            paint.draw(g, this, x + dx, y + m[2], w, h, m[0]);
        }
    }

    private void run() {
        if (motion.get()[0] < 0.5f) return; // still coming in, or on its way out
        press = 1f;
        if (locked) shakeAt = Util.getMillis();
        else action.run();
    }

    @Override
    public void onClick(MouseButtonEvent click, boolean doubled) {
        run();
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (wheel == null || dy == 0) return false;
        wheel.accept(dy > 0 ? 1 : -1);
        return true;
    }

    @Override
    public void playDownSound(SoundManager sounds) {
        if (!locked) super.playDownSound(sounds);
    }

    @Override
    public boolean keyPressed(KeyEvent input) {
        if (active && visible && isFocused() && input.isSelection()) {
            playDownSound(Minecraft.getInstance().getSoundManager());
            run();
            return true;
        }
        return false;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput builder) {
        defaultButtonNarrationText(builder);
    }
}
