package de.onyx.cosmetics;

import java.util.Arrays;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** "Zoom": how close, how it moves, the mouse, and the way to its key; the game beside it zooms while you set it up. */
final class ZoomSettings extends SettingsPanel {
    private static final float LO = 1.5f, HI = 10f;
    private final Features.Feature f;
    /** The strength is being dragged, and until when it is still shown after that. */
    private boolean dragging;
    /** The zoom key is a mouse button and held; with a menu open Minecraft does not keep track of it. */
    private boolean pressed;
    private long until;

    ZoomSettings(ObiMenu m, Features.Feature f) {
        super(m);
        this.f = f;
    }

    @Override
    boolean tall() {
        return true;
    }

    @Override
    String name() {
        return f.name();
    }

    @Override
    String about() {
        return Features.about(f.id());
    }

    @Override
    Boolean on() {
        return Zoom.resting() ? null : Zoom.on;
    }

    @Override
    void flip() {
        Features.set(f.id(), !Zoom.on);
    }

    @Override
    void picture(GuiGraphicsExtractor g, float cx, float cy, float a) {
        MenuPictures.feature(g, f.id(), cx, cy, 1.1f, 1f, false, a);
    }

    @Override
    void button(MouseButtonEvent c, boolean down) {
        if (Keys.ZOOM.matchesMouse(c)) pressed = down;
    }

    @Override
    void gone() {
        dragging = pressed = false;
        until = 0;
        Zoom.preview(false);
    }

    private static float top() {
        return ObiMenu.top() + 80 + 248;
    }

    /** The places of the two sliders, {x, y, width}: strength, mouse. */
    static float[] slider(int i) {
        return new float[]{left(), top() + i * 253, IN};
    }

    /** The lines under them, {x, y}: smooth, wheel, key. */
    static float[] line(int i) {
        return new float[]{left(), top() + (i == 2 ? 354 : 101 + i * 76)};
    }

    @Override
    void body(GuiGraphicsExtractor g, float x, float y, float a) {
        boolean is = Zoom.on && !Zoom.resting();
        float dim = dim(is, a);
        float[] s = slider(0);
        float v = Zoom.strength();
        slider(g, s[0], s[1], s[2], Ui.tr("Zoom-Stärke", "Zoom strength"), Kit.num(v, v == Math.round(v) ? 0 : 1) + Ui.tr("-fach", "x"), (v - LO) / (HI - LO), is, dim, to -> {
            Zoom.strength(Math.round((LO + (HI - LO) * to) * 2f) / 2f);
            dragging = true;
        }, () -> {
            dragging = false;
            until = Kit.ms() + 800;
            Zoom.save();
        });
        line(g, x, line(0)[1], Ui.tr("Weicher Übergang", "Smooth zoom"), Zoom.smooth, dim, !is ? null : () -> {
            Zoom.smooth = !Zoom.smooth;
            Zoom.save();
        });
        line(g, x, line(1)[1], Ui.tr("Stufe mit dem Mausrad", "Change with mouse wheel"), Zoom.wheel, dim, !is ? null : () -> {
            Zoom.wheel = !Zoom.wheel;
            Zoom.save();
        });
        s = slider(1);
        int slow = Math.round(Zoom.slow() * 100);
        slider(g, s[0], s[1], s[2], Ui.tr("Maus beim Zoomen bremsen", "Slow the mouse while zooming"), slow == 0 ? Ui.tr("Aus", "Off") : slow + " %", Zoom.slow(), is, dim, to -> Zoom.slow(Math.round(to * 20f) / 20f), Zoom::save);
        Minecraft mc = Minecraft.getInstance();
        String key = Keys.ZOOM.isUnbound() ? Ui.tr("Keine", "None") : Keys.ZOOM.getTranslatedKeyMessage().getString();
        y = row(g, x, line(2)[1], Ui.tr("Taste", "Key"), key + Ui.tr(", ändern", ", change"), a, () -> mc.gui.setScreen(new KeyBindsScreen(m, mc.options)));
        if (Zoom.resting()) note(g, x, y, Ui.tr("Zoomify ist installiert", "Zoomify is installed"), Ui.tr("Der OBI-Zoom ruht, damit es nicht doppelt zoomt.", "OBI zoom rests so it does not zoom twice."), a);
        else if (ZoomGame.keyIsSaveToolbar() && !Keys.ZOOM.isUnbound()) note(g, x, y, key + Ui.tr(" + Zahl beim Zoomen", " + number while zooming"), Ui.tr("Wechselt nur den Platz und speichert keine Kreativ-Leiste.", "Only switches the slot and saves no creative hotbar.")
            + (twice(mc) ? Ui.tr(" Die Taste ist noch anders belegt.", " The key is used elsewhere too.") : ""), a);
        else if (twice(mc)) note(g, x, y, Ui.tr("Diese Taste ist doppelt belegt", "This key is used twice"), Ui.tr("In Minecraft liegt darauf noch etwas anderes.", "Minecraft has something else on it as well."), a);
        button(g, x, ObiMenu.top() + 80 + 816, IN, Ui.tr("Zurücksetzen", "Reset"), dim, !is ? null : Zoom::reset);

        boolean show = is && m.shows(this) && (dragging || Kit.ms() < until || pressed || Keys.held(Keys.ZOOM));
        Zoom.preview(show);
        if (a > 0.9f && LiveView.possible()) aim(g);
        else if (!LiveView.possible()) say(g, Ui.tr("In einer Welt siehst du es hier", "In a world you see it here"), Kit.HM / 2f, a);
    }

    /** Something else happens with this key too. Saving a hotbar does not count, it waits while you zoom; nor do the keys that need F3. */
    static boolean twice(Minecraft mc) {
        return !Keys.ZOOM.isUnbound() && Arrays.stream(mc.options.keyMappings).anyMatch(k -> k != Keys.ZOOM && k != mc.options.keySaveHotbarActivator && k.getCategory() != KeyMapping.Category.DEBUG && k.saveString().equals(Keys.ZOOM.saveString()));
    }

    /** The crosshair, where the zoom goes to. */
    private static void aim(GuiGraphicsExtractor g) {
        Visuals v = Visuals.current;
        if (v != null && !v.crosshair.equals("vanilla") && !v.crosshair.equals("none")) Crosshair.draw(g, v);
        else g.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("hud/crosshair"), (g.guiWidth() - 15) / 2, (g.guiHeight() - 15) / 2, 15, 15);
    }
}
