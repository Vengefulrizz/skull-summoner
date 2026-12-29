package com.skullsummoner;

import java.util.Random;

/** Wandering movement that turns gradually and bounces off the screen edges. */
final class Motion {
    private final Random rnd;
    private final float cruise; // px per second
    private float vx, vy, turn, turnLeft, boost = 1, time;
    float x, y;

    Motion(Random rnd, float cruise, float x, float y) {
        this.rnd = rnd;
        this.cruise = cruise;
        this.x = x;
        this.y = y;
        // Start down and to the left, away from the summoning corner.
        vx = -0.7f;
        vy = 0.7f;
    }

    void step(float dt, float maxX, float maxY) {
        dt = Math.min(dt, 0.05f);
        time += dt;
        turnLeft -= dt;
        if (turnLeft <= 0) {
            turn = (rnd.nextFloat() - 0.5f) * 2.4f;
            turnLeft = 0.6f + rnd.nextFloat() * 1.8f;
        }
        double a = Math.atan2(vy, vx) + turn * dt;
        vx = (float) Math.cos(a);
        vy = (float) Math.sin(a);
        boost += (1 - boost) * Math.min(1, dt * 2.2f);
        float speed = cruise * boost * (1 + 0.3f * (float) Math.sin(time * 1.7f));
        x += vx * speed * dt;
        y += vy * speed * dt;
        if (x < 0) { x = 0; vx = Math.abs(vx); }
        if (x > maxX) { x = Math.max(0, maxX); vx = -Math.abs(vx); }
        if (y < 0) { y = 0; vy = Math.abs(vy); }
        if (y > maxY) { y = Math.max(0, maxY); vy = -Math.abs(vy); }
    }

    /** Sideways direction of travel, -1 (left) to 1 (right). */
    float heading() { return vx; }

    /** Dart off in a new direction. */
    void startle() {
        double a = Math.atan2(vy, vx) + Math.PI + (rnd.nextFloat() - 0.5f) * 1.5f;
        vx = (float) Math.cos(a);
        vy = (float) Math.sin(a);
        turn = 0;
        turnLeft = 0.8f;
        boost = 6;
    }
}
