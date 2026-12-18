package de.onyx.cosmetics.mixin;

import com.mojang.blaze3d.platform.Window;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Development only: with the environment variable ONYX_NOFOCUS=1 (set by our game tests) the game window
 * opens without taking the keyboard focus, so tests can run next to another game. No effect otherwise.
 */
@Mixin(Window.class)
public abstract class WindowHintsMixin {
    @Inject(method = "createGlfwWindow", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwCreateWindow(IILjava/lang/CharSequence;JJ)J", remap = false))
    private static void obi$noFocus(CallbackInfoReturnable<Long> cir) {
        if (!"1".equals(System.getenv("ONYX_NOFOCUS"))) return;
        GLFW.glfwWindowHint(GLFW.GLFW_FOCUS_ON_SHOW, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_FOCUSED, GLFW.GLFW_FALSE);
    }
}
