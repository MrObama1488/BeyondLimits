#version 150

uniform sampler2D Sampler0;

in vec2 texCoord;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
    vec4 mask = texture(Sampler0, texCoord);
    float alpha = mask.a * vertexColor.a;
    vec3 emissive = mask.rgb * vertexColor.rgb;
    fragColor = vec4(emissive, alpha);
}
