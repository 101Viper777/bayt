package app.bayt;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Sets the location prayer times are worked out for. Three ways: search for a city (Open-Meteo's free
 * geocoder), the city of the internet connection (ipapi.co), or coordinates typed in. Only the search
 * words, or the connection itself, go out; the times are then computed on the stick.
 */
public class Place extends Activity {
    private final Handler main = new Handler(Looper.getMainLooper());
    private LinearLayout results;
    private TextView status;
    private EditText city, lat, lng;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Prefs.set(Prefs.ASKED_PLACE, true);
        LinearLayout col = Form.screen(this, "Your location",
                "Prayer times are worked out on this stick from where you are. Search for your city, "
                        + "or enter its coordinates.");
        if (Prayer.ready()) Form.note(col, "Now: " + Prefs.str(Prefs.PLACE, "") + "  (" + Prefs.str(Prefs.LAT, "") + ", " + Prefs.str(Prefs.LNG, "") + ")");

        Form.header(col, "Search");
        city = Form.field(this, "City or suburb", Form.TEXT);
        Form.fieldLine(col, city, Form.button(this, "Search", this::search));
        city.setOnEditorActionListener((v, id, e) -> { search(); return true; });
        status = Form.status(col);
        results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        col.addView(results);

        Form.header(col, "Or detect it");
        Form.action(col, "Use my internet connection's location", "Asks ipapi.co once which city your connection is in. "
                + "Usually right to the city; check the times against your mosque.", null, this::detect);

        Form.header(col, "Or enter coordinates");
        LinearLayout two = new LinearLayout(this);
        lat = Form.field(this, "Latitude, e.g. -33.87", Form.NUMBER);
        lng = Form.field(this, "Longitude, e.g. 151.21", Form.NUMBER);
        two.addView(lat, new LinearLayout.LayoutParams(0, Ui.dp(this, 50), 1));
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(0, Ui.dp(this, 50), 1);
        gap.leftMargin = Ui.dp(this, 12);
        two.addView(lng, gap);
        col.addView(two);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(Ui.dp(this, 200), Ui.dp(this, 50));
        bp.topMargin = Ui.dp(this, 10);
        col.addView(Form.button(this, "Use coordinates", this::coordinates), bp);
        Form.note(col, "Typed coordinates use the stick's own time zone (Fire TV Settings › Preferences › Date & Time).");
        city.requestFocus();
    }

    private void search() {
        final String q = city.getText().toString().trim();
        if (q.isEmpty()) { status.setText("Type a city first."); return; }
        status.setText("Searching…");
        new Thread(() -> {
            try {
                JSONObject r = fetch("https://geocoding-api.open-meteo.com/v1/search?count=8&language=en&format=json&name=" + Jf.enc(q));
                final JSONArray a = r.optJSONArray("results");
                main.post(() -> show(a));
            } catch (Exception e) {
                main.post(() -> status.setText("Couldn't search: " + e.getMessage()));
            }
        }, "Bayt place search").start();
    }

    private void show(JSONArray a) {
        results.removeAllViews();
        if (a == null || a.length() == 0) { status.setText("No places found. Try another spelling, or a nearby city."); return; }
        status.setText("Choose your place:");
        View first = null;
        for (int i = 0; i < a.length(); i++) {
            final JSONObject o = a.optJSONObject(i);
            String where = join(o.optString("admin1", null), o.optString("country", null));
            View r = Form.action(results, o.optString("name"), where, () -> "Choose", () ->
                    save(join(o.optString("name"), o.optString("country", null)), o.optDouble("latitude"), o.optDouble("longitude"),
                            o.optString("timezone", null), o.optString("country_code", null)));
            if (first == null) first = r;
        }
        first.requestFocus();
    }

    private void detect() {
        status.setText("Asking for this connection's location…");
        new Thread(() -> {
            try {
                JSONObject o = fetch("https://ipapi.co/json/");
                if (!o.has("latitude")) throw new Exception(o.optString("reason", "no answer"));
                main.post(() -> save(join(o.optString("city", null), o.optString("country_name", null)), o.optDouble("latitude"),
                        o.optDouble("longitude"), o.optString("timezone", null), o.optString("country_code", null)));
            } catch (Exception e) {
                main.post(() -> status.setText("Couldn't detect the location (" + e.getMessage() + "). Search for your city instead."));
            }
        }, "Bayt place detect").start();
    }

    private void coordinates() {
        try {
            double la = Double.parseDouble(lat.getText().toString().trim()), lo = Double.parseDouble(lng.getText().toString().trim());
            if (Math.abs(la) > 90 || Math.abs(lo) > 180) throw new NumberFormatException();
            save(String.format(Locale.ROOT, "%.4f, %.4f", la, lo), la, lo, null, null);
        } catch (NumberFormatException e) {
            status.setText("Latitude is -90 to 90 and longitude -180 to 180, e.g. -33.87 and 151.21.");
        }
    }

    private void save(String name, double la, double lo, String zone, String country) {
        Prefs.set(Prefs.PLACE, name);
        Prefs.set(Prefs.LAT, String.format(Locale.ROOT, "%.4f", la));
        Prefs.set(Prefs.LNG, String.format(Locale.ROOT, "%.4f", lo));
        Prefs.set(Prefs.ZONE, zone);
        // A sensible calculation method for the country, unless one was already chosen in Settings.
        String m = country != null && Prefs.str(Prefs.METHOD, null) == null ? methodFor(country) : null;
        if (m != null) Prefs.set(Prefs.METHOD, m);
        Adhan.schedule(this);
        finish();
    }

    /** The method most mosques in a country follow; Muslim World League elsewhere. */
    static String methodFor(String cc) {
        switch (cc.toUpperCase(Locale.ROOT)) {
            case "US": case "CA": return "NORTH_AMERICA";
            case "SA": case "YE": case "BH": case "OM": return "UMM_AL_QURA";
            case "EG": case "SD": case "LY": case "SY": case "LB": case "IQ": case "JO": case "PS": return "EGYPTIAN";
            case "PK": case "IN": case "BD": case "AF": return "KARACHI";
            case "AE": return "DUBAI";
            case "QA": return "QATAR";
            case "KW": return "KUWAIT";
            case "SG": case "MY": case "ID": case "BN": return "SINGAPORE";
            case "GB": return "MOON_SIGHTING_COMMITTEE";
            default: return "MUSLIM_WORLD_LEAGUE";
        }
    }

    private static String join(String a, String b) {
        if (a == null || a.isEmpty()) return b == null ? "" : b;
        return b == null || b.isEmpty() ? a : a + ", " + b;
    }

    private static JSONObject fetch(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(6000);
        c.setReadTimeout(8000);
        c.setRequestProperty("User-Agent", "Bayt");
        try (InputStream in = c.getResponseCode() < 400 ? c.getInputStream() : c.getErrorStream()) {
            return new JSONObject(new String(Jf.read(in), StandardCharsets.UTF_8));
        } finally {
            c.disconnect();
        }
    }

    @Override protected void onDestroy() {
        main.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
