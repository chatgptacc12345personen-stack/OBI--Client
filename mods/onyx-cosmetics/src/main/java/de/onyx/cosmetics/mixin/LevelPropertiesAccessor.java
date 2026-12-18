package de.onyx.cosmetics.mixin;

import net.minecraft.world.level.LevelInfo;
import net.minecraft.world.level.LevelProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** "Allow commands" of your own world (pause menu, world settings). */
@Mixin(LevelProperties.class)
public interface LevelPropertiesAccessor {
    @Accessor("levelInfo")
    LevelInfo obi$info();

    @Accessor("levelInfo")
    void obi$info(LevelInfo info);
}
