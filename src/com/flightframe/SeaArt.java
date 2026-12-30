package com.flightframe;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LightingColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;

/** A cruise ship on the water, on its card: the waves are as high and as long as they are out there, and in port it is tied to a pier. */
final class SeaArt {
    private static final float WATER = 158;  // The height of the waterline in the picture.
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG), image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path path = new Path();
    private final RectF at = new RectF();
    private Bitmap side;
    private float[] lights = {};  // Windows that shine at night: x and y in the ship's units.

    SeaArt() { line.setStyle(Paint.Style.STROKE); line.setStrokeCap(Paint.Cap.ROUND); }

    void side(Bitmap b) {
        if (b == side) return;
        side = b;
        lights = new float[0];
        if (b == null) return;
        float k = b.getWidth() / ShipArt.LONG;
        float[] found = new float[2 * 220];
        int n = 0;
        for (int i = 0; i < 700 && n < found.length; i++) {
            float x = 60 + (i * 137.508f) % 900, y = 95 + (i * 61.803f) % 105;
            y = 95 + Math.round((y - 95) / 9) * 9;
            int px = (int) (x * k), py = (int) (y * k);
            if (px < b.getWidth() && py < b.getHeight() && b.getPixel(px, py) >>> 24 > 230 && b.getPixel(px, Math.max(0, (int) ((y - 14) * k))) >>> 24 > 230) { found[n++] = x; found[n++] = y; }
        }
        lights = java.util.Arrays.copyOf(found, n);
    }

    /** What sailors call waves this high. */
    static String called(float metres) {
        return metres < 0.1f ? "Like glass" : metres < 0.5f ? "Smooth sea" : metres < 1.25f ? "Slight sea" : metres < 2.5f ? "Moderate sea" : metres < 4 ? "Rough sea" : metres < 6 ? "Very rough sea" : "High sea";
    }

    /** high: of the waves in meters, -1 when not known. period: in seconds. dark: from 0 by day to 1 at night. */
    void draw(Canvas c, int w, int h, boolean tied, float high, float period, float knots, float dark, long now) {
        float t = now % 3600000 / 1000f, waves = tied ? 0.15f : high < 0 ? 0.6f : high;
        float swell = Math.min(13, 0.9f + waves * 2.3f), wide = tied ? 46 : Math.max(44, Math.min(170, 1.4f * (period > 0 ? period * period : 30)));
        int far = RocketArt.mix(0xff5f9dbb, 0xff0c1c2c, dark), deep = RocketArt.mix(0xff17618c, 0xff061220, dark), front = RocketArt.mix(0xff1f76a3, 0xff0a1b2b, dark);
        fill.setColor(0xff000000);
        fill.setShader(new LinearGradient(0, 118, 0, h, far, deep, Shader.TileMode.CLAMP));
        c.drawRect(0, 118, w, h, fill);
        fill.setShader(null);
        float run = tied ? 5 : 12 + knots * 2.2f;  // The water goes by to the right, as the bow points to the left.
        wave(c, w, 137, swell * 0.4f, wide * 0.6f, t * run * 0.45f, h, RocketArt.mix(0xff3f86aa, 0xff0b1a29, dark));
        float slow = Math.max(3.2f, period), beat = (float) Math.sin(t * 2 * Math.PI / slow), heave = tied ? beat * 0.3f : beat * swell * 0.2f;
        c.save();
        c.translate(w / 2f, WATER + heave);
        if (!tied) c.rotate((float) Math.sin(t * 2 * Math.PI / slow + 1.2) * Math.min(1.7f, waves * 0.33f));
        if (side != null) {
            float k = 336f / ShipArt.LONG;
            at.set(-168, -ShipArt.DEEP * k, 168, (ShipArt.HIGH - ShipArt.DEEP) * k);
            image.setColorFilter(dark < 0.05f ? null : new LightingColorFilter(RocketArt.mix(0xffffffff, 0xff5c6680, dark), 0));
            c.drawBitmap(side, null, at, image);
            if (dark > 0.4f) {
                fill.setColor((int) (230 * Math.min(1, (dark - 0.4f) * 2)) << 24 | 0xffd98a);
                for (int i = 0; i + 1 < lights.length; i += 2) { float x = lights[i] * k - 165.5f, y = (lights[i + 1] - ShipArt.DEEP) * k; c.drawRect(x, y, x + 1.7f, y + 1.3f, fill); }
            }
        }
        c.restore();
        wave(c, w, WATER + 4, swell * 0.55f, wide * 0.85f, t * run, h, front);
        if (!tied && waves > 1.2f) caps(c, w, WATER + 4, swell * 0.55f, wide * 0.85f, t * run, dark);
        if (knots > 2) bow(c, w / 2f - 166, WATER + 3 + heave, knots, t, dark);
        wave(c, w, WATER + 20, swell * 0.8f, wide * 1.15f, t * run * 1.35f, h, RocketArt.mix(0xff175d86, 0xff081624, dark));
        if (!tied && waves > 1.8f) caps(c, w, WATER + 20, swell * 0.8f, wide * 1.15f, t * run * 1.35f, dark);
        wave(c, w, WATER + 40, swell, wide * 1.5f, t * run * 1.8f, h, RocketArt.mix(0xff114a6d, 0xff050f1a, dark));
        if (tied) pier(c, w, h, heave, dark);
    }

    private static float height(float x, float shift, float wide, float swell) {
        double a = (x - shift) * 2 * Math.PI / wide;
        return (float) (Math.sin(a) + 0.35 * Math.sin(a * 0.57 + 1.3) + 0.18 * Math.sin(2 * a + 0.4)) * swell;  // Uneven, and a little steeper on one side.
    }

    private void wave(Canvas c, int w, float y, float swell, float wide, float shift, int h, int color) {
        path.rewind();
        path.moveTo(0, h);
        for (int x = 0; x <= w; x += 8) path.lineTo(x, y - height(x, shift, wide, swell));
        path.lineTo(w, h);
        path.close();
        fill.setColor(color);
        c.drawPath(path, fill);
    }

    /** White tops, where the water is highest. */
    private void caps(Canvas c, int w, float y, float swell, float wide, float shift, float dark) {
        line.setColor((int) (200 - 110 * dark) << 24 | 0xffffff);
        line.setStrokeWidth(1.5f);
        for (int x = 4; x < w; x += 7) {
            float a = height(x, shift, wide, swell), b = height(x + 7, shift, wide, swell);
            if (a > swell * 0.85f && b > swell * 0.75f) c.drawLine(x, y - a, x + 7, y - b, line);
        }
    }

    /** The white water at the bow, and along the hull. */
    private void bow(Canvas c, float x, float y, float knots, float t, float dark) {
        float big = Math.min(1, knots / 20);
        int white = (int) (225 - 110 * dark);
        for (int i = 0; i < 9; i++) {
            float go = ((i / 9f + t * 0.55f) % 1), r = (1.6f + 2.6f * (1 - go)) * big;
            fill.setColor((int) (white * (1 - go)) << 24 | 0xffffff);
            c.drawCircle(x + 9 + go * 66, y - 2.5f * big * (1 - go) + (i % 3) * 0.9f, r, fill);
        }
        line.setStrokeWidth(1.3f);
        for (int i = 0; i < 6; i++) {
            float go = (i / 6f + t * 0.16f) % 1;
            line.setColor((int) (white * 0.55f * (1 - go * 0.6f)) << 24 | 0xffffff);
            c.drawLine(x + 70 + go * 262, y + 1, x + 92 + go * 262, y + 1.6f, line);
        }
    }

    /** In front of the ship, with ropes to its bow and stern. */
    private void pier(Canvas c, int w, int h, float heave, float dark) {
        float top = h - 34;
        int light = RocketArt.mix(0xffb9b3a7, 0xff333a42, dark), stone = RocketArt.mix(0xff8d877b, 0xff20262d, dark), edge = RocketArt.mix(0xff5d584f, 0xff12161b, dark);
        fill.setColor(stone);
        c.drawRect(0, top, w, h, fill);
        fill.setColor(light);
        c.drawRect(0, top, w, top + 7, fill);
        fill.setColor(edge);
        c.drawRect(0, top + 7, w, top + 9, fill);
        for (int x = 14; x < w; x += 46) { c.drawRoundRect(x, top + 9, x + 9, h, 2, 2, fill); }
        float bow = w / 2f - 146, stern = w / 2f + 152, y = WATER + heave;
        rope(c, bow, y - 13, 60, top + 1);
        rope(c, bow + 3, y - 12, 96, top + 1);
        rope(c, stern, y - 12, w - 58, top + 1);
        rope(c, stern - 3, y - 12, w - 96, top + 1);
        for (float x : new float[] {60, 96, w - 96, w - 58}) {
            fill.setColor(RocketArt.mix(0xffe0b23c, 0xff6b5a2c, dark));
            c.drawRoundRect(x - 3.5f, top - 5, x + 3.5f, top + 3, 1.5f, 1.5f, fill);
            c.drawRoundRect(x - 5, top - 6.5f, x + 5, top - 3.5f, 1.5f, 1.5f, fill);
        }
        line.setColor(RocketArt.mix(0xffe8ecee, 0xff77808a, dark));  // The gangway.
        line.setStrokeWidth(2.6f);
        c.drawLine(w * 0.55f, y - 9, w * 0.62f, top + 1, line);
        line.setStrokeWidth(0.9f);
        c.drawLine(w * 0.55f, y - 15, w * 0.62f, top - 5, line);
        if (dark > 0.4f) for (int x = 30; x < w; x += 103) {
            fill.setColor(0x30ffd98a);
            c.drawCircle(x, top - 17, 9, fill);
            fill.setColor(0xffffe2a6);
            c.drawCircle(x, top - 17, 1.8f, fill);
            line.setColor(0xff59616b);
            line.setStrokeWidth(1.2f);
            c.drawLine(x, top - 15, x, top, line);
        }
    }

    private void rope(Canvas c, float x1, float y1, float x2, float y2) {
        path.rewind();
        path.moveTo(x1, y1);
        path.quadTo((x1 + x2) / 2 + (x2 - x1) * 0.12f, Math.max(y1, y2) - 1, x2, y2 - 4);
        line.setColor(0xffe9e0c8);
        line.setStrokeWidth(1.3f);
        c.drawPath(path, line);
    }
}
