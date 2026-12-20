#version 150

// Sandevistan screen grade: green world tint, RGB split toward the edges,
// a short motion smear (blend with last frame) and a dark vignette.
uniform sampler2D DiffuseSampler;
uniform sampler2D PrevSampler;
uniform float Intensity;

in vec2 texCoord;
in vec2 oneTexel;

out vec4 fragColor;

void main() {
    vec2 c = texCoord - vec2(0.5);
    float d = length(c);
    vec2 dir = c / max(d, 0.0001);

    vec3 orig = texture(DiffuseSampler, texCoord).rgb;

    float ab = Intensity * 0.007 * (0.25 + d * 2.0);
    vec3 col = vec3(
        texture(DiffuseSampler, texCoord + dir * ab).r,
        orig.g,
        texture(DiffuseSampler, texCoord - dir * ab).b);

    // green / teal grade with a bit more contrast
    float l = dot(col, vec3(0.299, 0.587, 0.114));
    vec3 tint = vec3(l * 0.62, l * 1.08 + 0.03, l * 0.86);
    col = mix(col, tint, 0.55);
    col = (col - 0.5) * 1.12 + 0.5;

    // motion smear from the previous frame
    vec3 prev = texture(PrevSampler, texCoord).rgb;
    col = mix(col, prev, 0.28 * Intensity);

    // vignette
    col *= 1.0 - Intensity * 0.5 * smoothstep(0.3, 0.85, d);

    fragColor = vec4(mix(orig, clamp(col, 0.0, 1.0), Intensity), 1.0);
}
