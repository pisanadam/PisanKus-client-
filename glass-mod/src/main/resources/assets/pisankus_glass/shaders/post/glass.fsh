#version 330
//@INPUTS

uniform sampler2D MainSampler;
uniform sampler2D SoftSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 MainSize;
    vec2 SoftSize;
};

layout(std140) uniform GlassFrame {
    vec4 Screen;   // width, height, seconds, shape count
    vec4 Clip;     // x0, y0, x1, y1 of the scrolling area
    vec4 Pointer;  // mouse x, mouse y, pixels per design unit, clip fade in pixels
    vec4 Look;     // blur radius, refraction, dimming outside the glass, 1 when the picture is stored top-down
    vec4 Accent;   // rgb
    vec4 Shapes[512];
};

// A shape takes four entries:
//   0: x, y, width, height in window pixels from the top left
//   1: corner radius, kind, hover, clipped to the scrolling area
//   2: colour
//   3: opacity, and three values whose meaning depends on the kind
const int GLASS = 0;       // refracts the world: shadow, clearness
const int CARD = 1;        // a sheet lying on the glass: rim strength
const int FILL = 2;        // glossy coloured glass: gloss
const int KNOB = 3;        // a drop: how much it is pressed into clear glass
const int WELL = 4;        // a groove
const int SHADES = 5;      // saturation and brightness of one hue: hue
const int HUES = 6;
const int OPACITIES = 7;
const int SWATCH = 8;

const vec2 LIGHT = vec2(-0.53, -0.848);

float roundedBox(vec2 p, vec2 halfSize, float radius) {
    vec2 q = abs(p) - halfSize + radius;
    // Corners shorter than a full half circle get the continuous curvature Apple uses.
    if (q.x > 0.0 && q.y > 0.0) {
        float bend = radius < min(halfSize.x, halfSize.y) - 0.75 ? 2.45 : 2.0;
        return pow(pow(q.x, bend) + pow(q.y, bend), 1.0 / bend) - radius;
    }
    return max(q.x, q.y) - radius;
}

vec2 outward(vec2 p, vec2 halfSize, float radius) {
    vec2 q = abs(p) - halfSize + radius;
    vec2 n = (q.x > 0.0 && q.y > 0.0) ? normalize(q) : (q.x > q.y ? vec2(1.0, 0.0) : vec2(0.0, 1.0));
    return n * vec2(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0);
}

vec2 toUv(vec2 px) {
    vec2 uv = clamp(px / OutSize, vec2(0.001), vec2(0.999));
    return vec2(uv.x, Look.w > 0.5 ? uv.y : 1.0 - uv.y);
}

vec3 hsv(vec3 c) {
    vec3 p = abs(fract(c.xxx + vec3(1.0, 2.0 / 3.0, 1.0 / 3.0)) * 6.0 - 3.0);
    return c.z * mix(vec3(1.0), clamp(p - 1.0, 0.0, 1.0), c.y);
}

float grey(vec3 c) {
    return dot(c, vec3(0.2126, 0.7152, 0.0722));
}

// Light caught by the edge: strong where the edge faces the light, and again on the far side.
float rim(vec2 n, float d, float width) {
    float band = smoothstep(-width - 1.0, -width * 0.35, d) * (1.0 - smoothstep(-0.6, 0.6, d));
    float facing = dot(n, LIGHT);
    return band * (0.16 + 0.95 * pow(max(facing, 0.0), 1.6) + 0.55 * pow(max(-facing, 0.0), 2.4));
}

vec3 checker(vec2 px, float size) {
    vec2 cell = floor(px / size);
    return vec3(mod(cell.x + cell.y, 2.0) < 0.5 ? 0.82 : 0.55);
}

vec3 glass(vec2 px, vec2 n, float d, vec2 halfSize, vec4 tint, float clearness) {
    float unit = Pointer.z;
    float bezel = min(22.0 * unit, min(halfSize.x, halfSize.y) * 0.8);
    float inside = clamp(-d / bezel, 0.0, 1.0);
    // The surface follows a squircle, so light bends hardest right at the edge and not at all in the middle.
    float x = 1.0 - inside;
    float x3 = x * x * x;
    float slope = x3 / pow(max(1.0 - x3 * x, 0.02), 0.75);
    float incoming = atan(slope);
    float bend = tan(incoming - asin(sin(incoming) / 1.5));
    vec2 shift = -n * bend * bezel * 1.15 * Look.y;

    vec3 clear = vec3(
        texture(MainSampler, toUv(px + shift * 0.93)).r,
        texture(MainSampler, toUv(px + shift)).g,
        texture(MainSampler, toUv(px + shift * 1.07)).b);
    vec3 soft = texture(SoftSampler, toUv(px + shift * 0.8)).rgb;

    float edge = smoothstep(0.35, 1.0, x);
    vec3 c = mix(soft, clear, clamp(edge * 0.75 + clearness, 0.0, 1.0));
    // Glass keeps the colour of what is behind it but not its glare, so white text stays readable.
    c = max(mix(vec3(grey(c)), c, 1.55), 0.0);
    c /= 1.0 + 0.55 * grey(c);
    c = mix(c, tint.rgb, tint.a * (1.0 - 0.45 * edge));
    c += vec3(0.05) * (1.0 - smoothstep(-halfSize.y, halfSize.y * 0.2, px.y));
    return c;
}

void main() {
    vec2 px = vec2(texCoord.x, Look.w > 0.5 ? texCoord.y : 1.0 - texCoord.y) * OutSize;
    vec3 color = texture(MainSampler, texCoord).rgb * (1.0 - Look.z);
    float unit = Pointer.z;

    float visible = smoothstep(Clip.y - 0.5, Clip.y + max(Pointer.w, 0.5), px.y)
        * (1.0 - smoothstep(Clip.w - max(Pointer.w, 0.5), Clip.w + 0.5, px.y))
        * step(Clip.x, px.x) * step(px.x, Clip.z);

    int count = min(int(Screen.w + 0.5), 128);
    for (int i = 0; i < count; i++) {
        vec4 box = Shapes[i * 4];
        vec4 form = Shapes[i * 4 + 1];
        vec4 extra = Shapes[i * 4 + 3];
        int kind = int(form.y + 0.5);
        vec2 halfSize = box.zw * 0.5;
        vec2 p = px - box.xy - halfSize;
        float margin = kind == GLASS ? 46.0 * unit * extra.y + 2.0 : (kind == KNOB ? 7.0 * unit : 2.0);
        if (abs(p.x) > halfSize.x + margin || abs(p.y) > halfSize.y + margin) continue;

        float opacity = extra.x * (form.w > 0.5 ? visible : 1.0);
        if (opacity <= 0.002) continue;

        vec4 tint = Shapes[i * 4 + 2];
        float radius = min(form.x, min(halfSize.x, halfSize.y));
        float d = roundedBox(p, halfSize, radius);
        vec2 n = outward(p, halfSize, radius);
        float cover = clamp(0.5 - d, 0.0, 1.0) * opacity;

        if (kind == GLASS) {
            if (extra.y > 0.0 && d > -1.0) {
                float below = roundedBox(p - vec2(0.0, 9.0 * unit), halfSize, radius);
                float near = roundedBox(p - vec2(0.0, 1.5 * unit), halfSize, radius);
                float shade = 0.42 * exp(-max(below, 0.0) / (15.0 * unit)) + 0.18 * exp(-max(near, 0.0) / (2.5 * unit));
                // Gone where drawing stops, or the shadow would end in a line.
                shade *= 1.0 - smoothstep(margin * 0.3, margin, d);
                color *= 1.0 - shade * extra.y * opacity * clamp(d + 0.5, 0.0, 1.0);
            }
            if (cover > 0.0) {
                vec3 c = glass(px, n, d, halfSize, tint, extra.z);
                c += vec3(1.0, 1.0, 1.0) * rim(n, d, 1.5 * unit) * 0.62;
                c += vec3(1.0) * 0.05 * smoothstep(-16.0 * unit, 0.0, d) * max(dot(n, LIGHT), 0.0);
                color = mix(color, c, cover);
            }
        } else if (kind == CARD) {
            vec3 c = mix(color, tint.rgb, tint.a);
            float light = exp(-dot(px - Pointer.xy, px - Pointer.xy) / (5200.0 * unit * unit)) * form.z;
            c += (vec3(0.05) + tint.rgb * 0.10) * light + vec3(0.02) * form.z;
            c += vec3(1.0) * rim(n, d, 1.0 * unit) * extra.y;
            color = mix(color, c, cover);
        } else if (kind == FILL) {
            float up = 1.0 - (p.y + halfSize.y) / box.w;
            vec3 c = mix(color, tint.rgb, tint.a);
            c *= 1.0 + 0.16 * extra.y * (up - 0.45);
            float light = exp(-dot(px - Pointer.xy, px - Pointer.xy) / (2600.0 * unit * unit)) * form.z;
            c += vec3(0.16) * light;
            c += vec3(1.0) * rim(n, d, 1.0 * unit) * 0.42 * extra.y;
            color = mix(color, c, cover);
        } else if (kind == KNOB) {
            float below = roundedBox(p - vec2(0.0, 1.5 * unit), halfSize, radius);
            color *= 1.0 - 0.30 * exp(-max(below, 0.0) / (2.2 * unit)) * opacity * clamp(d + 0.5, 0.0, 1.0);
            vec3 drop = color * 1.18 + 0.16 + 0.35 * smoothstep(-5.0 * unit, 0.0, d);
            vec3 c = mix(vec3(0.985) - 0.05 * smoothstep(-halfSize.y, halfSize.y, p.y), drop, extra.y);
            c += vec3(1.0) * rim(n, d, 1.2 * unit) * 0.8 * extra.y;
            color = mix(color, c, cover);
        } else if (kind == WELL) {
            vec3 c = mix(color, tint.rgb, tint.a);
            c *= 1.0 - 0.22 * smoothstep(-4.0 * unit, 0.0, d) * max(dot(n, LIGHT), 0.0);
            c += vec3(1.0) * rim(-n, d, 0.8 * unit) * 0.20;
            c += vec3(0.05) * form.z;
            color = mix(color, c, cover);
        } else {
            vec2 at = clamp((px - box.xy) / box.zw, 0.0, 1.0);
            vec3 c = tint.rgb;
            if (kind == SHADES) c = hsv(vec3(extra.y, at.x, 1.0 - at.y));
            if (kind == HUES) c = hsv(vec3(at.x, 1.0, 1.0));
            if (kind == OPACITIES) c = mix(checker(px - box.xy, 4.0 * unit), tint.rgb, at.x);
            if (kind == SWATCH) c = mix(checker(px - box.xy, 4.0 * unit), tint.rgb, tint.a);
            c += vec3(1.0) * rim(n, d, 1.0 * unit) * 0.5;
            color = mix(color, c, cover);
        }
    }
    // A touch of noise hides the banding of wide, dark gradients.
    float noise = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) - 0.5;
    fragColor = vec4(color + noise / 255.0, 1.0);
}
