package de.onyx.cosmetics;

import java.util.HashMap;
import java.util.Map;
import java.util.OptionalDouble;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;

/** Minecraft's line layer with an own width. */
public final class Lines {
    private Lines() {}

    /** Draws right away what newer versions collect first. */
    public static void draw(net.minecraft.client.render.VertexConsumerProvider to, net.minecraft.client.util.math.MatrixStack m, RenderLayer layer,
                            java.util.function.BiConsumer<net.minecraft.client.util.math.MatrixStack.Entry, net.minecraft.client.render.VertexConsumer> shape) {
        shape.accept(m.peek(), to.getBuffer(layer));
    }

    private static final Map<Integer, RenderLayer> WIDE = new HashMap<>();

    public static RenderLayer wide(float width) {
        return WIDE.computeIfAbsent(Math.round(width * 4f), w -> RenderLayer.of("obi_lines_" + w, 1536, RenderPipelines.LINES,
            RenderLayer.MultiPhaseParameters.builder().lineWidth(new RenderPhase.LineWidth(OptionalDouble.of(w / 4.0)))
                .layering(RenderPhase.VIEW_OFFSET_Z_LAYERING).target(RenderPhase.ITEM_ENTITY_TARGET).build(false)));
    }
}
