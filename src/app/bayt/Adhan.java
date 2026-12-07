package app.bayt;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.PowerManager;
import android.util.Log;

import java.time.LocalDateTime;

/**
 * At each prayer time, while the TV is on, a banner over whatever is playing and a short adhan (the opening
 * four takbirs, ~12 s, res/raw/adhan.ogg). Other apps pause for it through audio focus and carry on
 * afterwards. Nothing happens while the stick sleeps. Settings turn it off, off for single prayers, or to
 * the banner alone.
 *
 * Test from adb (shell holds DUMP, which this receiver requires):
 *   adb shell am broadcast -n app.bayt/.Adhan -a app.bayt.ADHAN_TEST [--ei prayer 2] [--ez silent true]
 */
public final class Adhan extends BroadcastReceiver {
    static final String TEST = "app.bayt.ADHAN_TEST";
    private static final long LATE_MS = 2 * 60 * 1000; // a time missed by more than this (stick asleep) is skipped

    private static PendingIntent alarm(Context c, int prayer, long at) {
        Intent i = new Intent(c, Adhan.class).putExtra("prayer", prayer).putExtra("at", at);
        return PendingIntent.getBroadcast(c, 2, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /**
     * Sets an alarm for the next prayer, or clears it when the adhan is off or no location is set. Not a
     * wake-up alarm: if the stick sleeps through it, it is skipped.
     */
    static void schedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        Object[] next = Prefs.on(Prefs.ADHAN) ? Prayer.next(Prayer.now()) : null;
        if (next == null) { am.cancel(alarm(c, -1, 0)); return; }
        int k = (Integer) next[0];
        long at = ((LocalDateTime) next[1]).atZone(Prayer.zone()).toInstant().toEpochMilli();
        am.setExact(AlarmManager.RTC, at, alarm(c, k, at));
    }

    @Override public void onReceive(Context c, Intent i) {
        Context app = c.getApplicationContext();
        boolean test = TEST.equals(i.getAction());
        int k = i.getIntExtra("prayer", -1);
        if (test && k < 0) {
            Object[] next = Prayer.next(Prayer.now());
            k = next != null ? (Integer) next[0] : Prayer.DHUHR;
        }
        long late = System.currentTimeMillis() - i.getLongExtra("at", System.currentTimeMillis());
        boolean on = ((PowerManager) app.getSystemService(Context.POWER_SERVICE)).isInteractive();
        if (!test) schedule(app); // the following prayer
        if (k < 0 || k == Prayer.SUNRISE) return;
        if (!test && (!Prefs.on(Prefs.ADHAN) || !Prefs.adhanFor(k))) { Log.i("Bayt", "adhan: off for " + Prayer.NAMES[k]); return; }
        if (!on || late > LATE_MS) { Log.i("Bayt", "adhan: skipped " + Prayer.NAMES[k] + (on ? " (late)" : " (screen off)")); return; }
        if (Guard.running == null) { Log.i("Bayt", "adhan: Bayt's accessibility service is not on (run install.sh)"); return; }
        play(k, test, i.getBooleanExtra("silent", false));
    }

    /** Shows the banner (and plays the adhan unless silent or set to banner only). Needs the Guard service. */
    static boolean play(int k, boolean test, boolean silent) {
        if (Guard.running == null) return false;
        java.time.LocalTime[] t = Prayer.times(Prayer.now().toLocalDate());
        String time = Prayer.clock(test || t == null ? Prayer.now().toLocalTime() : t[k]);
        Guard.running.adhan(k, Prayer.NAMES[k], Prayer.AR[k], time, silent || !Prefs.on(Prefs.ADHAN_SOUND));
        return true;
    }
}
