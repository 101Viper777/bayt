package app.bayt;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Drawn icons for the Adhkar cards: a sun rising over the horizon (morning), a crescent and star (evening). */
final class Sky extends View {
    private final boolean morning;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);

    Sky(Context c, boolean morning) {
        super(c);
        this.morning = morning;
        fill.setColor(0xF7FFFFFF);
        line.setColor(0xF7FFFFFF);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override protected void onDraw(Canvas cv) {
        float w = getWidth(), h = getHeight(), s = Math.min(w, h);
        line.setStrokeWidth(s * 0.07f);
        if (morning) {
            float cx = w / 2, horizon = h * 0.72f, r = s * 0.22f;
            cv.save();
            cv.clipRect(0, 0, w, horizon);
            cv.drawCircle(cx, horizon, r, fill); // half sun above the horizon
            cv.restore();
            for (int i = 0; i < 5; i++) { // rays fanning upwards
                double a = Math.toRadians(180 + 22.5 + i * 33.75);
                float r1 = r * 1.45f, r2 = r * 2.05f;
                cv.drawLine(cx + (float) Math.cos(a) * r1, horizon + (float) Math.sin(a) * r1,
                        cx + (float) Math.cos(a) * r2, horizon + (float) Math.sin(a) * r2, line);
            }
            cv.drawLine(w * 0.12f, horizon, w * 0.88f, horizon, line);
        } else {
            float cx = w * 0.46f, cy = h * 0.52f, r = s * 0.34f;
            Path moon = new Path(), bite = new Path();
            moon.addCircle(cx, cy, r, Path.Direction.CW);
            bite.addCircle(cx + r * 0.48f, cy - r * 0.30f, r * 0.86f, Path.Direction.CW);
            moon.op(bite, Path.Op.DIFFERENCE);
            cv.drawPath(moon, fill);
            star(cv, w * 0.76f, h * 0.30f, s * 0.11f);
        }
    }

    private void star(Canvas cv, float x, float y, float r) {
        Path p = new Path();
        for (int i = 0; i < 8; i++) { // four-pointed star
            double a = Math.toRadians(-90 + i * 45);
            float rr = i % 2 == 0 ? r : r * 0.38f;
            float px = x + (float) Math.cos(a) * rr, py = y + (float) Math.sin(a) * rr;
            if (i == 0) p.moveTo(px, py); else p.lineTo(px, py);
        }
        p.close();
        cv.drawPath(p, fill);
    }
}
