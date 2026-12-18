package de.onyx.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import de.onyx.cosmetics.wear.Wardrobe;
import de.onyx.cosmetics.wear.Wear;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * The OBI menu in-game (right shift, or the OBI button in the pause menu): one glass window with a side
 * bar (OBI pages, Minecraft shortcuts, who you are) and the page on the right. "Mods" shows every OBI
 * feature as a card you switch on and off; "Himmel" and "Designs" pick from what you made in the launcher.
 * Switches only turn off what the launcher set up (config/obi-cosmetics/ingame.json), so nothing is
 * invented in-game and switching back on brings your exact look back.
 */
public final class ObiMenu extends Screen {

    // ------------------------------------------------------------------ switches

    /** One OBI feature as a card: where it lives in visuals.json and what "off" means there. */
    record Feature(String id, String de, String en, String group, String icon) {}

    static final List<Feature> FEATURES = List.of(
            new Feature("sky", "Himmel", "Sky", "look", "moon"),
            new Feature("crosshair", "Fadenkreuz", "Crosshair", "hud", "crosshair"),
            new Feature("outline", "Blockumrandung", "Block outline", "look", "cube"),
            new Feature("swing", "Schlag-Animation", "Swing animation", "look", "blade"),
            new Feature("inspect", "Inspizieren", "Inspect", "look", "eye"),
            new Feature(SelfView.ID, "Rüstung & Hand", "Armour & hand", "player", "pauldron"),
            new Feature("back", "Waffe am Rücken", "Weapon on back", "player", "backpack"),
            new Feature("cape", "Umhang", "Cape", "player", "cape"),
            new Feature("wings", "Flügel", "Wings", "player", "wings"),
            new Feature("crown", "Krone", "Crown", "player", "crown"),
            new Feature("skin", "3D-Skin", "3D skin", "player", "user"),
            new Feature("peers", "OBI-Spieler", "OBI players", "player", "user"),
            new Feature("jump", "Sprungkreise", "Jump circles", "fx", "ripple"),
            new Feature("steps", "Schrittspuren", "Step trail", "fx", "steps"),
            new Feature("menu", "OBI-Hauptmenü", "OBI main menu", "hud", "layout"));

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics").resolve("ingame.json");
    }

    private static Set<String> off;

    /** Which launcher file the switches were made for: a new design from the launcher starts fresh. */
    private static String base() {
        return Visuals.raw == null ? "" : Integer.toHexString(Visuals.raw.toString().hashCode());
    }

    /** Ids switched off in-game (forgotten as soon as the launcher hands over different visuals). */
    static Set<String> off() {
        if (off == null) {
            off = new LinkedHashSet<>();
            try {
                JsonObject o = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
                boolean same = o.has("base") && o.get("base").getAsString().equals(base());
                for (JsonElement e : o.getAsJsonArray("off")) {
                    String id = e.getAsString();
                    if (same || id.equals("sky") || id.equals(ObiPeers.ID) || id.equals(SelfView.ID)) off.add(id);
                }
            } catch (Exception ignored) {
            }
        }
        return off;
    }

    private static JsonObject obj(JsonObject o, String k) {
        if (!o.has(k) || !o.get(k).isJsonObject()) o.add(k, new JsonObject());
        return o.getAsJsonObject(k);
    }

    /** Lays the "off" of this feature over a copy of the launcher file. */
    static void switchOff(JsonObject o, String id) {
        switch (id) {
            case "crosshair" -> obj(o, "crosshair").addProperty("style", "vanilla");
            case "swing" -> obj(o, "swing").addProperty("style", "vanilla");
            case "outline", "cape", "skin", "jump", "steps", "inspect", "wings", "crown", "back", "menu" -> obj(o, id).addProperty("on", false);
            default -> { }
        }
    }

    /** True if the launcher set this feature up (otherwise the card says where to make it). */
    static boolean setUp(String id) {
        if (id.equals("sky")) return Files.isRegularFile(OnyxCosmetics.skyFile());
        if (id.equals(ObiPeers.ID) || id.equals(SelfView.ID)) return true;
        JsonObject r = Visuals.raw;
        if (r == null) return false;
        try {
            return switch (id) {
                case "crosshair", "swing" -> r.has(id) && !r.getAsJsonObject(id).get("style").getAsString().equals("vanilla");
                case "menu" -> !r.has("menu") || !r.getAsJsonObject("menu").has("on") || r.getAsJsonObject("menu").get("on").getAsBoolean();
                default -> r.has(id) && r.getAsJsonObject(id).get("on").getAsBoolean();
            };
        } catch (RuntimeException e) {
            return false;
        }
    }

    static boolean isOn(String id) {
        return setUp(id) && !off().contains(id);
    }

    /** Switches a feature in-game and applies it at once; remembered for the next start. */
    static void set(String id, boolean on) {
        if (on) off().remove(id);
        else off().add(id);
        try {
            JsonObject o = new JsonObject();
            JsonArray a = new JsonArray();
            for (String s : off()) a.add(s);
            o.add("off", a);
            o.addProperty("base", base());
            Files.createDirectories(file().getParent());
            Files.writeString(file(), o.toString());
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI: could not save in-game switch: {}", e.toString());
        }
        if (id.equals("sky")) SkyConfig.current = on ? SkyConfig.load(OnyxCosmetics.skyFile()) : null;
        else if (Visuals.raw != null) Visuals.current = Visuals.withSwitches();
    }

    // ------------------------------------------------------------------ opening

    private static boolean keyWasDown;

    /** Right shift opens the menu while you play (no other screen open). */
    public static void tick(Minecraft mc) {
        boolean down = mc.level != null && InputConstants.isKeyDown(mc.getWindow(), GLFW.GLFW_KEY_RIGHT_SHIFT);
        if (down && !keyWasDown && mc.gui.screen() == null && mc.player != null) mc.gui.setScreen(new ObiMenu(null));
        keyWasDown = down;
    }

    /** The small OBI button for the top left of the pause menu. */
    public static AbstractWidget pauseButton(Screen pause) {
        return new GlassButton(8, 8, 62, 16, Ui.tr("OBI-Menü", "OBI menu"), null, GlassButton.Kind.NORMAL, () -> new float[]{1f, 0f, 0f},
                () -> Minecraft.getInstance().gui.setScreen(new ObiMenu(pause)));
    }

    // ------------------------------------------------------------------ screen

    /** What each card does and where you shape it in the launcher (shown on its page). */
    private static String[] about(String id) {
        return switch (id) {
            case "sky" -> new String[]{"Dein eigener Himmel mit Farben, Sternen, Nordlichtern und Planeten.", "Your own sky with colours, stars, northern lights and planets.", "AI Studio, Himmel", "AI Studio, Sky"};
            case "crosshair" -> new String[]{"Dein Fadenkreuz: Form, Farbe, Größe, glatt oder in Pixeln.", "Your crosshair: shape, colour, size, smooth or pixel.", "AI Studio, Fadenkreuz", "AI Studio, Crosshair"};
            case "outline" -> new String[]{"Die Umrandung des Blocks, auf den du schaust, in deiner Farbe und Dicke.", "The outline of the block you look at, in your colour and width.", "AI Studio, Blockumrandung", "AI Studio, Block outline"};
            case "swing" -> new String[]{"Wie deine Hand und dein Item beim Schlagen schwingen.", "How your hand and item swing when you hit.", "AI Studio, Animationen", "AI Studio, Animations"};
            case "inspect" -> new String[]{"Taste drücken und dein Item in der Hand ansehen, wie in Shootern.", "Press a key to look at the item in your hand, like in shooters.", "AI Studio, Animationen", "AI Studio, Animations"};
            case "back" -> new String[]{"Deine Waffe hängt auf dem Rücken, wenn du sie nicht hältst. Nur du siehst sie.", "Your weapon hangs on your back while you don't hold it. Only you see it.", "AI Studio, Waffen", "AI Studio, Weapons"};
            case "cape" -> new String[]{"Dein OBI-Umhang aus weichem Stoff: Er schwingt beim Laufen, Springen und Drehen mit. Nur du siehst ihn.", "Your OBI cape as soft cloth: it sways when you run, jump and turn. Only you see it.", "AI Studio, Umhang", "AI Studio, Cape"};
            case "wings" -> new String[]{"Flügel auf deinem Rücken, in deinen Farben. Nur du siehst sie.", "Wings on your back in your colours. Only you see them.", "AI Studio, Effekte", "AI Studio, Effects"};
            case "crown" -> new String[]{"Eine Krone über deinem Kopf. Nur du siehst sie.", "A crown above your head. Only you see it.", "AI Studio, Effekte", "AI Studio, Effects"};
            case "skin" -> new String[]{"Dein Skin aus dem OBI Studio, mit abstehender zweiter Schicht.", "Your skin from OBI Studio, with the outer layer standing out.", "AI Studio, Skin", "AI Studio, Skin"};
            case "peers" -> new String[]{"Spieler mit OBI sehen gegenseitig, was sie aus der Garderobe tragen, und OBI steht in der Tab-Liste vor ihrem Namen. Dafür erfährt der OBI-Server, was du trägst und wer um dich herum spielt. Auf welchem Server, erfährt er nicht.", "Players with OBI see what each other wears from the wardrobe, and OBI stands before their name in the player list. For that the OBI server learns what you wear and who plays around you, not on which server.", "Garderobe", "Wardrobe"};
            case "jump" -> new String[]{"Ein leuchtender Kreis am Boden, wenn du springst und landest.", "A glowing circle on the ground when you jump and land.", "AI Studio, Effekte", "AI Studio, Effects"};
            case "steps" -> new String[]{"Leuchtende Spuren hinter dir, die langsam verblassen.", "Glowing tracks behind you that slowly fade.", "AI Studio, Effekte", "AI Studio, Effects"};
            default -> new String[]{"Das OBI-Hauptmenü mit deinem Charakter, Designs, Chat und Himmel statt des Minecraft-Titelbildschirms.", "The OBI main menu with your character, designs, chat and sky instead of the Minecraft title screen.", "Einstellungen, Oberfläche", "Settings, Interface"};
        };
    }

    private static int page; // 0 mods, 1 sky, 2 designs, 3 wardrobe, 4 items, 5 your profile's mods (kept while the game runs)
    /** The pages in the order of the side bar. */
    private static final int[] ORDER = {0, 5, 4, 1, 2, 3};
    private static String group = "all", slot = "blade", items = "all", modTab = "all";
    private ProfileMods.Mod mod; // the mod page that is open, or null
    private boolean modsRead;
    private static boolean sorted;
    private final Screen parent;
    private final long opened = now();
    private long closing = -1, pageAt = now(), last = -1;
    private String query = "";
    private Feature detail; // the card page that is open, or null
    private List<Card> cards = List.of();
    // what glides: the side bar pill, the line under the tabs, the list
    private float navY = -1, tabX = -1, tabW, scroll, goal, total;
    private float mx, my, dt;

    /** One card of the grid. */
    private record Card(String key, String name, String icon, SkyConfig sky, boolean skyCard, Weapons.W design, String tool, boolean ready, BooleanSupplier on, Runnable click, Runnable more, Wear wear, Supplier<ObiImages.Image> pic, boolean locked) {
        Card(String key, String name, String icon, SkyConfig sky, boolean skyCard, Weapons.W design, String tool, boolean ready, BooleanSupplier on, Runnable click, Runnable more) {
            this(key, name, icon, sky, skyCard, design, tool, ready, on, click, more, null, null, false);
        }

        Card(String key, String name, String icon, Supplier<ObiImages.Image> pic, boolean locked, BooleanSupplier on, Runnable click, Runnable more) {
            this(key, name, icon, null, false, null, null, true, on, click, more, null, pic, locked);
        }
    }

    public ObiMenu(Screen parent) {
        super(Component.literal("OBI"));
        ObiItems.open(null);
        this.parent = parent;
    }

    private static long now() {
        return net.minecraft.util.Util.getMillis();
    }

    /** 0..1: the window coming in (about a fifth of a second) and going out again; nothing keeps moving. */
    private float fade() {
        if (closing >= 0) return 1f - Kit.easeOut((now() - closing) / 140f);
        return Kit.easeOut((now() - opened) / 240f);
    }

    // everything in Kit pixels (1920 x 1080)
    private static final float W = 1560, H = 904, SIDE = 316, NAV = 56, CARD = 178, STRIP = 50, GAP = 22;
    private static final int COLS = 4, INK = 0xFF1A0F2E, BONE = 0xFFECE8F5, ASH = 0xFFB4AEC6, DIM = 0xFF857F99;

    private float left() {
        return (Kit.WM - W) / 2f;
    }

    private float top() {
        return (Kit.HM - H) / 2f;
    }

    private Screen mods;

    @Override
    protected void init() {
        Kit.fit(width, height);
        Outfit.stopTrying();
        mods = ObiHome.modsScreen(this);
        Weapons.forget();
        ProfileMods.list();
        if (page == 2) Kit.picking = true;
        rebuild();
    }

    private void show(int p, Feature d) {
        Outfit.stopTrying();
        if (p != page || d != detail || mod != null || ObiItems.open != null) {
            pageAt = now();
            scroll = goal = 0;
            tabX = -1;
        }
        if (p != page) query = "";
        page = p;
        detail = d;
        mod = null;
        ObiItems.open(null);
        Kit.picking = p == 2; // chosen designs load when you leave the list
        rebuild();
    }

    private void rebuild() {
        List<Card> out = new ArrayList<>();
        if (page == 0) {
            for (Feature f : FEATURES) {
                if (!group.equals("all") && !group.equals(f.group())) continue;
                boolean ready = setUp(f.id());
                out.add(new Card(f.id(), Ui.tr(f.de(), f.en()), f.icon(), null, false, null, null, ready, () -> isOn(f.id()),
                    ready && !f.id().equals(SelfView.ID) ? () -> set(f.id(), off().contains(f.id())) : () -> show(0, f), () -> show(0, f)));
            }
        } else if (page == 1) {
            JsonElement cur = ObiHome.currentSky();
            boolean sky = SkyConfig.current != null;
            out.add(new Card("none", Ui.tr("Minecraft-Himmel", "Minecraft sky"), null, null, true, null, null, true, () -> !sky, () -> {
                ObiHome.pickSky(null);
                rebuild();
            }, null));
            for (ObiHome.Sky s : ObiHome.skies()) {
                SkyConfig c = null;
                try {
                    c = SkyConfig.parse(s.sky().toString());
                } catch (RuntimeException ignored) {
                }
                boolean on = sky && s.sky().equals(cur);
                out.add(new Card(s.id(), s.name(), null, c, true, null, null, true, () -> on, () -> {
                    ObiHome.pickSky(s);
                    rebuild();
                }, null));
            }
        } else if (page == 4) {
            for (ItemDesigns.Slot s : ItemDesigns.SLOTS) {
                if (!items.equals("all") && !items.equals(s.group())) continue;
                out.add(new Card("item" + s.id(), s.name(), null, () -> ItemDesigns.picture(s, ItemDesigns.of(s.id())), !ItemDesigns.allowed(), () -> ItemDesigns.of(s.id()) != null && ItemDesigns.allowed(), () -> openItem(s), null));
            }
        } else if (page == 5) {
            modsRead = ProfileMods.ready();
            for (ProfileMods.Mod o : ProfileMods.list()) {
                if (modTab.equals("on") && !ProfileMods.on(o) || modTab.equals("off") && ProfileMods.on(o)) continue;
                out.add(new Card("mod" + o.file(), o.name(), "cube", () -> ProfileMods.picture(o), false, () -> ProfileMods.on(o), () -> toggle(o), () -> openMod(o)));
            }
        } else if (page == 3) {
            Wear.Slot sl = ObiWardrobe.slot;
            out.add(new Card("nowear" + sl, Ui.tr("Nichts", "Nothing"), "close", null, false, null, null, true, () -> !Outfit.has(sl), () -> Outfit.wear(sl, null), null));
            for (Wear w : Wardrobe.of(sl)) out.add(new Card(sl + w.id, Outfit.name(w), null, null, false, null, null, true, () -> Outfit.of(sl) == w || Outfit.trying == w, () -> Outfit.wear(sl, Outfit.of(sl) == w ? null : w), null, w, null, false));
        } else {
            if (!ObiHome.slots().contains(slot)) slot = "blade";
            String cur = Weapons.current(slot);
            List<Weapons.W> all = new ArrayList<>();
            all.add(null);
            all.addAll(Weapons.list(slot));
            for (Weapons.W w : all) {
                boolean on = java.util.Objects.equals(cur, w == null ? null : w.id());
                out.add(new Card(slot + (w == null ? "" : w.id()), w == null ? Ui.tr("Minecraft-Look", "Minecraft look") : w.name(), null, null, false, w, slot, true, () -> on, () -> {
                    if (on) return;
                    Weapons.choose(slot, w);
                    Weapons.forget();
                    rebuild();
                }, null));
            }
        }
        cards = out;
    }

    private void openItem(ItemDesigns.Slot s) {
        show(4, null);
        ObiItems.open(s);
        query = "";
        pageAt = now();
    }

    private void openMod(ProfileMods.Mod o) {
        show(5, null);
        mod = o;
        query = "";
        pageAt = now();
    }

    private void toggle(ProfileMods.Mod o) {
        ObiShop.say(ProfileMods.set(o, !ProfileMods.on(o)));
    }

    /** One step back from a card's page, or null on a list. */
    private Runnable up() {
        return detail != null || mod != null || ObiItems.open != null ? () -> show(page, null) : null;
    }

    private List<Card> shown() {
        String q = query.trim().toLowerCase(Locale.ROOT);
        List<Card> out = new ArrayList<>();
        for (Card c : cards) if (q.isEmpty() || c.name().toLowerCase(Locale.ROOT).contains(q)) out.add(c);
        if (sorted) out.sort(java.util.Comparator.comparing(c -> c.name().toLowerCase(Locale.ROOT)));
        return out;
    }

    // ------------------------------------------------------------------ input

    private record Zone(float x, float y, float w, float h, Runnable act) {}

    /** What can be clicked: noted again every frame while drawing. */
    private final List<Zone> zones = new ArrayList<>();
    private final Map<String, Float> eased = new HashMap<>();

    /** Notes a clickable spot; true while the mouse is over it. */
    boolean zone(float x, float y, float w, float h, Runnable act) {
        zones.add(new Zone(x, y, w, h, act));
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** A value that follows on/off softly. */
    /** Scrolls softly towards the wheel, at most this far. */
    void scrollTo(float max) {
        goal = Math.max(0f, Math.min(goal, max));
        scroll += (goal - scroll) * Math.min(1f, dt / 70f);
        if (Math.abs(goal - scroll) < 0.3f) scroll = goal;
    }

    float scroll() {
        return scroll;
    }

    float mouseX() {
        return mx;
    }

    float soft(String key, boolean on, float ms) {
        float v = eased.getOrDefault(key, on && key.startsWith("on") ? 1f : 0f);
        v += ((on ? 1f : 0f) - v) * Math.min(1f, dt / ms);
        eased.put(key, v);
        return v;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubled) {
        if (fade() < 0.5f || closing >= 0) return false;
        float x = (float) click.x() / Kit.U, y = (float) click.y() / Kit.U;
        for (int i = zones.size() - 1; i >= 0; i--) { // what lies on top comes first
            Zone z = zones.get(i);
            if (x < z.x() || x >= z.x() + z.w() || y < z.y() || y >= z.y() + z.h()) continue;
            minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1f));
            z.act().run();
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double h, double v) {
        goal -= (float) v * 110f;
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent in) {
        if (up() != null || !in.isAllowedChatCharacter() || query.length() >= 32) return false;
        query += in.codepointAsString();
        goal = 0;
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent in) {
        if (in.key() == GLFW.GLFW_KEY_BACKSPACE && up() != null) show(page, null);
        else if (in.key() == GLFW.GLFW_KEY_BACKSPACE && !query.isEmpty()) query = query.substring(0, query.offsetByCodePoints(query.length(), -1));
        else if (in.key() == GLFW.GLFW_KEY_ESCAPE && !query.isEmpty()) query = "";
        else return super.keyPressed(in);
        return true;
    }

    @Override
    public void onClose() {
        if (closing < 0) closing = now();
    }

    @Override
    public void removed() {
        SelfPage.release();
        Kit.picking = false;
    }

    /** No blur while you are moving your hand around. */
    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        if (!SelfPage.peeking()) super.extractBackground(g, mouseX, mouseY, delta);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** The menu on a certain page (0 mods, 1 sky, 2 designs); closing it goes back to parent. */
    static ObiMenu page(Screen parent, int p) {
        page = p;
        return new ObiMenu(parent);
    }

    /** Game tests: shows this page in a freshly opened menu. */
    static void testPage(int p) {
        page = p;
        Minecraft.getInstance().gui.setScreen(new ObiMenu(null));
    }

    /** Game tests: opens a card page. */
    static void testDetail(String id) {
        ObiMenu m = new ObiMenu(null);
        Minecraft.getInstance().gui.setScreen(m);
        for (Feature f : FEATURES) if (f.id().equals(id)) m.show(0, f);
    }

    /** Game tests: the designs of one tool. */
    static void testSlot(String s) {
        slot = s;
        testPage(2);
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        long t = now();
        dt = last < 0 ? 0f : Math.min(50f, t - last);
        last = t;
        float a = fade(), whole = a;
        if (closing >= 0 && a <= 0.01f) {
            minecraft.gui.setScreen(parent);
            return;
        }
        Kit.fit(width, height);
        Kit.frost = false;
        mx = mouseX / Kit.U;
        my = mouseY / Kit.U;
        zones.clear();
        float x = left(), y = top();
        float rest = SelfPage.aside(dt);
        a *= rest;
        Kit.fill(g, 0, 0, Kit.WM, Kit.HM, 0, Kit.al(0x66050409, a));
        // the whole window grows in from 97 % around its centre
        var m = g.pose();
        m.pushMatrix();
        float k = 0.97f + 0.03f * a;
        m.translate(width / 2f, height / 2f);
        m.scale(k, k);
        m.translate(-width / 2f, -height / 2f);
        Kit.panel(g, x, y, W, H, 36, a);
        Kit.fillV(g, x, y, W, H, 36, Kit.al(0x8C17131F, a), Kit.al(0xA80F0C16, a));
        side(g, x, y, a);
        head(g, x + SIDE + 40, y, W - SIDE - 80, a);
        if (page == 5 && modsRead != ProfileMods.ready()) rebuild();
        if (detail != null && detail.id().equals(SelfView.ID)) SelfPage.draw(this, g, x + SIDE + 40, y + 118, W - SIDE - 80, H - 118 - 30, whole * Kit.easeOut((t - pageAt) / 220f), rest);
        else if (detail != null) detail(g, x + SIDE + 40, y + 128, W - SIDE - 80, a);
        else if (mod != null) modPage(g, x + SIDE + 40, y + 128, W - SIDE - 80, a);
        else if (ObiItems.open != null) ObiItems.draw(this, g, x + SIDE + 40, y + 118, W - SIDE - 80, H - 118 - 30, a * Kit.easeOut((t - pageAt) / 220f));
        else {
            tabs(g, x + SIDE + 40, y + 112, W - SIDE - 80, a);
            grid(g, x + SIDE + 40, y + 182, W - SIDE - 80 - (page == 3 ? FIGURE : 0f), H - 182 - 14, a);
            if (page == 3 && closing < 0) figure(g, x + W - 40 - FIGURE + 30, y + 190, FIGURE - 30, H - 190 - 36, a);
        }
        say(g, x + SIDE + (W - SIDE) / 2f, y + H - 52, a);
        m.popMatrix();
    }

    /** What just happened, as a small line at the bottom. */
    private void say(GuiGraphicsExtractor g, float cx, float cy, float a) {
        String s = ObiShop.saying();
        if (s.isEmpty()) return;
        Component t = Kit.fit(s, W - SIDE - 160, 15, true);
        float w = Kit.width(t, 15) + 52;
        Kit.glow(g, cx - w / 2f, cy - 16, w, 40, 22, 20, Kit.al(0xA0000000, a));
        Kit.fill(g, cx - w / 2f, cy - 22, w, 46, 23, Kit.al(0xFF2E2841, a));
        Kit.ring(g, cx - w / 2f, cy - 22, w, 46, 23, 1.5f, Kit.al(0xFF000000 | Ui.light(Ui.accent(), 0.2f), a), Kit.al(0xFF000000 | Ui.accent(), a));
        Kit.textC(g, t, cx, cy + 1, 15, Kit.al(0xFFFFFFFF, a));
    }

    private static final float FIGURE = 400;
    private float spin, turn = Float.NaN;

    /** You, wearing it: turns to show what you are choosing, or drag him around. */
    private void figure(GuiGraphicsExtractor g, float x, float y, float w, float h, float a) {
        Kit.fillV(g, x, y, w, h, 28, Kit.al(0x14FFFFFF, a), Kit.al(0x08FFFFFF, a));
        float want = ObiWardrobe.back() ? 157f : -20f;
        if (Float.isNaN(turn)) turn = want;
        turn += (want - turn) * Math.min(1f, dt / 130f);
        float s = 178f, fx = x + w / 2f, fy = y + h * 0.5f + s;
        Kit.glow(g, fx - 70, fy - 6, 140, 14, 7, 18, Kit.al(0x90000000, a));
        if (a > 0.85f) {
            ObiActor.Pose p = new ObiActor.Pose();
            p.bodyYaw = turn + spin;
            float breath = (float) Math.sin(now() / 900.0);
            p.rightArmRoll = 0.05f + breath * 0.02f;
            p.leftArmRoll = -p.rightArmRoll;
            ObiActor.draw(g, fx * Kit.U, fy * Kit.U, s * Kit.U, p);
        }
        Wear t = Outfit.trying;
        if (t != null) {
            Kit.textC(g, Kit.fit(Outfit.name(t), w - 30, 16, true), fx, y + h - 112, 16, Kit.al(BONE, a));
            Kit.textC(g, Kit.fit(ObiShop.line(t), w - 24, 13, false), fx, y + h - 88, 13, Kit.al(ASH, a));
        } else Kit.textC(g, Ui.t(Ui.tr("Ziehen zum Drehen. Andere Spieler mit OBI sehen das auch.", "Drag to turn. Other players with OBI see this too.")), fx, y + h - 88, 13, Kit.al(DIM, a));
        String[] names = t != null ? new String[]{Ui.tr("Zurück", "Back"), ObiShop.verb(t)} : new String[]{Ui.tr("Zufall", "Surprise me"), Ui.tr("Alles ablegen", "Take all off")};
        for (int i = 0; i < 2; i++) {
            float bw = (w - 54) / 2f, bx = x + 20 + i * (bw + 14), by = y + h - 64;
            boolean rnd = i == 0;
            float hv = soft("fig" + i, zone(bx, by, bw, 44, t != null ? rnd ? Outfit::stopTrying : () -> ObiShop.press(t, () -> ObiShop.say(Ui.tr("Tokens und Premium gibt es im Markt in der Lobby", "Find tokens and Premium in the lobby's market")))
                : rnd ? Outfit::random : Outfit::clear), 70f);
            if (t != null && !rnd) {
                ObiMarket.accent(g, names[i], bx, by, bw, 44, hv, a);
                continue;
            }
            Kit.field(g, bx, by, bw, 44, 22, a, hv, 0f);
            Kit.textC(g, Ui.b(names[i]), bx + bw / 2f, by + 22, 14, Kit.al(Soft.mix(ASH, 0xFFFFFFFF, hv), a));
        }
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent click) {
        ObiItems.drag = -1;
        SelfPage.release();
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent click, double dx, double dy) {
        if (SelfPage.dragging()) {
            SelfPage.drag((float) click.x() / Kit.U);
            return true;
        }
        if (ObiItems.drag >= 0) {
            ObiItems.drag((float) click.x() / Kit.U);
            return true;
        }
        if (page == 3 && detail == null && click.x() / Kit.U > left() + W - 40 - FIGURE) {
            spin += (float) dx / Kit.U * 0.5f;
            return true;
        }
        return super.mouseDragged(click, dx, dy);
    }

    private void side(GuiGraphicsExtractor g, float x, float y, float a) {
        int acc = Ui.accent();
        Kit.fillV(g, x + 12, y + 12, SIDE - 12, H - 24, 28, Kit.al(0x12FFFFFF, a), Kit.al(0x06FFFFFF, a));
        ObiImages.Image logo = ObiImages.logo();
        if (logo != null) Kit.picture(g, logo, x + 38, y + 40, 44, 44, 0, 1f, Kit.al(0xFFFFFFFF, a));
        Component obi = Ui.d("OBI");
        Kit.text(g, obi, x + 96, y + 62, 25, Kit.al(BONE, a));
        Kit.text(g, Ui.dl("CLIENT"), x + 106 + Kit.width(obi, 25), y + 62, 25, Kit.al(0xFF000000 | Ui.light(acc, 0.35f), a));

        Kit.spaced(g, Ui.tr("ANPASSEN", "CUSTOMISE"), x + 40, y + 136, 12, 2f, Kit.al(DIM, a));
        float ny = y + 156, target = ny;
        for (int i = 0; i < ORDER.length; i++) if (ORDER[i] == page) target = ny + i * (NAV + 4);
        navY = navY < 0 ? target : navY + (target - navY) * Math.min(1f, dt / 60f);
        Kit.glow(g, x + 34, navY + 10, SIDE - 56, NAV - 14, 18, 18, Kit.al(0x50000000 | acc, a));
        Kit.fillH(g, x + 28, navY, SIDE - 44, NAV, 18, Kit.al(0xFF000000 | Ui.light(acc, 0.42f), a), Kit.al(0xFF000000 | Ui.light(acc, 0.22f), a));
        String[][] nav = {{"OBI-Mods", "mods"}, {Ui.tr("Deine Mods", "Your mods"), "cube"}, {"Items", "backpack"}, {Ui.tr("Himmel", "Sky"), "moon"}, {"Designs", "loadout"}, {Ui.tr("Garderobe", "Wardrobe"), "shirt"}};
        for (int i = 0; i < nav.length; i++) {
            int p = ORDER[i];
            // how far the pill is on this entry: the ink turns dark under it
            float on = Kit.clamp01(1f - Math.abs(navY - (ny + i * (NAV + 4))) / (NAV * 0.6f));
            nav(g, x, ny + i * (NAV + 4), nav[i][0], nav[i][1], on, a, () -> show(p, null));
        }
        float by = ny + nav.length * (NAV + 4) + 34;
        Kit.spaced(g, "MINECRAFT", x + 40, by, 12, 2f, Kit.al(DIM, a));
        nav(g, x, by + 20, Ui.tr("Optionen", "Options"), "options", 0f, a, () -> minecraft.gui.setScreen(new net.minecraft.client.gui.screens.options.OptionsScreen(this, minecraft.options, minecraft.level != null)));
        if (mods != null) nav(g, x, by + 20 + NAV + 4, Ui.tr("Mod-Liste", "Mod list"), "news", 0f, a, () -> minecraft.gui.setScreen(mods));

        Kit.fill(g, x + 36, y + H - 104, SIDE - 60, 1.5f, 0, Kit.al(0x1CFFFFFF, a));
        Kit.head(g, x + 38, y + H - 80, 46, a);
        Kit.text(g, Kit.fit(Kit.name(), SIDE - 130, 17, true), x + 98, y + H - 67, 17, Kit.al(BONE, a));
        Kit.text(g, Ui.t("Fabric · " + net.minecraft.SharedConstants.getCurrentVersion().name()), x + 98, y + H - 45, 13.5f, Kit.al(DIM, a));
    }

    private void nav(GuiGraphicsExtractor g, float x, float y, String name, String icon, float on, float a, Runnable act) {
        float h = soft("nav" + name, zone(x + 28, y, SIDE - 44, NAV, act), 70f) * (1f - on);
        if (h > 0.01f) Kit.fill(g, x + 28, y, SIDE - 44, NAV, 18, Kit.al(0x14FFFFFF, a * h));
        int c = Soft.mix(Soft.mix(ASH, 0xFFFFFFFF, h), INK, on);
        Kit.icon(g, icon, x + 58, y + NAV / 2f, 24 + 2 * h, Kit.al(c, a));
        Kit.text(g, on > 0.5f ? Ui.b(name) : Ui.t(name), x + 84 + 3 * h, y + NAV / 2f, 17, Kit.al(c, a));
    }

    private String title() {
        if (detail != null) return Ui.tr(detail.de(), detail.en());
        if (mod != null) return mod.name();
        if (ObiItems.open != null) return ObiItems.open.name();
        if (page == 4) return "Items";
        if (page == 5) return Ui.tr("Deine Mods", "Your mods");
        return page == 0 ? "OBI-Mods" : page == 1 ? Ui.tr("Himmel", "Sky") : page == 2 ? "Designs" : Ui.tr("Garderobe", "Wardrobe");
    }

    private void head(GuiGraphicsExtractor g, float x, float y, float w, float a) {
        int acc = Ui.accent();
        float cy = y + 66, in = Kit.easeOut((now() - pageAt) / 220f);
        // close
        float ch = soft("close", zone(x + w - 46, cy - 23, 46, 46, this::onClose), 70f);
        Kit.fill(g, x + w - 46, cy - 23, 46, 46, 23, Kit.al(0x18FFFFFF, a * ch));
        Kit.icon(g, "close", x + w - 23, cy, 22, Kit.al(Soft.mix(ASH, 0xFFFFFFFF, ch), a));
        float tx = x;
        if (up() != null) {
            float bh = soft("back", zone(x, cy - 23, 46, 46, () -> show(page, null)), 70f);
            Kit.fill(g, x, cy - 23, 46, 46, 23, Kit.al(Soft.mix(0x10FFFFFF, 0x24FFFFFF, bh), a));
            Kit.icon(g, "left", x + 23 - 2 * bh, cy, 24, Kit.al(BONE, a));
            tx += 64;
        }
        Kit.text(g, Ui.d(title()), tx + 10 * (1f - in), cy, 28, Kit.al(0xFFFFFFFF, a * in));
        if (up() != null) return;
        // order
        Component so = Ui.t(sorted ? Ui.tr("A bis Z", "A to Z") : "Standard");
        float sw = 62 + Kit.width(Ui.t("Standard"), 15) + 14, sx = x + w - 64 - sw;
        float sh = soft("sort", zone(sx, cy - 25, sw, 50, () -> {
            sorted = !sorted;
            pageAt = now();
        }), 70f);
        Kit.field(g, sx, cy - 25, sw, 50, 18, a, sh, 0f);
        Kit.icon(g, "sort", sx + 28, cy, 20, Kit.al(ASH, a));
        Kit.text(g, so, sx + 48, cy, 15, Kit.al(BONE, a));
        // search: just start typing
        float fw = 320, fx = sx - fw - 14;
        boolean over = mx >= fx && mx < fx + fw && my >= cy - 25 && my < cy + 25;
        float f = soft("search", !query.isEmpty(), 90f);
        Kit.fill(g, fx, cy - 25, fw, 50, 18, Kit.al(0x50000000, a));
        Kit.field(g, fx, cy - 25, fw, 50, 18, a, over ? 1f : 0f, 0f);
        if (f > 0.01f) Kit.ring(g, fx, cy - 25, fw, 50, 18, 2f, Kit.al(0xFF000000 | Ui.light(acc, 0.2f), a * f), Kit.al(0xFF000000 | Ui.light(acc, 0.2f), a * f));
        Kit.icon(g, "search", fx + 28, cy, 20, Kit.al(Soft.mix(DIM, BONE, f), a));
        if (query.isEmpty()) Kit.text(g, Ui.t(Ui.tr("Einfach tippen zum Suchen", "Just type to search")), fx + 50, cy, 15, Kit.al(DIM, a));
        else {
            Component q = Ui.t(query);
            while (Kit.width(q, 15) > fw - 100) q = Ui.t(q.getString().substring(1));
            Kit.text(g, q, fx + 50, cy, 15, Kit.al(0xFFFFFFFF, a));
            if (now() % 1000 < 550) Kit.fill(g, fx + 53 + Kit.width(q, 15), cy - 10, 2, 20, 1, Kit.al(0xFF000000 | Ui.light(acc, 0.3f), a));
            boolean co = zone(fx + fw - 42, cy - 18, 36, 36, () -> query = "");
            Kit.icon(g, "close", fx + fw - 24, cy, 15, Kit.al(co ? 0xFFFFFFFF : ASH, a));
        }
    }

    // ------------------------------------------------------------------ tabs

    private record Tab(String id, String name, int count) {}

    private List<Tab> tabs() {
        List<Tab> out = new ArrayList<>();
        if (page == 0) {
            String[][] gs = {{"all", Ui.tr("Alle", "All")}, {"look", Ui.tr("Optik", "Looks")}, {"player", Ui.tr("Spieler", "Player")}, {"fx", Ui.tr("Effekte", "Effects")}, {"hud", "HUD"}};
            for (String[] s : gs) out.add(new Tab(s[0], s[1], (int) FEATURES.stream().filter(f -> s[0].equals("all") || s[0].equals(f.group())).count()));
        } else if (page == 1) {
            out.add(new Tab("", Ui.tr("Deine Himmel", "Your skies"), cards.size() - 1));
        } else if (page == 4) {
            out.add(new Tab("all", Ui.tr("Alle", "All"), ItemDesigns.SLOTS.size()));
            ItemDesigns.GROUPS.forEach((id, n) -> out.add(new Tab(id, Ui.tr(n[0], n[1]), (int) ItemDesigns.SLOTS.stream().filter(s -> s.group().equals(id)).count())));
        } else if (page == 5) {
            List<ProfileMods.Mod> ms = ProfileMods.list();
            int on = (int) ms.stream().filter(ProfileMods::on).count();
            out.add(new Tab("all", Ui.tr("Alle", "All"), ms.size()));
            out.add(new Tab("on", Ui.tr("An", "On"), on));
            out.add(new Tab("off", Ui.tr("Aus", "Off"), ms.size() - on));
        } else if (page == 3) {
            for (Wear.Slot s : Wear.Slot.values()) out.add(new Tab(s.name(), Outfit.name(s), Wardrobe.of(s).size()));
        } else {
            for (String s : slots) out.add(new Tab(s, Weapons.slotName(s), Weapons.count(s)));
        }
        return out;
    }

    private final List<String> slots = ObiHome.slots();

    private void tabs(GuiGraphicsExtractor g, float x, float y, float w, float a) {
        int acc = Ui.accent();
        Kit.fill(g, x, y + 46, w, 1.5f, 0, Kit.al(0x1CFFFFFF, a));
        String cur = page == 0 ? group : page == 1 ? "" : page == 3 ? ObiWardrobe.slot.name() : page == 4 ? items : page == 5 ? modTab : slot;
        List<Tab> all = tabs();
        // many tools: smaller letters, so everything fits in one line
        float px = 16, sum = 0, names = 0;
        for (Tab t : all) {
            names += Kit.width(Ui.b(t.name()), px);
            sum += Kit.width(Ui.t("" + t.count()), px - 3) + 54;
        }
        // very many: without the numbers and closer together
        boolean tight = all.size() > 9;
        float pad = tight ? 12 : 18;
        if (tight) px = Math.min(px, px * (w - all.size() * 26f) / names);
        else if (sum + names > w) px *= w / (sum + names);
        float tx = x, gx = x, gw = 0;
        for (Tab t : all) {
            boolean sel = t.id().equals(cur);
            float nw = Kit.width(Ui.b(t.name()), px), tw = nw + (tight ? 24 : Kit.width(Ui.t("" + t.count()), px - 3) + 46);
            float h = soft("tab" + page + t.id(), zone(tx, y, tw, 46, () -> {
                if (page == 0) group = t.id();
                else if (page == 2) slot = t.id();
                else if (page == 4) items = t.id();
                else if (page == 5) modTab = t.id();
                else if (page == 3) ObiWardrobe.slot = Wear.Slot.valueOf(t.id());
                scroll = goal = 0;
                pageAt = now();
                rebuild();
            }), 70f);
            Kit.text(g, sel ? Ui.b(t.name()) : Ui.t(t.name()), tx + pad, y + 22, px, Kit.al(sel ? 0xFFFFFFFF : Soft.mix(0xFF9A94AD, 0xFFFFFFFF, h), a));
            if (!tight) Kit.text(g, Ui.t("" + t.count()), tx + 27 + nw, y + 22, px - 3, Kit.al(DIM, a));
            if (sel) {
                gx = tx;
                gw = tw;
            }
            tx += tw + (tight ? 2 : 8);
        }
        if (tabX < 0) {
            tabX = gx;
            tabW = gw;
        }
        // what to know about this page, at the right
        int ch = page == 5 ? ProfileMods.changes() : 0;
        String hint = page == 4 && !ItemDesigns.allowed() ? Ui.tr("Alles ansehen, benutzen mit Premium", "Look at everything, use it with Premium")
            : page == 5 ? ch > 0 ? Ui.tr(ch + " geändert, gilt ab dem nächsten Start", ch + " changed, from the next start") : Ui.tr("Gilt ab dem nächsten Start", "Works from the next start") : null;
        if (hint != null) {
            Component ht = Ui.t(hint);
            float hw = Kit.width(ht, 14.5f);
            Kit.text(g, ht, x + w - hw, y + 22, 14.5f, Kit.al(page == 4 ? 0xFFFFD27A : ch > 0 ? BONE : DIM, a));
            Kit.icon(g, page == 4 ? "crown" : "clock", x + w - hw - 20, y + 22, 18, Kit.al(page == 4 ? 0xFFFFD27A : ch > 0 ? BONE : DIM, a));
        }
        tabX += (gx - tabX) * Math.min(1f, dt / 60f);
        tabW += (gw - tabW) * Math.min(1f, dt / 60f);
        Kit.glow(g, tabX + 4, y + 45, tabW - 8, 3, 1.5f, 10, Kit.al(0x90000000 | acc, a));
        Kit.fill(g, tabX, y + 44.5f, tabW, 3, 1.5f, Kit.al(0xFF000000 | Ui.light(acc, 0.35f), a));
    }

    // ------------------------------------------------------------------ cards

    private void grid(GuiGraphicsExtractor g, float x, float y, float w, float h, float a) {
        List<Card> list = shown();
        int COLS = page == 3 ? 3 : ObiMenu.COLS;
        float cw = (w - (COLS - 1) * GAP) / COLS;
        total = ((list.size() + COLS - 1) / COLS) * (CARD + GAP) + 12;
        float max = Math.max(0f, total - h);
        goal = Math.max(0f, Math.min(goal, max));
        scroll += (goal - scroll) * Math.min(1f, dt / 70f);
        if (Math.abs(goal - scroll) < 0.3f) scroll = goal;
        g.enableScissor((int) Math.floor((x - 20) * Kit.U), (int) Math.floor((y - 8) * Kit.U), (int) Math.ceil((x + w + 20) * Kit.U), (int) Math.ceil((y + h) * Kit.U));
        for (int i = 0; i < list.size(); i++) {
            float in = Kit.easeOut((now() - pageAt - i * 24f) / 260f);
            float cy = y + 6 + (i / COLS) * (CARD + GAP) - scroll + (1f - in) * 22f;
            if (cy > y + h || cy + CARD < y - 8) continue;
            card(g, list.get(i), i, x + (i % COLS) * (cw + GAP), cy, cw, a * in, y - 8, y + h);
        }
        String none = list.isEmpty() && page == 5 && query.isEmpty() ? !ProfileMods.ready() ? Ui.tr("Deine Mods werden gelesen", "Reading your mods") : modTab.equals("all") ? Ui.tr("In diesem Profil sind keine Mods. Im Launcher findest du sie unter Mods.", "This profile has no mods. Find them in the launcher under Mods.") : Ui.tr("Hier ist gerade nichts", "Nothing here right now")
            : list.isEmpty() ? Ui.tr("Nichts gefunden", "Nothing found")
            : page == 1 && cards.size() == 1 ? Ui.tr("Eigene Himmel machst du im Launcher unter AI Studio.", "Make your own skies in the launcher under AI Studio.")
            : page == 2 && cards.size() == 1 ? Ui.tr("Eigene Designs machst du im Launcher unter AI Studio.", "Make your own designs in the launcher under AI Studio.") : null;
        if (none != null) Kit.textC(g, Ui.t(none), x + w / 2f, y + (list.isEmpty() ? 90 : CARD + 70), 16, Kit.al(DIM, a));
        g.disableScissor();
        if (max > 1f) {
            float bh = Math.max(50f, h * h / total), by = y + (h - bh) * (scroll / max);
            Kit.fill(g, x + w + 16, by, 5, bh, 2.5f, Kit.al(0x40FFFFFF, a));
        }
    }

    private void card(GuiGraphicsExtractor g, Card c, int i, float x, float y, float w, float a, float clipTop, float clipBottom) {
        int acc = Ui.accent();
        float zy = Math.max(y, clipTop), zh = Math.min(y + CARD, clipBottom) - zy;
        boolean over = zh > 0 && zone(x, zy, w, zh, c.click());
        float h = soft("card" + c.key(), over, 80f), on = soft("on" + c.key(), c.on().getAsBoolean(), 100f), dim = c.ready() ? 1f : 0.55f;
        y -= 4f * h;
        float by = y + CARD - STRIP;
        if (h > 0.01f) Kit.glow(g, x + 10, y + 16, w - 20, CARD - 12, 24, 26, Kit.al(Soft.mix(0x70000000, 0x50000000 | acc, on), a * h));
        // the strip first, as a whole card; the upper part lies over it
        int lit = 0xFF000000 | Ui.light(acc, 0.38f + 0.1f * h);
        Kit.fill(g, x, y + CARD - STRIP - 40, w, STRIP + 40, 22, Kit.al(Soft.mix(Soft.mix(0xFF2E2939, 0xFF3A3447, h), lit, on), a * (c.ready() ? 1f : 0.75f)));
        Kit.fillV(g, x, y, w, 60, 22, Kit.al(Soft.mix(0xFF272231, 0xFF322C3F, h), a), Kit.al(Soft.mix(0xFF252030, 0xFF2F293C, h), a));
        Kit.fillV(g, x, y + 30, w, CARD - STRIP - 30, 0, Kit.al(Soft.mix(0xFF262131, 0xFF302A3D, h), a), Kit.al(Soft.mix(0xFF211C2B, 0xFF2A2436, h), a));
        if (c.skyCard()) sky(g, c.sky(), x, y, w, CARD - STRIP, a);
        float cx = x + w / 2f, cy = y + (CARD - STRIP) / 2f;
        ObiImages.Image pic = c.pic() == null ? null : c.pic().get();
        if (pic != null) {
            float ps = (page == 5 ? 84f : 104f) * (1f + 0.08f * h);
            if (on > 0.02f) Kit.glow(g, cx - 34, cy - 24, 68, 48, 24, 34, Kit.al(0x48000000 | acc, a * on));
            Kit.picture(g, pic, cx - ps / 2f, cy + 2 - ps / 2f, ps, ps, page == 5 ? 16 : 0, 1f, Kit.al(0xFFFFFFFF, a * (page == 5 ? 0.45f + 0.55f * on : 1f)));
        } else if (c.icon() != null) {
            if (on > 0.02f) Kit.glow(g, cx - 34, cy - 24, 68, 48, 24, 34, Kit.al(0x48000000 | acc, a * on));
            Kit.icon(g, c.icon(), cx, cy + 2, 62 * (1f + 0.1f * h), Kit.al(Soft.mix(0xFFC9C4DA, 0xFFFFFFFF, Math.max(h, on)), a * dim));
        }
        if (c.wear() != null) {
            ObiImages.Image p = Outfit.picture(c.wear());
            float pw = 150f * (1f + 0.08f * h), ph = pw * Outfit.PH / Outfit.PW;
            if (p != null) Kit.picture(g, p, cx - pw / 2f, cy - ph / 2f, pw, ph, 0, 1f, Kit.al(0xFFFFFFFF, a));
            ObiMarket.tag(g, c.wear(), x + w - 36, y + 12, a);
        }
        if (c.tool() != null) {
            Kit.glow(g, cx - 50, cy - 20, 100, 40, 20, 40, Kit.al(0x40000000 | acc, a));
            if (a > 0.85f) Kit.model(g, Weapons.preview(c.tool(), c.design()), cx, cy + 2, 74f * (1f + 0.1f * h), over ? (now() % 6283) / 1000f : 0.5f, i);
        }
        Kit.ring(g, x, y, w, CARD, 22, 1f, Kit.al(Soft.mix(0x22E8E0FF, 0x66E8E0FF, h), a), Kit.al(Soft.mix(0x10E8E0FF, 0x30E8E0FF, h), a));
        // a light for on and off
        if (c.ready() && !c.locked()) {
            if (on > 0.02f) Kit.glow(g, x + w - 27, y + 17, 10, 10, 5, 9, Kit.al(0xFF000000 | Ui.light(acc, 0.3f), a * on));
            Kit.fill(g, x + w - 27, y + 17, 10, 10, 5, Kit.al(Soft.mix(0x40FFFFFF, 0xFF000000 | Ui.light(acc, 0.5f), on), a));
        } else Kit.icon(g, "lock", x + w - 24, y + 24, 14, Kit.al(DIM, a));
        // details
        if (c.more() != null && h > 0.02f && y + 10 > clipTop) {
            boolean mo = zone(x + 10, y + 10, 38, 38, c.more());
            Kit.fill(g, x + 10, y + 10, 38, 38, 19, Kit.al(mo ? 0x40FFFFFF : 0x1CFFFFFF, a * h));
            Kit.icon(g, "options", x + 29, y + 29, 20, Kit.al(BONE, a * h));
        }
        Component t = Kit.fit(c.name(), w - 30, 16, on > 0.5f);
        Kit.textC(g, t, cx, by + STRIP / 2f + 1, 16, Kit.al(Soft.mix(c.ready() ? 0xFFC9C4DA : DIM, INK, on), a));
    }

    /** A little picture of a sky. */
    private void sky(GuiGraphicsExtractor g, SkyConfig s, float x, float y, float w, float h, float a) {
        int top = s == null ? 0x78A7FF : s.zenith(), mid = s == null ? 0x9CC0FF : s.mid(), low = s == null ? 0xC8DEFF : s.horizon();
        Kit.fillV(g, x, y, w, 60, 22, Kit.al(0xFF000000 | top, a), Kit.al(0xFF000000 | SkyConfig.mix(top, mid, 0.9f), a));
        Kit.fillV(g, x, y + 30, w, h * 0.55f - 30, 0, Kit.al(0xFF000000 | SkyConfig.mix(top, mid, 0.45f), a), Kit.al(0xFF000000 | mid, a));
        Kit.fillV(g, x, y + h * 0.55f, w, h * 0.45f, 0, Kit.al(0xFF000000 | mid, a), Kit.al(0xFF000000 | low, a));
        boolean dark = s != null && s.dark();
        if (dark && s.aurora() > 0.05f) {
            Kit.glow(g, x + w * 0.2f, y + h * 0.35f, w * 0.35f, 16, 8, 26, Kit.al(0xB0000000 | s.auroraA(), a));
            Kit.glow(g, x + w * 0.5f, y + h * 0.28f, w * 0.3f, 16, 8, 26, Kit.al(0xB0000000 | s.auroraB(), a));
        }
        if (dark) for (int i = 0; i < Math.round(26 * s.stars()); i++) {
            float r = i % 3 == 0 ? 2.6f : 1.7f;
            Kit.fill(g, x + 12 + (i * 73.7f) % (w - 24), y + 10 + (i * 41.3f) % (h - 30), r, r, r / 2f, Kit.al(0xD0FFFFFF, a));
        }
        if (s == null || s.sun() && !dark) {
            Kit.glow(g, x + w * 0.7f, y + h * 0.28f, 22, 22, 11, 22, Kit.al(0xB0FFF2C0, a));
            Kit.fill(g, x + w * 0.7f, y + h * 0.28f, 22, 22, 4, Kit.al(0xFFFFF6D8, a));
        } else if (dark && s.moon()) Kit.fill(g, x + w * 0.72f, y + h * 0.26f, 22, 22, 4, Kit.al(0xFFE9EBF5, a));
        if (s == null || s.clouds()) for (int i = 0; i < 2; i++) Kit.fill(g, x + w * (0.14f + 0.3f * i), y + h * (0.46f + 0.16f * i), 62, 13, 3, Kit.al(dark ? 0x38FFFFFF : 0xB0FFFFFF, a));
    }

    // ------------------------------------------------------------------ a card's page

    private void detail(GuiGraphicsExtractor g, float x, float y, float w, float a) {
        Feature f = detail;
        int acc = Ui.accent();
        boolean ready = setUp(f.id());
        float in = Kit.easeOut((now() - pageAt) / 240f), on = soft("on" + f.id(), isOn(f.id()), 100f);
        a *= in;
        y += 14 * (1f - in);
        String[] ab = about(f.id());
        // what it is
        Kit.field(g, x, y, w, 220, 28, a, 0f, 0f);
        Kit.fillD(g, x + 24, y + 24, 172, 172, 24, Kit.al(0xFF2B2440, a), Kit.al(0xFF1E1930, a), Kit.al(0xFF15111F, a));
        Kit.glow(g, x + 75, y + 75, 70, 70, 35, 44, Kit.al(0x60000000 | acc, a * (0.35f + 0.65f * on)));
        Kit.icon(g, f.icon(), x + 110, y + 110, 84, Kit.al(0xFFFFFFFF, a * (ready ? 1f : 0.5f)));
        Kit.text(g, Ui.d(Ui.tr(f.de(), f.en())), x + 228, y + 64, 23, Kit.al(0xFFFFFFFF, a));
        List<String> l = ObiNews.wrap(Ui.tr(ab[0], ab[1]), w - 270, 17, 4);
        for (int i = 0; i < l.size(); i++) Kit.text(g, Ui.t(l.get(i)), x + 228, y + 106 + i * 28, 17, Kit.al(ASH, a));
        // the switch
        float sy = y + 244;
        boolean over = ready && zone(x, sy, w, 84, () -> set(f.id(), off().contains(f.id())));
        Kit.field(g, x, sy, w, 84, 26, a, soft("switch", over, 70f), on * 0.6f);
        Kit.text(g, Ui.b(Ui.tr("Aktiv", "Enabled")), x + 30, sy + 33, 18, Kit.al(ready ? BONE : DIM, a));
        Kit.text(g, Ui.t(!ready ? Ui.tr("Noch nicht eingerichtet", "Not set up yet") : isOn(f.id()) ? Ui.tr("Gerade an", "On right now") : Ui.tr("Gerade aus", "Off right now")), x + 30, sy + 57, 14.5f, Kit.al(DIM, a));
        float tx = x + w - 104;
        Kit.fill(g, tx, sy + 23, 74, 38, 19, Kit.al(Soft.mix(0xFF3A3447, 0xFF000000 | Ui.light(acc, 0.2f), on), a * (ready ? 1f : 0.5f)));
        Kit.fill(g, tx + 5 + 36 * on, sy + 28, 28, 28, 14, Kit.al(0xFFFFFFFF, a * (ready ? 1f : 0.5f)));
        // where to shape it
        float wy = sy + 108;
        Kit.field(g, x, wy, w, 124, 26, a, 0f, 0f);
        Kit.icon(g, "picture", x + 52, wy + 62, 38, Kit.al(0xFF000000 | Ui.light(acc, 0.3f), a));
        Kit.text(g, Ui.b(Ui.tr("Im Launcher gestalten: ", "Shape it in the launcher: ") + Ui.tr(ab[2], ab[3])), x + 96, wy + 48, 17, Kit.al(BONE, a));
        Kit.text(g, Ui.t(ready ? Ui.tr("Farben, Formen und alle Feinheiten stellst du dort ein.", "Colours, shapes and every detail are set there.")
            : Ui.tr("Sobald du es dort erstellt hast, kannst du es hier an- und ausschalten.", "Once you made it there, you can switch it on and off here.")), x + 96, wy + 78, 15, Kit.al(ASH, a));
    }

    /** The page of one of your profile's mods. */
    private void modPage(GuiGraphicsExtractor g, float x, float y, float w, float a) {
        ProfileMods.Mod o = mod;
        int acc = Ui.accent();
        float in = Kit.easeOut((now() - pageAt) / 240f), on = soft("onmod" + o.file(), ProfileMods.on(o), 100f);
        a *= in;
        y += 14 * (1f - in);
        Kit.field(g, x, y, w, 220, 28, a, 0f, 0f);
        Kit.fillD(g, x + 24, y + 24, 172, 172, 24, Kit.al(0xFF2B2440, a), Kit.al(0xFF1E1930, a), Kit.al(0xFF15111F, a));
        ObiImages.Image p = ProfileMods.picture(o);
        if (p != null) Kit.picture(g, p, x + 46, y + 46, 128, 128, 20, 1f, Kit.al(0xFFFFFFFF, a * (0.5f + 0.5f * on)));
        else Kit.icon(g, "cube", x + 110, y + 110, 84, Kit.al(0xFFFFFFFF, a * (0.5f + 0.5f * on)));
        Kit.text(g, Kit.fit(o.name(), w - 270, 23, true), x + 228, y + 52, 23, Kit.al(0xFFFFFFFF, a));
        String by = o.version() + (o.by().isEmpty() ? "" : (o.version().isEmpty() ? "" : " · ") + Ui.tr("von ", "by ") + o.by());
        Kit.text(g, Kit.fit(by, w - 270, 14.5f, false), x + 228, y + 82, 14.5f, Kit.al(DIM, a));
        List<String> l = ObiNews.wrap(o.about().isEmpty() ? Ui.tr("Dieser Mod hat keine Beschreibung.", "This mod has no description.") : o.about(), w - 270, 16, 4);
        for (int i = 0; i < l.size(); i++) Kit.text(g, Ui.t(l.get(i)), x + 228, y + 116 + i * 26, 16, Kit.al(ASH, a));
        // the switch
        float sy = y + 244;
        boolean over = zone(x, sy, w, 84, () -> toggle(o));
        Kit.field(g, x, sy, w, 84, 26, a, soft("switch", over, 70f), on * 0.6f);
        Kit.text(g, Ui.b(Ui.tr("Aktiv", "Enabled")), x + 30, sy + 33, 18, Kit.al(BONE, a));
        boolean want = ProfileMods.on(o);
        Kit.text(g, Ui.t(ProfileMods.changed(o) ? want ? Ui.tr("Startet beim nächsten Mal mit", "Starts with the game next time") : Ui.tr("Läuft noch, beim nächsten Start ist er aus", "Still running, off from the next start")
            : o.running() ? Ui.tr("Läuft gerade", "Running right now") : want ? Ui.tr("An, aber nicht geladen", "On, but not loaded") : Ui.tr("Gerade aus", "Off right now")), x + 30, sy + 57, 14.5f, Kit.al(DIM, a));
        float tx = x + w - 104;
        Kit.fill(g, tx, sy + 23, 74, 38, 19, Kit.al(Soft.mix(0xFF3A3447, 0xFF000000 | Ui.light(acc, 0.2f), on), a));
        Kit.fill(g, tx + 5 + 36 * on, sy + 28, 28, 28, 14, Kit.al(0xFFFFFFFF, a));
        float ry = sy + 108;
        List<ProfileMods.Mod> users = ProfileMods.users(o);
        if (!users.isEmpty()) {
            StringBuilder n = new StringBuilder();
            for (ProfileMods.Mod u : users) n.append(n.isEmpty() ? "" : ", ").append(u.name());
            Kit.field(g, x, ry, w, 84, 26, a, 0f, 0f);
            Kit.icon(g, "lock", x + 46, ry + 42, 26, Kit.al(ASH, a));
            Kit.text(g, Ui.b(Ui.tr("Wird gebraucht von", "Needed by")), x + 84, ry + 31, 16, Kit.al(BONE, a));
            Kit.text(g, Kit.fit(n.toString(), w - 120, 15, false), x + 84, ry + 57, 15, Kit.al(ASH, a));
            ry += 108;
        }
        if (o.running() && ProfileMods.settingsKnown()) {
            float hv = soft("modset", zone(x, ry, w, 64, () -> {
                Screen s = ProfileMods.settings(o, this);
                if (s != null) minecraft.gui.setScreen(s);
                else ObiShop.say(Ui.tr(o.name() + " hat keine eigenen Einstellungen", o.name() + " has no settings of its own"));
            }), 70f);
            Kit.field(g, x, ry, w, 64, 24, a, hv, 0f);
            Kit.icon(g, "options", x + 46, ry + 32, 24, Kit.al(BONE, a));
            Kit.text(g, Ui.b(Ui.tr("Einstellungen dieses Mods", "This mod's settings")), x + 84, ry + 32, 16, Kit.al(BONE, a));
        }
    }

    /** Game tests: the page of one item. */
    static void testItem(String id) {
        ObiMenu m = new ObiMenu(null);
        Minecraft.getInstance().gui.setScreen(m);
        m.openItem(ItemDesigns.slot(id));
    }

    /** Game tests: the page of the first mod. */
    static void testMod() {
        ObiMenu m = new ObiMenu(null);
        Minecraft.getInstance().gui.setScreen(m);
        m.openMod(ProfileMods.list().get(0));
    }
}
