package com.skullsummoner;

/** The pixel art. Pure Java so it can be rendered and tested off-device. */
final class Skull {
    static final int W = 16, H = 18; // two spare rows for the open jaw

    private static final String[] HEAD = {
        "....KKKKKKKK....",
        "..KKRRRRRRRRKK..",
        ".KRLLLRRRRRRRDK.",
        ".KLLRRRRRRRRRDK.",
        "KRLRRRRRRRRRRDDK",
        "KRRRRRRRRRRRRRDK",
        "KRKKKKRRRRKKKKDK",
        "KRKKEKRRRRKEKKDK",
        "KRKKKKRRRRKKKKDK",
        "KRRKKRRKKRRKKRDK",
        ".KDRRRKKKKRRRDK.",
        "..KKDRRRRRRDKK..",
        "...KRTKTTKTRK...",
    };
    private static final String[] JAW = {
        "...KDTKTTKTDK...",
        "...KDRRRRRRDK...",
        "....KKKKKKKK....",
    };

    /** Order in which pixels appear when summoned (0..1). */
    private static final float[] ORDER = new float[W * H];
    static {
        java.util.Random r = new java.util.Random(13);
        for (int i = 0; i < ORDER.length; i++) ORDER[i] = r.nextFloat();
    }

    /**
     * ARGB colour of one pixel, 0 if empty.
     * @param jaw    how many pixels the jaw hangs open, 0..2
     * @param bright whether the eyes are at full glow
     * @param shown  0 = invisible, 1 = fully formed
     */
    static int pixel(int x, int y, int jaw, boolean bright, float shown) {
        if (ORDER[y * W + x] >= shown) return 0;
        char c;
        if (y < HEAD.length) c = HEAD[y].charAt(x);
        else if (y < HEAD.length + jaw) c = x >= 3 && x <= 12 ? 'K' : '.';
        else if (y < HEAD.length + jaw + JAW.length) c = JAW[y - HEAD.length - jaw].charAt(x);
        else c = '.';
        switch (c) {
            case 'K': return 0xFF1A0205;
            case 'D': return 0xFF5C060D;
            case 'R': return 0xFF8B0A14;
            case 'L': return 0xFFB3202A;
            case 'T': return 0xFFC4625A;
            case 'E': return bright ? 0xFFFF3B30 : 0xFFA3141A;
            default: return 0;
        }
    }

    private Skull() {}
}
