package de.onyx.cosmetics;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The weapon and tool designs you made in the launcher, by tool: large tiles with the real item. */
final class DesignsPage extends CardPage {
    private static final ItemStack SPEAR = ObiItems.stack(Items.DIAMOND_SPEAR);
    static String slot = "blade";
    private final GlassUi.Names names = new GlassUi.Names(283, 17);
    private final List<String> slots = ObiHome.slots();

    DesignsPage(ObiMenu m) {
        super(m);
    }

    @Override
    String title() {
        return "Designs";
    }

    @Override
    String sub() {
        return Weapons.pending() ? Ui.tr("Wird geladen, sobald du die Seite verlässt", "Loads when you leave this page") : Ui.tr("Dein Look für Werkzeuge und Waffen", "Your look for tools and weapons");
    }

    @Override
    List<Tab> tabs() {
        List<Tab> out = new ArrayList<>();
        for (String s : slots) out.add(new Tab(s, Weapons.slotName(s) + (Weapons.count(s) > 0 ? " " + Weapons.count(s) : "")));
        return out;
    }

    @Override
    String tab() {
        return slot;
    }

    @Override
    void tab(String id) {
        slot = id;
    }

    @Override
    int columns() {
        return 4;
    }

    @Override
    float cardH() {
        return 276;
    }

    @Override
    String hint() {
        return count() == 1 ? Ui.tr("Eigene Designs machst du im Launcher unter AI Studio.", "Make your own designs in the launcher under AI Studio.") : null;
    }

    @Override
    void open() {
        if (!slots.contains(slot)) slot = "blade";
        super.open();
    }

    @Override
    List<Card> cards() {
        String at = slot;
        List<Weapons.W> all = new ArrayList<>();
        all.add(null);
        all.addAll(Weapons.list(at));
        List<Card> out = new ArrayList<>();
        for (Weapons.W w : all) {
            ItemStack st = w == null && at.equals("spear") ? SPEAR : Weapons.preview(at, w);
            String id = w == null ? null : w.id();
            out.add(new Card(at + (id == null ? "" : id), w == null ? Ui.tr("Minecraft-Look", "Minecraft look") : w.name(),
                (g, cx, cy, zoom, over, i, a) -> Still.draw(g, st, cx, cy, 130, zoom, MenuPictures.yaw(over), MenuPictures.LIST + i % 48, null, a), () -> Objects.equals(Weapons.currentCached(at), id), () -> {
                    if (Objects.equals(Weapons.currentCached(at), id)) return;
                    Weapons.choose(at, w);
                    Kit.refresh(); // the lobby asks again as well
                    MenuPictures.refresh();
                }, null, false));
        }
        return out;
    }

    @Override
    void tile(GuiGraphicsExtractor g, Card c, int i, float x, float y, float w, float a, float top, float bottom) {
        float h = cardH(), zy = Math.max(y, top), cx = x + w / 2f;
        boolean over = m.zone(x, zy, w, Math.min(y + h, bottom) - zy, c.click()), is = c.on().getAsBoolean();
        float hv = m.soft("card" + c.key(), over, 80f), on = m.soft("on" + c.key(), is, 90f);
        GlassUi.tile(g, x, y, w, h, GlassUi.TILE_R, hv, on, a);
        c.pic().draw(g, cx, y + 124, 1f + 0.08f * hv, over, i, a);
        if (is) GlassUi.textR(g, Ui.b(Ui.tr("Aktiv", "Active")), x + w - 24, y + 28, 15, GlassUi.WHITE, a);
        GlassUi.Lines l = names.of(c.name());
        if (l.px() >= 13f) GlassUi.lines(g, l, cx, y + 240, a);
        else GlassUi.textC(g, Kit.fit(c.name(), w - 36, 15, true), cx, y + 240, 15, GlassUi.WHITE, a);
    }
}
