package com.flightframe;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LightingColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import java.io.IOException;
import java.util.concurrent.Executor;
import org.json.JSONArray;
import org.json.JSONException;

/**
 * The picture on a train's card: the train on its track, and behind it the land it is going through, or the platform where it stands. Drawn by
 * Scene. The land, lines ZL of the livery file, is painted once into two pictures, which then only slide past: what is far slowly, what is near fast.
 * Only one land is kept, and nothing once the card is closed. Main thread, but for the painting.
 */
final class RailScene {
    static final float ACROSS = 660, DOWN = 218;        // A land in Android's units; its picture is 1000 by 330 of its own.
    private static final float HORIZON = DOWN * 190 / 330;  // Where most lands begin, for the sky's colors and the fog.
    private static final float RAIL = DOWN * 300 / 330, METER = 17 * ACROSS / 1000;  // Pixels to a meter of train.
    private static final float NEAR = 1.35f, FAR = 0.11f;  // Pixels a second for each km an hour.
    private static final float EDGE = 26, WALK = 21;      // In front of the train, and how fast one looks along it, in pixels a second.
    private static final long STAY = 9000;                // So long one looks at either end.

    private final Context context;
    private final Executor worker;
    private final TrainArt art;
    private final Runnable changed;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Paint image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), glow = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), behind = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Skies skies = new Skies();
    private final RectF to = new RectF();
    private final Matrix by = new Matrix();

    private Bitmap far, near;
    private String have = "", failed = "";              // Which land and size that is.
    private boolean painting;
    private Rails rails;
    private Train train;
    private String of = "";
    private long openedAt, drawnAt;
    private double gone;                                  // Pixels the near ground has slid by.
    private float shade;
    private float pace;                                   // As fast as it seems to go: it doesn't start with a jolt.

    RailScene(Context context, Executor worker, TrainArt art, Runnable changed) { this.context = context; this.worker = worker; this.art = art; this.changed = changed; }

    void show(Rails r, Train t) {
        rails = r; train = t;
        if (!t.id.equals(of)) { of = t.id; openedAt = SystemClock.uptimeMillis(); pace = going(t); }
    }

    /** The card is closed: the large pictures go. */
    void close() { far = near = null; have = ""; of = ""; train = null; rails = null; }

    private static float going(Train t) { return t.place.stands ? 0 : t.pace(); }

    private void land(final String letter, final float unit) {
        final String name = letter + unit;
        if (name.equals(have) || name.equals(failed) || painting) return;
        final Rails r = rails;
        final Rails.Kind k = r.lands.get(letter);
        if (k == null) { failed = name; return; }
        painting = true;
        worker.execute(() -> {
            Bitmap[] got = null;
            try {
                String[] f = r.line(context, k).split("\t", 4);
                got = new Bitmap[] {paint(f[2], unit), paint(f[3], unit)};
            } catch (IOException | JSONException | RuntimeException | OutOfMemoryError e) { Log.w("FlightFrame", "land " + letter, e); }
            final Bitmap[] b = got;
            main.post(() -> {
                painting = false;
                if (rails != r) return;
                if (b == null) failed = name; else { far = b[0]; near = b[1]; have = name; changed.run(); }
            });
        });
    }

    static Bitmap paint(String steps, float unit) throws JSONException {
        Bitmap b = Bitmap.createBitmap(Math.round(ACROSS * unit), Math.round(DOWN * unit), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.scale(b.getWidth() / 1000f, b.getHeight() / 330f);
        new ShipArt.Steps(c, null, false).draw(new JSONArray(steps), null);
        return b;
    }

    /** On the clear sky. wide: what of it can be seen. dark: from 0 by day to 1 at night. sky: the weather there, or null. True while something moves. */
    boolean draw(Canvas c, float wide, float unit, float dark, Skies.Now sky) {
        if (train == null || rails == null) return false;
        long now = SystemClock.uptimeMillis();
        int w = Math.round(wide), h = (int) Math.ceil(DOWN);
        float beat = now % 3600000 / 1000f;
        skies.set(sky, sky == null ? 0 : sky.lean(train.place.course, pace / 1.852f), System.currentTimeMillis());
        skies.sky(c, w, HORIZON, dark, beat);
        float passed = drawnAt == 0 ? 0 : Math.min(0.5f, (now - drawnAt) / 1000f);
        drawnAt = now;
        float going = going(train);
        pace += Math.max(-25 * passed, Math.min(25 * passed, going - pace));
        gone += pace * NEAR * passed;
        boolean stands = going == 0 && pace < 3;
        Rails.Way way = train.way;
        land(stands ? "s" : String.valueOf(way == null || train.place.km < 0 ? 'p' : way.land(train.place.km)), unit);
        shade = Math.round(dark * 20) / 20f;
        light(behind, skies.dull());
        light(image, skies.dull() * 0.4f);
        float x = eye(wide, passed, stands);
        double seen = gone + x;  // Looking along the train, the land passes with it: a standing one stays at its platform.
        slide(c, far, seen * FAR / NEAR, wide, behind);
        skies.veil(c, w, h, 0, HORIZON, dark);
        slide(c, near, seen, wide, image);
        train(c, x, wide, unit);
        skies.front(c, w, h, RAIL + 2, dark, beat);
        return true;
    }

    /** As light as it is at that hour, and as the clouds leave it. */
    private void light(Paint p, float dull) {
        int k = (int) (255 * (1 - 0.72f * shade) * (1 - dull)), blue = (int) (255 * (1 - 0.58f * shade) * (1 - dull)), all = k << 16 | k << 8 | blue;
        int i = p == image ? 0 : 1;
        if (lit[i] == all) return;
        lit[i] = all;
        p.setColorFilter(all == 0xffffff ? null : new LightingColorFilter(all, 0));
    }
    private final int[] lit = {0xffffff, 0xffffff};

    /** The train goes to the left, so the land goes to the right. */
    private void slide(Canvas c, Bitmap b, double by, float wide, Paint p) {
        if (b == null) return;
        float from = (float) (by % ACROSS) - ACROSS;
        for (; from < wide; from += ACROSS) if (from + ACROSS > 0) { to.set(from, 0, from + ACROSS, DOWN); c.drawBitmap(b, null, to, p); }
    }

    /** Where the train begins. Under way the view goes along it to its end and back; for one that stands it returns to the front and rests there. */
    private float eye(float wide, float passed, boolean stands) {
        Rails.Look l = train.look;
        if (l == null) return 0;
        float all = l.metres * METER, walk = Math.max(0, all + 2 * EDGE - wide);
        if (walk == 0) return (wide - all) / 2;
        if (stands) {
            looked = 0;
            along = Math.max(0, along - Math.min(1, along / 80 + 0.05f) * 2 * WALK * passed);
        } else {
            looked = (looked + passed) % (2 * (walk / WALK + STAY / 1000f));
            float there = walk / WALK, stay = STAY / 1000f, k = looked < stay ? 0 : looked < stay + there ? (looked - stay) / there : looked < 2 * stay + there ? 1 : 1 - (looked - 2 * stay - there) / there;
            along += Math.max(-3 * WALK * passed, Math.min(3 * WALK * passed, walk * k - along));
        }
        return EDGE - along;
    }
    private float along, looked;  // How far the view has gone along the train, and for how many seconds it has been going.

    private void train(Canvas c, float x, float wide, float unit) {
        Rails.Look l = train.look;
        if (l == null) return;
        // On the rails it is never quite still.
        float sway = pace < 5 ? 0 : 0.5f * (float) Math.sin(drawnAt / 190.0);
        for (Rails.Kind k : l.kinds) {
            float long1 = k.metres * METER;
            if (x < wide && x + long1 > 0) {
                Bitmap b = art.side(rails, k, METER * unit);
                float high = TrainArt.TALL * METER, top = RAIL - (TrainArt.TALL - 0.1f) * METER + sway;
                if (b != null) { to.set(x, top, x + long1, top + high); c.drawBitmap(b, null, to, image); }
                if (shade > 0.35f) {
                    Bitmap lit = art.lit(rails, k, METER * unit);
                    if (lit != null) { glow.setAlpha((int) (225 * Math.min(1, (shade - 0.35f) / 0.3f))); to.set(x, top, x + long1, top + high); c.drawBitmap(lit, null, to, glow); }
                }
            }
            x += long1;
        }
    }
}
