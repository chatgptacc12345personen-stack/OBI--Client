#version 330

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

float cover() {
    float r = min(vRadius, min(vHalf.x, vHalf.y));
    float d = box(vLocal, vHalf, r);
    float a;
    if (vP.x > 0.5) {
        a = 1.0 - smoothstep(-vP.x, vP.x, d);
        a *= a;
    } else {
        float fw = max(0.7, fwidth(d));
        a = clamp(0.5 - d / fw, 0.0, 1.0);
        if (vP.y > 0.5) a *= clamp(0.5 + (d + vP.y) / fw, 0.0, 1.0);
    }
    return a;
}

void main() {
    float a = vColor.a * cover();
    // a little grain against stripes in soft light
    if (vP.x > 0.5) a += (fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453) - 0.5) / 255.0 * step(0.002, a);
    if (a <= 0.0) discard;
    fragColor = vec4(vColor.rgb, a);
}
