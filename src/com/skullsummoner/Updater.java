package com.skullsummoner;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Fetches newer versions of this app and hands them to Android's installer.
 * Android itself refuses any file not signed with this app's own key.
 */
public class Updater extends BroadcastReceiver {
    static final String BASE = "https://raw.githubusercontent.com/Vengefulrizz/skull-summoner/main/";
    private static final long EVERY_MS = 6 * 60 * 60 * 1000L;
    private static final int MAX_BYTES = 20 * 1024 * 1024;
    private static final int NOTE_ID = 2;
    private static final AtomicBoolean busy = new AtomicBoolean();

    static void checkIfDue(Context c) {
        long since = System.currentTimeMillis() - Prefs.lastCheck(c);
        if (since < 0 || since >= EVERY_MS) start(c, false);
    }

    /** Checks right away and tells the user how it went. */
    static void checkNow(Context c) { start(c, true); }

    private static void start(Context context, final boolean tell) {
        final Context c = context.getApplicationContext();
        if (!c.getPackageManager().canRequestPackageInstalls()) return;
        if (!busy.compareAndSet(false, true)) return;
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    boolean found = check(c);
                    if (tell) say(c, found ? "Update found, installing" : "You have the latest version");
                    Prefs.setLastCheck(c, System.currentTimeMillis());
                } catch (Exception e) { // offline or similar: try again next time
                    Log.w("SkullUpdater", "Update check failed", e);
                    if (tell) say(c, "Couldn\u2019t check for updates. Try again later.");
                } finally {
                    busy.set(false);
                }
            }
        }, "skull-updater").start();
    }

    private static void say(final Context c, final String message) {
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override public void run() { Toast.makeText(c, message, Toast.LENGTH_LONG).show(); }
        });
    }

    /** Returns true if a newer version was found and handed to the installer. */
    private static boolean check(Context c) throws Exception {
        JSONObject latest = new JSONObject(new String(fetch(BASE + "version.json"), "UTF-8"));
        int installed = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode;
        if (latest.getInt("versionCode") <= installed) return false;
        install(c, fetch(BASE + latest.getString("apk")));
        return true;
    }

    private static byte[] fetch(String url) throws IOException {
        HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
        con.setConnectTimeout(15000);
        con.setReadTimeout(30000);
        try {
            if (con.getResponseCode() != 200) throw new IOException("HTTP " + con.getResponseCode());
            InputStream in = con.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > MAX_BYTES) throw new IOException("File too large");
            }
            return out.toByteArray();
        } finally {
            con.disconnect();
        }
    }

    private static void install(Context c, byte[] apk) throws IOException {
        PackageInstaller installer = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(c.getPackageName());
        if (Build.VERSION.SDK_INT >= 31) {
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
        }
        int id = installer.createSession(params);
        PackageInstaller.Session session = installer.openSession(id);
        try {
            OutputStream out = session.openWrite("app.apk", 0, apk.length);
            try {
                out.write(apk);
                session.fsync(out);
            } finally {
                out.close();
            }
            // The installer adds its result to this intent, so it has to be mutable.
            int flags = PendingIntent.FLAG_UPDATE_CURRENT
                    | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
            session.commit(PendingIntent.getBroadcast(
                    c, id, new Intent(c, Updater.class), flags).getIntentSender());
        } catch (IOException e) {
            session.abandon();
            throw e;
        } finally {
            session.close();
        }
    }

    /** Receives the installer's result. */
    @Override public void onReceive(Context c, Intent i) {
        int status = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirm = i.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirm != null) askToInstall(c, confirm);
        } else if (status != PackageInstaller.STATUS_SUCCESS) {
            Log.w("SkullUpdater", "Install failed: " + i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
        }
    }

    private static void askToInstall(Context c, Intent confirm) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel(
                "updates", "Updates", NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent tap = PendingIntent.getActivity(c, NOTE_ID,
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        nm.notify(NOTE_ID, new Notification.Builder(c, "updates")
                .setSmallIcon(R.drawable.ic_note)
                .setColor(0xFF8B0A14)
                .setContentTitle("Skull Summoner update is ready")
                .setContentText("Tap to install")
                .setContentIntent(tap)
                .setAutoCancel(true)
                .build());
    }
}
