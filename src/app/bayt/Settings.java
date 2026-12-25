package app.bayt;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Bayt's own settings, all changed with the remote. A menu of sections on the left; the section under
 * the cursor shows on the right. Right or OK goes in, Left or Back returns to the menu, and OK changes
 * the setting under the cursor. Opened from the Settings tile in the Apps row or the Menu button (☰) on
 * the home screen.
 */
public class Settings extends Activity {
    /** Tells the home screen to rebuild when it comes back. */
    static volatile boolean changed;

    private static final class Section {
        final String name, about;
        final Runnable fill;
        Section(String name, String about, Runnable fill) { this.name = name; this.about = about; this.fill = fill; }
    }

    private final List<Section> sections = new ArrayList<>();
    private final List<View> menu = new ArrayList<>();
    private LinearLayout col;   // the open section's rows
    private ScrollView pane;
    private int open = -1;
    private boolean swapping;   // rows are being replaced: ignore where the focus lands meanwhile
    private int pickedFrom = -1; // the row a list of choices was opened from; -1 when none is open

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Jf.init(this);
        sections.add(new Section("Jellyfin", "Where your films, series, Quran and Live TV come from.", this::jellyfin));
        sections.add(new Section("Prayer times", "Compare Today with your mosque's timetable.", this::prayers));
        sections.add(new Section("Fine-tune times", "Move a prayer by a few minutes, or the Hijri date by a day.", this::tune));
        sections.add(new Section("Adhan", "A banner over whatever is on screen. Video pauses and carries on after.", this::adhan));
        sections.add(new Section("Home screen", "Choose what the home screen shows.", this::home));
        sections.add(new Section("Fire TV", "How Bayt behaves on this stick.", this::fireTv));
        build();
    }

    @Override protected void onResume() {
        super.onResume();
        // Back from the server, sign-in or location screens: show what changed.
        Jf.init(this);
        Form.refresh(col);
        changed = true;
    }

    private void build() {
        LinearLayout root = new LinearLayout(this);
        root.setBackground(Ui.gradient(GradientDrawable.Orientation.TL_BR, 0xFF132036, 0xFF05080E));
        root.setPadding(Ui.dp(this, 48), 0, Ui.dp(this, 48), 0);

        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setPadding(0, Ui.dp(this, 36), 0, Ui.dp(this, 28));
        TextView t = Ui.plain(this, 28, Ui.TEXT, Ui.BOLD);
        t.setText("Settings");
        t.setPadding(Ui.dp(this, 16), 0, 0, Ui.dp(this, 22));
        side.addView(t);
        for (int i = 0; i < sections.size(); i++) {
            final int at = i;
            TextView m = Ui.plain(this, 16, Ui.TEXT, Ui.MEDIUM);
            m.setText(sections.get(i).name);
            m.setGravity(Gravity.CENTER_VERTICAL);
            m.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), 0);
            m.setFocusable(true);
            StateListDrawable all = new StateListDrawable();
            all.addState(new int[] {android.R.attr.state_focused}, Form.focused(this));
            all.addState(new int[] {android.R.attr.state_selected}, Ui.round(0xFF1B2B47, Ui.dp(this, 12)));
            all.addState(new int[] {}, Ui.round(0, Ui.dp(this, 12)));
            m.setBackground(all);
            m.setOnFocusChangeListener((v, has) -> { if (has && !swapping) show(at); });
            m.setOnClickListener(v -> enter(0));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 46));
            lp.bottomMargin = Ui.dp(this, 4);
            side.addView(m, lp);
            menu.add(m);
        }
        side.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1));
        TextView keys = Ui.text(this, 12, Ui.DIM, Typeface.DEFAULT);
        keys.setText("OK changes a setting.\nBack returns to this menu.");
        keys.setLineSpacing(Ui.dp(this, 3), 1f);
        keys.setPadding(Ui.dp(this, 16), 0, 0, 0);
        side.addView(keys);
        root.addView(side, new LinearLayout.LayoutParams(Ui.dp(this, 228), -1));

        pane = new ScrollView(this) {
            @Override public boolean executeKeyEvent(KeyEvent e) { return false; } // onKeyDown moves between rows
        };
        pane.setVerticalScrollBarEnabled(false);
        pane.setFocusable(false);
        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, Ui.dp(this, 40), 0, Ui.dp(this, 40));
        pane.addView(col, new ScrollView.LayoutParams(-1, -2));
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(0, -1, 1);
        pp.leftMargin = Ui.dp(this, 36);
        root.addView(pane, pp);
        setContentView(root);
        show(0);
        menu.get(0).requestFocus();
    }

    // --- moving around --------------------------------------------------------------------

    private void show(int i) {
        if (open == i && pickedFrom < 0) return;
        open = i;
        pickedFrom = -1;
        for (int k = 0; k < menu.size(); k++) {
            menu.get(k).setSelected(k == i);
            ((TextView) menu.get(k)).setTextColor(k == i ? Ui.GOLD : Ui.TEXT);
        }
        title(sections.get(i).name, sections.get(i).about);
        sections.get(i).fill.run();
    }

    private void title(String name, String about) {
        col.removeAllViews();
        pane.scrollTo(0, 0);
        TextView t = Ui.plain(this, 20, Ui.TEXT, Ui.BOLD);
        t.setText(name);
        t.setPadding(Ui.dp(this, 20), 0, 0, 0);
        col.addView(t);
        TextView s = Ui.text(this, 13, Ui.DIM, Typeface.DEFAULT);
        s.setText(about);
        s.setPadding(Ui.dp(this, 20), Ui.dp(this, 7), 0, Ui.dp(this, 16));
        col.addView(s);
    }

    private List<View> rows() {
        List<View> l = new ArrayList<>();
        for (int i = 0; i < col.getChildCount(); i++) if (col.getChildAt(i).isFocusable()) l.add(col.getChildAt(i));
        return l;
    }

    private void enter(int row) {
        List<View> l = rows();
        if (l.isEmpty()) return;
        l.get(Math.max(0, Math.min(row, l.size() - 1))).requestFocus();
        if (row <= 0) pane.smoothScrollTo(0, 0);
        else if (row >= l.size() - 1) pane.post(() -> pane.smoothScrollTo(0, col.getHeight()));
    }

    /** One step back: from a list of choices to its section, from a section to the menu. */
    private boolean back() {
        if (pickedFrom >= 0) {
            final int row = pickedFrom;
            swapping = true;
            show(open);
            col.post(() -> { swapping = false; enter(row); });
            return true;
        }
        if (menu.contains(getCurrentFocus())) return false;
        menu.get(open).requestFocus();
        pane.smoothScrollTo(0, 0);
        return true;
    }

    @Override public void onBackPressed() {
        if (!back()) super.onBackPressed();
    }

    /** Reached only when the row itself didn't use the key (a number being changed keeps Left and Right). */
    @Override public boolean onKeyDown(int code, KeyEvent e) {
        View f = getCurrentFocus();
        int m = menu.indexOf(f), r = rows().indexOf(f);
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
                int d = code == KeyEvent.KEYCODE_DPAD_UP ? -1 : 1;
                if (m >= 0) menu.get(Math.max(0, Math.min(menu.size() - 1, m + d))).requestFocus();
                else if (r >= 0) enter(r + d);
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (m >= 0) enter(0);
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (r >= 0) back();
                return true;
            default:
                return super.onKeyDown(code, e);
        }
    }

    /** A choice: OK lists the options, with the current one marked. */
    private void choice(String label, String hint, String key, String[][] options) {
        final View[] self = new View[1];
        self[0] = Form.action(col, label, hint, () -> Prayer.label(options, Prefs.str(key, options[0][0])), () -> {
            pickedFrom = rows().indexOf(self[0]);
            swapping = true;
            title(label, hint);
            String cur = Prefs.str(key, options[0][0]);
            int at = 0;
            for (int i = 0; i < options.length; i++) {
                final String value = options[i][0];
                if (value.equals(cur)) at = i;
                Form.action(col, options[i][1], null, () -> value.equals(Prefs.str(key, options[0][0])) ? "✓" : " ", () -> {
                    Prefs.set(key, value);
                    changed();
                    back();
                });
            }
            final int now = at;
            col.post(() -> { swapping = false; enter(now); });
        });
    }

    // --- sections -------------------------------------------------------------------------

    private void jellyfin() {
        Form.action(col, "Server", null, () -> Jf.server().isEmpty() ? "Not connected" : Jf.server().replaceFirst("^https?://", ""),
                () -> startActivity(new Intent(this, Server.class)));
        Form.action(col, "Account", "Quick Connect from your phone, or username and password.",
                () -> Jf.userName != null ? Jf.userName : "Sign in", () -> {
                    if (Jf.server().isEmpty()) startActivity(new Intent(this, Server.class));
                    else startActivity(new Intent(this, SignIn.class));
                });
    }

    private void prayers() {
        Form.info(col, "Today", null, this::today);
        Form.action(col, "Location", null, () -> Prayer.ready() ? Prefs.str(Prefs.PLACE, "Set") : "Not set",
                () -> startActivity(new Intent(this, Place.class)));
        choice("Calculation method", "The angles used for Fajr and Isha.", Prefs.METHOD, Prayer.METHODS);
        choice("Asr", "Hanafi Asr is later (shadow twice an object's length).", Prefs.MADHAB, Prayer.MADHABS);
        choice("Far north or south", "How Fajr and Isha are found where twilight lasts all night in summer.",
                Prefs.HIGH_LAT, Prayer.HIGH_LAT);
        Form.toggle(col, "24-hour clock", null, Prefs.CLOCK_24, this::changed);
    }

    private void tune() {
        Form.info(col, "Today", null, this::today);
        for (int k : new int[] {Prayer.FAJR, Prayer.SUNRISE, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA}) {
            final int p = k;
            Form.row(col, Prayer.NAMES[k], null, () -> minutes(Prefs.offset(p)), d -> {
                Prefs.offset(p, Math.max(-60, Math.min(60, Prefs.offset(p) + (d < 0 ? -1 : 1))));
                changed();
            }, true);
        }
        Form.row(col, "Hijri date", "To follow your local moon sighting.",
                () -> days(Prefs.num(Prefs.HIJRI_ADJ)) + "   " + String.join(" ", Prayer.hijriParts(Prayer.now().toLocalDate())), d -> {
                    Prefs.set(Prefs.HIJRI_ADJ, Math.max(-2, Math.min(2, Prefs.num(Prefs.HIJRI_ADJ) + (d < 0 ? -1 : 1))));
                }, true);
    }

    private void adhan() {
        Form.toggle(col, "Adhan at prayer times", "Only while the TV is on.", Prefs.ADHAN, this::changed);
        Form.toggle(col, "Sound", "A short adhan, 12 seconds. Off: a silent banner.", Prefs.ADHAN_SOUND, null);
        for (int k : Prayer.FIVE) {
            final int p = k;
            Form.toggle(col, Prayer.NAMES[k], null, () -> Prefs.adhanFor(p), on -> Prefs.adhanFor(p, on));
        }
        Form.action(col, "Try it now", "Back or OK stops it.", null, () -> {
            if (!Adhan.play(Prayer.DHUHR, true, false)) {
                android.widget.Toast.makeText(this, "The adhan needs Bayt's accessibility service, which install.sh turns on. See the README.",
                        android.widget.Toast.LENGTH_LONG).show();
            }
        });
    }

    private void home() {
        Form.toggle(col, "Prayer times bar", null, Prefs.ROW_PRAYERS, null);
        Form.toggle(col, "Quran and Adhkar", "Reciters from Jellyfin libraries named Quran…; Adhkar videos.", Prefs.ROW_QURAN, null);
        Form.toggle(col, "Library", null, Prefs.ROW_LIBRARY, null);
        Form.toggle(col, "Continue watching", null, Prefs.ROW_RESUME, null);
        Form.toggle(col, "Next up", null, Prefs.ROW_NEXT_UP, null);
        Form.toggle(col, "Recently added", null, Prefs.ROW_LATEST, null);
        Form.toggle(col, "Something new tonight", "A few unwatched picks at random.", Prefs.ROW_DISCOVER, null);
        Form.toggle(col, "Live TV", null, Prefs.ROW_LIVE, null);
        Form.toggle(col, "YouTube channels in Live TV", "Al Mashhad (Arabic news) and Dot TV (Lebanon). They play in the SmartTube app.",
                Prefs.LIVE_YOUTUBE, null);
    }

    private void fireTv() {
        Form.toggle(col, "Home button opens Bayt", "Off: Home goes to Amazon's screen; Bayt stays in your apps.", Prefs.HOME_BUTTON, null);
        Form.toggle(col, "Waking the stick opens Bayt", "Also asks the TV to switch to the stick (HDMI-CEC).", Prefs.WAKE_HOME, null);
        Form.toggle(col, "Close apps while asleep", "5 minutes after the stick sleeps, close apps left open, to free memory.",
                Prefs.JANITOR, null);
        Form.action(col, "Fire TV settings", null, null, () -> Guard.settings(this));
        Form.action(col, "Amazon home screen", null, null, () -> Guard.amazon(this));
        Form.note(col, "Bayt accessibility service: " + (Guard.running != null ? "on" : "off — run install.sh (see README)")
                + "   ·   Bayt " + version());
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
