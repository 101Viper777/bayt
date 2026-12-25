package app.bayt;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Colours, sizes and the card views shared by every screen. */
final class Ui {
    static final int BG = 0xFF0A111C, PANEL = 0xFF132036, GOLD = 0xFFD9B25F, TEXT = 0xFFF4EFE4,
            DIM = 0xB3F4EFE4, FAINT = 0x66F4EFE4, PLATE = 0xFFF1ECE1;
    static final Typeface LIGHT = Typeface.create("sans-serif-light", Typeface.NORMAL);
    static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    static final Typeface BOLD = Typeface.create("sans-serif", Typeface.BOLD);

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static TextView text(Context c, float sp, int color, Typeface face) {
        TextView t = new TextView(c);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setIncludeFontPadding(false);
        t.setTextDirection(View.TEXT_DIRECTION_LOCALE);
        return t;
    }

    /** Crisp text for the header: no shadow. */
    static TextView plain(Context c, float sp, int color, Typeface face) {
        TextView t = text(c, sp, color, face);
        t.setShadowLayer(0, 0, 0, 0);
        return t;
    }

    static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(0x33F4EFE4);
        return v;
    }

    static TextView line(Context c, float sp, int color, Typeface face) {
        TextView t = text(c, sp, color, face);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    static GradientDrawable round(int color, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusPx);
        return g;
    }

    static GradientDrawable gradient(GradientDrawable.Orientation o, int... colors) {
        return new GradientDrawable(o, colors);
    }

    static void clip(View v, final float radiusPx, final boolean oval) {
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline out) {
                if (oval) out.setOval(0, 0, view.getWidth(), view.getHeight());
                else out.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radiusPx);
            }
        });
        v.setClipToOutline(true);
    }

    /**
     * The reciters' pictures have a dark frame and a name band baked in. Zoom 20 % around a point a
     * third of the way down, so the frame and band fall outside the circle and the face fills it.
     */
    static void fillCircle(final ImageView v) {
        v.setScaleType(ImageView.ScaleType.CENTER_CROP);
        v.addOnLayoutChangeListener((view, l, t, r, b, ol, ot, or, ob) -> {
            view.setPivotX((r - l) / 2f);
            view.setPivotY((b - t) * 0.3f);
        });
        v.setScaleX(1.2f);
        v.setScaleY(1.2f);
    }

    static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    static FrameLayout.LayoutParams flp(int w, int h, int gravity) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(w, h);
        p.gravity = gravity;
        return p;
    }

    static View ring(Context c, float radiusPx, boolean oval) {
        View r = new View(c);
        GradientDrawable g = new GradientDrawable();
        g.setShape(oval ? GradientDrawable.OVAL : GradientDrawable.RECTANGLE);
        if (!oval) g.setCornerRadius(radiusPx);
        g.setStroke(dp(c, 2.5f), GOLD);
        g.setColor(Color.TRANSPARENT);
        r.setBackground(g);
        r.setAlpha(0f);
        return r;
    }

    // --- cards ---------------------------------------------------------------------------

    /** 16:9 picture card with title, subtitle and an optional progress line. */
    static FrameLayout wide(Context c, int wDp, int hDp, String image, String title, String sub, int percent,
                            Runnable onFocus, Runnable onClick) {
        FrameLayout card = new FrameLayout(c);
        FrameLayout face = new FrameLayout(c);
        float r = dp(c, 10);
        face.setBackground(round(PANEL, r));
        clip(face, r, false);
        ImageView img = new ImageView(c);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        face.addView(img, new FrameLayout.LayoutParams(-1, -1));
        if (title != null) { // no title: the picture carries its own (library covers)
        View scrim = new View(c);
        scrim.setBackground(gradient(GradientDrawable.Orientation.BOTTOM_TOP, 0xE6000000, 0x00000000));
        face.addView(scrim, flp(-1, dp(c, hDp * 0.6f), Gravity.BOTTOM));
        LinearLayout labels = new LinearLayout(c);
        labels.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(c, 10);
        labels.setPadding(pad, 0, pad, dp(c, percent > 0 ? 12 : 9));
        TextView t = line(c, 13, TEXT, MEDIUM);
        t.setText(title);
        labels.addView(t);
        if (sub != null) {
            TextView s = line(c, 10.5f, DIM, Typeface.DEFAULT);
            s.setText(sub);
            s.setPadding(0, dp(c, 3), 0, 0);
            labels.addView(s);
        }
        face.addView(labels, flp(-1, -2, Gravity.BOTTOM));
        }
        if (percent > 0) {
            View track = new View(c);
            track.setBackgroundColor(0x40FFFFFF);
            face.addView(track, flp(-1, dp(c, 3), Gravity.BOTTOM));
            View fill = new View(c);
            fill.setBackgroundColor(GOLD);
            face.addView(fill, flp(dp(c, wDp) * Math.min(percent, 100) / 100, dp(c, 3), Gravity.BOTTOM | Gravity.START));
        }
        card.addView(face, new FrameLayout.LayoutParams(dp(c, wDp), dp(c, hDp)));
        View ring = ring(c, r, false);
        card.addView(ring, new FrameLayout.LayoutParams(dp(c, wDp), dp(c, hDp)));
        Img.into(img, image, true);
        card.setFocusable(true);
        card.setOnFocusChangeListener(new Lift(face, ring).listener(onFocus));
        card.setOnClickListener(v -> { if (onClick != null) onClick.run(); });
        return card;
    }

    /**
     * A TV channel: its whole logo, centred with room around it. A bundled picture (Img.RES) is made for
     * the card and fills it. The name is written only when there is no logo.
     */
    static FrameLayout channel(Context c, String image, String name, Runnable onFocus, Runnable onClick) {
        FrameLayout card = new FrameLayout(c);
        FrameLayout face = new FrameLayout(c);
        float r = dp(c, 10);
        face.setBackground(round(PANEL, r));
        clip(face, r, false);
        ImageView img = new ImageView(c);
        face.addView(img, new FrameLayout.LayoutParams(-1, -1));
        TextView label = line(c, 15, TEXT, MEDIUM);
        label.setText(name);
        label.setGravity(Gravity.CENTER);
        label.setPadding(dp(c, 10), 0, dp(c, 10), 0);
        if (image != null && image.startsWith(Img.RES)) {
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            Img.into(img, image, true);
        } else if (image == null) {
            face.addView(label, new FrameLayout.LayoutParams(-1, -1));
        } else {
            img.setScaleType(ImageView.ScaleType.FIT_CENTER);
            img.setPadding(dp(c, 24), dp(c, 17), dp(c, 24), dp(c, 17));
            Img.logo(image, (b, onLight) -> {
                if (b == null) { face.addView(label, new FrameLayout.LayoutParams(-1, -1)); return; }
                if (onLight) face.setBackground(round(PLATE, r));
                img.setImageBitmap(b);
            });
        }
        card.addView(face, new FrameLayout.LayoutParams(dp(c, 168), dp(c, 95)));
        View ring = ring(c, r, false);
        card.addView(ring, new FrameLayout.LayoutParams(dp(c, 168), dp(c, 95)));
        card.setContentDescription(name);
        card.setFocusable(true);
        card.setOnFocusChangeListener(new Lift(face, ring).listener(onFocus));
        card.setOnClickListener(v -> onClick.run());
        return card;
    }

    /** Round portrait with a name under it: Quran readers. */
    static LinearLayout portrait(Context c, int sizeDp, String image, String name, String sub,
                                 Runnable onFocus, Runnable onClick) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setClipChildren(false);
        FrameLayout circle = new FrameLayout(c);
        circle.setBackground(round(PANEL, dp(c, sizeDp)));
        clip(circle, 0, true);
        ImageView img = new ImageView(c);
        fillCircle(img);
        circle.addView(img, new FrameLayout.LayoutParams(-1, -1));
        FrameLayout holder = new FrameLayout(c);
        holder.setClipChildren(false);
        holder.addView(circle, new FrameLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        View ring = ring(c, 0, true);
        holder.addView(ring, new FrameLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        card.addView(holder);
        TextView n = text(c, 12, TEXT, MEDIUM);
        n.setText(name);
        n.setGravity(Gravity.CENTER);
        n.setMaxLines(2);
        n.setPadding(0, dp(c, 10), 0, 0);
        card.addView(n, lp(dp(c, sizeDp + 28), -2));
        if (sub != null) {
            TextView s = line(c, 10, GOLD, Typeface.DEFAULT);
            s.setText(sub);
            s.setGravity(Gravity.CENTER);
            s.setPadding(0, dp(c, 3), 0, 0);
            card.addView(s, lp(dp(c, sizeDp + 28), -2));
        }
        Img.into(img, image, false);
        card.setFocusable(true);
        card.setOnFocusChangeListener(new Lift(circle, ring).listener(onFocus));
        card.setOnClickListener(v -> { if (onClick != null) onClick.run(); });
        return card;
    }

    /** Round Adhkar card, same size and rhythm as the reciters: sun or moon on a warm or night gradient. */
    static LinearLayout adhkarCircle(Context c, int sizeDp, int from, int to, boolean morning, String arabic,
                                     String name, String sub, Runnable onFocus, Runnable onClick) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setClipChildren(false);
        LinearLayout circle = new LinearLayout(c);
        circle.setOrientation(LinearLayout.VERTICAL);
        circle.setGravity(Gravity.CENTER_HORIZONTAL);
        GradientDrawable g = gradient(GradientDrawable.Orientation.TL_BR, from, to);
        g.setShape(GradientDrawable.OVAL);
        circle.setBackground(g);
        circle.setPadding(0, dp(c, sizeDp * 0.17f), 0, 0);
        circle.addView(new Sky(c, morning), lp(dp(c, sizeDp * 0.44f), dp(c, sizeDp * 0.36f)));
        TextView ar = text(c, 13, TEXT, BOLD);
        ar.setText(arabic);
        ar.setTextDirection(View.TEXT_DIRECTION_RTL);
        ar.setPadding(0, dp(c, 5), 0, 0);
        ar.setGravity(Gravity.CENTER);
        ar.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        circle.addView(ar, lp(-1, -2));
        FrameLayout holder = new FrameLayout(c);
        holder.setClipChildren(false);
        holder.addView(circle, new FrameLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        View ring = ring(c, 0, true);
        holder.addView(ring, new FrameLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        card.addView(holder);
        TextView n = text(c, 12, TEXT, MEDIUM);
        n.setText(name);
        n.setGravity(Gravity.CENTER);
        n.setPadding(0, dp(c, 10), 0, 0);
        card.addView(n, lp(dp(c, sizeDp + 28), -2));
        TextView s = line(c, 10, GOLD, Typeface.DEFAULT);
        s.setText(sub);
        s.setGravity(Gravity.CENTER);
        s.setPadding(0, dp(c, 3), 0, 0);
        card.addView(s, lp(dp(c, sizeDp + 28), -2));
        card.setFocusable(true);
        card.setOnFocusChangeListener(new Lift(circle, ring).listener(onFocus));
        card.setOnClickListener(v -> { if (onClick != null) onClick.run(); });
        return card;
    }

    /** Big gradient card with Arabic calligraphy-sized text: Adhkar. */
    static FrameLayout adhkar(Context c, int wDp, int hDp, int from, int to, String glyph, String arabic,
                              String english, String sub, Runnable onFocus, Runnable onClick) {
        FrameLayout card = new FrameLayout(c);
        FrameLayout face = new FrameLayout(c);
        float r = dp(c, 12);
        GradientDrawable g = gradient(GradientDrawable.Orientation.TL_BR, from, to);
        g.setCornerRadius(r);
        face.setBackground(g);
        clip(face, r, false);
        TextView sym = text(c, 64, 0x33FFFFFF, LIGHT);
        sym.setText(glyph);
        sym.setShadowLayer(0, 0, 0, 0);
        face.addView(sym, flp(-2, -2, Gravity.START | Gravity.CENTER_VERTICAL));
        ((FrameLayout.LayoutParams) sym.getLayoutParams()).leftMargin = dp(c, 14);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.END);
        int pad = dp(c, 14);
        col.setPadding(pad, pad, pad, pad);
        TextView ar = text(c, 26, TEXT, BOLD);
        ar.setText(arabic);
        col.addView(ar);
        TextView en = line(c, 12, TEXT, MEDIUM);
        en.setText(english);
        en.setPadding(0, dp(c, 6), 0, 0);
        col.addView(en);
        TextView s = line(c, 10.5f, 0xCCFFFFFF, Typeface.DEFAULT);
        s.setText(sub);
        s.setPadding(0, dp(c, 3), 0, 0);
        col.addView(s);
        face.addView(col, flp(-1, -2, Gravity.END | Gravity.BOTTOM));
        card.addView(face, new FrameLayout.LayoutParams(dp(c, wDp), dp(c, hDp)));
        View ring = ring(c, r, false);
        card.addView(ring, new FrameLayout.LayoutParams(dp(c, wDp), dp(c, hDp)));
        card.setFocusable(true);
        card.setOnFocusChangeListener(new Lift(face, ring).listener(onFocus));
        card.setOnClickListener(v -> { if (onClick != null) onClick.run(); });
        return card;
    }

    /** App tile: the app's own TV banner, or its icon on a panel. */
    static FrameLayout app(Context c, Drawable banner, Drawable icon, String label, Runnable onFocus, Runnable onClick) {
        int w = 150, h = 84;
        FrameLayout card = new FrameLayout(c);
        FrameLayout face = new FrameLayout(c);
        float r = dp(c, 10);
        face.setBackground(round(PANEL, r));
        clip(face, r, false);
        ImageView img = new ImageView(c);
        if (banner != null) {
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            img.setImageDrawable(banner);
            face.addView(img, new FrameLayout.LayoutParams(-1, -1));
        } else {
            img.setScaleType(ImageView.ScaleType.FIT_CENTER);
            img.setImageDrawable(icon);
            face.addView(img, flp(dp(c, 40), dp(c, 40), Gravity.CENTER_HORIZONTAL | Gravity.TOP));
            ((FrameLayout.LayoutParams) img.getLayoutParams()).topMargin = dp(c, 12);
            TextView t = line(c, 11, TEXT, MEDIUM);
            t.setText(label);
            t.setGravity(Gravity.CENTER);
            face.addView(t, flp(-1, -2, Gravity.BOTTOM));
            ((FrameLayout.LayoutParams) t.getLayoutParams()).bottomMargin = dp(c, 9);
        }
        card.addView(face, new FrameLayout.LayoutParams(dp(c, w), dp(c, h)));
        View ring = ring(c, r, false);
        card.addView(ring, new FrameLayout.LayoutParams(dp(c, w), dp(c, h)));
        card.setFocusable(true);
        card.setOnFocusChangeListener(new Lift(face, ring).listener(onFocus));
        card.setOnClickListener(v -> { if (onClick != null) onClick.run(); });
        return card;
    }

    /** A titled horizontal row; returns {row, strip} where cards go in the strip. */
    static ViewGroup[] row(Context c, String title, String arabic) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.VERTICAL);
        LinearLayout head = new LinearLayout(c);
        head.setGravity(Gravity.BOTTOM);
        head.setPadding(dp(c, 48), dp(c, 14), dp(c, 48), 0);
        TextView t = text(c, 15, TEXT, MEDIUM);
        t.setText(title);
        if (title != null) head.addView(t);
        if (arabic != null) { // separate views, so the Arabic never reorders the dot
            TextView dot = text(c, 14, FAINT, MEDIUM);
            dot.setText("·");
            dot.setPadding(dp(c, 10), 0, dp(c, 10), 0);
            head.addView(dot);
            TextView a = text(c, 14, GOLD, MEDIUM);
            a.setTextDirection(View.TEXT_DIRECTION_RTL);
            a.setText(arabic);
            head.addView(a);
        }
        row.addView(head);
        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setClipToPadding(false);
        hs.setClipChildren(false);
        hs.setPadding(dp(c, 44), dp(c, 12), dp(c, 44), dp(c, 14));
        hs.setSmoothScrollingEnabled(true);
        LinearLayout strip = new LinearLayout(c);
        strip.setClipChildren(false);
        strip.setGravity(Gravity.TOP);
        hs.addView(strip);
        row.addView(hs);
        row.setClipChildren(false);
        return new ViewGroup[] {row, strip};
    }

    static void add(ViewGroup strip, View card) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.leftMargin = dp(card.getContext(), 6);
        p.rightMargin = dp(card.getContext(), 6);
        strip.addView(card, p);
    }

    /** Scales a face and fades its ring in on focus. */
    static final class Lift {
        final View face, ring;
        Lift(View face, View ring) { this.face = face; this.ring = ring; }
        View.OnFocusChangeListener listener(final Runnable onFocus) {
            return (v, has) -> {
                float s = has ? 1.07f : 1f;
                face.animate().scaleX(s).scaleY(s).setDuration(120).withLayer().start();
                ring.animate().scaleX(s).scaleY(s).alpha(has ? 1f : 0f).setDuration(120).start();
                if (has && onFocus != null) onFocus.run();
            };
        }
    }

    private Ui() {}
}
