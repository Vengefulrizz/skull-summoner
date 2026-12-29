#version 300 es
precision highp float;
layout(location = 0) in vec4 aPos;     // units of 2
layout(location = 1) in vec4 aNormal;  // w: 0 bone, 1 tooth, -1 black core
layout(location = 2) in vec4 aSh0;     // baked open directions, units of 4
layout(location = 3) in vec4 aSh1;
layout(location = 4) in vec4 aSh2;
uniform mat4 uView;
uniform mat4 uProj;
out vec3 vObj;
out vec3 vPos;
out vec3 vNormal;
out float vMat;
out vec4 vSh0;
out vec4 vSh1;
out float vSh2;
void main() {
    vObj = aPos.xyz * 2.0;
    vec4 p = uView * vec4(vObj, 1.0);
    vPos = p.xyz;
    vNormal = aNormal.xyz;
    vMat = aNormal.w;
    vSh0 = aSh0 * 4.0;
    vSh1 = aSh1 * 4.0;
    vSh2 = aSh2.x * 4.0;
    gl_Position = uProj * p;
}
