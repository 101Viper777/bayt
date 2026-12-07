package app.bayt;

import android.app.Activity;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;

/**
 * Signs Bayt in to Jellyfin with your own account, once. Username and password are typed with the
 * remote and sent only to your Jellyfin server; the password is not stored, only the session token the
 * server returns. If the server has Quick Connect on, a code is shown too, to approve from your phone.
 */
public class SignIn extends Activity {
    static volatile boolean changed;

    private final Handler main = new Handler(Looper.getMainLooper());
    private EditText user, pass;
    private TextView status, code;
    private View codeBox;
    private volatile boolean done;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Jf.init(this);
        Context c = this;
        FrameLayout root = new FrameLayout(c);
        root.setBackground(Ui.gradient(GradientDrawable.Orientation.TL_BR, 0xFF132036, 0xFF05080E));

        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView title = Ui.plain(c, 30, Ui.TEXT, Ui.BOLD);
        title.setText("Sign in to Jellyfin");
        col.addView(title);
        TextView sub = Ui.plain(c, 14, Ui.DIM, Typeface.DEFAULT);
        sub.setGravity(Gravity.CENTER);
        String host = Jf.server().replaceFirst("^https?://", "");
        sub.setText(Jf.userName != null
                ? "Signed in to " + host + " as " + Jf.userName + ". Sign in below to switch account."
                : "To " + host + ", with the same account as on your phone. You only do this once.");
        sub.setPadding(0, Ui.dp(c, 10), 0, Ui.dp(c, 26));
        col.addView(sub);

        LinearLayout forms = new LinearLayout(c);
        forms.setGravity(Gravity.CENTER_VERTICAL);

        // Username and password.
        LinearLayout form = new LinearLayout(c);
        form.setOrientation(LinearLayout.VERTICAL);
        user = field(c, "Username", false);
        pass = field(c, "Password", true);
        form.addView(user, field());
        form.addView(pass, field());
        TextView go = Ui.plain(c, 16, 0xFF0A111C, Ui.BOLD);
        go.setText("Sign in");
        go.setGravity(Gravity.CENTER);
        go.setFocusable(true);
        StateListDrawable bg = new StateListDrawable();
        bg.addState(new int[] {android.R.attr.state_focused}, Ui.round(Ui.GOLD, Ui.dp(c, 10)));
        bg.addState(new int[] {}, Ui.round(0xFFB8975A, Ui.dp(c, 10)));
        go.setBackground(bg);
        go.setOnClickListener(v -> password());
        LinearLayout.LayoutParams gp = Ui.lp(Ui.dp(c, 340), Ui.dp(c, 50));
        gp.topMargin = Ui.dp(c, 14);
        form.addView(go, gp);
        pass.setOnEditorActionListener((v, id, e) -> {
            if (id == EditorInfo.IME_ACTION_DONE || id == EditorInfo.IME_ACTION_GO) { password(); return true; }
            return false;
        });
        forms.addView(form);

        // Quick Connect code (only when the server allows it).
        LinearLayout qc = new LinearLayout(c);
        qc.setOrientation(LinearLayout.VERTICAL);
        qc.setGravity(Gravity.CENTER_HORIZONTAL);
        qc.setBackground(Ui.round(0x80132036, Ui.dp(c, 16)));
        qc.setPadding(Ui.dp(c, 28), Ui.dp(c, 20), Ui.dp(c, 28), Ui.dp(c, 20));
        TextView or = Ui.plain(c, 12, Ui.GOLD, Ui.MEDIUM);
        or.setText("OR APPROVE FROM YOUR PHONE");
        or.setLetterSpacing(0.12f);
        qc.addView(or);
        code = Ui.plain(c, 44, Ui.TEXT, Ui.BOLD);
        code.setLetterSpacing(0.2f);
        code.setPadding(0, Ui.dp(c, 12), 0, Ui.dp(c, 8));
        qc.addView(code);
        TextView how = Ui.plain(c, 12, Ui.DIM, Typeface.DEFAULT);
        how.setGravity(Gravity.CENTER);
        how.setText("Jellyfin app → Settings →\nQuick Connect → enter this code");
        qc.addView(how);
        codeBox = qc;
        qc.setVisibility(View.GONE);
        LinearLayout.LayoutParams qp = Ui.lp(-2, -2);
        qp.leftMargin = Ui.dp(c, 48);
        forms.addView(qc, qp);
        col.addView(forms);

        status = Ui.plain(c, 13, Ui.GOLD, Ui.MEDIUM);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, Ui.dp(c, 22), 0, 0);
        col.addView(status);
        root.addView(col, Ui.flp(-2, -2, Gravity.CENTER));
        setContentView(root);
        user.requestFocus();
        new Thread(this::quickConnect, "Bayt quick connect").start();
    }

    private static EditText field(Context c, String hint, boolean secret) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setHintTextColor(Ui.FAINT);
        e.setTextColor(Ui.TEXT);
        e.setTextSize(17);
        e.setSingleLine(true);
        e.setPadding(Ui.dp(c, 16), 0, Ui.dp(c, 16), 0);
        e.setInputType(secret ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD
                : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setImeOptions(secret ? EditorInfo.IME_ACTION_DONE : EditorInfo.IME_ACTION_NEXT);
        StateListDrawable bg = new StateListDrawable();
        GradientDrawable on = Ui.round(0xFF1B2B47, Ui.dp(c, 10));
        on.setStroke(Ui.dp(c, 2), Ui.GOLD);
        bg.addState(new int[] {android.R.attr.state_focused}, on);
        bg.addState(new int[] {}, Ui.round(0xFF132036, Ui.dp(c, 10)));
        e.setBackground(bg);
        return e;
    }

    private LinearLayout.LayoutParams field() {
        LinearLayout.LayoutParams p = Ui.lp(Ui.dp(this, 340), Ui.dp(this, 50));
        p.bottomMargin = Ui.dp(this, 12);
        return p;
    }

    private void password() {
        final String u = user.getText().toString().trim(), p = pass.getText().toString();
        if (u.isEmpty()) { status.setText("Type your username first."); user.requestFocus(); return; }
        status.setText("Signing in…");
        new Thread(() -> {
            try {
                JSONObject r = auth("/Users/AuthenticateByName", new JSONObject().put("Username", u).put("Pw", p));
                success(r);
            } catch (Exception e) {
                String m = String.valueOf(e.getMessage());
                main.post(() -> status.setText(m.contains("401") ? "Wrong username or password." : "Couldn't sign in: " + m));
            }
        }, "Bayt sign in").start();
    }

    /** Shows a Quick Connect code and waits for it to be approved, when the server has it on. */
    private void quickConnect() {
        try {
            String on = new String(Jf.call("GET", "/QuickConnect/Enabled", null), StandardCharsets.UTF_8).trim();
            if (!"true".equals(on)) return;
            JSONObject init = new JSONObject(new String(Jf.call("POST", "/QuickConnect/Initiate", null), StandardCharsets.UTF_8));
            final String secret = init.getString("Secret");
            main.post(() -> { code.setText(init.optString("Code")); codeBox.setVisibility(View.VISIBLE); });
            while (!done && !isFinishing()) {
                Thread.sleep(3000);
                JSONObject s = Jf.get("/QuickConnect/Connect?Secret=" + Jf.enc(secret));
                if (s.optBoolean("Authenticated")) {
                    success(auth("/Users/AuthenticateWithQuickConnect", new JSONObject().put("Secret", secret)));
                    return;
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static JSONObject auth(String path, JSONObject body) throws Exception {
        String keep = Jf.token;
        Jf.token = null; // sign in fresh, without the old account's token
        try {
            return new JSONObject(new String(Jf.call("POST", path, body.toString()), StandardCharsets.UTF_8));
        } finally {
            Jf.token = keep;
        }
    }

    private void success(JSONObject r) throws Exception {
        if (done) return;
        done = true;
        String old = Jf.token;
        JSONObject u = r.getJSONObject("User");
        if (old != null && !old.equals(r.getString("AccessToken"))) {
            Jf.post("/Sessions/Logout", null); // ends the previous account's session on this stick
        }
        Jf.save(this, r.getString("AccessToken"), u.getString("Id"), u.getString("Name"));
        changed = true;
        main.post(() -> {
            status.setText("Signed in as " + u.optString("Name"));
            main.postDelayed(this::finish, 700);
        });
    }

    @Override protected void onDestroy() {
        done = true;
        main.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
