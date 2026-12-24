package app.bayt;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Small image loader: server-resized downloads, 3 threads, a 16 MB memory cache, fade-in. */
final class Img {
    private static final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(12 * 1024 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };
    private static final ExecutorService pool = Executors.newFixedThreadPool(3);
    private static final Handler main = new Handler(Looper.getMainLooper());

    /** Prefix for a picture bundled in the app: RES + R.drawable.x. */
    static final String RES = "res:";

    interface Done { void bitmap(Bitmap b); }

    static void into(final ImageView v, final String url, final boolean opaque) {
        v.setTag(url);
        if (url == null) { v.setImageDrawable(null); return; }
        if (url.startsWith(RES)) { v.setImageResource(Integer.parseInt(url.substring(RES.length()))); return; }
        Bitmap hit = cache.get(url);
        if (hit != null) { v.setImageBitmap(hit); v.setAlpha(1f); return; }
        v.setImageDrawable(null);
        get(url, opaque, b -> {
            if (b == null || !url.equals(v.getTag())) return;
            v.setImageBitmap(b);
            v.setAlpha(0f);
            v.animate().alpha(1f).setDuration(220).start();
        });
    }

    static void get(final String url, final boolean opaque, final Done done) {
        Bitmap hit = cache.get(url);
        if (hit != null) { done.bitmap(hit); return; }
        pool.execute(() -> {
            Bitmap b = fetch(url, opaque);
            if (b != null) cache.put(url, b);
            main.post(() -> done.bitmap(b));
        });
    }

    private static Bitmap fetch(String url, boolean opaque) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(6000);
            c.setReadTimeout(15000);
            c.setRequestProperty("Authorization", Jf.header());
            if (c.getResponseCode() != 200) return null;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inPreferredConfig = opaque ? Bitmap.Config.RGB_565 : Bitmap.Config.ARGB_8888;
            try (InputStream in = c.getInputStream()) {
                return BitmapFactory.decodeStream(in, null, o);
            }
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    static void trim() {
        cache.trimToSize(4 * 1024 * 1024);
    }

    private Img() {}
}
