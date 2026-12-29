package com.skullsummoner;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;

public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (Prefs.enabled(c) && Settings.canDrawOverlays(c)) SkullService.send(c, null);
    }
}
