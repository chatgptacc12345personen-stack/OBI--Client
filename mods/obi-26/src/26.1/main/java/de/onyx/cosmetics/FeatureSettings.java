package de.onyx.cosmetics;

import de.onyx.cosmetics.wear.Wear;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Features that are shaped in the launcher: the switch, where to shape them, and what can be chosen in-game already. */
final class FeatureSettings extends SettingsPanel {
    private final Features.Feature f;

    FeatureSettings(ObiMenu m, Features.Feature f) {
        super(m);
        this.f = f;
    }

    @Override
    LiveView.Look look() {
        return switch (f.id()) {
            case "wings", "cape", "back" -> LiveView.Look.BEHIND;
            case "crown", "skin" -> LiveView.Look.FRONT;
            default -> LiveView.Look.OFF;
        };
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
        return Features.setUp(f.id()) ? Features.isOn(f.id()) : null;
    }

    @Override
    void flip() {
        m.flip(f.id());
    }

    @Override
    void picture(GuiGraphicsExtractor g, float cx, float cy, float a) {
        MenuPictures.feature(g, f.id(), cx, cy, 0.99f, 1f, false, a);
    }

    @Override
    void body(GuiGraphicsExtractor g, float x, float y, float a) {
        boolean ready = Features.setUp(f.id());
        String at = Features.launcher(f.id());
        Wear.Slot wear = Features.wear(f.id());
        // your own crosshair in the free middle of the screen, as in the game
        Visuals v = Visuals.current;
        if (f.id().equals("crosshair") && a > 0.9f && v != null && !v.crosshair.equals("vanilla") && !v.crosshair.equals("none")) Crosshair.draw(g, v);
        if (f.id().equals("menu")) {
            note(g, x, y, ready ? Ui.tr("Gilt sofort", "Works at once") : Ui.tr("Noch nicht eingerichtet", "Not set up yet"), ready ? Ui.tr("Du siehst es, sobald du die Welt verlässt.", "You see it as soon as you leave the world.")
                : Ui.tr("Das Hauptmenü gibt es, wenn du das Spiel mit dem OBI Launcher startest.", "The main menu is there when you start the game with the OBI Launcher."), a);
            return;
        }
        if (f.id().equals(ObiPeers.ID)) {
            button(g, x, y, IN, Ui.tr("Mein Outfit", "My outfit"), a, () -> m.show(ObiMenu.OUTFIT));
            return;
        }
        if (f.id().equals("sky")) y = note(g, x, y, Ui.tr("Eigene Himmel", "Your own skies"),
            Ui.tr("Neue machst du im Launcher unter AI Studio, Himmel. Vorlagen, Teile und Farben gibt es auch hier.", "Make new ones in the launcher under AI Studio, Sky. Presets, parts and colours are here as well."), a);
        else if (at != null) y = note(g, x, y, ready ? Ui.tr("Im Launcher gestalten", "Shape it in the launcher") : Ui.tr("Noch nicht eingerichtet", "Not set up yet"),
            ready ? at + Ui.tr(". Farben, Formen und Feinheiten stellst du dort ein.", ". Colours, shapes and details are set there.")
                : Ui.tr("Im Launcher: ", "In the launcher: ") + at + Ui.tr(". Danach kannst du es hier an- und ausschalten.", ". After that you can switch it on and off here."), a);
        else if (!ready) y = note(g, x, y, Ui.tr("Nicht eingerichtet", "Not set up"), wear != null ? Ui.tr("Die Auswahl dafür findest du auf der Seite Outfit.", "You find what to choose on the page Outfit.")
            : Ui.tr("Im Launcher gibt es dafür zurzeit keinen Bereich. Wer es früher eingerichtet hat, schaltet es hier an und aus.", "The launcher has no place for it at the moment. If you set it up earlier, you switch it here."), a);
        else if (wear == null) y = note(g, x, y, Ui.tr("Schon eingerichtet", "Set up already"), Ui.tr("Farbe und Form bleiben, wie sie sind. Im Launcher gibt es dafür zurzeit keinen Bereich.", "Colour and shape stay as they are. The launcher has no place for it at the moment."), a);
        if (wear != null) button(g, x, y, IN, Ui.tr("Im Outfit aussuchen", "Choose in the outfit"), a, () -> {
            ObiWardrobe.slot = wear;
            m.show(ObiMenu.OUTFIT);
        });
        else if (f.id().equals("sky")) button(g, x, y, IN, Ui.tr("Himmel aussuchen", "Choose a sky"), a, () -> m.show(ObiMenu.SKY));
        else if (f.id().equals("swing") || f.id().equals("inspect") || ready && f.id().equals("back")) button(g, x, y, IN, Ui.tr("Waffen-Design aussuchen", "Choose a weapon design"), a, () -> m.show(ObiMenu.DESIGNS));
    }
}
