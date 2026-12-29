package com.skullsummoner;

/** Counts quick taps; a pause starts the count over. */
final class TapCounter {
    static final int NEEDED = 5;
    static final long MAX_GAP_MS = 700;
    private int count;
    private long last;

    /** Returns true on the fifth quick tap. */
    boolean tap(long now) {
        count = count > 0 && now - last <= MAX_GAP_MS ? count + 1 : 1;
        last = now;
        if (count < NEEDED) return false;
        count = 0;
        return true;
    }
}
