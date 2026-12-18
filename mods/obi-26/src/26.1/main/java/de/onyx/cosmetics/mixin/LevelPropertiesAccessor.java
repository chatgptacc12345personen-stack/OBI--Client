package de.onyx.cosmetics.mixin;

import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.storage.PrimaryLevelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** "Allow commands" of your own world (pause menu, world settings). */
@Mixin(PrimaryLevelData.class)
public interface LevelPropertiesAccessor {
    @Accessor("settings")
    LevelSettings obi$info();

    @Accessor("settings")
    void obi$info(LevelSettings info);
}
