#version 330
#extension GL_ARB_separate_shader_objects : require

#include <obi:sky_patterns.glsl>

// SkyDome.drawPattern puts the settings into the free places of Minecraft's own uniform block:
// TextureMat[0] = main color + pattern number, [1] = second color + density, [2] = time, strength.
layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    mat4 TextureMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
};

layout(location = 0) in vec3 vDir;

layout(location = 0) out vec4 fragColor;

void main() {
    vec4 c = sky_pattern_rgba(int(TextureMat[0].w + 0.5), normalize(vDir), TextureMat[2].x, TextureMat[1].w, TextureMat[0].rgb, TextureMat[1].rgb, TextureMat[2].y);
    c.a *= ColorModulator.a;
    if (c.a <= 0.002) discard;
    fragColor = vec4(c.rgb * ColorModulator.rgb, c.a);
}
