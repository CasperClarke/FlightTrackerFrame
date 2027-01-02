package com.flightframe;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.util.LruCache;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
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
    private static final String FOLDER = "scenery-";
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

    private static final long STAY_MS = 3 * 60000;  // So long they stay when the card is closed: often the next one is opened right away.
    private final Runnable clear = this::clear;

    /** The card is closed. */
    void rest() { main.removeCallbacks(clear); main.postDelayed(clear, STAY_MS); }
    void wake() { main.removeCallbacks(clear); }

    void clear() { main.removeCallbacks(clear); round++; strips.evictAll(); wanted.clear(); }

    /** Goes through the files ahead of the first card, which takes a frame a second or two. */
    void warm() {
        land(0, 0);
        art.beside(() -> { try { art.find(Collections.singleton("Usea")); } catch (IOException | RuntimeException | OutOfMemoryError e) { Log.w("FlightFrame", "scenery", e); } });
    }

    /** What is right below there, or 0 while the map of it isn't read. */
    char land(double lat, double lon) {
        if (lands != null) return lands.below(lat, lon);
        read();
        return 0;
    }

    /** What the land behind a port is like, or 0 while the map of it isn't read. */
    char behind(double lat, double lon) {
        if (lands != null) return lands.behind(lat, lon);
        read();
        return 0;
    }

    private void read() {
        if (!asked) {
            asked = true;
            art.beside(() -> {
                Lands l = null;
                try { l = new Lands(context.getAssets().open("lands.bin"), context.getAssets().open("coast.bin")); } catch (IOException | RuntimeException e) { Log.w("FlightFrame", "lands", e); }
                final Lands read = l;
                main.post(() -> lands = read);
            });
        }
    }

    /** The landscape that passes behind aircraft and trains over such land. Ice has none of its own. */
    static String landscape(char kind) { return "ZL" + (kind == 'i' ? 'm' : kind); }

    /** So many pixels wide, or null while it isn't painted. What can't be painted comes back empty. */
    Strip strip(final String name, final int wide, final boolean lit) {
        final String key = name + (lit ? " lit " : " ") + wide;
        Strip s = strips.get(key);
        if (s != null || !wanted.add(key)) return s;
        final int of = round;
        art.beside(() -> {
            Strip made = new Strip(null, 0);
            long began = SystemClock.elapsedRealtime();
            try {
                File saved = new File(folder(), name + (lit ? "-lit-" : "-") + wide);
                Strip had = load(saved);
                if (had != null) made = had;
                else save(made = paint(art.find(Collections.singleton(name)).get(name), wide, lit), saved);
            } catch (IOException | JSONException | RuntimeException | OutOfMemoryError e) { Log.w("FlightFrame", "scenery " + name, e); }
            Log.i("FlightFrame", "scenery: " + name + (lit ? " lit" : "") + " in " + (SystemClock.elapsedRealtime() - began) + " ms");
            final Strip done = made;
            main.post(() -> { if (of == round) { wanted.remove(key); strips.put(key, done); } });
        });
        return null;
    }

    private File folder;  // The painter's alone.

    /** Painting one takes a frame some tenths of a second, reading it again a hundredth. So they stay on disk, 1 to 3 MB, until the app or the livery file changes. */
    private File folder() {
        File all = context.getCacheDir(), newer = LiveryFile.file(context), now = new File(all, FOLDER + new File(context.getPackageCodePath()).lastModified() + "-" + newer.length() + "-" + newer.lastModified());
        if (now.equals(folder)) return now;
        File[] old = all.listFiles((in, n) -> n.startsWith(FOLDER) && !n.equals(now.getName()));
        if (old != null) for (File f : old) { File[] in = f.listFiles(); if (in != null) for (File g : in) g.delete(); f.delete(); }
        now.mkdirs();
        return folder = now;
    }

    /** null if it isn't there, or broken. */
    private static Strip load(File f) {
        if (!f.exists()) return null;
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(f)))) {
            int from = in.readInt();
            if (from < 0) return new Strip(null, 0);
            Bitmap b = BitmapFactory.decodeStream(in);
            if (b != null) return new Strip(b, from);
        } catch (IOException e) { Log.i("FlightFrame", "scenery: " + e); }
        f.delete();
        return null;
    }

    private static void save(Strip s, File f) {
        File part = new File(f.getPath() + ".part");
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(part)))) {
            out.writeInt(s.picture == null ? -1 : s.from);
            if (s.picture != null) s.picture.compress(Bitmap.CompressFormat.PNG, 100, out);
        } catch (IOException e) { part.delete(); return; }  // The disk is full: it is painted again next time.
        if (!part.renameTo(f)) part.delete();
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
