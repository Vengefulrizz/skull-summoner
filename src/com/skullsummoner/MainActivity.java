package com.skullsummoner;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

public class MainActivity extends Activity {
    private TextView status, zoneLabel, version;
    private Button main, info, summon, updates;
    private SeekBar zone;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        float dp = getResources().getDisplayMetrics().density;
        int pad = Math.round(24 * dp);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(pad, pad * 2, pad, pad);

        col.addView(new SkullView(this, Math.round(190 * dp)), new LinearLayout.LayoutParams(-2, -2));
        status = text(col, 18, 0xFFF0D8D6);
        main = button(col);
        info = button(col);
        info.setText("Open app info");
        summon = button(col);
        summon.setText("Summon or banish now");
        updates = button(col);
        zoneLabel = text(col, 15, 0xFFC9A5A2);
        zone = new SeekBar(this);
        zone.setMax(Prefs.MAX_ZONE - Prefs.MIN_ZONE);
        zone.setProgress(Prefs.zone(this) - Prefs.MIN_ZONE);
        col.addView(zone, new LinearLayout.LayoutParams(-1, -2));

        version = text(col, 14, 0xFFC9A5A2);

        text(col, 12, 0xFF8F6F6C).setText("Skull made from BodyParts3D, \u00a9 The Database Center for Life Science, "
                + "licensed under CC Attribution-Share Alike 2.1 Japan. Colored, lit and rendered for this app.");

        ScrollView scroll = new ScrollView(this);
        scroll.addView(col);
        setContentView(scroll);

        main.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { mainPressed(); }
        });
        info.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, self()));
            }
        });
        summon.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                SkullService.send(MainActivity.this, SkullService.TOGGLE);
            }
        });
        updates.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (getPackageManager().canRequestPackageInstalls()) Updater.checkNow(MainActivity.this);
                else startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, self()));
            }
        });
        zone.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean user) {
                if (!user) return;
                Prefs.setZone(MainActivity.this, Prefs.MIN_ZONE + p);
                if (Prefs.enabled(MainActivity.this)) {
                    SkullService.send(MainActivity.this, SkullService.SHOW_ZONE);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
    }

    @Override protected void onResume() {
        super.onResume();
        // Revives the corner if the phone shut the service down.
        if (Prefs.enabled(this) && Settings.canDrawOverlays(this)) SkullService.send(this, null);
        Updater.checkIfDue(this);
        refresh();
    }

    private Uri self() { return Uri.parse("package:" + getPackageName()); }

    private void mainPressed() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, self()));
            return;
        }
        boolean on = !Prefs.enabled(this);
        Prefs.setEnabled(this, on);
        if (on) {
            if (Build.VERSION.SDK_INT >= 33) {
                requestPermissions(new String[] {"android.permission.POST_NOTIFICATIONS"}, 1);
            }
            SkullService.send(this, SkullService.SHOW_ZONE);
        } else {
            stopService(new Intent(this, SkullService.class));
        }
        refresh();
    }

    private void refresh() {
        boolean allowed = Settings.canDrawOverlays(this);
        boolean on = allowed && Prefs.enabled(this);
        if (!allowed) {
            status.setText("The skull needs permission to appear on top of other apps.\n\n"
                    + "If the switch is greyed out, open app info, tap the three dots at the top right, "
                    + "choose \u201cAllow restricted settings\u201d, then try again.");
            main.setText("Allow appear on top");
        } else {
            status.setText(on
                    ? "Tap the top right corner 5 times, just below the status bar. Do it again to send the skull away."
                    : "The skull is asleep.");
            main.setText(on ? "Turn off" : "Turn on");
        }
        info.setVisibility(allowed ? View.GONE : View.VISIBLE);
        updates.setText(getPackageManager().canRequestPackageInstalls()
                ? "Check for updates" : "Allow automatic updates");
        try {
            version.setText("Version " + getPackageManager().getPackageInfo(getPackageName(), 0).versionName);
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            throw new IllegalStateException(e); // this app is always installed
        }
        int vis = on ? View.VISIBLE : View.GONE;
        summon.setVisibility(vis);
        zoneLabel.setVisibility(vis);
        zone.setVisibility(vis);
        zoneLabel.setText("Corner size. Apps can\u2019t feel taps in this square, so make it smaller if it gets in the way.");
    }

    private TextView text(LinearLayout parent, int sp, int color) {
        TextView t = new TextView(this);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        parent.addView(t, spaced());
        return t;
    }

    private Button button(LinearLayout parent) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setTextSize(17);
        b.setTextColor(0xFFFFFFFF);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF8B0A14));
        parent.addView(b, spaced());
        return b;
    }

    private LinearLayout.LayoutParams spaced() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = Math.round(16 * getResources().getDisplayMetrics().density);
        return lp;
    }
}
