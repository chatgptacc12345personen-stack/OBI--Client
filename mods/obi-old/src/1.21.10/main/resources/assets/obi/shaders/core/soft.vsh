#version 330

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
    float LineWidth;
};
layout(std140) uniform Projection {
    mat4 ProjMat;
};

in vec3 Position;   // z: corner radius px (or time)
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;       // place inside the shape, half pixels from its middle
in ivec2 UV2;       // size of the shape, pixels
in vec3 Normal;     // x: softness px / 127, y: ring width px / 127, z: design number / 127

out vec4 vColor;
out vec2 vUv;
out vec2 vLocal;
flat out vec2 vHalf;
flat out vec3 vP;
flat out float vRadius;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position.xy, 0.0, 1.0);
    vColor = Color;
    vUv = UV0;
    vLocal = vec2(UV1) * 0.5;
    vHalf = vec2(UV2) * 0.5;
    vP = Normal * 127.0;
    vRadius = Position.z;
}
