// The moving patterns of the OBI sky. One source for both sides: the game imports this file into
// core/sky_pattern.fsh, the launcher into its preview (studio/skyPattern.ts). Everything starts from the
// direction you look at, so no pattern has a seam. GLSL 330 and GLSL ES 300.
// Order of the numbers = PATTERNS in studio/skyPattern.ts and SkyPattern.TYPES in the mod.

float sp_h(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.zyx + 31.32);
    return fract((p.x + p.y) * p.z);
}
vec3 sp_h3(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.xxy + p.yxx) * p.zyx);
}
float sp_h2(vec2 p) { return sp_h(vec3(p, 7.7)); }

float sp_noise(vec3 p) {
    vec3 i = floor(p), f = fract(p);
    f = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    vec2 e = vec2(0.0, 1.0);
    return mix(
        mix(mix(sp_h(i), sp_h(i + e.yxx), f.x), mix(sp_h(i + e.xyx), sp_h(i + e.yyx), f.x), f.y),
        mix(mix(sp_h(i + e.xxy), sp_h(i + e.yxy), f.x), mix(sp_h(i + e.xyy), sp_h(i + e.yyy), f.x), f.y), f.z);
}
float sp_fbm(vec3 p) {
    float s = 0.0, a = 0.5;
    for (int i = 0; i < 4; i++) { s += a * sp_noise(p); p = p * 2.03 + 11.3; a *= 0.5; }
    return s;
}

// Cells around moving points: x = distance to the nearest point, y = distance to the border, z = number of the cell.
vec3 sp_cells(vec3 p, float t) {
    vec3 c = floor(p), f = fract(p), r1 = vec3(0.0), id = vec3(0.0);
    float d1 = 9.0, e = 9.0;
    for (int z = -1; z <= 1; z++) for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) {
        vec3 g = vec3(float(x), float(y), float(z));
        vec3 r = g + 0.5 + 0.40 * sin(t + 6.2831 * sp_h3(c + g)) - f;
        float d = dot(r, r);
        if (d < d1) { d1 = d; r1 = r; id = g; }
    }
    // second look around the cell we are in: the exact distance to its nearest wall
    for (int z = -1; z <= 1; z++) for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) {
        vec3 g = id + vec3(float(x), float(y), float(z));
        vec3 r = g + 0.5 + 0.40 * sin(t + 6.2831 * sp_h3(c + g)) - f, w = r - r1;
        float l = dot(w, w);
        if (l > 1e-5) e = min(e, dot(0.5 * (r1 + r), w) / sqrt(l));
    }
    return vec3(sqrt(d1), e, sp_h(c + id + 3.1));
}

// The sky as a flat disc: middle = straight up, shapes keep their form down to the horizon.
vec2 sp_plane(vec3 d) { return d.xz / (1.0 + max(d.y, -0.35)); }
float sp_line(float dist, float width) {
    float w = fwidth(dist) + 1e-5;
    return 1.0 - smoothstep(width - w, width + w, dist);
}

// d: direction, t: seconds (times speed), s: density, a / b: main and second color. Returns light.
vec3 sky_pattern(int id, vec3 d, float t, float s, vec3 a, vec3 b) {
    vec3 c = vec3(0.0);
    if (id == 0) { // web: soft glowing energy net
        vec3 v = sp_cells(d * 2.3 * s + vec3(0.0, t * 0.04, 0.0), t * 0.45);
        float e = v.y;
        c = a * (0.75 * exp(-e * 9.0) + 0.10 * exp(-e * 2.5)) + mix(a, b, 0.75) * 1.25 * exp(-e * e * 2600.0);
    } else if (id == 1) { // strands: long threads of light crossing each other
        vec3 q = d * 1.5 * s;
        vec3 w = vec3(sp_noise(q + t * 0.07), sp_noise(q + 9.2 - t * 0.06), sp_noise(q + 4.7 + t * 0.05)) - 0.5;
        for (int k = 0; k < 4; k++) {
            float fk = float(k);
            float n = abs(sp_noise(q * (0.9 + 0.33 * fk) + w * 1.5 + fk * 7.3 + vec3(0.0, t * 0.05, 0.0)) - 0.5);
            c += mix(a, b, fk * 0.2) * (0.30 * exp(-n * 15.0) + 0.80 * exp(-n * n * 6000.0));
        }
        c += a * 0.16;
    } else if (id == 2) { // cells: sharp neon borders
        vec3 v = sp_cells(d * 2.0 * s, t * 0.35);
        c = mix(a, b, 0.35) * sp_line(v.y, 0.016) + a * 0.55 * exp(-v.y * 15.0) + b * 0.05 * smoothstep(0.75, 0.0, v.x);
    } else if (id == 3) { // hex: honeycomb, single cells light up
        vec2 p = sp_plane(d) * 7.0 * s + vec2(t * 0.05, 0.0), r = vec2(1.0, 1.7320508), h = r * 0.5;
        vec2 u = mod(p, r) - h, v = mod(p - h, r) - h, g = dot(u, u) < dot(v, v) ? u : v;
        float k = sp_h2(floor((p - g) * 4.0 + 0.5)), e = 0.5 - max(abs(g.x), dot(abs(g), vec2(0.5, 0.8660254)));
        float on = pow(0.5 + 0.5 * sin(t * (0.5 + k) + k * 40.0), 8.0);
        c = a * (sp_line(e, 0.02) * 0.9 + 0.35 * exp(-e * 14.0)) + b * on * (0.18 + 0.5 * smoothstep(0.5, 0.0, e));
    } else if (id == 4) { // grid: endless neon ceiling
        float y = max(d.y, 0.0) + 0.06;
        vec2 p = d.xz / y * 0.9 * s + vec2(0.0, t * 0.35), g = abs(fract(p) - 0.5), w = fwidth(p) + 1e-4;
        vec2 l = 1.0 - smoothstep(0.02 + w * 0.2, 0.03 + w * 1.6, 0.5 - g);
        float far = smoothstep(0.02, 0.30, d.y);
        c = a * (max(l.x, l.y) * far + 0.28 * far * (exp(-(0.5 - g.x) * 10.0) + exp(-(0.5 - g.y) * 10.0))) + b * 0.85 * exp(-max(d.y, 0.0) * 8.0);
    } else if (id == 5) { // silk: flowing folds of cloth
        vec3 q = d * 1.3 * s;
        float n = sp_fbm(q + 1.6 * vec3(sp_fbm(q + t * 0.05), sp_fbm(q + 5.2 - t * 0.04), 0.0));
        float w = 0.5 + 0.5 * sin(n * 26.0 + t * 0.3);
        c = mix(a, b, smoothstep(0.3, 0.7, n)) * (0.12 + 0.88 * pow(w, 3.0)) + vec3(0.35) * pow(w, 24.0);
    } else if (id == 6) { // lightning: branching bolts, they glow up softly and fade (never a strobe)
        for (int k = 0; k < 5; k++) {
            float fk = float(k), slot = floor(t * 0.30 + fk * 0.21), age = fract(t * 0.30 + fk * 0.21);
            float r = sp_h(vec3(slot, fk, 2.0)) * 6.2831;
            vec3 f = vec3(cos(r), 0.0, sin(r)), side = vec3(-f.z, 0.0, f.x);
            float front = smoothstep(0.1, 0.5, dot(d, f)), x = dot(d, side) / max(0.2, dot(d, f));
            float j = (sp_fbm(vec3(d.y * 5.0 * s, slot, fk)) - 0.47) * 0.9, j2 = j + (sp_fbm(vec3(d.y * 8.0 * s + 4.0, slot, fk + 5.0)) - 0.47) * 1.3 * max(0.0, 0.75 - d.y);
            float e = abs(x - j), e2 = abs(x - j2), pulse = smoothstep(0.0, 0.10, age) * exp(-age * 2.2);
            c += front * pulse * (b * (exp(-e * e * 7000.0) + 0.6 * exp(-e2 * e2 * 16000.0)) * 2.4 + a * (0.75 * exp(-e * 18.0) + 0.35 * exp(-e2 * 28.0) + 0.06));
        }
        c += a * 0.20 * sp_fbm(d * 2.2 * s + t * 0.05);
    } else if (id == 7) { // vortex: spiral arms turning around the top of the sky
        vec2 p = sp_plane(d);
        float r = length(p) + 1e-4, an = atan(p.y, p.x), tw = an * 3.0 + log(r) * 6.0 * s - t * 0.35;
        float n = sp_fbm(vec3(p * 4.0 * s, t * 0.06)), w = 0.5 + 0.5 * sin(tw + n * 3.5);
        c = mix(a, b, smoothstep(0.75, 0.05, r)) * pow(w, 2.5) * (0.35 + 0.9 * n) + b * exp(-r * 9.0) * 1.2;
    } else if (id == 8) { // smoke: ink in water
        vec3 q = d * 1.5 * s + vec3(0.0, -t * 0.05, 0.0);
        float n1 = sp_fbm(q + t * 0.03), n2 = sp_fbm(q * 1.4 + n1 * 2.6 + 3.1), n = sp_fbm(q + n2 * 2.2);
        c = mix(a, b, smoothstep(0.35, 0.65, n2)) * smoothstep(0.30, 0.78, n) * 1.35;
    } else if (id == 9) { // rain: falling rows of signs
        float cols = floor(70.0 * s), u = (atan(d.z, d.x) / 6.2831853 + 0.5) * cols, i = floor(u);
        float v = asin(clamp(d.y, -1.0, 1.0)) / 6.2831853 * cols, row = floor(v * 1.0);
        float k = sp_h2(vec2(i, 1.0)), pos = fract(v / (14.0 + 12.0 * k) + t * (0.06 + 0.10 * k) + k * 9.0);
        vec2 g = fract(vec2(u, v));
        vec2 sub = floor(g * vec2(4.0, 5.0));
        float sign = step(0.45, sp_h(vec3(i * 4.0 + sub.x, row * 5.0 + sub.y, floor(t * (0.5 + k)))));
        sign *= step(0.08, g.x) * step(g.x, 0.86) * step(0.10, g.y);
        float tail = pow(1.0 - pos, 3.0), lead = smoothstep(0.06, 0.0, pos), top = smoothstep(1.35, 1.1, asin(clamp(d.y, -1.0, 1.0)));
        c = sign * top * (a * tail + b * lead * 1.2);
    } else if (id == 10) { // bokeh: soft floating discs of light
        for (int k = 0; k < 2; k++) {
            float fk = float(k);
            vec3 v = sp_cells(d * (3.0 + 2.2 * fk) * s + fk * 5.0 + vec3(0.0, -t * 0.05, 0.0), t * 0.2);
            float r = 0.16 + 0.26 * v.z, tw = 0.55 + 0.45 * sin(t * 0.6 + v.z * 50.0);
            c += mix(a, b, v.z) * tw * (0.42 * smoothstep(r, r - 0.07, v.x) + 0.35 * exp(-pow((v.x - r + 0.03) * 34.0, 2.0)) + 0.10 * exp(-v.x * 4.0));
        }
    } else if (id == 11) { // crystal: cut facets that catch the light
        vec3 v = sp_cells(d * 2.6 * s, 1.7), v2 = sp_cells(d * 5.4 * s + 8.0, 4.0);
        float shine = pow(0.5 + 0.5 * sin(v.z * 60.0 + t * 0.5 + dot(d, vec3(3.0, 5.0, 2.0))), 3.0);
        c = mix(a, b, v.z) * (0.16 + 0.60 * shine + 0.16 * v2.z) + b * (0.55 * sp_line(v.y, 0.008) + 0.12 * sp_line(v2.y, 0.006));
    } else if (id == 12) { // ripples: rings that run into each other
        float w = 0.0;
        for (int k = 0; k < 4; k++) {
            vec3 o = normalize(sp_h3(vec3(float(k), 4.0, 1.0)) * vec3(2.0, 0.8, 2.0) - vec3(1.0, -0.1, 1.0));
            w += sin(acos(clamp(dot(d, o), -1.0, 1.0)) * 24.0 * s - t * 0.9);
        }
        float e = abs(w) * 0.5;
        c = a * (exp(-e * 5.0) * 0.45 + exp(-e * e * 220.0) * 0.8) + b * 0.45 * pow(clamp(w * 0.25 + 0.25, 0.0, 1.0), 3.0);
    } else if (id == 13) { // mandala: kaleidoscope around the top of the sky
        vec2 p = sp_plane(d);
        float r = length(p) + 1e-4, lr = log(r) * 1.3 * s - t * 0.03, an = atan(p.y, p.x) + 0.1 * t * 0.5, seg = 6.2831853 / 12.0;
        an = abs(mod(an, seg) - seg * 0.5);
        vec2 q = (0.75 + 0.75 * abs(fract(lr) * 2.0 - 1.0)) * vec2(cos(an), sin(an));
        float l = 0.0, m = 0.0;
        for (int k = 0; k < 4; k++) {
            q = abs(q * 1.35 - vec2(0.62, 0.34 + 0.06 * sin(t * 0.2)));
            q = vec2(q.x * 0.82 - q.y * 0.57, q.x * 0.57 + q.y * 0.82);
            float e = abs(length(q) - 0.55);
            l += exp(-e * e * 500.0); m += exp(-e * 8.0);
        }
        c = a * (0.17 * m) + mix(a, b, 0.5 + 0.5 * sin(r * 5.0 - t * 0.5)) * l * 0.75;
    } else if (id == 14) { // circuit: winding tracks with running pulses
        vec2 p = sp_plane(d) * 8.0 * s, i = floor(p), f = fract(p) - 0.5;
        float k = sp_h2(i);
        if (k > 0.5) f.x = -f.x;
        vec2 q = f.x + f.y > 0.0 ? f - 0.5 : f + 0.5;
        float e = abs(length(q) - 0.5), w = atan(q.y, q.x);
        float run = pow(0.5 + 0.5 * sin(w * 2.0 + (i.x + i.y) * 1.5708 + t * 1.2), 10.0);
        float dotn = sp_h2(i + 9.0) > 0.8 ? smoothstep(0.13, 0.09, length(f)) : 0.0;
        c = a * (sp_line(e, 0.03) * 0.55 + 0.22 * exp(-e * 12.0)) + b * (run * sp_line(e, 0.045) * 1.1 + run * 0.3 * exp(-e * 10.0) + dotn * 0.8);
    } else if (id == 15) { // embers: sparks rising from the horizon
        for (int k = 0; k < 3; k++) {
            float fk = float(k), n = floor((26.0 + 16.0 * fk) * s), u = (atan(d.z, d.x) / 6.2831853 + 0.5) * n, i = floor(u);
            float v = asin(clamp(d.y, -1.0, 1.0)) / 6.2831853 * n - t * (0.16 + 0.12 * fk) - 40.0 * sp_h2(vec2(i, fk)), row = floor(v);
            vec3 r = sp_h3(vec3(i, row, fk + 2.0));
            vec2 g = vec2(fract(u), fract(v)) - 0.5 - (r.xy - 0.5) * 0.6 - vec2(0.12 * sin(t * 0.8 + r.z * 30.0), 0.0);
            g.x *= cos(asin(clamp(d.y, -1.0, 1.0)));
            float e = length(g), tw = 0.5 + 0.5 * sin(t * (1.0 + r.x * 2.0) + r.y * 40.0);
            c += step(0.35, r.z) * tw * smoothstep(1.0, 0.25, d.y) * (b * exp(-e * e * 900.0) * 1.3 + a * 0.45 * exp(-e * 13.0));
        }
        c += a * 0.35 * exp(-max(d.y, 0.0) * 5.0) * (0.6 + 0.6 * sp_fbm(vec3(d.xz * 3.0, d.y * 3.0 - t * 0.15)));
    } else if (id == 16) { // beams: pillars of light standing on the horizon
        vec2 q = normalize(d.xz + 1e-5);
        float n = sp_noise(vec3(q * 5.0 * s, t * 0.10)), m = sp_noise(vec3(q * 17.0 * s, 3.0 + t * 0.14));
        float h = 0.25 + 0.75 * sp_noise(vec3(q * 3.0 * s, 8.0 + t * 0.05));
        float beam = smoothstep(0.25, 0.85, n) * (0.35 + 1.6 * m * m) * 2.3;
        c = mix(a, b, smoothstep(0.0, 0.9, d.y / h)) * beam * exp(-max(d.y, 0.0) / h * 1.5);
    } else { // warp: light streaks shooting out from the top of the sky
        vec2 p = sp_plane(d);
        float r = length(p) + 1e-4, n = floor(90.0 * s), u = (atan(p.y, p.x) / 6.2831853 + 0.5) * n, i = floor(u);
        for (int k = 0; k < 2; k++) {
            float fk = float(k), q = sp_h2(vec2(i, 3.0 + fk)), z = fract(log(r) * 0.35 - t * (0.10 + 0.14 * q) + q * 13.0);
            float e = abs(fract(u) - 0.5) / (0.12 + 0.3 * q);
            c += mix(a, b, q) * exp(-e * e * 4.0) * pow(z, 7.0) * smoothstep(0.03, 0.25, r) * 1.5;
        }
        c += b * 0.8 * exp(-r * 12.0) + a * 0.18 * exp(-r * 2.5);
    }
    // ends softly below the horizon, like the sky itself
    return max(c, 0.0) * smoothstep(-0.30, -0.04, d.y);
}

// Light as color + cover, so a pattern shows on a dark and on a bright sky.
vec4 sky_pattern_rgba(int id, vec3 d, float t, float s, vec3 a, vec3 b, float strength) {
    vec3 c = sky_pattern(id, d, t, s, a, b) * strength;
    float m = max(c.r, max(c.g, c.b));
    c = m > 1.0 ? mix(c / m, vec3(1.0), clamp((m - 1.0) * 0.55, 0.0, 0.85)) : c; // very bright light turns white
    float k = clamp(m, 0.0, 1.0);
    return vec4(c / max(k, 0.001), k);
}
