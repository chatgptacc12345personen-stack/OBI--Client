package de.onyx.cosmetics;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * The OBI menu in-game (its key, or the OBI button in the pause menu): a large pane of glass with the page, the dock with
 * the six pages under it, and for settings a narrow pane at the right, so the game stays in view. This class is the frame:
 * opening and closing, mouse and keys, what glides; the pages are MenuPage, the settings SettingsPanel.
 */
public final class ObiMenu extends Screen {

    // ------------------------------------------------------------------ the features, as the rest of OBI asks for them

    static Set<String> off() {
        return Features.off();
    }

    static void switchOff(JsonObject o, String id) {
        Features.switchOff(o, id);
    }

    static boolean setUp(String id) {
        return Features.setUp(id);
    }

    static boolean isOn(String id) {
        return Features.isOn(id);
    }

    static void set(String id, boolean on) {
        Features.set(id, on);
    }

    // ------------------------------------------------------------------ opening

    /** The key closed the menu and is still down: it has to come up before it opens the menu again. */
    private static boolean holding;

    /** Once per tick: the key opens the menu while you play, and the camera is never left behind. */
    public static void tick(Minecraft mc) {
        LiveView.tick(mc);
        boolean open = false;
        while (Keys.MENU.consumeClick()) open = true;
        if (holding && Keys.held(Keys.MENU)) return;
        holding = false;
        if (open && mc.gui.screen() == null && mc.level != null && mc.player != null) mc.gui.setScreen(new ObiMenu(null));
    }

    /** The small OBI button for the top left of the pause menu. */
    public static AbstractWidget pauseButton(Screen pause) {
        return new GlassButton(8, 8, 62, 16, Ui.tr("OBI-Menü", "OBI menu"), null, GlassButton.Kind.NORMAL, () -> new float[]{1f, 0f, 0f},
                () -> Minecraft.getInstance().gui.setScreen(new ObiMenu(pause)));
    }

    /** The menu on a certain page; closing it goes back to parent. */
    static ObiMenu page(Screen parent, int p) {
        page = p;
        return new ObiMenu(parent);
    }

    // ------------------------------------------------------------------ state

    /** The pages by the numbers lobby and pause menu use. */
    static final int FUNCTIONS = 0, SKY = 1, DESIGNS = 2, OUTFIT = 3, ITEMS = 4, MODS = 5;
    /** Sizes from the design. */
    static final float W = 1400, H = 780, PAD = 38, NARROW = 580;
    /** Where the narrow pane begins, counted from the right. */
    private static final float ASIDE = 630;
    private static final float OPEN = 320f, CLOSE = 140f, SWITCH = 280f;

    private static int page; // kept while the game runs
    private static boolean sorted;
    private final Screen parent;
    private final MenuPage[] pages = {new FeaturesPage(this), new SkyPage(this), new DesignsPage(this), new OutfitPage(this), new ItemsPage(this), new ModsPage(this)};
    private final MenuDock dock = new MenuDock(this);
    private final long opened = Kit.ms();
    private long closing = -1, pageAt = opened, panelAt = -100000, last = -1;
    /** The settings that are open; the last ones stay to be seen while they glide away. */
    private SettingsPanel panel, leaving;
    private Screen mods;
    private String query = "";
    private boolean typing, keyUp;
    /** Backspace is still down: its repeats empty the search but never close anything. */
    private boolean erasing;
    private float scroll, goal, before;
    private float mx, my, dt;

    public ObiMenu(Screen parent) {
        super(Component.literal("OBI"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        Kit.fit(width, height);
        closing = -1;
        Outfit.stopTrying();
        mods = ObiHome.modsScreen(this);
        Weapons.forget();
        ProfileMods.list();
        MenuPictures.refresh();
        keyUp = !Keys.held(Keys.MENU);
        erasing = InputConstants.isKeyDown(InputConstants.KEY_BACKSPACE);
        Kit.picking = page == DESIGNS;
        minecraft.textInputManager().startTextInput(this); // since 26.3 letters only arrive while this is on
        page().open();
        LiveView.show(panel != null ? panel.look() : page().look());
    }

    @Override
    public void removed() {
        minecraft.textInputManager().stopTextInput(this);
        letGo();
        Outfit.stopTrying();
        if (panel != null) panel.gone();
        LiveView.stop();
        SkyPictures.free();
        Kit.picking = false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** The world stays as it is behind the glass; without one the picture of the lobby. */
    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        if (minecraft.level == null || ObiStage.owning()) extractPanorama(g, delta);
    }

    @Override
    public void onClose() {
        if (closing >= 0) return;
        letGo();
        Outfit.stopTrying();
        if (panel != null) panel.gone();
        LiveView.stop();
        closing = Kit.ms();
    }

    MenuPage page() {
        return pages[page];
    }

    int number() {
        return page;
    }

    /** Settings or a page are open that show the game in their own way. */
    boolean live() {
        return closing < 0 && (panel != null ? panel.look() : page().look()) != LiveView.Look.OFF;
    }

    /** Switches a feature; without a sky to switch on you choose one first. */
    void flip(String id) {
        if (id.equals("sky") && !SkyStore.available()) show(SKY);
        else Features.set(id, !Features.isOn(id));
    }

    SettingsPanel panel() {
        return panel;
    }

    /** These settings are open, not on their way out. */
    boolean shows(SettingsPanel p) {
        return panel == p && closing < 0;
    }

    /** Opens a page; from settings the dock and the big pane come back. */
    void show(int p) {
        letGo();
        if (panel != null) shut();
        Outfit.stopTrying();
        pages[page].leave();
        if (p != page) query = "";
        typing = false;
        page = p;
        Kit.picking = p == DESIGNS; // chosen designs load when you leave the list
        fresh();
    }

    /** The page comes in anew: another filter, another order. */
    void fresh() {
        pageAt = Kit.ms();
        scroll = goal = 0;
        page().open();
        LiveView.show(page().look());
    }

    void settings(SettingsPanel s) {
        letGo();
        if (panel == null) {
            before = scroll;
            panelAt = Kit.ms();
        } else panel.gone();
        panel = leaving = s;
        typing = false;
        LiveView.show(s.look());
    }

    /** "Zurück": the page as you left it. */
    void back() {
        if (panel != null) {
            letGo();
            shut();
            scroll = goal = before;
            page().open();
            LiveView.show(page().look());
        } else if (page().inside()) {
            page().leave();
            query = "";
            fresh();
        }
    }

    private void shut() {
        panel.gone();
        panel = null;
        panelAt = Kit.ms();
        LiveView.stop();
    }

    boolean sorted() {
        return sorted;
    }

    String query() {
        return query;
    }

    // ------------------------------------------------------------------ input

    /** Something held with the mouse: a slider, a figure. */
    interface Grab {
        void move(float x, float dx, float dy);

        default void end() {}
    }

    private record Zone(float x, float y, float w, float h, Runnable act) {}

    /** What can be clicked: noted again every frame while drawing. */
    private final List<Zone> zones = new ArrayList<>();
    private final Map<String, Float> eased = new HashMap<>();
    private boolean open; // the part being drawn takes clicks
    private Grab grab;

    /** Notes a clickable spot; true while the mouse is over it. What lies on top is noted last. */
    boolean zone(float x, float y, float w, float h, Runnable act) {
        if (!open || w <= 0 || h <= 0) return false;
        zones.add(new Zone(x, y, w, h, act));
        return grab == null && GlassUi.over(mx, my, x, y, w, h);
    }

    void grab(Grab g) {
        grab = g;
        g.move(mx, 0, 0);
    }

    private void letGo() {
        if (grab == null) return;
        Grab g = grab;
        grab = null;
        g.end();
    }

    /** A value that follows on/off softly and then rests; the first time it is where it belongs ("on..." only). */
    float soft(String key, boolean on, float ms) {
        float to = on ? 1f : 0f, v = eased.getOrDefault(key, key.startsWith("on") ? to : 0f);
        v = Math.abs(to - v) < 0.004f ? to : v + (to - v) * Math.min(1f, dt / ms);
        eased.put(key, v);
        return v;
    }

    /** Scrolls softly towards the wheel, at most this far. */
    void scrollTo(float max) {
        goal = Math.max(0f, Math.min(goal, max));
        scroll = Math.min(max, scroll + (goal - scroll) * Math.min(1f, dt / 70f));
        if (Math.abs(goal - scroll) < 0.3f) scroll = goal;
    }

    float scroll() {
        return scroll;
    }

    void scrollBy(float by) {
        goal += by;
    }

    /** Lists fly by: nothing new has to be painted for them. */
    boolean flying() {
        return Math.abs(goal - scroll) > 150f;
    }

    /** Empties the search. */
    void clear() {
        query = "";
        typing = false;
    }

    float dt() {
        return dt;
    }

    void click() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
    }

    private void at(double x, double y) {
        mx = (float) x / Kit.U;
        my = (float) y / Kit.U;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent c, boolean doubled) {
        if (closing >= 0) return false;
        if (c.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            if (panel != null) panel.button(c, true);
            if (!Keys.MENU.matchesMouse(c)) return false;
            onClose();
            return true;
        }
        at(c.x(), c.y());
        typing = false;
        for (int i = zones.size() - 1; i >= 0; i--) {
            Zone z = zones.get(i);
            if (!GlassUi.over(mx, my, z.x(), z.y(), z.w(), z.h())) continue;
            z.act().run();
            if (grab == null) click();
            return true;
        }
        if (panel != null && mx >= SettingsPanel.left() - SettingsPanel.PAD) return true; // on the strip, where nothing is to press
        if (panel == null) {
            if (live() && LiveView.active() && mx < Kit.WM - ASIDE) grab((x, dx, dy) -> LiveView.drag(dx, dy));
            return true;
        }
        // beside the settings: the mouse walks around you
        if (live() && !LiveView.figure() && panel.look() != LiveView.Look.HAND) grab((x, dx, dy) -> LiveView.drag(dx, dy));
        else if (LiveView.figure() && panel.look() != LiveView.Look.OFF) grab((x, dx, dy) -> panel.turn += dx * 0.5f);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent c) {
        if (c.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            if (panel != null) panel.button(c, false);
            return super.mouseReleased(c);
        }
        letGo();
        return super.mouseReleased(c);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent c, double dx, double dy) {
        if (grab == null) return super.mouseDragged(c, dx, dy);
        at(c.x(), c.y());
        grab.move(mx, (float) dx / Kit.U, (float) dy / Kit.U);
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double h, double v) {
        if (panel == null) {
            if (!page().scrolled((float) v * 110f, (float) x / Kit.U, (float) y / Kit.U)) goal -= (float) v * 110f;
        } else panel.scrolled((float) v * 110f);
        return true;
    }

    /** Searching works from every list, just start typing. */
    private boolean searchable() {
        return closing < 0 && (panel != null ? panel.searches() : page().searches());
    }

    /** What is typed in the search that is open now. */
    private String typed() {
        return panel != null ? panel.query() : query;
    }

    private void type(String q) {
        if (panel != null) panel.query(q);
        else query = q;
    }

    /** The cursor stands in the search. */
    boolean typing() {
        return typing;
    }

    void startTyping() {
        typing = true;
    }

    @Override
    public boolean charTyped(CharacterEvent in) {
        String q = typed();
        if (!searchable() || !keyUp || !in.isAllowedChatCharacter() || q.length() >= 32 || q.isEmpty() && in.codepointAsString().isBlank()) return false;
        type(q + in.codepointAsString());
        if (panel == null) scroll = goal = 0;
        return true;
    }

    /** Does this key write something? Then it belongs to the search while you are typing there. */
    private static boolean writes(KeyEvent in) {
        int k = in.key(); // keys are counted by their place since 26.3: letters, digits, signs, keypad
        return k >= InputConstants.KEY_A && k < InputConstants.KEY_RETURN || k >= InputConstants.KEY_SPACE && k < InputConstants.KEY_CAPSLOCK
            || k > InputConstants.KEY_NUMLOCK && k <= 100 && k != InputConstants.KEY_NUMPADENTER || k == InputConstants.KEY_NUMPADEQUALS;
    }

    @Override
    public boolean keyPressed(KeyEvent in) {
        if (closing >= 0) return true;
        if (Keys.MENU.matches(in)) {
            if (!keyUp) return true; // still held from opening
            if (!(searchable() && writes(in) && (typing || !typed().isEmpty()))) {
                holding = true;
                onClose();
                return true;
            }
        }
        if (in.key() == InputConstants.KEY_BACKSPACE) {
            String q = searchable() ? typed() : "";
            if (!q.isEmpty()) type(q.substring(0, q.offsetByCodePoints(q.length(), -1)));
            else if (!erasing && (panel != null || page().inside())) back();
            erasing = true;
        } else if (in.key() == InputConstants.KEY_ESCAPE && searchable() && !typed().isEmpty()) type("");
        else if (panel == null && page().key(in.key())) return true;
        else return super.keyPressed(in);
        return true;
    }

    @Override
    public boolean keyReleased(KeyEvent in) {
        if (Keys.MENU.matches(in)) keyUp = true;
        if (in.key() == InputConstants.KEY_BACKSPACE) erasing = false;
        return super.keyReleased(in);
    }

    // ------------------------------------------------------------------ drawing

    static float left() {
        return (Kit.WM - W) / 2f;
    }

    /** The places of the design are for 1080 high; higher windows get the menu in their middle. */
    static float top() {
        return (Kit.HM - 1080f) / 2f;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        long t = Kit.ms();
        dt = last < 0 ? 0f : Math.min(50f, t - last);
        last = t;
        if (closing >= 0 && t - closing >= CLOSE) {
            minecraft.gui.setScreen(parent);
            return;
        }
        Kit.fit(width, height);
        Kit.frost = false;
        if (grab == null) at(mouseX, mouseY);
        if (minecraft.gui.overlay() != null) Still.version++; // textures are loading
        if (!keyUp && !Keys.held(Keys.MENU)) keyUp = true;
        zones.clear();
        boolean out = closing >= 0;
        float a = out ? 1f - Kit.easeOut((t - closing) / CLOSE) : Kit.easeOut((t - opened) / 200f);
        float grow = out ? 0.97f + 0.03f * a : 0.93f + 0.07f * Kit.back((t - opened) / OPEN);
        float s = (t - panelAt) / SWITCH, side = panel != null ? Kit.easeOut(s) : 1f - Kit.easeOut(s * 1.4f);
        if (side < 1f) {
            open = !out && panel == null;
            about(g, width / 2f, height / 2f, grow * (1f - 0.04f * side), 0, 0);
            main(g, a * (1f - side), t);
            g.pose().popMatrix();
        }
        if (side > 0f && leaving != null) {
            open = !out && panel != null;
            float x = Kit.WM - SettingsPanel.RIGHT + SettingsPanel.W / 2f;
            about(g, x * Kit.U, height / 2f, grow, (1f - (panel != null ? Kit.back(s) : side)) * 90f * Kit.U, 0);
            leaving.draw(g, a * side);
            g.pose().popMatrix();
        }
        toast(g, a, panel == null);
    }

    /** Grows around this point and moves a little; ends with popMatrix. */
    private static void about(GuiGraphicsExtractor g, float cx, float cy, float k, float dx, float dy) {
        var m = g.pose();
        m.pushMatrix();
        m.translate(cx + dx, cy + dy);
        m.scale(k, k);
        m.translate(-cx, -cy);
    }

    private void main(GuiGraphicsExtractor g, float a, long t) {
        boolean slim = page().narrow();
        float x = slim ? Kit.WM - ASIDE : left(), y = top() + 70, w = slim ? NARROW : W;
        LiquidGlass.pane(g, x, y, w, H, 56, a);
        if (slim) {
            GlassUi.text(g, Ui.d(page().title()), x + 28, y + 46, 28, GlassUi.WHITE, a);
            GlassUi.close(g, x + 500, y + 20, soft("close", zone(x + 500, y + 20, GlassUi.CLOSE, GlassUi.CLOSE, this::onClose), 70f), a);
            links(g, x + 494, y + 20, a);
        }
        float from = slim ? y : head(g, x, y, a), in = (t - pageAt) / SWITCH;
        var m = g.pose();
        m.pushMatrix();
        m.translate(0, (1f - Kit.back(in)) * 26f * Kit.U);
        float fade = a * Kit.easeOut(in * 1.4f);
        if (slim) page().draw(g, x, y, w, H, fade);
        else page().draw(g, x + PAD, from, W - 2 * PAD, y + H - 26 - from, fade);
        m.popMatrix();
        dock.draw(g, a);
        if (tip != null) {
            float tw = Kit.width(Ui.b(tip), 15) + 28, tx = Math.min(tipX - tw / 2f, x + w - (slim ? 28 : PAD) - tw);
            LiquidGlass.fill(g, tx, y + 94, tw, 34, 17, Kit.al(0xF01E1236, a));
            GlassUi.textC(g, Ui.b(tip), tx + tw / 2f, y + 111, 15, GlassUi.WHITE, a);
            tip = null;
        }
    }

    private String tip;
    private float tipX;

    private void round(GuiGraphicsExtractor g, float x, float y, String icon, String name, float a, Runnable act) {
        boolean over = zone(x, y, 50, 50, act);
        GlassUi.round(g, x, y, 50, icon, soft("r" + icon, over, 70f), a);
        if (!over) return;
        tip = name;
        tipX = x + 25;
    }

    /** The way to Minecraft's options and to the list of mods, left of this place; returns where they begin. */
    private float links(GuiGraphicsExtractor g, float right, float y, float a) {
        right -= 58;
        round(g, right, y, "gear", Ui.tr("Minecraft-Optionen", "Minecraft options"), a, () -> minecraft.gui.setScreen(new OptionsScreen(this, minecraft.options)));
        if (mods != null) {
            right -= 58;
            round(g, right, y, "news", Ui.tr("Mod-Liste", "Mod list"), a, () -> minecraft.gui.setScreen(mods));
        }
        return right;
    }

    /** Title, filters, search and buttons; returns where the page begins. */
    private float head(GuiGraphicsExtractor g, float x, float y, float a) {
        MenuPage p = page();
        float cx = x + PAD, right = x + W - PAD - GlassUi.CLOSE;
        GlassUi.close(g, right, y + 36, soft("close", zone(right, y + 36, GlassUi.CLOSE, GlassUi.CLOSE, this::onClose), 70f), a);
        if (p.searches()) {
            float w = p.slim() ? 164 : 210;
            right -= 14 + w;
            boolean over = zone(right, y + 37, w, GlassUi.BUTTON_H, () -> typing = true);
            GlassUi.search(g, right, y + 37, w, query, Ui.tr("Suchen", "Search"), typing || !query.isEmpty(), soft("search", over, 70f), a);
        }
        right = links(g, right - 6, y + 37, a);
        if (p.sorts()) {
            right -= 58;
            round(g, right, y + 37, "az", sorted ? Ui.tr("Sortiert von A bis Z", "Sorted from A to Z") : Ui.tr("Von A bis Z sortieren", "Sort from A to Z"), a, () -> {
                sorted = !sorted;
                fresh();
            });
        }
        if (p.inside()) {
            String s = Ui.tr("Zurück", "Back");
            float w = GlassUi.buttonW(s);
            GlassUi.button(g, cx, y + 37, w, GlassUi.BUTTON_H, s, soft("back", zone(cx, y + 37, w, GlassUi.BUTTON_H, this::back), 70f), a);
            cx += w + 24;
        } else if (!p.slim()) {
            ObiImages.Image logo = ObiImages.logo();
            if (logo != null) {
                GlassUi.picture(g, logo, cx, y + 39, 46, 46, 0, a);
                cx += 62;
            }
        }
        Component title = Ui.d(p.title());
        GlassUi.text(g, title, cx, y + 62, 28, GlassUi.WHITE, a);
        cx += Kit.width(title, 28) + 26;
        String sub = p.sub();
        if (sub != null) GlassUi.text(g, Kit.fit(sub, right - 16 - cx, 17, false), cx, y + 62, 17, GlassUi.WHITE, a);
        // the filters: beside the title if they fit, else in rows of their own
        List<MenuPage.Tab> tabs = p.inside() ? List.of() : p.tabs();
        if (tabs.size() < 2) return y + 114;
        float sum = -8;
        for (MenuPage.Tab b : tabs) sum += GlassUi.pillW(b.name()) + 8;
        boolean row = sub == null && cx + sum <= right - (p.slim() ? 4 : 16), under = sub != null && sum <= W - 2 * PAD;
        float h = row || under ? GlassUi.PILL_H : 40, px = row ? cx : x + PAD, py = row ? y + 38 : sub != null ? y + 114 : y + 108;
        for (MenuPage.Tab b : tabs) {
            float w = GlassUi.pillW(b.name(), h);
            if (!row && px + w > x + W - PAD) {
                px = x + PAD;
                py += h + 8;
            }
            boolean sel = b.id().equals(p.tab());
            float hv = soft("tab" + page + b.id(), zone(px, py, w, h, () -> {
                p.tab(b.id());
                fresh();
            }), 70f);
            GlassUi.pill(g, px, py, h, b.name(), hv, soft("on" + page + "tab" + b.id(), sel, 80f), a);
            px += w + 8;
        }
        return row ? y + 114 : py + h + 16;
    }

    /** What just happened, as a small line at the bottom. */
    private void toast(GuiGraphicsExtractor g, float a, boolean big) {
        String s = ObiShop.saying();
        float at = big ? page().toast() : 0f;
        if (s.isEmpty() || Float.isNaN(at)) return;
        Component t = Kit.fit(s, 1000, 17, true);
        float w = Kit.width(t, 17) + 52, cx = !big ? (Kit.WM - SettingsPanel.RIGHT) / 2f : page().narrow() ? (Kit.WM - ASIDE) / 2f : Kit.WM / 2f, y = top() + (big ? at - 23 : 960);
        LiquidGlass.glow(g, cx - w / 2f, y + 6, w, 40, 22, 20, Kit.al(0xA0080414, a));
        LiquidGlass.fill(g, cx - w / 2f, y, w, 46, 23, Kit.al(0xFF2E1A55, a));
        LiquidGlass.ring(g, cx - w / 2f, y, w, 46, 23, 1.5f, Kit.al(0xC0F0E8FF, a), Kit.al(0x70E2D2FF, a));
        GlassUi.textC(g, t, cx, y + 23, 17, GlassUi.WHITE, a);
    }

    // ------------------------------------------------------------------ game tests

    /** Shows this page in a freshly opened menu. */
    static void testPage(int p) {
        page = p;
        Minecraft.getInstance().gui.setScreen(new ObiMenu(null));
    }

    private static ObiMenu test(int p) {
        testPage(p);
        return (ObiMenu) Minecraft.getInstance().gui.screen();
    }

    /** The settings of a feature. */
    static void testDetail(String id) {
        ObiMenu m = test(FUNCTIONS);
        m.settings(SettingsPanel.of(m, Features.of(id)));
    }

    /** The designs of one tool. */
    static void testSlot(String s) {
        DesignsPage.slot = s;
        testPage(DESIGNS);
    }

    /** One item. */
    static void testItem(String id) {
        ObiItems.open = ItemDesigns.slot(id);
        testPage(ITEMS);
    }

    /** The first mod. */
    static void testMod() {
        ObiMenu m = test(MODS);
        m.settings(new ModSettings(m, ProfileMods.list().get(0)));
    }

    /** Can something be clicked at this place? */
    boolean testZone(float x, float y) {
        for (Zone z : zones) if (GlassUi.over(x, y, z.x(), z.y(), z.w(), z.h())) return true;
        return false;
    }
}
