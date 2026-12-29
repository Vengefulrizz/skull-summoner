package com.skullsummoner;
import java.io.PrintWriter; import java.util.Arrays; import java.util.Random;
/** Checks movement, springs and tap counting, and writes poses for test/look.js. Arg: output file. */
public class Check {
    static void ok(boolean b, String m) { if (!b) throw new AssertionError(m); }
    public static void main(String[] a) throws Exception {
        TapCounter t = new TapCounter();
        for (int i = 0; i < 4; i++) ok(!t.tap(1000 + i * 200), "early"); ok(t.tap(1800), "fifth");
        for (int i = 0; i < 4; i++) ok(!t.tap(1900 + i * 200), "early 2"); ok(!t.tap(9000), "pause resets");
        float maxTurn = 0; int hits = 0, strolls = 0;
        for (int s = 0; s < 200; s++) {
            Motion m = new Motion(new Random(s), 276, 740, 180); Life l = new Life();
            float lx = 1e9f, hx = 0, ly = 1e9f, hy = 0, lastYaw = 0;
            for (int i = 0; i < 90 * 120; i++) {
                if (i % 1400 == 1399) m.startle();
                if (i % 1900 == 1500) { m.grab(i * 11); m.dragTo(m.x + 60, m.y - 40, i * 11 + 11); m.release(i * 11 + 12); }
                boolean land = i > 90 * 90; float mx = land ? 2000 : 740, my = land ? 660 : 1920;
                m.step(1 / 90f, mx, my);
                ok(m.x >= 0 && m.x <= mx && m.y >= 0 && m.y <= my, "left screen");
                if (i < 1399) { strolls++; if (m.hitX != 0 || m.hitY != 0) hits++; }
                if (Math.max(Math.abs(m.hitX), Math.abs(m.hitY)) > 1.5f) l.jolt(Life.clamp(m.hitX, -3, 3), Life.clamp(m.hitY, -3, 3));
                if (i % 400 == 0) l.chomp(.64f);
                l.step(1 / 90f, m.speedX(), m.speedY(), i % 3000 > 2900);
                ok(!Float.isNaN(l.yaw() + l.pitch() + l.roll() + l.jaw()), "NaN");
                maxTurn = Math.max(maxTurn, Math.abs(l.yaw() - lastYaw)); lastYaw = l.yaw();
                if (!land) { lx = Math.min(lx, m.x); hx = Math.max(hx, m.x); ly = Math.min(ly, m.y); hy = Math.max(hy, m.y); }
            }
            ok(hx - lx > 400 && hy - ly > 700, "stuck in one area, seed " + s);
        }
        ok(maxTurn < 5, "head snaps by " + maxTurn);
        System.out.println("checks passed; fastest turn " + maxTurn + " deg/frame, edge bumps while strolling " + hits + " in " + strolls + " frames");
        float[][] poses = {{0,0,0,1,1,1},{-40,6,6,1,1,1},{40,-10,-8,14,1,1},{62,24,20,19,1,1},{-62,-24,20,19,1,1},{0,0,0,17,1,1},{10,0,3,2,.8f,.5f},{0,0,0,6,.9f,.72f}};
        PrintWriter w = new PrintWriter(a[0]); String sep = "[";
        for (float[] p : poses) {
            Scene s = new Scene(); s.pose(p[0], p[1], p[2], p[3], .8f + .2f * p[5] * (2 - p[5]));
            w.print(sep + "{\"proj\":" + Arrays.toString(s.proj) + ",\"head\":" + Arrays.toString(s.head) + ",\"jaw\":" + Arrays.toString(s.jaw) + ",\"shown\":" + p[5] + "}"); sep = ",";
        }
        w.print("]"); w.close();
    }
}
