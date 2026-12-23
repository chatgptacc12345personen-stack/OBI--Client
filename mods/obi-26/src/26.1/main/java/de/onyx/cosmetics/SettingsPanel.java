package de.onyx.cosmetics;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;

/** Settings at the right edge, the rest of the screen is free for the game: "Zurück" and the switch, what it is, and what can be set. */
abstract class SettingsPanel {
    /** Its left edge from the right side of the screen, and its width. */
    static final float RIGHT = 650, W = 580;
    static final float PAD = 34, IN = W - 2 * PAD;
    final ObiMenu m;
    /** The figure that stands in where the camera cannot show you. */
    float turn;
    private boolean figure;

    SettingsPanel(ObiMenu m) {
        this.m = m;
    }

    static SettingsPanel of(ObiMenu m, Features.Feature f) {
        return switch (f.id()) {
            case SelfView.ID -> new SelfSettings(m, f);
            case ItemScale.ID -> new ScaleSettings(m, f);
            case Zoom.ID -> new ZoomSettings(m, f);
            case Features.GUARD -> new GuardSettings(m, f);
            default -> new FeatureSettings(m, f);
        };
    }

    /** What the game shows beside it. */
    LiveView.Look look() {
        return LiveView.Look.OFF;
    }

    /** Long: 920 high instead of 700. */
    boolean tall() {
        return false;
    }

    /** How much further up picture and text stand, where the settings need the room. */
    float lift() {
        return 0f;
    }

    /** The mouse wheel. */
    void scrolled(float by) {}

    /** Another mouse button than the left one goes down or up. */
    void button(MouseButtonEvent c, boolean down) {}

    /** Has a search that takes what is typed. */
    boolean searches() {
        return false;
    }

    /** What is typed in it. */
    String query() {
        return "";
    }

    void query(String q) {}

    /** The settings are closed, or another screen comes. */
    void gone() {}

    abstract String name();

    abstract String about();

    /** The switch at the top, or null: there is nothing to switch yet. */
    abstract Boolean on();

    abstract void flip();

    /** The picture around cx, cy, about 120 high. */
    abstract void picture(GuiGraphicsExtractor g, float cx, float cy, float a);

    /** Everything under the head, from y down; x is the inner edge, IN the width. */
    abstract void body(GuiGraphicsExtractor g, float x, float y, float a);

    static float left() {
        return Kit.WM - RIGHT + PAD;
    }

    /** Is the drawn figure there instead of the game? While the settings go away it stays as it was: the camera is put back at once. */
    final boolean standsIn() {
        if (m.shows(this) && m.live()) figure = LiveView.figure();
        return figure;
    }

    final void draw(GuiGraphicsExtractor g, float a) {
        float x = left(), y = ObiMenu.top() + (tall() ? 80 : 190);
        if (standsIn() && a > 0.5f) figure(g);
        LiquidGlass.pane(g, x - PAD, y, W, tall() ? 920 : 700, 56, a);
        String s = Ui.tr("Zurück", "Back");
        float w = GlassUi.buttonW(s);
        GlassUi.button(g, x, y + 34, w, GlassUi.BUTTON_H, s, m.soft("back", m.zone(x, y + 34, w, GlassUi.BUTTON_H, m::back), 70f), a);
        Boolean is = on();
        if (is != null) {
            s = is ? Ui.tr("An", "On") : Ui.tr("Aus", "Off");
            w = GlassUi.switchButtonW(s);
            boolean over = m.zone(x + IN - w, y + 34, w, GlassUi.BUTTON_H, this::flip);
            GlassUi.switchButton(g, x + IN - w, y + 34, s, m.soft("on-master", is, 90f), m.soft("master", over, 70f), a);
        }
        picture(g, x + 62, y + 168 - lift(), a);
        List<String> l = ObiNews.wrap(about(), IN - 146, 17, 7);
        float ty = y + Math.max(122, 168 - 12 * l.size()) - lift();
        float px = GlassUi.fitPx(name(), IN - 146, 25, 18);
        GlassUi.text(g, Kit.fit(name(), IN - 146, px, true), x + 146, ty, px, GlassUi.WHITE, a);
        for (int i = 0; i < l.size(); i++) GlassUi.text(g, Ui.t(l.get(i)), x + 146, ty + 33 + i * 24, 17, GlassUi.WHITE, a);
        body(g, x, Math.max(y + 248, ty + 40 + l.size() * 24), a);
    }

    /** A long button; without act it is locked. Returns where the next thing begins. */
    final float button(GuiGraphicsExtractor g, float x, float y, float w, String label, float a, Runnable act) {
        GlassUi.button(g, x, y, w, 62, label, m.soft("b" + label, act != null && m.zone(x, y, w, 62, act), 70f), a);
        return y + 62 + 14;
    }

    /** A line with a switch at its end; without act it is locked. */
    final float line(GuiGraphicsExtractor g, float x, float y, String label, boolean on, float a, Runnable act) {
        return line(g, x, y, label, null, on, a, act);
    }

    /** The same with a smaller line under its name. */
    final float line(GuiGraphicsExtractor g, float x, float y, String label, String more, boolean on, float a, Runnable act) {
        float h = more == null ? 62 : 74;
        GlassUi.tile(g, x, y, IN, h, 30, m.soft("l" + label, act != null && m.zone(x, y, IN, h, act), 70f), 0f, a);
        GlassUi.text(g, Kit.fit(label, IN - 120, 18, true), x + 24, y + (more == null ? 31 : 25), 18, GlassUi.WHITE, a);
        if (more != null) GlassUi.text(g, Ui.t(more), x + 24, y + 50, 16, GlassUi.WHITE, a);
        GlassUi.toggle(g, x + IN - 20 - GlassUi.BIG_TOGGLE_W, y + (h - GlassUi.BIG_TOGGLE_H) / 2f, GlassUi.BIG_TOGGLE_W, GlassUi.BIG_TOGGLE_H, m.soft("on" + label, on, 90f), a);
        return y + h + 14;
    }

    /** A line that leads somewhere, with a value at its end. */
    final float row(GuiGraphicsExtractor g, float x, float y, String label, String value, float a, Runnable act) {
        GlassUi.tile(g, x, y, IN, 62, 30, m.soft("w" + label, act != null && m.zone(x, y, IN, 62, act), 70f), 0f, a);
        float w = Kit.width(Ui.b(label), 18);
        GlassUi.text(g, Ui.b(label), x + 24, y + 31, 18, GlassUi.WHITE, a);
        GlassUi.textR(g, Kit.fit(value, IN - 72 - w, 18, true), x + IN - 24, y + 31, 18, GlassUi.WHITE, a);
        return y + 62 + 14;
    }

    /** A slider that is dragged; v = 0..1, end = let go. */
    final void slider(GuiGraphicsExtractor g, float x, float y, float w, String label, String value, float v, boolean usable, float a, Consumer<Float> set, Runnable end) {
        slider(m, g, x, y, w, label, value, v, usable, a, set, end);
    }

    /** The same on a page. */
    static void slider(ObiMenu m, GuiGraphicsExtractor g, float x, float y, float w, String label, String value, float v, boolean usable, float a, Consumer<Float> set, Runnable end) {
        boolean over = usable && m.zone(x, y, w, GlassUi.SLIDER_H, () -> m.grab(new ObiMenu.Grab() {
            @Override
            public void move(float mx, float dx, float dy) {
                set.accept(GlassUi.sliderAt(mx, x, w));
            }

            @Override
            public void end() {
                end.run();
            }
        }));
        GlassUi.slider(g, x, y, w, label, value, v, m.soft("sl" + label, over, 70f), a);
    }

    /** The switch beside a slider. */
    final void cell(GuiGraphicsExtractor g, float x, float y, String key, boolean on, boolean usable, float a, Runnable act) {
        boolean over = usable && m.zone(x, y, GlassUi.CELL_W, GlassUi.SLIDER_H, act);
        GlassUi.switchCell(g, x, y, m.soft("oncell" + key, on, 90f), m.soft("cell" + key, over, 70f), a);
    }

    /** Dimmed while the feature is off: nothing in it would do anything. */
    final float dim(boolean usable, float a) {
        return a * (0.4f + 0.6f * m.soft("usable", usable, 90f));
    }

    /** A sentence in the free part of the screen. */
    static void say(GuiGraphicsExtractor g, String s, float cy, float a) {
        float w = Kit.width(Ui.b(s), 19) + 56, cx = (Kit.WM - RIGHT) / 2f;
        LiquidGlass.pane(g, cx - w / 2f, cy - 28, w, 56, 28, a);
        GlassUi.textC(g, Ui.b(s), cx, cy, 19, GlassUi.WHITE, a);
    }

    /** A field with a heading and some text. */
    final float note(GuiGraphicsExtractor g, float x, float y, String title, String text, float a) {
        List<String> l = ObiNews.wrap(text, IN - 48, 17, 5);
        List<String> head = Kit.width(Ui.b(title), 18) <= IN - 48 ? List.of(title) : ObiNews.wrap(title, (IN - 48) * 0.92f, 18, 3); // bold is a little wider
        float more = (head.size() - 1) * 25, h = 66 + more + l.size() * 24;
        GlassUi.tile(g, x, y, IN, h, 30, 0f, 0f, a);
        for (int i = 0; i < head.size(); i++) GlassUi.text(g, Kit.fit(head.get(i), IN - 48, 18, true), x + 24, y + 30 + i * 25, 18, GlassUi.WHITE, a);
        for (int i = 0; i < l.size(); i++) GlassUi.text(g, Ui.t(l.get(i)), x + 24, y + 60 + more + i * 24, 17, GlassUi.WHITE, a);
        return y + h + 14;
    }

    /** You as a drawn figure in the free part of the screen: walls are too close for the camera, or there is no world. */
    private void figure(GuiGraphicsExtractor g) {
        float cx = (Kit.WM - RIGHT) / 2f, cy = Kit.HM / 2f, s = 330f;
        boolean behind = look() == LiveView.Look.BEHIND;
        if (!LiveFigure.possible()) {
            ObiActor.Pose p = new ObiActor.Pose();
            p.bodyYaw = (behind ? 157f : -20f) + turn;
            ObiActor.draw(g, cx * Kit.U, (cy + 300) * Kit.U, 300 * Kit.U, p);
            return;
        }
        LiveFigure.world(g, cx, cy, s, (behind ? 18f : 200f) - turn, cx - 560, cy - 480, cx + 560, cy + 480);
    }
}
