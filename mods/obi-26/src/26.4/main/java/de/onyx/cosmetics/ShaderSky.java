package de.onyx.cosmetics;

import com.mojang.blaze3d.systems.RenderSystem;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.material.FogType;
import org.joml.Matrix4fStack;
import org.joml.Quaternionf;

/**
 * The OBI sky together with an Iris shader pack. A pack paints its own sky over everything drawn before, so the own sky
 * would never be seen. Once the pack is done with the world, the sky is drawn a second time, far behind everything else:
 * it only lands where the picture shows no block, water, entity or hand.
 */
public final class ShaderSky {
    private ShaderSky() {}

    /** Draws the sky pass of this frame again (set by SkyRenderingMixin while a sky is on); null = no sky in this frame. */
    private static Runnable again;
    /** True during the second drawing: SkyDome then uses pipelines with a depth test (the sky pass of this version has none). */
    public static boolean drawing;
    private static MethodHandle inUse;
    private static Object iris;
    private static boolean looked;

    public static boolean packInUse() {
        if (!looked) {
            looked = true;
            if (FabricLoader.getInstance().isModLoaded("iris")) {
                try {
                    Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                    iris = api.getMethod("getInstance").invoke(null);
                    inUse = MethodHandles.publicLookup().findVirtual(api, "isShaderPackInUse", MethodType.methodType(boolean.class));
                } catch (ReflectiveOperationException | RuntimeException e) {
                    OnyxCosmetics.LOG.warn("OBI: sky with shader packs is not possible with this Iris: {}", e.toString());
                }
            }
        }
        try {
            return inUse != null && (boolean) inUse.invoke(iris);
        } catch (Throwable e) {
            inUse = null;
            return false;
        }
    }

    public static void remember(Runnable pass) {
        // 1.0.7: off. With a shader pack the second sky pass broke the HUD text (only dots) and cost frames in 26.4.1.
        // OBI_SHADERSKY=1 switches it on again, only to test it (CI game test).
        again = !drawing && "1".equals(System.getenv("OBI_SHADERSKY")) && packInUse() ? pass : null;
    }

    /** After the world, before the hand. */
    public static void afterLevel() {
        Runnable pass = again;
        again = null;
        Minecraft mc = Minecraft.getInstance();
        if (pass == null || mc.gameRenderer.mainCamera().getFogType() != FogType.NONE) return;
        Matrix4fStack mv = RenderSystem.getModelViewStack();
        mv.pushMatrix();
        mv.identity().rotate(mc.gameRenderer.mainCamera().rotation().conjugate(new Quaternionf()));
        // same picture from the player's eyes, but just in front of the far plane (view distance · 4) and so behind every block
        mv.scale(mc.options.getEffectiveRenderDistance() * 16 * 4 * 0.9f / 130f);
        drawing = true;
        try {
            pass.run();
        } finally {
            drawing = false;
            mv.popMatrix();
        }
    }
}