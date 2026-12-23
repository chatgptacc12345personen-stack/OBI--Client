package de.onyx.cosmetics.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import java.util.Map;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Up to 1.21.8 Minecraft knows only one key binding per key; two on the same key and one of them is dead. OBI's keys
 * stay out of that table and get their presses here, so they never take a key away from Minecraft or another mod.
 */
@Mixin(KeyBinding.class)
public abstract class KeyBindingMixin {
    @Shadow @Final private static Map<String, KeyBinding> KEYS_BY_ID;
    @Shadow private InputUtil.Key boundKey;
    @Shadow private int timesPressed;
    @Shadow public abstract void setPressed(boolean pressed);

    @Unique private static final String[] OBI$KEYS = {"key.obi.menu", "key.obi.zoom"};

    @WrapWithCondition(method = "<init>(Ljava/lang/String;Lnet/minecraft/client/util/InputUtil$Type;ILjava/lang/String;)V",
            at = @At(value = "INVOKE", target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;", ordinal = 1))
    private boolean obi$notNew(Map<Object, Object> keys, Object key, Object binding) {
        return !obi$own(binding);
    }

    @WrapWithCondition(method = "updateKeysByCode", at = @At(value = "INVOKE", target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static boolean obi$notChanged(Map<Object, Object> keys, Object key, Object binding) {
        return !obi$own(binding);
    }

    @Inject(method = "onKeyPressed", at = @At("HEAD"))
    private static void obi$count(InputUtil.Key key, CallbackInfo ci) {
        for (String id : OBI$KEYS)
            if ((Object) KEYS_BY_ID.get(id) instanceof KeyBindingMixin k && k.boundKey.equals(key)) k.timesPressed++;
    }

    @Inject(method = "setKeyPressed", at = @At("HEAD"))
    private static void obi$hold(InputUtil.Key key, boolean pressed, CallbackInfo ci) {
        for (String id : OBI$KEYS)
            if ((Object) KEYS_BY_ID.get(id) instanceof KeyBindingMixin k && k.boundKey.equals(key)) k.setPressed(pressed);
    }

    @Unique
    private static boolean obi$own(Object binding) {
        return ((KeyBinding) binding).getTranslationKey().startsWith("key.obi.");
    }
}
