package de.onyx.cosmetics.compat;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.dimension.DimensionType;
import net.minecraft.world.level.LevelProperties;

/**
 * 1.15.2: the save properties of a world are the LevelProperties of its overworld. Their getters have no yarn
 * names in the names OBI is built with (yarn 1.16.5 on 1.15.2); these are the same calls by name.
 */
public final class Saves {
    private Saves() {}

    public static LevelProperties props(MinecraftServer server) {
        return server.method_3847(DimensionType.field_13072).method_8401();
    }

    public static String levelName(LevelProperties p) { return p.method_150(); }

    public static net.minecraft.world.Difficulty difficulty(LevelProperties p) { return p.method_207(); }

    public static boolean commandsAllowed(LevelProperties p) { return p.method_194(); }

    public static void commandsAllowed(LevelProperties p, boolean on) { p.method_211(on); }

    public static boolean difficultyLocked(LevelProperties p) { return p.method_197(); }

    public static boolean hardcore(LevelProperties p) { return p.method_152(); }
}
