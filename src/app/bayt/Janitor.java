package app.bayt;

import android.app.ActivityManager;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.util.Log;

/**
 * When the TV has been off for a while, closes the apps left open behind it (every app on the home
 * screen's Apps row), so the stick starts the next session with its memory free. Uses the ordinary
 * KILL_BACKGROUND_PROCESSES permission: it can only close apps that are not on screen. Off in Settings
 * ("Close apps while asleep").
 */
public final class Janitor extends BroadcastReceiver {
    static final long DELAY_MS = 5 * 60 * 1000;
    /** Amazon apps Fire OS starts on its own even when disabled (Prime Video ~110 MB). */
    static final String[] AMAZON = {"com.amazon.firebat", "com.amazon.tv.livetv", "com.amazon.bueller.photos"};
    private static long lastAmazon;

    static void amazon(Context c) {
        long now = SystemClock.elapsedRealtime();
        if (now - lastAmazon < 5 * 60 * 1000 && lastAmazon != 0) return;
        lastAmazon = now;
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        for (String p : AMAZON) am.killBackgroundProcesses(p);
    }

    static void schedule(Context c) {
        ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE))
                .set(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + DELAY_MS, intent(c));
    }

    static void cancel(Context c) {
        ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).cancel(intent(c));
    }

    private static PendingIntent intent(Context c) {
        return PendingIntent.getBroadcast(c, 1, new Intent(c, Janitor.class), PendingIntent.FLAG_IMMUTABLE);
    }

    /**
     * Android only lets Bayt close apps that are not on screen. So if another app (say Jellyfin) was
     * left in front when the stick went to sleep, Bayt first brings its own home screen to the front
     * (screen stays off), then closes everything a few seconds later.
     */
    @Override public void onReceive(Context c, Intent i) {
        final PendingResult done = goAsync();
        final Context app = c.getApplicationContext();
        if (!Prefs.on(Prefs.JANITOR)) { done.finish(); return; }
        if (!Home.inFront) Guard.home(app);
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
            sweep(app);
            done.finish();
        }, Home.inFront ? 0 : 4000);
    }

    static void sweep(Context c) {
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        // Every app with a TV launcher entry, except Bayt.
        for (android.content.pm.ResolveInfo ri : c.getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER), 0)) {
            String p = ri.activityInfo.packageName;
            if (!p.equals(c.getPackageName()) && !p.startsWith("com.amazon.")) am.killBackgroundProcesses(p);
        }
        for (String p : AMAZON) am.killBackgroundProcesses(p);
        Img.trim();
        Log.i("Bayt", "janitor: closed background apps");
    }
}
