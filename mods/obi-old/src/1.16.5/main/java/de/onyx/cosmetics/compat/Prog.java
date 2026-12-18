package de.onyx.cosmetics.compat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

/**
 * 1.16.5 draws with the fixed-function pipeline and has no core shaders. OBI's own shader programs
 * (assets/minecraft/shaders/core/obi_*) are compiled here with plain GL calls. Their sources are written for
 * GLSL 150/330 with Minecraft's named vertex attributes; on loading they become GLSL 130 that reads the
 * fixed-function attributes 1.16.5 sets up (gl_Vertex, gl_Color, gl_MultiTexCoord0-2, gl_Normal) and the
 * GL matrices (gl_ModelViewProjectionMatrix), so vertices, RenderLayers and VertexBuffers work as they are.
 */
public final class Prog implements AutoCloseable {
    private static final float[] MODULATOR = {1f, 1f, 1f, 1f};
    private static final FloatBuffer PARAMS = BufferUtils.createFloatBuffer(16);
    private static Prog bound;

    private final String name;
    private int id;
    private final Map<String, Integer> places = new HashMap<>();

    private Prog(String name, int id) {
        this.name = name;
        this.id = id;
    }

    public String getName() {
        return name;
    }

    /** The colour every OBI program multiplies with (ColorModulator), until set again. */
    public static void modulator(float r, float g, float b, float a) {
        MODULATOR[0] = r;
        MODULATOR[1] = g;
        MODULATOR[2] = b;
        MODULATOR[3] = a;
        if (bound != null) bound.setUniforms();
    }

    /** The sky pattern settings (ObiParams), column major. */
    public static void params(net.minecraft.util.math.Matrix4f m) {
        PARAMS.clear();
        // despite the name, writeRowFirst puts a(row, col) at col * 4 + row: column major, as GLSL reads it.
        // It writes by index and leaves the position, so the limit is set by hand.
        m.writeRowFirst(PARAMS);
        PARAMS.position(0).limit(16);
        if (bound != null) bound.setUniforms();
    }

    private int place(String uniform) {
        return places.computeIfAbsent(uniform, u -> GL20.glGetUniformLocation(id, u));
    }

    private void setUniforms() {
        int p = place("ColorModulator");
        if (p >= 0) GL20.glUniform4f(p, MODULATOR[0], MODULATOR[1], MODULATOR[2], MODULATOR[3]);
        p = place("Sampler0");
        if (p >= 0) GL20.glUniform1i(p, 0);
        p = place("ObiParams");
        if (p >= 0 && PARAMS.limit() == 16) {
            PARAMS.rewind();
            GL20.glUniformMatrix4fv(p, false, PARAMS);
        }
    }

    public void bind() {
        if (id == 0) return;
        GL20.glUseProgram(id);
        bound = this;
        setUniforms();
    }

    public static void unbind() {
        GL20.glUseProgram(0);
        bound = null;
    }

    public void close() {
        if (id != 0) GL20.glDeleteProgram(id);
        id = 0;
    }

    // ------------------------------------------------------------------ loading

    private static String read(ResourceManager rm, String path) throws IOException {
        try (InputStream in = rm.getResource(new Identifier("minecraft", path)).getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** Minecraft's #moj_import, for the files in shaders/include. */
    private static String imports(ResourceManager rm, String s) throws IOException {
        StringBuilder out = new StringBuilder();
        for (String line : s.split("\n", -1)) {
            String t = line.trim();
            if (t.startsWith("#moj_import <") && t.endsWith(">")) out.append(read(rm, "shaders/include/" + t.substring(13, t.length() - 1))).append('\n');
            else out.append(line).append('\n');
        }
        return out.toString();
    }

    static String vertex(String s) {
        s = s.replaceFirst("#version \\d+[^\\n]*", "#version 130\n#define Position gl_Vertex.xyz\n#define Color gl_Color\n#define UV0 gl_MultiTexCoord0.xy\n"
                + "#define UV1 ivec2(gl_MultiTexCoord1.xy)\n#define UV2 ivec2(gl_MultiTexCoord2.xy)\n#define Normal gl_Normal");
        return s.replaceAll("(?m)^\\s*in\\s+\\w+\\s+(Position|Color|UV0|UV1|UV2|Normal)\\s*;.*$", "")
                .replaceAll("(?m)^\\s*uniform\\s+mat4\\s+(ModelViewMat|ProjMat)\\s*;.*$", "")
                .replace("ProjMat * ModelViewMat *", "gl_ModelViewProjectionMatrix *");
    }

    static String fragment(String s) {
        s = s.replaceFirst("#version \\d+[^\\n]*", "#version 130\n#define fragColor gl_FragColor");
        return s.replaceAll("(?m)^\\s*out\\s+vec4\\s+fragColor\\s*;.*$", "");
    }

    private static int shader(int type, String src, String what) {
        int s = GL20.glCreateShader(type);
        GL20.glShaderSource(s, src);
        GL20.glCompileShader(s);
        if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            String log = GL20.glGetShaderInfoLog(s, 4096);
            GL20.glDeleteShader(s);
            throw new IllegalStateException(what + ": " + log);
        }
        return s;
    }

    /** vertex and fragment: file names in assets/minecraft/shaders/core without ending; null source = built in. */
    public static Prog load(ResourceManager rm, String name, String vertex, String fragment, String vertexSrc, String fragmentSrc) throws IOException {
        String v = vertex(vertexSrc != null ? vertexSrc : imports(rm, read(rm, "shaders/core/" + vertex + ".vsh")));
        String f = fragment(fragmentSrc != null ? fragmentSrc : imports(rm, read(rm, "shaders/core/" + fragment + ".fsh")));
        int vs = shader(GL20.GL_VERTEX_SHADER, v, name + ".vsh");
        int fs;
        try {
            fs = shader(GL20.GL_FRAGMENT_SHADER, f, name + ".fsh");
        } catch (RuntimeException e) {
            GL20.glDeleteShader(vs);
            throw e;
        }
        int p = GL20.glCreateProgram();
        GL20.glAttachShader(p, vs);
        GL20.glAttachShader(p, fs);
        GL20.glLinkProgram(p);
        GL20.glDeleteShader(vs);
        GL20.glDeleteShader(fs);
        if (GL20.glGetProgrami(p, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
            String log = GL20.glGetProgramInfoLog(p, 4096);
            GL20.glDeleteProgram(p);
            throw new IllegalStateException(name + ": " + log);
        }
        return new Prog(name, p);
    }
}
