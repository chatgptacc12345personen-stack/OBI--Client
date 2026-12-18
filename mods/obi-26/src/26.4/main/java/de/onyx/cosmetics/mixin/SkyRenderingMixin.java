package de.onyx.cosmetics.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.commands.RenderPass;
import de.onyx.cosmetics.ShaderSky;
import de.onyx.cosmetics.SkyConfig;
import de.onyx.cosmetics.SkyDome;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.MoonPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws the ONYX sky (gradient, milky way, northern lights) and hides sun/moon on request. Overworld only. */
@Mixin(SkyRenderer.class)
public abstract class SkyRenderingMixin {
    @Inject(method = "renderSun", at = @At("HEAD"), cancellable = true)
    private void onyx$sun(RenderPass pass, float alpha, PoseStack matrices, CallbackInfo ci) {
        SkyConfig sky = SkyConfig.current;
        if (sky != null && !sky.sun()) ci.cancel();
    }

    @Inject(method = "renderMoon", at = @At("HEAD"), cancellable = true)
    private void onyx$moon(RenderPass pass, MoonPhase phase, float alpha, PoseStack matrices, CallbackInfo ci) {
        SkyConfig sky = SkyConfig.current;
        if (sky != null && !sky.moon()) ci.cancel();
    }

    @Inject(method = "renderSunMoonAndStars", at = @At("HEAD"))
    private void onyx$sky(RenderPass pass, PoseStack matrices, float sunAngle, float moonAngle, float starAngle, MoonPhase phase,
                          float alpha, float starBrightness, CallbackInfo ci) {
        SkyConfig sky = SkyConfig.current;
        Minecraft mc = Minecraft.getInstance();
        if (sky == null || mc.level == null || mc.level.dimension() != Level.OVERWORLD) return;
        ShaderSky.remember(() -> {
            var to = mc.gameRenderer.mainRenderTarget();
            // sun and moon of this version are drawn without a depth test and would lie over the blocks: only the own sky is drawn again
            try (RenderPass p = com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "OBI sky with a shader pack", net.minecraft.client.renderer.RenderPassLayouts.COLOR_DEPTH,
                    to.getColorTextureView(), java.util.Optional.empty(), to.getDepthTextureView(), java.util.OptionalDouble.empty())) {
                com.mojang.blaze3d.systems.RenderSystem.bindDefaultUniforms(p);
                SkyDome.into = p;
                SkyDome.render(sky, new PoseStack(), starAngle, alpha, starBrightness);
                SkyDome.renderFront(sky, new PoseStack(), alpha);
            }
        });
        SkyDome.into = pass;
        SkyDome.render(sky, matrices, starAngle, alpha, starBrightness);
    }

    /** After sun, moon and vanilla stars: planets cover the stars, aurora and shooting stars on top. */
    @Inject(method = "renderSunMoonAndStars", at = @At("TAIL"))
    private void onyx$skyFront(RenderPass pass, PoseStack matrices, float sunAngle, float moonAngle, float starAngle, MoonPhase phase,
                               float alpha, float starBrightness, CallbackInfo ci) {
        SkyConfig sky = SkyConfig.current;
        Minecraft mc = Minecraft.getInstance();
        if (sky == null || mc.level == null || mc.level.dimension() != Level.OVERWORLD) return;
        SkyDome.into = pass;
        SkyDome.renderFront(sky, matrices, alpha);
    }

    /** Minecraft's fog-coloured cover below the horizon would put a black band over the lower half of the own sky. */
    @Inject(method = "renderSkyOccluder", at = @At("HEAD"), cancellable = true, require = 0)
    private void obi$occluder(CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (SkyConfig.current != null && mc.level != null && mc.level.dimension() == Level.OVERWORLD) ci.cancel();
    }

    @Inject(method = "close", at = @At("TAIL"))
    private void onyx$close(CallbackInfo ci) {
        SkyDome.close();
    }
}
