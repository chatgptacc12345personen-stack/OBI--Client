package de.onyx.cosmetics;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/**
 * The keys of OBI, as real Minecraft key bindings: Options, Controls, Key Binds, group "OBI Client". Minecraft keeps
 * them in options.txt. They join the list before it is read (GameOptionsMixin), so no Fabric API is needed; a new key
 * is one more entry in ALL and its name in assets/obi/lang.
 */
public final class Keys {
    private Keys() {}

    private static final KeyBinding.Category GROUP = KeyBinding.Category.create(Identifier.of("obi", "client"));
    /** Opens and closes the OBI menu. */
    static final KeyBinding MENU = new KeyBinding("key.obi.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, GROUP);
    /** Zooms while it is held. */
    static final KeyBinding ZOOM = new KeyBinding("key.obi.zoom", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, GROUP);
    private static final KeyBinding[] ALL = {MENU, ZOOM};

    /** The list with OBI's keys at its end; the same list if they are in it already. */
    public static KeyBinding[] join(KeyBinding[] keys) {
        for (KeyBinding k : keys) if (k == MENU) return keys;
        KeyBinding[] out = java.util.Arrays.copyOf(keys, keys.length + ALL.length);
        System.arraycopy(ALL, 0, out, keys.length, ALL.length);
        return out;
    }

    /** Is it held down right now? Also while a menu is open, when Minecraft does not keep track. */
    static boolean held(KeyBinding k) {
        if (k.isUnbound()) return false;
        InputUtil.Key key = InputUtil.fromTranslationKey(k.getBoundKeyTranslationKey());
        return key.getCategory() == InputUtil.Type.KEYSYM && InputUtil.isKeyPressed(MinecraftClient.getInstance().getWindow(), key.getCode());
    }
}
