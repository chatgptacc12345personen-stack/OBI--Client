package de.onyx.cosmetics;

import net.minecraft.client.gui.screen.Screen;
import org.lwjgl.glfw.GLFW;

/** A key press as newer versions describe it. */
public record KeyInput(int key, int scan, int modifiers) {
    public boolean isEnter() {
        return key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER;
    }

    public boolean isEnterOrSpace() {
        return isEnter() || key == GLFW.GLFW_KEY_SPACE;
    }

    public boolean isPaste() {
        return Screen.isPaste(key);
    }
}
