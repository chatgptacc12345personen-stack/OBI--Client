#version 330
#extension GL_ARB_separate_shader_objects : require

// The living light of each OBI design over its picture: 0 Amethyst (northern lights, rising sparks),
// 1 Dunes (sun shafts, drifting sand), 2 Alpine (snow, mist), 3 Golden Hour (sun rays, fireflies),
// 4 Ocean (light from above, bubbles), 5 Obsidian (embers, lava glow), 6 plain motes.

layout(location = 0) in vec4 vColor;
layout(location = 1) in vec2 vUv;
layout(location = 2) in vec2 vLocal;
layout(location = 3) flat in vec2 vHalf;
layout(location = 4) flat in vec3 vP;
layout(location = 5) flat in float vRadius; // time in seconds

layout(location = 0) out vec4 fragColor;

float h1(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

vec2 h2(vec2 p) {
    float n = h1(p);
    return vec2(n, h1(p + n + 7.1));
}

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(h1(i), h1(i + vec2(1, 0)), f.x), mix(h1(i + vec2(0, 1)), h1(i + vec2(1, 1)), f.x), f.y);
}

float fbm(vec2 p) {
    float a = 0.5, s = 0.0;
    for (int i = 0; i < 4; i++) {
        s += a * noise(p);
        p = p * 2.03 + 17.0;
        a *= 0.5;
    }
    return s;
}

// soft dots on a moving grid: cells per screen height, movement, dot size
float dots(vec2 p, float cells, vec2 move, float size, float t) {
    p = p * cells - move * t;
    vec2 id = floor(p), f = fract(p);
    float r = h1(id + 3.3);
    if (r < 0.35) return 0.0;
    vec2 o = 0.25 + 0.5 * h2(id) + 0.12 * vec2(sin(t * 0.7 + r * 30.0), cos(t * 0.6 + r * 20.0));
    float tw = 0.45 + 0.55 * sin(t * (0.8 + r * 2.2) + r * 40.0);
    float d = length(f - o) / (size * cells * 0.11 * (0.5 + r));
    return (exp(-d * d * 5.0) + 0.18 * exp(-d * d * 0.6)) * max(0.0, tw);
}

float bubble(vec2 p, float cells, float speed, float t) {
    p = p * cells + vec2(0.0, speed * t);
    vec2 id = floor(p), f = fract(p);
    float r = h1(id + 1.7);
    if (r < 0.6) return 0.0;
    float rad = 0.05 + 0.10 * h1(id + 5.0);
    vec2 q = f - (0.3 + 0.4 * h2(id)) - vec2(sin(t * 1.1 + r * 30.0) * 0.1, 0.0);
    float d = length(q);
    float rim = smoothstep(0.03, 0.0, abs(d - rad)) * 0.6;
    float hi = exp(-dot(q + rad * 0.4, q + rad * 0.4) * 900.0);
    return rim + hi + 0.12 * smoothstep(rad, 0.0, d);
}

void main() {
    float t = vRadius, as = vHalf.x / vHalf.y;
    vec2 uv = vUv, p = vec2(uv.x * as, uv.y);
    int id = int(vP.z + 0.5);
    vec3 col = vec3(0.0);
    if (id == 0) {
        for (int k = 0; k < 3; k++) {
            float fk = float(k);
            float n = fbm(vec2(p.x * (1.1 + fk * 0.35) + fk * 9.0 + t * 0.035, t * 0.05 + fk * 4.0));
            float edge = 0.16 + 0.10 * fk + 0.34 * n;
            float d = edge - uv.y;
            float ray = 0.35 + 0.65 * noise(vec2(p.x * 22.0 + n * 14.0, t * 0.35 + fk));
            float i = smoothstep(-0.05, 0.02, d) * exp(-max(d, 0.0) * 5.5) * ray;
            col += i * mix(vec3(0.62, 0.30, 1.0), vec3(0.28, 0.62, 1.0), fk * 0.5) * (0.46 - fk * 0.1);
        }
        float s = dots(p, 9.0, vec2(0.05, -0.35), 0.06, t) + dots(p + 3.0, 16.0, vec2(-0.06, -0.5), 0.04, t) * 0.7;
        col += s * vec3(0.92, 0.82, 1.0) * smoothstep(0.05, 0.5, uv.y);
    } else if (id == 1) {
        vec2 o = vec2(0.95 * as, 0.28), v = p - o;
        float ang = atan(v.y, -v.x);
        float rays = fbm(vec2(ang * 7.0, t * 0.08)) * fbm(vec2(ang * 15.0 + 4.0, t * 0.11)) * 2.2;
        col += vec3(1.0, 0.70, 0.36) * rays * exp(-length(v) * 1.15) * 0.75;
        float dust = fbm(vec2(p.x * 2.4 - t * 0.16, p.y * 5.0 + sin(t * 0.1)));
        col += vec3(1.0, 0.76, 0.48) * smoothstep(0.48, 0.85, dust) * 0.20 * smoothstep(0.2, 0.9, uv.y);
        col += vec3(1.0, 0.86, 0.62) * (dots(p, 11.0, vec2(0.9, 0.08), 0.05, t) + dots(p + 5.0, 19.0, vec2(1.5, 0.12), 0.035, t) * 0.7) * 0.8;
    } else if (id == 2) {
        float s = 0.0;
        for (int k = 0; k < 4; k++) {
            float fk = float(k);
            s += dots(p + fk * 7.7, 6.0 + fk * 5.0, vec2(0.25 + 0.12 * fk, 0.9 + 0.35 * fk), 0.11 - fk * 0.02, t) * (1.0 - fk * 0.17);
        }
        col += vec3(0.95, 0.98, 1.0) * s * 0.95;
        float mist = fbm(vec2(p.x * 1.6 - t * 0.04, p.y * 3.0));
        col += vec3(0.80, 0.88, 1.0) * smoothstep(0.40, 0.85, mist) * 0.26 * smoothstep(0.35, 1.0, uv.y);
    } else if (id == 3) {
        vec2 o = vec2(0.19 * as, 0.30), v = p - o;
        float ang = atan(v.y, v.x);
        float rays = fbm(vec2(ang * 5.0 + t * 0.03, t * 0.06)) * fbm(vec2(ang * 13.0 - t * 0.02, 3.0)) * 2.4;
        col += vec3(1.0, 0.72, 0.34) * (rays * exp(-length(v) * 1.0) * 0.85 + exp(-dot(v, v) * 26.0) * (0.20 + 0.05 * sin(t * 0.9)));
        col += vec3(1.0, 0.84, 0.42) * (dots(p, 7.0, vec2(0.12, -0.12), 0.08, t) + dots(p + 2.0, 13.0, vec2(-0.14, -0.2), 0.05, t) * 0.8) * smoothstep(0.25, 0.65, uv.y) * 1.1;
    } else if (id == 4) {
        float x = p.x + uv.y * 0.28;
        float rays = fbm(vec2(x * 3.2 + t * 0.07, t * 0.10)) * fbm(vec2(x * 8.0 - t * 0.09, t * 0.07 + 9.0)) * 3.0;
        col += vec3(0.42, 0.80, 1.0) * rays * exp(-uv.y * 1.9) * 0.62;
        vec2 c = p * 7.0;
        float ca = pow(1.0 - abs(noise(c + t * 0.35) - noise(c * 1.3 - t * 0.28)), 9.0);
        col += vec3(0.55, 0.92, 1.0) * ca * 0.13 * smoothstep(0.55, 1.0, uv.y);
        col += vec3(0.80, 0.96, 1.0) * (bubble(p, 6.0, 0.55, t) * 0.75 + bubble(p + 4.0, 11.0, 0.8, t) * 0.55);
        col += vec3(0.5, 1.0, 0.95) * dots(p, 10.0, vec2(0.08, -0.1), 0.04, t) * 0.5;
    } else if (id == 5) {
        float g = fbm(vec2(p.x * 2.0, p.y * 2.0 - t * 0.12));
        col += vec3(1.0, 0.42, 0.12) * smoothstep(0.45, 1.05, uv.y) * (0.10 + 0.26 * g) * (0.9 + 0.1 * sin(t * 1.3)) * (1.2 - uv.x * 0.6);
        float e = dots(p, 8.0, vec2(0.15, -0.9), 0.06, t) + dots(p + 6.0, 14.0, vec2(-0.2, -1.4), 0.045, t) * 0.9 + dots(p + 2.0, 22.0, vec2(0.3, -1.9), 0.03, t) * 0.6;
        col += mix(vec3(1.0, 0.75, 0.30), vec3(1.0, 0.32, 0.10), 1.0 - uv.y) * e * smoothstep(-0.1, 0.6, uv.y) * 1.2;
    } else {
        col += vColor.rgb * (dots(p, 8.0, vec2(0.06, -0.2), 0.06, t) + dots(p + 4.0, 15.0, vec2(-0.06, -0.3), 0.04, t) * 0.7);
    }
    col *= vColor.a;
    float a = clamp(max(col.r, max(col.g, col.b)), 0.0, 1.0);
    a = clamp(a + (h1(gl_FragCoord.xy) - 0.5) / 255.0, 0.0, 1.0);
    if (a <= 0.003) discard;
    fragColor = vec4(min(col / max(a, 0.001), 1.0), a);
}
