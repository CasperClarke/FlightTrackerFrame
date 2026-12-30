package com.flightframe;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.SystemClock;
import android.util.Log;
import android.util.LruCache;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Rain, snow and storms, from weather radar. RainViewer puts the world's radars together into one picture every 10
 * minutes; LibreWXR answers in the same format, and steps in when that fails. Kept in memory only: it is soon out of date.
 * The pictures as they were downloaded are kept too. They are small, so after a memory warning, or switched off and on
 * again, the weather comes back without the network.
 */
final class Weather {
    static final int MAX_Z = 8;  // Closer in, this is stretched.
    private static final int THEIRS = 7;  // RainViewer goes no further, but has that one in double size: four pieces of ours.
    static final long OLD_MS = 30 * 60000;  // Weather older than this is taken off the map.
    private static final long CHECK_MS = 5 * 60000;
    private static final int SIZE = 256, SAVED_KB = 2 * 1024, A_MINUTE = 90;  // RainViewer allows 100 requests a minute.
    private static final String[][] SOURCES = {
            {"RainViewer", "https://api.rainviewer.com/public/weather-maps.json"},
            {"LibreWXR", "https://api.librewxr.net/public/weather-maps.json"}};

    /** One moment's radar picture of the world. */
    static final class Moment {
        final String base;
        final long time;
        Moment(String base, long time) { this.base = base; this.time = time; }
        String url(int size, int z, int x, int y) { return base + "/" + size + "/" + z + "/" + x + "/" + y + "/2/1_1.png"; }  // Blue colors; smooth, snow apart.
    }

    static final class Tile {
        Bitmap bitmap;  // null where it is dry.
        Moment moment;
        long shownAt;
    }

    private final LruCache<Long, Tile> memory = new LruCache<Long, Tile>(8 * 1024) {
        @Override protected int sizeOf(Long key, Tile t) { return t.bitmap == null ? 1 : t.bitmap.getByteCount() / 1024; }
    };
    /** A picture as it was downloaded: some 10 KB, or 40 in double size, where a piece takes 256 to draw from. */
    private static final class Saved {
        final Moment moment;
        final byte[] raw;  // null where it is dry.
        Saved(Moment moment, byte[] raw) { this.moment = moment; this.raw = raw; }
    }

    private final LruCache<Long, Saved> saved = new LruCache<Long, Saved>(SAVED_KB) {
        @Override protected int sizeOf(Long key, Saved s) { return s.raw == null ? 1 : s.raw.length / 1024 + 1; }
    };
    private final Runnable changed;
    private final Object lock = new Object();
    private List<Long> wanted = new ArrayList<>();
    private final Set<Long> busy = new HashSet<>();
    private final Map<Long, Long> retryAt = new HashMap<>();
    private final long[] sent = new long[A_MINUTE];
    private int sends, failures, source;
    private boolean paused, closed, checking;
    private long checkAt, skipFirstUntil, noRoomUntil;
    private boolean checkFailed;
    private volatile Moment moment;
    private volatile String name = "";

    Weather(Runnable changed) {
        this.changed = changed;
        java.util.Arrays.fill(sent, -60000);
        for (int i = 0; i < 2; i++) {
            Thread t = new Thread(this::work, "weather-" + i);
            t.setPriority(Thread.MIN_PRIORITY);
            t.setDaemon(true);
            t.start();
        }
    }

    static long key(int z, int x, int y) { return (long) z << 40 | (long) x << 20 | y; }

    /** The picture that a piece is cut from. Those in double size are told apart by a zoom nobody has. */
    private static long whole(long key) { return key >> 40 <= THEIRS ? key : key(99, ((int) (key >> 20) & 0xfffff) >> 1, ((int) key & 0xfffff) >> 1); }

    static boolean old(Moment m, long now) { return now - m.time > OLD_MS; }

    /** What is known for this piece of the map, unless it is too old to show. */
    Tile peek(int z, int x, int y) {
        Tile t = memory.get(key(z, x, y));
        return t == null || old(t.moment, System.currentTimeMillis()) ? null : t;
    }

    /** Whose weather is on the map; empty without any. */
    String credit() {
        Moment m = moment;
        return m == null || old(m, System.currentTimeMillis()) ? "" : name;
    }

    /** Everything on the screen, most important first. Nothing is asked for while this is empty. */
    void want(List<Long> keys) {
        synchronized (lock) {
            if (keys.equals(wanted)) return;
            if (wanted.isEmpty()) {  // Switched on again: what failed before is tried right away.
                retryAt.clear();
                if (checkFailed) checkAt = 0;
            }
            wanted = keys;
            if (!keys.isEmpty()) lock.notifyAll();
        }
    }

    void setPaused(boolean value) { synchronized (lock) { paused = value; lock.notifyAll(); } }

    /** Android is short of memory. The downloaded pictures stay: they are 2 MB at most, and bring back the rest. */
    void trim(boolean all) {
        synchronized (lock) { all |= wanted.isEmpty(); }
        memory.trimToSize(all ? 0 : 4 * 1024);
    }

    void close() { synchronized (lock) { closed = true; lock.notifyAll(); } }

    // ---------------------------------------------------------------- loading

    private void work() {
        while (true) {
            long key = -1;
            Moment at;
            synchronized (lock) {
                while (true) {
                    if (closed) return;
                    long now = SystemClock.elapsedRealtime();
                    if (!paused && !wanted.isEmpty()) {
                        if (!checking && now >= checkAt) { checking = true; break; }
                        if (moment != null && (key = next(now)) >= 0) { busy.add(whole(key)); break; }
                    }
                    try { lock.wait(paused || wanted.isEmpty() ? 60000 : 2000); } catch (InterruptedException e) { return; }
                }
                at = moment;
            }
            if (key < 0) check(); else load(key, at);
        }
    }

    private long next(long now) {
        if (old(moment, System.currentTimeMillis())) return -1;
        for (long key : wanted) {
            if (busy.contains(whole(key))) continue;
            if (now >= noRoomUntil && kept(key) != null) return key;
            Long retry = retryAt.get(key);
            if (retry != null && retry > now) continue;
            Tile t = memory.get(key);
            if (t == null || !t.moment.base.equals(moment.base)) return key;
        }
        return -1;
    }

    /** The downloaded picture for a piece that has nothing to show just now. */
    private Saved kept(long key) {
        long now = System.currentTimeMillis();
        Tile t = memory.get(key);
        if (t != null && !old(t.moment, now)) return null;
        Saved s = saved.get(whole(key));
        return s == null || old(s.moment, now) ? null : s;
    }

    /** Looks for a newer picture, from the first source that has a recent one. */
    private void check() {
        Moment found = null;
        int from = 0;
        for (int i = 0; i < SOURCES.length && found == null; i++) {
            synchronized (lock) { if (i == 0 && SystemClock.elapsedRealtime() < skipFirstUntil) continue; }
            try {
                pace();
                Moment m = latest(Net.text(SOURCES[i][1]));
                if (old(m, System.currentTimeMillis())) throw new IOException("out of date");
                found = m;
                from = i;
            } catch (IOException | JSONException | RuntimeException e) {
                Log.w("FlightFrame", SOURCES[i][0] + ": " + e);
            }
        }
        synchronized (lock) {
            checking = false;
            checkFailed = found == null;
            boolean none = moment == null || old(moment, System.currentTimeMillis());
            checkAt = SystemClock.elapsedRealtime() + (found != null ? CHECK_MS : none ? 15000 : 60000);
            if (found != null) {
                if (moment == null || !found.base.equals(moment.base)) { retryAt.clear(); failures = 0; }
                moment = found;
                source = from;
                name = SOURCES[from][0];
            }
            lock.notifyAll();
        }
        changed.run();  // Also when nothing came: what is on the map may have become too old.
    }

    /** The newest picture in a source's list. Forecasts are listed apart, and left alone. */
    static Moment latest(String json) throws JSONException {
        JSONObject all = new JSONObject(json);
        String host = all.getString("host");
        JSONArray past = all.getJSONObject("radar").getJSONArray("past");
        Moment best = null;
        for (int i = 0; i < past.length(); i++) {
            JSONObject o = past.getJSONObject(i);
            long time = o.getLong("time") * 1000;
            if (best == null || time > best.time) best = new Moment(host + o.getString("path"), time);
        }
        if (best == null || !best.base.startsWith("https://")) throw new JSONException("no pictures");
        return best;
    }

    private void load(long key, Moment at) {
        Tile tile = null;
        final long whole = whole(key);
        final int z = (int) (key >> 40), x = (int) (key >> 20) & 0xfffff, y = (int) key & 0xfffff;
        final boolean twice = z > THEIRS;
        Saved have = saved.get(whole);
        if (have == null || !have.moment.base.equals(at.base)) have = kept(key);  // If there is a newer one, that follows.
        try {
            byte[] raw = have == null ? null : have.raw;
            if (have == null) {
                pace();
                raw = Net.get(twice ? at.url(2 * SIZE, THEIRS, x >> 1, y >> 1) : at.url(SIZE, z, x, y));
            }
            int[] all = raw == null ? null : pixels(raw, twice ? 2 * SIZE : SIZE);
            tile = new Tile();
            tile.moment = have == null ? at : have.moment;
            if (have == null) saved.put(whole, new Saved(at, wet(all) ? raw : null));
            int[] p = all == null ? null : twice ? Radar.paint(all, 2 * SIZE, (x & 1) * SIZE, (y & 1) * SIZE, SIZE, 1.6f) : Radar.paint(all, SIZE, 0, 0, SIZE, 1);
            if (p != null) tile.bitmap = Bitmap.createBitmap(p, SIZE, SIZE, Bitmap.Config.ARGB_8888);
        } catch (IOException | RuntimeException e) {
            tile = null;
            Log.w("FlightFrame", "weather: " + e);
        } catch (OutOfMemoryError e) {
            tile = null;
            memory.evictAll();
            synchronized (lock) { noRoomUntil = SystemClock.elapsedRealtime() + 5000; }
        }
        synchronized (lock) {
            busy.remove(whole);
            if (tile == null) {
                if (have != null) { noRoomUntil = SystemClock.elapsedRealtime() + 5000; return; }
                retryAt.put(key, SystemClock.elapsedRealtime() + 5000 * Math.min(6, failures + 1));
                if (++failures >= 6) {  // The list came, but its pictures don't: try the other source for a while.
                    failures = 0;
                    if (source == 0) { skipFirstUntil = SystemClock.elapsedRealtime() + 15 * 60000; checkAt = 0; }
                }
                return;
            }
            if (have == null) { failures = 0; retryAt.remove(key); }
            Tile before = memory.get(key);
            tile.shownAt = before != null && before.bitmap != null ? before.shownAt : SystemClock.uptimeMillis();
            memory.put(key, tile);
        }
        if (tile != null) changed.run();
    }

    private static int[] pixels(byte[] raw, int size) throws IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inPremultiplied = false;  // The exact colors are needed, to know what they mean.
        Bitmap b = BitmapFactory.decodeByteArray(raw, 0, raw.length, o);
        if (b == null) throw new IOException("bad picture");
        try {
            if (b.getWidth() != size || b.getHeight() != size) throw new IOException("a picture of " + b.getWidth() + " by " + b.getHeight());
            int[] p = new int[size * size];
            b.getPixels(p, 0, size, 0, 0, size, size);
            return p;
        } finally {
            b.recycle();
        }
    }

    /** Most pieces are dry: those needn't be kept or drawn. */
    private static boolean wet(int[] pixels) {
        for (int p : pixels) if (p >>> 24 != 0) return true;
        return false;
    }

    /** Waits while the last minute's requests are used up. */
    private void pace() {
        long wait;
        synchronized (sent) {
            long now = SystemClock.elapsedRealtime(), at = Math.max(now, sent[sends % A_MINUTE] + 60000);
            sent[sends++ % A_MINUTE] = at;
            wait = at - now;
        }
        if (wait > 0) SystemClock.sleep(wait);
    }
}
