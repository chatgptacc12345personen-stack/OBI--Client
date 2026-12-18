package de.onyx.cosmetics.compat.state;

/**
 * 1.21.1 and older have no render states (they came with 1.21.2): the entity renderers hand over the entity itself.
 * These small copies carry the few values the OBI code reads, filled from the entity by {@link PlayerEntityRenderState#of}.
 */
public class EntityRenderState {
    public int id = -1;
    public boolean invisible;
    public double squaredDistanceToCamera;
    public float age;
    public int light = 0xF000F0;
}
