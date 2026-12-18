package de.onyx.cosmetics;

import java.util.HashMap;
import java.util.Map;
import java.util.OptionalDouble;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;

/** Minecraft's line layer with an own width (1.21.4: built like vanilla's RenderLayer.LINES, only the width differs). */
public final class Lines {
    private Lines() {}

    /** Draws right away what newer versions collect first. */
    public static void draw(net.minecraft.client.render.VertexConsumerProvider to, net.minecraft.client.util.math.MatrixStack m, RenderLayer layer,
                            java.util.function.BiConsumer<net.minecraft.client.util.math.MatrixStack.Entry, net.minecraft.client.render.VertexConsumer> shape) {
        shape.accept(m.peek(), to.getBuffer(layer));
    }

    private static final Map<Integer, RenderLayer> WIDE = new HashMap<>();

    public static RenderLayer wide(float width) {
        return WIDE.computeIfAbsent(Math.round(width * 4f), w -> RenderLayer.of("obi_lines_" + w, VertexFormats.LINES, VertexFormat.DrawMode.LINES, 1536,
            RenderLayer.MultiPhaseParameters.builder().program(RenderPhase.LINES_PROGRAM)
                .lineWidth(new RenderPhase.LineWidth(OptionalDouble.of(w / 4.0)))
                .layering(RenderPhase.VIEW_OFFSET_Z_LAYERING).transparency(RenderPhase.TRANSLUCENT_TRANSPARENCY)
                .target(RenderPhase.ITEM_ENTITY_TARGET).writeMaskState(RenderPhase.ALL_MASK).cull(RenderPhase.DISABLE_CULLING).build(false)));
    }
}
