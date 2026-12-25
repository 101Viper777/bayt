package app.bayt;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Bayt's home screen. */
public class Home extends Activity {
    static volatile boolean inFront;
    /** First-run screens are offered once per start of the app, never forced again and again. */
    private static boolean askedServer, askedSignIn;

    private final Handler main = new Handler(Looper.getMainLooper());
    private ImageView backdrop;
    private TextView clock, ampm, dateLine, hijriLine, tomorrowTag, title, meta, overview;
    private LinearLayout prayers;
    private LinearLayout rows;
    private ScrollView scroller;
    private View firstCard;
    private Runnable pendingHero;
    private String backdropUrl;
    private long loadedAt;

    // ---- data -------------------------------------------------------------------------------

    /** Everything the hero area shows for a focused card. */
    static final class Hero {
        String overline, title, meta, overview, backdrop;
        Hero(String overline, String title, String meta, String overview, String backdrop) {
            this.overline = overline; this.title = title; this.meta = meta; this.overview = overview; this.backdrop = backdrop;
        }
    }

    static final class Data {
        JSONObject adhkarSeries;
        final List<JSONObject> morning = new ArrayList<>(), evening = new ArrayList<>();
        final List<Reader.Info> readers = new ArrayList<>();
        final List<JSONObject> views = new ArrayList<>();
        final java.util.Map<String, JSONObject> newest = new java.util.HashMap<>(); // library id -> newest item
        JSONArray resume = new JSONArray(), nextUp = new JSONArray(), latest = new JSONArray(),
                discover = new JSONArray(), channels = new JSONArray();
        String error;
    }

    // ---- lifecycle ------------------------------------------------------------------------

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Jf.init(this);
        setContentView(build());
        tick();
        load();
    }

    @Override protected void onResume() {
        super.onResume();
        inFront = true;
        getWindow().getDecorView().post(Guard::shown);
        tick();
        // Refresh "Continue watching" and friends when coming back after a while.
        Janitor.amazon(this);
        Adhan.schedule(this);
        // First run: connect to Jellyfin (or skip), sign in, then set the location for prayer times.
        if (Jf.server().isEmpty() && !Prefs.on(Prefs.SKIP_JELLYFIN) && !askedServer) {
            askedServer = true;
            startActivity(new Intent(this, Server.class));
        } else if (!Prayer.ready() && !Prefs.on(Prefs.ASKED_PLACE)) {
            startActivity(new Intent(this, Place.class));
        }
        // Back from Settings or sign-in: rebuild with what changed. Otherwise refresh "Continue watching"
        // and friends after a while.
        if (SignIn.changed || Settings.changed) { SignIn.changed = false; Settings.changed = false; Jf.init(this); load(); }
        else if (System.currentTimeMillis() - loadedAt > 60_000) load();
    }

    @Override public void onWindowFocusChanged(boolean has) {
        super.onWindowFocusChanged(has);
        View f = getCurrentFocus();
        if (has && firstCard != null && (f == null || f == getWindow().getDecorView())) firstCard.requestFocusFromTouch();
    }

    @Override protected void onPause() {
        super.onPause();
        inFront = false;
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        // Home pressed while already here: back to the top.
        scroller.smoothScrollTo(0, 0);
        if (firstCard != null) firstCard.requestFocusFromTouch();
    }

    @Override public void onBackPressed() {
        scroller.smoothScrollTo(0, 0);
        if (firstCard != null) firstCard.requestFocusFromTouch();
    }

    @Override public boolean onKeyDown(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_MENU) { startActivity(new Intent(this, Settings.class)); return true; }
        return super.onKeyDown(code, e);
    }

    // ---- layout -----------------------------------------------------------------------------

    private View build() {
        Context c = this;
        FrameLayout root = new FrameLayout(c);
        root.setBackgroundColor(Ui.BG);

        backdrop = new ImageView(c);
        backdrop.setScaleType(ImageView.ScaleType.CENTER_CROP);
        int art = Ui.dp(c, 330); // the backdrop covers the top of the screen only
        root.addView(backdrop, Ui.flp(-1, art, Gravity.TOP));
        View left = new View(c);
        left.setBackground(Ui.gradient(GradientDrawable.Orientation.LEFT_RIGHT, 0xF50A111C, 0xB30A111C, 0x000A111C));
        root.addView(left, Ui.flp(-1, art, Gravity.TOP));
        View fade = new View(c);
        fade.setBackground(Ui.gradient(GradientDrawable.Orientation.BOTTOM_TOP, 0xFF0A111C, 0x000A111C));
        root.addView(fade, Ui.flp(-1, Ui.dp(c, 150), Gravity.TOP));
        ((FrameLayout.LayoutParams) fade.getLayoutParams()).topMargin = art - Ui.dp(c, 150);

        LinearLayout page = new LinearLayout(c);
        page.setOrientation(LinearLayout.VERTICAL);
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));

        // Top bar: clock and dates on the left, the day's five prayers on the right.
        View topFade = new View(c);
        topFade.setBackground(Ui.gradient(GradientDrawable.Orientation.TOP_BOTTOM, 0xD90A111C, 0x000A111C));
        root.addView(topFade, root.indexOfChild(page), Ui.flp(-1, Ui.dp(c, 150), Gravity.TOP)); // behind the text
        LinearLayout bar = new LinearLayout(c);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(c, 32), Ui.dp(c, 18), Ui.dp(c, 26), 0);
        LinearLayout when = new LinearLayout(c);
        when.setOrientation(LinearLayout.VERTICAL);
        LinearLayout time = new LinearLayout(c);
        time.setGravity(Gravity.BOTTOM);
        clock = Ui.plain(c, 24, Ui.TEXT, Ui.MEDIUM);
        ampm = Ui.plain(c, 11, Ui.DIM, Ui.MEDIUM);
        ampm.setPadding(Ui.dp(c, 4), 0, 0, Ui.dp(c, 3));
        time.addView(clock);
        time.addView(ampm);
        when.addView(time);
        LinearLayout dates = new LinearLayout(c);
        dates.setPadding(0, Ui.dp(c, 2), 0, 0);
        dateLine = Ui.plain(c, 14, Ui.DIM, Typeface.DEFAULT);
        TextView dot = Ui.plain(c, 14, Ui.FAINT, Typeface.DEFAULT);
        dot.setText("  ·  ");
        hijriLine = Ui.plain(c, 14, Ui.GOLD, Typeface.DEFAULT);
        hijriLine.setTextDirection(View.TEXT_DIRECTION_RTL);
        dates.addView(dateLine);
        dates.addView(dot);
        dates.addView(hijriLine);
        when.addView(dates);
        bar.addView(when);
        bar.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1));
        tomorrowTag = Ui.plain(c, 9.5f, Ui.FAINT, Ui.MEDIUM);
        tomorrowTag.setText("Tomorrow");
        tomorrowTag.setPadding(0, 0, Ui.dp(c, 10), 0);
        bar.addView(tomorrowTag);
        prayers = new LinearLayout(c);
        prayers.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(prayers);
        page.addView(bar);

        // Hero: what the focused card is about.
        LinearLayout hero = new LinearLayout(c);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(Ui.dp(c, 48), Ui.dp(c, 30), Ui.dp(c, 48), 0);
        title = Ui.text(c, 32, Ui.TEXT, Ui.BOLD);
        title.setMaxLines(1);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setPadding(0, Ui.dp(c, 8), 0, 0);
        meta = Ui.line(c, 12.5f, Ui.DIM, Ui.MEDIUM);
        meta.setPadding(0, Ui.dp(c, 8), 0, 0);
        overview = Ui.text(c, 13, Ui.DIM, Typeface.DEFAULT);
        overview.setMaxLines(3);
        overview.setEllipsize(TextUtils.TruncateAt.END);
        overview.setLineSpacing(Ui.dp(c, 3), 1f);
        overview.setPadding(0, Ui.dp(c, 10), 0, 0);
        for (TextView t : new TextView[] {title, meta, overview}) {
            t.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
            t.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL); // absolute left: Arabic titles too
        }
        hero.addView(title, Ui.lp(Ui.dp(c, 580), Ui.dp(c, 50)));
        hero.addView(meta, Ui.lp(Ui.dp(c, 580), Ui.dp(c, 26)));
        hero.addView(overview, Ui.lp(Ui.dp(c, 540), Ui.dp(c, 66)));
        page.addView(hero, Ui.lp(-1, Ui.dp(c, 168)));

        scroller = new ScrollView(c);
        scroller.setVerticalScrollBarEnabled(false);
        scroller.setFocusable(false); // the cards take focus, never the list itself
        // Rows are clipped at the top of their area, so they never draw over the hero text.
        scroller.setClipToPadding(true);
        scroller.setPadding(0, 0, 0, 0);
        scroller.setSmoothScrollingEnabled(true);
        rows = new LinearLayout(c);
        rows.setOrientation(LinearLayout.VERTICAL);
        rows.setClipChildren(false);
        rows.setPadding(0, 0, 0, Ui.dp(this, 260)); // lets the last rows scroll up to the top
        scroller.addView(rows);
        page.addView(scroller, new LinearLayout.LayoutParams(-1, 0, 1));

        showHero(new Hero("BAYT", "As-salamu alaykum", null, null, null));
        return root;
    }

    // ---- clock and prayer ------------------------------------------------------------------

    private final Runnable ticker = this::tick;

    private void tick() {
        main.removeCallbacks(ticker);
        LocalDateTime now = Prayer.now();
        boolean h24 = Prefs.on(Prefs.CLOCK_24);
        clock.setText(now.format(DateTimeFormatter.ofPattern(h24 ? "HH:mm" : "h:mm")));
        ampm.setText(h24 ? "" : now.format(DateTimeFormatter.ofPattern("a", Locale.ENGLISH)).toUpperCase(Locale.ROOT));
        dateLine.setText(now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)));
        String[] h = Prayer.hijriParts(now.toLocalDate());
        hijriLine.setText(h[0] + " " + h[1]);

        prayers.removeAllViews();
        tomorrowTag.setVisibility(View.GONE);
        main.postDelayed(ticker, 60_000 - (System.currentTimeMillis() % 60_000) + 200);
        if (!Prefs.on(Prefs.ROW_PRAYERS)) return;
        Object[] next = Prayer.next(now);
        if (next == null) {
            TextView set = Ui.plain(this, 12, Ui.DIM, Ui.MEDIUM);
            set.setText("Set your location for prayer times:  ☰ Menu  ›  Location");
            prayers.addView(set);
            return;
        }
        int ni = (Integer) next[0];
        LocalDateTime at = (LocalDateTime) next[1];
        boolean tomorrow = at.toLocalDate().isAfter(now.toLocalDate());
        LocalTime[] t = Prayer.times(at.toLocalDate());
        long mins = Math.max(0, Duration.between(now, at).toMinutes() + 1);
        String in = mins >= 60 ? "in " + mins / 60 + "h " + mins % 60 + "m" : "in " + mins + "m";
        tomorrowTag.setVisibility(tomorrow ? View.VISIBLE : View.GONE);
        for (int k : Prayer.FIVE) {
            boolean isNext = k == ni, past = !tomorrow && k < ni;
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
            if (isNext) cell.setBackground(Ui.round(0x33D9B25F, Ui.dp(this, 10)));
            TextView n = Ui.plain(this, 9.5f, isNext ? Ui.GOLD : past ? Ui.FAINT : Ui.DIM, Ui.MEDIUM);
            n.setText(Prayer.NAMES[k]);
            TextView v = Ui.plain(this, 13, isNext ? Ui.GOLD : past ? Ui.FAINT : Ui.TEXT, isNext ? Ui.MEDIUM : Typeface.DEFAULT);
            v.setText(Prayer.clock(t[k]));
            v.setPadding(0, Ui.dp(this, 2), 0, 0);
            cell.addView(n);
            cell.addView(v);
            if (isNext) {
                TextView c2 = Ui.plain(this, 8.5f, Ui.GOLD, Typeface.DEFAULT);
                c2.setText(in);
                c2.setPadding(0, Ui.dp(this, 1), 0, 0);
                cell.addView(c2);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 86), -2);
            lp.leftMargin = Ui.dp(this, 4);
            prayers.addView(cell, lp);
        }
    }

    // ---- hero ----------------------------------------------------------------------------------

    private void hero(final Hero h) {
        if (pendingHero != null) main.removeCallbacks(pendingHero);
        pendingHero = () -> showHero(h);
        main.postDelayed(pendingHero, 120);
    }

    private void showHero(Hero h) {
        title.setText(h.title);
        meta.setText(h.meta == null ? "" : h.meta);
        overview.setText(h.overview == null ? "" : h.overview);
        String url = h.backdrop;
        if (url == null || url.equals(backdropUrl)) return;
        backdropUrl = url;
        Img.get(url, true, bm -> {
            if (bm == null || !url.equals(backdropUrl)) return;
            backdrop.animate().cancel();
            backdrop.animate().alpha(0f).setDuration(110).withEndAction(() -> {
                backdrop.setImageBitmap(bm);
                backdrop.animate().alpha(1f).setDuration(260).start();
            }).start();
        });
    }

    // ---- loading -------------------------------------------------------------------------------

    private void load() {
        loadedAt = System.currentTimeMillis();
        if (Jf.server().isEmpty()) {
            showHero(new Hero("BAYT", "As-salamu alaykum", null,
                    "Press ☰ Menu for Settings: connect Jellyfin, set your location, choose the adhan.", null));
            buildRows(new Data());
            return;
        }
        if (!Jf.signedIn()) {
            showHero(new Hero("NOT SIGNED IN", "Sign in to Jellyfin", null, "Use the Account tile in the Apps row, or ☰ Menu › Account.", null));
            buildRows(new Data());
            if (!askedSignIn) { askedSignIn = true; startActivity(new Intent(this, SignIn.class)); }
            return;
        }
        new Thread(() -> {
            Data d = fetch();
            main.post(() -> buildRows(d));
        }, "Bayt load").start();
    }

    private static final String FIELDS = "&Fields=Overview,Genres,ProductionYear,ParentId,SeriesStudio&EnableUserData=true";

    private Data fetch() {
        Data d = new Data();
        String u = Jf.userId;
        try {
            JSONArray v = Jf.items(Jf.get("/Users/" + u + "/Views")); // also tells whether the server answers
            if (Prefs.on(Prefs.ROW_QURAN)) {
                // Adhkar: episodes named for the morning or evening adhkar (in Arabic or English).
                java.util.Set<String> seen = new java.util.HashSet<>();
                for (String term : new String[] {"أذكار", "Adhkar"}) {
                    JSONArray a = Jf.items(Jf.get("/Users/" + u + "/Items?Recursive=true&searchTerm=" + Jf.enc(term)
                            + "&IncludeItemTypes=Episode" + FIELDS));
                    for (int i = 0; i < a.length(); i++) {
                        JSONObject it = a.getJSONObject(i);
                        if (!seen.add(it.optString("Id"))) continue;
                        String n = it.optString("Name");
                        if (n.contains("الصباح") || n.contains("Sabah") || n.contains("Morning")) d.morning.add(it);
                        else if (n.contains("المساء") || n.contains("Masa") || n.contains("Evening")) d.evening.add(it);
                    }
                }
                d.readers.addAll(Reader.Info.all());
            }
            if (Prefs.on(Prefs.ROW_LIBRARY)) {
                // Every library in the user's own Jellyfin order, except Live TV, playlists, collections and
                // the Quran libraries (they have their own row).
                for (int i = 0; i < v.length(); i++) {
                    JSONObject view = v.getJSONObject(i);
                    String type = view.optString("CollectionType", "");
                    if (view.optString("Name").startsWith("Quran") || type.equals("livetv") || type.equals("playlists")
                            || type.equals("boxsets")) continue;
                    d.views.add(view);
                }
                // The newest film or series per library, for the hero behind the library tile.
                for (JSONObject view : d.views) {
                    JSONArray n = Jf.items(Jf.get("/Users/" + u + "/Items?ParentId=" + view.optString("Id")
                            + "&Recursive=true&IncludeItemTypes=Movie,Series&SortBy=DateCreated&SortOrder=Descending"
                            + "&ImageTypes=Backdrop&Limit=1" + FIELDS));
                    if (n.length() > 0) d.newest.put(view.optString("Id"), n.getJSONObject(0));
                }
            }
        } catch (Exception e) {
            d.error = e.getMessage();
            return d;
        }
        if (Prefs.on(Prefs.ROW_RESUME)) try {
            d.resume = Jf.items(Jf.get("/Users/" + u + "/Items/Resume?Limit=12&MediaTypes=Video" + FIELDS));
        } catch (Exception ignored) {}
        if (Prefs.on(Prefs.ROW_NEXT_UP)) try {
            d.nextUp = Jf.items(Jf.get("/Shows/NextUp?userId=" + u + "&Limit=12" + FIELDS));
        } catch (Exception ignored) {}
        if (Prefs.on(Prefs.ROW_LATEST)) try {
            d.latest = Jf.items(Jf.get("/Users/" + u + "/Items/Latest?Limit=18&IncludeItemTypes=Movie,Series" + FIELDS));
        } catch (Exception ignored) {}
        if (Prefs.on(Prefs.ROW_DISCOVER)) try {
            d.discover = Jf.items(Jf.get("/Users/" + u + "/Items?Recursive=true&IncludeItemTypes=Movie,Series&SortBy=Random"
                    + "&Filters=IsUnplayed&Limit=12&HasOverview=true" + FIELDS));
        } catch (Exception ignored) {}
        if (Prefs.on(Prefs.ROW_LIVE)) try {
            d.channels = Jf.items(Jf.get("/LiveTv/Channels?userId=" + u + "&Limit=20&AddCurrentProgram=true"));
        } catch (Exception ignored) {}
        return d;
    }

    private void buildRows(Data d) {
        View keep = getCurrentFocus();
        rows.removeAllViews();
        firstCard = null;
        boolean morning = Prayer.morning(Prayer.now());

        // Apps come first, including the initial remote focus.
        addApps();
        firstCard = firstFocusable(rows);

        // Quran: the two Adhkar videos first (this time of day first), then the reciters.
        List<JSONObject> now = morning ? d.morning : d.evening, later = morning ? d.evening : d.morning;
        if (!d.readers.isEmpty() || !now.isEmpty() || !later.isEmpty()) {
            ViewGroup[] r = Ui.row(this, "Quran", "القرآن الكريم");
            for (JSONObject it : now) Ui.add(r[1], adhkarCard(it, morning));
            for (JSONObject it : later) Ui.add(r[1], adhkarCard(it, !morning));
            for (Reader.Info info : d.readers) {
                String sub = info.seriesId != null && info.artistId != null ? "Video · Audio" : info.seriesId != null ? "Video" : "Audio";
                Hero h = new Hero(null, info.name, sub + (info.surahs > 0 ? " · " + info.surahs + " surahs" : ""), null, info.backdrop);
                View card = Ui.portrait(this, 92, info.portrait, info.name, sub, () -> hero(h), () -> Reader.open(this, info));
                Ui.add(r[1], card);
                if (firstCard == null) firstCard = card;
            }
            add(r[0]);
        }

        // Library: each library opens in the Jellyfin app.
        if (!d.views.isEmpty()) {
            ViewGroup[] r = Ui.row(this, "Library", "المكتبة");
            for (JSONObject v : d.views) {
                String label = v.optString("Name");
                String type = v.optString("CollectionType", "");
                String ar = type.equals("movies") ? "أفلام" : type.equals("tvshows") ? "مسلسلات" : type.equals("music") ? "صوتيات" : null;
                String id = v.optString("Id");
                JSONObject top = d.newest.get(id);
                // The library's own cover (designed on the server); the newest title only if it has none.
                String cover = Jf.tag(v, "Primary");
                String art = cover != null ? Jf.image(id, "Primary", cover, 420) : top != null ? Jf.wide(top, 420) : null;
                Hero h = new Hero(null, ar != null ? label + "  ·  " + ar : label, top != null ? "Newest: " + top.optString("Name") : null, null,
                        top != null ? Jf.backdrop(top) : null);
                Ui.add(r[1], Ui.wide(this, 208, 117, art, cover != null ? null : label, cover != null ? null : ar, 0,
                        () -> hero(h), () -> openLibrary(id)));
            }
            add(r[0]);
        }

        // 3. Continue watching, 4. Next up.
        addItems("Continue watching", "أكمل المشاهدة", d.resume, true);
        addItems("Next up", "التالي", d.nextUp, true);
        // 6. Recently added, 7. Something new.
        addItems("Recently added", "أضيف حديثاً", d.latest, false);
        addItems("Something new tonight", "اكتشف", d.discover, false);
        // Live TV, near the end: Jellyfin's channels and, if switched on, the ones that broadcast on
        // YouTube, each placed before the channel it names (or at the end if that isn't there).
        List<YouTube.Channel> youTube = new ArrayList<>();
        if (Prefs.on(Prefs.ROW_LIVE) && Prefs.on(Prefs.LIVE_YOUTUBE)) youTube.addAll(Arrays.asList(YouTube.CHANNELS));
        if (d.channels.length() > 0 || !youTube.isEmpty()) {
            ViewGroup[] r = Ui.row(this, "Live TV", "البث المباشر");
            final JSONArray chans = d.channels;
            for (int i = 0; i < chans.length(); i++) {
                final int at = i;
                JSONObject ch = chans.optJSONObject(i);
                for (YouTube.Channel y : YouTube.CHANNELS)
                    if (ch.optString("Name").startsWith(y.before) && youTube.remove(y)) Ui.add(r[1], youTubeCard(y));
                JSONObject prog = ch.optJSONObject("CurrentProgram");
                String now2 = prog != null ? prog.optString("Name", null) : null;
                Hero h = new Hero("Live TV", ch.optString("Name"), now2 != null ? "Now: " + now2 : "Live", null, null);
                String logo = Jf.tag(ch, "Primary");
                Ui.add(r[1], Ui.channel(this, logo != null ? Jf.image(ch.optString("Id"), "Primary", logo, 480) : null,
                        ch.optString("Name"), () -> hero(h), () -> Live.play(this, chans, at)));
            }
            for (YouTube.Channel y : youTube) Ui.add(r[1], youTubeCard(y));
            add(r[0]);
        }

        if (d.error != null) {
            showHero(new Hero("CAN'T REACH JELLYFIN", "The server didn't answer", null,
                    d.error + "\nBayt tries again when you come back to it. Server address: ☰ Menu › Server.", null));
        }
        if ((keep == null || !keep.isAttachedToWindow() || keep == scroller) && firstCard != null) {
            final View f = firstCard;
            f.postDelayed(f::requestFocusFromTouch, 250);
        }
    }

    private static View firstFocusable(View v) {
        if (v.isFocusable()) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View f = firstFocusable(g.getChildAt(i));
                if (f != null) return f;
            }
        }
        return null;
    }

    private void add(View row) {
        rows.addView(row);
        // Keep the focused row near the top of the list.
        row.setTag("row");
    }

    private View adhkarCard(JSONObject it, boolean morning) {
        String who = it.optString("SeriesName", "").replace("Adhkar - ", "");
        String ar = morning ? "أذكار الصباح" : "أذكار المساء";
        String en = morning ? "Morning Adhkar" : "Evening Adhkar";
        String sub = who + (Jf.minutes(it) != null ? " · " + Jf.minutes(it) : "");
        int from = morning ? 0xFFF0B467 : 0xFF34418F, to = morning ? 0xFFB0553A : 0xFF0B1030;
        Hero h = new Hero(null, ar, en + "  ·  " + sub, null, Jf.backdrop(it));
        View card = Ui.adhkarCircle(this, 92, from, to, morning, ar, en, sub, () -> hero(h),
                () -> Player.play(this, Collections.singletonList(it), 0, false, null));
        if (firstCard == null) firstCard = card;
        return card;
    }

    private void addItems(String t, String ar, JSONArray items, boolean progress) {
        if (items == null || items.length() == 0) return;
        ViewGroup[] r = Ui.row(this, t, ar);
        for (int i = 0; i < items.length(); i++) {
            JSONObject it = items.optJSONObject(i);
            boolean episode = "Episode".equals(it.optString("Type"));
            String name = episode ? it.optString("SeriesName") : it.optString("Name");
            String sub = episode ? "S" + it.optInt("ParentIndexNumber") + " E" + it.optInt("IndexNumber") + " · " + it.optString("Name")
                    : join(it.optString("ProductionYear", null), Jf.minutes(it));
            String metaLine = join(episode ? "S" + it.optInt("ParentIndexNumber") + " E" + it.optInt("IndexNumber") + " · " + it.optString("Name")
                    : it.optString("ProductionYear", null), Jf.minutes(it), genres(it), rating(it));
            Hero h = new Hero(t, name, metaLine, it.optString("Overview", null), Jf.backdrop(it));
            String id = it.optString("Id");
            Ui.add(r[1], Ui.wide(this, 208, 117, Jf.wide(it, 420), name, sub, progress ? Jf.percent(it) : 0,
                    () -> hero(h), () -> openInJellyfin(id)));
        }
        add(r[0]);
    }

    private void addApps() {
        PackageManager pm = getPackageManager();
        List<ResolveInfo> apps = pm.queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER), 0);
        final List<String> order = Arrays.asList("org.jellyfin.androidtv", "com.netflix.ninja", "org.smarttube.stable");
        Collections.sort(apps, (a, b) -> {
            int ia = order.indexOf(a.activityInfo.packageName), ib = order.indexOf(b.activityInfo.packageName);
            if (ia < 0) ia = 99;
            if (ib < 0) ib = 99;
            if (ia != ib) return ia - ib;
            return String.valueOf(a.loadLabel(pm)).compareToIgnoreCase(String.valueOf(b.loadLabel(pm)));
        });
        ViewGroup[] r = Ui.row(this, "Apps", "التطبيقات");
        for (ResolveInfo ri : apps) {
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(getPackageName()) || pkg.startsWith("com.amazon.")) continue;
            ComponentName cn = new ComponentName(pkg, ri.activityInfo.name);
            Drawable banner = null;
            try { banner = pm.getActivityBanner(cn); } catch (Exception ignored) {}
            if (banner == null) banner = ri.activityInfo.applicationInfo.loadBanner(pm);
            String label = String.valueOf(ri.loadLabel(pm));
            Hero h = new Hero("App", label, null, null, null);
            Ui.add(r[1], Ui.app(this, banner, ri.loadIcon(pm), label, () -> hero(h), () -> {
                Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
                        .setComponent(cn).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                startActivity(i);
            }));
        }
        Hero hu = new Hero("Jellyfin account", Jf.userName != null ? Jf.userName : "Not signed in",
                Jf.server().isEmpty() ? "Not connected to a server" : Jf.server().replaceFirst("^https?://", ""), null, null);
        Ui.add(r[1], Ui.app(this, null, getDrawable(android.R.drawable.ic_menu_myplaces),
                Jf.userName != null ? Jf.userName : "Sign in", () -> hero(hu),
                () -> startActivity(new Intent(this, Jf.server().isEmpty() ? Server.class : SignIn.class))));
        Hero hb = new Hero("Bayt", "Settings", "Location, prayer times, adhan, home screen rows, Jellyfin. Also the ☰ Menu button.", null, null);
        Ui.add(r[1], Ui.app(this, null, getDrawable(android.R.drawable.ic_menu_preferences), "Bayt settings", () -> hero(hb),
                () -> startActivity(new Intent(this, Settings.class))));
        Hero hs = new Hero("Fire TV", "Fire TV settings", null, null, null);
        Ui.add(r[1], Ui.app(this, null, getDrawable(android.R.drawable.ic_menu_manage), "Fire TV settings", () -> hero(hs),
                () -> Guard.settings(this)));
        Hero ha = new Hero("Fire TV", "Amazon home screen", null, null, null);
        Ui.add(r[1], Ui.app(this, null, getDrawable(android.R.drawable.ic_menu_view), "Amazon home", () -> hero(ha),
                () -> Guard.amazon(this)));
        add(r[0]);
    }

    // ---- helpers ---------------------------------------------------------------------------

    private void openLibrary(String viewId) {
        try {
            startActivity(new Intent().setClassName("org.jellyfin.androidtv", "org.jellyfin.androidtv.ui.startup.StartupActivity")
                    .putExtra("ItemId", viewId).putExtra("ItemIsUserView", true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        } catch (Exception e) {
            showHero(new Hero("JELLYFIN", "The Jellyfin app is not installed", null, null, null));
        }
    }

    private View youTubeCard(YouTube.Channel ch) {
        Hero h = new Hero("Live TV", ch.name + "  ·  " + ch.arabic, "On YouTube", null, null);
        return Ui.channel(this, Img.RES + ch.picture, ch.name, () -> hero(h), () -> openYouTube(ch, h));
    }

    private boolean openingYouTube;

    private void openYouTube(YouTube.Channel ch, Hero h) {
        if (openingYouTube) return;
        openingYouTube = true;
        showHero(new Hero("Live TV", h.title, "Opening…", null, null));
        new Thread(() -> {
            android.net.Uri what = YouTube.live(ch);
            main.post(() -> {
                openingYouTube = false;
                if (!inFront) return; // Home, Apps or another tile was pressed meanwhile
                try {
                    YouTube.open(this, what);
                    showHero(h);
                } catch (Exception e) {
                    showHero(new Hero("Live TV", "The SmartTube app is not installed", null, null, null));
                }
            });
        }, "Bayt youtube").start();
    }

    private void openInJellyfin(String itemId) {
        try {
            startActivity(new Intent().setClassName("org.jellyfin.androidtv", "org.jellyfin.androidtv.ui.startup.StartupActivity")
                    .putExtra("ItemId", itemId).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        } catch (Exception e) {
            showHero(new Hero("JELLYFIN", "The Jellyfin app is not installed", null, null, null));
        }
    }

    private static String genres(JSONObject it) {
        JSONArray g = it.optJSONArray("Genres");
        if (g == null || g.length() == 0) return null;
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < Math.min(2, g.length()); i++) s.append(i > 0 ? ", " : "").append(g.optString(i));
        return s.toString();
    }

    private static String rating(JSONObject it) {
        double r = it.optDouble("CommunityRating", 0);
        return r > 0 ? String.format(Locale.ROOT, "★ %.1f", r) : null;
    }

    static String join(String... parts) {
        StringBuilder s = new StringBuilder();
        for (String p : parts) {
            if (p == null || p.isEmpty() || "null".equals(p)) continue;
            if (s.length() > 0) s.append("  ·  ");
            s.append(p);
        }
        return s.length() == 0 ? null : s.toString();
    }

    @Override protected void onDestroy() {
        main.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    /** Scroll the focused row to the top of the list area. */
    @Override public void onAttachedToWindow() {
        super.onAttachedToWindow();
        getWindow().getDecorView().getViewTreeObserver().addOnGlobalFocusChangeListener((oldF, newF) -> {
            if (newF == null || scroller == null) return;
            View v = newF;
            while (v != null && v.getParent() instanceof View && !"row".equals(v.getTag())) v = (View) v.getParent();
            if (v != null && "row".equals(v.getTag())) scroller.smoothScrollTo(0, v.getTop());
        });
    }
}
