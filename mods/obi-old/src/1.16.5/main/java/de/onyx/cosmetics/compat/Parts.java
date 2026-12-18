package de.onyx.cosmetics.compat;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.stream.Stream;
import net.minecraft.client.model.ModelPart;

/**
 * 1.16.5 model parts keep neither their starting pose nor a way to walk their children. The first time OBI sees a
 * part it is fresh from the model, so that pose (pivot and angles) is kept and later put back.
 */
public final class Parts {
    private static final Map<ModelPart, float[]> START = new WeakHashMap<>();

    private Parts() { }

    public static void reset(ModelPart part) {
        float[] s = START.computeIfAbsent(part, p -> new float[] {p.pivotX, p.pivotY, p.pivotZ, p.pitch, p.yaw, p.roll});
        part.pivotX = s[0];
        part.pivotY = s[1];
        part.pivotZ = s[2];
        part.pitch = s[3];
        part.yaw = s[4];
        part.roll = s[5];
    }

    /** The part and all parts below it (ModelPart.traverse of newer versions). */
    public static Stream<ModelPart> traverse(ModelPart part) {
        return Stream.concat(Stream.of(part), part.children.stream().flatMap(Parts::traverse));
    }
}
