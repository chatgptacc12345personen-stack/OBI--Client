#version 330

uniform sampler2D Sampler0;

in vec4 vColor;
in vec2 vUv;
in vec2 vLocal;
flat in vec2 vHalf;
flat in vec3 vP;
flat in float vRadius;

out vec4 fragColor;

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
