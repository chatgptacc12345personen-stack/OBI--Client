package de.onyx.cosmetics.compat;

import net.minecraft.util.math.Quaternion;
import net.minecraft.util.math.Vec3f;

/** RotationAxis of 1.19.3+ for Minecraft's own Quaternion: turns about one axis, in degrees or radians. */
public final class RotationAxis {
    public static final RotationAxis POSITIVE_X = new RotationAxis(Vec3f.POSITIVE_X), NEGATIVE_X = new RotationAxis(Vec3f.NEGATIVE_X);
    public static final RotationAxis POSITIVE_Y = new RotationAxis(Vec3f.POSITIVE_Y), NEGATIVE_Y = new RotationAxis(Vec3f.NEGATIVE_Y);
    public static final RotationAxis POSITIVE_Z = new RotationAxis(Vec3f.POSITIVE_Z), NEGATIVE_Z = new RotationAxis(Vec3f.NEGATIVE_Z);

    private final Vec3f axis;

    private RotationAxis(Vec3f axis) { this.axis = axis; }

    public Quaternion rotationDegrees(float degrees) { return axis.getDegreesQuaternion(degrees); }

    public Quaternion rotation(float radians) { return axis.getRadialQuaternion(radians); }
}
