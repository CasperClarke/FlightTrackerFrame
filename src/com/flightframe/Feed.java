package com.flightframe;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import java.io.IOException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Asks for aircraft positions. One thread, one question at a time, and another for the circles of a wide view. Answers arrive on the main thread. */
final class Feed {
    interface Listener {
        void onNearby(List<Plane> planes);
        void onSky(Sky sky);
        /** plane is null when the aircraft isn't transmitting. Not called when the request itself failed. */
        void onLookup(String id, Plane plane);
        void onTrack(Track track);
        void onAirline(String callsign, String airline);
        /** Codes of the airports a flight number is listed as calling at; empty when it isn't listed. */
        void onTable(String callsign, String[] codes);
        void onAirports(Airports airports);
        /** Every flight number listed as calling at an airport, with all its airports. */
        void onRoutes(String code, java.util.Map<String, String[]> routes);
    }

    private static final long NEARBY_MS = 8000, FOLLOW_MS = 8000, WATCH_MS = 20000, SWEEP_MS = 2500, CIRCLE_MS = 45000, STATION_MS = 16000;
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService paths = Executors.newFixedThreadPool(2);  // These can take long, and the followed and the tapped aircraft may both need one.
    private final java.util.Set<String> loading = java.util.Collections.synchronizedSet(new java.util.HashSet<String>());
    volatile String chosen = "";  // Addresses of the aircraft whose paths are of use.
    private final ExecutorService extras = Executors.newSingleThreadExecutor(), lists = Executors.newSingleThreadExecutor();
    private final ExecutorService quick = Executors.newSingleThreadExecutor();  // Small questions, which shouldn't wait for a long path to load.
    private final ExecutorService sweeps = Executors.newSingleThreadExecutor();  // Circles of a wide view: large, and never worth waiting for.
    java.io.File folder;  // Where the route list is kept.
    private List<double[]> stations = Collections.emptyList();  // Airports being watched: {lat, lon}.
    private int stationAt;
    private long nextStation;
    private final Object lock = new Object();
    private double lat, lon, radiusNm;
    private boolean ready, paused;
    private volatile boolean closed;
    private String follow;
    private boolean followInView;  // The last answer about the view had the followed aircraft in it.
    private List<Batch> watch = Collections.emptyList();
    private int watchAt;
    private long nextNearby, nextFollow, nextWatch;
    private long movedAt, nearbyAt = -1;  // When the view last moved, and when and where aircraft were last asked for.
    private double askedLat, askedLon, askedNm;
    volatile long lastOk;
    volatile boolean limited;  // The services have had enough requests for now.
    volatile Keep keep;  // What to take from an answer about a place; null takes all.

    // Wide views: circles still to ask about, nearest the middle first, and the worldwide picture.
    private List<double[]> circles = Collections.emptyList();
    private final java.util.Map<String, Long> askedAt = new java.util.HashMap<>();
    private long nextSweep, sweepRest, nextSky, skyRest;
    private boolean world, skyBusy, sweeping;
    volatile long skyAt = -1;

    // Outside the lower 48 states adsb.lol sees some aircraft that adsb.fi doesn't. It is asked now and then as well,
    // often enough that those stay on the map in between.
    private static final long MORE_MS = 60000, MORE_ELSEWHERE_MS = 5000, DRY_MS = 10 * 60000;
    private static final double DRY_NM = 60;
    private long moreAt = -1;
    private double moreLat, moreLon, moreNm;
    private boolean moreBusy;
    private final List<double[]> dry = new ArrayList<>();  // Where it had nothing to add: {lat, lon, nm, until}.
    private volatile java.util.Set<String> near;  // Addresses in adsb.fi's last answer about the view; null when it gave none.

    Feed(Listener listener) {
        this.listener = listener;
        Thread t = new Thread(this::run, "feed");
        t.setDaemon(true);
        t.start();
    }

    void look(double lat, double lon, double radiusNm) {
        synchronized (lock) {
            long now = SystemClock.elapsedRealtime();
            radiusNm = Math.max(10, Math.min(250, radiusNm));
            if (!ready || far(lat, lon, radiusNm, this.lat, this.lon, this.radiusNm, 0.05)) movedAt = now;
            this.lat = lat; this.lon = lon; this.radiusNm = radiusNm;
            ready = true;
            // Another place is asked about once the map has come to rest there. Every place it passes on the way would
            // use up in half a minute what the services allow.
            if (nearbyAt >= 0 && far(lat, lon, radiusNm, askedLat, askedLon, askedNm, 0.3)) {
                nextNearby = Math.max(nearbyAt + 2500, Math.min(nearbyAt + NEARBY_MS, movedAt + 700));
                lock.notifyAll();
            }
        }
    }

    /** Whether a view differs from another by more than this part of its size. */
    private static boolean far(double lat, double lon, double nm, double fromLat, double fromLon, double fromNm, double part) {
        return Geo.km(lat, lon, fromLat, fromLon) / 1.852 > fromNm * part || nm > fromNm * (1 + part);
    }

    /** A view wider than one request can answer. circles are {lat, lon}; both off for ordinary views. */
    void wide(boolean world, List<double[]> circles) {
        synchronized (lock) {
            this.world = world;
            this.circles = circles;
            long now = SystemClock.elapsedRealtime();
            if (!world || paused || closed || skyBusy || now < nextSky) return;
            skyBusy = true;
        }
        ask(extras, this::sky);
    }

    /** OpenSky gives 400 credits a day without an account, and the whole world costs 4. The fewer left, the longer apart. */
    private void sky() {
        long wait;
        try {
            byte[] raw = Net.get("https://opensky-network.org/api/states/all?extended=1");
            final Sky s = Sky.read(raw, SystemClock.elapsedRealtime());
            if (s.count < 100) throw new IOException("only " + s.count + " aircraft");
            skyAt = SystemClock.elapsedRealtime();
            skyRest = 0;
            int left = Net.skyLeft;
            wait = left > 240 ? 2 : left > 120 ? 4 : left > 60 ? 8 : left >= 0 ? 15 : 5;
            Log.i("FlightFrame", "sky: " + s.count + " aircraft, " + left + " credits left");
            tell(() -> listener.onSky(s));
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
            Log.w("FlightFrame", "sky: " + e);
            wait = skyRest = Math.min(60, e instanceof Net.HttpError && ((Net.HttpError) e).code == 429 ? 60 : Math.max(1, skyRest * 2));
        }
        synchronized (lock) { nextSky = SystemClock.elapsedRealtime() + wait * 60000; skyBusy = false; }
    }

    /** Whether to ask adsb.lol about the view too. */
    private boolean wantsMore(long now) {
        if (!ready || moreBusy || world || !circles.isEmpty() || now - movedAt < 700 || nearbyAt < movedAt || near == null || Net.onBackup() || Net.busy()) return false;
        if (moreAt >= 0) {
            // A followed aircraft takes the map along slowly; only a view of somewhere else is worth asking about sooner.
            boolean elsewhere = far(lat, lon, radiusNm, moreLat, moreLon, moreNm, 1);
            if (now - moreAt < (elsewhere ? MORE_ELSEWHERE_MS : MORE_MS)) return false;
        }
        if (!Geo.abroad(lat, lon)) return false;
        for (Iterator<double[]> it = dry.iterator(); it.hasNext(); ) {
            double[] d = it.next();
            if (now >= d[3]) it.remove();
            else if (!far(lat, lon, radiusNm, d[0], d[1], d[2], 0.3)) return false;
        }
        return true;
    }

    private void more(double lat, double lon, double nm) {
        try {
            List<Plane> found = parse(Net.more(place(lat, lon, nm)), keep, Keep.NEW);
            java.util.Set<String> known = near;
            if (known == null) known = Collections.emptySet();
            final List<Plane> fresh = new ArrayList<>();
            int added = 0;
            long now = SystemClock.elapsedRealtime();
            for (Plane p : found) {
                if (p.age(now) > MORE_MS) continue;  // About to be dropped anyway.
                fresh.add(p);
                if (!known.contains(p.hex)) added++;
            }
            // One in fifty is no more than those that came into view between the two answers.
            boolean little = added * 50 <= fresh.size();
            Log.i("FlightFrame", "adsb.lol adds " + added + " to " + known.size() + ", " + Net.lolLeft + " requests left");
            if (little) synchronized (lock) { dry.add(new double[] {lat, lon, Math.max(DRY_NM, nm), now + DRY_MS}); }
            if (added > 0) tell(() -> listener.onNearby(fresh));
        } catch (IOException | JSONException | RuntimeException e) {
            Log.i("FlightFrame", "adsb.lol as well: " + e);
        } finally {
            synchronized (lock) { moreBusy = false; }
        }
    }

    private static java.util.Set<String> addresses(List<Plane> planes) {
        java.util.Set<String> out = new java.util.HashSet<>();
        for (Plane p : planes) out.add(p.hex);
        return out;
    }

    private static String place(double lat, double lon, double nm) {
        return String.format(java.util.Locale.US, "lat/%.4f/lon/%.4f/dist/%.0f", lat, lon, nm);
    }

    private double[] nextCircle(long now) {
        for (double[] c : circles) {
            Long at = askedAt.get(c[0] + "," + c[1]);
            if (at == null || now - at > CIRCLE_MS) return c;
        }
        return null;
    }

    /** id is "r:N123AB" (registration) or "h:a1b2c3" (transponder address), or null. */
    void follow(String id) {
        synchronized (lock) { follow = id; followInView = false; nextFollow = SystemClock.elapsedRealtime() + FOLLOW_MS / 2; lock.notifyAll(); }
    }

    /** ids are "r:N123AB", or "c:AAL123 ENY123" for a flight that uses one of those callsigns. */
    void watch(List<String> ids) {
        List<Batch> all = Batch.of(ids);
        synchronized (lock) { watch = all; watchAt = 0; nextWatch = 0; lock.notifyAll(); }
    }

    void stations(List<double[]> places) {
        synchronized (lock) { stations = places; nextStation = 0; lock.notifyAll(); }
    }

    /** The next watched airport the ordinary view doesn't already take in, or null. */
    private double[] nextStation(long now) {
        if (stations.isEmpty() || now < nextStation) return null;
        for (int i = 0; i < stations.size(); i++) {
            double[] s = stations.get(stationAt++ % stations.size());
            if (ready && Geo.km(lat, lon, s[0], s[1]) / 1.852 + Board.REACH_KM / 1.852 <= radiusNm) continue;
            nextStation = now + Net.TURNS.apart(Math.max(4000, STATION_MS / stations.size()));
            return s;
        }
        nextStation = now + 2000;
        return null;
    }

    void setPaused(boolean value) {
        synchronized (lock) { paused = value; lock.notifyAll(); }
    }

    /** For small questions of others. */
    void ask(Runnable r) { ask(quick, r); }

    void close() {
        synchronized (lock) { closed = true; lock.notifyAll(); }
        extras.shutdownNow();
        sweeps.shutdownNow();
        paths.shutdownNow();
        lists.shutdownNow();
        quick.shutdownNow();
    }

    /** Answers can come in after the map has closed: then nobody waits for them, and nothing more is asked. */
    private void tell(Runnable r) { main.post(() -> { if (!closed) r.run(); }); }

    private void ask(ExecutorService worker, Runnable r) { if (!closed) worker.execute(r); }

    private void run() {
        while (true) {
            String id = null;
            Batch batch = null;
            double[] circle = null, station = null;
            boolean more = false;
            double qLat, qLon, qRadius;
            synchronized (lock) {
                while (true) {
                    if (closed) return;
                    long now = SystemClock.elapsedRealtime();
                    boolean waiting = Net.waiting();
                    if (!paused && !waiting) {
                        if (follow != null && !followInView && now >= nextFollow) { id = follow; nextFollow = now + Net.TURNS.apart(FOLLOW_MS); break; }
                        if (ready && now >= nextNearby) { nextNearby = now + Net.TURNS.apart(NEARBY_MS); nearbyAt = now; askedLat = lat; askedLon = lon; askedNm = radiusNm; break; }
                        // Before the airports: one of them may be what somebody is waiting for.
                        if (!watch.isEmpty() && now >= nextWatch) {
                            batch = watch.get(watchAt++ % watch.size());
                            // On start, go through all of them quickly, then settle down.
                            nextWatch = now + (watchAt < watch.size() ? 1500 : Net.TURNS.apart(WATCH_MS / watch.size()));
                            if (!batch.only(follow)) break;
                            batch = null;
                            continue;
                        }
                        if ((station = nextStation(now)) != null) break;
                    }
                    if (!paused && !waiting && !sweeping && now >= nextSweep && now - movedAt > 700 && (circle = nextCircle(now)) != null) {
                        nextSweep = now + Net.TURNS.apart(SWEEP_MS);
                        sweeping = true;
                        if (askedAt.size() > 300) askedAt.clear();
                        askedAt.put(circle[0] + "," + circle[1], now);
                        break;
                    }
                    if (!paused && (more = wantsMore(now))) {
                        moreBusy = true;
                        moreAt = now; moreLat = lat; moreLon = lon; moreNm = radiusNm;
                        break;
                    }
                    try { lock.wait(250); } catch (InterruptedException e) { return; }
                }
                qLat = station != null ? station[0] : lat;
                qLon = station != null ? station[1] : lon;
                qRadius = station != null ? Board.REACH_KM / 1.852 : radiusNm;
            }
            if (more) {
                final double atLat = qLat, atLon = qLon, atNm = qRadius;
                ask(sweeps, () -> more(atLat, atLon, atNm));
                continue;
            }
            if (circle != null) {
                final double[] at = circle;
                ask(sweeps, () -> sweep(at));
                continue;
            }
            try {
                if (batch != null) {
                    final java.util.Map<String, List<Plane>> found = batch.sort(parse(Net.aircraft(batch.path, true), null, 0));
                    lastOk = SystemClock.elapsedRealtime();
                    limited = false;
                    tell(() -> {
                        for (java.util.Map.Entry<String, List<Plane>> e : found.entrySet()) {
                            if (e.getValue().isEmpty()) listener.onLookup(e.getKey(), null);
                            for (Plane p : e.getValue()) listener.onLookup(e.getKey(), p);  // Several airlines may use the same flight number.
                        }
                    });
                } else if (id != null) {
                    final List<Plane> found = parse(Net.aircraft((id.startsWith("r:") ? "registration/" : "hex/") + id.substring(2), true), null, 0);
                    final String asked = id;
                    lastOk = SystemClock.elapsedRealtime();
                    limited = false;
                    tell(() -> {
                        if (found.isEmpty()) listener.onLookup(asked, null);
                        for (Plane p : found) listener.onLookup(asked, p);
                    });
                } else {
                    final List<Plane> found = parse(Net.aircraft(place(qLat, qLon, qRadius), station == null), keep, Keep.NEW);
                    if (station == null) {
                        near = Net.onBackup() ? null : addresses(found);
                        synchronized (lock) { followInView = follow != null && has(found, follow); }
                    }
                    lastOk = SystemClock.elapsedRealtime();
                    limited = false;
                    tell(() -> listener.onNearby(found));
                }
            } catch (Net.HttpError e) {
                Log.w("FlightFrame", "feed: " + e.getMessage());
                limited = Net.waiting() ? Net.TURNS.refusals() >= 3 : e.code == 429;
                if (e.code == 404 && (id != null || batch != null)) {
                    final List<String> asked = id != null ? Collections.singletonList(id) : batch.ids;
                    tell(() -> { for (String s : asked) listener.onLookup(s, null); });
                }
            } catch (IOException | JSONException | RuntimeException e) {
                Log.w("FlightFrame", "feed: " + e);
                limited = e instanceof Net.Saving;
            }
            if (Net.waiting()) again(id, batch, station);
        }
    }

    /** Refused: asked first thing after the wait, unless something else was asked for meanwhile. */
    private void again(String id, Batch batch, double[] station) {
        synchronized (lock) {
            if (station != null) { nextStation = 0; stationAt = Math.max(0, stationAt - 1); }
            else if (batch != null) { nextWatch = 0; watchAt = Math.max(0, watchAt - 1); }
            else if (id != null) nextFollow = 0;
            else nextNearby = 0;
        }
    }

    /** id: as for follow(). */
    private static boolean has(List<Plane> planes, String id) {
        String name = id.substring(2);
        for (Plane p : planes) if (id.startsWith("h:") ? name.equals(p.hex) : !p.reg.isEmpty() && Prefs.sameTail(name, p.reg)) return true;
        return false;
    }

    private void sweep(double[] at) {
        try {
            final List<Plane> found = parse(Net.sweep(at[0], at[1]), keep, Keep.OLD);  // Not asked again for a while.
            sweepRest = 0;
            tell(() -> listener.onNearby(found));
        } catch (IOException | JSONException | RuntimeException e) {
            sweepRest = Math.min(300000, Math.max(20000, sweepRest * 2));
            Log.i("FlightFrame", "sweep: " + e.getMessage() + ", waiting " + sweepRest / 1000 + " s");
            synchronized (lock) { nextSweep = SystemClock.elapsedRealtime() + sweepRest; askedAt.remove(at[0] + "," + at[1]); }
        } finally {
            synchronized (lock) { sweeping = false; }
        }
    }

    /** keep: leaves out those it has no use for, beyond so many screens from the map; null takes all. */
    static List<Plane> parse(String json, Keep keep, double beyond) throws JSONException {
        long now = SystemClock.elapsedRealtime();
        JSONArray a = new JSONObject(json).optJSONArray("ac");
        List<Plane> out = new ArrayList<>();
        for (int i = 0; a != null && i < a.length(); i++) {
            Plane p = Plane.parse(a.getJSONObject(i), now);
            if (p != null && (keep == null || keep.wants(p, beyond))) out.add(p);
        }
        return out;
    }

    /** The path flown so far. The full file can lag a few minutes, so the recent one is added on the end. */
    void track(final String hex) {
        if (!hex.matches("[0-9a-f]{6}") || !loading.add(hex)) return;
        ask(paths, () -> { try { path(hex); } finally { loading.remove(hex); } });
    }

    private void path(String hex) {
        Track t = new Track(hex);
        for (String kind : new String[] {"full", "recent"}) {
            try {
                t.read(Net.trace("https://globe.adsb.fi/data/traces/" + hex.substring(4) + "/trace_" + kind + "_" + hex + ".json", () -> !closed && chosen.contains(hex)));
            } catch (IOException | JSONException | RuntimeException e) {
                Log.w("FlightFrame", "track " + kind + ": " + e);
            }
        }
        if (t.fixes.size() > 1) tell(() -> listener.onTrack(t));
    }

    void airports(final android.content.res.AssetManager assets) {
        ask(extras, () -> {
            try (java.io.InputStream in = assets.open("airports.txt")) {
                final Airports a = new Airports(in);
                tell(() -> listener.onAirports(a));
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                Log.w("FlightFrame", "airports: " + e);  // The card then leaves the route out.
            }
        });
    }

    /**
     * The whole route list, 4.5 MB, is fetched once a week and kept, so a busy airport doesn't mean asking about
     * hundreds of flights one by one. Only the lines that name these airports are held in memory.
     */
    void routes(final List<String> codes) {
        ask(lists, () -> {
            java.io.File file = new java.io.File(folder, "routes.csv.gz");
            if (!file.exists() || System.currentTimeMillis() - file.lastModified() > 7 * 86400000L) {
                java.io.File part = new java.io.File(folder, "routes.part");
                try {
                    byte[] all = Net.get("https://vrs-standing-data.adsb.lol/routes.csv.gz");
                    if (all.length < 500000) throw new IOException("route list too short");
                    try (java.io.FileOutputStream out = new java.io.FileOutputStream(part)) { out.write(all); }
                    if (!part.renameTo(file)) throw new IOException("route list not saved");
                } catch (IOException | RuntimeException | OutOfMemoryError e) {
                    Log.w("FlightFrame", "route list: " + e);  // An old one still serves.
                }
            }
            if (!file.exists()) return;
            try (java.io.InputStream in = new java.util.zip.GZIPInputStream(new java.io.FileInputStream(file), 65536)) {
                final List<java.util.Map<String, String[]>> found = Routes.naming(in, codes);
                tell(() -> { for (int i = 0; i < codes.size(); i++) listener.onRoutes(codes.get(i), found.get(i)); });
            } catch (IOException | RuntimeException e) {
                Log.w("FlightFrame", "route list: " + e);
                file.delete();  // Damaged: fetched again next time.
            }
        });
    }

    /** What the route table says about a flight number. Often out of date: Route decides whether to believe it. */
    void table(final String callsign) {
        ask(quick, () -> {
            try {
                String codes = new JSONObject(Net.text("https://vrs-standing-data.adsb.lol/routes/" + callsign.substring(0, 2) + "/" + callsign + ".json")).optString("airport_codes");
                final String[] list = codes.isEmpty() || codes.equals("unknown") ? new String[0] : codes.split("-");
                tell(() -> listener.onTable(callsign, list));
            } catch (Net.HttpError e) {
                if (e.code == 404) tell(() -> listener.onTable(callsign, new String[0]));
            } catch (IOException | JSONException e) {
                Log.i("FlightFrame", "route " + callsign + ": " + e.getMessage());
            }
        });
    }

    /** Airline name for a callsign. The routes from this source are nearly always wrong, so they are not used. */
    void airline(final String callsign) {
        if (!callsign.matches("[A-Z]{3}[0-9][A-Z0-9]{0,4}")) return;
        ask(extras, () -> {
            try {
                JSONObject r = new JSONObject(Net.text("https://api.adsbdb.com/v0/callsign/" + URLEncoder.encode(callsign, "UTF-8")));
                JSONObject route = r.getJSONObject("response").getJSONObject("flightroute");
                JSONObject airline = route.optJSONObject("airline");
                String name = airline == null ? "" : airline.optString("name");
                if (!name.isEmpty()) tell(() -> listener.onAirline(callsign, name));
            } catch (IOException | JSONException e) {
                Log.i("FlightFrame", "airline " + callsign + ": " + e.getMessage());
            }
        });
    }
}
