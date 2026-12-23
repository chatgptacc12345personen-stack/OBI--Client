package de.onyx.cosmetics;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.onyx.cosmetics.fx.ZoomMath;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.BooleanSupplier;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Zoom while a key is held. Field of view and mouse are only converted while drawing and turning, no option of
 * Minecraft is ever changed, so everything is back exactly after letting go. Only on this PC, nothing is sent.
 * Kept in config/obi-cosmetics/zoom.json. Everything that touches Minecraft sits in ZoomGame (one per version).
 */
public final class Zoom {
    private Zoom() {}

    static final String ID = "zoom";
    /** The only place that asks for the key. */
    static BooleanSupplier held = ZoomGame::keyDown;

    static boolean on = true, smooth = true, wheel = true;
    /** ZoomMath.MIN to MAX. */
    private static float strength = ZoomMath.NORMAL;
    /** 0 = mouse as fast as always, 1 = slowed as much as the picture is enlarged. */
    private static float slow = 1f;

    /** What is drawn right now (1 = no zoom) and the strength of this key press, changed by the wheel. */
    private static float zoom = 1f, level = ZoomMath.NORMAL;
    private static boolean active;
    /** The menu page that shows the zoom live, or null. */
    private static Object preview;
    private static long last;
    private static final boolean ZOOMIFY = FabricLoader.getInstance().isModLoaded("zoomify");

    /** Zoomify is installed: the OBI zoom rests, otherwise both would zoom. */
    static boolean resting() {
        return ZOOMIFY;
    }

    static float strength() {
        return strength;
    }

    static void strength(float v) {
        strength = ZoomMath.strength(v);
    }

    static float slow() {
        return slow;
    }

    static void slow(float v) {
        slow = ZoomMath.share(v, 1f);
    }

    /** Shows the set strength behind the open menu; ends by itself as soon as that screen is gone. */
    static void preview(boolean show) {
        preview = show && !ZOOMIFY ? ZoomGame.screen() : null;
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics").resolve("zoom.json");
    }

    static void load() {
        try {
            if (!Files.isRegularFile(file())) return;
            JsonObject o = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
            on = bool(o, "on", true);
            smooth = bool(o, "smooth", true);
            wheel = bool(o, "wheel", true);
            strength(num(o, "strength", ZoomMath.NORMAL));
            slow(num(o, "slow", 1f));
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI: zoom settings could not be read: {}", e.toString());
        }
    }

    private static boolean bool(JsonObject o, String k, boolean fallback) {
        JsonElement e = o.get(k);
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean() ? e.getAsBoolean() : fallback;
    }

    private static float num(JsonObject o, String k, float fallback) {
        JsonElement e = o.get(k);
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber() ? e.getAsFloat() : fallback;
    }

    static void save() {
        JsonObject o = new JsonObject();
        o.addProperty("on", on);
        o.addProperty("strength", strength);
        o.addProperty("smooth", smooth);
        o.addProperty("wheel", wheel);
        o.addProperty("slow", slow);
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), o.toString());
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI: zoom settings could not be saved: {}", e.toString());
        }
    }

    static void reset() {
        on = smooth = wheel = true;
        strength = ZoomMath.NORMAL;
        slow = 1f;
        save();
    }

    /** Once per frame, before mouse and picture. Switched off, this is one comparison. */
    public static void frame() {
        if ((!on || ZOOMIFY) && preview == null && !active && zoom == 1f) return;
        long now = System.nanoTime();
        double seconds = Math.min(0.1, (now - last) / 1e9);
        last = now;
        if (!ZoomGame.inWorld()) {
            // the world is gone or the menu scene plays: nothing to fade out
            active = false;
            preview = null;
            zoom = 1f;
            return;
        }
        if (preview != null && preview != ZoomGame.screen()) preview = null;
        boolean was = active;
        active = wanted();
        if (active && !was) level = strength;
        float target = preview != null ? strength : active ? level : 1f;
        zoom = smooth ? ZoomMath.approach(zoom, target, seconds) : target;
    }

    private static boolean wanted() {
        return on && !ZOOMIFY && held.getAsBoolean() && ZoomGame.free();
    }

    /** Is Minecraft's key for saving a creative hotbar pressed? Not while the same key zooms, so a number only switches the slot. */
    public static boolean savesToolbar(boolean pressed) {
        return pressed && !(ZoomGame.keyIsSaveToolbar() && wanted());
    }

    /** The field of view to draw the world with. */
    public static float fov(float fov) {
        return zoom == 1f ? fov : ZoomMath.fov(fov, zoom);
    }

    /** Mouse movement while looking around. */
    public static double turn(double by) {
        return zoom == 1f ? by : by * ZoomMath.mouse(zoom, slow);
    }

    /** True if the wheel changed the zoom and must not switch the hotbar slot. */
    public static boolean scroll(double horizontal, double vertical) {
        if (!active || !wheel || !ZoomGame.free() || ZoomGame.spectatorMenu()) return false;
        level = ZoomMath.wheel(level, ZoomGame.notches(vertical == 0 ? -horizontal : vertical));
        return true;
    }

    /** Current zoom, 1 = none (client gametest). */
    static float now() {
        return zoom;
    }
}
