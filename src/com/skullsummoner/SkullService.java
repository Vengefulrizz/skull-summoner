package com.skullsummoner;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.Choreographer;
import android.view.Display;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

import java.util.Random;

/** Watches the top right corner and runs the skull. */
public class SkullService extends Service implements Choreographer.FrameCallback {
    static final String STOP = "stop", TOGGLE = "toggle", SHOW_ZONE = "show_zone";
    private static final float FORM_SECONDS = 0.6f;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final TapCounter taps = new TapCounter();
    private final Random rnd = new Random();
    private final Point screen = new Point();
    private WindowManager wm;
    private Display display;
    private float dp;

    private View zone;

    private SkullView skull;
    private WindowManager.LayoutParams skullLp;
    private Motion motion;
    private boolean leaving, ticking;
    private float shown, age, chompLeft, nextChomp, yaw;
    private long lastFrame;

    static void send(Context c, String action) {
        c.startForegroundService(new Intent(c, SkullService.class).setAction(action));
    }

    private final BroadcastReceiver screenReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) pause();
            else {
                resume();
                Updater.checkIfDue(SkullService.this);
            }
        }
    };

    private final Runnable toggleLater = new Runnable() {
        @Override public void run() {
            if (zone != null) toggle();
        }
    };

    private final Runnable hideZone = new Runnable() {
        @Override public void run() {
            if (zone != null) zone.setBackgroundColor(0);
        }
    };

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        display = ((DisplayManager) getSystemService(DISPLAY_SERVICE)).getDisplay(Display.DEFAULT_DISPLAY);
        dp = getResources().getDisplayMetrics().density;
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        registerReceiver(screenReceiver, f);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        startForeground(1, notification());
        String action = intent == null ? null : intent.getAction();
        if (STOP.equals(action)) Prefs.setEnabled(this, false);
        if (STOP.equals(action) || !Settings.canDrawOverlays(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        placeZone();
        if (TOGGLE.equals(action)) toggle();
        if (SHOW_ZONE.equals(action)) {
            zone.setBackgroundColor(0x99C0202C);
            handler.removeCallbacks(hideZone);
            handler.postDelayed(hideZone, 1500);
        }
        return START_STICKY;
    }

    @Override public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        unregisterReceiver(screenReceiver);
        removeSkull();
        if (zone != null) wm.removeView(zone);
        zone = null;
        super.onDestroy();
    }

    private Notification notification() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel(
                "skull", "Skull is listening", NotificationManager.IMPORTANCE_MIN));
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop = PendingIntent.getService(this, 1,
                new Intent(this, SkullService.class).setAction(STOP), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, "skull")
                .setSmallIcon(R.drawable.ic_note)
                .setColor(0xFF8B0A14)
                .setContentTitle("The skull is waiting")
                .setContentText("Tap the top right corner 5 times")
                .setContentIntent(open)
                .setOngoing(true)
                .addAction(new Notification.Action.Builder(null, "Turn off", stop).build())
                .build();
    }

    // ---- corner ----

    private void placeZone() {
        int size = Math.round(Prefs.zone(this) * dp);
        // Without LAYOUT_IN_SCREEN this sits just below the status bar, which keeps its own touches.
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(size, size,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.RIGHT;
        lp.setTitle("Skull corner");
        if (zone != null) {
            wm.updateViewLayout(zone, lp);
            return;
        }
        zone = new View(this);
        zone.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN && taps.tap(e.getEventTime())) {
                    handler.post(toggleLater);
                }
                return true;
            }
        });
        wm.addView(zone, lp);
    }

    // ---- skull ----

    private void toggle() {
        if (skull == null) summon();
        else leaving = !leaving;
    }

    private void summon() {
        int w = Math.round(125 * dp), h = SkullView.heightFor(w);
        skull = new SkullView(this, w);
        skull.pose(0, Pose.YAWS / 2, 0);
        // The window is only as big as the skull, so the rest of the screen stays usable.
        skullLp = new WindowManager.LayoutParams(w, h,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        skullLp.gravity = Gravity.TOP | Gravity.LEFT;
        skullLp.setTitle("Skull");
        if (Build.VERSION.SDK_INT >= 28) {
            skullLp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        if (Build.VERSION.SDK_INT >= 34) skullLp.setCanPlayMoveAnimation(false);

        display.getRealSize(screen);
        motion = new Motion(rnd, 110 * dp, screen.x - w, 70 * dp);
        skullLp.x = Math.round(motion.x);
        skullLp.y = Math.round(motion.y);
        skull.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN && motion != null) {
                    motion.startle();
                    chompLeft = 0.9f;
                }
                return true;
            }
        });
        leaving = false;
        shown = age = chompLeft = yaw = 0;
        nextChomp = 1.5f;
        wm.addView(skull, skullLp);
        // Newer windows go on top: re-add the corner so the skull can never block its taps.
        wm.removeView(zone);
        wm.addView(zone, zone.getLayoutParams());
        resume();
    }

    private void removeSkull() {
        pause();
        if (skull != null) wm.removeView(skull);
        skull = null;
        motion = null;
    }

    private void pause() {
        ticking = false;
        Choreographer.getInstance().removeFrameCallback(this);
    }

    private void resume() {
        if (ticking || skull == null) return;
        ticking = true;
        lastFrame = 0;
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override public void doFrame(long now) {
        if (!ticking || skull == null) return;
        float dt = lastFrame == 0 ? 0 : Math.min(0.05f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        age += dt;

        shown += (leaving ? -dt : dt) / FORM_SECONDS;
        shown = Math.max(0, Math.min(1, shown));
        if (leaving && shown == 0) {
            removeSkull();
            return;
        }

        nextChomp -= dt;
        if (nextChomp <= 0) {
            chompLeft = 0.6f;
            nextChomp = 2 + rnd.nextFloat() * 4;
        }
        chompLeft = Math.max(0, chompLeft - dt);
        // Turn to face the direction of travel, with a little looking around.
        float target = motion.heading() * 48 + (float) Math.sin(age * 0.9f) * 12;
        yaw += (target - yaw) * Math.min(1, dt * 3.5f);
        skull.pose(Pose.jawFrame(chompLeft), Pose.yawFrame(yaw), shown);

        display.getRealSize(screen); // follows rotation
        motion.step(dt, screen.x - skullLp.width, screen.y - skullLp.height);
        skullLp.x = Math.round(motion.x);
        skullLp.y = Math.round(motion.y + (float) Math.sin(age * 4) * 5 * dp);
        wm.updateViewLayout(skull, skullLp);
        Choreographer.getInstance().postFrameCallback(this);
    }
}
