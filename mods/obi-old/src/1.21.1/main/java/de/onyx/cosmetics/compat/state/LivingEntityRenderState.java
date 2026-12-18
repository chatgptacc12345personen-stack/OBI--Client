package de.onyx.cosmetics.compat.state;

/** See {@link EntityRenderState}. */
public class LivingEntityRenderState extends EntityRenderState {
    public boolean isInSneakingPose;
    public boolean isGliding;
    public boolean isSwimming;
    public boolean hasVehicle;
    public boolean usingRiptide;
    public net.minecraft.util.math.Direction sleepingDirection;
    public int deathTime;
    public float limbAmplitudeMultiplier;
    public net.minecraft.util.Arm mainArm = net.minecraft.util.Arm.RIGHT;
}
