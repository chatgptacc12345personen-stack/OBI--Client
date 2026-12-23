package de.onyx.cosmetics;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

/**
 * The keys of OBI, as real Minecraft key bindings: Options, Controls, Key Binds, group "OBI Client". Minecraft keeps
 * them in options.txt. They join the list before it is read (GameOptionsMixin), so no Fabric API is needed; a new key
 * is one more entry in ALL and its name in assets/obi/lang.
 */
public final class Keys {
    private Keys() {}

    private static final KeyMapping.Category GROUP = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("obi", "client"));
    /** Opens and closes the OBI menu. */
    static final KeyMapping MENU = new KeyMapping("key.obi.menu", InputConstants.Type.KEYBOARD, InputConstants.KEY_RSHIFT, GROUP);
    /** Zooms while it is held. */
    static final KeyMapping ZOOM = new KeyMapping("key.obi.zoom", InputConstants.Type.KEYBOARD, InputConstants.KEY_C, GROUP);
    private static final KeyMapping[] ALL = {MENU, ZOOM};

    /** The list with OBI's keys at its end; the same list if they are in it already. */
    public static KeyMapping[] join(KeyMapping[] keys) {
        for (KeyMapping k : keys) if (k == MENU) return keys;
        KeyMapping[] out = java.util.Arrays.copyOf(keys, keys.length + ALL.length);
        System.arraycopy(ALL, 0, out, keys.length, ALL.length);
        return out;
    }

    /** Is it held down right now? Also while a menu is open, when Minecraft does not keep track. */
    static boolean held(KeyMapping k) {
        if (k.isUnbound()) return false;
        InputConstants.Key key = InputConstants.getKey(k.saveString());
        return key.getType() == InputConstants.Type.KEYBOARD && InputConstants.isKeyDown(key.getValue());
    }
}
