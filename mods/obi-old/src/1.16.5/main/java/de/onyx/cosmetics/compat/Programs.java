package de.onyx.cosmetics.compat;

import de.onyx.cosmetics.OnyxCosmetics;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.resource.ResourceManager;

/**
 * 1.16.5: OBI's shader programs as plain GL programs (compat.Prog), made again on every resource reload
 * (GameRendererProgramsMixin on GameRenderer.reload). A RenderLayer uses one through its texturing phase
 * (phase), which binds the program before drawing and unbinds it after. A program that fails to load stays
 * null and its drawing is skipped instead of the game failing.
 */
public final class Programs {
    private Programs() {}

    /** Position, colour, uv, overlay (UV1), light (UV2), normal: the menu shapes (Soft). */
    public static final VertexFormat SOFT_FORMAT = VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL;

    /** Coloured triangles times ColorModulator: the sky dome, aurora and stars (newer versions: position_color). */
    private static final String COLOR_VSH = "#version 150\nuniform mat4 ModelViewMat;\nuniform mat4 ProjMat;\nin vec3 Position;\nin vec4 Color;\nout vec4 vColor;\n"
            + "void main() {\n    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);\n    vColor = Color;\n}\n";
    private static final String COLOR_FSH = "#version 150\nuniform vec4 ColorModulator;\nin vec4 vColor;\nout vec4 fragColor;\n"
            + "void main() {\n    vec4 c = vColor * ColorModulator;\n    if (c.a == 0.0) discard;\n    fragColor = c;\n}\n";

    /** name -> vertex file, fragment file (assets/minecraft/shaders/core). */
    private static final Map<String, String[]> FILES = Map.of(
        "obi_soft", new String[] {"obi_soft", "obi_soft"},
        "obi_soft_tex", new String[] {"obi_soft", "obi_soft_tex"},
        "obi_lobby", new String[] {"obi_soft", "obi_lobby"},
        "obi_sky_pattern", new String[] {"obi_sky_pattern", "obi_sky_pattern"});
    private static final Map<String, Prog> LOADED = new HashMap<>();
    private static final Map<String, RenderPhase.Texturing> PHASES = new HashMap<>();

    public static Prog get(String name) {
        return LOADED.get(name);
    }

    /** The phase that draws a RenderLayer with this program (none loaded: Minecraft's fixed-function drawing). */
    public static RenderPhase.Texturing phase(String name) {
        return PHASES.computeIfAbsent(name, n -> new RenderPhase.Texturing("obi_program_" + n,
                () -> { Prog p = LOADED.get(n); if (p != null) p.bind(); },
                Prog::unbind) { });
    }

    public static void load(ResourceManager manager) {
        for (Prog p : LOADED.values()) {
            try {
                p.close();
            } catch (RuntimeException e) {
                OnyxCosmetics.LOG.warn("OBI: closing shader {} failed", p.getName(), e);
            }
        }
        LOADED.clear();
        try {
            LOADED.put("obi_color", Prog.load(manager, "obi_color", null, null, COLOR_VSH, COLOR_FSH));
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI: shader obi_color could not be made", e);
        }
        FILES.forEach((name, f) -> {
            try {
                LOADED.put(name, Prog.load(manager, name, f[0], f[1], null, null));
            } catch (Exception e) {
                OnyxCosmetics.LOG.warn("OBI: shader {} could not be loaded", name, e);
            }
        });
    }
}
