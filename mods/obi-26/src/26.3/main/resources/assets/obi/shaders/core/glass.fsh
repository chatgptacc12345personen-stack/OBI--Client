#version 330
#extension GL_ARB_separate_shader_objects : require

// One pane of thick violet glass: the world behind it (Sampler0, soft and half size), bent like by a lens
// near the edge with a fine colour fringe, tinted, with light on the rim. Drawn with soft.vsh.
uniform sampler2D Sampler0;

layout(location = 0) in vec4 vColor;       // tint (its strength is below), alpha = how visible the pane is
layout(location = 1) in vec2 vUv;          // size of the screen in pixels
layout(location = 2) in vec2 vLocal;
layout(location = 3) flat in vec2 vHalf;
layout(location = 4) flat in vec3 vP;      // x: width of the bent rim in pixels, y: screen pixels per Kit pixel * 32
layout(location = 5) flat in float vRadius;

layout(location = 0) out vec4 fragColor;

const vec3 LILAC = vec3(0.77, 0.66, 1.0);
const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);

void main() {
    float up = dFdy(vLocal.y) < 0.0 ? 1.0 : -1.0; // OpenGL counts the lines of the screen upwards, Vulkan downwards
    float r = min(vRadius, min(vHalf.x, vHalf.y));
    vec2 q = abs(vLocal) - vHalf + r, m = max(q, 0.0);
    float l = length(m), d = l + min(max(q.x, q.y), 0.0) - r;
    float a = vColor.a * clamp(0.5 - d / max(0.7, fwidth(d)), 0.0, 1.0);
    if (a <= 0.0) discard;
    vec2 n = (l > 0.0 ? m / l : q.x > q.y ? vec2(1.0, 0.0) : vec2(0.0, 1.0)) * vec2(vLocal.x < 0.0 ? -1.0 : 1.0, vLocal.y < 0.0 ? -1.0 : 1.0);

    // the edge shows what lies further inside, more and more towards the rim; red is bent most, blue least
    float t = clamp(1.0 + d / vP.x, 0.0, 1.0);
    vec2 bend = vec2(-n.x, n.y * up) * (1.0 - sqrt(max(0.0, 1.0 - t * t))) * 1.6 * vP.x;
    vec3 c = vec3(texture(Sampler0, (gl_FragCoord.xy + bend * 1.13) / vUv).r,
                  texture(Sampler0, (gl_FragCoord.xy + bend) / vUv).g,
                  texture(Sampler0, (gl_FragCoord.xy + bend * 0.87) / vUv).b);

    // turquoise, green light and deep blue get the hue of a plain day sky, which this glass turns lilac; how bright they
    // are stays. No step in it, so no edge; the plain sky itself and grass (less blue than red) stay as they are
    float most = max(max(c.r, c.g), c.b), blue = smoothstep(0.0, 0.2, (c.b - c.r) / max(most, 0.02));
    float teal = smoothstep(0.0, 0.40, (c.g - c.r) / max(most, 0.02) - 0.19); // the further from that sky, the more violet
    float red = max(c.r, (0.46 + 0.12 * teal) * most);
    c = mix(c, vec3(red, min(c.g, red + (0.19 - 0.22 * teal) * most), most), blue);

    float light = dot(c, LUMA);
    // blue and violet stay strong as in the sky; grass, earth and wood lose their colour, which would turn the tint grey
    most = max(c.r, c.g);
    float cool = smoothstep(-0.12, 0.06, (c.b - most) / max(max(most, c.b), 0.02));
    float ground = (1.0 - cool) * (1.0 - smoothstep(0.50, 0.80, light));
    c = clamp(mix(vec3(light), c, mix(1.3, 0.25, ground)), 0.0, 1.0);
    c *= mix(vec3(1.0), vec3(1.06, 0.78, 1.55), ground);
    c *= min(1.0, (0.225 + 0.25 * light) / max(light, 0.01)); // bright parts are held back: white text stays readable in front of snow
    c += vec3(0.05, 0.02, 0.11) * (1.0 - smoothstep(0.0, 0.35, light)); // dark parts become dark violet
    float down = clamp(vLocal.y / vHalf.y * 0.5 + 0.5, 0.0, 1.0);
    c = mix(c, vColor.rgb, mix(0.40, 0.52, down));

    // light on the rim, measured in Kit pixels from the edge
    float k = vP.y / 32.0, e = max(0.0, -d / k);
    float side = dot(n, vec2(-0.64, -0.77)), lit = max(side, 0.0), dim = max(-side, 0.0);
    c = mix(c, vec3(1.0), exp(-e / 17.0) * (0.24 * lit + 0.13 * dim));
    c = mix(c, LILAC, 0.24 * clamp((10.0 - e) * k + 0.5, 0.0, 1.0));
    c = mix(c, LILAC, 0.16 * clamp(1.0 - abs(e - 9.5) * k, 0.0, 1.0));
    c = mix(c, vec3(0.89, 0.82, 1.0), 0.42 * clamp((1.5 - e) * k + 0.5, 0.0, 1.0));
    c = mix(c, vec3(1.0), (1.0 - smoothstep(1.0, 4.5, e)) * (0.95 * lit + 0.55 * dim));

    c += (fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453) - 0.5) / 255.0;
    fragColor = vec4(c, a);
}
