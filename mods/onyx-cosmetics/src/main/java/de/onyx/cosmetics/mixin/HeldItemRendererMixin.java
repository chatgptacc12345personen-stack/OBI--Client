package de.onyx.cosmetics.mixin;

import de.onyx.cosmetics.ObiFx;
import de.onyx.cosmetics.Visuals;
import de.onyx.cosmetics.fx.InspectAnim;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** First-person swing look (curve, size, position, no equip dip) and the OBI inspect animation. */
@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
    private static final String M = "renderFirstPersonItem";
    private static boolean obi$inToolSwing;
    private static final de.onyx.cosmetics.fx.ToolSwing.Smoother OBI$MAIN = new de.onyx.cosmetics.fx.ToolSwing.Smoother(), OBI$OFF = new de.onyx.cosmetics.fx.ToolSwing.Smoother();

    @Shadow
    private void renderFirstPersonItem(AbstractClientPlayerEntity player, float tickProgress, float pitch, Hand hand, float swingProgress, ItemStack item,
                                       float equipProgress, MatrixStack matrices, OrderedRenderCommandQueue queue, int light) {}

    @ModifyVariable(method = M, at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private float obi$swing(float p) {
        Visuals v = Visuals.current;
        if (v == null || p <= 0f) return p;
        return switch (v.swing) {
            case "smooth", "slow" -> p * p * (3f - 2f * p);          // soft start and end
            case "punch" -> (float) Math.sin(p * Math.PI * 0.5);      // quick hit, slow return
            default -> p;
        };
    }

    @ModifyVariable(method = M, at = @At("HEAD"), argsOnly = true, ordinal = 3)
    private float obi$equip(float equip) {
        Visuals v = Visuals.current;
        return v != null && v.noEquipDip ? 0f : equip;
    }

    @Inject(method = M, at = @At("HEAD"), cancellable = true)
    private void obi$push(AbstractClientPlayerEntity player, float tick, float pitch, Hand hand, float swing, ItemStack item, float equip,
                          MatrixStack matrices, OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        Visuals v = Visuals.current;
        // OBI tool kit: its own swing instead of the vanilla one (the item and the arm move together)
        if (v != null && !obi$inToolSwing && swing > 0f && !item.isEmpty() && !v.toolSwing.isEmpty()) {
            String style = v.toolSwing.get(net.minecraft.registry.Registries.ITEM.getId(item.getItem()).getPath());
            de.onyx.cosmetics.fx.InspectAnim.Pose sp = de.onyx.cosmetics.fx.ToolSwing.pose(style, swing);
            if (sp != null) {
                sp = (hand == Hand.MAIN_HAND ? OBI$MAIN : OBI$OFF).apply(sp, swing, net.minecraft.util.Util.getMeasuringTimeMs());
                float side = (hand == Hand.MAIN_HAND) == (player.getMainArm() == Arm.RIGHT) ? 1f : -1f;
                matrices.push();
                de.onyx.cosmetics.SelfView.place(matrices, side);
                matrices.translate(sp.x() * side, sp.y(), sp.z());
                matrices.translate(0.56f * side, -0.52f, -0.72f);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(sp.ry() * side));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(sp.rx()));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(sp.rz() * side));
                matrices.translate(-0.56f * side, 0.52f, 0.72f);
                obi$inToolSwing = true;
                ObiFx.spin = sp.spin();
                try {
                    renderFirstPersonItem(player, tick, pitch, hand, 0f, item, equip, matrices, queue, light);
                } finally {
                    obi$inToolSwing = false;
                    ObiFx.spin = 0f;
                    matrices.pop();
                }
                ci.cancel();
                return;
            }
        }
        matrices.push();
        if (!obi$inToolSwing) de.onyx.cosmetics.SelfView.place(matrices, (hand == Hand.MAIN_HAND) == (player.getMainArm() == Arm.RIGHT) ? 1f : -1f);
        if (v != null && !v.swing.equals("vanilla")) {
            matrices.translate(v.swingX, v.swingY, 0f);
            if (v.swingScale != 1f) {
                // scale around the item's usual spot, not the camera
                matrices.translate(0.56f, -0.52f, -0.72f);
                matrices.scale(v.swingScale, v.swingScale, v.swingScale);
                matrices.translate(-0.56f, 0.52f, 0.72f);
            }
        }
        // inspect animation: turn and twirl the main-hand item around its grip
        InspectAnim.Pose p = hand == Hand.MAIN_HAND ? ObiFx.inspectPose() : null;
        if (!obi$inToolSwing) ObiFx.spin = p != null ? p.spin() : 0f;
        if (p != null) {
            float side = MinecraftClient.getInstance().options.getMainArm().getValue() == Arm.RIGHT ? 1f : -1f;
            matrices.translate(p.x() * side, p.y(), p.z());
            matrices.translate(0.56f * side, -0.52f, -0.72f);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(p.ry() * side));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(p.rx()));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(p.rz() * side));
            matrices.translate(-0.56f * side, 0.52f, 0.72f);
        }
    }

    @Inject(method = M, at = @At("RETURN"))
    private void obi$pop(AbstractClientPlayerEntity player, float tick, float pitch, Hand hand, float swing, ItemStack item, float equip,
                         MatrixStack matrices, OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        matrices.pop();
        if (!obi$inToolSwing) ObiFx.spin = 0f;
    }
}
