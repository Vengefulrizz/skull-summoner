package com.skullsummoner;
import java.awt.image.BufferedImage; import java.io.File; import java.util.Random; import javax.imageio.ImageIO;
/** Renders icons and a preview, and checks movement and tap counting. Args: res dir, preview file. */
public class Check {
    static void ok(boolean b, String m) { if (!b) throw new AssertionError(m); }
    static void draw(BufferedImage im, int ox, int oy, int c, int jaw, float shown, boolean mono) {
        for (int y = 0; y < Skull.H * c; y++) for (int x = 0; x < Skull.W * c; x++) {
            int p = Skull.pixel(x / c, y / c, jaw, true, shown);
            if (mono) p = p == 0 || p == 0xFF1A0205 ? 0 : -1;
            if (p != 0) im.setRGB(ox + x, oy + y, p);
        }
    }
    public static void main(String[] a) throws Exception {
        BufferedImage fg = new BufferedImage(432, 432, 2); draw(fg, 88, 88, 16, 0, 1, false);
        ImageIO.write(fg, "png", new File(a[0], "drawable/ic_fg.png"));
        BufferedImage n = new BufferedImage(72, 72, 2); draw(n, 4, 4, 4, 0, 1, true);
        ImageIO.write(n, "png", new File(a[0], "drawable/ic_note.png"));
        BufferedImage p = new BufferedImage(720, 200, 2);
        for (int y = 0; y < 200; y++) for (int x = 0; x < 720; x++) p.setRGB(x, y, x < 360 ? 0xFF202020 : 0xFFF0F0F0);
        draw(p, 10, 10, 10, 0, 1, false); draw(p, 190, 10, 10, 2, 1, false);
        draw(p, 370, 10, 10, 1, 1, false); draw(p, 550, 10, 10, 0, .5f, false);
        ImageIO.write(p, "png", new File(a[1]));
        TapCounter t = new TapCounter();
        for (int i = 0; i < 4; i++) ok(!t.tap(1000 + i * 200), "early"); ok(t.tap(1800), "fifth");
        for (int i = 0; i < 4; i++) ok(!t.tap(1900 + i * 200), "early 2"); ok(!t.tap(9000), "pause resets");
        for (int s = 0; s < 200; s++) {
            Motion m = new Motion(new Random(s), 300, 800, 180); float lx = 1e9f, hx = 0, ly = 1e9f, hy = 0;
            for (int i = 0; i < 60 * 180; i++) {
                if (i % 700 == 699) m.startle();
                boolean land = i > 60 * 120; float mx = land ? 2080 : 820, my = land ? 780 : 2050;
                m.step(1 / 60f, mx, my);
                ok(m.x >= 0 && m.x <= mx && m.y >= 0 && m.y <= my, "left screen");
                if (!land) { lx = Math.min(lx, m.x); hx = Math.max(hx, m.x); ly = Math.min(ly, m.y); hy = Math.max(hy, m.y); }
            }
            ok(hx - lx > 500 && hy - ly > 900, "stuck in one area, seed " + s);
        }
        System.out.println("checks passed");
    }
}
