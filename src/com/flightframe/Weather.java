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
 */
final class Weather {
    static final int MAX_Z = 7;  // RainViewer has nothing sharper. Closer in, this is stretched.
    static final long OLD_MS = 30 * 60000;  // Weather older than this is taken off the map.
    private static final long CHECK_MS = 5 * 60000;
    private static final int SIZE = 256, A_MINUTE = 90;  // RainViewer allows 100 requests a minute.
    private static final String[][] SOURCES = {
            {"RainViewer", "https://api.rainviewer.com/public/weather-maps.json"},
            {"LibreWXR", "https://api.librewxr.net/public/weather-maps.json"}};

    /** One moment's radar picture of the world. */
    static final class Moment {
        final String base;
        final long time;
        Moment(String base, long time) { this.base = base; this.time = time; }
        String url(int z, int x, int y) { return base + "/" + SIZE + "/" + z + "/" + x + "/" + y + "/2/1_1.png"; }  // Blue colors; smooth, snow apart.
    }

    static final class Tile {
        Bitmap bitmap;  // null where it is dry.
        Moment moment;
        long shownAt;
    }

    private final LruCache<Long, Tile> memory = new LruCache<Long, Tile>(8 * 1024) {
        @Override protected int sizeOf(Long key, Tile t) { return t.bitmap == null ? 1 : t.bitmap.getByteCount() / 1024; }
    };
    private final Runnable changed;
    private final Object lock = new Object();
    private List<Long> wanted = new ArrayList<>();
    private final Set<Long> busy = new HashSet<>();
    private final Map<Long, Long> retryAt = new HashMap<>();
    private final long[] sent = new long[A_MINUTE];
    private int sends, failures, source;
    private boolean paused, closed, checking;
    private long checkAt, skipFirstUntil;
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
            wanted = keys;
            if (!keys.isEmpty()) lock.notifyAll();
        }
    }

    void setPaused(boolean value) { synchronized (lock) { paused = value; lock.notifyAll(); } }

    void trim(boolean all) { memory.trimToSize(all ? 0 : 4 * 1024); }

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
                        if (moment != null && (key = next(now)) >= 0) { busy.add(key); break; }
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
            if (busy.contains(key)) continue;
            Long retry = retryAt.get(key);
            if (retry != null && retry > now) continue;
            Tile t = memory.get(key);
            if (t == null || !t.moment.base.equals(moment.base)) return key;
        }
        return -1;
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
            checkAt = SystemClock.elapsedRealtime() + (found == null ? 60000 : CHECK_MS);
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
        try {
            pace();
            byte[] raw = Net.get(at.url((int) (key >> 40), (int) (key >> 20) & 0xfffff, (int) key & 0xfffff));
            Bitmap b = BitmapFactory.decodeByteArray(raw, 0, raw.length);
            if (b == null) throw new IOException("bad picture");
            tile = new Tile();
            tile.moment = at;
            if (wet(b)) tile.bitmap = b; else b.recycle();
        } catch (IOException | RuntimeException e) {
            tile = null;
            Log.w("FlightFrame", "weather: " + e);
        } catch (OutOfMemoryError e) {
            tile = null;
            memory.evictAll();
        }
        synchronized (lock) {
            busy.remove(key);
            if (tile == null) {
                retryAt.put(key, SystemClock.elapsedRealtime() + 30000);
                if (++failures >= 6) {  // The list came, but its pictures don't: try the other source for a while.
                    failures = 0;
                    if (source == 0) { skipFirstUntil = SystemClock.elapsedRealtime() + 15 * 60000; checkAt = 0; }
                }
                return;
            }
            failures = 0;
            retryAt.remove(key);
            Tile before = memory.get(key);
            tile.shownAt = before != null && before.bitmap != null ? before.shownAt : SystemClock.uptimeMillis();
            memory.put(key, tile);
        }
        if (tile != null) changed.run();
    }

    /** Most pieces are dry: those needn't be kept or drawn. */
    private static boolean wet(Bitmap b) {
        int w = b.getWidth(), h = b.getHeight();
        int[] row = new int[w];
        for (int y = 0; y < h; y++) {
            b.getPixels(row, 0, w, 0, y, w, 1);
            for (int p : row) if (p >>> 24 != 0) return true;
        }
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
