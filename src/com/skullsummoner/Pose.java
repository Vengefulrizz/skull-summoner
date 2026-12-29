package com.skullsummoner;

/** Picks which pre-rendered frame to show. Pure Java so it can be tested off-device. */
final class Pose {
    static final int YAWS = 31, JAWS = 3;   // must match art/render.py
    static final float MAX_YAW = 60;        // degrees to either side

    /** Frame index for a head angle; negative looks left. */
    static int yawFrame(float degrees) {
        int i = Math.round((degrees + MAX_YAW) / (2 * MAX_YAW) * (YAWS - 1));
        return Math.max(0, Math.min(YAWS - 1, i));
    }

    /** Jaw frame while chomping; the jaw opens and closes every 0.3 seconds. */
    static int jawFrame(float chompLeft) {
        if (chompLeft <= 0) return 0;
        return (int) Math.round((JAWS - 1) * Math.abs(Math.sin(chompLeft / 0.3 * Math.PI)));
    }

    static String asset(int jaw, int yaw) {
        return "skull/f_" + jaw + "_" + (yaw < 10 ? "0" : "") + yaw + ".webp";
    }

    private Pose() {}
}
