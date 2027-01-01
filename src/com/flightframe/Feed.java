package com.flightframe;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.JsonReader;
import android.util.JsonToken;
import android.util.Log;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONException;
import org.json.JSONObject;

/** Asks for aircraft positions. One thread, one question at a time, and another for the circles of a wide view. Answers arrive on the main thread. */
final class Feed {
    interface Listener {
        void onNearby(List<Plane> planes);
        /** Every aircraft anywhere that sends this emergency code. True when one is to be looked at again soon. */
        boolean onDistress(String code, List<Plane> planes);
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

    private static final long SLOW_MS = 20000;  // Well within the time that aircraft stay without news.
    private static final long FAR_MS = 16000;  // As often as an airport, so that landings there aren't noticed later.
    private static final long NEARBY_MS = 8000, FOLLOW_MS = 8000, WATCH_MS = 20000, SWEEP_MS = 2500, CIRCLE_MS = 60000, EMPTY_MS = 3 * 60000, STATION_MS = 16000;  // An aircraft moves on for 75 seconds without news.
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService paths = Executors.newFixedThreadPool(2, Easel.beside("asking"));  // These can take long, and the followed and the tapped aircraft may both need one.
    private final java.util.Set<String> loading = java.util.Collections.synchronizedSet(new java.util.HashSet<String>());
    volatile String chosen = "";  // Addresses of the aircraft whose paths are of use.
    private final ExecutorService extras = Executors.newSingleThreadExecutor(Easel.beside("asking")), lists = Executors.newSingleThreadExecutor(Easel.beside("asking"));
    private final ExecutorService quick = Executors.newSingleThreadExecutor(Easel.beside("asking"));  // Small questions, which shouldn't wait for a long path to load.
    private final ExecutorService tables = Executors.newSingleThreadExecutor(Easel.beside("asking")), reports = Executors.newSingleThreadExecutor(Easel.beside("asking"));  // Each asks another service: one that hangs holds up only its own.
    private final ExecutorService ships = Executors.newSingleThreadExecutor(Easel.beside("asking"));  // Also works out their ways.
    private final ExecutorService trains = Executors.newSingleThreadExecutor(Easel.beside("asking"));  // Likewise, and reads the tracks. No thread is made before the first question.
    private final ExecutorService sweeps = Executors.newSingleThreadExecutor(Easel.beside("asking"));  // Circles of a wide view: large, and never worth waiting for.
    java.io.File folder;  // Where the route list is kept.
    // Those on the map come and go within 75 seconds, a watched one counts as gone after 120.
    private static final long VIEW_SPARE_MS = 50000, FOLLOW_SPARE_MS = 60000, WATCH_SPARE_MS = 100000;
    private final Question view = new Question(NEARBY_MS, VIEW_SPARE_MS, SystemClock.elapsedRealtime());
    private Question follow;
    private List<Question> watch = Collections.emptyList(), stations = Collections.emptyList();  // Airports being watched.
    // Emergency codes, asked for one by one: adsb.fi takes no list of them. Never at the cost of adsb.lol's few requests.
    private static final long GENERAL_MS = 2 * 60000, OTHER_MS = 6 * 60000, CONFIRM_MS = 40000;
    private List<Question> codes = Collections.emptyList();
    private final Object lock = new Object();
    private double lat, lon, radiusNm;
    private boolean ready, paused, off;  // off: aircraft are switched off. What others ask through here goes on.
    private volatile boolean slow;
    private volatile boolean closed;
    private boolean followInView;  // The last answer about the view had the followed aircraft in it.
    private static final long QUICK_MS = 2500, LESS_QUICK_MS = 4000;  // Between two answers about places the map is moved to.
    private double hurried;  // How often that was lately; it halves in 20 seconds.
    private long movedAt, nearbyAt = -1;  // When the view last moved, and when and where aircraft were last asked for.
    private double askedLat, askedLon, askedNm;
    // The map is wide behind a followed aircraft in cruise. What is close to it is asked for as often as ever, all the
    // rest only now and then: over Atlanta the whole view is 1,100 aircraft and 150 KB, those close by 10 KB.
    volatile boolean lean;
    private static final double CLOSE_NM = 50;
    private static final long REST_MS = 30000;  // Aircraft stay for 75 seconds without news, so one answer may fail.
    private long wholeAt = -1;  // When the whole view was last answered, and where that was.
    private double wholeLat, wholeLon, wholeNm;
    volatile long lastOk;
    volatile boolean limited;  // The services have had enough requests for now.
    volatile boolean touring;  // The map only visits, all day long: then adsb.lol isn't asked for more around it.
    volatile boolean lost;  // The followed aircraft hasn't been heard for a while.
    volatile Keep keep;  // What to take from an answer about a place; null takes all.

    // Wide views: circles still to ask about, nearest the middle first, and the worldwide picture.
    private List<double[]> circles = Collections.emptyList();
    private final java.util.Map<String, Long> askedAt = new java.util.HashMap<>();
    private final java.util.Set<String> empty = new java.util.HashSet<>();  // Circles without any aircraft, mostly over the sea. Under the lock.
    private long nextSweep, sweepRest, nextSky, skyRest;
    private boolean world, skyBusy, sweeping;
    volatile long skyAt = -1;

    // Outside the lower 48 states adsb.lol sees some aircraft that adsb.fi doesn't. It is asked now and then as well,
    // often enough that those stay on the map in between.
    private static final long MORE_MS = 60000, MORE_ELSEWHERE_MS = 5000, DRY_MS = 10 * 60000;
    private static final double DRY_NM = 60;
    private static final long REST_THERE_MS = 3000;  // Not for a place that the map only passes.
    private long moreAt = -1;
    private double moreLat, moreLon, moreNm;
    private boolean moreBusy;
    private final List<double[]> dry = new ArrayList<>();  // Where it had nothing to add: {lat, lon, nm, until}.
    private volatile java.util.Set<String> near;  // Addresses in adsb.fi's last answer about the view; null when it gave none.

    // adsb.fi loses some aircraft for minutes that adsb.lol still hears, also over the lower 48 states: on 30 December 2026
    // UAL1579 for five minutes over the Four Corners. So adsb.lol is asked about a followed or watched one that goes quiet.
    volatile String quiet = "";  // Their addresses, with commas in between.
    private static final long SECOND_REST_MS = 30000, SECOND_MOST_MS = 3 * 60000;
    private String secondOf = "";
    private long secondNext, secondAgain, secondRest;  // Not before; not before for the same ones; and how long that was.
    private boolean secondBusy;

    Feed(Listener listener) {
        this.listener = listener;
        Thread t = Easel.beside("feed").newThread(this::run);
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
                view.at(Math.max(nearbyAt + (hurried > 3 ? LESS_QUICK_MS : QUICK_MS), Math.min(nearbyAt + NEARBY_MS, movedAt + 700)));
                view.hurry(now);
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
            if (!world || paused || off || closed || skyBusy || now < nextSky) return;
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
        if (!ready || moreBusy || touring || world || !circles.isEmpty() || now - movedAt < REST_THERE_MS || nearbyAt < movedAt || near == null || Net.onBackup() || Net.busy()) return false;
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

    /** Whether to ask adsb.lol about those that have gone quiet. */
    private boolean wantsSecond(long now) {
        String q = quiet;
        if (q.isEmpty()) { secondOf = ""; return false; }
        return !secondBusy && now >= secondNext && (now >= secondAgain || !secondOf.contains(q)) && !Net.onBackup();
    }

    private void second(String hexes) {
        boolean heard = false;
        try {
            final List<Plane> fresh = new ArrayList<>();
            long now = SystemClock.elapsedRealtime();
            for (Plane p : parse(Net.second(hexes), null, 0)) if (p.age(now) < SECOND_REST_MS) fresh.add(p);
            heard = !fresh.isEmpty();
            Log.i("FlightFrame", "adsb.lol hears " + fresh.size() + " of " + hexes + ", " + Net.lolLeft + " requests left");
            if (heard) tell(() -> listener.onNearby(fresh));
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
            Log.i("FlightFrame", "adsb.lol about " + hexes + ": " + e);
        } finally {
            synchronized (lock) {
                long now = SystemClock.elapsedRealtime();
                secondBusy = false;
                secondRest = heard || !secondOf.equals(hexes) ? SECOND_REST_MS : Math.min(SECOND_MOST_MS, secondRest * 2);
                secondOf = hexes;
                secondNext = now + Net.secondGap();
                secondAgain = now + secondRest;
            }
        }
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
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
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
            if (at == null || now - at > (empty.contains(c[0] + "," + c[1]) ? EMPTY_MS : CIRCLE_MS)) return c;
        }
        return null;
    }

    /** id is "r:N123AB" (registration) or "h:a1b2c3" (transponder address), or null. */
    void follow(String id) {
        synchronized (lock) {
            long now = SystemClock.elapsedRealtime();
            follow = id == null ? null : new Question(FOLLOW_MS, FOLLOW_SPARE_MS, now);
            if (id != null) { follow.id = id; follow.at(now + FOLLOW_MS / 2); }
            followInView = lost = false;
            lock.notifyAll();
        }
    }

    /** ids are "r:N123AB", or "c:AAL123 ENY123" for a flight that uses one of those callsigns. */
    void watch(List<String> ids) {
        List<Question> all = new ArrayList<>();
        for (Batch b : Batch.of(ids)) {
            Question q = new Question(WATCH_MS, WATCH_SPARE_MS, SystemClock.elapsedRealtime());
            q.batch = b;
            all.add(q);
        }
        synchronized (lock) { watch = all; lock.notifyAll(); }
    }

    /** Circles around these places, {lat, lon, nm}. Airports of one city share one, as long as it holds less than two of their own would. */
    static List<double[]> together(List<double[]> places, double reach) {
        List<double[]> out = new ArrayList<>();
        List<List<double[]>> groups = new ArrayList<>();
        for (double[] at : places) {
            boolean in = false;
            for (int i = 0; i < out.size() && !in; i++) {
                List<double[]> all = new ArrayList<>(groups.get(i));
                all.add(at);
                double south = 90, north = -90, west = 180, east = -180, nm = 0;
                for (double[] a : all) { south = Math.min(south, a[0]); north = Math.max(north, a[0]); west = Math.min(west, a[1]); east = Math.max(east, a[1]); }
                double lat = (south + north) / 2, lon = (west + east) / 2;
                for (double[] a : all) nm = Math.max(nm, Geo.km(lat, lon, a[0], a[1]) / 1.852 + reach);
                if (nm > reach * 1.35) continue;
                groups.set(i, all);
                out.set(i, new double[] {lat, lon, nm});
                in = true;
            }
            if (in) continue;
            groups.add(Collections.singletonList(at));
            out.add(new double[] {at[0], at[1], reach});
        }
        return out;
    }

    /** How large a circle around the view would have to be to hold that of an airport as well. */
    private double reach(Question q) { return Geo.km(lat, lon, q.station[0], q.station[1]) / 1.852 + q.station[2]; }

    private double base() { return lean ? Math.min(CLOSE_NM, radiusNm) : radiusNm; }

    /** Whether the question about the view takes this airport along now and then. Not when that would bring much more than a question of its own. */
    private boolean along(Question q) {
        double nm = reach(q), base = base();
        return ready && nm <= 250 && nm * nm <= base * base + 1.5 * q.station[2] * q.station[2];
    }

    void stations(List<double[]> places) {
        List<Question> all = new ArrayList<>();
        for (double[] at : together(places, Board.REACH_KM / 1.852)) {
            Question q = new Question(Math.max(STATION_MS, 4000 * places.size()), 0, SystemClock.elapsedRealtime());  // The map comes first: adsb.lol isn't asked.
            q.station = at;
            all.add(q);
        }
        synchronized (lock) { stations = all; lock.notifyAll(); }
    }

    /** Whether to look out for emergency codes, wherever they are sent. */
    void distress(boolean on) {
        synchronized (lock) {
            if (on != codes.isEmpty()) return;
            List<Question> all = new ArrayList<>();
            if (on) for (String code : Distress.CODES) {
                Question q = new Question(code.equals(Distress.GENERAL) ? GENERAL_MS : OTHER_MS, 0, SystemClock.elapsedRealtime());
                q.code = code;
                q.at(SystemClock.elapsedRealtime() + 10000 + (int) (Math.random() * 20000));  // The map comes first.
                all.add(q);
            }
            codes = all;
        }
    }

    /** Everything that may be asked now. Those that another answer covers are left out. */
    private List<Question> open(long now) {
        List<Question> all = new ArrayList<>();
        if (ready) all.add(view);
        boolean listed = false;  // One that has gone quiet and is watched is asked about with the others on the list. In the view it is found as soon as ever.
        if (follow != null && lost) for (Question q : watch) listed |= q.batch.ids.contains(follow.id) && !q.inView;
        if (follow != null) if (followInView || listed) follow.answered(now); else all.add(follow);
        for (Question q : watch) if (q.inView) q.answered(now); else if (follow == null || !q.batch.only(follow.id) || listed) all.add(q);
        for (Question q : stations) if (!ready || reach(q) > base() && !along(q)) all.add(q);
        if (!Net.onBackup()) all.addAll(codes);
        return all;
    }

    void setPaused(boolean value) {
        synchronized (lock) { paused = value; lock.notifyAll(); }
    }

    /** Whether to ask for aircraft at all. Back on, the first question is about the view. */
    void aircraft(boolean on) {
        synchronized (lock) {
            if (on != off) return;
            off = !on;
            circles = Collections.emptyList();
            if (on) { lastOk = 0; limited = false; view.at(SystemClock.elapsedRealtime()); }
            lock.notifyAll();
        }
    }

    /** While the screen is dim and nobody is there, everything is asked less often. Back to normal at once. */
    void setSlow(boolean value) {
        if (value == slow) return;
        synchronized (lock) {
            slow = value;
            if (value) return;
            long now = SystemClock.elapsedRealtime();
            view.at(Math.max(now, nearbyAt + 2500));
            lock.notifyAll();
        }
    }

    /** For small questions of others, to FreeFlightMap. */
    void ask(Runnable r) { ask(quick, r); }
    void askWeather(Runnable r) { ask(reports, r); }
    void askShips(Runnable r) { ask(ships, r); }
    void askTrains(Runnable r) { ask(trains, r); }

    void close() {
        synchronized (lock) { closed = true; lock.notifyAll(); }
        extras.shutdownNow();
        sweeps.shutdownNow();
        paths.shutdownNow();
        lists.shutdownNow();
        quick.shutdownNow();
        tables.shutdownNow();
        reports.shutdownNow();
        ships.shutdownNow();
        trains.shutdownNow();
    }

    /** Answers can come in after the map has closed: then nobody waits for them, and nothing more is asked. */
    private void tell(Runnable r) { main.post(() -> { if (!closed) r.run(); }); }

    private void ask(ExecutorService worker, Runnable r) { if (!closed) worker.execute(r); }

    private void run() {
        while (true) {
            Question q = null;
            double[] circle = null;
            boolean more = false, spare = false, close = false;
            List<Question> along = new ArrayList<>();  // Airports that the question about the view takes along.
            String second = null;
            double qLat, qLon, qRadius, qAll;
            synchronized (lock) {
                while (true) {
                    if (closed) return;
                    long now = SystemClock.elapsedRealtime();
                    boolean paused = this.paused || off;
                    boolean waiting = Net.waiting(), stuck = Net.stuck();
                    if (stuck) limited = true;
                    if (!paused && !stuck) {
                        List<Question> open = open(now);
                        spare = waiting;
                        q = !waiting ? Question.next(open, now) : Net.backupReady() ? Question.spare(open, now) : null;
                        if (q != null) {
                            long wait = Net.TURNS.apart(q.every);
                            // Far out an aircraft crosses a pixel or two in that time, and the answers are the largest there are.
                            boolean far = q == view && !lean && radiusNm >= 250 && chosen.trim().isEmpty();
                            if (far) wait = Math.max(wait, Net.TURNS.apart(FAR_MS));
                            if (slow || q == follow && lost) wait = Math.max(wait, SLOW_MS);
                            if (spare) q.askedSpare(now, wait); else q.asked(now, wait);
                            if (q == view) {
                                hurried *= Math.pow(0.5, (now - nearbyAt) / 20000.0);
                                if (nearbyAt >= 0 && now - nearbyAt < 6000) hurried++;
                                for (Question s : stations) if (reach(s) > base() && along(s) && s.dueBy(now + 3000)) { s.asked(now, Net.TURNS.apart(s.every)); along.add(s); }
                                nearbyAt = now; askedLat = lat; askedLon = lon; askedNm = radiusNm;
                            }
                            break;
                        }
                    }
                    if (!paused && !waiting && !sweeping && now >= nextSweep && now - movedAt > 700 && (circle = nextCircle(now)) != null) {
                        nextSweep = now + Net.TURNS.apart(SWEEP_MS);
                        sweeping = true;
                        if (askedAt.size() > 300) { askedAt.clear(); empty.clear(); }
                        askedAt.put(circle[0] + "," + circle[1], now);
                        break;
                    }
                    if (!paused && wantsSecond(now)) { secondBusy = true; second = quiet; break; }
                    if (!paused && (more = wantsMore(now))) {
                        moreBusy = true;
                        moreAt = now; moreLat = lat; moreLon = lon; moreNm = radiusNm;
                        break;
                    }
                    try { lock.wait(250); } catch (InterruptedException e) { return; }
                }
                qLat = q != null && q.station != null ? q.station[0] : lat;
                qLon = q != null && q.station != null ? q.station[1] : lon;
                close = q == view && lean && wholeAt >= 0 && SystemClock.elapsedRealtime() - wholeAt < REST_MS && !far(lat, lon, radiusNm, wholeLat, wholeLon, wholeNm, 0.3);
                qRadius = q != null && q.station != null ? q.station[2] : close ? Math.min(CLOSE_NM, radiusNm) : radiusNm;
                qAll = qRadius;
                for (Question s : along) qAll = Math.max(qAll, Math.min(250, Math.ceil(reach(s))));
            }
            if (second != null) {
                final String hexes = second;
                ask(sweeps, () -> second(hexes));
                continue;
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
            if (q.code != null) { distress(q); continue; }
            boolean answered = false;
            try {
                String path = q.batch != null ? q.batch.path : q.id != null ? (q.id.startsWith("r:") ? "registration/" : "hex/") + q.id.substring(2) : place(qLat, qLon, qAll);
                byte[] said = spare ? Net.backup(path) : Net.aircraft(path);
                if (q.batch != null) {
                    final java.util.Map<String, List<Plane>> found = q.batch.sort(parse(said, null, 0));
                    tell(() -> {
                        for (java.util.Map.Entry<String, List<Plane>> e : found.entrySet()) {
                            if (e.getValue().isEmpty()) listener.onLookup(e.getKey(), null);
                            for (Plane p : e.getValue()) listener.onLookup(e.getKey(), p);  // Several airlines may use the same flight number.
                        }
                    });
                } else if (q.id != null) {
                    final List<Plane> found = parse(said, null, 0);
                    final String asked = q.id;
                    tell(() -> {
                        if (found.isEmpty()) listener.onLookup(asked, null);
                        for (Plane p : found) listener.onLookup(asked, p);
                    });
                } else {
                    final List<Plane> found = parse(said, keep, Keep.NEW);
                    if (q == view) {
                        if (!close) near = Net.onBackup() ? null : addresses(found);
                        synchronized (lock) {
                            if (!close) { wholeAt = SystemClock.elapsedRealtime(); wholeLat = qLat; wholeLon = qLon; wholeNm = qRadius; }
                            followInView = follow != null && has(found, follow.id);
                            for (Question w : watch) w.inView = w.batch.allIn(found);
                        }
                    }
                    tell(() -> listener.onNearby(found));
                }
                answered = true;
                lastOk = SystemClock.elapsedRealtime();
                limited = false;
            } catch (Net.HttpError e) {
                Log.w("FlightFrame", "feed: " + e.getMessage());
                limited = Net.waiting() ? Net.TURNS.refusals() >= 3 : e.code == 429;
                if (e.code == 404 && (q.id != null || q.batch != null)) {
                    answered = true;
                    final List<String> asked = q.id != null ? Collections.singletonList(q.id) : q.batch.ids;
                    tell(() -> { for (String s : asked) listener.onLookup(s, null); });
                }
            } catch (IOException | RuntimeException | OutOfMemoryError e) {  // Short of memory: the next answer may fit again.
                Log.w("FlightFrame", "feed: " + e);
                limited = e instanceof Net.Saving;
            }
            synchronized (lock) {
                for (Question s : along) if (answered) s.answered(SystemClock.elapsedRealtime()); else s.refused();
                if (!answered && q == view) for (Question w : watch) w.inView = false;
                if (answered) q.answered(SystemClock.elapsedRealtime()); else if (!spare && (Net.waiting() || Net.stuck())) q.refused();
            }
        }
    }

    /** Asks for one emergency code. Whatever goes wrong with that, the map's own questions go on as before. */
    private void distress(final Question q) {
        try {
            final List<Plane> found = parse(Net.sending(q.code), null, 0);
            synchronized (lock) { q.answered(SystemClock.elapsedRealtime()); }
            tell(() -> {
                if (!listener.onDistress(q.code, found)) return;
                synchronized (lock) { q.confirm(SystemClock.elapsedRealtime(), CONFIRM_MS); }
            });
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
            Log.w("FlightFrame", "code " + q.code + ": " + e);
            long now = SystemClock.elapsedRealtime();
            boolean enough = e instanceof Net.HttpError && ((Net.HttpError) e).code == 429;
            synchronized (lock) { if (enough) q.putOff(now); else q.gaveUp(now, q.code.equals(Distress.GENERAL) ? 10 * 60000 : 60 * 60000); }
        }
    }

    interface Found {
        /** listed: every aircraft of the types asked for, or null without that answer. now: those worth a visit, as they fly now; null when nothing could be asked. */
        void on(List<Plane> listed, List<Plane> now);
    }

    /**
     * Looks all over the world for aircraft that the tour can go to. Only adsb.lol knows who flies a type, so it is asked
     * for that now and then; adsb.fi, which the map goes by, then says where some of them are, and which special paints fly.
     * known: what adsb.lol said last, or null to ask it again.
     */
    void tour(final java.util.Set<String> types, final List<Plane> known, final List<String> tails, final java.util.Set<String> seen, final Found then) {
        ask(sweeps, () -> {
            List<Plane> listed = null, now = null;
            if (!Net.waiting() && !Net.onBackup()) {
                if (known == null) {
                    listed = aside(true, "type/" + android.text.TextUtils.join(",", types));
                    if (listed == null) listed = aside(false, "mil");  // At least the military ones.
                }
                List<Plane> from = listed != null ? listed : known;
                String some = from == null ? "" : Tour.some(from, types, seen);
                for (String path : new String[] {some.isEmpty() ? "" : "hex/" + some, tails.isEmpty() ? "" : "registration/" + android.text.TextUtils.join(",", tails)}) {
                    List<Plane> got = path.isEmpty() || Net.waiting() ? null : aside(false, path);
                    if (got == null) continue;
                    if (now == null) now = new ArrayList<>();
                    now.addAll(got);
                }
            }
            final List<Plane> all = listed, flying = now;
            tell(() -> then.on(all, flying));
        });
    }

    /** Where these are, addresses with commas in between: one small request, for where the tour may go next. */
    void tour(final String hexes, final Found then) {
        ask(sweeps, () -> {
            List<Plane> now = null;
            if (!Net.waiting() && !Net.onBackup()) try {
                now = parse(Net.aside("hex/" + hexes), null, 0);
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                Log.i("FlightFrame", "tour: " + e);
                if (e instanceof Net.HttpError && ((Net.HttpError) e).code == 404) now = new ArrayList<>();  // None of them is up.
            }
            final List<Plane> flying = now;
            tell(() -> then.on(null, flying));
        });
    }

    private static List<Plane> aside(boolean lol, String path) {
        try {
            return parse(lol ? Net.more(path) : Net.aside(path), null, 0);
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
            Log.i("FlightFrame", "tour: " + e);
            return null;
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
            byte[] raw = Net.sweep(at[0], at[1]);
            final List<Plane> found = parse(raw, keep, Keep.OLD);  // Not asked again for a while.
            sweepRest = 0;
            boolean none = found.isEmpty() && parse(raw, null, 0).isEmpty();  // Not only none that the map has use for.
            synchronized (lock) { if (none) empty.add(at[0] + "," + at[1]); else empty.remove(at[0] + "," + at[1]); }
            tell(() -> listener.onNearby(found));
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
            sweepRest = Math.min(300000, Math.max(20000, sweepRest * 2));
            Log.i("FlightFrame", "sweep: " + e.getMessage() + ", waiting " + sweepRest / 1000 + " s");
            synchronized (lock) { nextSweep = SystemClock.elapsedRealtime() + sweepRest; askedAt.remove(at[0] + "," + at[1]); }
        } finally {
            synchronized (lock) { sweeping = false; }
        }
    }

    /** keep: leaves out those it has no use for, beyond so many screens from the map; null takes all. */
    static List<Plane> parse(byte[] json, Keep keep, double beyond) throws IOException {
        long now = SystemClock.elapsedRealtime();
        List<Plane> out = new ArrayList<>();
        // One aircraft at a time: around a busy airport the whole answer as objects takes 5 MB, every few seconds.
        try (JsonReader in = new JsonReader(new InputStreamReader(new ByteArrayInputStream(json), "UTF-8"))) {
            in.beginObject();
            while (in.hasNext()) {
                if (!in.nextName().equals("ac") || in.peek() != JsonToken.BEGIN_ARRAY) { in.skipValue(); continue; }
                in.beginArray();
                while (in.hasNext()) {
                    if (in.peek() != JsonToken.BEGIN_OBJECT) { in.skipValue(); continue; }
                    Plane p = Plane.read(in, now);
                    if (p != null && (keep == null || keep.wants(p, beyond))) out.add(p);
                }
                in.endArray();
            }
            in.endObject();
        }
        return out;
    }

    private volatile Airports airports;

    /** The path flown so far. The full file can lag a few minutes, so the recent one is added on the end. */
    void track(final String hex) {
        if (!hex.matches("[0-9a-f]{6}") || !loading.add(hex)) return;
        ask(paths, () -> { try { path(hex); } finally { loading.remove(hex); } });
    }

    private void path(String hex) {
        Track t = new Track(hex);
        t.airports = airports;
        for (String kind : new String[] {"full", "recent"}) {
            try {
                t.read(Net.trace("https://globe.adsb.fi/data/traces/" + hex.substring(4) + "/trace_" + kind + "_" + hex + ".json", () -> !closed && chosen.contains(hex)));
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                Log.w("FlightFrame", "track " + kind + ": " + e);
            }
        }
        if (t.fixes.size() > 1) tell(() -> listener.onTrack(t));
    }

    void airports(final android.content.res.AssetManager assets) {
        ask(extras, () -> {
            try (java.io.InputStream in = assets.open("airports.txt")) {
                final Airports a = airports = new Airports(in);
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
            java.io.File file = routeList(folder);
            if (!file.exists()) return;
            try (java.io.InputStream in = new java.util.zip.GZIPInputStream(new java.io.FileInputStream(file), 65536)) {
                final List<java.util.Map<String, String[]>> found = Routes.naming(in, codes);
                tell(() -> { for (int i = 0; i < codes.size(); i++) listener.onRoutes(codes.get(i), found.get(i)); });
            } catch (IOException | RuntimeException e) {
                Log.w("FlightFrame", "route list: " + e);
                file.delete();  // Damaged: fetched again next time.
            } catch (OutOfMemoryError e) {
                Log.w("FlightFrame", "route list: " + e);
            }
        });
    }

    /** The saved route list, fetched first when there is none or it is a week old. It may still be missing. One at a time: the search asks too. */
    static synchronized java.io.File routeList(java.io.File folder) {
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
        return file;
    }

    /** What the route table says about a flight number. Often out of date: Route decides whether to believe it. */
    void table(final String callsign) {
        ask(tables, () -> {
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
                if (e instanceof Net.HttpError && ((Net.HttpError) e).code == 404) tell(() -> listener.onAirline(callsign, ""));  // Not asked again.
            }
        });
    }
}
