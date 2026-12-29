package com.skullsummoner;

import java.util.Random;

/** Where the skull is. It strolls, steers away from edges, and can be held and thrown. */
final class Motion {
    private final Random rnd;
    private final float cruise; // px per second
    private float vx, vy, angle = 2.4f, turn, turnLeft;
    private boolean held;
    private long lastDrag;
    float x, y;
    /** Speed of the wall hit during the last step, relative to cruise; 0 if none. */
    float hitX, hitY;

    Motion(Random rnd, float cruise, float x, float y) {
        this.rnd = rnd;
        this.cruise = cruise;
        this.x = x;
        this.y = y;
    }

    void step(float dt, float maxX, float maxY) {
        hitX = hitY = 0;
        if (held) return;
        dt = Math.min(dt, 0.05f);
        turnLeft -= dt;
        if (turnLeft <= 0) {
            turn = (rnd.nextFloat() - 0.5f) * 1.8f;
            turnLeft = 0.8f + rnd.nextFloat() * 2;
        }
        angle += turn * dt;

        // Near an edge, curve back towards the middle.
        float near = Math.max(edge(x, maxX), edge(y, maxY));
        if (near > 0) {
            double in = Math.atan2(maxY / 2 - y, maxX / 2 - x);
            angle += Math.sin(in - angle) * near * 3.2f * dt;
        }
        float wantX = (float) Math.cos(angle) * cruise, wantY = (float) Math.sin(angle) * cruise;
        float follow = 1 - (float) Math.exp(-1.7f * dt);
        vx += (wantX - vx) * follow;
        vy += (wantY - vy) * follow;
        x += vx * dt;
        y += vy * dt;

        if (x < 0 || x > maxX) {
            boolean out = x < 0 ? vx < 0 : vx > 0;
            x = Life.clamp(x, 0, Math.max(0, maxX));
            if (out) {
                hitX = vx / cruise;
                vx *= -0.6f;
                angle = (float) Math.PI - angle;
            }
        }
        if (y < 0 || y > maxY) {
            boolean out = y < 0 ? vy < 0 : vy > 0;
            y = Life.clamp(y, 0, Math.max(0, maxY));
            if (out) {
                hitY = vy / cruise;
                vy *= -0.6f;
                angle = -angle;
            }
        }
    }

    /** 0 in the open, rising to 1 at an edge. */
    private static float edge(float p, float max) {
        float zone = Math.max(1, max * 0.22f);
        return Life.clamp(1 - Math.min(p, max - p) / zone, 0, 1);
    }

    float speedX() { return vx / cruise; }
    float speedY() { return vy / cruise; }
    boolean held() { return held; }

    void grab(long now) {
        held = true;
        lastDrag = now;
        vx = vy = 0;
    }

    void dragTo(float nx, float ny, long now) {
        float dt = (now - lastDrag) / 1000f;
        if (dt > 0) {
            float k = Math.min(1, dt / 0.04f);
            vx += ((nx - x) / dt - vx) * k;
            vy += ((ny - y) / dt - vy) * k;
            lastDrag = now;
        }
        x = nx;
        y = ny;
    }

    /** Let go; it keeps the speed of the throw. */
    void release(long now) {
        held = false;
        if (now - lastDrag > 80) vx = vy = 0;
        float speed = (float) Math.hypot(vx, vy), top = cruise * 22;
        if (speed > top) {
            vx *= top / speed;
            vy *= top / speed;
        }
        if (speed > cruise) angle = (float) Math.atan2(vy, vx);
        turn = 0;
        turnLeft = 1;
    }

    /** Dart off in a new direction. */
    void startle() {
        held = false;
        angle += Math.PI + (rnd.nextFloat() - 0.5f) * 1.5f;
        vx = (float) Math.cos(angle) * cruise * 7;
        vy = (float) Math.sin(angle) * cruise * 7;
        turn = 0;
        turnLeft = 1;
    }
}
