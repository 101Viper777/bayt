package app.bayt;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Everything the household can change, kept on the stick (Settings screen). Defaults are what a new
 * install starts with; nothing here is ever sent anywhere.
 */
final class Prefs {
    // Jellyfin
    static final String SERVER = "server";            // e.g. http://192.168.1.20:8096; "" = not set up
    static final String SKIP_JELLYFIN = "skip_jf";    // "use Bayt without Jellyfin" chosen at setup
    // Prayer times
    static final String PLACE = "place", LAT = "lat", LNG = "lng", ZONE = "zone";
    static final String METHOD = "method", MADHAB = "madhab", HIGH_LAT = "high_lat", HIJRI_ADJ = "hijri_adj";
    static final String ASKED_PLACE = "asked_place";
    static final String CLOCK_24 = "clock24";
    // Adhan
    static final String ADHAN = "adhan", ADHAN_SOUND = "adhan_sound";
    // Home screen rows
    static final String ROW_PRAYERS = "row_prayers", ROW_QURAN = "row_quran", ROW_LIBRARY = "row_library",
            ROW_RESUME = "row_resume", ROW_NEXT_UP = "row_next_up", ROW_LATEST = "row_latest",
            ROW_DISCOVER = "row_discover", ROW_LIVE = "row_live";
    static final String LIVE_YOUTUBE = "live_youtube"; // off unless chosen: it contacts YouTube
    // Fire TV behaviour
    static final String HOME_BUTTON = "home_button", WAKE_HOME = "wake_home", JANITOR = "janitor";

    private static SharedPreferences p;

    static void init(Context c) {
        if (p == null) p = c.getApplicationContext().getSharedPreferences("bayt", Context.MODE_PRIVATE);
    }

    static boolean on(String key) {
        return p.getBoolean(key, !CLOCK_24.equals(key) && !SKIP_JELLYFIN.equals(key) && !ASKED_PLACE.equals(key)
                && !LIVE_YOUTUBE.equals(key));
    }

    static void set(String key, boolean v) { p.edit().putBoolean(key, v).apply(); }

    static String str(String key, String def) { return p.getString(key, def); }

    static void set(String key, String v) {
        if (v == null) p.edit().remove(key).apply(); else p.edit().putString(key, v).apply();
    }

    static int num(String key) { return p.getInt(key, 0); }

    static void set(String key, int v) { p.edit().putInt(key, v).apply(); }

    /** Adhan on for one prayer (Prayer.FAJR..ISHA). */
    static boolean adhanFor(int prayer) { return p.getBoolean("adhan_" + prayer, true); }

    static void adhanFor(int prayer, boolean v) { p.edit().putBoolean("adhan_" + prayer, v).apply(); }

    /** Minutes added to one prayer's calculated time, to match a local mosque. */
    static int offset(int prayer) { return p.getInt("adj_" + prayer, 0); }

    static void offset(int prayer, int v) { p.edit().putInt("adj_" + prayer, v).apply(); }

    /** The Jellyfin server: the one set on the stick, else the one built in from .env (JELLYFIN_URL). */
    static String server() {
        String s = p.getString(SERVER, null);
        return s != null ? s : Config.SERVER;
    }

    private Prefs() {}
}
