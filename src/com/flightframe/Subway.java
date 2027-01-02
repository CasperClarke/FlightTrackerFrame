package com.flightframe;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.util.Log;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * A city's subway, streetcars and local trains on the map, and the card of the train or station that is tapped. Part of MapView, in the same
 * units. Main thread only, but for the asking. What is followed is called M and the train's id, or M@ and the station's code. A station that
 * Amtrak has too keeps its name of Railway's, and its card has the trains of both.
 *
 * Which cities there are and how each is asked is in Transit. All trains come in one answer every half minute, and only while the map shows them; the
 * one on the card adds one every minute or two. Nothing is read, asked or kept while the map is elsewhere, and never of two cities at once: but for a station
 * somebody watches, whose city is asked once a minute for as long as its trains can be heard or are to be pointed out.
 */
final class Subway {
    private static final int TEXT = MapView.TEXT, SOFT = MapView.SOFT;
    private static final float GONE = MapView.GONE;
    private static final float FROM = 8.5f, STOPS = 11, NAMES = 12.5f, LABELS = 14.5f;  // Zooms from which on there are trains, stations, their names, and where each train goes.
    static final long MINUTE = 60000, EACH = 30000, DROWSY = 2 * MINUTE, FORGET = 3 * MINUTE, GAP = 6000, SILENT = 5 * MINUTE;
    private static final long FOLLOW_MS = 30 * MINUTE, STATION_MS = 20 * MINUTE, LOOK_MS = 5 * MINUTE;

    private final MapView m;
    private final Context context;
    private final Random random = new Random();  // Several frames in one house are not to ask in step.
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Transit from;                     // Whose trains these are. Null while the map shows no city that has any.
    private City city;
    private Metro metro;                      // How its cars look.
    private int metroOf = -1;                      // And from which livery file, by Livery.era.
    private boolean dressing;
    private final MetroScene scene;
    private List<City.Car> cars = Collections.emptyList();
    private final Map<String, City.Car> byId = new HashMap<>();
    private List<City.Due> dues = Collections.emptyList();
    private String duesOf = "";               // The trip or station they are of, as in wanted().
    private boolean loading, asking;
    private int round, version;               // round: answers to questions from before it was let go don't count.
    private long askAt, dueAt, restUntil, rest, seenAt, loadAt, tookAt, cardAt = -MINUTE;
    private String last = "";                 // What the one that is followed was called.
    private Object zone;

    Subway(Context context, MapView m) { this.context = context.getApplicationContext(); this.m = m; scene = new MetroScene(m.tracker.feed::askTrains, m.medium, () -> m.scene.invalidate()); permit = new Permit(this.context, m.prefs, this::cityChanged); }

    /** Whether and how this frame got Pittsburgh. */
    final Permit permit;
    private void cityChanged() {
        ears.remove(Transit.PITTSBURGH);
        if (from == Transit.PITTSBURGH) clear();
        m.railway.placesAgain();
        m.refresh();
    }

    static boolean mine(String id) { return id.startsWith("M"); }
    boolean on() { return m.prefs.metro && m.prefs.hasHome; }
    private City.Car car(String id) { return byId.get(id); }
    private City.Stop stop(String id) { return city == null || !id.startsWith("M@") || Transit.of(id) != from ? null : city.byId.get(id.substring(2 + from.tag.length())); }
    /** The station here that is at the same place as this one of Amtrak's, or null, also while no city is shown. */
    City.Stop beside(Rails.Station s) { return city == null || s == null || !inView() ? null : city.beside(s.lat, s.lon); }
    /** The station whose card is open, whoever it belongs to. */
    private City.Stop looked() { City.Stop s = stop(m.tracker.guest); return s != null ? s : beside(m.railway.station(m.tracker.guest)); }

    /** What the card needs to be asked for: T and a trip, S and a station, or "". */
    private String wanted() {
        City.Car c = car(m.tracker.guest);
        if (c != null) return c.trip.isEmpty() ? "" : "T" + c.trip;
        City.Stop s = looked();
        return s == null ? "" : "S" + s.code;
    }

    private double zoom() { return Math.log(m.scale() / Geo.TILE) / Math.log(2); }

    private Transit there() { return Transit.at(Geo.x(m.centerLon()), Geo.y(m.centerLat()), m.w / m.scale() / 2, m.h / m.scale() / 2); }

    // Asked for several times in every drawing, and the map stands still nearly all day.
    private int inViewOf = -1;
    private City inViewCity;
    private float inViewW, inViewH;
    private boolean inView;
    /** Whether any of it can be on the screen. Before the file was read, roughly. */
    private boolean inView() {
        if (inViewOf != m.view() || inViewCity != city || inViewW != m.w || inViewH != m.h) {
            inViewOf = m.view(); inViewCity = city; inViewW = m.w; inViewH = m.h;
            inView = look();
        }
        return inView;
    }

    private boolean look() {
        if (zoom() < FROM) return false;
        double wide = m.w / m.scale() / 2, high = m.h / m.scale() / 2, x = Geo.x(m.centerLon()), y = Geo.y(m.centerLat());
        if (city != null) return x + wide > city.west && x - wide < city.east && y + high > city.north && y - high < city.south;
        return there() != null;
    }

    /** Called for every drawing. */
    void tick(long now) {
        long real = SystemClock.elapsedRealtime();
        permit.tick(now, m::post);
        Transit want = on() && m.tracker.guest.startsWith("M@") ? Transit.of(m.tracker.guest) : null;  // The map goes to a station there, maybe from far away.
        if (want != null && !want.there) { m.tracker.guestOver("City trains are turned off there"); return; }
        if (want != null && from != null && from != want) clear();
        boolean seen = on() && (want != null || inView());
        if (real >= listenAt) { listenAt = real + 1000; listen(seen, real); }
        if (seen) seenAt = real;
        Transit there = from == null || want != null || zoom() < FROM ? null : there();
        if (!on() || !seen && (city != null || loading) && real - seenAt > FORGET || there != null && there != from) {  // Another city doesn't wait until this one is forgotten.
            if (city != null || loading) clear();
            if (mine(m.tracker.guest)) m.tracker.guestOver(on() ? "That train is out of sight" : "City trains are turned off");
            return;
        }
        if (seen && city == null && !loading && real >= loadAt) load(want != null ? want : there());
        if (city == null) { if (mine(m.tracker.guest) && !loading) m.tracker.guestOver("That train is out of sight"); return; }
        if (!dressing && m.tracker.livery != null && metroOf != m.tracker.livery.era) dress();
        if (seen) ask(wanted(), real);
        boolean silent = !cars.isEmpty() && real - tookAt > SILENT;
        if (silent) { cars = Collections.emptyList(); byId.clear(); version++; m.refresh(); }  // Else they would stand on the map for as long as the service or the Wi-Fi is down.
        City.Car looked = car(m.tracker.guest);
        if (!mine(m.tracker.guest)) return;
        long since = real - m.tracker.guestAt;
        City.Stop here = stop(m.tracker.guest);
        if (here != null) {
            if (since > STATION_MS && !m.tracker.resting() || since > LOOK_MS && real - m.tracker.touchedAt > LOOK_MS && m.tracker.watchedUp()) m.tracker.guestOver("Enough of the station");
            return;
        }
        if (looked == null) m.tracker.guestOver(silent ? "No word from " + from.name + "'s trains" : last.isEmpty() ? "That train isn't running" : last + " has finished its trip");
        else if (since > FOLLOW_MS || since > LOOK_MS && real - m.tracker.touchedAt > LOOK_MS && m.tracker.watchedUp()) m.tracker.guestOver("Enough of the " + name(looked));
        else last = name(looked);
    }

    // ------------------------------------------------------------ watched stations elsewhere

    /** A city that has a watched station and isn't on the map. */
    private static final class Ear { City city; boolean asking; long askAt, rest, at; List<City.Car> cars = Collections.emptyList(); }
    private final Map<Transit, Ear> ears = new HashMap<>();
    private long listenAt;

    /** Asks for the trains of such a city too, but only while somebody can learn of them, and half as often. */
    private void listen(boolean seen, long real) {
        Prefs p = m.prefs;
        boolean any = on() && !p.stations.isEmpty() && (p.metroAlerts || p.stationChimes && m.tracker.sounds != null && m.tracker.sounds.on());
        java.util.Set<Transit> all = any ? m.railway.news.cities(m.railway.rails()) : Collections.<Transit>emptySet();
        ears.keySet().retainAll(all);
        for (final Transit t : all) {
            if (seen && t == from) continue;  // took() brings them.
            Ear known = ears.get(t);
            if (known == null) ears.put(t, known = new Ear());
            final Ear e = known;
            if (e.asking || real < e.askAt || t == from && real < restUntil) continue;
            e.asking = true;
            e.askAt = real + 2 * (m.drowsy ? DROWSY : EACH) + random.nextInt(5000);
            m.tracker.feed.askTrains(() -> {
                List<City.Car> got = null;
                City c = e.city;
                long wait = 0;
                try {
                    if (c == null) try (InputStream in = t.open(context)) { c = new City(in, t.tag); }
                    got = t.cars(c);
                } catch (IOException | RuntimeException | OutOfMemoryError x) {
                    Log.i("FlightFrame", t.name + "'s trains: " + x);
                    wait = x instanceof Net.HttpError ? ((Net.HttpError) x).waitMs : UNHEARD;
                }
                final List<City.Car> found = got;
                final City read = c;
                final long told = wait;
                m.post(() -> {
                    e.asking = false;
                    e.city = read;
                    if (found == null) { e.rest = Math.min(told == UNHEARD ? 2 * MINUTE : 30 * MINUTE, Math.max(MINUTE, e.rest * 2)); e.askAt = SystemClock.elapsedRealtime() + Math.max(told, e.rest); return; }
                    e.rest = 0;
                    e.cars = found; e.at = SystemClock.elapsedRealtime();
                    version++;
                    if (ears.get(t) == e) heard(t, found);
                });
            });
        }
    }

    int version() { return version; }

    /** How many trains stand at a station, and how many come there next; null while nobody knows. */
    int[] busy(String id) {
        Transit t = Transit.of(id);
        Ear e = ears.get(t);
        List<City.Car> all = t == from && city != null && !cars.isEmpty() ? cars : e != null && e.at > 0 && SystemClock.elapsedRealtime() - e.at < SILENT ? e.cars : null;
        if (all == null) return null;
        String code = id.substring(2 + t.tag.length());
        int[] n = new int[2];
        for (City.Car c : all) if (c.stop != null && c.stop.code.equals(code)) n[c.stands ? 0 : 1]++;
        return n;
    }

    private void heard(Transit t, List<City.Car> all) {
        if (m.prefs.stations.isEmpty()) return;
        long now = System.currentTimeMillis();
        List<City.Car> fresh = new ArrayList<>();
        for (City.Car c : all) if (now - c.at < 5 * MINUTE || c.stands) fresh.add(c);
        m.railway.news.city(t, fresh, m.railway.rails(), now);
    }

    private void clear() {
        if (from != null) from.forget();
        from = null; zone = null;
        city = null; metro = null; cars = Collections.emptyList(); dues = Collections.emptyList();
        byId.clear(); spots.clear(); places.clear(); placedCity = null; placedView = -1;
        duesOf = "";
        loading = asking = dressing = false;
        metroOf = -1;
        askAt = dueAt = loadAt = 0;  // But not restUntil: a service that refused is left alone also after the map was elsewhere.
        round++; version++;
    }

    private void load(final Transit t) {
        if (t == null) return;
        loading = true;
        from = t;
        final int of = round;
        m.tracker.feed.askTrains(() -> {
            City got = null;
            try (InputStream in = t.open(context)) { got = new City(in, t.tag); } catch (IOException | RuntimeException e) { Log.w("FlightFrame", t.name, e); }
            final City c = got;
            m.post(() -> {
                if (of != round) return;
                loading = false;
                if (c == null) loadAt = SystemClock.elapsedRealtime() + 10 * MINUTE;
                city = c;
            });
        });
    }

    /** How the cars look. Again when a newer livery file came in the night: a frame may show one city all day, for months. */
    private void dress() {
        dressing = true;
        final int of = round, era = m.tracker.livery.era;
        m.tracker.feed.askTrains(() -> {
            Metro got = null;
            try { got = Metro.load(context); } catch (IOException | RuntimeException | OutOfMemoryError e) { Log.w("FlightFrame", "subway cars", e); }
            final Metro l = got;
            m.post(() -> {
                if (of != round) return;
                dressing = false;
                metroOf = era;
                if (l != null) { metro = l; version++; m.refresh(); }
            });
        });
    }

    /** One question at a time: all trains, or else what the card needs. */
    private void ask(final String what, long real) {
        if (asking || real < restUntil) return;
        final boolean whole = real >= askAt;
        if (!whole && (what.isEmpty() || real < dueAt && what.equals(duesOf))) return;
        if (!whole && !what.equals(duesOf) && real - cardAt < GAP && !from.holds()) return;  // Somebody taps one after the other.
        final City of = city;
        final Transit by = from;
        final int mine = round;
        asking = true;
        if (whole) askAt = real + (m.drowsy ? DROWSY : EACH) + random.nextInt(5000); else { dueAt = real + by.card; cardAt = real; }
        m.tracker.feed.askTrains(() -> {
            List<City.Car> all = null;
            List<City.Due> ahead = null;
            long wait = 0;
            try {
                if (whole) all = by.cars(of);
                else if (what.startsWith("T")) ahead = by.ahead(of, what.substring(1));
                else { City.Stop s = of.byId.get(what.substring(1)); ahead = s == null ? new ArrayList<City.Due>() : by.leaving(of, s); }
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                Log.i("FlightFrame", by.name + "'s trains: " + e);
                wait = e instanceof Net.HttpError ? ((Net.HttpError) e).waitMs : UNHEARD;
            }
            final List<City.Car> found = all;
            final List<City.Due> then = ahead;
            final long told = wait;
            m.post(() -> {
                if (mine != round) { if (found == null && then == null) refused(told); return; }
                asking = false;
                if (found == null && then == null) { refused(told); return; }
                rest = 0;
                if (found != null) { heard(by, found); took(found); } else { dues = then; duesOf = what; version++; }
                m.refresh();
            });
        });
    }

    private static final long UNHEARD = -1;  // Instead of how long to wait: it wasn't the service that said no, mostly the Wi-Fi is down.

    /** Longer each time, up to half an hour, and a random part of it. Up to two minutes when nobody answered: once the Wi-Fi is back the trains should be too. */
    private void refused(long told) {
        rest = Math.min(told == UNHEARD ? 2 * MINUTE : 30 * MINUTE, Math.max(MINUTE, rest * 2));
        restUntil = SystemClock.elapsedRealtime() + Math.max(told, rest / 2 + random.nextInt((int) (rest / 2)) + MINUTE / 2);
    }

    private void took(List<City.Car> found) {
        long now = System.currentTimeMillis();
        tookAt = SystemClock.elapsedRealtime();
        List<City.Car> out = new ArrayList<>();
        for (City.Car c : found) if (now - c.at < City.OLD) { c.on(byId.get(c.id), now); out.add(c); }
        City.Car looked = car(m.tracker.guest);
        if (looked != null) {  // One that is missing from a single answer isn't gone.
            boolean there = false;
            for (City.Car c : out) there |= c.id.equals(looked.id);
            if (!there && looked.missed++ < 2) out.add(looked);
        }
        cars = out;
        byId.clear();
        for (City.Car c : out) byId.put(c.id, c);
        version++;
    }

    // ------------------------------------------------------------ the map

    /** Where the map should be for the one that is followed, as in Railway. */
    double[] aim() {
        City.Car c = car(m.tracker.guest);
        City.Stop s = stop(m.tracker.guest);
        if (c == null && s == null) return null;
        double wx = c != null ? c.x : s.x, wy = c != null ? c.y : s.y;
        float zoom = c != null && c.route.kind == 'c' || s != null && !s.city ? 12.5f : 13.5f;
        boolean wide = m.w > m.h;
        double scale = Geo.TILE * Math.pow(2, zoom);
        return new double[] {wx - (wide ? 90 : 0) / scale, wy + (wide ? 10 : 150) / scale, zoom, wide ? -90 : 0, wide ? 10 : 150};
    }

    private final List<City.Car> spots = new ArrayList<>();  // The trains that were drawn, at sx and sy.

    /** A station on the screen. */
    private static final class Place {
        final City.Stop stop; final float x, y, half;  // half: of its name's width.
        boolean named;             // Railway writes its name: long-distance trains stop there too.
        final MapView.Word word = new MapView.Word();
        Place(City.Stop stop, float x, float y, float half) { this.stop = stop; this.x = x; this.y = y; this.half = half; }
    }
    // While the map stands still, which it does nearly all day, lines and stations stay as they were placed.
    private final List<Place> places = new ArrayList<>();
    private float[] line = new float[1024];       // For Canvas.drawLines, one piece after the other.
    private int[] ends = new int[64];             // Where each piece ends in it, and its color and width.
    private int pieces, placedView = -1;
    private City placedCity;
    private Rails placedRails;
    private Ground.Strip kept;                    // The lines as they were drawn.
    private float placedW, placedH;

    void draw(Canvas c) {
        spots.clear();
        if (city == null || !inView()) { placedView = -1; places.clear(); return; }
        double zoom = zoom();
        long now = System.currentTimeMillis();
        boolean keep = false;
        if (placedView != m.view() || placedCity != city || placedRails != m.railway.rails() || placedW != m.w || placedH != m.h) {
            placedView = m.view(); placedCity = city; placedRails = m.railway.rails(); placedW = m.w; placedH = m.h;
            placeLines(zoom);
            placeStations(zoom);
            kept = null;
        } else if (kept == null) keep = true;
        if (!Ground.again(c, kept)) {
            int mark = Ground.mark(c);
            paint.setStyle(Paint.Style.STROKE);
            for (int i = 0, n = 0; i < pieces; n = ends[3 * i++]) { paint.setColor(ends[3 * i + 1]); paint.setStrokeWidth(ends[3 * i + 2] / 100f); c.drawLines(line, n, ends[3 * i] - n, paint); }
            paint.setStyle(Paint.Style.FILL);
            if (keep) kept = Ground.strip(c, mark);
        }
        stations(c, zoom);
        City.Car looked = car(m.tracker.guest);
        kmPerPx = Geo.kmPerPx(m.centerLat(), zoom);
        for (City.Car one : cars) if (one != looked) car(c, one, zoom, now, false);
        if (looked != null) car(c, looked, zoom, now, true);
    }

    private void placeLines(double zoom) {
        double scale = m.scale(), x = Geo.x(m.centerLon()), y = Geo.y(m.centerLat()), wide = m.w / scale / 2, high = m.h / scale / 2;
        int n = 0;
        pieces = 0;
        for (City.Piece p : city.pieces) {
            if (x + wide < p.west || x - wide > p.east || y + high < p.north || y - high > p.south) continue;
            int from = n, last = p.x.length - 1;
            float ax = m.sx(p.x[0], p.y[0]), ay = m.sy(p.x[0], p.y[0]), thick = (zoom < 10 ? 1.8f : zoom < 12 ? 2.6f : 3.6f) * (p.thin ? 0.75f : 1), side = p.side * thick;
            float cx = GONE, cy = 0;                                  // Where the last segment ended, beside the track.
            for (int i = 1; i <= last; i++) {
                float bx = m.sx(p.x[i], p.y[i]), by = m.sy(p.x[i], p.y[i]);
                if (ax == GONE || bx == GONE) { ax = bx; ay = by; cx = GONE; continue; }
                if (i < last && Math.abs(bx - ax) + Math.abs(by - ay) < 4) continue;  // Nobody sees a bend that small.
                float long1 = (float) Math.sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay)), dx = long1 == 0 ? 0 : -(by - ay) / long1 * side, dy = long1 == 0 ? 0 : (bx - ax) / long1 * side;
                if (Math.max(ax, bx) > -12 && Math.min(ax, bx) < m.w + 12 && Math.max(ay, by) > -12 && Math.min(ay, by) < m.h + 12) {
                    if (n + 8 > line.length) line = java.util.Arrays.copyOf(line, 2 * line.length);
                    if (side != 0 && cx != GONE) { line[n++] = cx; line[n++] = cy; line[n++] = ax + dx; line[n++] = ay + dy; }  // Around the bend.
                    line[n++] = ax + dx; line[n++] = ay + dy; line[n++] = cx = bx + dx; line[n++] = cy = by + dy;
                } else cx = GONE;
                ax = bx; ay = by;
            }
            if (n == from) continue;
            if (3 * pieces + 3 > ends.length) ends = java.util.Arrays.copyOf(ends, 2 * ends.length);
            ends[3 * pieces] = n; ends[3 * pieces + 1] = p.color & 0xffffff | 0xb0000000; ends[3 * pieces++ + 2] = Math.round(thick * 100);
        }
    }

    private void placeStations(double zoom) {
        places.clear();
        if (zoom < STOPS) return;
        for (City.Stop s : city.stops) {
            float x = m.sx(s.x, s.y), y = m.sy(s.x, s.y);
            if (x == GONE || x < -10 || y < -10 || x > m.w + 10 || y > m.h + 10 || !s.city && zoom < STOPS + 0.5) continue;
            places.add(new Place(s, x, y, zoom < NAMES ? 0 : width(s.name) * 12.5f / 28 + 3));
        }
        if (zoom >= NAMES && placedRails != null) for (Rails.Station s : placedRails.stations) {
            City.Stop same = s.twin || m.far(s.x, s.y, 60) ? null : city.beside(s.lat, s.lon);
            if (same != null) for (Place p : places) if (p.stop == same) p.named = true;
        }
    }

    private void stations(Canvas c, double zoom) {
        City.Stop chosen = stop(m.tracker.guest);
        float r = zoom < NAMES ? 2.6f : 4;
        for (Place p : places) {
            float one = p.stop == chosen ? 7 : r;
            paint.setColor(0xff1b2422);
            c.drawCircle(p.x, p.y, one + 1.4f, paint);
            paint.setColor(0xffffffff);
            c.drawCircle(p.x, p.y, one, paint);
        }
    }

    /** Over the trains, and only where none is in the way: under them nobody could read a name. After Railway's, whose stations are the larger ones. */
    void names(Canvas c) {
        if (city == null || places.isEmpty() || zoom() < NAMES) return;
        for (Place p : places) {
            if (p.named) continue;
            if (!covered(p.x, p.y - 10, p.half)) label(c, p.word, p.stop.name, p.half, p.x, p.y - 10, 12.5f, 0.9f, false); else if (!covered(p.x, p.y + 21, p.half)) label(c, p.word, p.stop.name, p.half, p.x, p.y + 21, 12.5f, 0.9f, false);
        }
    }

    private float[] spotAt = new float[200];  // Sixty names and a hundred trains: 6,000 times in a drawing.
    private boolean covered(float x, float y, float half) {
        for (int i = 0; i < 2 * spots.size(); i += 2) if (Math.abs(spotAt[i + 1] - y + 4) < 12 && Math.abs(spotAt[i] - x) < half + 6) return true;
        return false;
    }

    private final Map<String, Float> widths = new HashMap<>();  // measureText is slow on Android 6.
    private float width(String s) {
        Float wide = widths.get(s);
        if (wide == null) { if (widths.size() > 400) widths.clear(); widths.put(s, wide = m.measure(s, 14, m.medium)); }
        return wide;
    }

    private void label(Canvas c, MapView.Word keep, String s, float half, float x, float y, float size, float shown, boolean must) {
        RectF r = new RectF(x - half, y - size + 2, x + half, y + 4);
        if (!must) for (RectF o : m.taken) if (RectF.intersects(o, r)) return;
        m.taken.add(r);
        m.word(c, keep, s, x, y, size, m.medium, TEXT, 0, shown, true);
    }

    /** A bar in its line's color with a light at its front: as long as it is, once that is long enough to see. To the right of the line, for those that come the other way. */
    private double kmPerPx;
    private void car(Canvas c, City.Car t, double zoom, long now, boolean chosen) {
        t.place(now);
        float x = m.sx(t.x, t.y), y = m.sy(t.x, t.y);
        if (x == GONE || x < -60 || y < -60 || x > m.w + 60 || y > m.h + 60) return;
        float big = zoom < 10 ? 0.6f : zoom < 12 ? 0.8f : 1;
        float real = (float) (t.route.metres() / 1000 / kmPerPx), half = Math.max(t.route.kind == 't' ? 4 : 6.5f, Math.min(60, real / 2)) * big, wide = 6.5f * big;
        double a = Math.toRadians(t.course);
        float fx = (float) Math.sin(a), fy = -(float) Math.cos(a), side = zoom < 11 ? 0 : 4;
        x -= fy * side; y += fx * side;
        paint.setStrokeCap(Paint.Cap.ROUND);
        bar(c, x, y, fx * half, fy * half, wide + (chosen ? 5 : 3), chosen ? 0xffffffff : 0xff1b2422);
        bar(c, x, y, fx * half, fy * half, wide, t.route.color);
        paint.setStrokeCap(Paint.Cap.BUTT);
        if (zoom >= 10) { paint.setColor(0xffffffff); c.drawCircle(x + fx * half, y + fy * half, wide * 0.3f, paint); }
        t.sx = x; t.sy = y;
        int n = 2 * spots.size();
        if (n == spotAt.length) spotAt = java.util.Arrays.copyOf(spotAt, 2 * n);
        spotAt[n] = x; spotAt[n + 1] = y;
        spots.add(t);
        if (chosen || zoom >= LABELS && !t.to.isEmpty()) {
            String s = to(t).isEmpty() ? t.route.name : "to " + to(t);
            float size = chosen ? 14 : 11.5f;
            label(c, chosen ? followed : t.word, s, width(s) * size / 28 + 3, x, y + wide + 16, size, chosen ? 1 : 0.8f, chosen);
        }
    }

    private final MapView.Word followed = new MapView.Word();  // Larger than the others.

    private void bar(Canvas c, float x, float y, float dx, float dy, float wide, int color) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(wide);
        paint.setColor(color);
        c.drawLine(x - dx, y - dy, x + dx, y + dy, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    /** The train or station at this place on the screen and nearer than so many pixels, or null. Trains go before stations. */
    String at(float tx, float ty, double near) {
        if (!on()) return null;
        String best = null;
        double to = Math.min(near, 30);
        for (City.Car t : spots) { double d = Math.hypot(t.sx - tx, t.sy - ty); if (d < to) { to = d; best = t.id; } }
        for (Place p : places) { double d = Math.hypot(p.x - tx, p.y - ty) + 8; if (d < to) { to = d; best = Transit.id(from, p.stop.code); } }
        return best;
    }

    // ------------------------------------------------------------ the card

    String credit() { return city == null || !inView() ? "" : from.credit; }

    /** Stands for what the card and the credits show. */
    long showing() {
        long k = credit().length();
        City.Car c = car(m.tracker.guest);
        if (c == null && looked() != null) return k * 31 + version * 7L + m.tracker.guest.hashCode() + duesOf.hashCode() + System.currentTimeMillis() / 10000;
        return c == null ? k : k * 31 + version * 7L + c.id.hashCode() + System.currentTimeMillis() / 10000;
    }

    private static String name(City.Car c) { return c.route.name + (c.number.isEmpty() ? "" : " " + c.number); }

    /** Where it ends. Some only say so once the times of the one on the card are known. */
    private String to(City.Car t) { return from != null && !from.tag.isEmpty() && !dues.isEmpty() && duesOf.equals("T" + t.trip) ? t.route.goes(t.back, dues.get(dues.size() - 1).stop) : t.to; }

    private String when(long at) {
        if (zone == null) { Times.Zone z = Times.at(from.lat, from.lon); if (z != null) zone = z; }
        return m.prefs.when(at, (Times.Zone) zone);
    }

    private static String ago(long ms) { return ms < 45000 ? "just now" : Math.max(1, Math.round(ms / 60000f)) + " min ago"; }

    void card(Canvas c, boolean draw) {
        final City.Car t = car(m.tracker.guest);
        City.Stop here = t == null ? stop(m.tracker.guest) : null;
        if (here != null) board(c, here, Transit.id(from, here.code), here.name, Collections.<Object[]>emptyList(), draw);
        if (t == null) return;
        long now = System.currentTimeMillis();
        List<City.Due> next = new ArrayList<>();
        if (duesOf.equals("T" + t.trip)) for (City.Due d : dues) if (d.at > now - 30000 && !(t.stands && d.stop == t.stop)) next.add(d);
        if (metro != null && metro.has(t.route.look)) { seen(c, t, next, now, draw); return; }
        float wide = Math.min(404, m.w - 44), left = 22, inner = wide - 48, row = 42;
        int room = Math.max(1, Math.min(6, (int) ((m.h - 40 - 168 - 142 - 76) / row))), rows = Math.min(next.size(), room);
        float tall = 142 + rows * row + 62, top = m.h - tall - 40, x = left + 24, y = top + 48;
        RectF box = new RectF(left, top, left + wide, top + tall);
        m.taken.add(new RectF(box));
        if (!draw) return;
        m.panel(c, box, 36);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(t.route.color);
        c.drawCircle(x + 7, y - 9, 7, paint);
        m.say(c, m.fit(name(t), 26, m.medium, inner - 24), x + 24, y, 26, TEXT, m.medium);
        m.say(c, m.fit(to(t).isEmpty() ? from.name : "To " + to(t), 17, m.regular, inner), x, y + 27, 17, SOFT, m.regular);
        String state = t.stop == null ? "On its way" : (t.stands ? "Stopped at " : "Next " ) + t.stop.name;
        m.say(c, m.fit(state, 17, m.medium, inner), x, y + 54, 17, TEXT, m.medium);
        y += 94;
        for (int i = 0; i < rows; i++, y += row) {
            due(c, next.get(i == rows - 1 ? next.size() - 1 : i), x, y, inner);  // The last one is where it ends.
        }
        float foot = top + tall - 64;
        m.say(c, "Reported " + ago(now - t.at), x, foot + 30, 13, 0xffaeb7b5, m.regular);
        m.textButton(c, "Close", new RectF(x + inner - 120, foot, x + inner, foot + 46), true, m.tracker::stopGuest);
    }

    private void due(Canvas c, City.Due d, float x, float y, float inner) {
        String[] at = Times.halves(when(d.at));
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xffffffff);
        c.drawCircle(x + 5, y - 5, 3.4f, paint);
        m.say(c, m.fit(d.stop.name, 16, m.medium, inner - 28 - m.measure(at[0], 14.5f, m.regular)), x + 20, y, 16, TEXT, m.medium);
        m.aside(c, at[0], x + inner, y, 14.5f, SOFT, m.regular);
        if (at[1] != null) m.aside(c, at[1], x + inner, y + 15, 12.5f, 0xffaeb7b5, m.regular);
    }

    /** The card of a train of the subway or a streetcar: on top its own cars, moving, as on the card of a long-distance train. */
    private void seen(Canvas c, City.Car t, List<City.Due> next, long now, boolean draw) {
        float wide = Math.min(404, m.w - 44), left = 22, inner = wide - 48, body = 82 + 88, most = m.h - 40 - 168;
        boolean two = false;
        for (City.Due d : next) two |= Times.halves(when(d.at))[1] != null;
        float row = two ? 42 : 30, less = Math.max(0, Math.min(90, 18 + Scene.TALL + body + Math.min(2, next.size()) * row - most));  // Less sky, so that the next station and the last one fit.
        int rows = Math.min(next.size(), Math.max(1, Math.min(5, (int) ((most - 18 - Scene.TALL + less - body) / row))));
        float high = Scene.TALL - less, tall = 18 + high + body + rows * row, top = m.h - tall - 40;
        m.taken.add(new RectF(left, top, left + wide, top + tall));
        if (!draw) return;
        m.panel(c, new RectF(left, top, left + wide, top + tall), 36);
        boolean sure = metro.sure(t.route.look, t.cars);
        List<Metro.Coach> cars = metro.train(t.route.look, t.cars);
        String big = t.stands ? "Stopped" : t.speed >= 3 ? Math.round(t.speed / (m.prefs.miles ? 1.609344f : 1)) + (m.prefs.miles ? " mph" : " km/h") : t.speed >= 0 ? "Waiting" : "Moving";
        scene.show(metro, t);
        m.scene.show(scene, t.id, new String[] {big, "Reported", ago(now - t.at)}, left + (wide - Scene.WIDE) / 2, top + 18, less);
        float x = left + 24, y = top + 18 + high + 28;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(t.route.color);
        c.drawCircle(x + 8, y - 9, 8, paint);
        m.say(c, m.fit(name(t) + (to(t).isEmpty() ? "" : " to " + to(t)), 24, m.medium, inner - 26), x + 26, y, 24, TEXT, m.medium);
        m.say(c, m.fit(t.stop == null ? "On its way" : (t.stands ? "Stopped at " : "Next ") + t.stop.name, 17, m.medium, inner), x, y + 27, 17, TEXT, m.medium);
        y += 60;
        for (int i = 0; i < rows; i++, y += row) due(c, next.get(i == rows - 1 ? next.size() - 1 : i), x, y, inner);
        float foot = top + tall - 64;
        String built = (sure ? "" : "Usually: ") + cars.get(0).kind.label, which = t.cars.length == 0 ? "" : (t.cars.length == 1 ? "Car " : "Cars ") + android.text.TextUtils.join(", ", t.cars);
        boolean many = t.cars.length > 2;  // Six numbers need the whole width, one or two fit beside the button.
        m.say(c, m.fit(many ? which : built, 13, m.regular, inner), x, foot - 8, 13, 0xffaeb7b5, m.regular);
        m.say(c, m.fit(many ? built : which, 13, m.regular, inner - 132), x, foot + 28, 13, 0xffaeb7b5, m.regular);
        m.textButton(c, "Close", new RectF(x + inner - 120, foot, x + inner, foot + 46), true, m.tracker::stopGuest);
    }

    /** The card of a station: the next trains that leave it. others: those of Amtrak there, each with its time, what to say, and what a tap on it does. */
    void board(Canvas c, final City.Stop s, String id, String name, List<Object[]> others, boolean draw) {
        long now = System.currentTimeMillis();
        boolean known = duesOf.equals("S" + s.code);
        List<Object[]> all = new ArrayList<>();  // When, what, its color, what a tap does, and the train.
        for (Object[] o : others) all.add(new Object[] {o[0], o[1], 0xffe4e8e7, o[2], ""});
        if (known) for (final City.Due d : dues) {
            if (d.at < now - 20000) continue;
            final boolean there = byId.containsKey(d.car);
            all.add(new Object[] {d.at, d.to.isEmpty() ? d.route.name : "to " + d.to + (d.number.isEmpty() ? "" : " (" + d.number + ")"), d.route.color, there ? (Runnable) () -> m.pick(d.car) : null, d.car});
        }
        Collections.sort(all, (a, b) -> Long.compare((Long) a[0], (Long) b[0]));
        float wide = Math.min(404, m.w - 44), left = 22, inner = wide - 48, row = 40;
        int rows = Math.min(all.size(), Math.max(3, Math.min(9, (int) ((m.h - 40 - 168 - 104 - 78) / row))));
        float tall = 104 + Math.max(1, rows) * row + 78, top = m.h - tall - 40, x = left + 24;
        RectF box = new RectF(left, top, left + wide, top + tall);
        m.taken.add(new RectF(box));
        if (!draw) return;
        m.panel(c, box, 36);
        m.say(c, m.fit(name, 28, m.medium, inner - 44), x, top + 50, 28, TEXT, m.medium);
        m.cross(c, left + wide - 40, top + 38, false, m.tracker::stopGuest);
        m.say(c, "Next trains", x, top + 84, 15, SOFT, m.regular);
        float y = top + 104;
        m.railway.watchButton(c, id, name, new RectF(x, top + tall - 66, x + inner, top + tall - 18));
        if (rows == 0) m.say(c, known ? "None for now" : restUntil > SystemClock.elapsedRealtime() ? "Times can't be loaded right now" : "Loading", x, y + 26, 17, TEXT, m.regular);
        for (int i = 0; i < rows; i++, y += row) {
            Object[] o = all.get(i);
            String when = Times.halves(when((Long) o[0]))[0];
            paint.setStyle(Paint.Style.FILL);
            paint.setColor((Integer) o[2]);
            c.drawCircle(x + 6, y + 20, 6, paint);
            m.say(c, m.fit((String) o[1], 17, m.medium, inner - 34 - m.measure(when, 14.5f, m.regular)), x + 22, y + 26, 17, TEXT, m.medium);
            m.aside(c, when, x + inner, y + 25, 14.5f, SOFT, m.regular);
            if (o[3] != null) m.buttons.add(new MapView.Button(new RectF(x - 12, y, x + inner + 12, y + row), (Runnable) o[3]));
        }
    }
}
