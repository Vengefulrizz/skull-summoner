#version 300 es
precision highp float;
uniform mat4 uView;
uniform mat4 uProj;
out vec2 vUv;
void main() {
    vUv = vec2(gl_VertexID & 1, (gl_VertexID >> 1) & 1) * 2.0 - 1.0;
    vec4 p = uView * vec4(gl_InstanceID == 0 ? -0.32 : 0.32, -0.03, 0.51, 1.0);
    p.xy += vUv * 0.17;
    gl_Position = uProj * p;
}
