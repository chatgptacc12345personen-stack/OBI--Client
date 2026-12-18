package de.onyx.cosmetics.mixin;

import net.minecraft.client.gui.screen.GameMenuScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 1.20.1: GameMenuScreen has no shouldShowMenu() yet, only the field. */
@Mixin(GameMenuScreen.class)
public interface GameMenuAccessor {
    @Accessor("showMenu")
    boolean obi$showMenu();
}
