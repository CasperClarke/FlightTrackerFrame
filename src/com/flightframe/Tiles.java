package com.flightframe;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.SystemClock;
import android.util.Log;
import android.util.LruCache;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The map: real satellite imagery. Zoomed far out it is NASA's Blue Marble; closer in it is EOX's cloud-free mosaic of
 * Sentinel-2 photos (10 m a pixel). Pictures are toned down a little so aircraft stand out, given thin borders and
 * runway lines from OpenStreetMap data (OpenFreeMap), then kept in memory and on disk. Closest in, aerial photos of the
 * US Geological Survey lie on top where there are any: they only add detail, so all else works the same without them. Names are kept apart from the
 * picture and drawn live by MapView, so they stay sharp.
 */
final class Tiles {
    static final int MIN_Z = 2, MAX_Z = 13;
    static final int SHARP_Z = 15;  // The last level of the aerial photos, which begin after MAX_Z.
    private static final int SIZE = Geo.TILE;
    private static final String STYLE = "sat1";  // Change when the drawing changes, so old tiles are redrawn.
    private static final int LOW_KB = 28 * 1024;
    private static final int MOST_KB = 64 * 1024, KEPT_KB = 40 * 1024, OTHERS_KB = 160 * 1024;  // Most in memory; what stays of it once nobody touches the map; room for all else in the app.
    private static final long DISK_LIMIT = 1500L * 1024 * 1024, DISK_FREE = 2048L * 1024 * 1024;  // So much at most, and so much stays free for the frame's own photos.
    private static final long DISK_FRESH_MS = 180L * 24 * 3600 * 1000;  // The photos never change, names and borders hardly.
    private static final Set<String> LAYERS = new HashSet<>(Arrays.asList("boundary", "aeroway", "place", "aerodrome_label"));
    private static final String BLUE_MARBLE = "https://gibs.earthdata.nasa.gov/wmts/epsg3857/best/"
            + "BlueMarble_ShadedRelief_Bathymetry/default/GoogleMapsCompatible_Level8/{z}/{y}/{x}.jpeg";
    private static final String SENTINEL = "https://tiles.maps.eox.at/wmts/1.0.0/s2cloudless-2020_3857/default/"
            + "GoogleMapsCompatible/{z}/{y}/{x}.jpg";

    // Down to 2 m a pixel, but only of the United States: elsewhere, and out at sea, it has nothing.
    private static final String AERIAL = "https://basemap.nationalmap.gov/arcgis/rest/services/USGSImageryOnly/MapServer/tile/{z}/{y}/{x}";
    // Where it is worth asking: south, west, north, east.
    private static final double[][] COVERED = {{24.3, -125.2, 49.6, -66.8}, {51, -180, 71.6, -129.8}, {18.8, -160.7, 22.4, -154.7},
            {17.6, -67.5, 18.7, -64.4}, {13.1, 144.5, 15.4, 146}};

    // The earth at night, 2016. Shown as it is while zoomed out; it ends at level 8, about 500 m a pixel.
    private static final String BLACK_MARBLE = "https://gibs.earthdata.nasa.gov/wmts/epsg3857/best/"
            + "VIIRS_Black_Marble/default/2016-01-01/GoogleMapsCompatible_Level8/{z}/{y}/{x}.png";
    static final int LIGHTS_Z = 7;  // The last level that shows NASA's night picture itself.

    static final class Label {
        static final int AIRPORT = 0, COUNTRY = 1, STATE = 2, CITY = 3, TOWN = 4, VILLAGE = 5;
        int kind, rank;
        String text;
        double x, y;
        float wide = -1;  // On the screen, once measured.
    }

    static final class Tile {
        Bitmap bitmap;
        List<Label> labels = Collections.emptyList();
        long shownAt;  // When it first appeared, for the fade-in. 0: not yet.
        volatile int used;  // With which drawing the map last asked for it, as Tiles.asked.
        volatile long cameAt;
        boolean partial, unsaved;
        boolean passing;  // Only read to be mixed: nothing else uses it.
        private int held;  // Threads that are reading it. Under the lock of used.
        private boolean taken;  // Its room holds another picture now.
        int[] shades;  // At dusk: how much of the night is mixed in, as Sun.shades.
        long mixedAt;
    }

    private final LruCache<Long, Tile> memory;
    private final int budget;  // In KB.
    private final File folder;
    private final Runnable changed;
    private final Object lock = new Object();
    private List<Long> wanted = new ArrayList<>();
    private Set<Long> ahead = Collections.emptySet();  // Those of them that aren't on the screen yet.
    private final Set<Long> busy = new HashSet<>();
    private final Map<Long, Long> retryAt = new HashMap<>();
    private final Object sourceLock = new Object();
    private String source;
    private long sourceAt;
    private boolean paused, closed;
    private volatile long holdUntil;

    /** Not fetched now: the map is rushing past, has moved on, or the service has had enough. */
    private static final class Later extends IOException {
        final int wait;
        Later(String why) { this(why, 250); }
        Later(String why, int wait) { super(why); this.wait = wait; }
    }

    private static final class Nothing extends IOException { Nothing() { super("no aerial photo here"); } }

    private final Set<Long> nothing = Collections.synchronizedSet(new HashSet<Long>());  // Places without an aerial photo.
    private volatile long aerialRest;  // No aerial photos are asked for until then: the last one failed.

    /** Whether there may be an aerial photo of this place. */
    boolean aerial(int z, int x, int y) {
        for (int up = 0; z - up > MAX_Z; up++) if (nothing.contains(key(z - up, x >> up, y >> up, false))) return false;
        double n = 1 << z, lat = Geo.lat((y + 0.5) / n), lon = (x + 0.5) / n * 360 - 180;
        for (double[] c : COVERED) if (lat > c[0] && lat < c[2] && lon > c[1] && lon < c[3]) return true;
        return false;
    }

    private static boolean sharp(long key) { return ((int) (key >> 40) & 0xff) > MAX_Z; }

    /** Fetches nothing new for so long. What is on disk still comes. */
    void hold(long ms) { holdUntil = Math.max(holdUntil, SystemClock.elapsedRealtime() + ms); }

    private boolean gone(long key) { synchronized (lock) { return !wanted.contains(key); } }
    volatile int version;

    private static File folder(Context c) { return new File(c.getCacheDir(), "map-" + STYLE); }

    /** Deletes all saved pictures. Call it after close and before there is a new one. failed runs on the main thread if some stay. */
    static void forget(Context c, Runnable failed) {
        final File all = c.getCacheDir(), old = new File(all, OLD + System.currentTimeMillis());
        if (folder(c).exists() && !folder(c).renameTo(old)) {  // Thousands of files: too slow to wait for.
            Log.w("FlightFrame", "the saved map could not be put aside");
            failed.run();
        }
        sweep(all, failed);
    }

    private static final String OLD = "old-map-";

    private static void sweep(final File all, final Runnable failed) {
        final File[] old = all.listFiles((d, name) -> name.startsWith(OLD));
        if (old == null || old.length == 0) return;
        new Thread(() -> {
            for (File d : old) {
                File[] files = d.listFiles();
                if (files != null) for (File f : files) f.delete();
                if (d.delete() || !d.exists()) continue;
                Log.w("FlightFrame", "part of the saved map is still there");
                if (failed != null) new android.os.Handler(android.os.Looper.getMainLooper()).post(failed);
            }
        }, "forget map").start();
    }

    Tiles(Context context, Runnable changed) {
        this.changed = changed;
        folder = folder(context);
        folder.mkdirs();
        sweep(context.getCacheDir(), null);  // What was left when the frame was switched off meanwhile.
        long may = Runtime.getRuntime().maxMemory() / 1024;  // On Android 6 pictures count in it.
        budget = (int) Math.min(MOST_KB, Math.max(Math.min(56 * 1024, may / 3), may - OTHERS_KB)) - SPARE * SIZE * SIZE * 4 / 1024;
        memory = new LruCache<Long, Tile>(budget) {
            @Override protected int sizeOf(Long key, Tile t) { return t.bitmap.getByteCount() / 1024 + 8; }
            @Override protected void entryRemoved(boolean evicted, Long key, Tile old, Tile now) { if (old != now) retire(old); }
        };
        for (int i = 0; i < 3; i++) {
            Thread t = new Thread(this::work, "tiles-" + i);
            t.setDaemon(true);
            t.start();
        }
    }

    // ---------------------------------------------------------------- room for pictures

    /*
     * A picture takes a megabyte. Making room for each one that comes in had Android 6 clear its memory again and again just while
     * the map moved, and everything waits for that. So the room of pictures that are no longer needed is used again.
     */
    private static final int SPARE = 4;
    private static final int GONE_MS = 1000, GONE_DRAWINGS = 6;  // By then it can't be in a drawing that is still on its way to the screen.
    private static final class Retired { Tile tile; long at; int drawing; }
    private final java.util.ArrayDeque<Retired> retired = new java.util.ArrayDeque<>();  // Were on the map, oldest first.
    private final java.util.ArrayDeque<Bitmap> unused = new java.util.ArrayDeque<>();    // Never were.
    private volatile int drawings;

    private static boolean fits(Bitmap b) { return b.isMutable() && !b.isRecycled() && b.getWidth() == SIZE && b.getHeight() == SIZE && b.getConfig() == Bitmap.Config.ARGB_8888; }

    private void retire(Tile t) {
        if (!fits(t.bitmap)) return;
        Retired r = new Retired();
        r.tile = t; r.at = SystemClock.elapsedRealtime(); r.drawing = drawings;
        synchronized (retired) {
            retired.add(r);
            while (retired.size() + unused.size() > SPARE) if (unused.isEmpty()) retired.poll(); else unused.poll();
        }
    }

    /** One that has been read and won't be shown. */
    private void unused(Bitmap b) {
        if (fits(b)) synchronized (retired) { if (retired.size() + unused.size() < SPARE) { unused.add(b); return; } }
        b.recycle();  // Not left to Java's cleaning up, which doesn't see how large they are.
    }

    /** Room for a picture: that of one no longer needed, with what was in it, or null. */
    private Bitmap room() {
        synchronized (retired) {
            Bitmap b = unused.poll();
            if (b != null) return b;
            Retired r = retired.peek();
            if (r == null || r.tile.held > 0 || SystemClock.elapsedRealtime() - r.at < GONE_MS || drawings - r.drawing < GONE_DRAWINGS) return null;
            retired.poll();
            r.tile.taken = true;
            return r.tile.bitmap;
        }
    }

    /** Keeps a picture from being written over while it is read. False: too late. */
    private boolean hold(Tile t) { synchronized (retired) { if (t.taken) return false; t.held++; return true; } }
    private void release(Tile t) { synchronized (retired) { t.held--; } }

    /** Each place has a picture by day and one at night. */
    static long key(int z, int x, int y, boolean dark) { return (dark ? 1L << 50 : 0) | ((long) z << 40) | ((long) x << 20) | y; }

    /** Where day meets night a place has a third picture, mixed from the two. So the graphics chip never needs both. */
    static long dusk(int z, int x, int y) { return DUSK | key(z, x, y, false); }
    private static final long DUSK = 1L << 51;

    Tile peek(int z, int x, int y, boolean dark) { return peek(key(z, x, y, dark)); }
    Tile peek(long key) { Tile t = memory.get(key); if (t != null) t.used = asked; return t; }  // Asked hundreds of times a second: no place for a look at the clock, which is slow on Android 6.

    /** Whether this one still has to be loaded, or loaded again. */
    boolean due(Tile t) { return t == null || t.partial; }

    /** The same for one at dusk: also when the sun has moved on enough to see, about once a minute. */
    boolean due(Tile t, int[] shades) {
        if (due(t) || t.shades == null) return true;
        for (int i = 0; i < shades.length; i++) if (Math.abs((shades[i] >>> 24) - (t.shades[i] >>> 24)) > 7) return true;
        return false;
    }

    /** The tiles the screen needs now, most important first, then those it will soon need. Replaces the last list. */
    void want(List<Long> keys, List<Long> soon) {
        asked++;
        Set<Long> later = soon.isEmpty() ? Collections.<Long>emptySet() : new HashSet<>(soon);
        if (!later.isEmpty()) { later.removeAll(keys); keys.addAll(later.size() == soon.size() ? soon : later); }
        synchronized (lock) {
            wanted = keys;
            ahead = later;
            if (!keys.isEmpty()) lock.notifyAll();
        }
    }

    void setPaused(boolean value) {
        synchronized (lock) { paused = value; lock.notifyAll(); }
    }

    /*
     * Java's lowest priority, and any below 5, puts a thread among those that Android 6 gives a twentieth of the processor to, all together, while
     * the app draws. A map that was on disk took two to four times as long that way. So those that are waited for only stand behind the drawing itself.
     */
    private static final int WAITED_FOR = 5, NOT_YET = 9;

    private void work() {
        int pace = Integer.MIN_VALUE;
        while (true) {
            long key;
            int now;
            synchronized (lock) {
                key = next();
                while (key < 0) {
                    if (closed) return;
                    try { lock.wait(2000); } catch (InterruptedException e) { return; }
                    key = next();
                }
                busy.add(key);
                now = ahead.contains(key) ? NOT_YET : WAITED_FOR;
            }
            if (now != pace) android.os.Process.setThreadPriority(pace = now);
            Tile tile = null;
            int wait = 8000;
            try {
                int z = (int) (key >> 40) & 0xff, x = (int) (key >> 20) & 0xfffff, y = (int) key & 0xfffff;
                tile = (key & DUSK) != 0 ? mixed(z, x, y, key) : load(z, x, y, key >> 50 != 0, key);
            } catch (Later e) {
                wait = e.wait;
            } catch (IOException | RuntimeException e) {
                Log.w("FlightFrame", "tile " + (key >> 40 & 0xff) + ": " + e);
            } catch (OutOfMemoryError e) {
                memory.trimToSize(memory.maxSize() / 2);
            }
            synchronized (lock) {
                busy.remove(key);
                if (retryAt.size() > 500) retryAt.clear();
                if (tile == null || tile.partial) retryAt.put(key, SystemClock.elapsedRealtime() + (tile == null ? wait : 60000));
                else retryAt.remove(key);
            }
            if (tile != null && tile != memory.get(key)) {
                tile.bitmap.setHasAlpha(true);  // Or Android 6 won't let the day show through at dusk, and there are black squares.
                Tile old = memory.get(key);
                if (old != null && old.shownAt != 0) handOver(tile.bitmap);
                tile.shownAt = old != null ? old.shownAt : 0;
                boolean saving = tile.unsaved && hold(tile);
                tile.cameAt = SystemClock.elapsedRealtime();
                memory.put(key, tile);
                if (old == null || old.partial) version++;  // The names stay the same as it gets darker.
                changed.run();
                if (saving) {  // Shown first: saving takes a while.
                    save(tile, key);
                    release(tile);
                }
            }
        }
    }

    /** The graphics chip, where that draws the map: whether it has a picture yet. Asking sends for it. */
    interface Chip { boolean ready(Bitmap b); }
    volatile Chip chip;

    /** What is on the map stays there until the chip has the one that replaces it. Else it would flash whenever it gets a little darker. */
    private void handOver(Bitmap b) {
        Chip to = chip;
        for (int i = 0; to != null && i < 60 && !to.ready(b); i++) SystemClock.sleep(40);
    }

    void close() {
        synchronized (lock) { closed = true; wanted = new ArrayList<>(); ahead = Collections.emptySet(); lock.notifyAll(); }
    }

    /**
     * Android is short of memory. Those on the screen were used last, so they stay. From then on fewer others are kept,
     * or it would soon be short again. all: the map isn't on the screen.
     */
    void trim(boolean all) {
        low = true;
        memory.resize(most());
        if (all) memory.evictAll();
        synchronized (retired) { retired.clear(); unused.clear(); }
    }

    private volatile int asked;  // Drawings of the map so far.
    private static final int YOUNG_MS = 10000, WORTH_IT = 4;

    /**
     * Lets go of most pictures the map isn't made of now, the oldest first. Kept for whoever moves it back, but after a while nobody does,
     * and they are most of what the app takes. They are still on disk.
     */
    void rest() {
        List<Long> idle = new ArrayList<>();
        long now = SystemClock.elapsedRealtime();
        int over = memory.size() - (low ? 0 : KEPT_KB);
        for (Map.Entry<Long, Tile> e : memory.snapshot().entrySet()) if (idle.size() * (SIZE * SIZE * 4 / 1024 + 8) < over && asked - e.getValue().used > 3 && now - e.getValue().cameAt > YOUNG_MS && e.getValue().held == 0) idle.add(e.getKey());
        if (idle.size() < WORTH_IT) return;
        for (long key : idle) memory.remove(key);
        synchronized (retired) { while (retired.size() > 1) retired.poll(); }
        Log.i("FlightFrame", idle.size() + " map pictures let go, " + memory.size() / 1024 + " MB stay");
        // The map at rest makes so little that Android wouldn't get round to it for a long time.
        Thread t = new Thread(() -> Runtime.getRuntime().gc(), "clearing");
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    private boolean low;
    private int shown;

    private int most() { return Math.min(budget, Math.max(LOW_KB, (shown + 3) * (SIZE * SIZE * 4 / 1024 + 8))); }

    /** How many pictures the map is made of now. There always has to be room for all, or they would be loaded over and over. */
    void shown(int count) {
        drawings++;
        shown = count;
        if (low && most() > memory.maxSize()) memory.resize(most());
    }

    /** Whether there is room for pictures that aren't on the screen yet. */
    boolean roomy() { return !low; }

    private int sharpBusy() {
        int n = 0;
        for (long key : busy) if (sharp(key)) n++;
        return n;
    }

    private long next() {
        if (paused || closed) return -1;
        long now = SystemClock.elapsedRealtime();
        for (long key : wanted) {
            if (busy.contains(key) || sharp(key) && sharpBusy() > 1 || ahead.contains(key) && busy.size() > 1) continue;  // One is always free for the map itself.
            Long retry = retryAt.get(key);
            if (retry != null && retry > now) continue;
            Tile t = memory.get(key);
            if (due(t) || (key & DUSK) != 0 && now - t.mixedAt > 20000) return key;  // Until the next drawing, one just mixed again is still on the list.
        }
        return -1;
    }

    // ---------------------------------------------------------------- loading

    /** The night over the day, as dark as it is at each point. Its two parts aren't kept in memory: mostly they are on disk. */
    private Tile mixed(int z, int x, int y, long wantedAs) throws IOException {
        Tile day = part(z, x, y, false, wantedAs), night;
        try {
            night = part(z, x, y, true, wantedAs);
        } catch (Later e) {
            done(day);
            throw e;
        }
        if (day == null && night == null) throw new IOException("no pictures for dusk");
        Tile t = new Tile();
        t.partial = day == null || night == null || day.partial || night.partial;
        t.labels = day == null || day.partial && night != null ? night.labels : day.labels;
        Sun sun = new Sun();
        sun.set(System.currentTimeMillis());
        sun.shade(1 << z, x, y, 1);
        t.shades = sun.shades;
        t.mixedAt = SystemClock.elapsedRealtime();
        t.bitmap = room();
        if (t.bitmap == null) t.bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888); else t.bitmap.eraseColor(0);
        Canvas c = new Canvas(t.bitmap);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        c.drawBitmap((day == null ? night : day).bitmap, 0, 0, p);
        if (day != null && night != null && sun.most > 0) {
            if (sun.least == 1) c.drawBitmap(night.bitmap, 0, 0, p);
            else {
                float[] corners = new float[Sun.POINTS * 2];
                for (int j = 0, k = 0; j <= Sun.CELLS; j++) for (int i = 0; i <= Sun.CELLS; i++) {
                    corners[k++] = SIZE * i / (float) Sun.CELLS;
                    corners[k++] = SIZE * j / (float) Sun.CELLS;
                }
                c.drawBitmapMesh(night.bitmap, Sun.CELLS, Sun.CELLS, corners, 0, sun.shades, 0, p);
            }
        }
        done(day);
        done(night);
        return t;
    }

    private void done(Tile part) { if (part != null) if (part.passing) unused(part.bitmap); else release(part); }

    /** One half of a picture at dusk, or null when it can't be had now. Call done with it afterwards. */
    private Tile part(int z, int x, int y, boolean dark, long wantedAs) throws Later {
        long key = key(z, x, y, dark);
        Tile t = memory.get(key);
        if (t != null && !t.partial && hold(t)) return t;
        try {
            t = load(z, x, y, dark, wantedAs);
        } catch (Later e) {
            throw e;
        } catch (IOException e) {
            Log.w("FlightFrame", "tile " + z + ": " + e);
            return null;
        }
        t.bitmap.setHasAlpha(true);
        if (t.partial) { boolean saving = t.unsaved; hold(t); memory.put(key, t); if (saving) save(t, key); }  // So that only its names are asked for again.
        else {
            memory.remove(key);
            if (t.unsaved) save(t, key);
            t.passing = true;
        }
        return t;
    }

    /** wantedAs: what it has to stay on the list as, to be worth finishing. */
    private Tile load(int z, int x, int y, boolean dark, long wantedAs) throws IOException {
        Tile have = memory.get(key(z, x, y, dark));
        if (have != null && have.partial) return named(have, z, x, y);
        String name = z + "_" + x + "_" + y, kind = dark ? "n" : "";
        File picture = new File(folder, name + kind + ".jpg"), names = new File(folder, name + kind + ".json");
        Tile saved = fromDisk(picture, names);
        if (saved != null && System.currentTimeMillis() - picture.lastModified() < DISK_FRESH_MS) return saved;
        if (SystemClock.elapsedRealtime() < holdUntil) {
            if (saved != null) return saved;
            throw new Later("on hold");
        }
        if (z > MAX_Z) {
            try {
                Tile t = new Tile();
                t.bitmap = dark ? lit(z, x, y) : aerialPhoto(z, x, y);
                t.unsaved = true;
                return t;
            } catch (Nothing e) {
                if (nothing.size() > 5000) nothing.clear();
                nothing.add(key(z, x, y, false));
                throw e;
            } catch (IOException e) {
                if (saved != null) return saved;
                throw e;
            }
        }
        java.util.concurrent.Future<byte[]> map = FETCH.submit(() -> Net.get(source().replace("{z}", "" + z).replace("{x}", "" + x).replace("{y}", "" + y)));
        try {
            Bitmap photo = !dark ? photo(z, x, y, z <= 4 ? BLUE_MARBLE : SENTINEL) : z <= LIGHTS_Z ? photo(z, x, y, BLACK_MARBLE) : lit(z, x, y);
            byte[] vector = null;
            try {
                vector = await(map);
            } catch (IOException e) {
                Log.w("FlightFrame", "names: " + e);
            }
            if (gone(wantedAs)) throw new Later("passed by");  // Drawing the names is most of the work.
            Tile t = draw(photo, vector, z, x, y);
            t.unsaved = true;  // Also without its names: the photo is four of the five requests.
            return t;
        } catch (IOException e) {
            if (e instanceof Net.HttpError && ((Net.HttpError) e).code == 429) {
                Log.w("FlightFrame", "the photo service has had enough requests");
                hold(10000);
            }
            if (saved != null) return saved;  // Old is better than nothing while offline.
            throw e;
        }
    }

    /** One that has its photo but not its names and borders: only those are asked for again. The same one when they don't come. */
    private Tile named(Tile have, int z, int x, int y) {
        try {
            byte[] vector = Net.get(source().replace("{z}", "" + z).replace("{x}", "" + x).replace("{y}", "" + y));
            if (!hold(have)) throw new IOException("its picture is gone");
            Bitmap copy;
            try { copy = have.bitmap.copy(Bitmap.Config.ARGB_8888, true); } finally { release(have); }  // A copy: the other is on the screen.
            Tile t = draw(copy, vector, z, x, y);
            if (t.partial) return have;
            t.unsaved = true;
            return t;
        } catch (IOException e) {
            Log.w("FlightFrame", "names: " + e);
            return have;
        }
    }

    /** A close view at night: the daytime photo, saved or fetched, lit by the city lights around it. */
    private Bitmap lit(int z, int x, int y) throws IOException {
        int n = 256 >> (z - 8), pad = 2, side = n + 2 * pad, left = x * n - pad, top = y * n - pad;
        float[] light = new float[side * side], soft = new float[side * side];
        for (int j = 0; j < side; j++) for (int i = 0; i < side; i++) {
            int gx = left + i, gy = top + j;
            if (z < 10) {  // The piece fills most of a picture: its neighbors aren't worth fetching for the edge.
                gx = Math.max(x * n, Math.min(x * n + n - 1, gx));
                gy = Math.max(y * n, Math.min(y * n + n - 1, gy));
            }
            gy = Math.max(0, Math.min(65535, gy));
            light[j * side + i] = lights(gx >> 8 & 255, gy >> 8)[(gy & 255) << 8 | gx & 255] & 255;
        }
        for (int j = 0; j < side; j++) for (int i = 0; i < side; i++) {  // Softened, or single pixels show as squares.
            float sum = 0;
            for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                sum += light[Math.max(0, Math.min(side - 1, j + dy)) * side + Math.max(0, Math.min(side - 1, i + dx))] * (2 - Math.abs(dx)) * (2 - Math.abs(dy)) / 16f;
            }
            soft[j * side + i] = sum;
        }
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inMutable = true;
        Bitmap day = BitmapFactory.decodeFile(new File(folder, z + "_" + x + "_" + y + ".jpg").getPath(), o);
        if (day == null) day = z > MAX_Z ? aerialPhoto(z, x, y) : photo(z, x, y, SENTINEL);
        Night.paint(day, soft, side, pad, z);
        return day;
    }

    private final LruCache<Integer, byte[]> lights = new LruCache<>(16);  // 64 KB each.
    private final Object[] lamps = {new Object(), new Object(), new Object(), new Object()};  // One for each piece of four side by side: who needs another one needn't wait for its download.

    /** One 256 px piece of the city lights at level 8, as brightness. */
    private byte[] lights(int x, int y) throws IOException {
        byte[] have = lights.get(y << 8 | x);
        if (have != null) return have;
        synchronized (lamps[(y & 1) << 1 | x & 1]) {
            have = lights.get(y << 8 | x);
            if (have != null) return have;
            File file = new File(folder, "lights_" + x + "_" + y + ".png");
            Bitmap b = file.exists() ? BitmapFactory.decodeFile(file.getPath()) : null;
            if (b == null) {
                byte[] raw = Net.get(BLACK_MARBLE.replace("{z}", "8").replace("{x}", "" + x).replace("{y}", "" + y));
                b = BitmapFactory.decodeByteArray(raw, 0, raw.length);
                if (b == null || b.getWidth() != 256 || b.getHeight() != 256) throw new IOException("bad lights");
                File part = new File(folder, Thread.currentThread().getName() + ".lights.part");
                try (FileOutputStream out = new FileOutputStream(part)) { out.write(raw); }
                part.renameTo(file);
            } else used(file);
            int[] all = new int[65536];
            b.getPixels(all, 0, 256, 0, 0, 256, 256);
            b.recycle();
            have = new byte[65536];
            for (int i = 0; i < have.length; i++) have[i] = (byte) (all[i] >> 16);
            lights.put(y << 8 | x, have);
            return have;
        }
    }

    /** OpenFreeMap's tile address carries the date of the data, so it is looked up once a day. */
    private String source() throws IOException {
        synchronized (sourceLock) {
            long now = SystemClock.elapsedRealtime();
            if (source == null || now - sourceAt > 24L * 3600 * 1000) {
                try {
                    source = new JSONObject(Net.text("https://tiles.openfreemap.org/planet")).getJSONArray("tiles").getString(0);
                } catch (org.json.JSONException e) {
                    if (source == null) throw new IOException(e);
                } catch (IOException e) {
                    if (source == null) throw e;
                }
                sourceAt = now;
            }
            return source;
        }
    }

    private Tile fromDisk(File picture, File names) {
        if (!picture.exists()) return null;
        try {
            Tile t = new Tile();
            t.bitmap = read(picture);
            if (t.bitmap == null) return null;
            if (!names.exists()) { t.partial = true; return t; }  // They didn't come then. They are asked for again.
            byte[] raw = new byte[(int) names.length()];
            try (InputStream in = new FileInputStream(names)) {
                int at = 0;
                for (int n; at < raw.length && (n = in.read(raw, at, raw.length - at)) > 0; ) at += n;
            }
            JSONArray a = new JSONArray(new String(raw, "UTF-8"));
            List<Label> list = new ArrayList<>();
            for (int i = 0; i + 4 < a.length(); i += 5) {
                Label l = new Label();
                l.kind = a.getInt(i); l.rank = a.getInt(i + 1); l.text = a.getString(i + 2);
                l.x = a.getDouble(i + 3); l.y = a.getDouble(i + 4);
                list.add(l);
            }
            t.labels = list;
            used(names);
            return t;
        } catch (IOException | org.json.JSONException e) {
            return null;
        }
    }

    private Bitmap read(File picture) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inMutable = true;  // Or its room couldn't be used again.
        o.inSampleSize = 1;
        o.inBitmap = room();
        try {
            return BitmapFactory.decodeFile(picture.getPath(), o);
        } catch (IllegalArgumentException e) {  // It doesn't fit there.
            o.inBitmap = null;
            return BitmapFactory.decodeFile(picture.getPath(), o);
        }
    }

    /** The names' date says when a picture was last used, the picture's own how old it is. */
    private static void used(File names) {
        long now = System.currentTimeMillis();
        if (Math.abs(now - names.lastModified()) > 24L * 3600 * 1000 && !names.setLastModified(now)) Log.i("FlightFrame", "date not kept");
    }

    private static String name(long key) { return (key >> 40 & 0xff) + "_" + (key >> 20 & 0xfffff) + "_" + (key & 0xfffff) + (key >> 50 != 0 ? "n" : ""); }

    private void save(Tile t, long key) {
        t.unsaved = false;
        String name = name(key);
        toDisk(t, new File(folder, name + ".jpg"), new File(folder, name + ".json"));
    }

    private void toDisk(Tile t, File picture, File names) {
        if (closed) return;
        try {
            JSONArray a = new JSONArray();
            for (Label l : t.labels) a.put(l.kind).put(l.rank).put(l.text).put(l.x).put(l.y);
            File temp = new File(folder, Thread.currentThread().getName() + ".part");
            if (!t.partial) {
                try (FileOutputStream out = new FileOutputStream(temp)) { out.write(a.toString().getBytes("UTF-8")); }
                if (!temp.renameTo(names)) return;
            }
            try (FileOutputStream out = new FileOutputStream(temp)) { t.bitmap.compress(Bitmap.CompressFormat.JPEG, 93, out); }
            if (!temp.renameTo(picture)) return;
            synchronized (disk) { onDisk += picture.length() + names.length(); if (onDisk > mayHave || ++savedSince > 1000) trim(); }
        } catch (IOException | org.json.JSONException e) {
            Log.w("FlightFrame", "tile not saved: " + e);
        }
    }

    private final Object disk = new Object();
    private long onDisk, mayHave;  // In bytes, as far as known: counted at the first picture saved after a start, as looking at ten thousand files takes seconds.
    private int savedSince;

    private void trim() {
        File[] files = folder.listFiles();
        if (files == null) return;
        long total = 0;
        for (File f : files) total += f.length();
        savedSince = 0;
        onDisk = total;
        mayHave = Math.max(DISK_LIMIT / 10, Math.min(DISK_LIMIT, total + folder.getUsableSpace() - DISK_FREE));
        if (total < mayHave) return;
        for (long key : memory.snapshot().keySet()) {  // The map around home may not have been read from here for months.
            boolean dusk = (key & DUSK) != 0;
            for (long k : dusk ? new long[] {key ^ DUSK, key ^ DUSK | 1L << 50} : new long[] {key}) {
                File names = new File(folder, name(k) + ".json");
                if (names.exists()) used(names);
            }
        }
        final Map<File, Long> age = new HashMap<>();
        for (File f : files) {
            String n = f.getName();
            long named = n.endsWith(".jpg") ? new File(folder, n.substring(0, n.length() - 4) + ".json").lastModified() : 0;
            age.put(f, named != 0 ? named : f.lastModified());
        }
        Arrays.sort(files, (a, b) -> Long.compare(age.get(a), age.get(b)));
        for (File f : files) {
            if (total < mayHave * 3 / 4) break;
            total -= f.length();
            f.delete();
        }
        onDisk = total;
    }

    // ---------------------------------------------------------------- drawing

    // A tile is put together from five requests. One after another they took over a second.
    private static final java.util.concurrent.ThreadPoolExecutor FETCH = new java.util.concurrent.ThreadPoolExecutor(8, 8, 30,
            java.util.concurrent.TimeUnit.SECONDS, new java.util.concurrent.LinkedBlockingQueue<Runnable>(), Tiles::fetcher);
    // The aerial photos have their own, so that the map never waits for them.
    private static final java.util.concurrent.ThreadPoolExecutor FETCH_AERIAL = new java.util.concurrent.ThreadPoolExecutor(4, 4, 30,
            java.util.concurrent.TimeUnit.SECONDS, new java.util.concurrent.LinkedBlockingQueue<Runnable>(), Tiles::fetcher);
    static { FETCH.allowCoreThreadTimeOut(true); FETCH_AERIAL.allowCoreThreadTimeOut(true); }

    private static Thread fetcher(Runnable r) {
        Thread t = new Thread(() -> { android.os.Process.setThreadPriority(WAITED_FOR); r.run(); }, "fetch");
        t.setDaemon(true);
        return t;
    }

    private static byte[] await(java.util.concurrent.Future<byte[]> f) throws IOException {
        try {
            return f.get();
        } catch (java.util.concurrent.ExecutionException e) {
            throw e.getCause() instanceof IOException ? (IOException) e.getCause() : new IOException(e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException(e);
        }
    }

    /**
     * Slightly less color and light than the photos have, or bright cities hide the aircraft. By hand, for a whole picture at once: as a color
     * filter of Android's it was the other half of the work for a picture.
     */
    private static void tone(Bitmap b, int z, boolean dark) {
        float k = dark ? 0.8f : z <= 4 ? 0.86f : z >= 11 ? 0.66f : 0.8f;
        int own = Math.round(k * 0.88f * 4096), gray = Math.round(k * 0.12f * 4096), ownBlue = Math.round(own * 1.04f), grayBlue = Math.round(gray * 1.04f);
        int plus = 1 << 19, plusBlue = plus + ((dark ? 6 : 2) << 20), rows = 16;
        int[] row = new int[SIZE * rows];
        for (int y = 0; y < SIZE; y += rows) {
            b.getPixels(row, 0, SIZE, 0, y, SIZE, rows);
            for (int i = 0; i < row.length; i++) {
                int p = row[i], red = p >> 16 & 255, green = p >> 8 & 255, blue = p & 255, all = 55 * red + 183 * green + 18 * blue;
                row[i] = 0xff000000 | (own * (red << 8) + gray * all + plus >> 20) << 16 | (own * (green << 8) + gray * all + plus >> 20) << 8 | ownBlue * (blue << 8) + grayBlue * all + plusBlue >> 20;
            }
            b.setPixels(row, 0, SIZE, 0, y, SIZE, rows);
        }
    }

    /** The same from the aerial photos. Water far from land is missing in them, and is filled in from the satellite's. */
    private Bitmap aerialPhoto(int z, int x, int y) throws IOException {
        if (SystemClock.elapsedRealtime() < aerialRest) throw new Later("the aerial photos rest", 5000);
        List<java.util.concurrent.Future<byte[]>> parts = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            final String at = AERIAL.replace("{z}", "" + (z + 1)).replace("{x}", "" + (2 * x + (i & 1))).replace("{y}", "" + (2 * y + (i >> 1)));
            parts.add(FETCH_AERIAL.submit(() -> {
                if (SystemClock.elapsedRealtime() < aerialRest) throw new Later("the aerial photos rest", 5000);
                try {
                    return Net.small(at);
                } catch (Net.HttpError e) {
                    if (e.code == 404) return null;
                    aerialRest = SystemClock.elapsedRealtime() + Math.max(60000, Math.min(600000, e.waitMs));
                    throw e;
                } catch (IOException e) {
                    aerialRest = SystemClock.elapsedRealtime() + 60000;
                    throw e;
                }
            }));
        }
        Bitmap[] photos = new Bitmap[4];
        boolean any = false, gaps = false;
        for (int i = 0; i < 4; i++) {
            byte[] raw = await(parts.get(i));
            if (raw == null || raw.length < 1000) { gaps = true; continue; }  // Not there, or an empty picture.
            photos[i] = BitmapFactory.decodeByteArray(raw, 0, raw.length);
            if (photos[i] == null) throw new IOException("bad picture");
            any = true;
            gaps |= photos[i].hasAlpha();
        }
        if (!any) throw new Nothing();
        Bitmap out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        if (gaps) {  // One satellite photo of level 14 covers at least the whole.
            int up = z - 14, side = 256 >> up, left = (x & (1 << up) - 1) * side, top = (y & (1 << up) - 1) * side;
            byte[] raw = Net.small(SENTINEL.replace("{z}", "14").replace("{x}", "" + (x >> up)).replace("{y}", "" + (y >> up)));
            Bitmap wide = BitmapFactory.decodeByteArray(raw, 0, raw.length);
            if (wide == null) throw new IOException("bad picture");
            c.drawBitmap(wide, new Rect(left, top, left + side, top + side), new Rect(0, 0, SIZE, SIZE), p);
            wide.recycle();
        }
        for (int i = 0; i < 4; i++) {
            if (photos[i] == null) continue;
            int left = (i & 1) * 256, top = (i >> 1) * 256;
            c.drawBitmap(photos[i], null, new Rect(left, top, left + 256, top + 256), p);
            photos[i].recycle();
        }
        tone(out, z, false);
        return out;
    }

    /** Four 256 px photos from the next zoom level make one sharp 512 px tile. */
    private static Bitmap photo(int z, int x, int y, String url) throws IOException {
        Bitmap out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        List<java.util.concurrent.Future<byte[]>> parts = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            final String at = url.replace("{z}", "" + (z + 1)).replace("{x}", "" + (2 * x + (i & 1))).replace("{y}", "" + (2 * y + (i >> 1)));
            parts.add(FETCH.submit(() -> Net.get(at)));
        }
        for (int i = 0; i < 4; i++) {
            int dx = i & 1, dy = i >> 1;
            byte[] raw = await(parts.get(i));
            Bitmap b = BitmapFactory.decodeByteArray(raw, 0, raw.length);
            if (b == null) throw new IOException("bad picture");
            c.drawBitmap(b, null, new Rect(dx * 256, dy * 256, dx * 256 + 256, dy * 256 + 256), p);
            b.recycle();
        }
        tone(out, z, url.equals(BLACK_MARBLE));
        return out;
    }

    private static Tile draw(Bitmap photo, byte[] vector, int z, int tx, int ty) {
        Tile t = new Tile();
        t.bitmap = photo;
        t.partial = true;
        if (vector == null) return t;
        Map<String, List<Mvt.Feature>> layers;
        try {
            layers = Mvt.read(vector, LAYERS);
        } catch (RuntimeException e) {  // Damaged. The photo is still good.
            Log.w("FlightFrame", "names: " + e);
            return t;
        }
        Canvas c = new Canvas(photo);
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeJoin(Paint.Join.ROUND);
        for (Mvt.Feature f : list(layers, "boundary")) {
            int level = f.num("admin_level", 99);
            if (level > 4 || f.num("maritime", 0) == 1) continue;
            line.setColor(level <= 2 ? 0x99ffffff : 0x59ffffff);
            line.setStrokeWidth(level <= 2 ? 1.6f : 1.1f);
            c.drawPath(f.path(SIZE), line);
        }
        // Closer than this the photo shows the runways itself.
        if (z <= 11) {
            float pxPerMeter = (float) (1 / (Geo.kmPerPx(Geo.lat((ty + 0.5) / Math.pow(2, z)), z) * 1000));
            line.setColor(0xc8e6eefa);
            line.setStrokeWidth(Math.max(1.6f, 45 * pxPerMeter));
            for (Mvt.Feature f : list(layers, "aeroway")) {
                if (f.str("class").equals("runway") && f.type == Mvt.LINE) c.drawPath(f.path(SIZE), line);
            }
        }
        t.labels = labels(layers, z, tx, ty);
        t.partial = false;
        return t;
    }

    private static List<Label> labels(Map<String, List<Mvt.Feature>> layers, int z, int tx, int ty) {
        List<Label> out = new ArrayList<>();
        double n = Math.pow(2, z);
        for (Mvt.Feature f : list(layers, "place")) {
            String k = f.str("class");
            int kind = k.equals("country") ? Label.COUNTRY : k.equals("state") ? Label.STATE : k.equals("city") ? Label.CITY
                    : k.equals("town") ? Label.TOWN : k.equals("village") ? Label.VILLAGE : -1;
            if (kind < 0) continue;
            String name = f.str("name:en");
            if (name.isEmpty()) name = f.str("name:latin");
            if (name.isEmpty()) name = f.str("name");
            add(out, f, kind, f.num("rank", 20), name, tx, ty, n);
        }
        for (Mvt.Feature f : list(layers, "aerodrome_label")) {
            String code = f.str("iata").isEmpty() ? f.str("icao") : f.str("iata");
            String k = f.str("class");
            if (k.equals("military") && code.isEmpty()) code = f.str("name");
            boolean major = k.equals("international");
            if (!code.isEmpty()) add(out, f, Label.AIRPORT, major ? 0 : f.str("iata").isEmpty() ? 9 : 4, code, tx, ty, n);
        }
        return out;
    }

    private static void add(List<Label> out, Mvt.Feature f, int kind, int rank, String text, int tx, int ty, double n) {
        float[] p = f.type == Mvt.POINT ? f.point() : null;
        // Tiles repeat names from just past their edges. Keep each name in one tile only.
        if (p == null || text.isEmpty() || p[0] < 0 || p[0] >= 1 || p[1] < 0 || p[1] >= 1) return;
        Label l = new Label();
        l.kind = kind; l.rank = rank; l.text = text;
        l.x = (tx + p[0]) / n;
        l.y = (ty + p[1]) / n;
        out.add(l);
    }

    private static List<Mvt.Feature> list(Map<String, List<Mvt.Feature>> layers, String name) {
        List<Mvt.Feature> l = layers.get(name);
        return l == null ? Collections.<Mvt.Feature>emptyList() : l;
    }
}
