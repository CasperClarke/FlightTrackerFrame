package com.flightframe;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.util.Log;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Trains and their stations on the map and on a card. Part of MapView, in the same units. Main thread only.
 * What is followed has a name, as for Space and Harbor: T and the train's, or V and the station's code.
 */
final class Railway {
    private static final int TEXT = MapView.TEXT, SOFT = MapView.SOFT, INK = MapView.INK;
    private static final float GONE = MapView.GONE;
    private static final int MANY = 40;          // With more than that on the screen nobody sees each of them move.
    private static final float CARS = 12;        // From this zoom on each car is drawn, along the track.
    private static final float SIGNS = 9;        // Until here a train is a small sign of itself, which then grows into its cars.
    private static final double BEND = 0.12;      // So far, in radians, one vehicle of such a sign turns from the one ahead.
    private static final float METER = 0.95f, FIRST = 0.8f, BROAD = 2.2f;  // Then a meter is at least so many pixels long, FIRST at CARS and METER from NEAR on, and so much wider.
    private static final float NEAR = 13, PLATFORMS = 12;
    private static final float RIGHT = 1.95f;    // So many meters to the right of the line each keeps, for those that come the other way.
    private static final float SIDING = 5;       // Or on a siding, to either side.
    private static final float[] TRACK = {0, 7.05f, -4, -11.05f, 11.05f, 18.1f};  // Where trains at one station stand, in meters to the left of its line: pairs with a platform between.
    private static final float TRACKS = 6;       // Closer than this trains run along their tracks. Farther out nobody could tell.
    private static final long LOOK_MS = 5 * 60000, TRAIN_MS = 3 * 3600000, STATION_MS = 20 * 60000, UNSEEN_MS = 5 * 60000;

    private final MapView m;
    private final Context context;
    final Trains source;
    final TrainArt art;
    private Rails rails;
    private Object railsOf;                      // The livery file they are from.
    private boolean loading;
    private long loadAt;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG), image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Matrix turn = new Matrix();
    private final List<Train> visible = new ArrayList<>();
    private final Map<String, Train> byId = new HashMap<>();
    private final Map<String, Train> byKey = new HashMap<>();        // Of those with one number the one to show for it.
    private final Map<String, List<Train>> at = new HashMap<>();     // Those that stand at a station, by its code.
    private final Map<String, List<Train>> tracks = new HashMap<>();  // And those that come in or leave.
    private final Map<String, Object[]> wide = new HashMap<>();
    private final Map<String, Integer> slots = new HashMap<>();      // On which of its tracks each of them is.
    private final Map<String, Object> through = new java.util.LinkedHashMap<String, Object>(16, 0.75f, true) { @Override protected boolean removeEldestEntry(Map.Entry<String, Object> e) { return size() > 12; } };  // Tracks through stations.
    private final Map<String, Object> zones = new HashMap<>();
    private final RailScene scene;
    private int knownFor = -1;
    private long tickAt, seenNow, newsAt;

    Railway(Context context, MapView m) {
        this.m = m;
        this.context = context.getApplicationContext();
        source = new Trains(m.tracker.feed::askTrains);
        art = new TrainArt(this.context, m.tracker.feed::askTrains, m.medium, () -> { m.refresh(); m.panels.invalidate(); });
        scene = new RailScene(this.context, m.tracker.feed::askTrains, art, () -> { m.scene.invalidate(); m.panels.invalidate(); });
        news = new StationNews(m.prefs, new StationNews.Host() {
            @Override public boolean reading() { return m.reading(); }
            @Override public void tell(String station, String title, String detail) { m.stationNews(station, title, detail); }
            @Override public void chime() { if (m.tracker.sounds != null) m.tracker.sounds.train(); }
        });
        m.tracker.rides = new Tracker.Rides() {
            @Override public String running(String key) { Train t = on() && key.startsWith("T") ? byKey.get(key) : null; return t == null || t.sits(System.currentTimeMillis()) || !t.shown(System.currentTimeMillis()) ? null : t.id; }
            @Override public String name(String key) { Train t = byKey.get(key); return t == null ? key.substring(1) : t.title(); }
            @Override public boolean station(String id) { return id.startsWith("V") ? Railway.this.station(id) != null : m.subway.on() && news.place(id) != null; }
            @Override public List<Tour.Stop> sights() { return Railway.this.sights(); }
        };
    }

    /** What is told of watched stations, those of the cities too. */
    final StationNews news;
    private boolean placing;
    Rails rails() { return on() ? rails : null; }

    /** The stations of the cities are read once somebody watches one or looks for one. */
    void places() {
        if (placing) return;
        placing = true;
        m.tracker.feed.askTrains(() -> { final List<StationNews.Place> all = StationNews.load(context); m.post(() -> news.know(all)); });
    }
    /** A city came or went. */
    void placesAgain() { boolean had = placing; placing = false; if (had) places(); }

    /** Stations by what was typed: what the map calls each, its name, and whose it is. Those that begin with it first. */
    List<String[]> stations(String typed) {
        List<String[]> first = new ArrayList<>(), then = new ArrayList<>();
        String s = plain(typed);
        if (s.length() < 2) return first;
        java.util.Set<String> both = new java.util.HashSet<>();
        if (rails() != null) for (Rails.Station r : rails.byCode.values()) {
            if (r.twin) continue;
            String twin = m.subway.on() ? news.twin(r) : "";
            StationNews.Place p = twin.isEmpty() ? null : news.place(twin);
            String name = plain(r.name), also = p == null ? "" : plain(p.name);
            if (!name.contains(s) && !also.contains(s)) continue;
            both.add(twin);
            (name.startsWith(s) ? first : then).add(new String[] {"V" + r.code, r.name, p == null ? "Passenger trains" : "All trains"});
        }
        if (m.subway.on()) for (StationNews.Place p : news.places) {
            String name = plain(p.name);
            if (!name.contains(s) && !plain(p.city + " " + p.name).contains(s) || both.contains(p.id)) continue;
            (name.startsWith(s) ? first : then).add(new String[] {p.id, p.name, p.city});
        }
        java.util.Comparator<String[]> order = (a, b) -> a[1].length() != b[1].length() ? Integer.compare(a[1].length(), b[1].length()) : (a[1] + a[0]).compareTo(b[1] + b[0]);
        Collections.sort(first, order); Collections.sort(then, order);
        first.addAll(then);
        return first;
    }
    private static String plain(String s) { return s.toLowerCase(java.util.Locale.US).replaceAll("[^a-z0-9]+", " ").trim(); }

    /** The button on a station's card. */
    void watchButton(Canvas c, final String id, final String name, RectF at) {
        final boolean on = m.prefs.station(id);
        m.textButton(c, on ? "Watching \u2713" : "Watch", at, !on, () -> watch(id, name, !on));
    }

    private void watch(String id, String name, boolean on) {
        if (on && m.prefs.stations.size() >= Prefs.MAX_STATIONS) { m.message("Already watching " + Prefs.MAX_STATIONS + " stations", "Remove one in Settings, under Trains", false); return; }
        m.prefs.station(id, name, on);
        if (on) m.tracker.hold(id); else m.tracker.unwatched(id, name);
        boolean shows = id.startsWith("V") ? m.prefs.stationAlerts : m.prefs.metroAlerts, heard = m.prefs.stationChimes && m.prefs.sounds;
        m.message(on ? "Watching " + name : "No longer watching " + name, !on ? "It's off your list" : heard ? "A chime plays when trains come and go" : shows ? "Trains that come and go will show up here" : "Turn on Sounds in Settings to hear trains come and go", false);
        m.panels.invalidate();
    }

    static boolean mine(String id) { return id.startsWith("T") || id.startsWith("V"); }

    boolean on() { return m.prefs.trains && m.prefs.hasHome; }

    Train train(String id) { return id == null || !id.startsWith("T") || !on() ? null : byId.get(id); }
    Rails.Station station(String id) { return id == null || !id.startsWith("V") || !on() || rails == null ? null : rails.byCode.get(id.substring(1)); }

    // ------------------------------------------------------------ time

    /** Called for every drawing. */
    void tick(long now) {
        if (now / 1000 != newsAt) {
            newsAt = now / 1000;
            if (!m.prefs.stations.isEmpty()) places();
            news.tick(now, SystemClock.elapsedRealtime());
        }
        if (!on()) { if (rails != null || !source.all.isEmpty() || loading) clear(); return; }
        if (now / 1000 == tickAt) return;
        tickAt = now / 1000;
        work(now);
    }

    /** Switched off: everything goes. */
    private void clear() {
        rails = null; railsOf = null; loading = false; loadAt = 0;
        visible.clear(); byId.clear(); byKey.clear(); spots.clear(); at.clear(); tracks.clear(); wide.clear(); slots.clear(); through.clear(); zones.clear(); watched.clear();
        source.clear();
        art.clear();
        knownFor = -1;
        if (mine(m.tracker.guest)) m.tracker.guestOver("Trains are turned off");
    }

    private void work(long now) {
        long real = SystemClock.elapsedRealtime();
        final Object file = Tables.mark();  // There once the livery file was read, which the ships tell.
        if (Ship.fleet > 0 && railsOf != file && !loading && real >= loadAt) {
            loading = true;
            m.tracker.feed.askTrains(() -> {
                Rails got = null;
                long began = SystemClock.elapsedRealtime();
                try { got = Rails.load(context); Log.i("FlightFrame", got.tracks() + " tracks in " + (SystemClock.elapsedRealtime() - began) + " ms"); } catch (IOException | RuntimeException | OutOfMemoryError e) { Log.w("FlightFrame", "tracks", e); }
                final Rails r = got;
                m.post(() -> {
                    if (!loading) return;  // Switched off meanwhile.
                    loading = false;
                    if (r == null) { loadAt = SystemClock.elapsedRealtime() + 10 * 60000; return; }
                    if (rails != null) source.clear();  // The trains know the old stations.
                    rails = r; railsOf = file;
                    through.clear(); zones.clear();
                });
            });
        }
        if (rails == null) return;
        Tracker t = m.tracker;
        Train looked = train(t.guest);
        watched.clear();
        for (String s : m.prefs.rides) watched.add(s.substring(0, s.indexOf(' ')));
        source.awaited = false;
        for (String s : m.prefs.stations) source.awaited |= s.startsWith("V");
        source.tick(rails, looked, watched);
        if (knownFor != source.version) {
            knownFor = source.version;
            if (source.awaited) news.trains(source.all, rails, now);
            byId.clear();
            for (Train r : source.all) byId.put(r.id, r);
            byKey.clear();
            for (Train r : source.all) {  // Of a long run several are under way: the one the map is with, else the one that set out last.
                Train o = byKey.get(r.key());
                if (o == null || r.id.equals(t.guest) || !o.id.equals(t.guest) && (rank(r) > rank(o) || rank(r) == rank(o) && ends(r) > ends(o))) byKey.put(r.key(), r);
            }
            looked = train(t.guest);
        }
        visible.clear();
        boolean seen = false;
        for (Train r : source.all) {
            if (!r.shown(now)) continue;
            if (r != looked && !seen(r, now)) { if (r.way != null && real - r.seenAt > UNSEEN_MS) r.forget(); continue; }
            r.seenAt = real;
            visible.add(r);
            seen |= r == looked || onScreen(r.place.x == 0 ? r.x : r.place.x, r.place.x == 0 ? r.y : r.place.y, 120 + reach(r));
        }
        source.seen = seen;
        boolean each = visible.size() <= MANY || tickAt % 10 == 0;
        for (Train r : visible) if (each || r == looked) { r.onward(rails, now); r.place(now); }
        seenNow = real;
        ways();
        for (Train r : visible) if (r.stood >= 3 && !r.sided && !r.waiting && !r.done && (r.last == null || !r.last.here)) { siding(r); break; }
        stand(now, looked);
        if (!mine(t.guest)) return;
        long since = real - t.guestAt;
        boolean any = looked != null && looked.shown(now);
        if (any) lastSeen = looked;
        if (!any && station(t.guest) == null) { if (source.answeredAt > 0 || since > LOOK_MS) t.guestOver(lastSeen == null ? "That train isn't running" : lastSeen.done || lastSeen.next.size() < 2 ? lastSeen.title() + " has arrived" : "No word from " + lastSeen.title() + " any more"); lastSeen = null; }
        else if (any && looked.sits(now) && !t.touring && real - t.touchedAt > LOOK_MS && since > (m.prefs.rides(looked.key()) ? LOOK_MS : STATION_MS)) t.guestOver(looked.done ? looked.title() + " has arrived" : looked.title() + " isn't moving");  // One that is watched gets the map again once it goes on.
        else if (since > (any ? TRAIN_MS : STATION_MS) && !t.resting() || since > LOOK_MS && real - t.touchedAt > LOOK_MS && t.watchedUp()) t.guestOver(any ? "Enough of " + looked.title() : "Enough of the station");
    }

    /** Whether it can be on the screen now. Roughly, and without working out where it is exactly. */
    private boolean seen(Train r, long now) {
        double wx = r.place.x == 0 ? r.x : r.place.x, wy = r.place.y == 0 ? r.y : r.place.y;
        float edge = 120 + reach(r);
        if (onScreen(wx, wy, edge)) return true;
        // Since its report it may have come into view.
        double km = r.still > 0 || r.waiting || r.done ? 0 : Math.min(COMES, Math.max(60, r.speed) * (now - r.at) / 3600000.0 + 1);
        return (r.place.x != 0 || km > 0) && onScreen(r.x, r.y, edge + (float) (km / Geo.kmPerPx(m.centerLat(), zoom())));
    }

    private static final float COMES = 30;  // Km.

    /** How many pixels a train reaches from its middle or nose at most, zoomed in. So that it stays while only its end is on the screen. */
    private float reach(Train t) {
        double zoom = zoom();
        return zoom < CARS || t.look == null ? 0 : Rails.long1(t.look.kinds, 1) * Math.max(METER, (float) (1 / Geo.kmPerPx(m.centerLat(), zoom) / 1000));
    }

    /** Whether a train that has stood on the open line for some reports may be letting another one pass. */
    private void siding(final Train t) {
        t.sided = true;
        final double px = t.place.x, py = t.place.y;
        final float course = t.place.course;
        m.tracker.feed.askTrains(() -> {
            int side = 0;
            try { side = Lines.siding(context, px, py, course); } catch (IOException | RuntimeException e) { Log.w("FlightFrame", "siding", e); }
            final int got = side;
            m.post(() -> { Train now = train(t.id); if (now == null) now = t; if (now.still > 0) now.side = got; m.refresh(); });
        });
    }

    /** Looks for the ways of those that have none, a few at a time. */
    private void ways() {
        final List<Train> all = new ArrayList<>();
        int most = zoom() >= TRACKS ? 12 : 3;  // Farther out nobody sees whether they are on their tracks, so there is time.
        for (Train r : source.all) if (r.way == null && !r.asked && !r.judged && !r.done && (r.held || r.seenAt == seenNow) && all.size() < most) { r.asked = true; all.add(r); }
        if (all.isEmpty()) return;
        final Rails of = rails;
        m.tracker.feed.askTrains(() -> {
            final Rails.Way[] found = new Rails.Way[all.size()], other = new Rails.Way[all.size()];
            for (int i = 0; i < found.length; i++) { Train r = all.get(i); try { found[i] = r.a == null || r.b == null ? null : of.way(r.before, r.a, r.b); if (found[i] == null || !found[i].known || found[i].nearest(r.x, r.y, 0)[1] > Train.OFF) { other[i] = of.closest(r.x, r.y, 0.3f, r.heading); if (other[i] == null) other[i] = Lines.closest(context, r.x, r.y, Train.OFF, r.heading); } } catch (IOException | RuntimeException | OutOfMemoryError e) { Log.w("FlightFrame", "way", e); } }
            m.post(() -> {
                long now = System.currentTimeMillis();
                for (int i = 0; i < found.length; i++) { Train r = all.get(i); r.on(found[i], other[i]); r.place(now); }
                m.refresh();
            });
        });
    }

    // ------------------------------------------------------------ the map

    private double zoom() { return Math.log(m.scale() / Geo.TILE) / Math.log(2); }

    private float x, y;
    private boolean onScreen(double wx, double wy, float edge) {
        x = m.sx(wx, wy); y = m.sy(wx, wy);
        return x != GONE && x > -edge && x < m.w + edge && y > -edge && y < m.h + edge;
    }

    /** Where the map should be for what is followed, as in Harbor. */
    double[] aim() {
        return aim(m.tracker.guest);
    }

    double[] aim(String id) {
        Train t = train(id);
        Rails.Station s = station(id);
        if (t == null && s == null) return null;
        double wx = t != null ? t.place.x : s.x, wy = t != null ? t.place.y : s.y;
        float off = t == null || t.on == null ? 99 : Math.min(t.onKm - t.on.start, t.on.length() - t.onKm);
        if (t != null && t.on != null) t.near = off < (t.near ? 3.5f : 3);
        float zoom = s != null ? 13 : t.near ? 12.5f : 11.5f;
        boolean wide = m.w > m.h;
        double scale = Geo.TILE * Math.pow(2, zoom);
        return new double[] {wx - (wide ? 90 : 0) / scale, wy + (wide ? 10 : 150) / scale, zoom, wide ? -90 : 0, wide ? 10 : 150};
    }

    private final List<Object[]> spots = new ArrayList<>();  // What is drawn: a train or station, where, and of a train also its cars and half its width.
    private final List<Object[]> plates = new ArrayList<>(); // Names that can be tapped too.
    private final List<float[]> line = new ArrayList<>();    // Where the cars of the train drawn last begin and end.
    private final Map<String, Float> widths = new HashMap<>();

    private float width(String s, float size) {
        Float w = widths.get(s);
        if (w == null) { if (widths.size() > 600) widths.clear(); widths.put(s, w = m.measure(s, 14, m.medium)); }
        return w * size / 14;
    }

    private boolean name(Canvas c, String s, float x, float y, float size, float shown, boolean must) {
        float half = width(s, size) / 2 + 3;
        RectF r = new RectF(x - half, y - size + 2, x + half, y + 4);
        if (!must) for (RectF o : m.taken) if (RectF.intersects(o, r)) return false;
        m.taken.add(r);
        m.word(c, s, x, y, size, m.medium, TEXT, 0, shown, true);
        return true;
    }

    private long drawnAt;

    void draw(Canvas c) {
        spots.clear();
        plates.clear();
        if (!on() || rails == null) return;
        double zoom = zoom();
        String guest = m.tracker.guest;
        float real = (float) (1 / Geo.kmPerPx(m.centerLat(), zoom) / 1000);  // Pixels to a meter.
        float meter = meter(real);
        boolean cars = zoom >= CARS, few = visible.size() <= MANY;
        long now = System.currentTimeMillis(), up = SystemClock.uptimeMillis();
        float passed = Math.min(1, (up - drawnAt) / 1000f);
        drawnAt = up;
        if (zoom >= PLATFORMS - 1) for (Rails.Station s : rails.stations) if (!s.twin && onScreen(s.x, s.y, 500)) platforms(c, s, real, meter, (float) Math.min(1, zoom - PLATFORMS + 1));
        if (zoom < PLATFORMS) stations(c, zoom, guest);
        for (int pass = 0; pass < 2; pass++) for (Train t : visible) {  // The chosen one goes over the others.
            boolean chosen = t.id.equals(guest);
            if (chosen != (pass == 1)) continue;
            Integer slot = slots.get(t.id);
            List<Train> with = slot == null ? null : at.get(t.berthAt);
            int many = with == null || !with.contains(t) ? 0 : with.size();
            if (!cars && many > 1 && !chosen) continue;  // The station stands for them.
            if (slot != null && slot < 0) { if (many > 0) continue; slot = null; }
            if (cars || chosen) t.place(now);
            if (!onScreen(t.place.x, t.place.y, cars ? 120 + reach(t) : 30)) continue;
            float px = x, py = y, low = y + 4;
            if (cars && t.look != null && t.look.kinds.length > 0) {
                if (slot != null) t.berth = through(rails.byCode.get(t.berthAt));  // And it still knows it when it has just left.
                float to = slot != null && t.berth != null ? 1 : 0;
                t.docked = t.drawnAt < up - 3000 ? to : to > t.docked ? Math.min(1, t.docked + passed / 4) : Math.max(0, t.docked - passed / 4);
                if (slot != null) t.track = t.docked == 0 || t.drawnAt < up - 3000 ? TRACK[slot] : t.track + Math.max(-6 * passed, Math.min(6 * passed, TRACK[slot] - t.track));
                t.drawnAt = up;
                cars(c, t, real, meter, t.docked > 0 ? t.berth : null);
                px = x; py = y;
            } else if (t.look != null) {
                sign(c, t, zoom, chosen, real);
                px = x; py = y;
                for (float[] q : line) low = Math.max(low, q[1]);
            }
            spots.add(new Object[] {t.id, px, py, t.look == null ? null : line.toArray(new float[0][]), cars ? BROAD * meter * 1.5f : 4f});
            if ((chosen || few && zoom >= 6 && many < 2) && name(c, t.title(), px, cars ? py + 24 : low + 19, chosen ? 15 : 13, t.place.guess ? 0.75f : 1, chosen)) plates.add(new Object[] {t.id, m.taken.get(m.taken.size() - 1)});
        }
        if (zoom >= PLATFORMS) stations(c, zoom, guest);  // Else its trains would lie over its name.
    }

    /** The track through a station, or null while it isn't known. */
    private Rails.Way through(Train.Stop stop) { Rails.Station s = stop == null ? null : rails.byCode.get(stop.code); return s == null ? null : through(s); }
    private Rails.Way through(final Rails.Station s) {
        Object o = through.get(s.code);
        if (o != null) return o instanceof Rails.Way ? (Rails.Way) o : null;
        through.put(s.code, "asked");
        final Rails r = rails;
        m.tracker.feed.askTrains(() -> {
            Rails.Way w = null;
            try { w = r.through(s); } catch (RuntimeException | OutOfMemoryError e) { Log.w("FlightFrame", "station", e); }
            final Rails.Way got = w;
            m.post(() -> { if (rails == r) { through.put(s.code, got == null ? "none" : got); m.refresh(); } });
        });
        return null;
    }

    /** What lies between the tracks of a station. */
    private void platforms(Canvas c, Rails.Station s, float real, float meter, float grown) {
        meter *= 0.4f + 0.6f * grown;  // They grow out of the dot.
        Rails.Way w = through(s);
        Rails.Kind[] set = rails.platform(s);
        if (w == null || set.length == 0) return;
        int most = 0;
        List<Train> in = tracks.get(s.code);
        if (in != null) for (Train t : in) { Integer i = slots.get(t.id); if (i != null) most = Math.max(most, i); }
        Object[] had = wide.get(s.code);  // How many there are, and when they were last drawn: more of them appear and go softly.
        long up = SystemClock.uptimeMillis();
        float there = had == null || up - (Long) had[1] > 3000 ? most / 2 : (Float) had[0], step = had == null ? 0 : (up - (Long) had[1]) / 1500f;
        there = most / 2 > there ? Math.min(most / 2, there + step) : Math.max(most / 2, there - step);
        wide.put(s.code, new Object[] {there, up});
        float all, stretch = meter / real / 1000;
        int pieces = Rails.many(set, real / meter);
        all = Rails.long1(set, real / meter);
        for (int n = 0; n < there + 1; n++) {
            image.setAlpha(Math.round(255 * grown * Math.min(1, there + 1 - n)));
            float off = (n == 0 ? 0 : n == 1 ? TRACK[3] : TRACK[4]) * BROAD * meter, far = -all / 2;
            for (int i = 0; i < pieces; i++) {
                Rails.Kind k = Rails.one(set, i, pieces);
                spot(w, w.start + far * stretch, off, real);
                float ax = x, ay = y;
                spot(w, w.start + (far + k.metres) * stretch, off, real);
                far += k.metres;
                piece(c, k, ax, ay, x, y, meter);
            }
        }
    }

    /** Sets x and y to the place so many km along this way and so many pixels to its left. */
    private void spot(Rails.Way w, float km, float left, float real) {
        double wx = w.x(km), wy = w.y(km);
        x = m.sx(wx, wy); y = m.sy(wx, wy);
        if (left == 0 || x == GONE) return;
        // Over some distance, so that cars don't spread out where the line has a corner.
        float d = Math.max(0.03f, 20 / real / 1000);
        double dx = w.x(km + d) - w.x(km - d), dy = w.y(km + d) - w.y(km - d), long1 = Math.hypot(dx, dy);
        if (long1 == 0) return;
        x += left * (float) (dy / long1); y -= left * (float) (dx / long1);
    }

    private void piece(Canvas c, Rails.Kind k, float ax, float ay, float bx, float by, float meter) {
        if (ax == GONE || bx == GONE || Math.max(ax, bx) < -40 || Math.min(ax, bx) > m.w + 40 || Math.max(ay, by) < -40 || Math.min(ay, by) > m.h + 40) return;
        Bitmap b = art.top(rails, k, METER * 1.5f * m.unit, BROAD);
        if (b == null) return;
        turn.setTranslate(-b.getWidth() / 2f, -b.getHeight() / 2f);
        float size = k.metres * meter / b.getWidth();
        turn.postScale(Math.max(size, Math.min(size * 1.4f, (float) Math.hypot(bx - ax, by - ay) / b.getWidth())), size);  // On the outer side of a curve its place is longer: no gap.
        turn.postRotate((float) Math.toDegrees(Math.atan2(by - ay, bx - ax)));
        turn.postTranslate((ax + bx) / 2, (ay + by) / 2);
        c.drawBitmap(b, turn, image);
    }

    /**
     * From far away a train is a locomotive and a few cars, much larger than they are, one after the other along the track. Closer in they become
     * as long and wide as cars() draws the real ones from then on. Leaves x and y at its middle.
     * The nose of a small sign is where the train is; once it has its real length its middle is, as in cars().
     */
    private void sign(Canvas c, Train t, double zoom, boolean chosen, float real) {
        float near = Math.max(0, Math.min(1, ((float) zoom - SIGNS) / (CARS - SIGNS))), size = zoom < 5 ? 0.62f : zoom < 7 ? 0.8f : 1;
        int have = t.look.kinds.length, many = Math.max(2, Math.min(Rails.SHORT, have));
        float each = 11.5f * size * (1 - near) + Math.max(10, Rails.long1(t.look.kinds, 0) * FIRST / many) * near, wide = size * (1 - near) + near * 3.7f * BROAD * FIRST / TrainArt.WIDE;
        boolean both = have > 1 && t.look.kinds[have - 1].name.endsWith(".r");  // One that can go either way has a front at both ends.
        Rails.Way w = zoom < TRACKS ? null : t.on;
        double a = Math.toRadians(t.place.course);
        float fx = (float) Math.sin(a), fy = -(float) Math.cos(a), side = t.place.stands || zoom < 8 ? 0 : 4 * size * (1 - near) + RIGHT * BROAD * FIRST * near, half = near * each * many / 2, km = t.onKm + half / real / 1000;
        float ax = x - fy * side + fx * half, ay = y + fx * side + fy * half, mx = ax, my = ay;
        if (w != null) { spot(w, km, -side, real); ax = mx = x; ay = my = y; }
        image.setAlpha(Math.round((t.place.guess ? 190 : 255) * t.seen(System.currentTimeMillis())));
        line.clear();
        line.add(new float[] {ax, ay});
        double way = 0;
        for (int i = 0; i < many; i++) {
            float bx = ax - fx * each, by = ay - fy * each;
            if (w != null) {
                float step = each / real / 1000;
                for (int n = 0; n < 5; n++) {  // Where the track bends, so much of it that this one ends where the next begins.
                    spot(w, km - step, -side, real);
                    float far = (float) Math.hypot(x - ax, y - ay);
                    if (x == GONE || far > each * 0.93f) break;
                    step *= Math.min(2, each / Math.max(1, far));
                }
                if (x != GONE) { bx = x; by = y; km -= step; }
                // It is miles long on the map, and the track has curves much smaller than that: the first points along the track where the train is, as it does
                // closer in, and the others only bend as far as still looks like a train.
                double to = Math.atan2(by - ay, bx - ax), most = BEND + near, bend = Math.IEEEremainder(to - way, 2 * Math.PI);
                way = i == 0 ? Math.atan2(-fy, -fx) : way + Math.max(-most, Math.min(most, bend));
                bx = ax + each * (float) Math.cos(way); by = ay + each * (float) Math.sin(way);
            }
            boolean last = both && i == many - 1;
            Bitmap b = art.sign(t.look, i == 0 || last, chosen, m.unit);
            float dx = ax - bx, dy = ay - by;
            turn.setTranslate(-b.getWidth() / 2f, -b.getHeight() / 2f);
            turn.postScale((float) Math.hypot(dx, dy) / TrainArt.LONG * TrainArt.SIGN / b.getWidth(), wide * TrainArt.SIGN_HIGH / b.getHeight());
            turn.postRotate((float) Math.toDegrees(Math.atan2(dy, dx)) + (last && i > 0 ? 0 : 180));
            turn.postTranslate((ax + bx) / 2, (ay + by) / 2);
            c.drawBitmap(b, turn, image);
            if (i == (many - 1) / 2) { mx = bx; my = by; }
            ax = bx; ay = by;
            line.add(new float[] {ax, ay});
        }
        x = mx; y = my;
    }

    /**
     * Each car on its own piece of track, longer than they are so that they can be seen, and a little to the right of the line. real: pixels to
     * a meter on this map. in: the track through the station where it has a track of its own, or null. Leaves x and y at its middle.
     * Its middle is where the train is, standing or not: it is drawn so long that it would jump by half of that whenever it stops or leaves.
     */
    private void cars(Canvas c, Train t, float real, float meter, Rails.Way in) {
        Rails.Way w = t.on;
        float stretch = meter / real / 1000, behind = 0;  // Km of track for a meter of train.
        int many = Rails.many(t.look.kinds, real / meter);
        float whole = Rails.long1(t.look.kinds, real / meter), free = t.docked > 0 ? Float.MAX_VALUE : room(t, whole, stretch, real / meter), mx = x, my = y;
        boolean ends = w != null && t.ends();  // The station is at the end of its way, else at the start.
        float stop = w == null ? 0 : ends ? w.length() : w.start, ahead = 1;  // Whether it goes along the station's track or against it.
        if (in != null) {
            double a = Math.toRadians(w == null ? t.place.course : w.course(stop)), dx = in.x(in.start + 0.1f) - in.x(in.start - 0.1f), dy = in.y(in.start + 0.1f) - in.y(in.start - 0.1f);
            if (dx * Math.sin(a) - dy * Math.cos(a) < 0) ahead = -1;
        }
        double a = Math.toRadians(t.place.course);
        float fx = (float) Math.sin(a), fy = -(float) Math.cos(a), px = x - fy * RIGHT * BROAD * meter + fx * whole / 2 * meter, py = y + fx * RIGHT * BROAD * meter + fy * whole / 2 * meter, first = t.onKm + whole / 2 * stretch;
        float side = -(t.side == 0 ? RIGHT : t.side * SIDING), own = t.track * ahead, g = t.docked * t.docked * (3 - 2 * t.docked);
        image.setAlpha(Math.round((t.place.guess ? 215 : 255) * t.seen(System.currentTimeMillis())));
        line.clear();
        float ax = 0, ay = 0;
        for (int i = 0; i < many; i++) {
            Rails.Kind k = Rails.one(t.look.kinds, i, many);
            if (behind > 0 && behind + k.metres > free) break;  // Another one follows close behind.
            for (int end = i == 0 ? 0 : 1; end < 2; end++) {
                if (end == 1) { ax = x; ay = y; }
                float back = behind + end * k.metres;
                if (w != null) {
                    float km = first - back * stretch, off = Math.abs(km - stop) / (whole * stretch), k1 = Math.max(0, Math.min(1, (SWITCH - off) / (SWITCH - INSIDE)));
                    float left = (side + (own - side) * (in == null ? 0 : g * k1 * k1 * (3 - 2 * k1))) * BROAD * meter;
                    // Beyond the station its way ends, and the station's track goes on.
                    if (in != null && (ends ? km > stop : stop == 0 && km < 0)) spot(in, in.start + ahead * (km - stop), left * ahead, real); else spot(w, km, left, real);
                } else {
                    float qx = px - fx * back * meter, qy = py - fy * back * meter;
                    if (in != null) { spot(in, in.start + ahead * (whole / 2 - back) * stretch, t.track * BROAD * meter, real); qx += (x - qx) * g; qy += (y - qy) * g; }
                    x = qx; y = qy;
                }
            }
            float bx = x, by = y;
            if (behind <= whole / 2) { mx = (ax + bx) / 2; my = (ay + by) / 2; }
            behind += k.metres;
            piece(c, k, ax, ay, bx, by, meter);
            if (line.isEmpty()) line.add(new float[] {ax, ay});
            line.add(new float[] {bx, by});
            x = bx; y = by;
        }
        x = mx; y = my;
    }

    /** How many meters of a train there is room for, before the nose of the next one on the same track. */
    private float room(Train t, float whole, float stretch, float metres) {
        float free = Float.MAX_VALUE;
        if (t.way == null || t.place.km < 0) return free;
        double reach = whole * stretch / Rails.kmPerWorld(t.place.y);
        for (Train o : visible) {
            if (o == t || slots.containsKey(o.id) || Math.abs(o.place.x - t.place.x) > reach || Math.abs(o.place.y - t.place.y) > reach) continue;
            if (Math.cos(Math.toRadians(o.place.course - t.place.course)) < 0.5) continue;
            float[] near = t.way.nearest(o.place.x, o.place.y, 0);
            float back = (t.place.km - near[0]) / stretch + (whole - (o.look == null ? 0 : Rails.long1(o.look.kinds, metres))) / 2;
            if (near[1] < 0.15f && (back > 0 || back == 0 && t.id.compareTo(o.id) < 0)) free = Math.min(free, back - 8);
        }
        return free;
    }

    /** The code of the station where it stands, of those that are on the map, or null. */
    private String where(Train t) { Train.Stop s = t.at(); Rails.Station o = s == null ? null : rails.byCode.get(s.code); return o == null ? null : o.one.code; }
    /** Whether two codes mean the same place. */
    private boolean same(String code, Rails.Station s) { Rails.Station o = rails.byCode.get(code); return o != null && o.one == s.one; }

    /** Who stands at which station, and on which of its tracks. One that comes in has its track before it is there, and one that leaves keeps it until all of it is out. Once a second. */
    private void stand(long now, Train looked) {
        for (List<Train> l : at.values()) l.clear();
        for (List<Train> l : tracks.values()) l.clear();
        java.util.Set<String> here = new java.util.HashSet<>();
        float real = (float) (1 / Geo.kmPerPx(m.centerLat(), zoom()) / 1000), meter = meter(real);
        for (Train t : visible) {
            String code = t.place.stands && !t.ahead() ? where(t) : null;
            if (code != null) list(at, code).add(t); else code = passes(t, real, meter);
            if (code == null) continue;
            if (!code.equals(t.berthAt)) slots.remove(t.id);
            t.berthAt = code;
            list(tracks, code).add(t);
            here.add(t.id);
        }
        for (java.util.Iterator<List<Train>> i = at.values().iterator(); i.hasNext(); ) if (i.next().isEmpty()) i.remove();
        slots.keySet().retainAll(here);
        for (java.util.Iterator<List<Train>> i = tracks.values().iterator(); i.hasNext(); ) {
            List<Train> l = i.next();
            if (l.isEmpty()) { i.remove(); continue; }
            int used = 0;
            for (Train t : l) { Integer s = slots.get(t.id); if (s != null && s >= 0) used |= 1 << s; }
            for (int pass = 0; pass < 2; pass++) for (Train t : l) if ((pass == 0) == (t == looked) && (slots.get(t.id) == null || slots.get(t.id) < 0)) {
                int s = Integer.numberOfTrailingZeros(~used);
                if (s >= TRACK.length && t == looked) for (Train o : l) if (slots.get(o.id) != null && slots.get(o.id) == TRACK.length - 1) { slots.put(o.id, -1); s = TRACK.length - 1; break; }  // The one that is followed always has a track.
                slots.put(t.id, s < TRACK.length ? s : -1);  // No room: only the number tells of it.
                if (s < TRACK.length) used |= 1 << s;
            }
        }
    }
    private static List<Train> list(Map<String, List<Train>> in, String code) { List<Train> l = in.get(code); if (l == null) in.put(code, l = new ArrayList<>()); return l; }

    /** The station that one on the move is so close to that it could touch a train standing there, as long as they are drawn, or null. */
    private String passes(Train t, float real, float meter) {
        if (zoom() < CARS - 0.5f || t.look == null || t.look.kinds.length == 0 || t.away || t.on == null) return null;
        if (t.on != t.way) return slots.containsKey(t.id) ? t.berthAt : null;  // Its next way is being looked for.
        float gap = t.gap(), whole = Rails.long1(t.look.kinds, real / meter) * meter / real / 1000;
        Rails.Station s = t.ends() ? t.b : t.a;
        return s == null || gap < -EARLY * whole - 0.2f || gap > (SWITCH + 0.5f) * whole ? null : s.one.code;
    }
    private static final float INSIDE = 0.62f, SWITCH = 1.05f, EARLY = 2.2f;  // In lengths of the train: so far from the middle of a station each is on its own track, there the track leaves the line, and from there on one is kept for it.

    /** How many pixels a meter of a train is. real: a meter of this map. */
    private float meter(float real) { return Math.max(FIRST + (METER - FIRST) * Math.max(0, Math.min(1, ((float) zoom() - CARS) / (NEAR - CARS))), real); }

    private final List<Rails.Station> close = new ArrayList<>();  // Those on the screen.
    private Rails closeOf;
    private Rails.Station closeTo;
    private int closeFor = -1;

    private void stations(Canvas c, double zoom, String guest) {
        if (zoom < 6 && !guest.startsWith("V")) return;
        Rails.Station picked = station(guest);
        if (closeFor != m.view() || closeOf != rails || closeTo != picked) {  // They stay the same until the map moves.
            closeFor = m.view(); closeOf = rails; closeTo = picked;
            close.clear();
            for (Rails.Station s : rails.stations) if (s == picked || !m.far(s.x, s.y, 20)) close.add(s);
        }
        for (Rails.Station s : close) {
            boolean chosen = s == picked;
            if (s.twin && !chosen) continue;
            if (zoom < 8 && !chosen && !(at.containsKey(s.code) && at.get(s.code).size() > 1) || !onScreen(s.x, s.y, 20)) continue;
            List<Train> in = this.at.get(s.code);
            int many = in == null ? 0 : in.size();
            float at = x, top = y, r = dot((float) zoom, many, chosen);
            paint.setColor(0xff1b2422);
            c.drawCircle(at, top, r + 1.8f, paint);
            paint.setColor(0xffffffff);
            c.drawCircle(at, top, r, paint);
            paint.setColor(0xff1b2422);
            if (many > 1 && zoom < CARS) m.word(c, String.valueOf(many), at, top + 4.5f, 12, m.medium, INK, 0, 1, true); else c.drawCircle(at, top, r * 0.45f, paint);
            spots.add(new Object[] {s.id(), at, top});
            if ((zoom >= 9.5 || chosen || many > 1) && name(c, many > 1 ? s.name + ", " + many + " trains" : s.name, at, top - Math.max(11, r + 7), chosen ? 15 : 12.5f, 0.9f, chosen)) plates.add(new Object[] {s.id(), m.taken.get(m.taken.size() - 1)});
        }
    }

    /** How large a station is: a little larger the closer the map is, with no step anywhere. One with several trains says how many, until they are drawn themselves. */
    private static float dot(float zoom, int many, boolean chosen) {
        float r = 3 + 2.5f * Math.max(0, Math.min(1, (zoom - 6) / 7));
        if (many > 1) r += (8.5f - r) * Math.max(0, Math.min(1, (CARS + 0.5f - zoom) * 2));
        return chosen ? r + 2 : r;
    }

    /** What is at this place on the screen and nearer than so many pixels, or null. Trains go before stations. */
    String at(float tx, float ty, double near) {
        String best = null;
        double to = Math.min(near, 44);  // Also on a train that moves, with a finger from the side.
        for (Object[] s : spots) {
            boolean stop = ((String) s[0]).startsWith("V");
            double d = Math.hypot((Float) s[1] - tx, (Float) s[2] - ty) + (stop ? 14 : 0);
            if (!stop) {  // Anywhere along it.
                float[][] l = (float[][]) s[3];
                for (int i = 0; l != null && i + 1 < l.length; i++) d = Math.min(d, off(l[i], l[i + 1], tx, ty));
                d = Math.max(0, d - (Float) s[4]);
            }
            if (d < to) { to = d; best = (String) s[0]; }
        }
        if (near > 14 && to > 8) for (Object[] p : plates) { RectF r = (RectF) p[1]; if (tx > r.left - 6 && tx < r.right + 6 && ty > r.top - 6 && ty < r.bottom + 8) return (String) p[0]; }
        return best;
    }

    /** Pixels from there to the line between these two. */
    private static double off(float[] a, float[] b, float tx, float ty) {
        double dx = b[0] - a[0], dy = b[1] - a[1], all = dx * dx + dy * dy, k = all == 0 ? 0 : Math.max(0, Math.min(1, ((tx - a[0]) * dx + (ty - a[1]) * dy) / all));
        return Math.hypot(a[0] + dx * k - tx, a[1] + dy * k - ty);
    }

    // ------------------------------------------------------------ cards

    private Train lastSeen;
    private final List<String> watched = new ArrayList<>();
    private static int rank(Train t) { return t.waiting ? 1 : t.done ? 0 : 2; }
    private static long ends(Train t) { return t.next.isEmpty() ? 0 : t.next.get(t.next.size() - 1).planned; }

    /** Stands for what the card shows. */
    long showing() {
        long halts = m.prefs.stations.isEmpty() || !on() && !m.subway.on() ? 0 : m.prefs.stations.hashCode() * 31L + counted() * 7;
        if (!on()) return halts;
        long k = halts * 31 + m.tracker.guest.hashCode() + source.version * 7L;
        for (String s : m.prefs.rides) k = k * 31 + s.hashCode();
        if (!m.prefs.rides.isEmpty() || mine(m.tracker.guest)) k = k * 31 + System.currentTimeMillis() / 20000;
        Train t = train(m.tracker.guest);
        return t == null ? k : k * 31 + Math.round(t.pace() / 4) * 4L + t.next.size() * 1000L + (t.place.stands ? 1 : 0) + (t.all == null ? 0 : 2) + (t.coming() == null ? 0 : 500);
    }

    String credit() { return on() ? ", Amtraker (amtraker.com)" : ""; }

    private Times.Zone zone(String code) {
        Object z = zones.get(code);
        if (z == null) { Rails.Station s = rails == null ? null : rails.byCode.get(code); z = s == null ? null : Times.at(s.lat, s.lon); zones.put(code, z == null ? "" : z); }
        return z instanceof Times.Zone ? (Times.Zone) z : null;
    }

    private String when(long at, String code) { return at <= 0 ? "" : m.prefs.when(at, zone(code)); }

    private static String span(long ms) { long min = Math.max(0, ms) / 60000; return min < 60 ? min + " min" : min / 60 + " h" + (min % 60 == 0 ? "" : " " + min % 60 + " min"); }

    private static String late(int min) { return min >= 3 ? span(min * 60000L) + " late" : min <= -3 ? span(-min * 60000L) + " early" : "On time"; }

    /** What it is doing, in a few words. */
    private String state(Train t, long now) {
        if (t.done) return "Arrived at " + t.last.name;
        if (t.waiting) return (t.last.departs() > now ? "Leaves " : "Was due to leave ") + when(t.last.departs(), t.last.code);
        if (!t.place.stands && t.coming() != null) return "Next " + t.coming().name;
        if (!t.place.stands) return t.due() == null ? "" : "Next " + t.due().name;
        if (t.at() != null && t.at() == t.due()) return (t.next.size() < 2 ? "Arrived at " : "Stopped at ") + t.due().name;
        if (t.last != null && t.last.here) return t.last.departs() > now ? "Stopped, leaves " + when(t.last.departs(), t.last.code) : "Stopped at " + t.last.name;
        if (t.at() != null) return "Stopped at " + t.at().name;
        Rails.Station near = null;
        double best = Double.MAX_VALUE;
        for (Rails.Station s : rails.stations) { double d = Math.hypot(s.x - t.place.x, s.y - t.place.y); if (d < best) { best = d; near = s; } }
        return near == null ? "Stopped" : t.side != 0 ? "Likely on a siding near " + near.name : "Stopped near " + near.name;
    }

    /** For the search and the settings, by its number: "Next Denver", or what is known of it. */
    /** For the list of the tour's stops: what that very one does now. */
    String doing(String id) { Train t = byId.get(id); return t != null ? state(t, System.currentTimeMillis()) : byId.isEmpty() ? "" : "No longer under way"; }

    String state(String key) {
        Train t = byKey.get(key);
        return !on() ? "" : t == null ? source.answeredAt == 0 ? "" : "Not running now" : state(t, System.currentTimeMillis());
    }

    /** Trains by name or number, those under way first. A number alone is that train, not each that has it in its own: 21 isn't 421. */
    List<Train> like(String typed) {
        String q = Named.plain(typed);
        List<Train> out = new ArrayList<>();
        if (q.isEmpty()) return out;
        boolean number = q.matches("\\d+");
        for (Train t : byKey.values()) if (t.number.equals(q) || !number && q.length() > 1 && Named.plain(t.title()).contains(q)) out.add(t);
        Collections.sort(out, (a, b) -> rank(a) != rank(b) ? rank(b) - rank(a) : a.title().compareTo(b.title()));
        return out;
    }

    /** What the search may offer. Nothing is loaded for it while trains are switched off. */
    List<Named.Thing> things() {
        List<Named.Thing> out = new ArrayList<>();
        if (!on()) { out.add(new Named.Thing("T", "Passenger trains", "Turned off", "Trains", "Trains", "Amtrak", "Brightline", "VIA Rail", "Acela")); return out; }
        long now = System.currentTimeMillis();
        for (Train t : byKey.values()) out.add(new Named.Thing(t.key(), t.title(), rail(t) + " \u00b7 " + state(t, now), "Train " + rail(t) + " " + t.from + " " + t.to, t.number, "Train " + t.number, rail(t) + " " + t.number));
        if (rails == null) return out;
        Map<String, Integer> names = new HashMap<>();
        for (Rails.Station s : rails.stations) if (!s.twin) names.put(s.name, names.containsKey(s.name) ? 2 : 1);
        for (Rails.Station s : rails.stations) if (!s.twin) out.add(new Named.Thing(s.id(), s.name, names.get(s.name) > 1 ? "Train station " + s.code : "Train station", "Station " + s.code));
        return out;
    }

    /** To a train by its number, or a station by its name for the map. */
    void open(String id) {
        if (id.startsWith("V") || id.startsWith("M@")) { m.pick(id); return; }
        Train t = byKey.get(Train.key(id));
        if (t == null || !t.shown(System.currentTimeMillis())) { m.message(t == null ? "That train isn't running now" : t.title() + " hasn't left yet", t == null ? "It shows up here when it sets out" : state(t, System.currentTimeMillis()), false); return; }
        m.pick(t.id);
    }

    /** Trains for the world tour: those on lines people travel for, by day, and the fast ones. */

    private List<Tour.Stop> sights() {
        List<Tour.Stop> out = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (Train t : on() && rails != null ? source.all : new ArrayList<Train>()) {
            boolean fast = rails.fast.contains(t.route);
            if (!fast && !rails.scenic.contains(t.route) || now - t.at > 15 * 60000 || t.sits(now) || t.still > 0 || t.a == null || t.b == null || byKey.get(t.key()) != t) continue;
            double lat = Geo.lat(t.y), lon = Geo.lon(t.x);
            if (!fast && m.scene.dark(lat, lon, now) > 0.5f) continue;
            out.add(new Tour.Stop(t.id, lat, lon, t.title(), t.from + " to " + t.to, t.route));
        }
        return out;
    }

    /** The trains somebody watches. */
    float rows(Canvas c, float top, boolean draw) {
        List<String> halts = new ArrayList<>();
        for (String s : m.prefs.stations) if (s.startsWith("V") ? on() : m.subway.on() && Transit.of(s).there) halts.add(s);
        int rides = on() ? m.prefs.rides.size() : 0, n = rides + halts.size();
        float row = 42, right = m.w - 22;
        int fields = m.tracker.boards.size();
        n = (int) Math.min(n, (m.h - 90 - top - 12 - (fields == 0 ? 0 : fields * 48 + 24)) / row);
        if (n <= 0) return top;
        RectF box = new RectF(right - 270, top, right, top + n * row + 12);
        m.taken.add(new RectF(box));
        if (!draw) return box.bottom + 12;
        m.panel(c, box, 28);
        long now = System.currentTimeMillis();
        for (int i = 0; i < n; i++) {
            RectF area = new RectF(box.left + 6, top + 6 + i * row, box.right - 6, top + 6 + (i + 1) * row);
            if (i >= rides) {
                final String halt = halts.get(i - rides), id = Prefs.first(halt);
                row(c, halt.substring(id.length() + 1), id, area, busy(id), () -> m.pick(id));
                continue;
            }
            String s = m.prefs.rides.get(i);
            final String key = s.substring(0, s.indexOf(' '));
            Train t = byKey.get(key);
            String state = t == null ? source.answeredAt == 0 ? "" : "Not running" : t.done ? "Arrived" : t.waiting ? m.prefs.when(t.last.departs(), null) : t.place.stands ? "Stopped" : late(t.late(now));
            row(c, s.substring(s.indexOf(' ') + 1) + " " + number(key), t == null ? "" : t.id, area, state, () -> open(key));
        }
        return box.bottom + 12;
    }

    private final Map<String, String> counts = new HashMap<>();
    private long countsOf;
    /** Another number whenever stations have to be counted again. */
    private long counted() { return (System.currentTimeMillis() / 10000 * 31 + source.version) * 31 + m.subway.version() + (on() ? 1 : 0) + (m.subway.on() ? 2 : 0) + (rails == null ? 0 : 4) + (news.places.isEmpty() ? 0 : 8); }

    /** As below, but counted every 10 seconds only: it goes through all trains, and the list is drawn more often than that. */
    private String busy(String id) {
        if (countsOf != counted()) { countsOf = counted(); counts.clear(); }
        String s = counts.get(id);
        if (s == null) counts.put(id, s = count(id));
        return s;
    }

    /** "2 here", "3 on the way" or "Quiet", for the list. Nobody asks for a city's trains only for this: until they are known it says which city. */
    String count(String id) {
        int here = 0, due = 0;
        String metro = id;
        if (id.startsWith("V")) {
            Rails.Station s = station(id);
            if (s == null || source.answeredAt == 0) return "";
            long now = System.currentTimeMillis();
            for (Train t : source.all) {
                if (!t.shown(now)) continue;
                Train.Stop in = t.at();
                if (in != null && same(in.code, s)) { here++; continue; }
                if (!t.done) for (Train.Stop p : t.next) if (same(p.code, s)) { due++; break; }
            }
            metro = m.subway.on() ? news.twin(s) : "";
        }
        int[] more = metro.isEmpty() ? null : m.subway.busy(metro);
        if (more == null && !id.startsWith("V")) return Transit.of(id).name;
        if (more != null) { here += more[0]; due += more[1]; }
        return here > 0 ? here + " here" : due > 0 ? due + " on the way" : "Quiet";
    }

    /** "2162" of "T2162", and "5168" of "Tb5168". */
    static String number(String key) { int i = 1; while (i < key.length() - 1 && !Character.isDigit(key.charAt(i))) i++; return key.substring(i); }

    private void row(Canvas c, String name, String id, RectF area, String state, final Runnable go) {
        final boolean on = !id.isEmpty() && m.tracker.guest.equals(id);
        float base = area.centerY() + 6;
        if (on || m.held(area.centerX(), area.centerY())) {
            paint.setColor(on ? 0xffffffff : 0x33ffffff);
            c.drawRoundRect(area, 22, 22, paint);
        }
        float room = area.width() - 32, wide = Math.min(m.measure(state, 14, m.regular), room * 0.56f);
        m.say(c, m.fit(name, 17, m.medium, room - wide - 10), area.left + 16, base, 17, on ? INK : TEXT, m.medium);
        m.aside(c, m.fit(state, 14, m.regular, wide + 1), area.right - 16, base - 1, 14, on ? INK : SOFT, m.regular);
        m.buttons.add(new MapView.Button(area, () -> { if (on) m.tracker.stopGuest(); else go.run(); }));
    }

    void card(Canvas c, boolean draw) {
        if (!m.tracker.guest.equals(pagesOf)) { pagesOf = m.tracker.guest; every = false; page[0] = page[1] = page[2] = 0; }
        Train t = train(m.tracker.guest);
        if (t != null) { if (every && t.all != null) stops(c, t, draw); else trainCard(c, t, draw); return; }
        Rails.Station s = station(m.tracker.guest);
        City.Stop city = m.subway.beside(s);
        if (city != null) m.subway.board(c, city, "V" + s.code, s.name, leaving(s), draw); else if (s != null) stationCard(c, s, draw);
    }

    private String pagesOf = "";
    private boolean every;                     // All stops are shown instead of the picture.
    private final int[] page = new int[3];     // Which come first, where there are more than fit: here, coming, all stops.

    private static final float STEP = 26;

    private void trainCard(Canvas c, final Train t, boolean draw) {
        final long now = System.currentTimeMillis();
        long slip = t.slip(now);
        List<Train.Stop> some = new ArrayList<>();
        if (t.last != null) some.add(t.last);
        int end = t.next.size() - 1;
        for (int i = 0; i < Math.min(3, end); i++) some.add(t.next.get(i));
        if (end >= 0) some.add(t.next.get(end));
        float wide = Math.min(404, m.w - 44), left = 22, inner = wide - 48, body = 76 + 30 + 18 + 76;
        List<String[]> times = new ArrayList<>();
        for (Train.Stop s : some) { String[] h = Times.halves(time(t, s, slip, now)); times.add(h); body += STEP + (h[1] == null ? 0 : 15); }
        if (t.all != null) body += STEP;
        while (some.size() > 2 && 18 + Scene.TALL - 90 + body + 40 + 168 > m.h) {  // On to the next one and the last: the clock is above.
            int i = some.size() - 2;
            some.remove(i);
            body -= STEP + (times.remove(i)[1] == null ? 0 : 15);
        }
        float less = Math.max(0, Math.min(90, 18 + Scene.TALL + body + 40 + 168 - m.h)), high = Scene.TALL - less, tall = 18 + high + body, top = m.h - tall - 40;
        RectF box = new RectF(left, top, left + wide, top + tall);
        m.taken.add(new RectF(box));
        if (!draw) return;
        m.panel(c, box, 36);
        float pace = t.pace();
        boolean guess = t.place.guess || t.speed < 0 || now - t.at > 150000 || Math.abs(pace - t.speed) > 8;
        String big = t.done ? "Arrived" : t.place.stands ? "Stopped" : Math.round(pace / (m.prefs.miles ? 1.609344f : 1)) + (m.prefs.miles ? " mph" : " km/h");
        boolean called = !t.said.trim().isEmpty();
        String two = t.place.stands && t.still > 0 && now - t.still > 2 * 60000 ? "For " + span(now - t.still) : t.place.stands ? "" : guess ? "Estimated" : "Reported";
        scene.show(rails, t);
        m.scene.show(scene, t, new String[] {big, late(t.late(now)), two}, left + (wide - Scene.WIDE) / 2, top + 18, less);
        float x = left + 24, y = top + 18 + high + 28;
        m.say(c, m.fit(t.title(), 28, m.medium, inner), x, y, 28, TEXT, m.medium);
        m.say(c, m.fit(rail(t) + " \u00b7 " + t.from + " to " + t.to, 16, m.regular, inner), x, y + 25, 16, SOFT, m.regular);
        String says = called ? t.said.charAt(0) + t.said.substring(1).toLowerCase(java.util.Locale.US) : state(t, now);
        m.say(c, m.fit(says, 17, m.medium, inner), x, y + 52, 17, called ? 0xffffc46b : TEXT, m.medium);
        y += 82;
        for (int i = 0; i < some.size(); i++) {
            stop(c, t, some.get(i), times.get(i), x, y, inner, now, i == some.size() - 1 && i > 1 && end > some.size() - (t.last == null ? 1 : 2));
            y += STEP + (times.get(i)[1] == null ? 0 : 15);
        }
        if (t.all != null) {
            String more = "All " + t.all.size() + " stops";
            m.say(c, more, x + 20, y, 16, SEA, m.medium);
            m.buttons.add(new MapView.Button(new RectF(x - 8, y - 20, x + 32 + m.measure(more, 16, m.medium), y + 12), () -> { every = true; page[2] = 0; for (int i = 0; i < t.all.size(); i++) if (t.last != null && t.all.get(i).code.equals(t.last.code)) page[2] = i; m.panels.invalidate(); }));
        }
        long old = Math.max(0, now - t.at) / 60000;
        String word = (old < 1 ? "Reported just now" : "Reported " + (old < 60 ? old + " min ago" : "over an hour ago")) + (t.look == null || t.look.text.isEmpty() ? "" : ". Usually " + t.look.text);
        m.say(c, m.fit(word, 12.5f, m.regular, inner), x, top + tall - 80, 12.5f, 0xffaeb7b5, m.regular);
        final boolean on = m.prefs.rides(t.key());
        float half = (inner - 10) / 2, foot = top + tall - 68;
        m.textButton(c, on ? "Watching \u2713" : "Watch", new RectF(x, foot, x + half, foot + 48), false, () -> watch(t, !on));
        m.textButton(c, "Close", new RectF(x + half + 10, foot, x + inner, foot + 48), true, m.tracker::stopGuest);
    }

    private static final int SEA = 0xff8fd0e8;

    private static String rail(Train t) { return t.provider.equals("Via") ? "VIA Rail" : t.provider; }

    /** When it is or was at a stop, as it is expected by now. */
    private String time(Train t, Train.Stop s, long slip, long now) {
        if (s == t.last && s.here && !t.done) return s.departs() <= 0 ? "" : (s.departs() > now ? "Leaves " : "Was due out ") + when(s.departs(), s.code);
        long at = s.comes > 0 ? s.comes : s.planned;
        return at <= 0 ? "" : s == t.last || s.left ? when(at, s.code) : when(at + slip, s.code);
    }

    private void stop(Canvas c, Train t, Train.Stop s, String[] time, float x, float y, float inner, long now, boolean gap) {
        boolean past = s != t.coming() && (s.left || s == t.last);
        if (s != t.last || !t.place.stands) { paint.setColor(past ? 0xff7f8a88 : 0x66ffffff); if (past || gap) for (int i = 0; i < (gap ? 3 : 1); i++) c.drawCircle(x + 5, y - 5 - (gap ? 12 - i * 6 : 0), gap ? 1.6f : 3.4f, paint); }
        paint.setColor(s == t.last && t.place.stands && s.here ? SEA : past ? 0xff7f8a88 : 0xffffffff);
        if (!gap) c.drawCircle(x + 5, y - 5, s == t.last && s.here ? 5 : 3.4f, paint);
        else c.drawCircle(x + 5, y - 2, 3.4f, paint);
        float wide = m.measure(time[0], 14.5f, m.regular);
        m.say(c, m.fit(s.name, 16, m.medium, inner - 28 - wide), x + 20, y, 16, past && !s.here ? SOFT : TEXT, m.medium);
        m.aside(c, time[0], x + inner, y, 14.5f, SOFT, m.regular);
        if (time[1] != null) m.aside(c, time[1], x + inner, y + 15, 12.5f, 0xffaeb7b5, m.regular);
    }

    /** Every stop, some at a time. */
    private void stops(Canvas c, final Train t, boolean draw) {
        final long now = System.currentTimeMillis();
        float wide = Math.min(404, m.w - 44), left = 22, inner = wide - 48, row = 42;
        final int many = t.all.size(), fit = Math.max(4, Math.min(many, (int) ((m.h - 40 - 168 - 90 - 76) / row)));
        page[2] = Math.max(0, Math.min(page[2], many - fit));
        final int from = page[2];
        float tall = 90 + fit * row + 76, top = m.h - tall - 40, x = left + 24, y = top + 44;
        RectF box = new RectF(left, top, left + wide, top + tall);
        m.taken.add(new RectF(box));
        if (!draw) return;
        m.panel(c, box, 36);
        m.say(c, m.fit(t.title(), 26, m.medium, inner), x, y, 26, TEXT, m.medium);
        m.say(c, from + 1 + " to " + (from + fit) + " of " + many + " stops", x, y + 24, 15, SOFT, m.regular);
        y += 24 + 34;
        long slip = t.slip(now);
        for (int i = from; i < from + fit; i++, y += row) {
            Train.Stop s = t.all.get(i);
            stop(c, t, s, Times.halves(time(t, s, slip, now)), x, y, inner, now, false);
            int late = Math.round((s.late() + (s.left ? 0 : slip)) / 60000f);
            if (Math.abs(late) >= 3) m.say(c, late(late), x + 20, y + 15, 12.5f, 0xffaeb7b5, m.regular);
        }
        float part = (inner - 20) / 3, foot = top + tall - 68;
        m.textButton(c, "Earlier", new RectF(x, foot, x + part, foot + 48), false, () -> { page[2] = Math.max(0, from - fit); m.panels.invalidate(); });
        m.textButton(c, "Later", new RectF(x + part + 10, foot, x + 2 * part + 10, foot + 48), false, () -> { page[2] = Math.min(many - fit, from + fit); m.panels.invalidate(); });
        m.textButton(c, "Back", new RectF(x + 2 * part + 20, foot, x + inner, foot + 48), true, () -> { every = false; m.panels.invalidate(); });
    }

    private void watch(Train t, boolean on) {
        if (on && m.prefs.rides.size() >= Prefs.MAX_TRAINS) { m.message("Already watching " + Prefs.MAX_TRAINS + " trains", "Remove one in Settings, under Trains", false); return; }
        m.prefs.ride(t.key(), t.name(), on);
        if (on) m.tracker.hold(t.id); else m.tracker.unwatched(t.id);
        m.message(on ? "Watching " + t.title() : "No longer watching " + t.title(), on ? "The map follows it whenever it runs" : "It's off your list", false);
        m.panels.invalidate();
    }

    /** The trains that leave there, for the card of a station that a city's own trains share: when, where to, and what a tap does. */
    private List<Object[]> leaving(Rails.Station s) {
        List<Object[]> out = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (final Train t : source.all) {
            Train.Stop in = t.at(), stop = in != null && same(in.code, s) ? in : null;
            if (t.done || !t.shown(now)) continue;
            for (Train.Stop p : t.next) if (stop == null && same(p.code, s)) stop = p;
            if (stop == null || !t.next.isEmpty() && stop == t.next.get(t.next.size() - 1)) continue;  // It ends there.
            long at = stop == in ? Math.max(stop.departs(), now) : Math.max(stop.departs(), stop.comes > 0 ? stop.comes : stop.planned) + t.slip(now);
            if (at > 0) out.add(new Object[] {at, t.title() + " to " + t.to, (Runnable) () -> m.pick(t.id)});
        }
        return out;
    }

    private void stationCard(Canvas c, final Rails.Station s, boolean draw) {
        final long now = System.currentTimeMillis();
        final List<Object[]> here = new ArrayList<>(), due = new ArrayList<>();  // Train, and when it leaves or comes.
        for (Train t : source.all) {
            Train.Stop in = t.at();
            if (in != null && same(in.code, s) && (in != t.last || !t.done || t.shown(now))) { (t.waiting && !t.shown(now) ? due : here).add(new Object[] {t, t.done ? 0L : in.departs()}); continue; }
            for (Train.Stop p : t.next) if (same(p.code, s) && t.shown(now)) { due.add(new Object[] {t, (p.comes > 0 ? p.comes : p.planned) + (p == t.due() ? t.slip(now) : 0)}); break; }
        }
        java.util.Comparator<Object[]> first = (a, b) -> Long.compare((Long) a[1], (Long) b[1]);
        Collections.sort(here, first);
        Collections.sort(due, first);
        float row = 40;
        int room = Math.max(4, (int) ((m.h - 40 - 168 - 88 - 30 - 14 - 30 - 20 - 62) / row)), ins = Math.min(here.size(), Math.max(room - due.size(), room / 2)), dues = Math.min(due.size(), room - Math.max(1, ins));
        float wide = Math.min(404, m.w - 44), left = 22, inner = wide - 48, tall = 84 + 30 + Math.max(1, ins) * row + 14 + 30 + Math.max(1, dues) * row + 20 + 62, top = m.h - tall - 40, x = left + 24;
        RectF box = new RectF(left, top, left + wide, top + tall);
        m.taken.add(new RectF(box));
        if (!draw) return;
        m.panel(c, box, 36);
        m.say(c, m.fit(s.name, 30, m.medium, inner - 44), x, top + 50, 30, TEXT, m.medium);
        m.cross(c, left + wide - 40, top + 38, false, m.tracker::stopGuest);
        float y = part(c, "At the station", here, 0, ins, s, x, top + 84, inner, row) + 14;
        part(c, "Next trains", due, 1, dues, s, x, y, inner, row);
        watchButton(c, "V" + s.code, s.name, new RectF(x, top + tall - 66, x + inner, top + tall - 18));
    }

    private float part(Canvas c, String title, List<Object[]> all, final int which, final int fit, Rails.Station s, float x, float y, float inner, float row) {
        final int many = all.size();
        if (page[which] >= many) page[which] = 0;
        final int from = page[which];
        m.say(c, title + (many > fit ? " (" + many + ")" : ""), x, y + 14, 15, SOFT, m.regular);
        if (many > fit) {
            String more = from + 1 + " to " + Math.min(many, from + fit) + ", show more";
            m.aside(c, more, x + inner, y + 14, 15, SEA, m.medium);
            m.buttons.add(new MapView.Button(new RectF(x + inner - m.measure(more, 15, m.medium) - 12, y - 12, x + inner + 12, y + 28), () -> { page[which] = from + fit >= many ? 0 : from + fit; m.panels.invalidate(); }));
        }
        y += 30;
        if (many == 0) m.say(c, which == 0 ? "No train right now" : "None that is under way", x, y + 26, 17, TEXT, m.regular);
        for (int i = from; i < Math.min(many, from + fit); i++) {
            final Train t = (Train) all.get(i)[0];
            long at = (Long) all.get(i)[1];
            boolean shown = t.shown(System.currentTimeMillis());
            row(c, t.title() + (t.done || t.to.equals(s.name) ? " from " + t.from : " to " + t.to), t.id, new RectF(x - 12, y + (i - from) * row, x + inner + 12, y + (i - from + 1) * row), t.done || t.at() != null && t.at() == t.due() && t.next.size() < 2 ? "Arrived" : at <= 0 ? "" : m.prefs.when(at, zone(s.code)), () -> { if (shown) m.pick(t.id); else open(t.id); });
        }
        return y + Math.max(1, fit) * row;
    }
}
