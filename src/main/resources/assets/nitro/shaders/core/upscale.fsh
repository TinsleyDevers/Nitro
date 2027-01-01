#version 150

uniform sampler2D DiffuseSampler;
uniform vec2 InSize;

in vec2 texCoord;
out vec4 fragColor;

// Catmull-Rom, which keeps edges crisp where plain linear filtering blurs them. The sixteen texels it
// needs are read with five filtered lookups; the four corners weigh next to nothing and are left out.
void main() {
    vec2 position = texCoord * InSize;
    vec2 centre = floor(position - 0.5) + 0.5;
    vec2 f = position - centre;

    vec2 before = f * (-0.5 + f * (1.0 - 0.5 * f));
    vec2 here = 1.0 + f * f * (-2.5 + 1.5 * f);
    vec2 next = f * (0.5 + f * (2.0 - 1.5 * f));
    vec2 after = f * f * (-0.5 + 0.5 * f);
    vec2 middle = here + next;

    vec2 texel = 1.0 / InSize;
    vec2 uvBefore = (centre - 1.0) * texel;
    vec2 uvMiddle = (centre + next / middle) * texel;
    vec2 uvAfter = (centre + 2.0) * texel;

    vec4 sum = vec4(texture(DiffuseSampler, uvMiddle).rgb, 1.0) * middle.x * middle.y;
    sum += vec4(texture(DiffuseSampler, vec2(uvMiddle.x, uvBefore.y)).rgb, 1.0) * middle.x * before.y;
    sum += vec4(texture(DiffuseSampler, vec2(uvBefore.x, uvMiddle.y)).rgb, 1.0) * before.x * middle.y;
    sum += vec4(texture(DiffuseSampler, vec2(uvAfter.x, uvMiddle.y)).rgb, 1.0) * after.x * middle.y;
    sum += vec4(texture(DiffuseSampler, vec2(uvMiddle.x, uvAfter.y)).rgb, 1.0) * middle.x * after.y;

    // Without this, bright edges get a dark halo.
    ivec2 corner = ivec2(centre);
    ivec2 last = ivec2(InSize) - 1;
    vec3 a = texelFetch(DiffuseSampler, clamp(corner, ivec2(0), last), 0).rgb;
    vec3 b = texelFetch(DiffuseSampler, clamp(corner + ivec2(1, 0), ivec2(0), last), 0).rgb;
    vec3 c = texelFetch(DiffuseSampler, clamp(corner + ivec2(0, 1), ivec2(0), last), 0).rgb;
    vec3 d = texelFetch(DiffuseSampler, clamp(corner + ivec2(1, 1), ivec2(0), last), 0).rgb;
    fragColor = vec4(clamp(sum.rgb / sum.a, min(min(a, b), min(c, d)), max(max(a, b), max(c, d))), 1.0);
}
