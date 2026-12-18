#version 330
#extension GL_ARB_separate_shader_objects : require

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    mat4 TextureMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
};
layout(std140) uniform Projection {
    mat4 ProjMat;
};

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV1;       // place inside the shape, half pixels from its middle
layout(location = 4) in ivec2 UV2;       // size of the shape, pixels
layout(location = 5) in vec3 Normal;     // x: softness px / 127, y: ring width px / 127, z: design number / 127
layout(location = 6) in float LineWidth; // corner radius px (or time)

layout(location = 0) out vec4 vColor;
layout(location = 1) out vec2 vUv;
layout(location = 2) out vec2 vLocal;
layout(location = 3) flat out vec2 vHalf;
layout(location = 4) flat out vec3 vP;
layout(location = 5) flat out float vRadius;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vColor = Color;
    vUv = UV0;
    vLocal = vec2(UV1) * 0.5;
    vHalf = vec2(UV2) * 0.5;
    vP = Normal * 127.0;
    vRadius = LineWidth;
}
