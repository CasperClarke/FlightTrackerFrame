package com.flightframe;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.LruCache;
import java.io.IOException;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;

/**
 * What passes behind an aircraft on its card, lines U of the livery file and the far pictures of the landscapes, lines ZL: each painted once into a
 * picture that then only slides past. tools/liveries/airside.py explains them. Main thread, but for the painting, which ShipArt's painter does.
 */
final class Scenery {
    static final int WIDE = 1000, TALL = 345, GROUND = 300;  // In the drawing's own units, and how far down the ground is.
    private static final int MOST_KB = 4 * 1024;             // Enough for the two scenes one sees while one turns into the other.

    /** Without the empty rows above and below. from: how many of them were cut off above. */
    static final class Strip {
        final Bitmap picture;  // null when there is nothing to see.
        final int from;
        Strip(Bitmap picture, int from) { this.picture = picture; this.from = from; }
    }

    private final Context context;
    private final ShipArt art;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final LruCache<String, Strip> strips = new LruCache<String, Strip>(MOST_KB) {
        @Override protected int sizeOf(String k, Strip s) { return s.picture == null ? 1 : s.picture.getByteCount() / 1024 + 1; }
    };
    private final Set<String> wanted = new HashSet<>();
    private Lands lands;
    private boolean asked;
    private int round;  // Counts when all was given back: what was still being painted then isn't kept.

    Scenery(Context context, ShipArt art) { this.context = context; this.art = art; }

    int kilobytes() { return strips.size(); }

    /** The card is closed. */
    void clear() { round++; strips.evictAll(); wanted.clear(); }

    /** The kind of land there, or 0 while the map of it isn't read. */
    char land(double lat, double lon) {
        if (lands != null) return lands.at(lat, lon);
        if (!asked) {
            asked = true;
            art.beside(() -> {
                Lands l = null;
                try { l = new Lands(context.getAssets().open("lands.bin")); } catch (IOException | RuntimeException e) { Log.w("FlightFrame", "lands", e); }
                final Lands read = l;
                main.post(() -> lands = read);
            });
        }
        return 0;
    }

    /** So many pixels wide, or null while it isn't painted. What can't be painted comes back empty. */
    Strip strip(final String name, final int wide, final boolean lit) {
        final String key = name + (lit ? " lit " : " ") + wide;
        Strip s = strips.get(key);
        if (s != null || !wanted.add(key)) return s;
        final int of = round;
        art.beside(() -> {
            Strip made = new Strip(null, 0);
            try {
                made = paint(art.find(Collections.singleton(name)).get(name), wide, lit);
            } catch (IOException | JSONException | RuntimeException | OutOfMemoryError e) { Log.w("FlightFrame", "scenery " + name, e); }
            final Strip done = made;
            main.post(() -> { if (of == round) { wanted.remove(key); strips.put(key, done); } });
        });
        return null;
    }

    static Strip paint(String line, int wide, boolean lit) throws JSONException {
        String[] f = line.split("\t", 4);
        JSONArray steps = new JSONArray(f[f.length == 4 ? 2 : lit ? 2 : 1]);  // A landscape has its name before its far picture.
        if (steps.length() == 0 || f.length == 4 && lit) return new Strip(null, 0);
        Bitmap b = Bitmap.createBitmap(wide, Math.round(wide * (TALL / (float) WIDE)), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.scale(wide / (float) WIDE, wide / (float) WIDE);
        new ShipArt.Steps(c, null, false).draw(steps, null);
        int w = b.getWidth(), h = b.getHeight(), top = 0, bottom = h;
        int[] row = new int[w];
        while (top < h && empty(b, row, top)) top++;
        if (top == h) { b.recycle(); return new Strip(null, 0); }
        while (empty(b, row, bottom - 1)) bottom--;
        if (bottom - top == h) return new Strip(b, 0);
        Bitmap cut = Bitmap.createBitmap(b, 0, top, w, bottom - top);
        b.recycle();
        return new Strip(cut, top);
    }

    private static boolean empty(Bitmap b, int[] row, int y) {
        b.getPixels(row, 0, row.length, 0, y, row.length, 1);
        for (int p : row) if (p != 0) return false;
        return true;
    }
}
