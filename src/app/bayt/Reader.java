package app.bayt;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A reciter's page: every surah as video and as audio, with where you left off. */
public class Reader extends Activity {

    /** One reciter: their audio artist and/or their video series in Jellyfin. */
    static final class Info {
        String name, artistId, seriesId, portrait, backdrop;
        int surahs, tracks;


        /** Readers from the "Quran" music library and the "Quran Videos" library, matched by name. */
        static List<Info> all() throws Exception {
            String u = Jf.userId, quran = null, videos = null;
            JSONArray views = Jf.items(Jf.get("/Users/" + u + "/Views"));
            for (int i = 0; i < views.length(); i++) {
                JSONObject v = views.getJSONObject(i);
                String n = v.optString("Name"), type = v.optString("CollectionType");
                if (n.startsWith("Quran") && "music".equals(type)) quran = v.optString("Id");
                if (n.startsWith("Quran") && "tvshows".equals(type)) videos = v.optString("Id");
            }
            List<Info> out = new ArrayList<>();
            List<JSONObject> series = new ArrayList<>();
            if (videos != null) {
                JSONArray s = Jf.items(Jf.get("/Users/" + u + "/Items?ParentId=" + videos + "&IncludeItemTypes=Series&Recursive=true"));
                for (int i = 0; i < s.length(); i++) {
                    if (!s.getJSONObject(i).optString("Name").startsWith("Adhkar")) series.add(s.getJSONObject(i));
                }
            }
            if (quran != null) {
                JSONArray a = Jf.items(Jf.get("/Artists/AlbumArtists?ParentId=" + quran + "&userId=" + u));
                for (int i = 0; i < a.length(); i++) {
                    JSONObject ar = a.getJSONObject(i);
                    Info info = new Info();
                    info.name = ar.optString("Name");
                    info.artistId = ar.optString("Id");
                    info.portrait = Jf.image(info.artistId, "Primary", Jf.tag(ar, "Primary"), 260);
                    for (JSONObject s : series) {
                        if (s.optString("Name").startsWith(info.name)) {
                            info.seriesId = s.optString("Id");
                            info.backdrop = Jf.backdrop(s);
                            series.remove(s);
                            break;
                        }
                    }
                    out.add(info);
                }
            }
            for (JSONObject s : series) { // a video reader with no audio
                Info info = new Info();
                info.name = s.optString("Name");
                info.seriesId = s.optString("Id");
                info.portrait = Jf.image(info.seriesId, "Primary", Jf.tag(s, "Primary"), 260);
                info.backdrop = Jf.backdrop(s);
                out.add(info);
            }
            for (Info info : out) {
                if (info.seriesId != null)
                    info.surahs = Jf.get("/Shows/" + info.seriesId + "/Episodes?userId=" + u + "&Limit=0").optInt("TotalRecordCount");
                if (info.artistId != null)
                    info.tracks = Jf.get("/Users/" + u + "/Items?ArtistIds=" + info.artistId
                            + "&IncludeItemTypes=Audio&Recursive=true&Limit=0").optInt("TotalRecordCount");
                if (info.surahs == 0) info.surahs = info.tracks;
            }
            // Full recitations first, then the readers with only a few recordings (Adhkar).
            Collections.sort(out, (x, y) -> Integer.compare(Math.max(y.surahs, y.tracks), Math.max(x.surahs, x.tracks)));
            return out;
        }

        static String artistImage(JSONObject audio) {
            JSONArray a = audio.optJSONArray("AlbumArtists");
            if (a == null || a.length() == 0) return null;
            return Jf.image(a.optJSONObject(0).optString("Id"), "Primary", null, 400);
        }

        void put(Intent i) {
            i.putExtra("name", name).putExtra("artistId", artistId).putExtra("seriesId", seriesId)
                    .putExtra("portrait", portrait).putExtra("backdrop", backdrop);
        }
    }

    static void open(Context c, Info info) {
        Intent i = new Intent(c, Reader.class);
        info.put(i);
        c.startActivity(i);
    }

    private LinearLayout sections;
    private TextView status;
    private View first;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Jf.init(this);
        Intent in = getIntent();
        Context c = this;
        FrameLayout root = new FrameLayout(c);
        root.setBackgroundColor(Ui.BG);
        ImageView bd = new ImageView(c);
        bd.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bd.setAlpha(0.35f);
        root.addView(bd, new FrameLayout.LayoutParams(-1, -1));
        String backdrop = in.getStringExtra("backdrop");
        if (backdrop != null) Img.into(bd, backdrop, true);
        View shade = new View(c);
        shade.setBackground(Ui.gradient(GradientDrawable.Orientation.LEFT_RIGHT, 0xFA0A111C, 0xD90A111C, 0x990A111C));
        root.addView(shade, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout page = new LinearLayout(c);
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));

        // Left: the reciter.
        LinearLayout side = new LinearLayout(c);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setGravity(Gravity.CENTER_HORIZONTAL);
        side.setPadding(Ui.dp(c, 40), Ui.dp(c, 56), Ui.dp(c, 24), 0);
        FrameLayout circle = new FrameLayout(c);
        circle.setBackground(Ui.round(Ui.PANEL, 999));
        Ui.clip(circle, 0, true);
        ImageView portrait = new ImageView(c);
        Ui.fillCircle(portrait);
        circle.addView(portrait, new FrameLayout.LayoutParams(-1, -1));
        side.addView(circle, Ui.lp(Ui.dp(c, 150), Ui.dp(c, 150)));
        Img.into(portrait, in.getStringExtra("portrait"), false);
        TextView name = Ui.text(c, 22, Ui.TEXT, Ui.BOLD);
        name.setText(in.getStringExtra("name"));
        name.setGravity(Gravity.CENTER);
        name.setPadding(0, Ui.dp(c, 18), 0, 0);
        side.addView(name, Ui.lp(Ui.dp(c, 240), -2));
        status = Ui.text(c, 12, Ui.GOLD, Ui.MEDIUM);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, Ui.dp(c, 8), 0, 0);
        status.setText("Loading…");
        side.addView(status, Ui.lp(Ui.dp(c, 240), -2));
        page.addView(side, Ui.lp(Ui.dp(c, 300), -1));

        // Right: surah grids.
        ScrollView sv = new ScrollView(c);
        sv.setVerticalScrollBarEnabled(false);
        sv.setClipToPadding(false);
        sv.setPadding(0, Ui.dp(c, 36), Ui.dp(c, 36), Ui.dp(c, 60));
        sections = new LinearLayout(c);
        sections.setOrientation(LinearLayout.VERTICAL);
        sections.setClipChildren(false);
        sv.addView(sections);
        page.addView(sv, new LinearLayout.LayoutParams(0, -1, 1));
        setContentView(root);

        final String seriesId = in.getStringExtra("seriesId"), artistId = in.getStringExtra("artistId");
        final String art = in.getStringExtra("portrait");
        new Thread(() -> {
            JSONArray videos = new JSONArray(), audio = new JSONArray();
            String err = null;
            try {
                if (seriesId != null) videos = Jf.items(Jf.get("/Shows/" + seriesId + "/Episodes?userId=" + Jf.userId
                        + "&Fields=Overview&EnableUserData=true"));
                if (artistId != null) audio = Jf.items(Jf.get("/Users/" + Jf.userId + "/Items?ArtistIds=" + artistId
                        + "&IncludeItemTypes=Audio&Recursive=true&SortBy=Album,ParentIndexNumber,IndexNumber,SortName&EnableUserData=true"));
            } catch (Exception e) {
                err = e.getMessage();
            }
            final JSONArray v = videos, a = audio;
            final String e = err;
            runOnUiThread(() -> show(v, a, art, e));
        }, "Bayt reader").start();
    }

    private void show(JSONArray videos, JSONArray audio, String art, String err) {
        if (err != null) { status.setText("Couldn't load: " + err); return; }
        JSONObject resume = null;
        if (videos.length() > 0) {
            section("Video", "فيديو", list(videos), false, null);
            resume = lastPlayed(videos);
        }
        Map<String, List<JSONObject>> albums = new LinkedHashMap<>();
        for (int i = 0; i < audio.length(); i++) {
            JSONObject t = audio.optJSONObject(i);
            String al = t.optString("Album", "Audio");
            if (!albums.containsKey(al)) albums.put(al, new ArrayList<>());
            albums.get(al).add(t);
        }
        for (Map.Entry<String, List<JSONObject>> e : albums.entrySet()) section("Audio · " + e.getKey(), "صوت", e.getValue(), true, art);
        status.setText(Home.join(videos.length() > 0 ? videos.length() + " videos" : null,
                audio.length() > 0 ? audio.length() + " audio" : null)
                + (resume != null ? "\nLast: " + parts(resume.optString("Name"))[1] : ""));
        if (first != null) first.post(first::requestFocusFromTouch);
    }

    private static List<JSONObject> list(JSONArray a) {
        List<JSONObject> l = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) l.add(a.optJSONObject(i));
        return l;
    }

    private static JSONObject lastPlayed(JSONArray a) {
        JSONObject best = null;
        String bestDate = "";
        for (int i = 0; i < a.length(); i++) {
            JSONObject u = a.optJSONObject(i).optJSONObject("UserData");
            String d = u != null ? u.optString("LastPlayedDate", "") : "";
            if (d.compareTo(bestDate) > 0) { bestDate = d; best = a.optJSONObject(i); }
        }
        return best;
    }

    /** "001 · Al-Fatihah · الفاتحة" -> {"1", "Al-Fatihah", "الفاتحة"}. */
    static String[] parts(String n) {
        String[] p = n.split(" · | - ");
        String num = "", en = n, ar = "";
        int k = 0;
        if (p.length > 1 && p[0].trim().matches("\\d+")) { num = String.valueOf(Integer.parseInt(p[0].trim())); k = 1; }
        if (p.length > k) en = p[k].trim();
        if (p.length > k + 1) ar = p[k + 1].trim();
        return new String[] {num, en, ar};
    }

    private void section(String title, String ar, List<JSONObject> items, boolean audio, String art) {
        Context c = this;
        LinearLayout head = new LinearLayout(c);
        head.setPadding(Ui.dp(c, 6), Ui.dp(c, 18), 0, Ui.dp(c, 10));
        TextView t = Ui.text(c, 15, Ui.TEXT, Ui.MEDIUM);
        t.setText(title);
        head.addView(t);
        TextView dot = Ui.text(c, 14, Ui.FAINT, Ui.MEDIUM);
        dot.setText("·");
        dot.setPadding(Ui.dp(c, 10), 0, Ui.dp(c, 10), 0);
        head.addView(dot);
        TextView a = Ui.text(c, 14, Ui.GOLD, Ui.MEDIUM);
        a.setTextDirection(View.TEXT_DIRECTION_RTL);
        a.setText(ar);
        head.addView(a);
        sections.addView(head);
        GridLayout grid = new GridLayout(c);
        grid.setColumnCount(5);
        grid.setClipChildren(false);
        for (int i = 0; i < items.size(); i++) {
            final int index = i;
            JSONObject it = items.get(i);
            View tile = tile(it);
            tile.setOnClickListener(v -> Player.play(this, items, index, audio, audio ? (art != null ? art : Info.artistImage(it)) : null));
            GridLayout.LayoutParams p = new GridLayout.LayoutParams();
            p.width = Ui.dp(c, 112);
            p.height = Ui.dp(c, 64);
            p.setMargins(Ui.dp(c, 5), Ui.dp(c, 5), Ui.dp(c, 5), Ui.dp(c, 5));
            grid.addView(tile, p);
            if (first == null) first = tile;
        }
        sections.addView(grid);
    }

    private View tile(JSONObject it) {
        Context c = this;
        String[] p = parts(it.optString("Name"));
        FrameLayout card = new FrameLayout(c);
        LinearLayout face = new LinearLayout(c);
        face.setOrientation(LinearLayout.VERTICAL);
        face.setGravity(Gravity.CENTER_VERTICAL);
        float r = Ui.dp(c, 8);
        face.setBackground(Ui.round(0xCC132036, r));
        face.setPadding(Ui.dp(c, 10), 0, Ui.dp(c, 10), 0);
        LinearLayout top = new LinearLayout(c);
        TextView num = Ui.text(c, 11, Ui.GOLD, Ui.BOLD);
        num.setText(p[0]);
        top.addView(num);
        View gap = new View(c);
        top.addView(gap, new LinearLayout.LayoutParams(0, 1, 1));
        TextView ar = Ui.line(c, 14, Ui.TEXT, Ui.MEDIUM);
        ar.setText(p[2].isEmpty() ? "" : p[2]);
        top.addView(ar);
        face.addView(top);
        TextView en = Ui.line(c, 10.5f, Ui.DIM, Typeface.DEFAULT);
        en.setText(p[1]);
        en.setPadding(0, Ui.dp(c, 5), 0, 0);
        face.addView(en);
        card.addView(face, new FrameLayout.LayoutParams(-1, -1));
        JSONObject u = it.optJSONObject("UserData");
        int pct = Jf.percent(it);
        if (u != null && u.optBoolean("Played")) {
            TextView done = Ui.text(c, 10, Ui.GOLD, Ui.BOLD);
            done.setText("✓");
            card.addView(done, Ui.flp(-2, -2, Gravity.BOTTOM | Gravity.END));
            ((FrameLayout.LayoutParams) done.getLayoutParams()).setMargins(0, 0, Ui.dp(c, 7), Ui.dp(c, 5));
        } else if (pct > 0) {
            View fill = new View(c);
            fill.setBackgroundColor(Ui.GOLD);
            card.addView(fill, Ui.flp(Ui.dp(c, 112) * pct / 100, Ui.dp(c, 3), Gravity.BOTTOM | Gravity.START));
        }
        View ring = Ui.ring(c, r, false);
        card.addView(ring, new FrameLayout.LayoutParams(-1, -1));
        card.setFocusable(true);
        card.setOnFocusChangeListener(new Ui.Lift(face, ring).listener(null));
        return card;
    }
}
