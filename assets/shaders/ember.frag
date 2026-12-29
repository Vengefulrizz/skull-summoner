#version 300 es
precision highp float;
in vec2 vUv;
uniform float uGlow;
out vec4 outColor;
void main() {
    float r = length(vUv);
    float hot = smoothstep(0.24, 0.10, r);
    float halo = pow(max(1.0 - r, 0.0), 3.0);
    vec3 c = vec3(1.0, 0.16, 0.04) * halo * 0.55 + vec3(1.0, 0.42, 0.16) * hot;
    outColor = vec4(c * uGlow, hot * uGlow);  // alpha 0 adds light
}
