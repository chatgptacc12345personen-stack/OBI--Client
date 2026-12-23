package de.onyx.cosmetics;

import net.minecraft.client.MinecraftClient;

/** What the zoom asks Minecraft; the only part of it that differs between versions. */
final class ZoomGame {
    private ZoomGame() {}

    /** The zoom key from Minecraft's controls; a mouse button counts as Minecraft notes it while playing. */
    static boolean keyDown() {
        return Keys.held(Keys.ZOOM) || Keys.ZOOM.isPressed();
    }

    /** Minecraft saves a creative hotbar with the same key. */
    static boolean keyIsSaveToolbar() {
        return Keys.ZOOM.getBoundKeyTranslationKey().equals(MinecraftClient.getInstance().options.saveToolbarActivatorKey.getBoundKeyTranslationKey());
    }

    /** The menu of the spectator mode is open: the wheel belongs to it. */
    static boolean spectatorMenu() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.player.isSpectator() && mc.inGameHud.getSpectatorHud().isOpen(); // stays open when the game mode changes
    }

    /** The wheel with Minecraft's own settings for it. */
    static double notches(double turned) {
        var o = MinecraftClient.getInstance().options;
        return (o.getDiscreteMouseScroll().getValue() ? Math.signum(turned) : turned) * o.getMouseWheelSensitivity().getValue();
    }

    static Object screen() {
        return MinecraftClient.getInstance().currentScreen;
    }

    /** In a real world, not in the scene of the OBI main menu. */
    static boolean inWorld() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.world != null && mc.player != null && !ObiStage.live();
    }

    /** Playing: no screen, window in front, alive, not looking through a spyglass and no F3 (F3 + C copies the position). */
    static boolean free() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.currentScreen == null && mc.getOverlay() == null && mc.isWindowFocused()
                && mc.player != null && mc.player.isAlive() && !mc.player.isUsingSpyglass() && !mc.options.debugModifierKey.isPressed();
    }
}
