package app.bayt;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.VideoView;

import org.json.JSONObject;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Plays Quran and Adhkar straight from Jellyfin (direct stream, no transcoding) and carries on to the
 * next surah. Reports progress to Jellyfin so "where you left off" follows you to other devices.
 */
public class Player extends Activity {
    private static final long REPORT_MS = 10_000;

    static void play(Context c, List<JSONObject> queue, int index, boolean audio, String image) {
        int n = queue.size();
        String[] ids = new String[n], names = new String[n];
        long[] starts = new long[n];
        for (int i = 0; i < n; i++) {
            JSONObject it = queue.get(i);
            ids[i] = it.optString("Id");
            names[i] = it.optString("Name");
            JSONObject u = it.optJSONObject("UserData");
            boolean played = u != null && u.optBoolean("Played");
            starts[i] = played ? 0 : Jf.positionTicks(it) / 10_000;
        }
        c.startActivity(new Intent(c, Player.class).putExtra("ids", ids).putExtra("names", names)
                .putExtra("starts", starts).putExtra("index", index).putExtra("audio", audio).putExtra("image", image));
    }

    private final Handler main = new Handler(Looper.getMainLooper());
    private static Player current;
    private boolean held;

    /** Pause for the adhan (Bayt's players don't follow audio focus), then carry on. */
    static void hold(boolean on) {
        Player p = current;
        if (p == null) return;
        if (on) { p.held = p.video.isPlaying(); if (p.held) p.video.pause(); }
        else if (p.held) { p.held = false; p.video.start(); }
    }
    private VideoView video;
    private View osd, fill;
    private TextView title, sub, time, paused;
    private String[] ids, names;
    private long[] starts;
    private int index;
    private boolean audio, started;
    private String session;
    private long lastReport;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        current = this;
        Jf.init(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        Intent in = getIntent();
        ids = in.getStringArrayExtra("ids");
        names = in.getStringArrayExtra("names");
        starts = in.getLongArrayExtra("starts");
        index = in.getIntExtra("index", 0);
        audio = in.getBooleanExtra("audio", false);
        Context c = this;

        FrameLayout root = new FrameLayout(c);
        root.setBackgroundColor(0xFF000000);
        video = new VideoView(c);
        root.addView(video, Ui.flp(-1, -1, Gravity.CENTER));

        if (audio) { // a calm still screen for audio: the reciter, large, on the night colour
            FrameLayout still = new FrameLayout(c);
            still.setBackground(Ui.gradient(GradientDrawable.Orientation.TL_BR, 0xFF132036, 0xFF05080E));
            FrameLayout circle = new FrameLayout(c);
            Ui.clip(circle, 0, true);
            circle.setBackground(Ui.round(Ui.PANEL, 999));
            ImageView art = new ImageView(c);
            Ui.fillCircle(art);
            circle.addView(art, new FrameLayout.LayoutParams(-1, -1));
            still.addView(circle, Ui.flp(Ui.dp(c, 200), Ui.dp(c, 200), Gravity.CENTER));
            ((FrameLayout.LayoutParams) circle.getLayoutParams()).bottomMargin = Ui.dp(c, 70);
            Img.into(art, in.getStringExtra("image"), false);
            root.addView(still, new FrameLayout.LayoutParams(-1, -1));
        }

        // On-screen display: title, progress, time.
        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setBackground(Ui.gradient(GradientDrawable.Orientation.BOTTOM_TOP, 0xE6000000, 0x00000000));
        bar.setPadding(Ui.dp(c, 56), Ui.dp(c, 60), Ui.dp(c, 56), Ui.dp(c, 34));
        LinearLayout titles = new LinearLayout(c);
        titles.setGravity(Gravity.BOTTOM);
        title = Ui.text(c, 24, Ui.TEXT, Ui.BOLD);
        titles.addView(title);
        View gap = new View(c);
        titles.addView(gap, new LinearLayout.LayoutParams(0, 1, 1));
        sub = Ui.text(c, 26, Ui.GOLD, Ui.BOLD);
        titles.addView(sub);
        bar.addView(titles);
        FrameLayout track = new FrameLayout(c);
        track.setBackground(Ui.round(0x40FFFFFF, Ui.dp(c, 2)));
        fill = new View(c);
        fill.setBackground(Ui.round(Ui.GOLD, Ui.dp(c, 2)));
        track.addView(fill, Ui.flp(0, -1, Gravity.START));
        LinearLayout.LayoutParams tp = Ui.lp(-1, Ui.dp(c, 4));
        tp.topMargin = Ui.dp(c, 16);
        bar.addView(track, tp);
        LinearLayout row = new LinearLayout(c);
        time = Ui.text(c, 12, Ui.DIM, Typeface.DEFAULT);
        row.addView(time);
        View g2 = new View(c);
        row.addView(g2, new LinearLayout.LayoutParams(0, 1, 1));
        paused = Ui.text(c, 12, Ui.GOLD, Ui.MEDIUM);
        row.addView(paused);
        row.setPadding(0, Ui.dp(c, 10), 0, 0);
        bar.addView(row);
        osd = bar;
        root.addView(bar, Ui.flp(-1, -2, Gravity.BOTTOM));
        setContentView(root);

        video.setOnPreparedListener(mp -> {
            long at = starts[index];
            if (at > 0) video.seekTo((int) at);
            video.start();
            started = true;
            session = UUID.randomUUID().toString().replace("-", "");
            report("/Sessions/Playing", false);
            showOsd(4000);
        });
        video.setOnCompletionListener(mp -> {
            report("/Sessions/Playing/Stopped", true);
            started = false;
            if (index + 1 < ids.length) { index++; starts[index] = 0; start(); } else finish();
        });
        video.setOnErrorListener((mp, what, extra) -> {
            sub.setText("");
            title.setText("Can't play this file (" + what + "/" + extra + ")");
            showOsd(0);
            return true;
        });
        start();
        main.post(ticker);
    }

    private void start() {
        String[] p = Reader.parts(names[index]);
        title.setText(p[0].isEmpty() ? p[1] : p[0] + "  ·  " + p[1]);
        sub.setText(p[2]);
        video.setVideoURI(Uri.parse(Jf.stream(ids[index], audio)));
    }

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (started) {
                int pos = video.getCurrentPosition(), dur = Math.max(1, video.getDuration());
                ((FrameLayout.LayoutParams) fill.getLayoutParams()).width = (int) ((long) ((View) fill.getParent()).getWidth() * pos / dur);
                fill.requestLayout();
                time.setText(clock(pos) + " / " + clock(dur) + (ids.length > 1 ? "   ·   " + (index + 1) + " of " + ids.length : ""));
                paused.setText(video.isPlaying() ? "" : "Paused");
                if (System.currentTimeMillis() - lastReport > REPORT_MS) report("/Sessions/Playing/Progress", false);
            }
            main.postDelayed(this, 500);
        }
    };

    private final Runnable hideOsd = () -> { if (video.isPlaying() && !audio) osd.animate().alpha(0f).setDuration(300).start(); };

    private void showOsd(long ms) {
        osd.animate().alpha(1f).setDuration(150).start();
        main.removeCallbacks(hideOsd);
        if (ms > 0) main.postDelayed(hideOsd, ms);
    }

    @Override public boolean onKeyDown(int code, KeyEvent e) {
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                if (video.isPlaying()) { video.pause(); showOsd(0); } else { video.start(); showOsd(3000); }
                report("/Sessions/Playing/Progress", false);
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_MEDIA_REWIND:
                video.seekTo(Math.max(0, video.getCurrentPosition() - 15_000)); showOsd(3000); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                video.seekTo(Math.min(video.getDuration() - 1000, video.getCurrentPosition() + 15_000)); showOsd(3000); return true;
            case KeyEvent.KEYCODE_MEDIA_NEXT:
                if (index + 1 < ids.length) { report("/Sessions/Playing/Stopped", true); index++; starts[index] = 0; started = false; start(); }
                return true;
            case KeyEvent.KEYCODE_DPAD_UP: case KeyEvent.KEYCODE_DPAD_DOWN: case KeyEvent.KEYCODE_MENU:
                showOsd(4000); return true;
        }
        return super.onKeyDown(code, e);
    }

    private void report(String path, boolean stopped) {
        if (!started || session == null) return;
        lastReport = System.currentTimeMillis();
        final JSONObject o = new JSONObject();
        try {
            o.put("ItemId", ids[index]).put("PositionTicks", (long) video.getCurrentPosition() * 10_000)
                    .put("IsPaused", !video.isPlaying()).put("PlayMethod", "DirectPlay").put("CanSeek", true)
                    .put("PlaySessionId", session);
        } catch (Exception ignored) {}
        new Thread(() -> Jf.post(path, o), "Bayt report").start();
    }

    @Override protected void onStop() {
        super.onStop();
        if (current == this) current = null;
        report("/Sessions/Playing/Stopped", true);
        started = false;
        video.stopPlayback();
        main.removeCallbacksAndMessages(null);
        finish();
    }

    private static String clock(int ms) {
        int s = ms / 1000;
        return s >= 3600 ? String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
                : String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }
}
