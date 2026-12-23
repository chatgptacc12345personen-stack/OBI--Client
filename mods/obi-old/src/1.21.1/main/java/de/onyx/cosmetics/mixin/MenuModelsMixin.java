package de.onyx.cosmetics.mixin;

import net.minecraft.client.render.model.ModelLoader;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 1.21.1 only loads the models of real items: the drawn pictures of the OBI menu (models/item/menu) are added to them. */
@Mixin(ModelLoader.class)
public abstract class MenuModelsMixin {
    @Shadow
    private void loadInventoryVariantItemModel(Identifier id) {}

    @Inject(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/model/ModelLoader;loadItemModel(Lnet/minecraft/client/util/ModelIdentifier;)V", ordinal = 0))
    private void obi$menuModels(CallbackInfo ci) {
        for (String name : new String[]{"puzzle", "lever", "sword", "slash", "lens", "shield", "player_a", "player_b", "player_back"})
            loadInventoryVariantItemModel(Identifier.of("obi", "menu/" + name));
    }
}
