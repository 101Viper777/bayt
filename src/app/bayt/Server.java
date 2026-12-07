package app.bayt;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.InputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Connects Bayt to a Jellyfin server: servers on the home network answer Jellyfin's discovery broadcast
 * (UDP 7359) and are listed to pick from; any other address can be typed. Then on to sign-in.
 */
public class Server extends Activity {
    private final Handler main = new Handler(Looper.getMainLooper());
    private LinearLayout col, found;
    private TextView status;
    private EditText address;
    private volatile boolean gone;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Jf.init(this);
        col = Form.screen(this, "Connect to Jellyfin",
                "Bayt shows your Jellyfin library, Quran reciters and Live TV on the home screen. "
                        + "Pick your server, or type its address (the one you open Jellyfin with in a browser).");
        String cur = Jf.server();
        if (!cur.isEmpty()) Form.note(col, "Now connected to " + cur + (Jf.userName != null ? " as " + Jf.userName : ""));
        Form.header(col, "On your network");
        found = new LinearLayout(this);
        found.setOrientation(LinearLayout.VERTICAL);
        col.addView(found);
        TextView looking = Ui.text(this, 13.5f, Ui.DIM, Ui.MEDIUM);
        looking.setText("Looking for servers…");
        looking.setPadding(Ui.dp(this, 4), 0, 0, Ui.dp(this, 6));
        found.addView(looking);

        Form.header(col, "Server address");
        address = Form.field(this, "e.g. 192.168.1.20:8096 or https://jellyfin.example.com", Form.URL);
        if (!cur.isEmpty()) address.setText(cur);
        Form.fieldLine(col, address, Form.button(this, "Connect", () -> connect(address.getText().toString())));
        status = Form.status(col);

        Form.header(col, "No server?");
        Form.action(col, "Use Bayt without Jellyfin", "The home screen then shows prayer times and your apps. You can connect later in Settings.",
                null, () -> {
                    Prefs.set(Prefs.SKIP_JELLYFIN, true);
                    finish();
                });
        new Thread(this::discover, "Bayt discovery").start();
    }

    /** Jellyfin's own discovery: a broadcast that every server on the network answers with its address. */
    private void discover() {
        final List<JSONObject> servers = new ArrayList<>();
        try (DatagramSocket s = new DatagramSocket()) {
            s.setBroadcast(true);
            s.setSoTimeout(2500);
            byte[] ask = "who is JellyfinServer?".getBytes(StandardCharsets.UTF_8);
            s.send(new DatagramPacket(ask, ask.length, InetAddress.getByName("255.255.255.255"), 7359));
            byte[] buf = new byte[4096];
            long until = System.currentTimeMillis() + 2500;
            while (System.currentTimeMillis() < until && !gone) {
                DatagramPacket p = new DatagramPacket(buf, buf.length);
                try {
                    s.receive(p);
                } catch (SocketTimeoutException e) {
                    break;
                }
                try {
                    JSONObject o = new JSONObject(new String(p.getData(), 0, p.getLength(), StandardCharsets.UTF_8));
                    boolean dup = false;
                    for (JSONObject x : servers) dup |= x.optString("Id").equals(o.optString("Id"));
                    if (!dup && o.has("Address")) servers.add(o);
                } catch (Exception ignored) {}
            }
        } catch (Exception ignored) {}
        if (gone) return;
        main.post(() -> {
            found.removeAllViews();
            if (servers.isEmpty()) {
                Form.note(found, "None answered. Type the address below. (Servers in Docker answer only if UDP port 7359 is published.)");
                address.requestFocus();
                return;
            }
            View first = null;
            for (JSONObject o : servers) {
                final String a = o.optString("Address");
                View r = Form.action(found, o.optString("Name", "Jellyfin"), a, () -> "Connect", () -> connect(a));
                if (first == null) first = r;
            }
            first.requestFocus();
        });
    }

    private void connect(String typed) {
        final String t = typed.trim().replaceAll("/+$", "");
        if (t.isEmpty()) { status.setText("Type the server's address first."); return; }
        status.setText("Connecting…");
        new Thread(() -> {
            List<String> tries = new ArrayList<>();
            if (t.contains("://")) tries.add(t);
            else {
                boolean port = t.matches(".*:\\d+$");
                if (!port) tries.add("http://" + t + ":8096");
                tries.add("http://" + t);
                if (!port) tries.add("https://" + t);
            }
            for (String url : tries) {
                try {
                    JSONObject info = publicInfo(url);
                    final String name = info.optString("ServerName", "Jellyfin");
                    main.post(() -> connected(url, name));
                    return;
                } catch (Exception ignored) {}
            }
            main.post(() -> status.setText("No Jellyfin server answered at " + t + ". Check the address and that the stick is on the same network."));
        }, "Bayt connect").start();
    }

    private static JSONObject publicInfo(String base) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(base + "/System/Info/Public").openConnection();
        c.setConnectTimeout(4000);
        c.setReadTimeout(6000);
        try {
            if (c.getResponseCode() != 200) throw new Exception("HTTP " + c.getResponseCode());
            try (InputStream in = c.getInputStream()) {
                JSONObject o = new JSONObject(new String(Jf.read(in), StandardCharsets.UTF_8));
                if (!o.has("Id")) throw new Exception("not Jellyfin");
                return o;
            }
        } finally {
            c.disconnect();
        }
    }

    private void connected(String url, String name) {
        if (!url.equals(Jf.server())) Jf.signOut(this); // an account belongs to one server
        Prefs.set(Prefs.SERVER, url);
        Prefs.set(Prefs.SKIP_JELLYFIN, false);
        SignIn.changed = true;
        status.setText("Connected to " + name + ".");
        if (!Jf.signedIn()) startActivity(new Intent(this, SignIn.class));
        finish();
    }

    @Override protected void onDestroy() {
        gone = true;
        main.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
