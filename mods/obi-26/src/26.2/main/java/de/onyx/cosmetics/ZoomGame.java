package de.onyx.cosmetics;

import net.minecraft.client.Minecraft;

/** What the zoom asks Minecraft; the only part of it that differs between versions. */
final class ZoomGame {
    private ZoomGame() {}

    /** The zoom key from Minecraft's controls; a mouse button counts as Minecraft notes it while playing. */
    static boolean keyDown() {
        return Keys.held(Keys.ZOOM) || Keys.ZOOM.isDown();
    }

    /** Minecraft saves a creative hotbar with the same key. */
    static boolean keyIsSaveToolbar() {
        return Keys.ZOOM.saveString().equals(Minecraft.getInstance().options.keySaveHotbarActivator.saveString());
    }

    /** The menu of the spectator mode is open: the wheel belongs to it. */
    static boolean spectatorMenu() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player.isSpectator() && mc.gui.hud.getSpectatorGui().isMenuActive(); // stays open when the game mode changes
    }

    /** The wheel with Minecraft's own settings for it. */
    static double notches(double turned) {
        var o = Minecraft.getInstance().options;
        return (o.discreteMouseScroll().get() ? Math.signum(turned) : turned) * o.mouseWheelSensitivity().get();
    }

    static Object screen() {
        return Minecraft.getInstance().gui.screen();
    }

    /** In a real world, not in the scene of the OBI main menu. */
    static boolean inWorld() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.player != null && !ObiStage.live();
    }

    /** Playing: no screen, window in front, alive, not looking through a spyglass and no F3 (F3 + C copies the position). */
    static boolean free() {
        Minecraft mc = Minecraft.getInstance();
        return mc.gui.screen() == null && mc.gui.overlay() == null && mc.isWindowActive()
                && mc.player != null && mc.player.isAlive() && !mc.player.isScoping() && !mc.options.keyDebugModifier.isDown();
    }
}
