package de.onyx.cosmetics;

import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;

/** A one-line text field in the look of the lobby (Kit pixels). */
final class Input extends AbstractWidget {
    private final float x, y, w, h;
    private final String hint;
    private final Supplier<float[]> motion;
    private final Consumer<String> changed;
    private final Runnable enter;
    private final int max;
    String text;

    Input(float x, float y, float w, float h, String hint, String text, int max, Supplier<float[]> motion, Consumer<String> changed, Runnable enter) {
        super(Math.round(x * Kit.U), Math.round(y * Kit.U), Math.round(w * Kit.U), Math.round(h * Kit.U), Component.literal(hint));
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        this.hint = hint;
        this.text = text;
        this.max = max;
        this.motion = motion;
        this.changed = changed;
        this.enter = enter;
    }

    void set(String s) {
        text = s.length() > max ? s.substring(0, max) : s;
        changed.accept(text);
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        float[] m = motion.get();
        float a = m[0], bx = x + m[1], by = y + m[2];
        Kit.fill(g, bx, by, w, h, h / 2f, Kit.al(0x80000000, a));
        int e = isFocused() ? Kit.acc(0xC0) : isHovered() ? 0x50E8E0FF : 0x28E8E0FF;
        Kit.ring(g, bx, by, w, h, h / 2f, isFocused() ? 1.6f : 1f, Kit.al(e, a), Kit.al(e, a));
        if (text.isEmpty() && !isFocused()) {
            Kit.text(g, Ui.t(hint), bx + 20, by + h / 2f, 15, Kit.al(0xFF8F89A3, a));
            return;
        }
        Component t = Ui.t(text);
        Kit.text(g, t, bx + 20, by + h / 2f, 15, Kit.al(0xFFECE8F5, a));
        if (isFocused() && Kit.ms() % 1000 < 550) Kit.fill(g, bx + 22 + (text.isEmpty() ? 0 : Kit.width(t, 15)), by + h / 2f - 10, 2, 20, 1, Kit.al(0xFFECE8F5, a));
    }

    /** From 26.3 on letters only arrive while the game knows that a text field has the focus. */
    @Override
    public void setFocused(boolean focused) {
        super.setFocused(focused);
        Minecraft.getInstance().onTextInputFocusChange(this, focused);
    }

    @Override
    public void onClick(MouseButtonEvent click, boolean doubled) {}

    @Override
    public boolean charTyped(CharacterEvent in) {
        if (!isFocused() || !in.isAllowedChatCharacter()) return false;
        set(text + in.codepointAsString());
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent in) {
        if (!isFocused()) return false;
        if (in.isConfirmation()) enter.run();
        else if (in.key() == InputConstants.KEY_BACKSPACE) set(text.isEmpty() ? "" : text.substring(0, text.offsetByCodePoints(text.length(), -1)));
        else if (in.isPaste()) set(text + Minecraft.getInstance().keyboardHandler.getClipboard().strip());
        else return false;
        return true;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput builder) {
        defaultButtonNarrationText(builder);
    }
}
