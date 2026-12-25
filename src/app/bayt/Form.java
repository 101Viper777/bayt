package app.bayt;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.function.Supplier;

/** Remote-friendly form pieces for the Settings, server and location screens. */
final class Form {
    private static final int HINT = 0x99F4EFE4;

    /** A full screen with a title, a line under it, and a scrolling column; returns the column. */
    static LinearLayout screen(Activity a, String title, String sub) {
        Context c = a;
        FrameLayout root = new FrameLayout(c);
        root.setBackground(Ui.gradient(GradientDrawable.Orientation.TL_BR, 0xFF132036, 0xFF05080E));
        ScrollView sv = new ScrollView(c);
        sv.setVerticalScrollBarEnabled(false);
        sv.setFillViewport(true);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, Ui.dp(c, 36), 0, Ui.dp(c, 120));
        TextView t = Ui.plain(c, 28, Ui.TEXT, Ui.BOLD);
        t.setText(title);
        col.addView(t);
        if (sub != null) {
            TextView s = Ui.text(c, 14, Ui.DIM, Typeface.DEFAULT);
            s.setText(sub);
            s.setLineSpacing(Ui.dp(c, 3), 1f);
            s.setPadding(0, Ui.dp(c, 8), 0, Ui.dp(c, 8));
            col.addView(s);
        }
        sv.addView(col, new FrameLayout.LayoutParams(Ui.dp(c, 720), -2, Gravity.CENTER_HORIZONTAL));
        root.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        a.setContentView(root);
        return col;
    }

    static void header(LinearLayout col, String title) {
        Context c = col.getContext();
        TextView h = Ui.plain(c, 12, Ui.GOLD, Ui.MEDIUM);
        h.setText(title.toUpperCase(java.util.Locale.ROOT));
        h.setLetterSpacing(0.12f);
        h.setPadding(Ui.dp(c, 4), Ui.dp(c, 26), 0, Ui.dp(c, 8));
        col.addView(h);
    }

    static void note(LinearLayout col, String text) {
        Context c = col.getContext();
        TextView n = Ui.text(c, 12.5f, Ui.FAINT, Typeface.DEFAULT);
        n.setText(text);
        n.setLineSpacing(Ui.dp(c, 2), 1f);
        n.setPadding(Ui.dp(c, 4), Ui.dp(c, 6), Ui.dp(c, 4), Ui.dp(c, 2));
        col.addView(n);
    }

    private static StateListDrawable focusBg(Context c) {
        StateListDrawable bg = new StateListDrawable();
        bg.addState(new int[] {android.R.attr.state_focused}, focused(c));
        bg.addState(new int[] {}, Ui.round(0x59132036, Ui.dp(c, 12)));
        return bg;
    }

    /** The look of whatever the remote is on. */
    static GradientDrawable focused(Context c) {
        GradientDrawable on = Ui.round(0xFF1F3152, Ui.dp(c, 12));
        on.setStroke(Ui.dp(c, 2), Ui.GOLD);
        return on;
    }

    /** What a row does when OK, Left or Right is pressed: step is -1 (Left), 0 (OK) or +1 (Right). */
    interface Step { void step(int dir); }

    /**
     * One setting: label (and an optional hint under it) on the left, its current value on the right.
     * OK runs the action. A number (leftRight) is changed in place: OK starts, Left/Right step, and OK,
     * Back or moving away finishes.
     */
    static View row(LinearLayout col, String label, String hint, Supplier<String> value, Step step, boolean leftRight) {
        Context c = col.getContext();
        LinearLayout r = new LinearLayout(c);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(Ui.dp(c, 20), Ui.dp(c, 12), Ui.dp(c, 20), Ui.dp(c, 12));
        r.setMinimumHeight(Ui.dp(c, 56));
        r.setBackground(focusBg(c));
        r.setFocusable(true);
        LinearLayout words = new LinearLayout(c);
        words.setOrientation(LinearLayout.VERTICAL);
        TextView l = Ui.text(c, 16, Ui.TEXT, Ui.MEDIUM);
        l.setText(label);
        words.addView(l);
        if (hint != null) {
            TextView h = Ui.text(c, 12, HINT, Typeface.DEFAULT);
            h.setText(hint);
            h.setPadding(0, Ui.dp(c, 4), 0, 0);
            words.addView(h);
        }
        r.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        final TextView v = Ui.text(c, 15, Ui.GOLD, Ui.MEDIUM);
        v.setGravity(Gravity.END);
        v.setPadding(Ui.dp(c, 16), 0, 0, 0);
        v.setMaxWidth(Ui.dp(c, 340));
        r.addView(v);
        final boolean[] editing = new boolean[1];
        final Runnable refresh = () -> {
            String s = value != null ? value.get() : null;
            boolean f = r.isFocused();
            v.setText(s == null ? (f ? "›" : "") : editing[0] ? "‹  " + s + "  ›" : s);
        };
        refresh.run();
        r.setOnFocusChangeListener((x, has) -> { if (!has) editing[0] = false; refresh.run(); });
        r.setOnClickListener(x -> {
            if (leftRight) editing[0] = !editing[0];
            else step.step(0);
            refresh.run();
        });
        if (leftRight) {
            r.setOnKeyListener((x, code, e) -> {
                if (!editing[0]) return false;
                if (code == KeyEvent.KEYCODE_BACK) {
                    if (e.getAction() == KeyEvent.ACTION_UP) { editing[0] = false; refresh.run(); }
                    return true;
                }
                if (code != KeyEvent.KEYCODE_DPAD_LEFT && code != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
                if (e.getAction() == KeyEvent.ACTION_DOWN) { step.step(code == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1); refresh.run(); }
                return true;
            });
        }
        r.setTag(refresh);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = Ui.dp(c, 6);
        col.addView(r, lp);
        return r;
    }

    /** On/off, stored under a key. */
    static View toggle(LinearLayout col, String label, String hint, String key, Runnable after) {
        return toggle(col, label, hint, () -> Prefs.on(key), on -> {
            Prefs.set(key, on);
            if (after != null) after.run();
        });
    }

    interface Set { void set(boolean on); }

    /** On/off, drawn as a switch; OK flips it. */
    static View toggle(LinearLayout col, String label, String hint, Supplier<Boolean> get, Set set) {
        LinearLayout r = (LinearLayout) row(col, label, hint, null, d -> set.set(!get.get()), false);
        Context c = col.getContext();
        r.removeViewAt(1);
        final Switch s = new Switch(c);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(c, 44), Ui.dp(c, 24));
        lp.leftMargin = Ui.dp(c, 16);
        r.addView(s, lp);
        final Runnable refresh = () -> {
            s.on = get.get();
            s.invalidate();
            r.setContentDescription(label + ", " + (s.on ? "on" : "off"));
        };
        refresh.run();
        r.setOnFocusChangeListener(null);
        r.setOnClickListener(x -> { set.set(!get.get()); refresh.run(); });
        r.setTag(refresh);
        return r;
    }

    private static final class Switch extends View {
        boolean on;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Switch(Context c) { super(c); }
        @Override protected void onDraw(Canvas g) {
            float w = getWidth(), h = getHeight(), r = h / 2;
            p.setColor(on ? Ui.GOLD : 0x40F4EFE4);
            g.drawRoundRect(0, 0, w, h, r, r, p);
            p.setColor(on ? 0xFF0A111C : 0xFFF4EFE4);
            g.drawCircle(on ? w - r : r, r, r - Ui.dp(getContext(), 3), p);
        }
    }

    /** Something to read, not to change: the remote passes over it. */
    static View info(LinearLayout col, String label, String hint, Supplier<String> value) {
        View r = row(col, label, hint, value, d -> {}, false);
        r.setOnClickListener(null);
        r.setClickable(false);
        r.setFocusable(false);
        r.setBackground(null);
        return r;
    }

    /** A plain action, such as opening another screen. */
    static View action(LinearLayout col, String label, String hint, Supplier<String> value, Runnable run) {
        return row(col, label, hint, value, d -> { if (d == 0) run.run(); }, false);
    }

    /** Re-reads every row's value (after something changed several at once). */
    static void refresh(LinearLayout col) {
        for (int i = 0; i < col.getChildCount(); i++) {
            Object t = col.getChildAt(i).getTag();
            if (t instanceof Runnable) ((Runnable) t).run();
        }
    }

    static EditText field(Context c, String hint, int inputType) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setHintTextColor(Ui.FAINT);
        e.setTextColor(Ui.TEXT);
        e.setTextSize(17);
        e.setSingleLine(true);
        e.setPadding(Ui.dp(c, 16), 0, Ui.dp(c, 16), 0);
        e.setInputType(inputType);
        e.setImeOptions(EditorInfo.IME_ACTION_DONE);
        StateListDrawable bg = new StateListDrawable();
        GradientDrawable on = Ui.round(0xFF1B2B47, Ui.dp(c, 10));
        on.setStroke(Ui.dp(c, 2), Ui.GOLD);
        bg.addState(new int[] {android.R.attr.state_focused}, on);
        bg.addState(new int[] {}, Ui.round(0xFF132036, Ui.dp(c, 10)));
        e.setBackground(bg);
        return e;
    }

    static final int TEXT = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
    static final int URL = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI;
    static final int NUMBER = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED;

    static TextView button(Context c, String text, Runnable run) {
        TextView go = Ui.plain(c, 16, 0xFF0A111C, Ui.BOLD);
        go.setText(text);
        go.setGravity(Gravity.CENTER);
        go.setFocusable(true);
        go.setPadding(Ui.dp(c, 22), 0, Ui.dp(c, 22), 0);
        StateListDrawable bg = new StateListDrawable();
        bg.addState(new int[] {android.R.attr.state_focused}, Ui.round(Ui.GOLD, Ui.dp(c, 10)));
        bg.addState(new int[] {}, Ui.round(0xFF8F7748, Ui.dp(c, 10)));
        go.setBackground(bg);
        go.setOnClickListener(v -> run.run());
        return go;
    }

    /** A field with a button beside it, as one line. */
    static LinearLayout fieldLine(LinearLayout col, EditText f, TextView b) {
        Context c = col.getContext();
        LinearLayout line = new LinearLayout(c);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.addView(f, new LinearLayout.LayoutParams(0, Ui.dp(c, 50), 1));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-2, Ui.dp(c, 50));
        bp.leftMargin = Ui.dp(c, 12);
        line.addView(b, bp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = Ui.dp(c, 8);
        col.addView(line, lp);
        return line;
    }

    static TextView status(LinearLayout col) {
        TextView s = Ui.text(col.getContext(), 13.5f, Ui.GOLD, Ui.MEDIUM);
        s.setPadding(Ui.dp(col.getContext(), 4), Ui.dp(col.getContext(), 6), 0, Ui.dp(col.getContext(), 6));
        col.addView(s);
        return s;
    }

    private Form() {}
}
