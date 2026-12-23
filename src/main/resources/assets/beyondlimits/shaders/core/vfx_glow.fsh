#version 150

in vec4 vertexColor;

out vec4 fragColor;

void main() {
    // Additive pass: retain the authored hue and gently lift high-energy colors.
    // The blend state supplies the luminous accumulation; this shader avoids
    // using camera-relative world coordinates as a false local-space radius.
    float luminance = dot(vertexColor.rgb, vec3(0.2126, 0.7152, 0.0722));
    float energyLift = 1.0 + 0.16 * smoothstep(0.25, 0.95, luminance);
    vec3 emissiveColor = min(vertexColor.rgb * energyLift, vec3(1.0));
    fragColor = vec4(emissiveColor, vertexColor.a);
}
