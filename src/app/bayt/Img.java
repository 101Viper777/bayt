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

    interface Logo { void logo(Bitmap b, boolean onLight); }

    private static final java.util.Map<String, Boolean> light = new java.util.concurrent.ConcurrentHashMap<>();

    /** A channel logo without its transparent border, and whether it reads better on a light plate. */
    static void logo(final String url, final Logo done) {
        final String key = "logo:" + url;
        Bitmap hit = cache.get(key);
        if (hit != null) { done.logo(hit, Boolean.TRUE.equals(light.get(key))); return; }
        pool.execute(() -> {
            Bitmap raw = fetch(url, false);
            final Bitmap b = raw == null ? null : trimmed(raw, key);
            if (b != null) cache.put(key, b);
            main.post(() -> done.logo(b, Boolean.TRUE.equals(light.get(key))));
        });
    }

    private static Bitmap trimmed(Bitmap b, String key) {
        int w = b.getWidth(), h = b.getHeight(), l = w, t = h, r = -1, m = -1, seen = 0, lostOnDark = 0, lostOnLight = 0;
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int p = px[y * w + x];
            if (p >>> 24 < 40) continue;
            l = Math.min(l, x); r = Math.max(r, x); t = Math.min(t, y); m = Math.max(m, y);
            if (p >>> 24 < 200) continue;
            seen++;
            if (contrast(p, Ui.PANEL) < 2.2) lostOnDark++;
            if (contrast(p, Ui.PLATE) < 1.9) lostOnLight++;
        }
        if (r < 0) return null;
        light.put(key, lostOnDark > seen * 0.1 && lostOnLight < seen * 0.1);
        return Bitmap.createBitmap(b, l, t, r - l + 1, m - t + 1);
    }

    private static double contrast(int a, int b) {
        double x = android.graphics.Color.luminance(a) + 0.05, y = android.graphics.Color.luminance(b) + 0.05;
        return x > y ? x / y : y / x;
    }

    static void trim() {
        cache.trimToSize(4 * 1024 * 1024);
    }

    private Img() {}
}
