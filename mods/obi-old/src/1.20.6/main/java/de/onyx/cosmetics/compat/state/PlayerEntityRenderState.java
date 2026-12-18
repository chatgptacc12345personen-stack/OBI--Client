package de.onyx.cosmetics.compat.state;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.client.render.entity.PlayerModelPart;
import net.minecraft.util.math.MathHelper;

/** See {@link EntityRenderState}. The cape angles are worked out like CapeFeatureRenderer of 1.21.1 does. */
public class PlayerEntityRenderState extends BipedEntityRenderState {
    public String name = "";
    public boolean spectator;
    public boolean capeVisible;
    /** Cape lift (falling, walking bob, sneaking), lean (moving forward) and sway (sideways), in degrees. */
    public float field_53536, field_53537, field_53538;

    /** The values of a living entity (armour, poses) for the features that only need those. */
    public static BipedEntityRenderState living(LivingEntity e, float tickDelta) {
        if (e instanceof AbstractClientPlayerEntity p) return of(p, tickDelta);
        BipedEntityRenderState s = new BipedEntityRenderState();
        fill(s, e);
        return s;
    }

    public static PlayerEntityRenderState of(AbstractClientPlayerEntity p, float tickDelta) {
        PlayerEntityRenderState s = new PlayerEntityRenderState();
        fill(s, p);
        s.name = p.getGameProfile().getName();
        s.spectator = p.isSpectator();
        s.capeVisible = p.isPartVisible(PlayerModelPart.CAPE) && p.getSkinTextures().capeTexture() != null;
        double dx = MathHelper.lerp(tickDelta, p.prevCapeX, p.capeX) - MathHelper.lerp(tickDelta, p.prevX, p.getX());
        double dy = MathHelper.lerp(tickDelta, p.prevCapeY, p.capeY) - MathHelper.lerp(tickDelta, p.prevY, p.getY());
        double dz = MathHelper.lerp(tickDelta, p.prevCapeZ, p.capeZ) - MathHelper.lerp(tickDelta, p.prevZ, p.getZ());
        float yaw = MathHelper.lerpAngleDegrees(tickDelta, p.prevBodyYaw, p.bodyYaw);
        double sin = MathHelper.sin(yaw * MathHelper.RADIANS_PER_DEGREE), cos = -MathHelper.cos(yaw * MathHelper.RADIANS_PER_DEGREE);
        float lift = MathHelper.clamp((float) dy * 10f, -6f, 32f);
        float lean = MathHelper.clamp((float) (dx * sin + dz * cos) * 100f, 0f, 150f);
        float sway = MathHelper.clamp((float) (dx * cos - dz * sin) * 100f, -20f, 20f);
        float stride = MathHelper.lerp(tickDelta, p.prevStrideDistance, p.strideDistance);
        lift += MathHelper.sin(MathHelper.lerp(tickDelta, p.prevHorizontalSpeed, p.horizontalSpeed) * 6f) * 32f * stride;
        if (p.isInSneakingPose()) lift += 25f;
        s.field_53536 = lift;
        s.field_53537 = lean;
        s.field_53538 = sway;
        return s;
    }

    private static void fill(BipedEntityRenderState s, LivingEntity e) {
        s.id = e.getId();
        s.invisible = e.isInvisible();
        s.age = e.age;
        var cam = MinecraftClient.getInstance().gameRenderer.getCamera();
        s.squaredDistanceToCamera = cam == null ? 0 : e.squaredDistanceTo(cam.getPos());
        s.isInSneakingPose = e.isInSneakingPose();
        s.isGliding = e.isFallFlying();
        s.isSwimming = e.isInSwimmingPose();
        s.hasVehicle = e.hasVehicle();
        s.usingRiptide = e.isUsingRiptide();
        s.sleepingDirection = e.getSleepingDirection();
        s.deathTime = e.deathTime;
        s.limbAmplitudeMultiplier = e.limbAnimator.getSpeed();
        s.mainArm = e.getMainArm();
        s.isUsingItem = e.isUsingItem();
        s.activeHand = e.getActiveHand();
        s.itemUseTime = e.getItemUseTime();
        s.equippedChestStack = e.getEquippedStack(EquipmentSlot.CHEST);
    }
}
