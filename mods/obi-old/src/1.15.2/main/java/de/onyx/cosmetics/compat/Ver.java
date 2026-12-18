package de.onyx.cosmetics.compat;

import java.lang.reflect.Method;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.MappingResolver;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.util.Identifier;

/**
 * The few calls that differ between 1.15, 1.15.1 and 1.15.2, which share one jar. All by reflection, so the
 * same source builds and runs against each of them. 1.15 and 1.15.1: registerTexture returns a boolean
 * (another method to the JVM), there is no updateWindowTitle and no multiplayer warning screen yet.
 * Names come from intermediary through Fabric's mapping resolver (named in the dev game, intermediary for players).
 */
public final class Ver {
    private static Method register;
    private static Method title;
    private static boolean titleLooked;

    private Ver() {}

    public static void register(TextureManager tm, Identifier id, AbstractTexture tex) {
        try {
            if (register == null) {
                for (Method m : TextureManager.class.getMethods()) {
                    Class<?>[] p = m.getParameterTypes();
                    if (p.length == 2 && p[0] == Identifier.class && p[1] == AbstractTexture.class) register = m;
                }
            }
            register.invoke(tm, id, tex);
        } catch (ReflectiveOperationException | NullPointerException e) {
            throw new IllegalStateException("no TextureManager.registerTexture", e);
        }
    }

    /** The window title names the world; 1.15 and 1.15.1 keep their fixed title. */
    public static void title(MinecraftClient mc) {
        try {
            if (!titleLooked) {
                titleLooked = true;
                MappingResolver r = FabricLoader.getInstance().getMappingResolver();
                String name = r.mapMethodName("intermediary", "net.minecraft.class_310", "method_24288", "()V");
                title = MinecraftClient.class.getMethod(name);
            }
            if (title != null) title.invoke(mc);
        } catch (ReflectiveOperationException ignored) {
        }
    }

    /** Multiplayer, with Minecraft's one-time warning where the version has it (1.15.2). */
    public static Screen multiplayer(MinecraftClient mc, Screen parent) {
        try {
            MappingResolver r = FabricLoader.getInstance().getMappingResolver();
            boolean skip = mc.options.getClass().getField(r.mapFieldName("intermediary", "net.minecraft.class_315", "field_21840", "Z")).getBoolean(mc.options);
            if (!skip) {
                Class<?> warn = Class.forName(r.mapClassName("intermediary", "net.minecraft.class_4749"));
                return (Screen) warn.getConstructor(Screen.class).newInstance(parent);
            }
        } catch (ReflectiveOperationException | LinkageError ignored) {
        }
        return new MultiplayerScreen(parent);
    }
}
