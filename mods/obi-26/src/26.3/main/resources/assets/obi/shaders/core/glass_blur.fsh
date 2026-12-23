#version 330
#extension GL_ARB_separate_shader_objects : require

// A soft copy of the picture behind the glass, one direction at a time (the vertical pass has VERTICAL).
// The target is half as wide and high, so steps of two screen pixels with linear filtering miss nothing.
uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

const float SOFT = 2.5; // screen pixels at 1080p

void main() {
    vec2 size = vec2(textureSize(InSampler, 0));
#ifdef VERTICAL
    float high = size.y * 2.0; // reads the half size picture
    vec2 step1 = vec2(0.0, 1.0 / size.y);
#else
    float high = size.y;
    vec2 step1 = vec2(2.0 / size.x, 0.0);
#endif
    float s = SOFT * high / 1080.0 * 0.5;
    int n = clamp(int(ceil(s * 2.4)), 1, 8);
    vec3 c = vec3(0.0);
    float sum = 0.0;
    for (int i = -n; i <= n; i++) {
        float w = exp(-float(i * i) / (2.0 * s * s));
        c += texture(InSampler, texCoord + step1 * float(i)).rgb * w;
        sum += w;
    }
    fragColor = vec4(c / sum, 1.0);
}
