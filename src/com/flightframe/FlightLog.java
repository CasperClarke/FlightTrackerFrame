package com.flightframe;

import android.os.SystemClock;
import android.util.Log;
import com.flightframe.Airports.Airport;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Where each watched tail has been in the last few days. The paths come from adsb.fi's record of each finished day (by
 * UTC), one small file per aircraft and day, asked for once and slowly: the paths on the map come from the same place,
 * and matter more. When it refuses, the log does without for a day: FreeFlightMap's list, which Landings gets anyway, has
 * the times and airports of the last two days, and the frame keeps the paths of flights it followed itself.
 * All the work is done on one thread, which hands out finished lists.
 */
final class FlightLog {
    static final int DAYS = 3;
    private static final long MINUTE = 60000, HOUR = 60 * MINUTE, DAY = 24 * HOUR;
    private static final long GAP_MS = MINUTE, REST_MS = HOUR, REFUSED_MS = DAY;
    private static final int POINTS = 150;

    static final class Flight {
        long left, landed;             // Clock milliseconds: of the first and last that is known of it.
        String from = "", to = "";     // Airports, or "".
        boolean sureFrom, sureTo;      // As FreeFlightMap has them recorded.
        List<Track.Fix> line = new ArrayList<>();  // Empty when only the times are known.
        List<GoArounds.One> rounds = new ArrayList<>();  // Where it went around, oldest first.
        Airport start, end;            // For showing: also what follows from the flight before or after.
    }

    /** What is known of one tail. */
    private static final class Page {
        String hex = "";
        final Set<String> days = new HashSet<>();  // Those that have been asked about.
        boolean told;  // FreeFlightMap's list has been here.
        List<Flight> flights = new ArrayList<>();
    }

    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "flight log");
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });
    private final Map<String, Page> pages = new HashMap<>();  // For the worker only.
    private volatile Map<String, List<Flight>> shown = Collections.emptyMap();
    private volatile Set<String> complete = Collections.emptySet();
    private volatile Set<String> heard = Collections.emptySet();
    private volatile boolean closed, busy, refused;
    private volatile long nextAt;
    private volatile Airports airports;
    private volatile List<String> tails = new ArrayList<>();
    private File file;
    private long restUntil;  // By the clock: adsb.fi is left alone until then. For the worker only, like the next.
    private int failed;      // How many times in a row it had an error of its own.
    interface Source { String get(String url) throws IOException; }
    Source source = Net::day;
    private int late = 60;  // Minutes into the day at which yesterday's record is asked for.
    volatile int version;

    /** Newest first. */
    List<Flight> of(String tail) {
        List<Flight> l = shown.get(tail);
        return l == null ? Collections.<Flight>emptyList() : l;
    }

    /** Whether all days have been looked at. */
    boolean complete(String tail) { return complete.contains(tail); }

    /** Whether FreeFlightMap's list has been taken in before. */
    boolean heard(String tail) { return heard.contains(tail); }

    /** late: how many minutes this frame waits for the record of a day, so that not all ask at once. */
    void open(final File file, int late) {
        this.file = file;
        this.late = late;
        run(() -> {
            if (!file.exists()) return;
            try (FileInputStream in = new FileInputStream(file)) {
                byte[] b = new byte[(int) file.length()];
                int n = 0;
                for (int k; n < b.length && (k = in.read(b, n, b.length - n)) > 0; ) n += k;
                unpack(new String(b, 0, n, "UTF-8"));
            } catch (IOException | JSONException | RuntimeException e) {
                Log.w("FlightFrame", "flight log dropped: " + e);
                pages.clear();
            }
        });
    }

    void airports(Airports a) { airports = a; run(this::publish); }

    void close() { closed = true; worker.shutdownNow(); }

    /** For starting over. Close it first. */
    synchronized void forget() { if (file != null && file.exists() && !file.delete()) Log.w("FlightFrame", "flight log left behind"); }

    private void run(Runnable r) { if (!closed) worker.execute(r); }

    // ------------------------------------------------------------ what comes in. From the main thread.

    /** Called often: gets one day of one tail at a time. */
    void tick(List<Tracker.Watch> watches, List<String> names) {
        if (!names.equals(tails)) { tails = new ArrayList<>(names); run(this::publish); }
        if (busy || airports == null || SystemClock.elapsedRealtime() < nextAt || names.isEmpty()) return;
        busy = true;
        nextAt = SystemClock.elapsedRealtime() + GAP_MS;
        final Map<String, String> hexes = new HashMap<>();
        for (Tracker.Watch w : watches) if (w.trip == null && w.plane != null) hexes.put(w.tail, w.plane.hex);
        final List<String> now = tails;
        if (closed) return;
        run(() -> { try { step(now, hexes); } finally { busy = false; } });
    }

    /** FreeFlightMap's list of a tail's flights. */
    void told(final String tail, final String hex, final List<Flight> flights) {
        run(() -> {
            Page p = page(tail);
            p.told = true;
            if (!hex.isEmpty()) p.hex = hex;
            for (Flight f : flights) add(p.flights, f);
            keep();
        });
    }

    /** The frame has seen it land. field may be null. */
    void landed(final String tail, final Track path, final Airport field, final String category) {
        if (path == null || path.fixes.size() < 3) return;
        final List<Track.Fix> fixes = new ArrayList<>(path.fixes);
        run(() -> {
            List<Flight> legs = legs(fixes, new HashSet<Integer>(), true, category, airports);
            if (legs.isEmpty()) return;
            Flight f = legs.get(legs.size() - 1);
            if (f.to.isEmpty() && field != null) f.to = field.code;
            add(page(tail).flights, f);
            keep();
        });
    }

    // ------------------------------------------------------------ on the worker

    private Page page(String tail) {
        Page p = pages.get(tail);
        if (p == null) pages.put(tail, p = new Page());
        return p;
    }

    private static long today(long now) { return now - now % DAY; }

    private static String day(long at) { return String.format(Locale.US, "%tY/%<tm/%<td", utc(at)); }
    private static Calendar utc(long at) { Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US); c.setTimeInMillis(at); return c; }

    /** The next day of this tail to ask about, or null. */
    private String due(Page p, long now) {
        for (int d = 1; d <= DAYS; d++) {
            if (d == 1 && now % DAY < late * MINUTE) continue;  // Not written yet.
            String day = day(today(now) - d * DAY);
            if (!p.days.contains(day)) return day;
        }
        return null;
    }

    private void step(List<String> names, Map<String, String> hexes) {
        long now = System.currentTimeMillis();
        if (now < 1735689600000L) return;  // The clock isn't set yet.
        if (now < restUntil && restUntil - now <= REFUSED_MS) { nextAt = SystemClock.elapsedRealtime() + Math.min(HOUR, restUntil - now); return; }
        for (String tail : names) {
            Page p = page(tail);
            if (hexes.get(tail) != null) p.hex = hexes.get(tail);
            String day = p.hex.matches("[0-9a-f]{6}") ? due(p, now) : null;
            if (day == null) continue;
            try {
                String json = null;
                try {
                    json = source.get("https://globe.adsb.fi/globe_history/" + day + "/traces/" + p.hex.substring(4) + "/trace_full_" + p.hex + ".json");
                } catch (Net.HttpError e) {
                    if (e.code != 404) throw e;  // It didn't fly.
                } catch (Net.TooLarge e) {
                    Log.w("FlightFrame", "flight log " + day + ": " + e);
                }
                if (json != null && !json.trim().startsWith("{")) throw new Net.HttpError(403);  // A page that asks whether somebody is there.
                refused = false;
                failed = 0;
                // Written down before it is taken apart: should that end the app, it isn't asked for again.
                p.days.add(day);
                keep();
                if (json == null) return;
                for (Flight f : read(json, airports)) add(p.flights, f);
                keep();
            } catch (Net.HttpError e) {
                Log.i("FlightFrame", "flight log: " + e.getMessage());
                refused = true;
                long rest = e.code == 403 || e.code == 429 ? REFUSED_MS : Math.min(REFUSED_MS, REST_MS << Math.min(5, failed++));
                restUntil = now + rest;  // Also after a restart.
                keep();
            } catch (IOException e) {
                Log.i("FlightFrame", "flight log: " + e);
                refused = true;
                nextAt = SystemClock.elapsedRealtime() + REST_MS;
                publish();
            } catch (JSONException | RuntimeException | OutOfMemoryError e) {
                Log.w("FlightFrame", "flight log " + day + ": " + e);  // Nor will it read any better next time.
                if (e instanceof OutOfMemoryError) nextAt = SystemClock.elapsedRealtime() + REST_MS;  // Perhaps while it was still coming in.
            }
            return;
        }
        nextAt = SystemClock.elapsedRealtime() + 5 * MINUTE;  // All there.
    }

    /** Lets go of what is too old, hands out the rest and writes it down. */
    private void keep() {
        long now = System.currentTimeMillis(), old = today(now) - DAYS * DAY;
        for (Page p : pages.values()) {
            for (java.util.Iterator<Flight> it = p.flights.iterator(); it.hasNext(); ) if (it.next().landed < old) it.remove();
            for (java.util.Iterator<String> it = p.days.iterator(); it.hasNext(); ) if (it.next().compareTo(day(old)) < 0) it.remove();
        }
        publish();
        if (file == null || closed) return;
        try {
            File part = new File(file.getPath() + ".part");
            try (FileOutputStream out = new FileOutputStream(part)) { out.write(pack(tails).getBytes("UTF-8")); }
            synchronized (this) { if (closed || !part.renameTo(file)) part.delete(); }  // Not after it was forgotten.
        } catch (IOException | JSONException e) {
            Log.w("FlightFrame", "flight log not kept: " + e);
        }
    }

    private void publish() {
        Map<String, List<Flight>> out = new HashMap<>();
        Set<String> all = new HashSet<>(), told = new HashSet<>();
        long now = System.currentTimeMillis();
        for (String t : tails) {
            Page p = pages.get(t);
            if (p == null) continue;
            if (!p.hex.isEmpty() && due(p, now) == null || refused && p.told) all.add(t);
            if (p.told) told.add(t);
            out.put(t, settled(p.flights, airports));
        }
        shown = out;
        complete = all;
        heard = told;
        version++;
    }

    // ------------------------------------------------------------ flights from paths

    /** The flights in one file of adsb.fi. */
    static List<Flight> read(String json, Airports airports) throws JSONException {
        JSONObject o = new JSONObject(json);
        double base = o.getDouble("timestamp");
        JSONArray rows = o.getJSONArray("trace");
        List<Track.Fix> fixes = new ArrayList<>(rows.length());
        Set<Integer> cuts = new HashSet<>();
        boolean liner = false;
        String category = "";
        for (int i = 0; i < rows.length(); i++) {
            JSONArray r = rows.getJSONArray(i);
            if ((r.optInt(6) & 2) != 0) cuts.add(fixes.size());
            fixes.add(new Track.Fix(base + r.getDouble(0), r.getDouble(1), r.getDouble(2), "ground".equals(r.opt(3)) ? 0 : Track.air((float) r.optDouble(3, Double.NaN))));
            JSONObject more = r.optJSONObject(8);
            if (more != null) { liner |= Route.airline(more.optString("flight").trim()); if (category.isEmpty()) category = more.optString("category"); }
        }
        return legs(fixes, cuts, !liner, category, airports);
    }

    /** cuts: where a flight is marked to begin. A stop is at least five minutes on the ground, as in Track. any: it may use small fields. category: as it sends it, or "". */
    static List<Flight> legs(List<Track.Fix> all, Set<Integer> cuts, boolean any, String category, Airports airports) {
        List<Flight> out = new ArrayList<>();
        int start = 0;
        double down = 0;  // Since when it has been on the ground.
        for (int i = 0; i <= all.size(); i++) {
            Track.Fix f = i < all.size() ? all.get(i) : null, before = i > 0 ? all.get(i - 1) : null;
            if (before != null && (f == null || cuts.contains(i) || f.t - before.t > 5 * 3600 || f.t - before.t > 1800 && Track.above(before, airports) < 5000 || f.alt > 0 && before.alt == 0 && f.t - down >= 300)) {
                Flight leg = leg(all.subList(start, i), any, category, airports);
                if (leg != null) out.add(leg);
                start = f != null && before.alt == 0 && f.t - before.t < 300 ? i - 1 : i;
            }
            if (f != null && f.alt == 0 && (before == null || before.alt != 0)) down = f.t;
        }
        return out;
    }

    private static Flight leg(List<Track.Fix> f, boolean any, String category, Airports airports) {
        int a = 0, b = f.size() - 1;
        while (a < f.size() && f.get(a).alt == 0) a++;
        while (b >= 0 && f.get(b).alt == 0) b--;
        if (b - a < 3 || f.get(b).t - f.get(a).t < 180) return null;
        boolean off = a > 0, on = b < f.size() - 1;
        if (off) a--;
        if (on) b++;
        Flight out = new Flight();
        out.left = (long) (f.get(a).t * 1000);
        out.landed = (long) (f.get(b).t * 1000);
        out.from = end(f.get(a), any, airports);
        out.to = end(f.get(b), any, airports);
        out.line = Track.simplify(f.subList(a, b + 1), 1.2e-6, POINTS);  // From about 50 m.
        GoArounds g = new GoArounds();
        g.sure = GoArounds.sure(category);
        if (GoArounds.can(category)) g.read(f.subList(a, b + 1), airports);
        out.rounds = g.all;
        return out;
    }

    /** The airport a path begins or ends at, or "". */
    private static String end(final Track.Fix f, boolean any, Airports airports) {
        if (airports == null || Float.isNaN(f.alt)) return "";
        double lat = Geo.lat(f.y), lon = Geo.lon(f.x);
        // Small strips sit close beside big airports, whose runways reach kilometers from the listed middle.
        Airport a = f.alt == 0 ? airports.best(lat, lon, 6, true, (x, km) -> x.small() ? km + 3 : km)
                : any ? airports.best(lat, lon, 6, true, (x, km) -> f.alt - x.elevation < 1500 ? x.small() ? km + 2 : km : Double.NaN)
                : Track.above(f, airports) <= 7000 ? Route.airborne(airports, lat, lon, f.alt) : null;
        return a == null ? "" : a.code;
    }

    // ------------------------------------------------------------ putting them together

    /** Takes in a flight, which may be one that is there already, or the rest of one that went past midnight. */
    static void add(List<Flight> all, Flight f) {
        for (int i = 0; i < all.size(); i++) {
            Flight o = all.get(i);
            Flight one = same(o, f) ? merge(o, f) : goesOn(o, f) ? join(o, f) : goesOn(f, o) ? join(f, o) : null;
            if (one == null) continue;
            all.remove(i);
            add(all, one);
            return;
        }
        all.add(f);
    }

    private static boolean same(Flight a, Flight b) {
        long both = Math.min(a.landed, b.landed) - Math.max(a.left, b.left);
        return both > 0 && both * 2 >= Math.min(a.landed - a.left, b.landed - b.left);
    }

    private static Flight merge(Flight a, Flight b) {
        Flight best = length(a) >= length(b) ? a : b, other = best == a ? b : a, out = new Flight();
        out.line = best.line;
        out.left = best.left; out.landed = best.landed;
        if (best.line.isEmpty() || best.from.isEmpty() && other.left < best.left) out.left = Math.min(best.left, other.left);
        if (best.line.isEmpty() || best.to.isEmpty() && other.landed > best.landed) out.landed = Math.max(best.landed, other.landed);
        Flight from = best.from.isEmpty() || other.sureFrom ? other : best, to = best.to.isEmpty() || other.sureTo ? other : best;
        out.from = from.from; out.sureFrom = from.sureFrom;
        out.to = to.to; out.sureTo = to.sureTo;
        out.rounds = best.rounds.size() >= other.rounds.size() ? best.rounds : other.rounds;
        return out;
    }

    private static long length(Flight f) { return f.line.isEmpty() ? 0 : f.landed - f.left; }

    /** b is the rest of a, cut in two because the files end at midnight. */
    private static boolean goesOn(Flight a, Flight b) {
        if (a.line.isEmpty() || b.line.isEmpty() || !a.to.isEmpty() || !b.from.isEmpty() || day(a.landed).equals(day(b.left))) return false;
        long gap = b.left - a.landed;
        boolean high = a.line.get(a.line.size() - 1).alt >= 5000 && b.line.get(0).alt >= 5000;
        return gap > -MINUTE && gap < (high ? 5 * HOUR : 30 * MINUTE);
    }

    private static Flight join(Flight a, Flight b) {
        Flight out = new Flight();
        out.left = a.left; out.landed = b.landed;
        out.from = a.from; out.sureFrom = a.sureFrom;
        out.to = b.to; out.sureTo = b.sureTo;
        out.line = new ArrayList<>(a.line);
        out.line.addAll(b.line);
        out.rounds = new ArrayList<>(a.rounds);
        out.rounds.addAll(b.rounds);
        return out;
    }

    /**
     * For showing, newest first. Where one end isn't known, the flight before or after tells: an aircraft leaves from
     * where it last landed. Copies, so that what follows from others never counts as seen.
     */
    static List<Flight> settled(List<Flight> flights, Airports airports) {
        List<Flight> all = new ArrayList<>();
        for (Flight f : flights) {
            Flight c = new Flight();
            c.left = f.left; c.landed = f.landed; c.from = f.from; c.to = f.to; c.line = f.line; c.rounds = f.rounds;
            c.start = find(airports, f.from, f, true);
            c.end = find(airports, f.to, f, false);
            all.add(c);
        }
        Collections.sort(all, (a, b) -> Long.compare(a.left, b.left));
        for (int i = 0; i + 1 < all.size(); i++) {
            Flight a = all.get(i), b = all.get(i + 1);
            if (b.start == null && a.end != null && !a.to.isEmpty() && near(b, true, a.end)) b.start = a.end;
            else if (a.end == null && b.start != null && !b.from.isEmpty() && near(a, false, b.start)) a.end = b.start;
        }
        Collections.reverse(all);
        return all;
    }

    /** Whether its path begins or ends near enough to this airport to be from or for it. */
    private static boolean near(Flight f, boolean start, Airport a) {
        if (f.line.isEmpty()) return true;
        Track.Fix at = f.line.get(start ? 0 : f.line.size() - 1);
        return Geo.km(Geo.lat(at.y), Geo.lon(at.x), a.lat, a.lon) < (at.alt > 15000 ? 150 : 60);
    }

    /** Small fields in different countries share codes: the one near the path is meant. */
    private static Airport find(Airports airports, String code, Flight f, boolean start) {
        if (airports == null || code.isEmpty()) return null;
        Airport a = airports.find(code);
        if (a != null) return a;
        Track.Fix at = f.line.isEmpty() ? null : f.line.get(start ? 0 : f.line.size() - 1);
        return airports.named(code, at == null ? 39 : Geo.lat(at.y), at == null ? -98 : Geo.lon(at.x));
    }

    // ------------------------------------------------------------ on disk

    private static final String REST = "*";  // Among the tails, how long to leave adsb.fi alone.

    private String pack(List<String> names) throws JSONException {
        JSONObject out = new JSONObject();
        out.put(REST, new JSONObject().put("until", restUntil).put("failed", failed));
        for (String t : names) {
            Page p = pages.get(t);
            if (p == null) continue;
            JSONArray flights = new JSONArray();
            for (Flight f : p.flights) {
                JSONArray line = new JSONArray();
                for (Track.Fix x : f.line) line.put((long) x.t).put(Math.round(Geo.lat(x.y) * 1e4)).put(Math.round(Geo.lon(x.x) * 1e4)).put(Float.isNaN(x.alt) ? -1 : Math.round(x.alt));
                JSONArray rounds = new JSONArray();
                for (GoArounds.One o : f.rounds) rounds.put((long) o.t).put(Math.round(Geo.lat(o.y) * 1e4)).put(Math.round(Geo.lon(o.x) * 1e4)).put(o.at);
                flights.put(new JSONObject().put("left", f.left).put("landed", f.landed).put("from", f.from).put("to", f.to).put("sure", (f.sureFrom ? 1 : 0) + (f.sureTo ? 2 : 0)).put("line", line).put("rounds", rounds));
            }
            out.put(t, new JSONObject().put("hex", p.hex).put("told", p.told).put("days", new JSONArray(p.days)).put("flights", flights));
        }
        return out.toString();
    }

    private void unpack(String json) throws JSONException {
        JSONObject all = new JSONObject(json);
        for (java.util.Iterator<String> it = all.keys(); it.hasNext(); ) {
            String tail = it.next();
            JSONObject o = all.getJSONObject(tail);
            if (tail.equals(REST)) { restUntil = o.getLong("until"); failed = o.getInt("failed"); refused = restUntil > System.currentTimeMillis(); continue; }
            Page p = page(tail);
            p.hex = o.getString("hex");
            p.told = o.optBoolean("told");
            JSONArray days = o.getJSONArray("days"), flights = o.getJSONArray("flights");
            for (int i = 0; i < days.length(); i++) p.days.add(days.getString(i));
            for (int i = 0; i < flights.length(); i++) {
                JSONObject f = flights.getJSONObject(i);
                Flight x = new Flight();
                x.left = f.getLong("left"); x.landed = f.getLong("landed"); x.from = f.getString("from"); x.to = f.getString("to");
                x.sureFrom = (f.getInt("sure") & 1) != 0; x.sureTo = (f.getInt("sure") & 2) != 0;
                JSONArray l = f.getJSONArray("line");
                for (int k = 0; k + 3 < l.length(); k += 4) x.line.add(new Track.Fix(l.getDouble(k), l.getInt(k + 1) / 1e4, l.getInt(k + 2) / 1e4, l.getInt(k + 3) < 0 ? Float.NaN : l.getInt(k + 3)));
                JSONArray r = f.optJSONArray("rounds");  // Older logs have none.
                for (int k = 0; r != null && k + 3 < r.length(); k += 4) x.rounds.add(new GoArounds.One(r.getDouble(k), Geo.x(r.getInt(k + 2) / 1e4), Geo.y(r.getInt(k + 1) / 1e4), r.getString(k + 3)));
                p.flights.add(x);
            }
        }
    }
}
