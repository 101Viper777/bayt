package app.bayt;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Live channels that broadcast on YouTube, played in SmartTube. A channel's live video gets a new id
 * whenever the broadcaster restarts it, so the id is looked up at each click from the channel's /live
 * page. If that finds nothing, SmartTube opens the channel page, which lists "Live now" first.
 */
final class YouTube {
    static final String APP = "org.smarttube.stable";

    static final class Channel {
        final String id, name, arabic, before; // before: the Live TV channel it sits in front of
        final int picture; // bundled: Img sends Jellyfin's token, so it must not load pictures from elsewhere
        Channel(String id, String name, String arabic, String before, int picture) {
            this.id = id; this.name = name; this.arabic = arabic; this.before = before; this.picture = picture;
        }
    }

    static final Channel[] CHANNELS = {
            new Channel("UCWnBTuzUUDpKhJPGuDQMynA", "Al Mashhad", "المشهد", "Al Jazeera", R.drawable.almashhad),
            new Channel("UCVDitcpfwVXM11opZ4SnqNA", "Dot TV", "دوت تي في", "Al Jadeed", R.drawable.dottv),
    };

    private static final Pattern VIDEO =
            Pattern.compile("\"currentVideoEndpoint\":.{0,600}?\"url\":\"/watch\\?v=([A-Za-z0-9_-]{11})");

    /** What to open for this channel now: its live video, or its page. Uses the network. */
    static Uri live(Channel ch) {
        String page = "https://www.youtube.com/channel/" + ch.id;
        String video = null;
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(page + "/live").openConnection();
            c.setConnectTimeout(5000);
            c.setReadTimeout(6000);
            c.setRequestProperty("User-Agent", "Mozilla/5.0");
            ByteArrayOutputStream out = new ByteArrayOutputStream(1 << 20);
            try (InputStream in = c.getInputStream()) {
                byte[] buf = new byte[16384];
                for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            }
            String html = new String(out.toByteArray(), StandardCharsets.ISO_8859_1);
            Matcher m = VIDEO.matcher(html);
            if (html.contains("\"isLive\":true") && m.find()) video = m.group(1);
        } catch (Exception e) {
            Log.w("Bayt", "youtube: lookup failed for " + ch.name + ": " + e);
        } finally {
            if (c != null) c.disconnect();
        }
        Log.i("Bayt", "youtube: " + ch.name + (video != null ? " live " + video : " not found live, opening its page"));
        return Uri.parse(video != null ? "https://www.youtube.com/watch?v=" + video : page);
    }

    static void open(Context c, Uri what) {
        c.startActivity(new Intent(Intent.ACTION_VIEW, what).setPackage(APP)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    }

    private YouTube() {}
}
