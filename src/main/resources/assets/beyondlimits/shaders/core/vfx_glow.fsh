#version 150

in vec4 vertexColor;
in vec3 localPosition;

out vec4 fragColor;

void main() {
    // Preserve authored vertex color while adding a restrained, smooth edge lift.
    // The effect is intentionally geometry-space based; no screen-space sampling
    // or depth-buffer assumptions are made in this first shader pass.
    float radius = length(localPosition.xy);
    float edge = 1.0 - smoothstep(0.35, 1.0, radius);
    float glow = 0.82 + edge * 0.18;
    fragColor = vec4(vertexColor.rgb * glow, vertexColor.a);
}
