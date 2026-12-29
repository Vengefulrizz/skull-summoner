package com.skullsummoner;

import android.content.Context;
import android.content.SharedPreferences;

final class Prefs {
    static final int MIN_ZONE = 24, MAX_ZONE = 72;

    private static SharedPreferences p(Context c) {
        return c.getSharedPreferences("skull", Context.MODE_PRIVATE);
    }
    static boolean enabled(Context c) { return p(c).getBoolean("enabled", false); }
    static void setEnabled(Context c, boolean v) { p(c).edit().putBoolean("enabled", v).apply(); }
    /** Side of the tappable corner square, in dp. */
    static int zone(Context c) { return p(c).getInt("zone", 36); }
    static void setZone(Context c, int v) { p(c).edit().putInt("zone", v).apply(); }

    static long lastCheck(Context c) { return p(c).getLong("last_check", 0); }
    static void setLastCheck(Context c, long v) { p(c).edit().putLong("last_check", v).apply(); }

    private Prefs() {}
}
