package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.ShaderSky;
import de.onyx.cosmetics.SkyConfig;
import de.onyx.cosmetics.SkyDome;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.SkyRendering;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 1.21.5 and older: renderCelestialBodies also takes the fog. Draws the ONYX sky (gradient, milky way, northern lights) and hides sun/moon on request. Overworld only. */
@Mixin(SkyRendering.class)
public abstract class SkyRenderingMixin {
    @Shadow
    public abstract void renderCelestialBodies(MatrixStack matrices, net.minecraft.client.render.VertexConsumerProvider.Immediate to, float time, int phase, float alpha, float starBrightness, net.minecraft.client.render.Fog fog);

    @Inject(method = "renderSun", at = @At("HEAD"), cancellable = true)
    private void onyx$sun(float alpha, net.minecraft.client.render.VertexConsumerProvider to, MatrixStack matrices, CallbackInfo ci) {
        SkyConfig sky = SkyConfig.current;
        if (sky != null && !sky.sun()) ci.cancel();
    }

    @Inject(method = "renderMoon", at = @At("HEAD"), cancellable = true)
    private void onyx$moon(int phase, float alpha, net.minecraft.client.render.VertexConsumerProvider to, MatrixStack matrices, CallbackInfo ci) {
        SkyConfig sky = SkyConfig.current;
        if (sky != null && !sky.moon()) ci.cancel();
    }

    @Inject(method = "renderCelestialBodies", at = @At("HEAD"))
    private void onyx$sky(MatrixStack matrices, net.minecraft.client.render.VertexConsumerProvider.Immediate to, float time, int phase,
                          float alpha, float starBrightness, net.minecraft.client.render.Fog fog, CallbackInfo ci) {
        SkyConfig sky = SkyConfig.current;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (sky == null || mc.world == null || mc.world.getRegistryKey() != World.OVERWORLD) return;
        ShaderSky.remember(() -> {
            renderCelestialBodies(new MatrixStack(), to, time, phase, alpha, starBrightness, fog);
            to.draw();
        });
        SkyDome.render(sky, matrices, time, alpha, starBrightness);
    }

    /** After sun, moon and vanilla stars: planets cover the stars, aurora and shooting stars on top. */
    @Inject(method = "renderCelestialBodies", at = @At("TAIL"))
    private void onyx$skyFront(MatrixStack matrices, net.minecraft.client.render.VertexConsumerProvider.Immediate to, float time, int phase,
                               float alpha, float starBrightness, net.minecraft.client.render.Fog fog, CallbackInfo ci) {
        SkyConfig sky = SkyConfig.current;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (sky == null || mc.world == null || mc.world.getRegistryKey() != World.OVERWORLD) return;
        SkyDome.renderFront(sky, matrices, alpha);
    }

    @Inject(method = "close", at = @At("TAIL"))
    private void onyx$close(CallbackInfo ci) {
        SkyDome.close();
    }
}
