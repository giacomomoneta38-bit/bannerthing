#version 150

// Eternal Night: the world bends a little, colours drain to violet, edges split and darken.
uniform sampler2D DiffuseSampler;
uniform float Intensity;
uniform float Phase;

in vec2 texCoord;
in vec2 oneTexel;

out vec4 fragColor;

void main() {
    vec2 c = texCoord - vec2(0.5);
    float d = length(c);
    vec2 dir = c / max(d, 0.0001);

    // slow heat-haze warp, stronger toward the edges
    vec2 warp = vec2(sin(texCoord.y * 18.0 + Phase * 2.1), cos(texCoord.x * 14.0 + Phase * 1.7)) * 0.004 * Intensity * (0.3 + d * 1.6);
    // a gentle pull toward the centre, like light bending around something heavy
    vec2 uv = texCoord + warp - c * 0.025 * Intensity * sin(Phase * 0.8);

    vec3 orig = texture(DiffuseSampler, texCoord).rgb;
    float ab = Intensity * 0.006 * (0.3 + d * 2.0);
    vec3 col = vec3(texture(DiffuseSampler, uv + dir * ab).r,
                    texture(DiffuseSampler, uv).g,
                    texture(DiffuseSampler, uv - dir * ab).b);

    float l = dot(col, vec3(0.299, 0.587, 0.114));
    vec3 violet = vec3(l * 0.82 + 0.02, l * 0.55, l * 1.15 + 0.03);
    col = mix(col, violet, 0.6);
    col *= 0.85;
    col *= 1.0 - 0.75 * smoothstep(0.25, 0.8, d);

    fragColor = vec4(mix(orig, clamp(col, 0.0, 1.0), Intensity), 1.0);
}
