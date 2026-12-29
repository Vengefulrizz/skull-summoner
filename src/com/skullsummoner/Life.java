package com.skullsummoner;

/** Gives the skull weight: springs that carry its head and jaw towards where they want to be. */
final class Life {
    private static final class Spring {
        float v, speed;
        final float stiffness, damping;
        Spring(float hz, float damp) {
            float w = (float) (2 * Math.PI * hz);
            stiffness = w * w;
            damping = 2 * damp * w;
        }
        void step(float target, float dt) {
            speed += ((target - v) * stiffness - speed * damping) * dt;
            v += speed * dt;
        }
    }

    private final Spring yaw = new Spring(0.75f, 0.75f), pitch = new Spring(1.0f, 0.6f),
            roll = new Spring(1.1f, 0.5f), jaw = new Spring(4.5f, 0.65f);
    private float time, chomp;

    /** Bite a few times. */
    void chomp(float seconds) { chomp = Math.max(chomp, seconds); }

    /** Head snap from hitting something. */
    void jolt(float x, float y) {
        roll.speed += x * 160;
        pitch.speed += y * 160;
        jaw.speed += 120;
    }

    /** @param vx,vy speed relative to a normal stroll; held: in someone's fingers */
    void step(float dt, float vx, float vy, boolean held) {
        dt = Math.min(dt, 0.05f);
        int n = Math.max(1, (int) Math.ceil(dt / 0.004f));
        float h = dt / n, sx = soft(vx), sy = soft(vy);
        for (int i = 0; i < n; i++) {
            time += h;
            chomp = Math.max(0, chomp - h);
            yaw.step(sx * 40 + sin(0.9f) * 9 + sin(0.37f) * 6, h);
            pitch.step(sy * 13 + sin(0.7f) * 4, h);
            roll.step(-sx * 9 + sin(1.1f) * 2.5f + (held ? sin(23) * 5 : 0), h);
            float bite = chomp > 0 ? 8.5f - 8.5f * (float) Math.cos(chomp * 2 * Math.PI / 0.32) : 0;
            jaw.step(held ? 13 + sin(31) * 3 : bite + 1 + sin(1.9f), h);
        }
    }

    private float sin(float rate) { return (float) Math.sin(time * rate); }
    private static float soft(float v) { return v / (float) Math.sqrt(1 + v * v * 0.6f); }

    float yaw() { return clamp(yaw.v, -62, 62); }
    float pitch() { return clamp(pitch.v, -24, 24); }
    float roll() { return clamp(roll.v, -20, 20); }
    float jaw() { return clamp(jaw.v, 0, 19); }
    /** Slowly breathing eye glow with a slight flicker. */
    float ember() { return 1 + 0.18f * sin(2.3f) + 0.07f * sin(13) * sin(7.7f); }

    static float clamp(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }
}
