#version 300 es
precision highp float;
in vec3 vObj;
in vec3 vPos;
in vec3 vNormal;
in float vMat;
in vec4 vSh0;
in vec4 vSh1;
in float vSh2;
uniform mat4 uView;
uniform float uShown;  // 0 = burned away, 1 = whole
uniform float uEmber;  // eye glow
uniform float uIsHead;
out vec4 outColor;

float hash(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.x + p.y) * p.z);
}
float noise(vec3 p) {
    vec3 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash(i), hash(i + vec3(1, 0, 0)), f.x),
                   mix(hash(i + vec3(0, 1, 0)), hash(i + vec3(1, 1, 0)), f.x), f.y),
               mix(mix(hash(i + vec3(0, 0, 1)), hash(i + vec3(1, 0, 1)), f.x),
                   mix(hash(i + vec3(0, 1, 1)), hash(i + vec3(1, 1, 1)), f.x), f.y), f.z);
}
float grain(vec3 p) { return noise(p * 15.0) * 0.6 + noise(p * 37.0) * 0.4; }

// How open the sky is in direction d (soft shadow).
float open(vec3 d) {
    vec4 b0 = vec4(0.282095, 0.488603 * d.y, 0.488603 * d.z, 0.488603 * d.x);
    vec4 b1 = vec4(1.092548 * d.x * d.y, 1.092548 * d.y * d.z,
                   0.315392 * (3.0 * d.z * d.z - 1.0), 1.092548 * d.x * d.z);
    float v = dot(vSh0, b0) + dot(vSh1, b1) + vSh2 * 0.546274 * (d.x * d.x - d.y * d.y);
    return smoothstep(0.08, 0.92, v);
}

vec3 light(vec3 n, vec3 v, vec3 l, vec3 color, vec3 albedo, float rough) {
    float nl = max(dot(n, l), 0.0);
    vec3 h = normalize(l + v);
    float nh = max(dot(n, h), 0.0), nv = max(dot(n, v), 0.05), a = rough * rough;
    float d = nh * nh * (a * a - 1.0) + 1.0;
    float ggx = a * a / (3.14159 * d * d);
    float k = a * 0.5;
    float vis = 0.25 / ((nl * (1.0 - k) + k) * (nv * (1.0 - k) + k));
    float f = 0.04 + 0.96 * pow(1.0 - max(dot(h, v), 0.0), 5.0);
    float sky = open(transpose(mat3(uView)) * l);
    return color * nl * sky * (albedo + ggx * vis * f);
}

void main() {
    // Burning away: noise decides the order, with a glowing edge.
    float order = noise(vObj * 4.0) * 0.6 + noise(vObj * 11.0) * 0.28 + noise(vObj * 29.0) * 0.12;
    float left = uShown * 1.25 - 0.1 - order;
    if (left < 0.0) discard;
    float burn = uShown < 1.0 ? smoothstep(0.09, 0.0, left) : 0.0;

    float tooth = clamp(vMat, 0.0, 1.0), core = step(vMat, -0.5);
    vec3 nObj = normalize(vNormal);
    // Fine surface grain, from the slope of the noise.
    float e = 0.012, g = grain(vObj);
    vec3 slope = vec3(grain(vObj + vec3(e, 0, 0)), grain(vObj + vec3(0, e, 0)), grain(vObj + vec3(0, 0, e))) - g;
    nObj = normalize(nObj - (slope - nObj * dot(slope, nObj)) * mix(0.4, 0.1, tooth));
    vec3 n = normalize(mat3(uView) * nObj);
    vec3 v = normalize(-vPos);
    if (dot(n, v) < -0.25) n = -n;

    float blotch = noise(vObj * 3.7) * 0.5 + noise(vObj * 8.3) * 0.3 + noise(vObj * 19.0) * 0.2;
    blotch = smoothstep(0.28, 0.72, blotch);
    float ao = clamp(vSh0.x / 3.5449, 0.0, 1.0);
    vec3 albedo = mix(mix(vec3(0.013, 0.0006, 0.001), vec3(0.062, 0.0016, 0.0028), blotch),
                      mix(vec3(0.075, 0.026, 0.017), vec3(0.17, 0.072, 0.048), blotch), tooth);
    albedo *= mix(0.25, 1.0, smoothstep(0.05, 0.75, ao));  // grime in the seams
    float rough = mix(0.50, 0.32, tooth) + (g - 0.5) * 0.12;

    vec3 c = light(n, v, normalize(vec3(-0.49, 0.62, 0.62)), vec3(1.0, 0.93, 0.86) * 3.6, albedo, rough);
    c += light(n, v, normalize(vec3(0.78, 0.05, 0.62)), vec3(1.0, 0.72, 0.66) * 0.75, albedo, rough);
    c += light(n, v, normalize(vec3(0.62, 0.45, -0.64)), vec3(1.0, 0.42, 0.36) * 3.0, albedo, rough);
    vec3 sky = mix(vec3(0.20, 0.10, 0.11), vec3(0.50, 0.44, 0.47), n.y * 0.5 + 0.5);
    float edge = pow(1.0 - max(dot(n, v), 0.0), 4.0);
    c += sky * ao * ao * (albedo * 1.3 + 0.012 + edge * 0.06);
    c *= 1.0 - core;

    // The embers light up the inside of the sockets.
    if (uIsHead > 0.5) {
        for (int i = 0; i < 2; i++) {
            vec3 d = vec3(i == 0 ? -0.32 : 0.32, -0.03, 0.51) - vObj;
            float r2 = dot(d, d);
            float nl = max(dot(nObj, d / sqrt(r2 + 1e-5)) * 0.8 + 0.2, 0.0);
            c += (1.0 - core) * uEmber * nl * vec3(1.0, 0.07, 0.015) * 0.0042 / (r2 + 0.006)
                    * smoothstep(0.42, 0.12, sqrt(r2));
        }
    }
    c += burn * vec3(3.0, 0.55, 0.08);

    c = c * (2.51 * c + 0.03) / (c * (2.43 * c + 0.59) + 0.14);  // filmic highlights
    outColor = vec4(pow(clamp(c, 0.0, 1.0), vec3(1.0 / 2.2)), 1.0);
}
