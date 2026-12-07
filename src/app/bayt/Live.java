package app.bayt;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.VideoView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Live TV. Jellyfin's own TV app opens a channel on a details page with nothing to press, so Bayt
 * plays channels itself. A channel the stick can decode (H.264 + AAC) plays straight from its source,
 * which starts in a few seconds; anything else, or a source that fails or stalls, goes through
 * Jellyfin, which converts it to HLS the stick can play (slower to start: about 20 s).
 * Left/Right or Channel Up/Down change channel; Back leaves.
 */
public class Live extends Activity {
    static void play(Context c, JSONArray channels, int index) {
        int n = channels.length();
        String[] ids = new String[n], names = new String[n];
        for (int i = 0; i < n; i++) {
            JSONObject ch = channels.optJSONObject(i);
            ids[i] = ch.optString("Id");
            names[i] = ch.optString("Name");
        }
        c.startActivity(new Intent(c, Live.class).putExtra("ids", ids).putExtra("names", names).putExtra("index", index));
    }

    /** The stick plays H.264 with AAC in HLS; everything else Jellyfin converts. */
    private static final String PROFILE = "{\"MaxStreamingBitrate\":10000000,\"DirectPlayProfiles\":[],"
            + "\"TranscodingProfiles\":[{\"Container\":\"ts\",\"Type\":\"Video\",\"VideoCodec\":\"h264\",\"AudioCodec\":\"aac\","
            + "\"Protocol\":\"hls\",\"Context\":\"Streaming\",\"BreakOnNonKeyFrames\":true,\"MaxAudioChannels\":\"2\"}],"
            + "\"CodecProfiles\":[],\"SubtitleProfiles\":[]}";

    private final Handler main = new Handler(Looper.getMainLooper());
    private static Live current;
    private boolean held;

    /** Pause for the adhan (Bayt's players don't follow audio focus), then carry on. */
    static void hold(boolean on) {
        Live p = current;
        if (p == null) return;
        if (on) { p.held = p.video.isPlaying(); if (p.held) p.video.pause(); }
        else if (p.held) { p.held = false; p.video.start(); }
    }
    private VideoView video;
    private View osd, curtain;
    private TextView name, now;
    private String[] ids, names;
    private int index, tuneId;
    private String session, liveStream, mediaSource, playing;
    private boolean started, direct;
    private final Runnable stalled = () -> { Log.w("Bayt", "live: direct stalled"); viaJellyfin(); };
    private String fallbackUrl;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        current = this;
        Jf.init(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        ids = getIntent().getStringArrayExtra("ids");
        names = getIntent().getStringArrayExtra("names");
        index = getIntent().getIntExtra("index", 0);
        Context c = this;

        FrameLayout root = new FrameLayout(c);
        root.setBackgroundColor(0xFF000000);
        video = new VideoView(c);
        root.addView(video, Ui.flp(-1, -1, Gravity.CENTER));
        curtain = new View(c); // black while a channel loads, so the last one's frozen frame doesn't linger
        curtain.setBackgroundColor(0xFF000000);
        root.addView(curtain, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setBackground(Ui.gradient(GradientDrawable.Orientation.TOP_BOTTOM, 0xD9000000, 0x00000000));
        bar.setPadding(Ui.dp(c, 56), Ui.dp(c, 34), Ui.dp(c, 56), Ui.dp(c, 60));
        name = Ui.text(c, 26, Ui.TEXT, Ui.BOLD);
        bar.addView(name);
        now = Ui.text(c, 15, Ui.GOLD, Ui.MEDIUM);
        bar.addView(now);
        osd = bar;
        root.addView(bar, Ui.flp(-1, -2, Gravity.TOP));
        setContentView(root);

        video.setOnPreparedListener(mp -> {
            main.removeCallbacks(stalled);
            video.start();
            started = true;
            report("/Sessions/Playing");
            now.setText("");
            showOsd(3000);
        });
        video.setOnErrorListener((mp, what, extra) -> {
            Log.w("Bayt", "live: player error " + what + "/" + extra + " on " + names[index] + (direct ? " (direct)" : ""));
            if (direct) { viaJellyfin(); return true; }
            now.setText("This channel isn't available right now");
            showOsd(0);
            return true;
        });
        video.setOnInfoListener((mp, what, extra) -> {
            if (what == android.media.MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) curtain.setVisibility(View.GONE);
            return false;
        });
        video.setOnCompletionListener(mp -> tune()); // a live stream that ends has dropped: reopen it
        tune();
    }

    /** Asks Jellyfin to open the channel, then plays the HLS address it gives back. */
    private void tune() {
        stopStream();
        final int me = ++tuneId;
        final String id = ids[index];
        curtain.setVisibility(View.VISIBLE);
        name.setText(names[index]);
        now.setText("Loading…");
        showOsd(0);
        new Thread(() -> {
            String url = null, ses = null, live = null, src = null, path = null;
            Map<String, String> headers = new HashMap<>();
            try {
                JSONObject req = new JSONObject().put("UserId", Jf.userId).put("AutoOpenLiveStream", true)
                        .put("EnableDirectPlay", false).put("EnableDirectStream", false).put("EnableTranscoding", true)
                        .put("MaxStreamingBitrate", 10000000).put("DeviceProfile", new JSONObject(PROFILE));
                JSONObject r = new JSONObject(new String(Jf.call("POST", "/Items/" + id + "/PlaybackInfo?UserId=" + Jf.userId,
                        req.toString(), 40_000), StandardCharsets.UTF_8)); // a first open can take Jellyfin ~15 s to probe
                ses = r.optString("PlaySessionId", null);
                JSONArray ms = r.optJSONArray("MediaSources");
                JSONObject m = ms != null && ms.length() > 0 ? ms.getJSONObject(0) : null;
                if (m != null && m.has("TranscodingUrl")) {
                    url = Jf.server() + m.getString("TranscodingUrl");
                    live = m.optString("LiveStreamId", null);
                    src = m.optString("Id", null);
                }
                if (m != null && playable(m)) {
                    path = m.optString("Path");
                    JSONObject h = m.optJSONObject("RequiredHttpHeaders");
                    if (h != null) for (Iterator<String> k = h.keys(); k.hasNext(); ) { String n = k.next(); headers.put(n, h.optString(n)); }
                }
            } catch (Exception e) {
                Log.w("Bayt", "live: open failed for " + names[index] + ": " + e);
            }
            final String u = url, s = ses, l = live, sr = src, d = path;
            main.post(() -> {
                if (me != tuneId || isFinishing()) { // changed channel meanwhile: let this one go
                    closeLater(s, l);
                    return;
                }
                session = s; liveStream = l; mediaSource = sr; playing = id;
                fallbackUrl = u;
                if (d != null) { // straight from the source; Jellyfin's converted stream is the fallback
                    direct = true;
                    Log.i("Bayt", "live: " + names[index] + " direct");
                    video.setVideoURI(Uri.parse(d), headers);
                    main.postDelayed(stalled, 10_000);
                    return;
                }
                viaJellyfin();
            });
        }, "Bayt live").start();
    }

    /** The stick decodes H.264 with AAC itself; Jellyfin has probed each channel's codecs. */
    private static boolean playable(JSONObject m) {
        String p = m.optString("Path");
        if (!p.startsWith("http")) return false;
        String v = null, a = null;
        JSONArray st = m.optJSONArray("MediaStreams");
        for (int i = 0; st != null && i < st.length(); i++) {
            JSONObject x = st.optJSONObject(i);
            if ("Video".equals(x.optString("Type"))) v = x.optString("Codec", null);
            if ("Audio".equals(x.optString("Type"))) a = x.optString("Codec", null);
        }
        return "h264".equals(v) && "aac".equals(a);
    }

    private void viaJellyfin() {
        main.removeCallbacks(stalled);
        direct = false;
        if (fallbackUrl == null) { now.setText("This channel isn't available right now"); showOsd(0); return; }
        Log.i("Bayt", "live: " + names[index] + " via Jellyfin");
        video.stopPlayback();
        video.setVideoURI(Uri.parse(fallbackUrl));
        fallbackUrl = null;
    }

    private void report(String path) {
        if (session == null) return;
        final JSONObject o = new JSONObject();
        try {
            o.put("ItemId", playing).put("PlaySessionId", session).put("PlayMethod", direct ? "DirectPlay" : "Transcode")
                    .put("IsPaused", false).put("CanSeek", false);
            if (liveStream != null) o.put("LiveStreamId", liveStream);
            if (mediaSource != null) o.put("MediaSourceId", mediaSource);
        } catch (Exception ignored) {}
        new Thread(() -> Jf.post(path, o), "Bayt report").start();
    }

    /** Ends the current stream so the server stops converting it and closes the tuner. */
    private void stopStream() {
        if (started) report("/Sessions/Playing/Stopped");
        started = false;
        direct = false;
        fallbackUrl = null;
        main.removeCallbacks(stalled);
        video.stopPlayback();
        closeLater(session, liveStream);
        session = null; liveStream = null; mediaSource = null;
    }

    private static void closeLater(final String ses, final String live) {
        if (ses == null && live == null) return;
        new Thread(() -> {
            try {
                if (ses != null) Jf.call("DELETE", "/Videos/ActiveEncodings?deviceId=" + Jf.deviceId + "&playSessionId=" + ses, null);
            } catch (Exception ignored) {}
            try {
                if (live != null) Jf.call("POST", "/LiveStreams/Close?liveStreamId=" + Jf.enc(live), null);
            } catch (Exception ignored) {}
        }, "Bayt live close").start();
    }

    private final Runnable hideOsd = () -> osd.animate().alpha(0f).setDuration(300).start();

    private void showOsd(long ms) {
        osd.animate().alpha(1f).setDuration(150).start();
        main.removeCallbacks(hideOsd);
        if (ms > 0) main.postDelayed(hideOsd, ms);
    }

    private void step(int d) {
        if (ids.length < 2) { showOsd(3000); return; }
        index = (index + d + ids.length) % ids.length;
        tune();
    }

    @Override public boolean onKeyDown(int code, KeyEvent e) {
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_RIGHT: case KeyEvent.KEYCODE_CHANNEL_UP: case KeyEvent.KEYCODE_MEDIA_NEXT:
                step(1); return true;
            case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_CHANNEL_DOWN: case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                step(-1); return true;
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN: case KeyEvent.KEYCODE_MENU:
                showOsd(3000); return true;
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE: case KeyEvent.KEYCODE_MEDIA_PAUSE: case KeyEvent.KEYCODE_MEDIA_PLAY:
                return true; // live: nothing to pause
        }
        return super.onKeyDown(code, e);
    }

    @Override protected void onStop() {
        super.onStop();
        if (current == this) current = null;
        tuneId++;
        stopStream();
        main.removeCallbacksAndMessages(null);
        finish();
    }
}
