package com.skullsummoner;
import java.io.File; import java.util.Random;
/** Checks frames, movement and tap counting. Arg: assets dir. */
public class Check {
    static void ok(boolean b, String m) { if (!b) throw new AssertionError(m); }
    public static void main(String[] a) {
        for (int j = 0; j < Pose.JAWS; j++) for (int y = 0; y < Pose.YAWS; y++)
            ok(new File(a[0], Pose.asset(j, y)).length() > 1000, "missing " + Pose.asset(j, y));
        ok(Pose.yawFrame(0) == 15 && Pose.yawFrame(-999) == 0 && Pose.yawFrame(999) == 30, "yaw");
        boolean open = false;
        for (float t = 0; t < 1; t += .01f) { int j = Pose.jawFrame(t); ok(j >= 0 && j < Pose.JAWS, "jaw"); open |= j == 2; }
        ok(open && Pose.jawFrame(0) == 0, "jaw opens and rests closed");
        TapCounter t = new TapCounter();
        for (int i = 0; i < 4; i++) ok(!t.tap(1000 + i * 200), "early"); ok(t.tap(1800), "fifth");
        for (int i = 0; i < 4; i++) ok(!t.tap(1900 + i * 200), "early 2"); ok(!t.tap(9000), "pause resets");
        for (int s = 0; s < 200; s++) {
            Motion m = new Motion(new Random(s), 300, 750, 180); float lx = 1e9f, hx = 0, ly = 1e9f, hy = 0;
            for (int i = 0; i < 60 * 180; i++) {
                if (i % 700 == 699) m.startle();
                boolean land = i > 60 * 120; float mx = land ? 2012 : 752, my = land ? 656 : 1916;
                m.step(1 / 60f, mx, my);
                ok(m.x >= 0 && m.x <= mx && m.y >= 0 && m.y <= my, "left screen");
                ok(Math.abs(m.heading()) <= 1.001f, "heading");
                if (!land) { lx = Math.min(lx, m.x); hx = Math.max(hx, m.x); ly = Math.min(ly, m.y); hy = Math.max(hy, m.y); }
            }
            ok(hx - lx > 450 && hy - ly > 850, "stuck in one area, seed " + s);
        }
        System.out.println("checks passed");
    }
}
