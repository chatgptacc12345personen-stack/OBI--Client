package de.onyx.cosmetics;

import de.onyx.cosmetics.fx.AccessoryMesh;
import de.onyx.cosmetics.fx.FxConfig;
import de.onyx.cosmetics.wear.Wear;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Util;
import net.minecraft.util.math.RotationAxis;

/**
 * Wings on the back, a crown or halo above the head and the best hotbar weapon on the back of your
 * own player (third person, inventory). 1.21.1: no render states yet, see compat.state.
 * Other players are never changed, and nobody else sees it. Flat colored quads, no textures.
 */
public class AccessoryFeature extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
    public AccessoryFeature(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> context) {
        super(context);
    }


    /** Sword, then mace, trident, axe from the hotbar; nothing if that weapon is in your hand right now. */
    static ItemStack backWeapon(PlayerInventory inv) {
        ItemStack best = ItemStack.EMPTY;
        int bestRank = 0;
        for (int i = 0; i < PlayerInventory.getHotbarSize(); i++) {
            if (i == inv.selectedSlot) continue;
            ItemStack s = inv.getStack(i);
            int rank = s.isIn(ItemTags.SWORDS) ? 4 : s.isOf(Items.MACE) ? 3 : s.isOf(Items.TRIDENT) ? 2 : s.isIn(ItemTags.AXES) ? 1 : 0;
            if (rank > bestRank) { best = s; bestRank = rank; }
        }
        return best;
    }

    /** 1.21.1: the renderer hands over the player; the values the newer render state carries are read from it. */
    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider queue, int light, AbstractClientPlayerEntity player, float limbAngle, float limbDistance,
                       float tickDelta, float age, float headYaw, float headPitch) {
        render(matrices, queue, light, PlayerEntityRenderState.of(player, tickDelta), limbAngle, limbDistance);
    }

    private void render(MatrixStack matrices, VertexConsumerProvider queue, int light, PlayerEntityRenderState state, float limbAngle, float limbDistance) {
        Outfit.world(matrices, queue, light, state, getContextModel());
        Visuals v = Visuals.current;
        if (v == null) return;
        if (!Outfit.has(Wear.Slot.CAPE)) CapeCloth.render(matrices, queue, light, state, getContextModel());
        FxConfig f = v.fx;
        if (!f.wings && !f.crown && !f.back) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || state.id != mc.player.getId() || state.invisible) return;
        PlayerEntityModel<AbstractClientPlayerEntity> model = getContextModel();
        long now = Util.getMeasuringTimeMs();
        boolean pack = ShaderSky.packInUse();

        if (f.wings && !Outfit.has(Wear.Slot.WINGS)) {
            // slow idle movement, a bit more while walking; the wings follow the body when sneaking
            float flap = 5f * (float) Math.sin(now / 650.0) + 12f * Math.min(1f, limbDistance);
            matrices.push();
            model.body.rotate(matrices);
            de.onyx.cosmetics.Lines.draw(queue, matrices, pack ? Outfit.packLayer() : RenderLayer.getDebugQuads(), (entry, vc) ->
                    AccessoryMesh.wings((x, y, z, c) -> {
                        if (pack) Outfit.packCorner(entry, vc, x, y, z, c);
                        else vc.vertex(entry, x, y, z).color(c);
                    }, f.wingStyle, f.wingColorA, f.wingColorB, f.wingSize, flap));
            matrices.pop();
        }
        if (f.back && !Outfit.has(Wear.Slot.BACK)) {
            ItemStack weapon = backWeapon(mc.player.getInventory());
            if (!weapon.isEmpty()) {
                matrices.push();
                model.body.rotate(matrices);
                // diagonally across the back, grip over the right shoulder, a bit off the body (room for a cape)
                matrices.translate(0f, 0.28f, 0.2f);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180f));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(90f));
                matrices.scale(0.9f, 0.9f, 0.9f);
                mc.getItemRenderer().renderItem(mc.player, weapon, ModelTransformationMode.FIXED, false, matrices, queue, mc.world, light, OverlayTexture.DEFAULT_UV, mc.player.getId());
                matrices.pop();
            }
        }
        if (f.crown && !Outfit.has(Wear.Slot.HAT) && !Outfit.has(Wear.Slot.HALO)) {
            float bob = 0.015f * (float) Math.sin(now / 500.0);
            matrices.push();
            model.head.rotate(matrices);
            de.onyx.cosmetics.Lines.draw(queue, matrices, pack ? Outfit.packLayer() : RenderLayer.getDebugQuads(), (entry, vc) ->
                    AccessoryMesh.crown((x, y, z, c) -> {
                        if (pack) Outfit.packCorner(entry, vc, x, y, z, c);
                        else vc.vertex(entry, x, y, z).color(c);
                    }, f.crownStyle, f.crownColor, f.crownGem, bob));
            matrices.pop();
        }
    }
}
