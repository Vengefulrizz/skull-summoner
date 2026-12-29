package com.skullsummoner;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

public class MainActivity extends Activity implements Choreographer.FrameCallback {
    private TextView status, zoneLabel, version;
    private Button main, info, summon, updates;
    private SeekBar zone;
    private SkullView skull;
    private final Life life = new Life();
    private float shown, push, nextChomp = 2;
    private boolean touching;
    private long lastFrame;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Updater.checkIfDue(this); // first, so a broken screen can always be fixed by an update
        float dp = getResources().getDisplayMetrics().density;
        int pad = Math.round(24 * dp);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(pad, 0, pad, pad);

        TextView title = text(col, 28, 0xFFFFFFFF);
        title.setText("Skull Summoner");
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        status = text(col, 17, 0xFFD9BDBA);
        main = button(col, true);
        info = button(col, false);
        info.setText("Open app info");
        summon = button(col, false);
        summon.setText("Summon or banish now");
        updates = button(col, false);
        zoneLabel = text(col, 15, 0xFFC9A5A2);
        zone = new SeekBar(this);
        zone.setMax(Prefs.MAX_ZONE - Prefs.MIN_ZONE);
        zone.setProgress(Prefs.zone(this) - Prefs.MIN_ZONE);
        col.addView(zone, new LinearLayout.LayoutParams(-1, -2));

        version = text(col, 14, 0xFFC9A5A2);

        text(col, 12, 0xFF8F6F6C).setText("Skull made from BodyParts3D, \u00a9 The Database Center for Life Science, "
                + "licensed under CC Attribution-Share Alike 2.1 Japan. Colored, lit and rendered for this app.");

        // The skull stays put above the scrolling part. Drag sideways to turn it.
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.CENTER_HORIZONTAL);
        page.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] {0xFF2A0A0E, 0xFF120406, 0xFF0B0203}));
        skull = new SkullView(this);
        int size = Math.round(Math.min(200 * dp, getResources().getDisplayMetrics().heightPixels * 0.3f));
        LinearLayout.LayoutParams top = new LinearLayout.LayoutParams(size, SkullView.heightFor(size));
        top.topMargin = pad;
        page.addView(skull, top);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(col);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(page);
        skull.setOnTouchListener(new View.OnTouchListener() {
            private float downX;
            @Override public boolean onTouch(View v, MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    downX = e.getX();
                    life.chomp(0.64f);
                }
                touching = a != MotionEvent.ACTION_UP && a != MotionEvent.ACTION_CANCEL;
                if (touching) push = (e.getX() - downX) / v.getWidth() * 4;
                return true;
            }
        });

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
        skull.onResume();
        lastFrame = 0;
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override protected void onPause() {
        Choreographer.getInstance().removeFrameCallback(this);
        skull.onPause();
        super.onPause();
    }

    @Override public void doFrame(long now) {
        float dt = lastFrame == 0 ? 0 : Math.min(0.05f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        if (skull.ready()) shown = Math.min(1, shown + dt / 1.3f);
        if (!touching) push -= push * Math.min(1, dt * 2);
        nextChomp -= dt;
        if (nextChomp <= 0) {
            life.chomp(0.64f);
            nextChomp = 4;
        }
        life.step(dt, push, 0, false);
        skull.show(life, shown);
        Choreographer.getInstance().postFrameCallback(this);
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
                    ? "Tap the top right corner 5 times, just below the status bar. Do it again to send the skull away.\n\nPoke it, or pick it up and throw it."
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

    private Button button(LinearLayout parent, boolean primary) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setTextSize(17);
        b.setTextColor(0xFFFFFFFF);
        float r = 28 * getResources().getDisplayMetrics().density;
        GradientDrawable fill = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                primary ? new int[] {0xFFB3202A, 0xFF7E0912} : new int[] {0xFF3A1418, 0xFF2C0E12});
        fill.setCornerRadius(r);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), fill, null));
        b.setStateListAnimator(null);
        b.setMinHeight(Math.round(r * 2));
        parent.addView(b, spaced());
        return b;
    }

    private LinearLayout.LayoutParams spaced() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = Math.round(16 * getResources().getDisplayMetrics().density);
        return lp;
    }
}
