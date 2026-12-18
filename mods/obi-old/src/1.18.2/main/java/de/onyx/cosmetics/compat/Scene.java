package de.onyx.cosmetics.compat;

import net.minecraft.client.MinecraftClient;
import net.minecraft.world.level.storage.LevelStorage;

/** 1.18.2 starts a world only from the game's own saves folder: for the lobby scene its folder is put in place for the start. */
public final class Scene {
    private Scene() { }

    public static void start(MinecraftClient mc, LevelStorage storage, String world) {
        LevelStorage own = mc.levelStorage;
        mc.levelStorage = storage;
        try {
            mc.startIntegratedServer(world);
        } finally {
            mc.levelStorage = own;
        }
    }
}
