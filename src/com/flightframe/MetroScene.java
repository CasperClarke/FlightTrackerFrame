package com.flightframe;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LightingColorFilter;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import org.json.JSONException;

/**
 * The picture on a subway train's card: its own cars with their numbers, in the tunnel, or at the station where it stands. Like RailScene, which
 * does it for long-distance trains: what is behind is painted once into two pictures that only slide past. The cars are larger here, as nothing
 * else is to be seen below ground. Nothing is kept once the card is closed. Main thread, but for the painting.
 */
final class MetroScene {
    private static final float ACROSS = RailScene.ACROSS, DOWN = RailScene.DOWN, K = ACROSS / 1000;
    private static final float RAIL = 300 * K, METER = 23 * K;     // Pixels to a meter of train. The track is 30 units above the lower edge.
    private static final float NEAR = 2.2f;                        // Pixels a second for each km an hour.
    private static final float EDGE = 22, WALK = 26, STAY = 7;     // In front of the train; how fast one looks along it, and for how many seconds at either end.
    private static final String NUMBER = "####", LINE = "#LINE", WINDOW = "#WIN", LIT = "#f6e3ae", DARK = "#2a3640";

    private final Executor worker;
    private final Typeface font;
    private final Runnable changed;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Paint image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF to = new RectF();

    private Metro metro;
    private City.Car car;
    private List<Metro.Coach> coaches = new ArrayList<>();
    private final Map<String, Bitmap> pictures = new HashMap<>();  // Of the cars, by kind and number. One train has 12 at most.
    private Bitmap far, near;
    private float share;
    private String have = "", failed = "", of = "", looks = "";
    private boolean painting, lit;
    private int round;                                             // Counted up when it is closed: what is still being painted then is for nobody.
    private long drawnAt;
    private double gone;
    private float pace, along, looked;
    private int light = 0xffffff;

    MetroScene(Executor worker, Typeface font, Runnable changed) { this.worker = worker; this.font = font; this.changed = changed; }

    void show(Metro m, City.Car c) {
        if (metro != null && metro != m) { have = failed = looks = ""; pictures.clear(); painting = false; round++; }  // Another livery file came into use.
        metro = m; car = c;
        if (!c.id.equals(of)) { of = c.id; pace = going(); along = looked = 0; looks = ""; pictures.clear(); }
        StringBuilder now = new StringBuilder(c.route.look);
        for (String s : c.cars) now.append(' ').append(s);
        if (now.toString().equals(looks)) return;
        looks = now.toString();
        coaches = m.train(c.route.look, c.cars);
    }

    void close() { far = near = null; pictures.clear(); coaches = new ArrayList<>(); have = failed = of = looks = ""; car = null; metro = null; painting = false; drawnAt = 0; round++; }

    double lat() { return car == null ? 0 : Geo.lat(car.y); }
    double lon() { return car == null ? 0 : Geo.lon(car.x); }

    /** In km an hour. Most trains don't say, and then it is as fast as usual there. */
    private float going() { return car.stands ? 0 : car.speed >= 0 ? car.speed : car.route.usual(); }

    /** Steps of the file with what is only known now. */
    static String fill(String steps, String number, int line, boolean lit) {
        String s = steps.replace(WINDOW, lit ? LIT : DARK).replace(LINE, String.format(java.util.Locale.US, "#%06x", line & 0xffffff));
        return number.isEmpty() ? s.replace("0" + NUMBER, " ").replace(NUMBER, " ") : s.replace(NUMBER, number);
    }

    /** One car, as its line in the file says. perMeter: pixels. */
    static Bitmap paint(Metro.Coach c, float perMeter, boolean lit, Typeface font) throws JSONException {
        return TrainArt.paint("\t\t\t" + fill(c.kind.steps, c.number, 0, lit) + "\t", c.kind.metres, perMeter, 1, 1, font);
    }

    /** What is behind, far or near, and on the far one the station's name. */
    static Bitmap paint(Metro.Land l, boolean far, String station, int line, float unit, Typeface font) throws JSONException {
        Bitmap b = RailScene.paint(fill(far ? l.far : l.near, "", line, true), unit);
        if (!far || station.isEmpty()) return b;
        Canvas c = new Canvas(b);
        c.scale(b.getWidth() / 1000f, b.getHeight() / 330f);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(font);
        p.setTextAlign(Paint.Align.CENTER);
        boolean light = (line >> 16 & 255) * 0.3f + (line >> 8 & 255) * 0.59f + (line & 255) * 0.11f > 165;
        p.setColor(light ? 0xff1b2422 : 0xffffffff);
        for (float[] s : l.signs) {
            p.setTextSize(30);
            p.setTextSize(Math.max(12, Math.min(30, 30 * s[2] / p.measureText(station))));
            c.drawText(station, s[0], 300 - s[1] + p.getTextSize() * 0.35f, p);
        }
        return b;
    }

    private Metro.Land land(boolean stands) { return metro.land(car.route.look, stands, car.stop != null && car.stop.below); }

    /** Paints one thing that is missing. The next one follows when it is there. */
    private void need(float unit, boolean stands, boolean lights) {
        if (painting) return;
        final int mine = round;
        final Metro.Land l = land(stands);
        final String station = stands && car.stop != null && l.signs.length > 0 ? car.stop.name : "", name = car.route.look + stands + (car.stop != null && car.stop.below) + station + unit;
        if (!name.equals(have) && !name.equals(failed)) {
            final int line = car.route.color;
            work(mine, () -> {
                final Bitmap[] b = {paint(l, true, station, line, unit, font), paint(l, false, station, line, unit, font)};
                return () -> { far = b[0]; near = b[1]; share = l.share; have = name; };
            }, () -> failed = name);
            return;
        }
        if (lights != lit) { lit = lights; pictures.clear(); }
        for (final Metro.Coach c : coaches) {
            final String key = key(c);
            if (pictures.containsKey(key)) continue;
            work(mine, () -> { final Bitmap b = paint(c, METER * unit, lights, font); return () -> pictures.put(key, b); }, () -> pictures.put(key, null));
            return;
        }
    }

    private static String key(Metro.Coach c) { return c.kind.name + c.number; }

    private interface Work { Runnable run() throws JSONException; }

    private void work(final int mine, final Work w, final Runnable fails) {
        painting = true;
        worker.execute(() -> {
            Runnable done = fails;
            try { done = w.run(); } catch (JSONException | RuntimeException | OutOfMemoryError e) { Log.w("FlightFrame", "subway picture", e); }
            final Runnable d = done;
            main.post(() -> { if (mine != round) return; painting = false; d.run(); changed.run(); });
        });
    }

    /** dark: from 0 by day to 1 at night, for the one that runs in the open. Returns for how many milliseconds the picture may stay as it is. */
    long draw(Canvas c, float wide, float unit, float dark) {
        if (car == null || metro == null) return 1000;
        long now = SystemClock.uptimeMillis();
        float passed = drawnAt == 0 ? 0 : Math.min(0.5f, (now - drawnAt) / 1000f);
        drawnAt = now;
        float going = going();
        pace += Math.max(-14 * passed, Math.min(14 * passed, going - pace));
        if (going == 0 && pace < 0.5f) pace = 0;
        gone += pace * NEAR * passed;
        boolean still = car.stands && pace < 2;
        Metro.Land behind = land(still);
        if (behind == null) return 1000;
        boolean open = behind.open;
        need(unit, still, !open || dark > 0.35f);
        light(open ? Math.round(dark * 20) / 20f : 0);
        if (far == null) { c.drawColor(open ? 0 : 0xff25292b); return 200; }
        float x = eye(wide, passed);
        double seen = gone + x;  // Looking along the train, the wall passes with it.
        slide(c, far, seen * share, wide);
        slide(c, near, seen, wide);
        float sway = pace < 5 ? 0 : 0.5f * (float) Math.sin(now / 170.0), high = TrainArt.TALL * METER, top = RAIL - (TrainArt.TALL - 0.1f) * METER + sway;
        for (Metro.Coach k : coaches) {
            float long1 = k.kind.metres * METER;
            Bitmap b = x < wide && x + long1 > 0 ? pictures.get(key(k)) : null;
            if (b != null) { to.set(x, top, x + long1, top + high); c.drawBitmap(b, null, to, image); }
            x += long1;
        }
        return pace == 0 && going == 0 ? 1000 : 0;
    }

    private void light(float shade) {
        int k = (int) (255 * (1 - 0.72f * shade)), all = k << 16 | k << 8 | (int) (255 * (1 - 0.58f * shade));
        if (light == all) return;
        light = all;
        image.setColorFilter(all == 0xffffff ? null : new LightingColorFilter(all, 0));
    }

    /** The train goes to the left, so what is behind it goes to the right. */
    private void slide(Canvas c, Bitmap b, double by, float wide) {
        double at = by % ACROSS;
        for (float from = (float) (at < 0 ? at : at - ACROSS); from < wide; from += ACROSS) if (from + ACROSS > 0) { to.set(from, 0, from + ACROSS, DOWN); c.drawBitmap(b, null, to, image); }
    }

    /** Where the train begins. Under way the view goes along it to its end and back. Where it stands it rests: otherwise it would seem to roll. */
    private float eye(float wide, float passed) {
        float all = 0;
        for (Metro.Coach k : coaches) all += k.kind.metres * METER;
        float walk = Math.max(0, all + 2 * EDGE - wide);
        if (walk == 0) return (wide - all) / 2;
        if (pace < 2) return EDGE - along;
        float there = walk / WALK;
        looked = (looked + passed) % (2 * (there + STAY));
        float k = looked < STAY ? 0 : looked < STAY + there ? (looked - STAY) / there : looked < 2 * STAY + there ? 1 : 1 - (looked - 2 * STAY - there) / there;
        along += Math.max(-3 * WALK * passed, Math.min(3 * WALK * passed, walk * k - along));
        return EDGE - along;
    }
}
