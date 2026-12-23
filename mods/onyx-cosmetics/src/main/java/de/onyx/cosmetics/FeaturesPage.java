package de.onyx.cosmetics;

import java.util.ArrayList;
import java.util.List;

/** Every OBI feature as a tile: the switch turns it on and off, the tile opens its settings. */
final class FeaturesPage extends CardPage {
    private static String group = "all";

    FeaturesPage(ObiMenu m) {
        super(m);
    }

    @Override
    String title() {
        return Ui.tr("Funktionen", "Features");
    }

    @Override
    List<Tab> tabs() {
        List<Tab> out = new ArrayList<>();
        String[][] all = {{"all", Ui.tr("Alle", "All")}, {"new", Ui.tr("Neu", "New")}, {"look", Ui.tr("Optik", "Looks")}, {"player", Ui.tr("Spieler", "Player")}, {"fx", Ui.tr("Effekte", "Effects")}, {"hud", "HUD"}};
        for (String[] t : all) if (Features.ALL.stream().anyMatch(f -> Features.in(f, t[0]))) out.add(new Tab(t[0], t[1])); // no empty filters
        return out;
    }

    @Override
    String tab() {
        return group;
    }

    @Override
    void tab(String id) {
        group = id;
    }

    @Override
    List<Card> cards() {
        List<Card> out = new ArrayList<>();
        for (Features.Feature f : Features.ALL) {
            if (!Features.in(f, group)) continue;
            boolean ready = Features.setUp(f.id());
            out.add(new Card(f.id(), f.name(), (g, cx, cy, zoom, over, i, a) -> MenuPictures.feature(g, f.id(), cx, cy, 1f, zoom, over, a), () -> Features.isOn(f.id()),
                () -> m.settings(SettingsPanel.of(m, f)), ready ? () -> m.flip(f.id()) : null, !ready));
        }
        return out;
    }
}
