package com.flightframe;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LightingColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * The real weather in the picture on a card: clouds, rain, snow, fog and thunderstorms, by Open-Meteo. It knows nothing of ships, so that anything with such a picture
 * can use it. In this order: sky() on the clear sky, then what stands far away, dimmed by dull(), then veil(), then what is near, then front(). Main thread, but for read().
 */
final class Skies {
    static final int DRY = 0, RAIN = 1, SNOW = 2, FOG = 3, THUNDER = 4;
    static final long GOOD = 2 * 3600000L;  // So long it counts.
    private static final String SERVICE = "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f&current=weather_code,cloud_cover,wind_speed_10m,wind_direction_10m,temperature_2m&wind_speed_unit=kn";

    private static final float THAW = 3;    // Warmer than this at the ground, in degrees Celsius, nothing falls as snow.

    /** The weather at one place. */
    static final class Now {
        final int kind;
        final float much;          // Of the rain or snow: from 0.1 to 1.
        final float clouds;        // From 0 to 1.
        final float knots, from;   // The wind.
        final float warm;          // At the ground, in degrees Celsius, or NaN.
        final long at;

        Now(int kind, float much, float clouds, float knots, float from, float warm, long at) {
            this.kind = kind == SNOW && warm > THAW ? RAIN : kind;
            this.much = much; this.clouds = clouds; this.knots = knots; this.from = from; this.warm = warm; this.at = at;
        }

        /** The same clouds and wind, but nothing falls: what is known of a place some way off. */
        Now dry() { return kind == DRY ? this : new Now(DRY, 0, clouds, knots, from, warm, at); }

        /** How far rain leans in a picture whose left is that course, for somebody who goes there so fast: to the right when more than 0. */
        float lean(float course, float speed) { return (float) Math.max(-1, Math.min(1, (speed + knots * Math.cos(Math.toRadians(from - course))) / 40)); }
    }

    static String url(double lat, double lon) { return String.format(java.util.Locale.US, SERVICE, lat, lon); }

    static Now read(String answer, long at) throws JSONException {
        JSONObject c = new JSONObject(answer).getJSONObject("current");
        int code = c.getInt("weather_code");
        double clouds = c.optDouble("cloud_cover", 0), knots = c.optDouble("wind_speed_10m", 0), from = c.optDouble("wind_direction_10m", 0);
        int kind = kind(code);
        return new Now(kind, much(code), (float) Math.max(kind == DRY ? 0 : 0.9, Math.max(0, Math.min(1, clouds / 100))), (float) Math.max(0, Math.min(120, knots)), (float) from, (float) c.optDouble("temperature_2m"), at);
    }

    /**
     * The same as the radar on the map: where that shows rain it rains, and where it shows nothing, nothing falls. said: by the forecast, or null. echo: see Weather.at().
     * Only snow where it's too warm for it isn't taken over.
     */
    static Now seen(Now said, int echo, long time) {
        if (echo == Weather.UNKNOWN) return said;
        if (echo == 0) return said == null || said.kind == FOG ? said : said.dry();
        int dbz = Math.abs(echo), kind = dbz >= 52 || said != null && said.kind == THUNDER ? THUNDER : echo < 0 ? SNOW : RAIN;
        float much = dbz < 20 && kind != SNOW ? 0.1f : dbz < 26 ? 0.35f : dbz < 36 ? 0.65f : 1;
        return said == null ? new Now(kind, much, 1, 0, 0, Float.NaN, time) : new Now(kind, much, Math.max(0.9f, said.clouds), said.knots, said.from, said.warm, said.at);
    }

    /** The codes of the World Meteorological Organization. */
    static int kind(int code) {
        return code >= 95 && code <= 99 ? THUNDER : code == 45 || code == 48 ? FOG : code >= 71 && code <= 77 || code == 85 || code == 86 ? SNOW : code >= 51 && code <= 67 || code >= 80 && code <= 82 ? RAIN : DRY;
    }

    static float much(int code) {
        switch (code) {
            case 51: case 53: case 56: return 0.1f;  // Drizzle.
            case 61: case 66: case 71: case 77: case 80: case 85: return 0.35f;
            case 55: case 57: case 63: case 73: case 81: return 0.65f;
            default: return 1;
        }
    }

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG), image = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF at = new RectF();
    private final float[] drops = new float[4 * 70];
    private Bitmap cloud, puff;   // Painted once, white. Small.
    private Now now;              // Null or old: none of this is drawn.
    private float lean;

    private final float bold;     // How much thicker and brighter than usual what falls is.

    Skies() { this(1.45f); }
    Skies(float bold) { this.bold = bold; line.setStyle(Paint.Style.STROKE); line.setStrokeCap(Paint.Cap.ROUND); }

    void set(Now n, float lean, long time) { now = n != null && Math.abs(time - n.at) < GOOD ? n : null; this.lean = lean; }

    /** How much of the blue the clouds take from sky and sea, from 0 to 1. */
    float gray() { return now == null ? 0 : now.kind != DRY ? 1 : Math.max(0, Math.min(1, (now.clouds - 0.55f) / 0.4f)) * 0.9f; }

    /** How much darker than by the sun alone everything far away is, from 0 to 1. */
    float dull() { return now == null ? 0 : now.kind == THUNDER ? 0.55f : now.kind == RAIN ? 0.16f + 0.14f * now.much : now.kind == SNOW ? 0.12f : 0.12f * gray(); }

    private static int mix(int a, int b, float k) { return RocketArt.mix(a, b, k); }

    /** A flash every eleven seconds, twice in short succession. */
    private float flash(float t) { float k = t % 11; return now.kind != THUNDER ? 0 : k < 0.1f ? 1 : k < 0.2f ? 0.25f : k < 0.3f ? 0.85f : k < 0.7f ? (0.7f - k) * 1.4f : 0; }

    /** On a clear sky, w wide and down to the horizon. dark: from 0 by day to 1 at night. t: in seconds. */
    void sky(Canvas c, int w, float horizon, float dark, float t) {
        if (now == null) return;
        float gray = gray();
        int kind = now.kind;
        if (gray > 0.02f) {
            int high = kind == THUNDER ? 0xff39434f : kind == RAIN ? 0xff66737f : 0xff8796a4, low = kind == THUNDER ? 0xff6b7782 : kind == RAIN ? 0xff98a4ac : 0xffbcc8d0;
            fill.setColor((int) (255 * gray) << 24);
            fill.setShader(new LinearGradient(0, 0, 0, horizon, mix(high, 0xff0a0f16, dark), mix(low, 0xff1a222b, dark), Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, horizon + 2, fill);
            fill.setShader(null);
        }
        if (kind == FOG) return;
        paint();
        int n = Math.round(now.clouds * 9), tint = kind == THUNDER ? 0xff6d7883 : kind == RAIN ? 0xffa0aab2 : kind == SNOW ? 0xffccd4d9 : mix(0xffffffff, 0xffc8d0d6, gray);
        image.setColorFilter(new LightingColorFilter(mix(tint, 0xff202932, dark), 0));
        for (int i = 0; i < n; i++) {
            float s = 1 + i % 3 * 0.25f, wide = 118 * s, x = (i * 97 + t * (2.5f + i % 3)) % (w + 150) - 130, y = -16 + i * 23 % 34;
            at.set(x, y, x + wide, y + wide * 0.45f);
            image.setAlpha(kind == DRY ? 225 : 255);
            c.drawBitmap(cloud, null, at, image);
        }
        image.setColorFilter(null);
        float k = flash(t);
        if (k <= 0) return;
        fill.setColor((int) (110 * k) << 24 | 0xe8f0ff);
        c.drawRect(0, 0, w, horizon, fill);
        if (k <= 0.5f) return;
        // Always at the edge, so that it never seems to strike what is in the middle.
        float x = w - 4, high = horizon / 142;
        float[] bolt = {x, 24, x - 10, 52, x - 10, 52, x - 2, 54, x - 2, 54, x - 16, 84, x - 16, 84, x - 7, 86, x - 7, 86, x - 22, 142, x - 16, 84, x - 34, 104, x - 34, 104, x - 30, 108, x - 30, 108, x - 44, 124};
        for (int i = 1; i < bolt.length; i += 2) bolt[i] *= high;
        line.setColor(0x60cfe0ff);
        line.setStrokeWidth(5);
        c.drawLines(bolt, line);
        line.setColor(0xffffffff);
        line.setStrokeWidth(1.6f);
        c.drawLines(bolt, line);
    }

    /** Between what is far and what is near, from top down. */
    void veil(Canvas c, int w, int h, float top, float horizon, float dark) {
        if (now == null || now.kind == DRY) return;
        int color = now.kind == THUNDER ? 0x70303a46 : now.kind == RAIN ? 0x40707d88 : now.kind == SNOW ? 0x40a8b4bd : 0x50c3ccd1;
        fill.setColor(color & 0xff000000 | mix(color | 0xff000000, 0xff141b22, dark) & 0xffffff);
        c.drawRect(0, top, w, h, fill);
        if (now.kind != FOG) return;
        int pale = mix(0xffcbd3d7, 0xff424c55, dark) & 0xffffff;
        fill.setColor(0xff000000);
        fill.setShader(new LinearGradient(0, 20, 0, horizon + 20, new int[] {0xa8 << 24 | pale, 0xf0 << 24 | pale, 0xa8 << 24 | pale}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, fill);
        fill.setShader(null);
    }

    /** In front of everything. floor: from there down drops splash, or h for nowhere. */
    void front(Canvas c, int w, int h, float floor, float dark, float t) {
        if (now == null || now.kind == DRY) return;
        float dim = 1 - 0.25f * dark;
        if (now.kind == RAIN || now.kind == THUNDER) {
            for (int q = 0; q < 3; q++) {  // Far, nearer, near.
                float light = Math.min(1, 0.45f + 1.57f * now.much);  // Drizzle falls in small, pale drops.
                int n = (int) ((70 - q * 16) * (0.3f + 0.7f * now.much));
                float length = (9 + q * 5) * (0.5f + bold / 2) * light, fast = (190 + q * 90) * (0.4f + 0.6f * light);
                for (int i = 0; i < n; i++) {  // Spread evenly, without rows one could see.
                    float y = (i * 0.7549f % 1 * (h + 40) + t * fast) % (h + 40) - 20, x = ((i * 0.5698f % 1 * (w + 30) + y * lean) % (w + 30) + w + 30) % (w + 30) - 15;
                    drops[4 * i] = x; drops[4 * i + 1] = y; drops[4 * i + 2] = x + length * lean; drops[4 * i + 3] = y + length;
                }
                line.setColor((int) Math.min(235, (70 + q * 35) * dim * bold * (0.4f + 0.6f * light)) << 24 | 0xe4eef4);
                line.setStrokeWidth((0.6f + q * 0.28f) * bold * (0.3f + 0.7f * light));
                c.drawLines(drops, 0, 4 * n, line);
            }
            line.setStrokeWidth(0.8f * bold);
            if (floor < h) for (int i = 0; i < 16 * now.much; i++) {
                float at = t * 2.2f + i * 0.37f, go = at % 1, x = (i * 131 + (int) at * 67) % w, y = floor + (i * 47 + (int) at * 29) % (int) (h - floor), wide = (1 + 3.4f * go) * (0.5f + bold / 2);
                line.setColor((int) (120 * (1 - go) * dim * (0.5f + bold / 2)) << 24 | 0xffffff);
                c.drawLine(x - wide, y, x + wide, y, line);
            }
        } else if (now.kind == SNOW) {
            for (int i = 0; i < 150 * now.much; i++) {
                int q = i % 3;
                float y = (i * 0.7549f % 1 * (h + 10) + t * (14 + q * 10)) % (h + 10) - 5, x = ((i * 0.5698f % 1 * (w + 20) + (float) Math.sin(t * 0.9 + i) * 7 + (y + t * 14) * lean) % (w + 20) + w + 20) % (w + 20) - 10;
                float round = (0.8f + q * 0.6f) * (0.4f + 0.6f * bold);
                if (bold > 1) { fill.setColor((int) (70 * dim) << 24 | 0x3c5064); c.drawCircle(x + 0.5f, y + 0.7f, round + 0.5f, fill); }  // An edge, or nobody sees it in front of a white aircraft.
                fill.setColor((int) Math.min(250, (130 + q * 50) * dim * (0.5f + bold / 2)) << 24 | 0xffffff);
                c.drawCircle(x, y, round, fill);
            }
        } else {
            paint();
            image.setColorFilter(dark < 0.05f ? null : new LightingColorFilter(mix(0xffffffff, 0xff3a444d, dark), 0));
            image.setAlpha(165);
            for (int i = 0; i < 4; i++) {
                float x = (i * 150 + t * (5 + i * 2)) % (w + 360) - 180, y = h * 0.59f + i * 20;
                at.set(x - 170, y - 22, x + 170, y + 22);
                c.drawBitmap(puff, null, at, image);
            }
            image.setColorFilter(null);
        }
    }

    private void paint() {
        if (cloud != null) return;
        cloud = Bitmap.createBitmap(160, 72, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(cloud);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int lit = 0; lit < 2; lit++) {  // Its shade below, and the lighter top on it.
            p.setColor(lit == 0 ? 0xffc6ced5 : Color.WHITE);
            float up = lit == 0 ? 0 : -5;
            c.drawCircle(34, 44 + up, 17, p); c.drawCircle(66, 32 + up, 25, p); c.drawCircle(100, 40 + up, 20, p); c.drawCircle(126, 48 + up, 13, p);
        }
        puff = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        p.setColor(0xff000000);
        p.setShader(new RadialGradient(32, 32, 32, 0xffd3dadd, 0x00d3dadd, Shader.TileMode.CLAMP));
        new Canvas(puff).drawCircle(32, 32, 32, p);
    }
}
