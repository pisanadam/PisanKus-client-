#version 330
//@INPUTS

uniform sampler2D InSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

void main() {
    fragColor = vec4(texture(InSampler, texCoord).rgb, 1.0);
}
