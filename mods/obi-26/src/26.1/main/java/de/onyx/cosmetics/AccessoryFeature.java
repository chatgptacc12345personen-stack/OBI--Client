package de.onyx.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.onyx.cosmetics.fx.AccessoryMesh;
import de.onyx.cosmetics.fx.FxConfig;
import de.onyx.cosmetics.wear.Wear;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Wings on the back, a crown or halo above the head and the best hotbar weapon on the back of your
 * own player (third person, inventory).
 * Other players are never changed, and nobody else sees it. Flat colored quads, no textures.
 */
public class AccessoryFeature extends RenderLayer<AvatarRenderState, PlayerModel> {
    public AccessoryFeature(RenderLayerParent<AvatarRenderState, PlayerModel> context) {
        super(context);
    }

    private final ItemStackRenderState backItem = new ItemStackRenderState();

    /** Sword, then mace, trident, axe from the hotbar; nothing if that weapon is in your hand right now. */
    static ItemStack backWeapon(Inventory inv) {
        ItemStack best = ItemStack.EMPTY;
        int bestRank = 0;
        for (int i = 0; i < Inventory.getSelectionSize(); i++) {
            if (i == inv.getSelectedSlot()) continue;
            ItemStack s = inv.getItem(i);
            int rank = s.is(ItemTags.SWORDS) ? 4 : s.is(Items.MACE) ? 3 : s.is(Items.TRIDENT) ? 2 : s.is(ItemTags.AXES) ? 1 : 0;
            if (rank > bestRank) { best = s; bestRank = rank; }
        }
        return best;
    }

    @Override
    public void submit(PoseStack matrices, SubmitNodeCollector queue, int light, AvatarRenderState state, float limbAngle, float limbDistance) {
        Outfit.world(matrices, queue, light, state, getParentModel());
        Visuals v = Visuals.current;
        if (v == null) return;
        if (!Outfit.has(Wear.Slot.CAPE)) CapeCloth.render(matrices, queue, light, state, getParentModel());
        FxConfig f = v.fx;
        if (!f.wings && !f.crown && !f.back) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || state.id != mc.player.getId() || state.isInvisible) return;
        PlayerModel model = getParentModel();
        long now = Util.getMillis();

        if (f.wings && !Outfit.has(Wear.Slot.WINGS)) {
            // slow idle movement, a bit more while walking; the wings follow the body when sneaking
            // (how fast he walks is in the state: the last two parameters are the turn and tilt of the head)
            float flap = 5f * (float) Math.sin(now / 650.0) + 12f * Math.max(0f, Math.min(1f, state.walkAnimationSpeed));
            matrices.pushPose();
            model.body.translateAndRotate(matrices);
            queue.submitCustomGeometry(matrices, RenderTypes.debugQuads(), (entry, vc) ->
                    AccessoryMesh.wings((x, y, z, c) -> vc.addVertex(entry, x, y, z).setColor(c), f.wingStyle, f.wingColorA, f.wingColorB, f.wingSize, flap));
            matrices.popPose();
        }
        if (f.back && !Outfit.has(Wear.Slot.BACK)) {
            ItemStack weapon = backWeapon(mc.player.getInventory());
            if (!weapon.isEmpty()) {
                mc.getItemModelResolver().updateForLiving(backItem, weapon, ItemDisplayContext.FIXED, mc.player);
                matrices.pushPose();
                model.body.translateAndRotate(matrices);
                // diagonally across the back, grip over the right shoulder, a bit off the body (room for a cape)
                matrices.translate(0f, 0.28f, 0.2f);
                matrices.mulPose(Axis.YP.rotationDegrees(180f));
                matrices.mulPose(Axis.ZP.rotationDegrees(90f));
                matrices.scale(0.9f, 0.9f, 0.9f);
                backItem.submit(matrices, queue, light, OverlayTexture.NO_OVERLAY, 0);
                matrices.popPose();
            }
        }
        if (f.crown && !Outfit.has(Wear.Slot.HAT) && !Outfit.has(Wear.Slot.HALO)) {
            float bob = 0.015f * (float) Math.sin(now / 500.0);
            matrices.pushPose();
            model.head.translateAndRotate(matrices);
            queue.submitCustomGeometry(matrices, RenderTypes.debugQuads(), (entry, vc) ->
                    AccessoryMesh.crown((x, y, z, c) -> vc.addVertex(entry, x, y, z).setColor(c), f.crownStyle, f.crownColor, f.crownGem, bob));
            matrices.popPose();
        }
    }
}
