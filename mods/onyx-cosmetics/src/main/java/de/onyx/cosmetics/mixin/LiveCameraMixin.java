package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.LiveView;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While you set something up that you wear, the camera stands so that you see yourself beside the menu. */
@Mixin(Camera.class)
public abstract class LiveCameraMixin {
    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    protected abstract void setPos(double x, double y, double z);

    @Inject(method = "update", at = @At("TAIL"))
    private void obi$live(World area, Entity focused, boolean thirdPerson, boolean inverseView, float tickProgress, CallbackInfo ci) {
        if (!LiveView.active()) return;
        float[] r = LiveView.around(focused, tickProgress);
        if (r != null && !thirdPerson) setRotation(r[0], r[1]);
        double[] c = LiveView.camera(area, focused, tickProgress);
        if (c == null || !thirdPerson) return;
        setRotation((float) c[3], (float) c[4]);
        setPos(c[0], c[1], c[2]);
    }
}
