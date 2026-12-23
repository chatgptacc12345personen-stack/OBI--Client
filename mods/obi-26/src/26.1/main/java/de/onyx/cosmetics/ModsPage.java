package de.onyx.cosmetics;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The mods of your profile; a switch works from the next start, the tile opens what is known about the mod. */
final class ModsPage extends CardPage {
    private static String tab = "all";
    private boolean read;

    ModsPage(ObiMenu m) {
        super(m);
    }

    @Override
    String title() {
        return "Mods";
    }

    @Override
    String sub() {
        int n = ProfileMods.changes();
        return n > 0 ? Ui.tr(n + " geändert, gilt ab dem nächsten Start", n + " changed, applies from the next start") : Ui.tr("Änderungen gelten ab dem nächsten Start", "Changes apply from the next start");
    }

    @Override
    int columns() {
        return 2;
    }

    @Override
    float cardH() {
        return 130;
    }

    @Override
    List<Tab> tabs() {
        List<ProfileMods.Mod> all = ProfileMods.list();
        int on = 0;
        for (ProfileMods.Mod o : all) if (ProfileMods.on(o)) on++;
        List<Tab> out = new ArrayList<>();
        out.add(new Tab("all", Ui.tr("Alle ", "All ") + all.size()));
        if (on > 0 || tab.equals("on")) out.add(new Tab("on", Ui.tr("An ", "On ") + on));
        if (on < all.size() || tab.equals("off")) out.add(new Tab("off", Ui.tr("Aus ", "Off ") + (all.size() - on)));
        int n = ProfileMods.changes();
        if (n > 0 || tab.equals("changed")) out.add(new Tab("changed", Ui.tr("Geändert ", "Changed ") + n));
        return out;
    }

    @Override
    String tab() {
        return tab;
    }

    @Override
    void tab(String id) {
        tab = id;
    }

    @Override
    String none() {
        return !ProfileMods.ready() ? Ui.tr("Deine Mods werden gelesen", "Reading your mods")
            : tab.equals("all") ? Ui.tr("In diesem Profil sind keine Mods. Im Launcher findest du sie unter Mods.", "This profile has no mods. Find them in the launcher under Mods.") : Ui.tr("Hier ist gerade nichts", "Nothing here right now");
    }

    @Override
    void open() {
        read = ProfileMods.ready();
        super.open();
    }

    static void flip(ProfileMods.Mod o) {
        ObiShop.say(ProfileMods.set(o, !ProfileMods.on(o)));
    }

    @Override
    List<Card> cards() {
        List<Card> out = new ArrayList<>();
        for (ProfileMods.Mod o : ProfileMods.list()) {
            if (tab.equals("on") && !ProfileMods.on(o) || tab.equals("off") && ProfileMods.on(o) || tab.equals("changed") && !ProfileMods.changed(o)) continue;
            out.add(new Card("mod" + o.file(), o.name(), (g, cx, cy, zoom, over, i, a) -> picture(g, o, cx, cy, 72 * zoom, MenuPictures.LIST + i % 48, a), () -> ProfileMods.on(o),
                () -> m.settings(new ModSettings(m, o)), () -> flip(o), false, () -> state(o)));
        }
        return out;
    }

    private static String state(ProfileMods.Mod o) {
        boolean want = ProfileMods.on(o);
        return ProfileMods.changed(o) ? want ? Ui.tr("Ab nächstem Start an", "On from next start") : Ui.tr("Läuft noch, ab nächstem Start aus", "Still running, off next start")
            : o.running() ? Ui.tr("Läuft", "Running") : want ? Ui.tr("An, aber nicht geladen", "On, but not loaded") : Ui.tr("Aus", "Off");
    }

    /** The middle of the switch on a tile at x, y, w wide. */
    static float[] flipAt(float x, float y, float w) {
        return new float[]{x + w - 28 - GlassUi.TOGGLE_W / 2f, y + 65};
    }

    @Override
    void tile(GuiGraphicsExtractor g, Card c, int i, float x, float y, float w, float a, float top, float bottom) {
        float h = cardH(), zy = Math.max(y, top), zb = Math.min(y + h, bottom);
        boolean over = m.zone(x, zy, w, zb - zy, c.click());
        float hv = m.soft("card" + c.key(), over, 80f), on = m.soft("on" + c.key(), c.on().getAsBoolean(), 90f), room = w - 118 - GlassUi.TOGGLE_W - 52;
        GlassUi.tile(g, x, y, w, h, GlassUi.TILE_R, hv, 0f, a);
        c.pic().draw(g, x + 64, y + 65, 1f + 0.06f * hv, over, i, a * (0.45f + 0.55f * on));
        GlassUi.text(g, Kit.fit(c.name(), room, 19, true), x + 118, y + 52, 19, GlassUi.WHITE, a);
        GlassUi.text(g, Kit.fit(c.more().get(), room, 15, false), x + 118, y + 80, 15, GlassUi.WHITE, a);
        float[] f = flipAt(x, y, w);
        float fy = Math.max(f[1] - 28, top);
        m.zone(f[0] - 38, fy, 76, Math.min(f[1] + 28, bottom) - fy, c.flip());
        GlassUi.toggle(g, f[0] - GlassUi.TOGGLE_W / 2f, f[1] - GlassUi.TOGGLE_H / 2f, GlassUi.TOGGLE_W, GlassUi.TOGGLE_H, on, a);
    }

    /** Its own picture; a mod without one gets the puzzle piece. */
    static void picture(GuiGraphicsExtractor g, ProfileMods.Mod o, float cx, float cy, float s, int number, float a) {
        ObiImages.Image p = ProfileMods.picture(o);
        if (p != null) GlassUi.picture(g, p, cx - s / 2f, cy - s / 2f, s, s, s * 0.18f, a);
        else Still.draw(g, MenuPictures.MOD, cx, cy, 92, s / 84f, MenuPictures.YAW, number, null, a);
    }

    @Override
    void draw(GuiGraphicsExtractor g, float x, float y, float w, float h, float a) {
        if (read != ProfileMods.ready()) open();
        if (ProfileMods.list().isEmpty()) {
            super.draw(g, x, y, w, h, a);
            return;
        }
        super.draw(g, x, y, w, h, a);
        if (ProfileMods.changes() == 0) return;
        String s = Ui.tr("Änderungen verwerfen", "Discard changes");
        float bw = GlassUi.pillW(s), bx = x + w - bw, by = y - 16 - GlassUi.PILL_H;
        GlassUi.pill(g, bx, by, s, m.soft("discard", m.zone(bx, by, bw, GlassUi.PILL_H, () -> {
            ProfileMods.discard();
            m.fresh();
        }), 70f), 0f, a);
    }
}
