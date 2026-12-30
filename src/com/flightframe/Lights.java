package com.flightframe;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/** The lights of aircraft, which are on, when they flash, and how they are drawn, and propellers that turn. Main thread. */
final class Lights {
    private static final int RED = 0, GREEN = 1, WHITE = 2, WARM = 3, FLASH = 4;
    private static final int[] COLORS = {0xffff3b30, 0xff30e060, 0xffffffff, 0xfffff0c8, 0xffa9ccff};
    private static final float CALM = 0.55f;
    private static final int STROBE_MS = 80, BEACON_MS = 160;  // How long a flash is to be seen.
    // For the map, where each flash is one drawing long at most: how long a round takes, and when in it each flash starts.
    private static final int[] BEACON = {1250, 550}, STROBE = {1100, 0};

    boolean steady;  // Nothing flashes: beacons and strobes stay on, dimmer and smaller than a flash.

    private final Bitmap[] glows = new Bitmap[COLORS.length];
    private final Paint image = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF at = new RectF();
    private Bitmap beam;

    /** What moves by itself on the screen does so in these steps, all at once, so that the frame puts the screen together once for all of it. */
    static final int STEP_MS = 80;
    /** From now to the first step at or after this time. */
    static long wait(long now, long time) { return (time + STEP_MS - 1) / STEP_MS * STEP_MS - now; }

    /** Two aircraft don't flash together. */
    static int apart(Plane p) { return (p.hex.hashCode() * 7919 >>> 8) % 5000; }

    /** Whether one of these flashes began in the last so many milliseconds. */
    static boolean lit(int[] flash, long time, long last) {
        long t = time % flash[0];
        for (int i = 1; i < flash.length; i++) if ((t - flash[i] + flash[0]) % flash[0] < last) return true;
        return false;
    }

    /** How long until a flash begins or ends. */
    static long next(int[] flash, long time, int lasts) {
        long t = time % flash[0], least = flash[0];
        for (int i = 1; i < flash.length; i++) for (int end = 0; end <= lasts; end += lasts) {
            long left = (flash[i] + end - t + 2L * flash[0]) % flash[0];
            if (left > 0) least = Math.min(least, left);
        }
        return least;
    }

    private void glow(Canvas c, float x, float y, float r, int color, float alpha) {
        Bitmap b = glows[color];
        if (b == null) {
            b = glows[color] = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
            int k = COLORS[color] & 0xffffff;
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setShader(new RadialGradient(32, 32, 32, new int[] {0xff000000 | k, 0x70000000 | k, k}, new float[] {0, .3f, 1}, Shader.TileMode.CLAMP));
            Canvas on = new Canvas(b);
            on.drawCircle(32, 32, 32, p);
            p.setShader(null);
            p.setColor(0xf0ffffff);
            on.drawCircle(32, 32, 5.5f, p);
        }
        at.set(x - r, y - r, x + r, y + r);
        image.setAlpha((int) (255 * alpha));
        c.drawBitmap(b, null, at, image);
    }

    /** Light shining ahead, to the left. */
    private void shine(Canvas c, float x, float y, float len) {
        if (beam == null) {
            beam = Bitmap.createBitmap(192, 64, Bitmap.Config.ARGB_8888);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setShader(new LinearGradient(192, 0, 0, 0, 0xa0fff2cc, 0x00fff2cc, Shader.TileMode.CLAMP));
            Path q = new Path();
            q.moveTo(192, 20); q.lineTo(0, 0); q.lineTo(0, 64); q.lineTo(192, 25); q.close();
            new Canvas(beam).drawPath(q, p);
        }
        at.set(x - len, y - len * 0.117f, x, y + len * 0.216f);
        image.setAlpha(255);
        c.drawBitmap(beam, null, at, image);
    }

    private Bitmap cone;
    private final Paint light = new Paint(Paint.FILTER_BITMAP_FLAG);
    { light.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD)); }  // Brightens the ground and hides nothing.

    /** The landing lights on the dark ground ahead. The canvas is already turned with the aircraft, its middle at 0, 0. */
    void ahead(Canvas c, float len, float strength) {
        if (cone == null) {  // Made once: the aircraft is below the middle of its lower edge.
            int wide = 96, tall = 128;
            int[] dots = new int[wide * tall];
            for (int y = 0; y < tall; y++) for (int x = 0; x < wide; x++) {
                float side = x + 0.5f - wide / 2f, out = tall - y - 0.5f, far = (float) Math.hypot(side, out) / tall;
                float off = Math.abs(side) / (3 + out * 0.34f), across = Math.max(0, 1 - off * off), along = Math.max(0, 1 - far);
                dots[y * wide + x] = (int) (255 * across * (float) Math.sqrt(along) * (0.4f + 0.6f * along) * Math.min(1, out / 6)) << 24 | 0xfff3d6;
            }
            cone = Bitmap.createBitmap(dots, wide, tall, Bitmap.Config.ARGB_8888);
        }
        float nose = -len * 0.42f, reach = Math.max(64, len * 2.4f);
        at.set(-reach * 0.375f, nose - reach, reach * 0.375f, nose);
        light.setAlpha((int) (235 * strength));
        c.drawBitmap(cone, null, at, light);
    }

    /** On a side view whose corner is here, k pixels to one of its units. Returns how long it stays as it is, or 0 when nothing flashes. */
    long side(Canvas c, Livery.Gear g, int stage, long time, float x, float y, float k, float u) {
        if (Stage.landing(stage)) shine(c, x + g.land[0] * k, y + g.land[1] * k, 36 * u);
        if (Stage.taxi(stage)) shine(c, x + g.taxi[0] * k, y + g.taxi[1] * k, 36 * u);
        if (Stage.landing(stage)) glow(c, x + g.land[0] * k, y + g.land[1] * k, 9 * u, WARM, 1);
        if (Stage.taxi(stage)) glow(c, x + g.taxi[0] * k, y + g.taxi[1] * k, 6.5f * u, WARM, 1);
        if (steady && Stage.strobes(stage)) {  // Below the colored ones, which would be lost under it.
            glow(c, x + g.tip[0] * k, y + g.tip[1] * k, 10 * u, FLASH, CALM);
            glow(c, x + g.tail[0] * k, y + g.tail[1] * k, 8 * u, FLASH, CALM);
        }
        glow(c, x + g.tip[0] * k, y + g.tip[1] * k, 7 * u, RED, 1);
        glow(c, x + g.tail[0] * k, y + g.tail[1] * k, 5 * u, WHITE, 1);
        if (steady) {
            if (Stage.beacon(stage)) for (int i = 0; i + 1 < g.red.length; i += 2) glow(c, x + g.red[i] * k, y + g.red[i + 1] * k, 7 * u, RED, 0.8f);
            return 0;
        }
        long wait = 0;
        if (Stage.beacon(stage)) {
            if (lit(g.beacon, time, BEACON_MS)) for (int i = 0; i + 1 < g.red.length; i += 2) glow(c, x + g.red[i] * k, y + g.red[i + 1] * k, 10 * u, RED, 1);
            wait = next(g.beacon, time, BEACON_MS);
        }
        if (Stage.strobes(stage)) {
            if (lit(g.strobe, time, STROBE_MS)) { glow(c, x + g.tip[0] * k, y + g.tip[1] * k, 17 * u, FLASH, 1); glow(c, x + g.tail[0] * k, y + g.tail[1] * k, 12 * u, FLASH, 1); }
            wait = Math.min(wait, next(g.strobe, time, STROBE_MS));
        }
        return wait;
    }

    private final Paint blade = new Paint(Paint.ANTI_ALIAS_FLAG);
    { blade.setStrokeCap(Paint.Cap.ROUND); }

    private void blade(Canvas c, float x0, float y0, float x1, float y1, float wide, int color) {
        blade.setStrokeWidth(wide);
        blade.setColor(color);
        c.drawLine(x0, y0, x1, y1, blade);
    }

    /** Propellers seen from the side, rotors level with the eye and tail rotors facing it, on a canvas in the shape's own units. */
    void spin(Canvas c, Livery.Gear g, long step) {
        for (float[] v : g.props) {
            float x = v[0], y = v[1], r = v[2], w = v[3];
            at.set(x - w * 1.3f, y - r, x + w * 1.3f, y + r);
            blade.setColor(0x46aab6c2);
            c.drawOval(at, blade);
            for (int i = 0; i < v[4]; i++) {
                double a = turn(step, i, v[4], 0.37);
                float out = (float) Math.cos(a), side = (float) Math.sin(a) * w * 0.8f;
                blade(c, x + side * 0.12f, y + out * r * 0.12f, x + side, y + out * (r - w / 2), w * 1.1f, 0xff8f9ba8);
                blade(c, x + side * 0.93f, y + out * r * 0.9f, x + side, y + out * (r - w / 2), w * 0.9f, 0xffe9edf1);
            }
        }
        for (float[] v : g.rotors) {
            blade(c, v[0], v[1], v[2], v[3], 5, 0x46cfd8e1); blade(c, v[0], v[1], v[4], v[5], 5, 0x46cfd8e1);
            for (int i = 0; i < v[6]; i++) {
                double a = turn(step, i, v[6], 0.29);
                float out = (float) Math.cos(a), dip = (float) Math.sin(a) * 5;
                int end = out < 0 ? 2 : 4;
                out = Math.abs(out);
                blade(c, v[0], v[1], v[0] + (v[end] - v[0]) * out, v[1] + (v[end + 1] - v[1]) * out + dip, 4.5f, 0xffcfd8e1);
            }
        }
        for (float[] v : g.tails) for (int i = 0; i < v[4]; i++) {
            double a = turn(step, i, v[4], 0.41);
            float x = (float) Math.cos(a), y = (float) Math.sin(a), r = v[2];
            blade(c, v[0] + x * r * 0.14f, v[1] + y * r * 0.14f, v[0] + x * r, v[1] + y * r, v[3], 0xffc8d1da);
        }
    }

    /** By each step a blade goes this part of the way to the next one: half of it or more would look like standing still or turning back. */
    private static double turn(long step, int i, float blades, double part) { return 2 * Math.PI / blades * (i + step * part % 1); }

    private final android.util.LruCache<String, Bitmap> pictures = new android.util.LruCache<String, Bitmap>(2 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount() / 1024 + 1; }
    };

    void trim() { pictures.evictAll(); }

    /**
     * The same as the next one for an aircraft whose lights are steady, from one picture for all of the same kind that do the same. Over
     * a busy place the lights one by one were two thirds of all that was drawn. False when there is no time left to make the picture.
     */
    boolean above(Canvas c, Shapes.Look l, int stage, float len, float alpha, Shapes.Budget time) {
        Above.Form f = Shapes.formOf(l);
        int size = Math.max(2, Math.round(len / 2) * 2);  // Not one for each step of a zoom.
        if (l.lights == null || l.lightsForm != f || l.lightsStage != stage || l.lightsSize != size) {
            String key = f.id + " " + stage + " " + size;
            Bitmap b = pictures.get(key);
            if (b == null) {
                if (!time.begin()) return false;
                int side = 2 * (int) Math.ceil(Math.max(f.length, f.span) / f.longest() * size / 2f + 1.5f * Math.max(4.2f, size * 0.1f) + 2);
                b = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
                Canvas on = new Canvas(b);
                on.translate(side / 2f, side / 2f);
                above(on, f, stage, 0, 0, size, 1);
                pictures.put(key, b);
                time.end();
            }
            l.lights = b; l.lightsForm = f; l.lightsStage = stage; l.lightsSize = size;
        }
        float half = l.lights.getWidth() / 2f * len / size;
        at.set(-half, -half, half, half);
        image.setAlpha((int) (255 * alpha));
        c.drawBitmap(l.lights, null, at, image);
        return true;
    }

    /**
     * Seen from above, the canvas already turned with the aircraft and its middle at 0, 0. A flash shows on the first drawing after
     * it began, however long that took: nothing is ever drawn again for its sake.
     */
    void above(Canvas c, Above.Form f, int stage, long time, long since, float len, float alpha) {
        float k = len / f.longest(), r = Math.max(4.2f, len * 0.1f), half = f.span / 2 * k * 0.97f, middle = f.length / 2;
        if (f.blades > 0) {  // On the cabin's sides, not at the rotor's end.
            float side = Math.max(f.hull / 2 * k, 1.5f), at = (f.mast(0) - middle) * k;
            glow(c, -side, at, r, RED, alpha); glow(c, side, at, r, GREEN, alpha);
        } else {
            float tip = (float) (f.wing + f.hull * 0.2f + Math.tan(Math.toRadians(f.sweep)) * (f.span / 2 - f.hull * 0.4f) + f.tip * 0.35f - middle) * k;
            if (Stage.landing(stage) && f.wing < f.length) for (int s = -1; s <= 1; s += 2) glow(c, s * f.hull * 0.75f * k, (f.wing + f.hull * 0.3f - middle) * k, r * 1.35f, WARM, alpha);
            if (steady && Stage.strobes(stage)) { glow(c, -half, tip, r * 1.5f, FLASH, alpha * CALM); glow(c, half, tip, r * 1.5f, FLASH, alpha * CALM); }
            else if (Stage.strobes(stage) && lit(STROBE, time, Math.max(since, STROBE_MS))) { glow(c, -half, tip, r * 2.6f, FLASH, alpha); glow(c, half, tip, r * 2.6f, FLASH, alpha); }
            glow(c, -half, tip, r, RED, alpha); glow(c, half, tip, r, GREEN, alpha);
        }
        if (Stage.taxi(stage)) glow(c, 0, (f.length * 0.03f - middle) * k, r * 1.2f, WARM, alpha);
        glow(c, 0, middle * k * 0.97f, r * 0.8f, WHITE, alpha);
        if (Stage.beacon(stage) && (steady || lit(BEACON, time, Math.max(since, BEACON_MS)))) glow(c, 0, (f.length * 0.45f - middle) * k, r * (steady ? 1.1f : 1.6f), RED, steady ? alpha * 0.8f : alpha);
    }
}
