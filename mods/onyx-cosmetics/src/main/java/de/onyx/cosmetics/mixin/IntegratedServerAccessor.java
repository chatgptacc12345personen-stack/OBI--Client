package de.onyx.cosmetics.mixin;

import net.minecraft.server.integrated.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Marks a world as shared, so it does not pause while the party plays. */
@Mixin(IntegratedServer.class)
public interface IntegratedServerAccessor {
    @Accessor("lanPort")
    void obi$lanPort(int port);
}
