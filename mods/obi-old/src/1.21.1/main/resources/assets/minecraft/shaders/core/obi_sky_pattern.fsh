#version 330

#moj_import <obi_sky_patterns.glsl>

// SkyDome.drawPattern puts the settings into the free places of Minecraft's own uniform block:
// TextureMat[0] = main color + pattern number, [1] = second color + density, [2] = time, strength.
// 1.21.5: plain uniforms; the settings come as ObiParams (same layout as TextureMat in newer versions)
uniform vec4 ColorModulator;
uniform mat4 ObiParams;
#define TextureMat ObiParams

in vec3 vDir;

out vec4 fragColor;

void main() {
    vec4 c = sky_pattern_rgba(int(TextureMat[0].w + 0.5), normalize(vDir), TextureMat[2].x, TextureMat[1].w, TextureMat[0].rgb, TextureMat[1].rgb, TextureMat[2].y);
    c.a *= ColorModulator.a;
    if (c.a <= 0.002) discard;
    fragColor = vec4(c.rgb * ColorModulator.rgb, c.a);
}
