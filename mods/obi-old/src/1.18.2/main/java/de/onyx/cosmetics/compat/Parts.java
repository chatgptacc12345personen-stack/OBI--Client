package de.onyx.cosmetics.compat;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelTransform;

/**
 * 1.18.2 model parts do not keep their starting pose (no resetTransform yet). The first time OBI sees a part it is
 * fresh from the model loader, so that pose is kept and later put back.
 */
public final class Parts {
    private static final Map<ModelPart, ModelTransform> START = new WeakHashMap<>();

    private Parts() { }

    public static void reset(ModelPart part) {
        part.setTransform(START.computeIfAbsent(part, ModelPart::getTransform));
    }
}
