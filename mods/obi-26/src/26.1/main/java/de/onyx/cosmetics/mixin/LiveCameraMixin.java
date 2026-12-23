package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.LiveView;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While you set something up that you wear, the camera stands so that you see yourself beside the menu. */
@Mixin(Camera.class)
public abstract class LiveCameraMixin {
    @Shadow private Level level;
    @Shadow private Entity entity;
    @Shadow private boolean detached;

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void obi$live(float tickProgress, CallbackInfo ci) {
        if (!LiveView.active()) return;
        float[] r = LiveView.around(entity, tickProgress);
        if (r != null && !detached) setRotation(r[0], r[1]);
        double[] c = LiveView.camera(level, entity, tickProgress);
        if (c == null || !detached) return;
        setRotation((float) c[3], (float) c[4]);
        setPosition(c[0], c[1], c[2]);
    }
}
