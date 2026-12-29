package com.skullsummoner;

/** Camera and joint matrices (column-major). Pure Java so it can be tested off-device. */
final class Scene {
    static final float ASPECT = 1.22f; // height / width of the view
    private static final float DISTANCE = 8.2f, HALF_HEIGHT = 0.17f;
    // Jaw hinge relative to the middle of the head; see art/bake.py.
    private static final float HINGE_Y = -0.22f, HINGE_Z = 0.11f;

    final float[] proj = new float[16], head = new float[16], jaw = new float[16];

    Scene() {
        float near = 4, far = 12;
        proj[0] = ASPECT / HALF_HEIGHT;
        proj[5] = 1 / HALF_HEIGHT;
        proj[10] = -(far + near) / (far - near);
        proj[11] = -1;
        proj[14] = -2 * far * near / (far - near);
    }

    /** Angles in degrees. Positive yaw looks right, pitch looks down, jaw opens. */
    void pose(float yaw, float pitch, float roll, float jawOpen, float scale) {
        float[] m = mul(rot(2, roll), mul(rot(0, pitch + 4), rot(1, yaw)));
        for (int i = 0; i < 12; i++) m[i] *= scale;
        m[13] = 0.12f;
        m[14] = -DISTANCE;
        System.arraycopy(m, 0, head, 0, 16);
        float[] hinge = rot(0, jawOpen);
        hinge[13] = HINGE_Y;
        hinge[14] = HINGE_Z;
        System.arraycopy(mul(m, hinge), 0, jaw, 0, 16);
    }

    private static float[] rot(int axis, float degrees) {
        float c = (float) Math.cos(Math.toRadians(degrees)), s = (float) Math.sin(Math.toRadians(degrees));
        float[] m = {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1};
        int a = (axis + 1) % 3, b = (axis + 2) % 3;
        m[a * 4 + a] = c;
        m[a * 4 + b] = s;
        m[b * 4 + a] = -s;
        m[b * 4 + b] = c;
        return m;
    }

    private static float[] mul(float[] a, float[] b) {
        float[] r = new float[16];
        for (int c = 0; c < 4; c++) for (int i = 0; i < 4; i++) for (int k = 0; k < 4; k++) {
            r[c * 4 + i] += a[k * 4 + i] * b[c * 4 + k];
        }
        return r;
    }
}
