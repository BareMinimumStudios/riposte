#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    vec2 texel = 1.0 / InSize;

    // Sample
    vec4 center = texture(InSampler, texCoord);
    vec4 up    = texture(InSampler, texCoord + vec2(0.0, 2.0 * texel.y));
    vec4 down  = texture(InSampler, texCoord + vec2(0.0, -2.0 * texel.y));
    vec4 left  = texture(InSampler, texCoord + vec2(-2.0 * texel.x, 0.0));
    vec4 right = texture(InSampler, texCoord + vec2(2.0 * texel.x, 0.0));

    // Calculate Luminance for Grayscale
    float lumaCenter = dot(center.rgb, vec3(0.299, 0.587, 0.114));
    float lumaUp     = dot(up.rgb, vec3(0.299, 0.587, 0.114));
    float lumaDown   = dot(down.rgb, vec3(0.299, 0.587, 0.114));
    float lumaLeft   = dot(left.rgb, vec3(0.299, 0.587, 0.114));
    float lumaRight  = dot(right.rgb, vec3(0.299, 0.587, 0.114));

    // Detect edges
    float edge = abs(lumaCenter - lumaUp) + abs(lumaCenter - lumaDown) +
                 abs(lumaCenter - lumaLeft) + abs(lumaCenter - lumaRight);

    // If an edge is found, draw black; otherwise, draw the grayscale pixel
    if (edge > 0.08) {
        fragColor = vec4(0.0, 0.0, 0.0, center.a);
    } else {
        fragColor = vec4(vec3(lumaCenter), center.a);
    }
}