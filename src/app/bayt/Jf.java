package app.bayt;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Minimal Jellyfin client. Keeps only the session token the server gives at sign-in; never a password. */
final class Jf {
    static String token, userId, userName, deviceId;

    static void init(Context c) {
        SharedPreferences p = c.getSharedPreferences("jf", Context.MODE_PRIVATE);
        token = p.getString("token", null);
        userId = p.getString("userId", null);
        userName = p.getString("userName", null);
        // One id per stick, so two sticks in a house are two Jellyfin devices. Installs signed in before ids
        // were per stick keep the old shared one, which their session token belongs to.
        deviceId = p.getString("deviceId", null);
        if (deviceId == null) {
            deviceId = token != null ? "bayt-firestick" : "bayt-" + java.util.UUID.randomUUID().toString().substring(0, 13);
            p.edit().putString("deviceId", deviceId).apply();
        }
    }

    /** Forgets the account (after switching server). */
    static void signOut(Context c) {
        c.getSharedPreferences("jf", Context.MODE_PRIVATE).edit().remove("token").remove("userId").remove("userName").apply();
        token = userId = userName = null;
    }

    /** The server's address without a trailing slash; "" when none is set. */
    static String server() {
        String s = Prefs.server();
        return s == null ? "" : s.replaceAll("/+$", "");
    }

    static void save(Context c, String token, String userId, String userName) {
        c.getSharedPreferences("jf", Context.MODE_PRIVATE).edit().putString("token", token)
                .putString("userId", userId).putString("userName", userName).apply();
        Jf.token = token;
        Jf.userId = userId;
        Jf.userName = userName;
    }

    static boolean signedIn() {
        return token != null && userId != null;
    }

    static String header() {
        return "MediaBrowser Client=\"Bayt\", Device=\"Fire TV Stick\", DeviceId=\"" + deviceId
                + "\", Version=\"1.0\"" + (token != null ? ", Token=\"" + token + "\"" : "");
    }

    static JSONObject get(String path) throws IOException, JSONException {
        String body = new String(call("GET", path, null), StandardCharsets.UTF_8);
        if (body.startsWith("[")) return new JSONObject().put("Items", new JSONArray(body));
        return new JSONObject(body);
    }

    static void post(String path, JSONObject body) {
        try {
            call("POST", path, body == null ? null : body.toString());
        } catch (IOException ignored) {
        }
    }

    static byte[] call(String method, String path, String json) throws IOException {
        return call(method, path, json, 15000);
    }

    static byte[] call(String method, String path, String json, int readTimeoutMs) throws IOException {
        if (server().isEmpty()) throw new IOException("No Jellyfin server set");
        HttpURLConnection c = (HttpURLConnection) new URL(server() + path).openConnection();
        c.setConnectTimeout(6000);
        c.setReadTimeout(readTimeoutMs);
        c.setRequestMethod(method);
        c.setRequestProperty("Authorization", header());
        if (json != null) {
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json");
            try (OutputStream o = c.getOutputStream()) {
                o.write(json.getBytes(StandardCharsets.UTF_8));
            }
        }
        try {
            int code = c.getResponseCode();
            if (code >= 400) throw new IOException("HTTP " + code + " for " + path);
            if (code == 204) return new byte[0];
            try (InputStream in = c.getInputStream()) {
                return read(in);
            }
        } finally {
            c.disconnect();
        }
    }

    static byte[] read(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
        return b.toByteArray();
    }

    static String enc(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8");
        } catch (Exception e) {
            return s;
        }
    }

    /** Image of an item, resized by the server so the stick only downloads what it shows. */
    static String image(String itemId, String type, String tag, int maxWidth) {
        if (itemId == null) return null;
        return server() + "/Items/" + itemId + "/Images/" + type + "?maxWidth=" + maxWidth
                + "&quality=85" + (tag != null ? "&tag=" + tag : "");
    }

    static String stream(String itemId, boolean audio) {
        return server() + (audio ? "/Audio/" : "/Videos/") + itemId + "/stream?static=true&api_key=" + token;
    }

    // --- item helpers -------------------------------------------------------------------

    static JSONArray items(JSONObject o) {
        JSONArray a = o.optJSONArray("Items");
        return a != null ? a : new JSONArray();
    }

    static String tag(JSONObject item, String type) {
        JSONObject t = item.optJSONObject("ImageTags");
        return t != null ? t.optString(type, null) : null;
    }

    /** Best wide picture for a card: the item's thumb or backdrop, else its parent's. */
    static String wide(JSONObject it, int w) {
        String id = it.optString("Id");
        if (tag(it, "Thumb") != null) return image(id, "Thumb", tag(it, "Thumb"), w);
        JSONArray b = it.optJSONArray("BackdropImageTags");
        if (b != null && b.length() > 0) return image(id, "Backdrop", b.optString(0), w);
        if ("Episode".equals(it.optString("Type")) && tag(it, "Primary") != null)
            return image(id, "Primary", tag(it, "Primary"), w);
        if (it.has("ParentThumbItemId")) return image(it.optString("ParentThumbItemId"), "Thumb", it.optString("ParentThumbImageTag", null), w);
        JSONArray pb = it.optJSONArray("ParentBackdropImageTags");
        if (pb != null && pb.length() > 0) return image(it.optString("ParentBackdropItemId"), "Backdrop", pb.optString(0), w);
        if (tag(it, "Primary") != null) return image(id, "Primary", tag(it, "Primary"), w);
        return null;
    }

    /** Full-screen backdrop for the hero area. */
    static String backdrop(JSONObject it) {
        JSONArray b = it.optJSONArray("BackdropImageTags");
        if (b != null && b.length() > 0) return image(it.optString("Id"), "Backdrop", b.optString(0), 1280);
        JSONArray pb = it.optJSONArray("ParentBackdropImageTags");
        if (pb != null && pb.length() > 0) return image(it.optString("ParentBackdropItemId"), "Backdrop", pb.optString(0), 1280);
        if (it.has("SeriesId")) return image(it.optString("SeriesId"), "Backdrop", null, 1280);
        return wide(it, 1280);
    }

    static int percent(JSONObject it) {
        JSONObject u = it.optJSONObject("UserData");
        return u == null ? 0 : (int) u.optDouble("PlayedPercentage", 0);
    }

    static long positionTicks(JSONObject it) {
        JSONObject u = it.optJSONObject("UserData");
        return u == null ? 0 : u.optLong("PlaybackPositionTicks", 0);
    }

    static String minutes(JSONObject it) {
        long t = it.optLong("RunTimeTicks", 0);
        if (t <= 0) return null;
        long m = Math.round(t / 600000000.0);
        return m >= 60 ? (m / 60) + "h " + (m % 60) + "m" : m + " min";
    }

    private Jf() {}
}
