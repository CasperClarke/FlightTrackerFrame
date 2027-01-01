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
 * One layer of weather for the map: rain from radar, or clouds from satellites. RainViewer puts the world's radars together
 * into one picture every 10 minutes; LibreWXR answers in the same format, and steps in when that fails. The clouds are
 * LibreWXR's, once an hour. Kept in memory only: it is soon out of date.
 *
 * The map isn't given the pictures but a sheet, painted out of them for a little more than is in view, once all of them are
 * there. So it never shows patches from different times, and there are no seams. The globe gets its own, for all the world.
 */
final class Weather {
    static final long OLD_MS = 30 * 60000;  // Radar older than this is taken off the map.
    private static final long CHECK_MS = 5 * 60000;
    private static final int LOW = 2, A_MINUTE = 90;  // RainViewer allows 100 requests a minute.
    private static final float DOT = 4, SOFT = 1.25f, MORE = 0.28f;  // A sheet's dots on the screen; the smoothing, in dots; how much a sheet reaches beyond the view.
    private static final double ENOUGH = 4;  // Smoothed over this many dots a sheet has no corners.
    static final int FOLDS = 10;  // A sheet is drawn in this many strips each way. The outer ones fade away, so that zooming out never shows its border.
    private static final String RAINVIEWER = "RainViewer", LIBRE = "LibreWXR";
    private static final String[][] RADAR = {{RAINVIEWER, "https://api.rainviewer.com/public/weather-maps.json"}, {LIBRE, "https://api.librewxr.net/public/weather-maps.json"}};
    private static final String[][] SATELLITE = {RADAR[1]};

    private final boolean clouds;
    private final Look look;
    private final String[][] sources;
    private final int size, high;  // The pictures' size, and the closest zoom there is.
    private final float finer;     // Added to the zoom of the map to get theirs.
    private final long oldMs;

    /** One moment's picture of the world. */
    static final class Moment {
        final String base;
        final long time;
        Moment(String base, long time) { this.base = base; this.time = time; }
        String url(int size, int z, int x, int y, boolean clouds) {
            return base + "/" + size + "/" + z + "/" + x + "/" + y + (clouds ? "/0/0_0.png" : "/2/1_1.png");  // Radar in blue colors, smooth, snow apart.
        }
    }

    /** What lies over the map around here. The middle and size are in flat map coordinates. */
    static final class Sheet {
        Bitmap bitmap;  // null where there is nothing.
        double cx, cy, wide, tall, scale;
        int z;
        long shownAt;
        private Moment moment;
        private boolean left;  // Given up while it was being painted. Else half a sheet could pass for clear weather.

        /** Whether it reaches over a view. room: a share of the view to spare. */
        boolean covers(double x, double y, double w, double h, double room) {
            double off = x - cx;
            off = Math.abs(off - Math.round(off));
            double full = 0.5 - 1.0 / FOLDS;  // Up to where it fades.
            return off + w * (0.5 + room) <= wide * full && Math.max(0, y - h * (0.5 + room)) >= cy - tall * full && Math.min(1, y + h * (0.5 + room)) <= cy + tall * full;
        }
    }

    /** What lies over the globe, in the same pieces as World has. Pieces are null where there is nothing. */
    static final class Globe {
        final Bitmap[] parts = new Bitmap[World.COLS * World.ROWS];
        long shownAt;
        private Moment moment;
    }

    /** A picture as it was downloaded, 10 to 150 KB, and what it means, 64 or 256 KB. null and CLEAR where it shows nothing. */
    private static final class Saved {
        final Moment moment;
        final byte[] raw;
        Saved(Moment moment, byte[] raw) { this.moment = moment; this.raw = raw; }
    }
    private static final class Read {
        final Moment moment;
        final byte[] levels;
        Read(Moment moment, byte[] levels) { this.moment = moment; this.levels = levels; }
    }

    private final LruCache<Long, Saved> saved = new LruCache<Long, Saved>(3 * 1024) {
        @Override protected int sizeOf(Long key, Saved s) { return s.raw == null ? 1 : s.raw.length / 1024 + 1; }
    };
    private final LruCache<Long, Read> pictures = new LruCache<Long, Read>(7 * 1024) {
        @Override protected int sizeOf(Long key, Read r) { return r.levels.length / 1024 + 1; }
    };
    private final Runnable changed;
    private final Object lock = new Object();
    // What the map looks at, and which pictures that takes, most important first.
    private boolean active, round, hurry;
    private double cx, cy, scale;
    private float w, h;
    private Sheet plan;
    private List<Long> wanted = new ArrayList<>();
    private final Set<Long> busy = new HashSet<>();
    private final Map<Long, Long> retryAt = new HashMap<>();
    private final long[] sent = new long[A_MINUTE];
    private int sends, failures, source;
    private boolean paused, closed, checking, painting, started;
    private long checkAt, skipFirstUntil, noRoomUntil;
    private boolean checkFailed;
    private volatile Moment moment;
    private volatile String name = "";
    private volatile Sheet sheet, before;
    private volatile Globe globe;

    Weather(boolean clouds, Runnable changed) {
        this.clouds = clouds;
        this.changed = changed;
        look = clouds ? new Clouds() : new Radar();
        sources = clouds ? SATELLITE : RADAR;
        size = clouds ? 256 : 512;
        high = clouds ? 5 : 7;
        finer = clouds ? 0.5f : 0;
        oldMs = clouds ? 4 * 3600000L : OLD_MS;
        java.util.Arrays.fill(sent, -60000);
    }

    static long key(int z, int x, int y) { return (long) z << 40 | (long) x << 20 | y; }

    static boolean old(Moment m, long now) { return now - m.time > OLD_MS; }
    private boolean stale(Moment m) { return System.currentTimeMillis() - m.time > oldMs; }

    /** Whose weather is on the map; empty without any. */
    String credit() {
        Moment m = moment;
        return m == null || stale(m) ? "" : name;
    }

    /** What to draw over the flat map; null without any, or while it is too old to show. */
    Sheet sheet() { Sheet s = sheet; return s == null || stale(s.moment) ? null : s; }
    /** The one that was there until just now, to fade from. */
    Sheet before() { Sheet s = before; return s == null || stale(s.moment) ? null : s; }
    void forgetBefore() { before = null; }
    Globe globe() { Globe g = globe; return g == null || stale(g.moment) ? null : g; }

    /** Says what is in view. scale: pixels across the flat world. round: it is a globe. hurry: the map moves or zooms quickly, so this will be something else in a moment. */
    void view(double cx, double cy, double scale, float w, float h, boolean round, boolean hurry) {
        synchronized (lock) {
            boolean wake = !active || this.hurry;  // Else nothing new is to be done: waking six threads for each drawing holds it up.
            if (!active) {  // Switched on again: what failed before is tried right away.
                active = true;
                retryAt.clear();
                if (checkFailed) checkAt = 0;
                if (!started) start();
            } else if (cx == this.cx && cy == this.cy && scale == this.scale && w == this.w && h == this.h && round == this.round && hurry == this.hurry) return;
            this.cx = cx; this.cy = cy; this.scale = scale; this.w = w; this.h = h; this.round = round; this.hurry = hurry;
            if (hurry) return;
            // Still good enough, with some room to move: keep it.
            if (!round && plan != null && plan.covers(cx, cy, w / scale, h / scale, 0.04) && scale < plan.scale * 1.35 && scale > plan.scale / 1.35) { if (wake) lock.notifyAll(); return; }
            wanted = new ArrayList<>();
            if (round) {
                plan = null;
                for (int y = 0; y < 1 << LOW; y++) for (int x = 0; x < 1 << LOW; x++) wanted.add(key(LOW, x, y));
            } else {
                plan = new Sheet();
                plan.cx = cx; plan.cy = cy; plan.scale = scale;
                plan.wide = w / scale * (1 + 2 * MORE);
                plan.tall = h / scale * (1 + 2 * MORE);
                plan.z = zoomFor(scale);
                wanted = keys(plan, plan.z);
            }
            lock.notifyAll();
        }
    }

    static final int UNKNOWN = Integer.MIN_VALUE;
    private static final int SEEN = 45;  // So little see-through, from 0 to 255, that one notices it on the map.

    // Where RainViewer has radar at all: a picture of the whole world, one bit for each 20 to 40 km. Its pictures of the rain are just as empty where no radar reaches.
    private static final int REACH = 1024;
    private volatile java.util.BitSet reach;
    private long reachFrom;  // Not asked for before: when it fails, once an hour is enough.

    private void askReach() throws IOException {
        java.util.BitSet all = new java.util.BitSet(REACH * REACH);
        for (int i = 0; i < 4; i++) {
            pace();
            int[] p = pixels(Net.get("https://tilecache.rainviewer.com/v2/coverage/0/512/1/" + i % 2 + "/" + i / 2 + "/0/0_0.png"), 512);
            for (int k = 0; k < p.length; k++) if (p[k] >>> 24 < 128) all.set((i / 2 * 512 + k / 512) * REACH + i % 2 * 512 + k % 512);  // Black where there is none.
        }
        reach = all;
    }

    /** Whether nothing on the map means that nothing falls there. Not at the edge of what radar reaches, and not as long as that isn't known. LibreWXR fills its gaps itself. */
    private boolean reached(double x, double y) {
        if (source != 0) return true;
        java.util.BitSet all = reach;
        if (all == null) return false;
        int i = (int) (x * REACH), j = (int) (y * REACH);
        for (int b = Math.max(0, j - 1); b <= Math.min(REACH - 1, j + 1); b++) for (int a = i - 1; a <= i + 1; a++) if (!all.get(b * REACH + (a + REACH) % REACH)) return false;
        return true;
    }

    /** What the radar has there, as on the map, in dBZ: 0 for nothing, less than 0 for snow, UNKNOWN where no radar reaches or while the map shows no weather there. Asks for nothing. */
    int at(double lat, double lon) {
        int e = echo(lat, lon);
        double x = Geo.x(lon);
        return e == 0 && !reached(x - Math.floor(x), Geo.y(lat)) ? UNKNOWN : e;
    }

    private int echo(double lat, double lon) {
        Moment now = moment;
        if (clouds || !active || now == null || stale(now)) return UNKNOWN;
        double x = Geo.x(lon), y = Geo.y(lat);
        if (y <= 0 || y >= 1) return UNKNOWN;
        x -= Math.floor(x);
        int shown = -1;
        Sheet s = sheet();  // What is painted over the map has softer edges than the pictures, so that decides.
        if (s != null && s.covers(x, y, 0, 0, 0)) {
            if (s.bitmap == null) return 0;
            double off = x - s.cx;
            int w = s.bitmap.getWidth(), h = s.bitmap.getHeight();
            int i = (int) (((off - Math.round(off)) / s.wide + 0.5) * w), j = (int) (((y - s.cy) / s.tall + 0.5) * h);
            shown = s.bitmap.getPixel(Math.max(0, Math.min(w - 1, i)), Math.max(0, Math.min(h - 1, j))) >>> 24 >= SEEN ? 1 : 0;
            if (shown == 0) return 0;
        }
        for (int z = high; z >= LOW; z--) {
            double px = x * (1 << z), py = y * (1 << z);
            Read r = pictures.get(key(z, (int) px, (int) py));
            if (r == null || !r.moment.base.equals(now.base)) continue;
            return r.levels == Look.CLEAR ? 0 : Radar.echo(r.levels, size, (int) (px % 1 * size), (int) (py % 1 * size), shown);
        }
        return shown > 0 ? 20 : UNKNOWN;
    }

    /** Nothing is asked for from now on. */
    void off() { if (active) synchronized (lock) { active = false; } }

    private int zoomFor(double scale) { return Math.max(LOW, Math.min(high, (int) Math.floor(Math.log(scale / Geo.TILE) / Math.log(2) + finer + 0.01))); }

    /** The pictures under a sheet, nearest to its middle first. */
    private static List<Long> keys(Sheet s, final int z) {
        final int n = 1 << z;
        int x0 = (int) Math.floor((s.cx - s.wide / 2) * n), x1 = Math.min(x0 + n - 1, (int) Math.floor((s.cx + s.wide / 2) * n));
        int y0 = Math.max(0, (int) Math.floor((s.cy - s.tall / 2) * n)), y1 = Math.min(n - 1, (int) Math.floor((s.cy + s.tall / 2) * n));
        final double mx = s.cx * n - 0.5, my = s.cy * n - 0.5;
        List<int[]> at = new ArrayList<>();
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) at.add(new int[] {x, y});
        java.util.Collections.sort(at, (a, b) -> Double.compare(Math.hypot(a[0] - mx, a[1] - my), Math.hypot(b[0] - mx, b[1] - my)));
        List<Long> keys = new ArrayList<>();
        for (int[] a : at) keys.add(key(z, ((a[0] % n) + n) % n, a[1]));
        return keys;
    }

    void setPaused(boolean value) { synchronized (lock) { paused = value; lock.notifyAll(); } }

    /** Android is short of memory. The downloaded pictures stay: they are 3 MB at most, and bring back the rest. */
    void trim(boolean all) {
        synchronized (lock) {
            pictures.evictAll();
            before = null;
            if (all || !active) { sheet = null; globe = null; }
            else if (round) sheet = null; else globe = null;
        }
    }

    void close() { synchronized (lock) { closed = true; lock.notifyAll(); } }

    // ---------------------------------------------------------------- loading

    private void start() {
        started = true;
        for (int i = 0; i < 3; i++) {
            Thread t = new Thread(this::work, (clouds ? "clouds-" : "weather-") + i);
            t.setPriority(Thread.MIN_PRIORITY);
            t.setDaemon(true);
            t.start();
        }
    }

    private void work() {
        while (true) {
            long key = -1;
            Moment at;
            Sheet next = null;
            boolean globeNext = false;
            synchronized (lock) {
                while (true) {
                    if (closed) return;
                    long now = SystemClock.elapsedRealtime();
                    at = moment;
                    if (!paused && active) {
                        if (!checking && now >= checkAt) { checking = true; break; }
                        if (at != null && !stale(at) && !hurry && now >= noRoomUntil) {
                            if (!painting && (round ? globeNext = globeReady(at) : (next = sheetReady(at)) != null)) { painting = true; break; }
                            if ((key = missing(now, at)) >= 0) { busy.add(key); break; }
                        }
                    }
                    try { lock.wait(paused || !active ? 60000 : 2000); } catch (InterruptedException e) { return; }
                }
            }
            if (next != null || globeNext) paint(next, at); else if (key >= 0) load(key, at); else check();
        }
    }

    private boolean here(long key, Moment at) { Read r = pictures.get(key); return r != null && r.moment.base.equals(at.base); }

    private boolean here(List<Long> keys, Moment at) {
        for (long key : keys) if (!here(key, at)) return false;
        return true;
    }

    private long missing(long now, Moment at) {
        if (round ? globe != null && globe.moment.base.equals(at.base) : plan == null || done(plan, plan.z, at)) return -1;
        for (long key : wanted) {
            if (busy.contains(key) || here(key, at)) continue;
            Long retry = retryAt.get(key);
            if (retry == null || retry <= now) return key;
        }
        return -1;
    }

    private boolean globeReady(Moment at) { return (globe == null || !globe.moment.base.equals(at.base)) && here(wanted, at); }

    /** Whether the sheet on the map does for this plan. */
    private boolean done(Sheet p, int z, Moment at) {
        Sheet s = sheet;
        return s != null && s.moment.base.equals(at.base) && s.z >= z && s.scale == p.scale && s.cx == p.cx && s.cy == p.cy && s.wide == p.wide && s.tall == p.tall;
    }

    /** The planned sheet, if the pictures for it are here; or, while nothing covers the view, one from wider pictures. */
    private Sheet sheetReady(Moment at) {
        if (plan == null || done(plan, plan.z, at)) return null;
        int z = plan.z;
        if (!here(wanted, at)) {
            Sheet s = sheet();
            if (s != null && s.covers(cx, cy, w / scale, h / scale, 0)) return null;
            do z--; while (z >= LOW && z >= plan.z - 3 && !here(keys(plan, z), at));
            if (z < LOW || z < plan.z - 3 || done(plan, z, at)) return null;
        }
        Sheet s = new Sheet();
        s.cx = plan.cx; s.cy = plan.cy; s.wide = plan.wide; s.tall = plan.tall; s.scale = plan.scale; s.z = z;
        return s;
    }

    private void paint(Sheet s, Moment at) {
        long began = SystemClock.elapsedRealtime();
        android.os.Process.setThreadPriority(5);  // With the least there is, Android hardly lets it run while the map moves.
        try {
            Globe g = null;
            if (s != null) paintSheet(s, at); else g = paintGlobe(at);
            if (s != null && s.left) return;  // The next one is painted as soon as the map is slower.
            Log.i("FlightFrame", (clouds ? "clouds" : "weather") + (s != null ? ": sheet " + s.z : ": globe") + " in " + (SystemClock.elapsedRealtime() - began) + " ms");
            synchronized (lock) {
                if (s != null) { s.moment = at; before = sheet; sheet = s; } else { g.moment = at; g.shownAt = globe == null ? 0 : globe.shownAt; globe = g; }
            }
        } catch (OutOfMemoryError e) {
            Log.w("FlightFrame", "weather: " + e);
            synchronized (lock) { pictures.evictAll(); before = null; noRoomUntil = SystemClock.elapsedRealtime() + 5000; }
        } finally {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_LOWEST);
            synchronized (lock) { painting = false; lock.notifyAll(); }
        }
        changed.run();
    }

    /** Holds on to the pictures it is painted from, in case they have to make room. */
    private Look.Pictures from(final int z, List<Long> keys) {
        final Map<Long, byte[]> all = new HashMap<>();
        for (long key : keys) { Read r = pictures.get(key); if (r != null) all.put(key, r.levels); }
        return (x, y) -> all.get(key(z, x, y));
    }

    /** Whether the map has left this sheet while it was being painted. */
    private boolean gone(Sheet s) {
        synchronized (lock) { return !active || round || !s.covers(cx, cy, w / scale, h / scale, 0) && !(plan != null && plan.cx == s.cx && plan.cy == s.cy && plan.scale == s.scale && !hurry); }
    }

    /**
     * How much of the world a dot of a sheet is wide. From close by, a pixel of the pictures is smoothed over a hundred dots and more: that took a
     * minute of work, for what far fewer dots show just as well, as they are drawn softly too. all: so many pixels the pictures have around the world.
     */
    static double step(double scale, double wide, long all) { return Math.max(DOT / scale, Math.min(wide / 32, Look.SMOOTH / all / ENOUGH)); }

    private void paintSheet(Sheet s, Moment at) {
        double step = step(s.scale, s.wide, size << s.z);
        int wide = (int) Math.ceil(s.wide / step), tall = (int) Math.ceil(s.tall / step);
        double[] xs = new double[wide], ys = new double[tall];
        for (int i = 0; i < wide; i++) xs[i] = s.cx + ((i + 0.5) / wide - 0.5) * s.wide;
        for (int i = 0; i < tall; i++) ys[i] = s.cy + ((i + 0.5) / tall - 0.5) * s.tall;
        int[] p = look.paint(xs, ys, from(s.z, keys(s, s.z)), size, 1 << s.z, step, SOFT, () -> s.left |= gone(s));
        if (p != null && clouds) fadeNorth(p, ys);
        if (p != null) s.bitmap = Bitmap.createBitmap(p, wide, tall, Bitmap.Config.ARGB_8888);
    }

    /** The satellites see no further than 72 degrees north and south. Without this the clouds would end there as if cut off. */
    static void fadeNorth(int[] p, double[] ys) {
        int wide = p.length / ys.length;
        for (int y = 0; y < ys.length; y++) {
            float k = ys[y] <= 0 || ys[y] >= 1 ? 0 : (float) Math.max(0, Math.min(1, (70 - Math.abs(Geo.lat(ys[y]))) / 14));
            if (k == 1) continue;
            k = k * k * (3 - 2 * k);
            for (int i = y * wide; i < (y + 1) * wide; i++) p[i] = Math.round((p[i] >>> 24) * k) << 24 | p[i] & 0xffffff;
        }
    }

    private Globe paintGlobe(Moment at) {
        List<Long> keys = new ArrayList<>();
        for (int y = 0; y < 1 << LOW; y++) for (int x = 0; x < 1 << LOW; x++) keys.add(key(LOW, x, y));
        Look.Pictures from = from(LOW, keys);
        Globe g = new Globe();
        // In one go, a little further round than once; then cut up.
        int part = 1024 / World.COLS, edge = 12, wide = 1024 + 2 * edge, tall = part * World.ROWS;
        double[] xs = new double[wide], ys = new double[tall];
        for (int k = 0; k < wide; k++) xs[k] = (k - edge + 0.5) / 1024;
        for (int k = 0; k < tall; k++) {
            double lat = 90 - 180 * (k + 0.5) / tall;
            ys[k] = Math.abs(lat) > 85 ? -1 : Geo.y(lat);
        }
        int[] p = look.paint(xs, ys, from, size, 1 << LOW, 1.0 / 1024, 1.2f, null);
        if (p != null && clouds) fadeNorth(p, ys);
        for (int i = 0; p != null && i < g.parts.length; i++) {
            int start = i / World.COLS * part * wide + edge + i % World.COLS * part;
            boolean any = false;
            for (int k = 0; !any && k < part * part; k++) any = p[start + k / part * wide + k % part] >>> 24 != 0;
            if (any) g.parts[i] = Bitmap.createBitmap(p, start, wide, part, part, Bitmap.Config.ARGB_8888);
        }
        return g;
    }

    /** Looks for a newer picture, from the first source that has a recent one. */
    private void check() {
        Moment found = null;
        int from = 0;
        for (int i = 0; i < sources.length && found == null; i++) {
            synchronized (lock) { if (i == 0 && SystemClock.elapsedRealtime() < skipFirstUntil) continue; }
            try {
                pace();
                Moment m = latest(Net.text(sources[i][1]), clouds);
                if (stale(m)) throw new IOException("out of date");
                found = m;
                from = i;
            } catch (IOException | JSONException | RuntimeException e) {
                Log.w("FlightFrame", sources[i][0] + ": " + e);
            }
        }
        synchronized (lock) {
            checking = false;
            checkFailed = found == null;
            boolean none = moment == null || stale(moment);
            checkAt = SystemClock.elapsedRealtime() + (found != null ? CHECK_MS : none ? 15000 : 60000);
            if (found != null) {
                if (moment == null || !found.base.equals(moment.base)) { retryAt.clear(); failures = 0; }
                moment = found;
                source = from;
                name = sources[from][0];
            }
            lock.notifyAll();
        }
        if (found != null && from == 0 && !clouds && reach == null && SystemClock.elapsedRealtime() >= reachFrom) try { reachFrom = SystemClock.elapsedRealtime() + 3600000; askReach(); } catch (IOException | RuntimeException | OutOfMemoryError e) { Log.w("FlightFrame", "where radar reaches: " + e); }
        changed.run();  // Also when nothing came: what is on the map may have become too old.
    }

    /** The newest picture in a source's list. Forecasts are listed apart, and left alone. */
    static Moment latest(String json, boolean clouds) throws JSONException {
        JSONObject all = new JSONObject(json);
        String host = all.getString("host");
        JSONArray past = clouds ? all.getJSONObject("satellite").getJSONArray("infrared") : all.getJSONObject("radar").getJSONArray("past");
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
        final int z = (int) (key >> 40), x = (int) (key >> 20) & 0xfffff, y = (int) key & 0xfffff;
        byte[] levels = null;
        boolean roomless = false;
        try {
            Saved have = saved.get(key);
            byte[] raw;
            if (have != null && have.moment.base.equals(at.base)) raw = have.raw;
            else {
                pace();
                raw = Net.get(at.url(size, z, x, y, clouds));
            }
            levels = raw == null ? null : look.read(pixels(raw, size));
            saved.put(key, new Saved(at, levels == null ? null : raw));
            if (levels == null) levels = Look.CLEAR;
        } catch (IOException | RuntimeException e) {
            levels = null;
            Log.w("FlightFrame", (clouds ? "clouds: " : "weather: ") + e);
        } catch (OutOfMemoryError e) {
            levels = null;
            roomless = true;
        }
        synchronized (lock) {
            busy.remove(key);
            if (levels != null) {
                failures = 0;
                retryAt.remove(key);
                pictures.put(key, new Read(at, levels));
            } else if (roomless) {
                pictures.evictAll();
                noRoomUntil = SystemClock.elapsedRealtime() + 5000;
            } else {
                retryAt.put(key, SystemClock.elapsedRealtime() + 5000 * Math.min(6, failures + 1));
                if (++failures >= 6) {  // The list came, but its pictures don't: try the other source for a while.
                    failures = 0;
                    if (source == 0 && sources.length > 1) { skipFirstUntil = SystemClock.elapsedRealtime() + 15 * 60000; checkAt = 0; }
                }
            }
            lock.notifyAll();
        }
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
