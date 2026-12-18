package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import de.onyx.cosmetics.SkyConfig;
import de.onyx.cosmetics.SkyDome;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 1.21.1: the whole sky is one method, WorldRenderer.renderSky. Its second MatrixStack push/pop encloses sun, moon
 * and stars (the first one is the sunrise glow, the third the dark lower half). Draws the ONYX sky (gradient,
 * milky way, northern lights) before them, planets, aurora and shooting stars after them, and hides sun/moon on
 * request: drawWithGlobalProgram 1 = sun, 2 = moon (0 = sunrise glow). Overworld only.
 */
@Mixin(WorldRenderer.class)
public abstract class SkyRenderingMixin {
    private static ClientWorld onyx$overworld() {
        ClientWorld w = MinecraftClient.getInstance().world;
        return w != null && w.getRegistryKey() == World.OVERWORLD ? w : null;
    }

    @Inject(method = "renderSky(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;FLnet/minecraft/client/render/Camera;ZLjava/lang/Runnable;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;push()V", ordinal = 1))
    private void onyx$sky(Matrix4f view, Matrix4f projection, float tickDelta, Camera camera, boolean thickFog, Runnable fogCallback,
                          CallbackInfo ci, @Local(ordinal = 0) MatrixStack matrices) {
        SkyConfig sky = SkyConfig.current;
        ClientWorld w = onyx$overworld();
        if (sky == null || w == null) return;
        float alpha = 1f - w.getRainGradient(tickDelta);
        SkyDome.render(sky, matrices, w.getSkyAngle(tickDelta), alpha, w.getStarBrightness(tickDelta) * alpha);
    }

    /** After sun, moon and vanilla stars: planets cover the stars, aurora and shooting stars on top. */
    @Inject(method = "renderSky(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;FLnet/minecraft/client/render/Camera;ZLjava/lang/Runnable;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;pop()V", ordinal = 1, shift = At.Shift.AFTER))
    private void onyx$skyFront(Matrix4f view, Matrix4f projection, float tickDelta, Camera camera, boolean thickFog, Runnable fogCallback,
                               CallbackInfo ci, @Local(ordinal = 0) MatrixStack matrices) {
        SkyConfig sky = SkyConfig.current;
        ClientWorld w = onyx$overworld();
        if (sky == null || w == null) return;
        SkyDome.renderFront(sky, matrices, 1f - w.getRainGradient(tickDelta));
    }

    @WrapOperation(method = "renderSky(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;FLnet/minecraft/client/render/Camera;ZLjava/lang/Runnable;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/BufferRenderer;drawWithGlobalProgram(Lnet/minecraft/client/render/BuiltBuffer;)V", ordinal = 1))
    private void onyx$sun(BuiltBuffer buffer, Operation<Void> draw) {
        SkyConfig sky = SkyConfig.current;
        if (sky != null && !sky.sun() && onyx$overworld() != null) buffer.close();
        else draw.call(buffer);
    }

    @WrapOperation(method = "renderSky(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;FLnet/minecraft/client/render/Camera;ZLjava/lang/Runnable;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/BufferRenderer;drawWithGlobalProgram(Lnet/minecraft/client/render/BuiltBuffer;)V", ordinal = 2))
    private void onyx$moon(BuiltBuffer buffer, Operation<Void> draw) {
        SkyConfig sky = SkyConfig.current;
        if (sky != null && !sky.moon() && onyx$overworld() != null) buffer.close();
        else draw.call(buffer);
    }

    @Inject(method = "close", at = @At("TAIL"))
    private void onyx$close(CallbackInfo ci) {
        SkyDome.close();
    }
}
