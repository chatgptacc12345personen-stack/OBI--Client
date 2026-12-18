package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.LegacyItems;
import de.onyx.cosmetics.MeshModel;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.resource.ResourceManager;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 1.21.3 and older: OBI designs in the hand without item model definitions. Every item draw ends in the public
 * renderItem(stack, mode, leftHanded, …, BakedModel); there an OBI 3D mesh is drawn instead (with the display
 * transforms of its base model, like a 1.21.4 special model), or the model is swapped for an own one.
 */
@Mixin(ItemRenderer.class)
public abstract class LegacyItemRendererMixin {
    @Inject(method = "reload", at = @At("TAIL"))
    private void obi$reload(ResourceManager manager, CallbackInfo ci) {
        LegacyItems.reload(manager);
    }

    @Inject(method = "renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ModelTransformationMode;ZLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;Lnet/minecraft/world/World;III)V",
            at = @At("HEAD"))
    private void obi$holder(LivingEntity entity, ItemStack stack, ModelTransformationMode mode, boolean leftHanded, MatrixStack matrices,
                            VertexConsumerProvider vcp, World world, int light, int overlay, int seed, CallbackInfo ci) {
        LegacyItems.HOLDER.set(entity);
    }

    @Inject(method = "renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ModelTransformationMode;ZLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;Lnet/minecraft/world/World;III)V",
            at = @At("RETURN"))
    private void obi$holderDone(LivingEntity entity, ItemStack stack, ModelTransformationMode mode, boolean leftHanded, MatrixStack matrices,
                                VertexConsumerProvider vcp, World world, int light, int overlay, int seed, CallbackInfo ci) {
        LegacyItems.HOLDER.remove();
    }

    /** An OBI 3D mesh: drawn here, the vanilla draw is skipped. */
    @Inject(method = "renderItem(Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ModelTransformationMode;ZLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;IILnet/minecraft/client/render/model/BakedModel;)V",
            at = @At("HEAD"), cancellable = true)
    private void obi$mesh(ItemStack stack, ModelTransformationMode mode, boolean leftHanded, MatrixStack matrices, VertexConsumerProvider vcp,
                          int light, int overlay, BakedModel model, CallbackInfo ci) {
        if (!(LegacyItems.pick(stack, mode, LegacyItems.use(stack)) instanceof LegacyItems.Mesh m)) return;
        MeshModel mesh = LegacyItems.mesh(m.id());
        if (mesh == null) return;
        BakedModel base = LegacyItems.baked(m.base());
        matrices.push();
        (base != null ? base : model).getTransformation().getTransformation(mode).apply(leftHanded, matrices);
        matrices.translate(-0.5f, -0.5f, -0.5f);
        mesh.render(mode, matrices, vcp, light, overlay, stack.hasGlint());
        matrices.pop();
        ci.cancel();
    }

    /** An own block-style model (onyx:item/<design>) instead of the vanilla one. */
    @ModifyVariable(method = "renderItem(Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ModelTransformationMode;ZLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;IILnet/minecraft/client/render/model/BakedModel;)V",
            at = @At("HEAD"), argsOnly = true)
    private BakedModel obi$model(BakedModel model, ItemStack stack, ModelTransformationMode mode) {
        if (LegacyItems.pick(stack, mode, LegacyItems.use(stack)) instanceof LegacyItems.Model m) {
            BakedModel own = LegacyItems.baked(m.id());
            if (own != null) return own;
        }
        return model;
    }
}
