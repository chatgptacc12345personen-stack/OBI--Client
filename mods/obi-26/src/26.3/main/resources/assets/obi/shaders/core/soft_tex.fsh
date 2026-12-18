#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D Sampler0;

layout(location = 0) in vec4 vColor;
layout(location = 1) in vec2 vUv;
layout(location = 2) in vec2 vLocal;
layout(location = 3) flat in vec2 vHalf;
layout(location = 4) flat in vec3 vP;
layout(location = 5) flat in float vRadius;

layout(location = 0) out vec4 fragColor;

float box(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

void main() {
    vec4 c = texture(Sampler0, vUv) * vColor;
    if (vRadius > 0.5) {
        float d = box(vLocal, vHalf, min(vRadius, min(vHalf.x, vHalf.y)));
        c.a *= clamp(0.5 - d / max(0.7, fwidth(d)), 0.0, 1.0);
    }
    if (c.a <= 0.0) discard;
    fragColor = c;
}
