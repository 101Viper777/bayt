package app.bayt;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;

import java.time.LocalTime;

/**
 * Bayt's own settings, all changed with the remote: Jellyfin server and account, location and prayer-time
 * method, the adhan, which rows the home screen shows, and how Bayt behaves on a Fire TV. Opened from the
 * Settings tile in the Apps row or the Menu button (☰) on the home screen.
 */
public class Settings extends Activity {
    /** Tells the home screen to rebuild when it comes back. */
    static volatile boolean changed;
    private LinearLayout col;
    private boolean built;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Jf.init(this);
        build();
    }

    @Override protected void onResume() {
        super.onResume();
        // Back from the server, sign-in or location screens: show what changed.
        if (built) { Jf.init(this); Form.refresh(col); }
        changed = true;
    }

    private void build() {
        col = Form.screen(this, "Settings", "Changes apply straight away. Left and Right change a choice; OK switches it.");

        Form.header(col, "Jellyfin");
        Form.action(col, "Server", null, () -> Jf.server().isEmpty() ? "Not connected" : Jf.server().replaceFirst("^https?://", ""),
                () -> startActivity(new Intent(this, Server.class)));
        Form.action(col, "Account", "Quick Connect from your phone, or username and password.",
                () -> Jf.userName != null ? Jf.userName : "Sign in", () -> {
                    if (Jf.server().isEmpty()) startActivity(new Intent(this, Server.class));
                    else startActivity(new Intent(this, SignIn.class));
                });

        Form.header(col, "Prayer times");
        Form.action(col, "Location", null, () -> Prayer.ready() ? Prefs.str(Prefs.PLACE, "Set") : "Not set",
                () -> startActivity(new Intent(this, Place.class)));
        Form.row(col, "Today", "Check these against your mosque's timetable, then fine-tune below.", this::today, d -> {}, false);
        Form.choice(col, "Calculation method", "The angles used for Fajr and Isha.", Prefs.METHOD, Prayer.METHODS, this::changed);
        Form.choice(col, "Asr", "Hanafi Asr is later (shadow twice an object's length).", Prefs.MADHAB, Prayer.MADHABS, this::changed);
        Form.choice(col, "Far north or south", "How Fajr and Isha are found where twilight lasts all night in summer.",
                Prefs.HIGH_LAT, Prayer.HIGH_LAT, this::changed);
        for (int k : new int[] {Prayer.FAJR, Prayer.SUNRISE, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA}) {
            final int p = k;
            Form.row(col, "Adjust " + Prayer.NAMES[k], null, () -> minutes(Prefs.offset(p)), d -> {
                Prefs.offset(p, Math.max(-60, Math.min(60, Prefs.offset(p) + (d < 0 ? -1 : 1))));
                changed();
            }, true);
        }
        Form.row(col, "Hijri date", "Move the Hijri date a day either way to follow your local moon sighting.",
                () -> days(Prefs.num(Prefs.HIJRI_ADJ)) + "   " + String.join(" ", Prayer.hijriParts(Prayer.now().toLocalDate())), d -> {
                    Prefs.set(Prefs.HIJRI_ADJ, Math.max(-2, Math.min(2, Prefs.num(Prefs.HIJRI_ADJ) + (d < 0 ? -1 : 1))));
                }, true);
        Form.toggle(col, "24-hour clock", null, Prefs.CLOCK_24, this::changed);

        Form.header(col, "Adhan");
        Form.toggle(col, "Adhan at prayer times", "A banner over whatever is on screen while the TV is on. Video pauses and carries on after.",
                Prefs.ADHAN, this::changed);
        Form.row(col, "Sound", null, () -> Prefs.on(Prefs.ADHAN_SOUND) ? "Short adhan (12 s)" : "Banner only, silent",
                d -> Prefs.set(Prefs.ADHAN_SOUND, !Prefs.on(Prefs.ADHAN_SOUND)), true);
        for (int k : Prayer.FIVE) {
            final int p = k;
            Form.row(col, "    " + Prayer.NAMES[k], null, () -> Prefs.adhanFor(p) ? "On" : "Off",
                    d -> Prefs.adhanFor(p, d == 0 ? !Prefs.adhanFor(p) : d > 0), false);
        }
        Form.action(col, "Try it now", "Plays the adhan with the banner. Back or OK stops it.", null, () -> {
            if (!Adhan.play(Prayer.DHUHR, true, false)) {
                android.widget.Toast.makeText(this, "The adhan needs Bayt's accessibility service, which install.sh turns on. See the README.",
                        android.widget.Toast.LENGTH_LONG).show();
            }
        });

        Form.header(col, "Home screen");
        Form.toggle(col, "Prayer times bar", null, Prefs.ROW_PRAYERS, null);
        Form.toggle(col, "Quran and Adhkar", "Reciters from Jellyfin libraries named Quran…; Adhkar videos.", Prefs.ROW_QURAN, null);
        Form.toggle(col, "Library", null, Prefs.ROW_LIBRARY, null);
        Form.toggle(col, "Continue watching", null, Prefs.ROW_RESUME, null);
        Form.toggle(col, "Next up", null, Prefs.ROW_NEXT_UP, null);
        Form.toggle(col, "Recently added", null, Prefs.ROW_LATEST, null);
        Form.toggle(col, "Something new tonight", "A few unwatched picks at random.", Prefs.ROW_DISCOVER, null);
        Form.toggle(col, "Live TV", null, Prefs.ROW_LIVE, null);
        Form.toggle(col, "    YouTube channels", "Adds Al Mashhad (Arabic news) and Dot TV (Lebanon) to Live TV. Plays in the SmartTube app.",
                Prefs.LIVE_YOUTUBE, null);

        Form.header(col, "Fire TV");
        Form.toggle(col, "Home button opens Bayt", "Off: Home goes to Amazon's screen; Bayt stays in your apps.", Prefs.HOME_BUTTON, null);
        Form.toggle(col, "Waking the stick opens Bayt", "Also asks the TV to switch to the stick (HDMI-CEC).", Prefs.WAKE_HOME, null);
        Form.toggle(col, "Close apps while asleep", "5 minutes after the stick sleeps, close apps left open, to free memory.",
                Prefs.JANITOR, null);
        Form.action(col, "Fire TV settings", null, null, () -> Guard.settings(this));
        Form.action(col, "Amazon home screen", null, null, () -> Guard.amazon(this));
        Form.note(col, "Bayt accessibility service: " + (Guard.running != null ? "on" : "off — run install.sh (see README)")
                + "   ·   Bayt " + version());
        built = true;
    }

    private void changed() {
        Adhan.schedule(this);
        Form.refresh(col);
    }

    private String today() {
        LocalTime[] t = Prayer.times(Prayer.now().toLocalDate());
        if (t == null) return "Set a location";
        StringBuilder s = new StringBuilder();
        for (int k : Prayer.FIVE) s.append(s.length() > 0 ? "  " : "").append(Prayer.clock(t[k]).replace(" AM", "").replace(" PM", ""));
        return s.toString();
    }

    private static String minutes(int m) {
        return m == 0 ? "On time" : (m > 0 ? "+" : "−") + Math.abs(m) + " min";
    }

    private static String days(int d) {
        return d == 0 ? "As calculated" : (d > 0 ? "+" : "−") + Math.abs(d) + (Math.abs(d) == 1 ? " day" : " days");
    }

    private String version() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "";
        }
    }
}
