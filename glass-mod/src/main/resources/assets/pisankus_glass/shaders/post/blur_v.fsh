#version 330
//@INPUTS

uniform sampler2D InSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform GlassFrame {
    vec4 Screen;   // width, height, seconds, shape count
    vec4 Clip;     // x0, y0, x1, y1 of the scrolling area
    vec4 Pointer;  // mouse x, mouse y, pixels per design unit, clip fade in pixels
    vec4 Look;     // blur radius, refraction, dimming outside the glass, 1 when the picture is stored top-down
    vec4 Accent;   // rgb
    vec4 Shapes[512];
};

// One half of a separable gaussian. The radius is given in window pixels.
void main() {
    vec2 direction = vec2(0.0, 1.0);
    float sigma = max(dot(Look.xx / Screen.xy * InSize, direction), 0.35);
    vec2 texel = direction / InSize;
    vec3 sum = texture(InSampler, texCoord).rgb;
    float weight = 1.0;
    float reach = ceil(sigma * 2.5);
    for (float i = 1.0; i <= reach; i += 1.0) {
        float w = exp(-0.5 * i * i / (sigma * sigma));
        sum += (texture(InSampler, texCoord + texel * i).rgb + texture(InSampler, texCoord - texel * i).rgb) * w;
        weight += 2.0 * w;
    }
    fragColor = vec4(sum / weight, 1.0);
}
