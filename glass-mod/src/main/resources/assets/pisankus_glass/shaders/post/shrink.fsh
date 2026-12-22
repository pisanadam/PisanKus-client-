#version 330
//@INPUTS

uniform sampler2D InSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

// Averages every covered pixel of the big picture, so a moving world does not shimmer behind the glass.
void main() {
    vec2 texel = 1.0 / OutSize;
    vec3 sum = vec3(0.0);
    for (int y = 0; y < 3; y++) {
        for (int x = 0; x < 3; x++) {
            sum += texture(InSampler, texCoord + (vec2(x, y) - 1.0) / 3.0 * texel).rgb;
        }
    }
    fragColor = vec4(sum / 9.0, 1.0);
}
