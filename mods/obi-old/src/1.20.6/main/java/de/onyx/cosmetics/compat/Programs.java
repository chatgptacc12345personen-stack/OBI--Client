package de.onyx.cosmetics.compat;

import de.onyx.cosmetics.OnyxCosmetics;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.resource.ResourceFactory;

/**
 * 1.21.1 and 1.20.6: no ShaderProgramKey yet, core shader programs are made by GameRenderer.loadPrograms on every resource
 * reload. OBI makes its own programs right after (GameRendererProgramsMixin), from
 * assets/minecraft/shaders/core/obi_*.json: in this version a core shader name has no namespace.
 * A program that fails to load stays null and its drawing is skipped instead of the game failing.
 */
public final class Programs {
    private Programs() {}

    /** Position, colour, uv, overlay (UV1), light (UV2), normal: the menu shapes (Soft). */
    /** Position, colour, uv, overlay (UV1), light (UV2), normal: the menu shapes (Soft). 1.20.6: Minecraft's own entity format has exactly these. */
    public static final VertexFormat SOFT_FORMAT = VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL;

    private static final Map<String, VertexFormat> FORMATS = Map.of(
        "obi_soft", SOFT_FORMAT, "obi_soft_tex", SOFT_FORMAT, "obi_lobby", SOFT_FORMAT,
        "obi_sky_pattern", VertexFormats.POSITION_COLOR);
    private static final Map<String, ShaderProgram> LOADED = new HashMap<>();

    public static ShaderProgram get(String name) {
        return LOADED.get(name);
    }

    public static void load(ResourceFactory factory) {
        for (ShaderProgram p : LOADED.values()) {
            try {
                p.close();
            } catch (RuntimeException e) {
                OnyxCosmetics.LOG.warn("OBI: closing shader {} failed", p.getName(), e);
            }
        }
        LOADED.clear();
        FORMATS.forEach((name, format) -> {
            try {
                LOADED.put(name, new ShaderProgram(factory, name, format));
            } catch (Exception e) {
                OnyxCosmetics.LOG.warn("OBI: shader {} could not be loaded", name, e);
            }
        });
    }
}
