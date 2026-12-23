package de.onyx.cosmetics;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

/** One mod of your profile: what it is, its switch for the next start, who needs it, and its own settings. */
final class ModSettings extends SettingsPanel {
    private final ProfileMods.Mod o;

    ModSettings(ObiMenu m, ProfileMods.Mod o) {
        super(m);
        this.o = o;
    }

    @Override
    String name() {
        return o.name();
    }

    @Override
    String about() {
        return o.about().isEmpty() ? Ui.tr("Dieser Mod hat keine Beschreibung.", "This mod has no description.") : o.about();
    }

    @Override
    Boolean on() {
        return ProfileMods.on(o);
    }

    @Override
    void flip() {
        ModsPage.flip(o);
    }

    @Override
    void picture(GuiGraphicsExtractor g, float cx, float cy, float a) {
        ModsPage.picture(g, o, cx, cy, 108, MenuPictures.LIST + 48, a);
    }

    @Override
    void body(GuiGraphicsExtractor g, float x, float y, float a) {
        boolean want = ProfileMods.on(o);
        String now = ProfileMods.changed(o) ? want ? Ui.tr("Startet beim nächsten Mal mit.", "Starts with the game next time.") : Ui.tr("Läuft noch, ab dem nächsten Start ist er aus.", "Still running, off from the next start.")
            : o.running() ? Ui.tr("Läuft gerade. Der Schalter gilt ab dem nächsten Start.", "Running right now. The switch works from the next start.")
            : want ? Ui.tr("An, aber nicht geladen.", "On, but not loaded.") : Ui.tr("Gerade aus. Der Schalter gilt ab dem nächsten Start.", "Off right now. The switch works from the next start.");
        String by = o.version() + (o.by().isEmpty() ? "" : (o.version().isEmpty() ? "" : ", ") + Ui.tr("von ", "by ") + o.by());
        y = note(g, x, y, by.isEmpty() ? Ui.tr("Zustand", "State") : by, now, a);
        List<ProfileMods.Mod> users = ProfileMods.users(o);
        if (!users.isEmpty()) y = note(g, x, y, Ui.tr("Wird gebraucht von", "Needed by"), String.join(", ", users.stream().map(ProfileMods.Mod::name).toList()), a);
        if (o.running() && ProfileMods.settingsKnown()) button(g, x, y, IN, Ui.tr("Einstellungen dieses Mods", "This mod's settings"), a, () -> {
            Screen s = ProfileMods.settings(o, m);
            if (s != null) Minecraft.getInstance().gui.setScreen(s);
            else ObiShop.say(Ui.tr(o.name() + " hat keine eigenen Einstellungen", o.name() + " has no settings of its own"));
        });
        else if (o.running()) note(g, x, y, Ui.tr("Einstellungen dieses Mods", "This mod's settings"), Ui.tr("Dafür brauchst du den Mod „Mod Menu“.", "You need the mod “Mod Menu” for this."), a);
    }
}
