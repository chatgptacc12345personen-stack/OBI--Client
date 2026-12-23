package de.onyx.cosmetics;

import de.onyx.cosmetics.fx.AccessoryMesh;
import de.onyx.cosmetics.fx.FxConfig;
import de.onyx.cosmetics.wear.Wear;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Util;
import net.minecraft.util.math.RotationAxis;

/**
 * Wings on the back, a crown or halo above the head and the best hotbar weapon on the back of your
 * own player (third person, inventory).
 * Other players are never changed, and nobody else sees it. Flat colored quads, no textures.
 */
public class AccessoryFeature extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
    public AccessoryFeature(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    private final ItemRenderState backItem = new ItemRenderState();

    /** Sword, then mace, trident, axe from the hotbar; nothing if that weapon is in your hand right now. */
    static ItemStack backWeapon(PlayerInventory inv) {
        ItemStack best = ItemStack.EMPTY;
        int bestRank = 0;
        for (int i = 0; i < PlayerInventory.getHotbarSize(); i++) {
            if (i == inv.getSelectedSlot()) continue;
            ItemStack s = inv.getStack(i);
            int rank = s.isIn(ItemTags.SWORDS) ? 4 : s.isOf(Items.MACE) ? 3 : s.isOf(Items.TRIDENT) ? 2 : s.isIn(ItemTags.AXES) ? 1 : 0;
            if (rank > bestRank) { best = s; bestRank = rank; }
        }
        return best;
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider queue, int light, PlayerEntityRenderState state, float limbAngle, float limbDistance) {
        Outfit.world(matrices, queue, light, state, getContextModel());
        Visuals v = Visuals.current;
        if (v == null) return;
        if (!Outfit.has(Wear.Slot.CAPE)) CapeCloth.render(matrices, queue, light, state, getContextModel());
        FxConfig f = v.fx;
        if (!f.wings && !f.crown && !f.back) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || state.id != mc.player.getId() || state.invisible) return;
        PlayerEntityModel model = getContextModel();
        long now = Util.getMeasuringTimeMs();
        boolean pack = ShaderSky.packInUse();

        if (f.wings && !Outfit.has(Wear.Slot.WINGS)) {
            // slow idle movement, a bit more while walking; the wings follow the body when sneaking
            // (how fast he walks is in the state: the last two parameters are the turn and tilt of the head)
            PlayerEntityRenderState s = state; // by this name build.gradle finds the field for 1.21.4 and older
            float flap = 5f * (float) Math.sin(now / 650.0) + 12f * Math.max(0f, Math.min(1f, s.limbSwingAmplitude));
            matrices.push();
            model.body.applyTransform(matrices);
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
                mc.getItemModelManager().updateForLivingEntity(backItem, weapon, ItemDisplayContext.FIXED, mc.player);
                matrices.push();
                model.body.applyTransform(matrices);
                // diagonally across the back, grip over the right shoulder, a bit off the body (room for a cape)
                matrices.translate(0f, 0.28f, 0.2f);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180f));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(90f));
                matrices.scale(0.9f, 0.9f, 0.9f);
                backItem.render(matrices, queue, light, OverlayTexture.DEFAULT_UV);
                matrices.pop();
            }
        }
        if (f.crown && !Outfit.has(Wear.Slot.HAT) && !Outfit.has(Wear.Slot.HALO)) {
            float bob = 0.015f * (float) Math.sin(now / 500.0);
            matrices.push();
            model.head.applyTransform(matrices);
            de.onyx.cosmetics.Lines.draw(queue, matrices, pack ? Outfit.packLayer() : RenderLayer.getDebugQuads(), (entry, vc) ->
                    AccessoryMesh.crown((x, y, z, c) -> {
                        if (pack) Outfit.packCorner(entry, vc, x, y, z, c);
                        else vc.vertex(entry, x, y, z).color(c);
                    }, f.crownStyle, f.crownColor, f.crownGem, bob));
            matrices.pop();
        }
    }
}
