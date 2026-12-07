package app.bayt;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

/**
 * A round sky for each prayer: Fajr dawn, Dhuhr midday sun, Asr low afternoon sun, Maghrib sunset on the
 * horizon, Isha crescent and stars. Drawn once (no animation), so it costs nothing on screen.
 */
final class PrayerIcon extends View {
    private final int prayer;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    PrayerIcon(Context c, int prayer) {
        super(c);
        this.prayer = prayer;
    }

    @Override protected void onDraw(Canvas cv) {
        float w = getWidth(), h = getHeight(), r = Math.min(w, h) / 2f, cx = w / 2f, cy = h / 2f;
        Path clip = new Path();
        clip.addCircle(cx, cy, r, Path.Direction.CW);
        cv.save();
        cv.clipPath(clip);
        switch (prayer) {
            case Prayer.FAJR:
                sky(cv, w, h, 0xFF16234A, 0xFF6B5B8E, 0xFFF2A27E);
                sun(cv, cx, h * 0.80f, r * 0.30f, 0xFFFFE2B8, 0x66FFC79A, 2.4f);
                ground(cv, w, h, h * 0.80f, 0xFF1C1F3D);
                star(cv, w * 0.30f, h * 0.27f, r * 0.10f, 0xCCFFFFFF);
                star(cv, w * 0.70f, h * 0.20f, r * 0.07f, 0x99FFFFFF);
                break;
            case Prayer.DHUHR:
                sky(cv, w, h, 0xFF2F7FD6, 0xFF5AA7E8, 0xFFA9D8F6);
                sun(cv, cx, cy, r * 0.26f, 0xFFFFF6D6, 0x80FFF1B0, 2.4f);
                rays(cv, cx, cy, r * 0.40f, r * 0.58f, r * 0.07f, 0xCCFFF6D6);
                break;
            case Prayer.ASR:
                sky(cv, w, h, 0xFF4E8FD0, 0xFFE9B36A, 0xFFF6D9A0);
                sun(cv, w * 0.62f, h * 0.60f, r * 0.27f, 0xFFFFEBC4, 0x80FFD27A, 2.5f);
                ground(cv, w, h, h * 0.84f, 0xFF7A5A3A);
                break;
            case Prayer.MAGHRIB:
                sky(cv, w, h, 0xFF2E2560, 0xFFC4567A, 0xFFF59A4F);
                sun(cv, cx, h * 0.70f, r * 0.34f, 0xFFFFD58A, 0x80FF9E5A, 2.3f);
                ground(cv, w, h, h * 0.70f, 0xFF231B45);
                break;
            default: // Isha
                sky(cv, w, h, 0xFF070E24, 0xFF101C40, 0xFF1D2D5E);
                Path moon = new Path(), bite = new Path();
                float mx = w * 0.46f, my = h * 0.52f, mr = r * 0.40f;
                moon.addCircle(mx, my, mr, Path.Direction.CW);
                bite.addCircle(mx + mr * 0.50f, my - mr * 0.30f, mr * 0.86f, Path.Direction.CW);
                moon.op(bite, Path.Op.DIFFERENCE);
                paint.setShader(null);
                paint.setColor(0xFFF6E7BF);
                cv.drawPath(moon, paint);
                star(cv, w * 0.72f, h * 0.30f, r * 0.12f, 0xFFF6E7BF);
                star(cv, w * 0.30f, h * 0.24f, r * 0.06f, 0x99FFFFFF);
                star(cv, w * 0.76f, h * 0.68f, r * 0.05f, 0x80FFFFFF);
                break;
        }
        cv.restore();
        // a hairline rim so the disc reads on any picture underneath
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, r * 0.035f));
        paint.setColor(0x40FFFFFF);
        cv.drawCircle(cx, cy, r - paint.getStrokeWidth() / 2, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void sky(Canvas cv, float w, float h, int top, int mid, int bottom) {
        paint.setShader(new LinearGradient(0, 0, 0, h, new int[] {top, mid, bottom}, new float[] {0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        cv.drawRect(0, 0, w, h, paint);
        paint.setShader(null);
    }

    /** Sun with a soft glow around it. */
    private void sun(Canvas cv, float x, float y, float r, int core, int glow, float spread) {
        paint.setShader(new RadialGradient(x, y, r * spread, new int[] {glow, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
        cv.drawCircle(x, y, r * spread, paint);
        paint.setShader(null);
        paint.setColor(core);
        cv.drawCircle(x, y, r, paint);
    }

    private void rays(Canvas cv, float x, float y, float r1, float r2, float width, int color) {
        paint.setShader(null);
        paint.setColor(color);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians(i * 45 + 22.5);
            cv.drawLine(x + (float) Math.cos(a) * r1, y + (float) Math.sin(a) * r1,
                    x + (float) Math.cos(a) * r2, y + (float) Math.sin(a) * r2, paint);
        }
        paint.setStyle(Paint.Style.FILL);
    }

    private void ground(Canvas cv, float w, float h, float y, int color) {
        paint.setShader(null);
        paint.setColor(color);
        cv.drawRect(0, y, w, h, paint);
    }

    private void star(Canvas cv, float x, float y, float r, int color) {
        Path p = new Path();
        for (int i = 0; i < 8; i++) { // four-pointed star
            double a = Math.toRadians(-90 + i * 45);
            float rr = i % 2 == 0 ? r : r * 0.36f;
            float px = x + (float) Math.cos(a) * rr, py = y + (float) Math.sin(a) * rr;
            if (i == 0) p.moveTo(px, py); else p.lineTo(px, py);
        }
        p.close();
        paint.setShader(null);
        paint.setColor(color);
        cv.drawPath(p, paint);
    }
}
