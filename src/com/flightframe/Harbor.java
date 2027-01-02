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
 * Cruise ships and their ports on the map, in the list and on a card. Part of MapView, in the same units. Main thread only.
 * What is followed has a name, as for Space: B and the ship's number, or D and the port's code.
 */
final class Harbor {
    private static final int TEXT = MapView.TEXT, SOFT = MapView.SOFT, INK = MapView.INK, SEA = 0xff8fd3e8;
    private static final float GONE = MapView.GONE, NEAR = 13.3f;  // From this zoom on ships in a port lie at their piers with their names.
    private static final int MANY = 40;  // With more than that on the screen nobody sees each of them move.
    private static final float FIRST = 11, FULL = 14.3f;  // They lie there from the first of these on, small and without a name, and at the second none is smaller than SHORT. Farther out they are over the anchor.
    private static final int SHORT = 60;
    private static final long SHIP_MS = 3 * Ship.HOUR, PORT_MS = 20 * 60000, LOOK_MS = 5 * 60000, CHART_MS = 60000;

    private final MapView m;
    final Ships source;
    final ShipArt art;
    private volatile Sea chart;               // Where there is land, once it was read.
    private volatile Object chartOf;         // The livery file it goes with.
    private volatile long chartAt;           // When a way was last looked for on it.
    private boolean charted;
    private Ship nearFor;                     // Whose distances were worked out last, for which place, and how far the nearest port and land were, in km.
    private double nearLat, nearLon, nearPort, nearLand;
    private final PortNews news;
    private final SeaArt sea = new SeaArt();  // For the cards of ports.
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG), image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Matrix turn = new Matrix();
    private final Map<Ship, Ship.Place> places = new HashMap<>();
    private final Map<Ship.Port, List<Ship>> lying = new HashMap<>();
    private long tickAt, placedAt;
    private int placedFor = -1, heardFor = -1;
    private String was = "";

    Harbor(Context context, MapView m) {
        this.m = m;
        news = new PortNews(m.prefs, new Teller());
        final Context app = context.getApplicationContext();
        source = new Ships(m.prefs, m.tracker.feed::askShips, () -> {
            Object now = Tables.mark();
            Sea c = chart;
            chartAt = SystemClock.elapsedRealtime();
            if (c != null && chartOf == now) return c;
            chartOf = now;
            try { chart = c = new Sea(app.getAssets().open("coast.bin"), lanes(app)); } catch (IOException e) { Log.w("FlightFrame", "coast", e); }
            return c;
        });
        art = new ShipArt(app, m.medium, () -> { m.refresh(); m.panels.invalidate(); });
    }

    /** Those in the livery file, or else the app's own. */
    static List<String[]> lanes(Context c) throws IOException {
        List<String[]> l = Tables.of("lane");
        if (!l.isEmpty()) return l;
        l = new ArrayList<>();
        try (java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(c.getAssets().open("lanes.txt"), "UTF-8"))) { for (String s; (s = in.readLine()) != null; ) if (!s.startsWith("#") && s.contains("\t")) l.add(s.split("\t")); }
        return l;
    }

    /** What is told of watched ports. */
    private final class Teller implements PortNews.Host {
        @Override public boolean reading() { return m.reading(); }
        @Override public void tell(String port, String title, String detail, boolean horn) {
            m.portNews(port, title, detail);
            if (horn && m.tracker.sounds != null) m.tracker.sounds.ship();
        }
    }

    /** Ships that were added by hand and aren't in the livery file. */
    private void own() {
        for (String s : m.prefs.fleet) {
            int cut = s.indexOf(' ');
            try { if (cut > 0) Ship.add(Long.parseLong(s.substring(0, cut)), s.substring(cut + 1)); } catch (NumberFormatException e) { }
        }
    }

    static boolean mine(String id) { return id.startsWith("B") || id.startsWith("D"); }

    boolean on() { return m.prefs.ships && m.prefs.hasHome; }

    Ship ship(String id) { try { return id != null && id.startsWith("B") && on() ? Ship.of(Long.parseLong(id.substring(1))) : null; } catch (NumberFormatException e) { return null; } }
    Ship.Port port(String id) { return id == null || !id.startsWith("D") || !on() ? null : id.equals("D" + Party.CODE) ? Party.port() : Ship.port(id.substring(1)); }

    Ship.Place place(Ship s) {
        Ship.Place p = places.get(s);
        long now = System.currentTimeMillis();
        return p != null ? p : Party.place(s, s.place(now), now, source.answeredAt);
    }

    private Ship sought;       // Asked for in the search before anything was heard of it: the map goes there once it is.
    private long soughtAt;
    private static final long SEEK_MS = 2 * 60000;

    /** Goes to a ship, from the search or the settings. */
    void open(String id) {
        sought = null;
        Ship s = ship(id);
        if (s == null) return;
        if (s.at == 0 && place(s).how == Ship.LOST) { sought = s; soughtAt = SystemClock.elapsedRealtime(); }
        if (place(s).how == Ship.LOST) { m.message(s.at == 0 ? "Looking for " + s.name : s.name + " hasn't been heard lately", s.at == 0 ? "Its place isn't known yet" : "Last heard " + ago(s) + ". It comes back once somebody hears it", false); return; }
        m.pick(id);
    }

    /** Goes to the ship that was searched for, unless somebody has touched the map since. */
    private void seek() {
        if (sought == null) return;
        long real = SystemClock.elapsedRealtime();
        Ship s = Ship.of(sought.ids[0]);  // Another livery file may have come.
        boolean heard = s != null && place(s).how != Ship.LOST;
        if (s == null || m.tracker.touchedAt > soughtAt || !heard && real - soughtAt > SEEK_MS) {
            if (s != null && m.tracker.touchedAt <= soughtAt) m.message(s.name + " hasn't been heard lately", "Last heard " + ago(s) + ". It comes back once somebody hears it", false);
            sought = null;
        } else if (heard) open(s.id());
    }

    // ------------------------------------------------------------ time

    // A ship that turns out to be somewhere else than it was drawn sails over there, calmly and over water, instead of jumping.
    private static final class Glide {
        double[][] at;          // From where it was drawn to where it is.
        double[] far;           // In km, from the first.
        float course, to, now;  // How it lay, will lie, and lies.
        double done;            // From 0 to 1.
        long drawn, least;      // It takes that long at least.
        boolean steps, fades;   // It only goes on as it did; or it can't be sailed there, so it fades out here and in there.
        double km() { return far[far.length - 1]; }
    }

    private static final long STEP_MS = 1000, GLIDE_MS = 5000, SLOW_MS = 60000, FADE_MS = 1600;  // SLOW: the second a km, for a short way: a ship that is seen to turn or cast off isn't whisked away.
    private static final double CALM = 16, LONGEST_MS = 75000, TURNS = 25;  // Pixels a second on the screen, whatever the zoom; what would take longer fades. And degrees a second.
    private final Map<Ship, Glide> glides = new HashMap<>();

    /** Whether one moves so fast that the map has to be drawn as often as it can. */
    boolean gliding() { for (Glide g : glides.values()) if (!g.steps) return true; return false; }

    private static double turn(double from, double to) { double d = (to - from) % 360; return d > 180 ? d - 360 : d < -180 ? d + 360 : d; }

    /** before: where they were drawn a moment ago. */
    private void glide(Map<Ship, Ship.Place> before, long now, long real, double passed) {
        for (Map.Entry<Ship, Ship.Place> e : before.entrySet()) if (!hidden.contains(e.getKey())) glide(e.getKey(), e.getValue(), real, passed);
        for (java.util.Iterator<Ship> i = hidden.iterator(); i.hasNext(); ) {
            Ship s = i.next();
            if (source.waits(s, now)) continue;
            i.remove();
            Ship.Place p = places.get(s);
            if (p == null || p.how == Ship.LOST || !put(p)) continue;
            Glide g = new Glide();  // It fades in where it is.
            g.course = g.to = g.now = p.course; g.drawn = real; g.least = FADE_MS; g.fades = true; g.done = 0.5;
            g.at = new double[][] {{p.lat, p.lon}, {p.lat, p.lon}};
            measure(g);
            glides.put(s, g);
        }
        if (!source.placed && !source.late()) hidden.addAll(Ship.all);  // Once shown, it stays.
        for (Ship s : Ship.all) s.found = false;
    }

    private final java.util.Set<Ship> hidden = new java.util.HashSet<>();  // Since the start, until it is known where they are.

    boolean waits(Ship s) { return hidden.contains(s); }

    /** Those of a port that are shown. */
    private List<Ship> out(List<Ship> in) {
        if (in == null || hidden.isEmpty()) return in;
        List<Ship> l = new ArrayList<>();
        for (Ship s : in) if (!waits(s)) l.add(s);
        return l;
    }

    /** a: where it was drawn, so many milliseconds ago. */
    private void glide(Ship s, Ship.Place a, long real, double passed) {
        Ship.Place b = places.get(s);
        if (b == null || a.how == Ship.LOST || b.how == Ship.LOST) { glides.remove(s); return; }
        Glide g = glides.get(s);
        if (g != null && !g.steps) {  // Under way already: only where to has changed a little.
            double[] end = g.at[g.at.length - 1];
            if (Geo.km(end[0], end[1], b.lat, b.lon) < 0.3) { g.at[g.at.length - 1] = new double[] {b.lat, b.lon}; g.to = b.course; measure(g); return; }
        }
        glides.remove(s);
        double km = Geo.km(a.lat, a.lon, b.lat, b.lon), bent = Math.abs(turn(a.course, b.course));
        boolean seen = put(a.lat, a.lon);
        float px = x, py = y;
        seen |= put(b.lat, b.lon);
        if (!seen) return;  // Nobody would see it.
        double off = Math.hypot(x - px, y - py);
        boolean turns = km < 2 && zoom() > FIRST && bent > 10;
        if (!turns && off < 0.3) return;
        g = new Glide();
        g.course = g.now = a.course; g.to = b.course; g.drawn = real;
        g.at = new double[][] {{a.lat, a.lon}, {b.lat, b.lon}};
        if (!turns && (km < 0.05 || off <= 4 || km < passed / 3600000 * 45)) { g.steps = true; g.least = STEP_MS; }
        else {
            g.least = km > 2 ? GLIDE_MS : Math.max(GLIDE_MS, Math.min(SLOW_MS, (long) (Math.max(km, bent / 270) * SLOW_MS)));
            double[][] way = over(a, b, km);
            if (way != null) g.at = way;
            // One that turns out to be behind doesn't sail backward for miles.
            boolean back = km > 0.5 && a.how == Ship.SAILING && way != null && Math.abs(turn(a.course, Geo.bearing(a.lat, a.lon, way[1][0], way[1][1]))) > 100;
            g.fades = off > 12 && (way == null || back || s.found);
        }
        measure(g);
        glides.put(s, g);
    }

    private static void measure(Glide g) {
        g.far = new double[g.at.length];
        for (int i = 1; i < g.far.length; i++) g.far[i] = g.far[i - 1] + Geo.km(g.at[i - 1][0], g.at[i - 1][1], g.at[i][0], g.at[i][1]);
    }

    /** From one place to the other over water, along the way that it was or is on, or null when nobody knows one. */
    private double[][] over(Ship.Place a, Ship.Place b, double km) {
        if (a.way != null) {  // It is farther on.
            double to = nearest(a.way, a.gone, Math.min(a.way.length(), a.gone + 2.5 * km + 1), b);
            if (to > a.gone && beside(a.way, to, b, km)) return part(a, a.way, a.gone, to, b);
        }
        if (b.way != null) {  // Or it is on that way now, and was drawn beside it or at its start.
            double from = nearest(b.way, Math.max(0, b.gone - 2.5 * km - 1), b.gone, a);
            if (from < b.gone && beside(b.way, from, a, km)) return part(a, b.way, from, b.gone, b);
        }
        boolean open = a.in == null && b.in == null && !a.inside && !b.inside;
        Sea c = chart;
        if (km <= 2 || open && km <= 5 || c != null && c.clear(a.lat, a.lon, b.lat, b.lon)) return new double[][] {{a.lat, a.lon}, {b.lat, b.lon}};
        return null;
    }

    private static boolean beside(Sea.Way w, double at, Ship.Place p, double km) { double[] o = w.after(at); return Geo.km(o[0], o[1], p.lat, p.lon) <= Math.max(0.3, Math.min(5, 0.25 * km)); }

    /** How far along the way it comes closest to there. */
    private static double nearest(Sea.Way w, double from, double to, Ship.Place p) {
        double best = from, least = Double.MAX_VALUE;
        for (int i = 0; i <= 60; i++) {
            double at = from + (to - from) * i / 60, off;
            double[] o = w.after(at);
            if ((off = Geo.km(o[0], o[1], p.lat, p.lon)) < least) { least = off; best = at; }
        }
        return best;
    }

    private static double[][] part(Ship.Place a, Sea.Way w, double from, double to, Ship.Place b) {
        int n = (int) Math.max(2, Math.min(40, (to - from) / 0.1));
        double[][] at = new double[n + 1][];
        at[0] = new double[] {a.lat, a.lon};
        for (int i = 1; i < n; i++) at[i] = w.after(from + (to - from) * i / n);
        at[n] = new double[] {b.lat, b.lon};
        return at;
    }

    private void glided(long real) {
        double perPx = Geo.kmPerPx(m.centerLat(), zoom());
        for (java.util.Iterator<Map.Entry<Ship, Glide>> i = glides.entrySet().iterator(); i.hasNext(); ) {
            Map.Entry<Ship, Glide> e = i.next();
            Glide g = e.getValue();
            Ship.Place p = places.get(e.getKey());
            if (p == null) { i.remove(); continue; }
            // By the zoom of now: a tap brings a new place and the map closer at the same time.
            double takes = g.steps ? STEP_MS : Math.max(g.least, g.km() / perPx / CALM * 1000), passed = Math.min(2500, Math.max(0, real - g.drawn));
            g.drawn = real;
            if (!g.steps && !g.fades && takes * (1 - g.done) > LONGEST_MS) {  // From where it is by now.
                double[] o = on(g, g.done * g.done * (3 - 2 * g.done));
                g.at = new double[][] {o, g.at[g.at.length - 1]}; g.course = g.now; g.done = 0; g.fades = true;
                measure(g);
            }
            if (g.fades) takes = FADE_MS;
            g.done += passed / takes;
            p.shown = 1;
            if (g.done >= 1) { i.remove(); p.lat = g.at[g.at.length - 1][0]; p.lon = g.at[g.at.length - 1][1]; p.course = g.to; continue; }
            if (g.fades) {
                p.shown = (float) Math.abs(1 - 2 * g.done);
                double[] there = g.at[g.done < 0.5 ? 0 : g.at.length - 1];
                p.lat = there[0]; p.lon = there[1]; p.course = g.done < 0.5 ? g.course : g.to;
                continue;
            }
            double k = g.steps ? g.done : g.done * g.done * (3 - 2 * g.done);
            double[] o = on(g, k);
            p.lat = o[0]; p.lon = o[1];
            if (g.steps || g.km() < 0.5 || g.at.length == 2 && g.km() <= 2) g.now = (float) ((g.course + turn(g.course, g.to) * k + 360) % 360);
            else {  // The bow follows the way, and at the end it lies as it was heard.
                double most = TURNS * passed / 1000, by = turn(g.now, g.done > 0.85 ? g.to : o[2]);
                g.now = (float) ((g.now + Math.max(-most, Math.min(most, by)) + 360) % 360);
            }
            p.course = g.now;
        }
    }

    /** Where it is after this part of the way, and where that leads. */
    private static double[] on(Glide g, double k) {
        double km = g.km() * k;
        int i = 1;
        while (i < g.far.length - 1 && g.far[i] < km) i++;
        double[] a = g.at[i - 1], b = g.at[i];
        double part = g.far[i] > g.far[i - 1] ? Math.min(1, (km - g.far[i - 1]) / (g.far[i] - g.far[i - 1])) : 1;
        return new double[] {a[0] + (b[0] - a[0]) * part, a[1] + turn(a[1], b[1]) * part, Geo.bearing(a[0], a[1], b[0], b[1])};
    }

    /** Close in, those under way that can be seen are moved on every second, not every ten. */
    private void onward(Ship followed, long now, long real) {
        if (zoom() < FIRST && followed == null) return;
        List<Ship> all = new ArrayList<>();
        for (Map.Entry<Ship, Ship.Place> e : places.entrySet()) if (e.getKey() != followed && e.getValue().how == Ship.SAILING && put(e.getValue())) all.add(e.getKey());
        if (all.size() > MANY && zoom() < FIRST) all.clear();
        if (followed != null && places.containsKey(followed)) all.add(followed);
        for (Ship s : all) {
            Ship.Place a = places.get(s);
            if (a.how != Ship.SAILING) continue;
            Ship.Place b = s.place(now);
            if (b.how != Ship.SAILING) continue;  // With the others, as the port has to know.
            places.put(s, b);
            glide(s, a, real, 1000);
        }
    }

    /** Called for every drawing. */
    void tick(long now) {
        work(now);
        if (!glides.isEmpty()) glided(SystemClock.elapsedRealtime());
    }

    private void work(long now) {
        if (now / 1000 == tickAt) return;
        tickAt = now / 1000;
        Tracker t = m.tracker;
        if (!on()) {
            if (!places.isEmpty()) { places.clear(); lying.clear(); glides.clear(); hidden.clear(); placedFor = -1; }
            chart = null; charted = false;
            sought = null;
            if (mine(t.guest)) t.guestOver("Cruise ships are turned off");
            return;
        }
        own();
        source.busy = busy(now);
        source.shown = shown();
        source.waiting = waiting();
        source.tick(now, sought != null ? sought : ship(t.guest));
        t.sailing = source.late();
        // It takes some megabytes, and ways are looked for all at once, every 15 minutes. A ship that is followed needs it for how close to look.
        if (chart != null && ship(t.guest) == null && SystemClock.elapsedRealtime() - chartAt > CHART_MS) { chart = null; charted = false; }
        if (placedFor != Ship.version + source.version * 1000 || now / 1000 % 10 == 0 || !hidden.isEmpty() && source.late()) {
            placedFor = Ship.version + source.version * 1000;
            long real = SystemClock.elapsedRealtime();
            long placed = placedAt;
            Map<Ship, Ship.Place> before = real - placedAt < 30000 ? new HashMap<>(places) : new HashMap<Ship, Ship.Place>();
            placedAt = real;
            places.clear();
            lying.clear();
            for (Ship s : Ship.all) {
                s.onward(now);
                Ship.Place p = Party.place(s, s.place(now), now, source.answeredAt);
                places.put(s, p);
                if (p.in == null || p.how == Ship.LOST) continue;
                List<Ship> l = lying.get(p.in);
                if (l == null) lying.put(p.in, l = new ArrayList<>());
                l.add(s);
            }
            if (lying.containsKey(Party.port())) Party.few(lying.get(Party.port()), places);
            for (Map.Entry<Ship.Port, List<Ship>> e : lying.entrySet()) Ship.tie(e.getKey(), e.getValue(), places);
            if (lying.containsKey(Party.port())) Party.anchor(lying.get(Party.port()), places);
            glide(before, now, real, real - placed);
            source.placed = source.opened;
        } else onward(ship(t.guest), now, SystemClock.elapsedRealtime());
        if (heardFor != source.version) {
            heardFor = source.version;
            for (Ship s : Ship.all) {
                if (s.at == 0 || s.rough || s.supposed()) continue;
                boolean tracked = m.prefs.sails(s) || s.id().equals(t.guest) && !t.touring;
                if (news.heard(s, now, tracked) && tracked && t.sounds != null) t.sounds.ship();
            }
        }
        news.tick(now, SystemClock.elapsedRealtime());
        if (!t.guest.equals(was)) {
            was = t.guest;
            for (Ship s : Ship.all) if (s.guest() && !m.prefs.sails(s) && !s.id().equals(t.guest)) Ship.drop(s);
        }
        seek();
        if (!mine(t.guest)) return;
        Ship s = ship(t.guest);
        long real = SystemClock.elapsedRealtime(), since = real - t.guestAt;
        if (s == null && port(t.guest) == null) t.guestOver("It isn't on the list any more");
        else if (s != null && place(s).how == Ship.LOST) t.guestOver(s.name + " hasn't been heard for a while");
        else if (since > (s != null ? SHIP_MS : PORT_MS) && !t.resting() || since > LOOK_MS && real - t.touchedAt > LOOK_MS && t.watchedUp()) t.guestOver(s != null ? "Enough of " + s.name : "Enough of the port");
    }

    /** Those on the screen. Not when there are very many: from so far out nobody sees them move. */
    private List<Ship> shown() {
        List<Ship> all = new ArrayList<>();
        long since = System.currentTimeMillis() - Ships.SILENT;  // Longer ago, it isn't asked for that often anyway.
        for (Map.Entry<Ship, Ship.Place> e : places.entrySet()) if (e.getKey().heard > since && e.getValue().how != Ship.LOST && put(e.getValue())) all.add(e.getKey());
        return all.size() > MANY ? Collections.<Ship>emptyList() : all;
    }

    /** Those that would be on the screen, but wait. */
    private List<Ship> waiting() {
        if (hidden.isEmpty()) return Collections.emptyList();
        List<Ship> all = new ArrayList<>();
        for (Ship s : hidden) { Ship.Place p = places.get(s); if (p != null && p.how != Ship.LOST && !Party.at(p) && put(p)) all.add(s); }
        return all;
    }

    /** Those on the screen that leave a port or come in, and then those that lie in one that is looked at from close by: they may cast off any minute. */
    private List<Ship> busy(long now) {
        if (zoom() < 8) return Collections.emptyList();
        List<Ship> all = new ArrayList<>(), tied = new ArrayList<>();
        for (Map.Entry<Ship, Ship.Place> e : places.entrySet()) {
            Ship s = e.getKey();
            Ship.Place p = e.getValue();
            if (p.how == Ship.LOST || Party.at(p) || !put(p)) continue;
            if (p.in == null ? s.way != null && p.gone >= 0 && s.way.beside(p.gone) : s.sails > 0 && Math.abs(now - s.sails) < 45 * 60000) all.add(s);
            else if (p.in != null && zoom() > FIRST) tied.add(s);
        }
        all.addAll(tied);
        return all;
    }

    // ------------------------------------------------------------ the map

    private double zoom() { return Math.log(m.scale() / Geo.TILE) / Math.log(2); }

    private static final float PIER = 15.5f, CHANNEL = 14.6f, COAST = 10.3f, HARBOR = 12.3f;
    /** Whether there is something to see closer than the map otherwise goes: a port near its middle. x and y as in Geo. */
    boolean near(double x, double y) {
        Ship.Port lost = on() ? Party.port() : null;
        if (lost != null && Math.abs(lost.y - y) < 0.0003 && Math.abs(lost.x - x) < 0.0003) return true;
        if (on()) for (Ship.Port p : Ship.ports) if (Math.abs(p.y - y) < 0.0003 && Math.abs(p.x - x) < 0.0003) return true;
        return false;
    }

    /** Whether this is a ship that isn't in port. */
    boolean sails(String id) { Ship s = ship(id); return s != null && place(s).in == null; }

    private static final int BESIDE = 250;    // Pixels from the ship to the nearest land.
    private static final double OPEN_KM = 700;  // Across the longer side of the screen on the open sea, everywhere on earth. Up to this, one request for aircraft reaches all of it.

    /** How close to look at a ship under way: wide on the open sea, then so that the nearest land is in view, and closest on the last miles to a pier. A slow ship is looked at from closer than a fast one. */
    private float sailing(Ship s, Ship.Place p) {
        double lat = p.lat, lon = p.lon;
        if (s != nearFor || Math.abs(lat - nearLat) >= 0.005 || Math.abs(lon - nearLon) >= 0.005) {
            Sea land = chart;
            if (land == null && !charted) { charted = true; m.tracker.feed.askShips(() -> source.sea.get()); }
            nearPort = 1000;
            for (Ship.Port o : Ship.ports) if (Math.abs(o.lat - lat) < 1.5) nearPort = Math.min(nearPort, Geo.km(lat, lon, o.lat, o.lon));
            nearLand = land == null ? 1000 : land.shore(lat, lon, 150);
            nearFor = land == null ? null : s; nearLat = lat; nearLon = lon;
        }
        float open = (float) (Math.log(Geo.kmPerPx(lat, 0) * Math.max(m.w, m.h) / OPEN_KM) / Math.log(2)), knots = p.knots >= 0 ? p.knots : s.speed;
        float port = paced(reach(lat, nearPort), open, knots);  // Small islands with a port are missing on the chart.
        port = p.inside ? Math.max(HARBOR, Math.min(CHANNEL, port + 1)) : Math.min(HARBOR, port);
        float zoom = Math.max(open, Math.max(port, Math.min(COAST, paced(reach(lat, nearLand), open, knots))));
        return Math.round(zoom * 20) / 20f;  // In steps, or every yard would be a new zoom.
    }

    /** Up to one level closer for a ship that hardly moves, half a level wider for a fast one. Not on the open sea. */
    private static float paced(float zoom, float open, float knots) {
        return zoom + Math.max(-0.5f, Math.min(1, (14 - knots) / 14)) * Math.max(0, Math.min(1, zoom - open));
    }

    /** The zoom at which so many km are BESIDE pixels. */
    private static float reach(double lat, double km) { return (float) (Math.log(Geo.kmPerPx(lat, 0) * BESIDE / Math.max(0.1, km)) / Math.log(2)); }

    /** Where the map should be for the one that is followed: the middle, how close, and how many pixels it is off that middle for the card. */
    double[] aim() { return aim(m.tracker.guest); }

    double[] aim(String id) {
        Ship s = ship(id);
        Ship.Port d = port(id);
        if (s == null && d == null) return null;
        if (s == null) return aim(d, null);
        Ship.Place p = place(s);
        if (p.in != null) return aim(p.in, p);
        double lat = p.lat, lon = p.lon;
        float zoom = sailing(s, p);
        boolean wide = m.w > m.h;
        double scale = Geo.TILE * Math.pow(2, zoom);
        return new double[] {Geo.x(lon) - (wide ? 90 : 0) / scale, Geo.y(lat) + (wide ? 10 : 150) / scale, zoom, wide ? -90 : 0, wide ? 10 : 150};
    }

    /** The same for a port: so close that all ships at its piers are in view beside the card, or the piers when none is there. For a ship in port too, which is in view in any case. */
    private double[] aim(Ship.Port d, Ship.Place mine) {
        double[] box = {1, 1, 0, 0};
        List<Ship> in = lying.get(d);
        if (in != null) for (Ship s : in) { Ship.Place p = place(s); if (p.tied && Geo.km(d.lat, d.lon, p.lat, p.lon) < AROUND) with(box, p.lat, p.lon, metres(s)); }
        if (mine != null) with(box, mine.lat, mine.lon, 300);
        if (box[0] > box[2]) for (Ship.Berth b : d.berths) if (Geo.km(d.lat, d.lon, b.lat, b.lon) < AROUND) with(box, b.lat, b.lon, 300);
        if (box[0] > box[2]) with(box, d.lat, d.lon, 900);
        boolean wide = m.w > m.h;  // The card is on the left, the list on the right; upright, the card is below.
        double across = wide ? m.w - 720 : m.w - 120, down = wide ? m.h - 230 : m.h - 780;
        double zoom = Math.log(Math.min(Math.max(200, across) / (box[2] - box[0]), Math.max(200, down) / (box[3] - box[1])) / Geo.TILE) / Math.log(2);
        zoom = Math.max(9.5, Math.min(PIER, zoom));
        double scale = Geo.TILE * Math.pow(2, zoom);
        return new double[] {(box[0] + box[2]) / 2 - (wide ? 90 : 0) / scale, (box[1] + box[3]) / 2 + (wide ? 10 : 150) / scale, zoom, wide ? -90 : 0, wide ? 10 : 150};
    }

    private static final double AROUND = 15;  // Km from a port to its farthest pier.

    /** Makes the box larger by a ship so long that lies here, whichever way it points. */
    private static void with(double[] box, double lat, double lon, double metres) {
        double x = Geo.x(lon), y = Geo.y(lat), half = metres / 2000 / Geo.kmPerPx(lat, 0) / Geo.TILE;
        box[0] = Math.min(box[0], x - half); box[1] = Math.min(box[1], y - half); box[2] = Math.max(box[2], x + half); box[3] = Math.max(box[3], y + half);
    }

    private float x, y;

    private boolean put(double lat, double lon) {
        return onScreen(Geo.x(lon), Geo.y(lat));
    }

    private boolean put(Ship.Place p) { return onScreen(p.x(), p.y()); }
    private boolean put(Ship.Port p) { return onScreen(p.x, p.y); }

    private boolean onScreen(double wx, double wy) {
        x = m.sx(wx, wy); y = m.sy(wx, wy);
        return x != GONE && x > -80 && x < m.w + 80 && y > -80 && y < m.h + 80;
    }

    private double[] wentX = new double[0], wentY = new double[0];
    private boolean[] guessed = new boolean[0];

    /** The way behind it, as it was heard, up to where it is drawn now. */
    private void drawVoyage(Canvas c, Ship s, Ship.Place p) {
        Voyage.Line l = s.past == null ? null : s.past.line;
        if (l == null || l.n == 0 || Party.at(p)) return;
        int most = l.n + 2 + (s.way == null ? 0 : s.way.at.length);
        if (wentX.length < most) { wentX = new double[most + 50]; wentY = new double[most + 50]; guessed = new boolean[most + 50]; }
        System.arraycopy(l.x, 0, wentX, 0, l.n);
        System.arraycopy(l.y, 0, wentY, 0, l.n);
        System.arraycopy(l.guess, 0, guessed, 0, l.n);
        int n = l.n;
        if (p.how != Ship.STILL || !p.guess) {
            guessed[n - 1] = p.guess;
            // Since the last report along the way it is thought to take.
            double gone = !p.guess || s.way == null ? 0 : p.gone >= 0 ? p.gone : p.in == s.to && s.to != null ? s.way.length() : 0;
            for (int i = 0; gone > 0 && i < s.way.at.length && s.way.far[i] < gone; i++) { wentX[n] = Geo.x(s.way.at[i][1]); wentY[n] = Geo.y(s.way.at[i][0]); guessed[n++] = true; }
            wentX[n] = p.x(); wentY[n] = p.y(); guessed[n++] = p.guess;
        }
        m.drawVoyage(c, wentX, wentY, guessed, n, Math.min(l.leg, n - 1), put(p) ? Math.max(90, large(s, zoom(), 1 / Geo.kmPerPx(m.centerLat(), zoom()))) * 0.5f : 0);
    }

    /** The way ahead of the followed ship, dotted. */
    void drawWay(Canvas c) {
        Ship s = ship(m.tracker.guest);
        Ship.Place p = s == null ? null : place(s);
        if (p == null || p.how != Ship.SAILING || s.way == null) return;
        if (!put(p)) return;
        float px = x, py = y, left = 26;
        double gone = p.gone >= 0 ? p.gone : 0;
        paint.setColor(0xb3ffffff);
        for (int i = 1; i < s.way.at.length; i++) {
            if (s.way.far[i] <= gone) continue;
            float qx = m.sx(Geo.x(s.way.at[i][1]), Geo.y(s.way.at[i][0])), qy = m.sy(Geo.x(s.way.at[i][1]), Geo.y(s.way.at[i][0]));
            double far = qx == GONE ? 9999 : Math.hypot(qx - px, qy - py);
            if (far > 4000) return;
            for (; left <= far; left += 12) {
                float dx = px + (qx - px) * left / (float) far, dy = py + (qy - py) * left / (float) far;
                if (dx > -9 && dy > -9 && dx < m.w + 9 && dy < m.h + 9) c.drawCircle(dx, dy, 1.9f, paint);
            }
            left -= (float) far;
            px = qx; py = qy;
        }
    }

    private final List<Object[]> spots = new ArrayList<>();  // What is drawn: a ship or port, and where.
    private final List<Object[]> plates = new ArrayList<>(); // Names that can be tapped too: whose, and the room they take.

    /** False when there is no room for it there, and it needn't be shown. */
    private boolean name(Canvas c, String s, float x, float y, float size, float shown, boolean must) { return name(c, null, s, x, y, size, shown, must); }

    private boolean name(Canvas c, String id, String s, float x, float y, float size, float shown, boolean must) {
        float half = width(s, size) / 2 + 3;
        RectF r = new RectF(x - half, y - size + 2, x + half, y + 4);
        if (!must && !free(r, m.taken)) return false;
        m.taken.add(r);
        if (id != null) plates.add(new Object[] {id, new RectF(r.left - 4, r.top - 5, r.right + 4, r.bottom + 6)});
        m.word(c, s, x, y, size, m.medium, TEXT, 0, shown, true);
        return true;
    }

    private final Map<String, Float> widths = new HashMap<>();  // Of names on the map, for they are asked for at every drawing.

    private float width(String s, float size) {
        String key = s + (int) (size * 2);
        Float w = widths.get(key);
        if (w == null) { if (widths.size() > 800) widths.clear(); widths.put(key, w = m.measure(s, size, m.medium)); }
        return w;
    }

    private static boolean free(RectF r, List<RectF> others) {
        for (RectF o : others) if (RectF.intersects(o, r)) return false;
        return true;
    }

    private final List<Ship.Port> close = new ArrayList<>();  // Those on the screen or near it.
    private List<Ship.Port> closeOf;
    private Ship.Port closeTo;
    private int closeFor = -1, closeMany;

    void draw(Canvas c) {
        spots.clear();
        plates.clear();
        if (!on()) return;
        double zoom = zoom(), perKm = 1 / Geo.kmPerPx(m.centerLat(), zoom);
        String guest = m.tracker.guest;
        Ship looked = ship(guest);
        if (looked != null) drawVoyage(c, looked, place(looked));  // Below the ships and names.
        berths.clear();
        List<Object[]> later = new ArrayList<>(), piled = new ArrayList<>();
        Ship.Port lost = Party.port();
        List<Ship.Port> ports = Ship.ports;
        // The lost ones can only be found by one of them, or by somebody who looks closely there.
        if (lost != null && (zoom >= HIDDEN || guest.equals(lost.id) || looked != null && Party.at(place(looked))) && put(lost)) { ports = new ArrayList<>(ports); ports.add(lost); }
        Ship.Port open = port(guest);
        if (closeFor != m.view() || closeOf != ports || closeMany != ports.size() || closeTo != open) {  // They stay the same until the map moves.
            closeFor = m.view(); closeOf = ports; closeMany = ports.size(); closeTo = open;
            close.clear();
            double edge = zoom >= FIRST ? 80 + 60 * perKm : 80;  // From close by also those with a pier on the screen.
            for (Ship.Port p : ports) if (p == open || !m.far(p.x, p.y, edge)) close.add(p);
        }
        for (int first = 1; first >= 0; first--) for (Ship.Port p : close) {
            List<Ship> in = out(lying.get(p));
            int n = in == null ? 0 : in.size();
            boolean picked = guest.equals(p.id);
            if (n > 0 || picked ? first == 0 : first == 1) continue;
            boolean near = zoom >= FIRST;
            if (n > 0 && near) in = berth(in, zoom, perKm);  // Also when the port's own place is out of view.
            if (n == 0 && !picked && zoom < 6.5 && !m.prefs.ports.contains(p.code) || zoom < 3.2 || !put(p)) continue;
            float at = x, top = y;
            for (Object[] o : spots) if (((String) o[0]).startsWith("D") && Math.abs((Float) o[1] - at) < 22 && Math.abs((Float) o[2] - top) < 20) { at = (Float) o[1] + 24; top = (Float) o[2]; }  // Side by side when they are too close.
            if (p == lost && near) docks(c, at, top, (float) perKm); else anchor(c, at, top, zoom < 5 ? 0.7f : 1, picked);
            m.taken.add(new RectF(at - 10, top - 10, at + 10, top + 10));
            spots.add(new Object[] {p.id, at, top});
            if (n > 0 && near) later.add(new Object[] {p, at, top});
            else if (zoom >= 4.6) {
                float size = zoom < 6 ? 12.5f : 14, beside = width(p.name, size) / 2 + 17;
                if (!name(c, p.name, at, top + 27, size, 1, false) && !name(c, p.name, at + beside, top + 5, size, 1, false) && !name(c, p.name, at - beside, top + 5, size, 1, false) && picked) name(c, p.name, at, top + 27, size, 1, true);
            }
            if (n == 0) continue;
            if (in.isEmpty()) continue;
            if (near) piled.add(new Object[] {p, in, at, top}); else stack(c, p, in, at, top, zoom);  // Close in, once it is known how large the others are.
        }
        apart();
        fade = (float) Math.min(1, (zoom - FIRST) / 0.25);
        for (int first = 1; first >= 0; first--) for (Berth b : berths) if (guest.equals(b.ship.id()) == (first == 0)) ship(c, b.ship, b.place, b.x, b.y, b.size, b.course, first == 0);
        for (Object[] o : piled) { spots.add(new Object[] {((Ship.Port) o[0]).id, o[2], o[3]}); stack(c, (Ship.Port) o[0], (List<Ship>) o[1], (Float) o[2], (Float) o[3], zoom); }
        if (zoom >= NEAR) for (Berth b : berths) if (b.place.anchored) boats(c, b, perKm);
        if (zoom >= NEAR) for (Berth b : berths) if (Party.at(b.place)) Party.balloons(c, paint, b.x, b.y, b.size, b.course, (int) (b.ship.ids[0] % 97), System.currentTimeMillis());
        fade = 1;
        List<float[]> written = new ArrayList<>();
        for (int first = 1; first >= 0; first--) for (Berth b : berths) {  // The chosen one is named at any zoom, and first.
            boolean chosen = guest.equals(b.ship.id());
            if (chosen == (first == 1) && (chosen || zoom >= NEAR)) along(c, b, chosen, zoom < FULL || Party.at(b.place), written);
        }
        for (Object[] o : later) {  // The port's name, where the ships leave room for it.
            Ship.Port p = (Ship.Port) o[0];
            float at = (Float) o[1], top = (Float) o[2], beside = width(p.name, 15) / 2 + 17;
            boolean done = false;
            for (int i = 0; i < 12 && !done; i++) done = name(c, p.id, p.name, at, i % 2 == 0 ? top + 27 + i * 14 : top - 6 - i * 14, 15, 1, false) || name(c, p.id, p.name, i % 2 == 0 ? at + beside + i * 14 : at - beside - i * 14, top + 5, 15, 1, false);
        }
        for (Ship s : Ship.all) {
            Ship.Place p = places.get(s);
            if (p == null || p.how != Ship.SAILING && p.how != Ship.STILL || waits(s) || !put(p)) continue;
            boolean chosen = guest.equals(s.id());
            float at = x, top = y, size = Math.max(chosen ? 90 : 0, large(s, zoom, perKm));
            size = nearing(s, p, size, zoom, perKm);
            if (p.how == Ship.SAILING && p.shown == 1) wake(c, at, top, p.course, size);
            ship(c, s, p, at, top, size, chosen);
            if (zoom >= 5.5 || chosen) name(c, s.id(), s.name, at, top + 18 + (chosen ? ring(size, p.course) : size * (0.05f + 0.4f * (float) Math.abs(Math.cos(Math.toRadians(p.course))))), chosen ? 15 : 13, p.guess ? 0.75f : 1, chosen);
        }
    }

    private static final double HIDDEN = 8;
    private static final float RAFT = 1.75f, PIER_KM = 1;  // Km that the drawings of the party's docks are long.

    /** The lost ships' docks: a round floor, and a pier to each side of it. */
    private void docks(Canvas c, float x, float y, float perKm) {
        Bitmap pier = art.dock("partypier", 800), floor = art.dock("partyfloor", 1200);
        float from = perKm * (0.12f + PIER_KM / 2);
        Party.water(c, paint, x, y, perKm);
        if (pier != null) for (int i = 0; i < 4; i++) top(c, pier, 0, x + from * (i % 2 == 0 ? 0 : 2 - i), y + from * (i % 2 == 0 ? i - 1 : 0), perKm * PIER_KM, i * 90 + 180, 255);
        if (floor != null) top(c, floor, 0, x, y, perKm * RAFT, 270, 255);
        Party.lights(c, paint, x, y, perKm, System.currentTimeMillis());
    }

    /** Seen from far away: up to three ships over the anchor. Of several none could be hit, so there the port is what a tap opens. */
    private void stack(Canvas c, Ship.Port p, List<Ship> in, float at, float top, double zoom) {
        double perKm = 1 / Geo.kmPerPx(m.centerLat(), zoom);
        float long1 = held(in.get(0), p, zoom, perKm), gap = long1 * 0.2f;
        int row = 0;
        for (Ship s : in) {
            boolean chosen = m.tracker.guest.equals(s.id());
            if (row > 2 && !chosen) continue;
            ship(c, s, place(s), at, top - 19 - row * gap, long1, 270, chosen);
            if (in.size() > 1) spots.get(spots.size() - 1)[0] = p.id;
            row++;
        }
        if (in.size() > 3) m.word(c, "+" + (in.size() - 3), at + long1 / 2 + 12, top - 15 - gap, 13, m.medium, TEXT, 0, 1, true);
        Ship s = in.get(0);
        if (in.size() == 1 && zoom >= 5.5) name(c, s.id(), s.name, at, top - 28, 13, place(s).guess ? 0.75f : 1, false);
    }

    private static final float[][] LONG = {{4.5f, 32}, {6, 46}, {7, 60}, {9, 86}, {11, 112}, {14, 130}};

    /** How long a ship is drawn. Far more than it is, but at least as long as it really is; the closer, the larger, and a large ship larger than a small one. */
    private static float large(Ship s, double zoom, double perKm) {
        float k = LONG[LONG.length - 1][1];
        if (zoom <= LONG[0][0]) k = LONG[0][1];
        else for (int i = 1; i < LONG.length; i++) if (zoom < LONG[i][0]) { k = LONG[i - 1][1] + (LONG[i][1] - LONG[i - 1][1]) * (float) (zoom - LONG[i - 1][0]) / (LONG[i][0] - LONG[i - 1][0]); break; }
        k *= Math.max(0.75f, Math.min(1.15f, 0.5f + metres(s) / 620));
        float real = (float) (metres(s) / 1000 * perKm);
        return Math.max(k, real);
    }

    /** How long a ship in port is drawn, at least as long as it really is. */
    private static float moored(Ship s, double zoom, double perKm) {
        if (zoom < FIRST) return zoom < 5 ? 32 : zoom < 7 ? 42 : 52;
        return Math.max((float) (metres(s) / 1000 * perKm), SHORT * (float) Math.min(1, 0.45 + 0.55 * (zoom - FIRST) / (FULL - FIRST)));
    }

    /** The same beside the others of a port, where there may be little room. */
    private float held(Ship s, Ship.Port p, double zoom, double perKm) {
        float size = moored(s, zoom, perKm);
        Float all = zoom < FIRST ? null : scales.get(p);
        return all == null ? size : Math.max((float) (metres(s) / 1000 * perKm), Math.min(size, all));
    }

    private static final int BY = 60, AWAY = 260;  // Pixels from the nearest berth.

    /** Those under way are drawn longer than those in port. One that casts off next to others, or comes in, has their scale, and the other one little by little. */
    private float nearing(Ship s, Ship.Place p, float size, double zoom, double perKm) {
        double least = AWAY / perKm;
        Ship.Port by = null;
        for (Ship.Port o : Ship.ports) {
            double room = least + 15;  // No berth is farther from its port.
            if (Math.abs(o.lat - p.lat) * 111 > room || Math.abs(turn(p.lon, o.lon)) * 111 * Math.cos(Math.toRadians(p.lat)) > room) continue;
            if (zoom < FIRST || o.berths.isEmpty()) { double km = Geo.km(p.lat, p.lon, o.lat, o.lon); if (km < least) { least = km; by = o; } }
            else for (Ship.Berth b : o.berths) { double km = Geo.km(p.lat, p.lon, b.lat, b.lon); if (km < least) { least = km; by = o; } }
        }
        if (by == null) return size;
        float small = held(s, by, zoom, perKm);
        double k = Math.max(0, Math.min(1, (least * perKm - BY) / (AWAY - BY)));
        return small + (size - small) * (float) (k * k * (3 - 2 * k));
    }

    /** A ship at its pier. */
    private static final class Berth {
        Ship ship;
        Ship.Place place;
        float x, y, size, real, course;  // real: as long as it is at this zoom.
    }
    private float fade = 1;
    private static final int RING = 0xff8fd8f5;  // The light blue of the anchors.
    private final List<Berth> berths = new ArrayList<>();

    /** The name runs along the hull, never upside down: below it, or above where the next ship's name is in the way. */
    private void along(Canvas c, Berth b, boolean chosen, boolean small, List<float[]> written) {
        float lean = (b.course + 90) % 180;
        lean = lean > 90 ? lean - 180 : lean;
        double a = Math.toRadians(lean);
        float dx = -(float) Math.sin(a), dy = (float) Math.cos(a), out = chosen ? ring(b.size, 270) : b.size * 0.065f, half = width(b.ship.name, 15) / 2;
        int side = 1;
        boolean fits = false;
        for (int n = 0; n < (chosen ? 16 : 2); n++, side = -side) {  // The chosen one's name may stand farther away, as nothing else is marked.
            if (n > 0 && n % 2 == 0) out += 9;
            boolean clear = true;
            for (int i = -4; i <= 4 && clear; i++) {
                float px = b.x + side * dx * (out + 12) + dy * half * i / 4, py = b.y + side * dy * (out + 12) - dx * half * i / 4;
                for (float[] w : written) if (Math.hypot(w[0] - px, w[1] - py) < 17) clear = false;
                for (Berth o : berths) if (o != b && off(o, px, py) < o.size * 0.06f + 8) clear = false;
                for (Object[] o : spots) if (((String) o[0]).startsWith("D") && Math.hypot((Float) o[1] - px, (Float) o[2] - py) < 21) clear = false;
            }
            if (clear) { fits = true; break; }
        }
        if (small && !fits && !chosen) return;  // Closer in there is room for it.
        if (!fits && chosen) out = ring(b.size, 270);
        c.save();
        c.rotate(lean, b.x, b.y);
        m.word(c, b.ship.name, b.x, b.y + (side > 0 ? out + 17 : -out - 7), 15, m.medium, TEXT, 0, b.place.guess && !Party.at(b.place) ? 0.8f : 1, true);
        c.restore();
        for (int i = -6; i <= 6; i++) {
            float px = b.x + side * dx * (out + 12) + dy * half * i / 6, py = b.y + side * dy * (out + 12) - dx * half * i / 6;
            written.add(new float[] {px, py});
            m.taken.add(new RectF(px - 8, py - 8, px + 8, py + 8));
        }
    }

    /** Where the ships of a port lie, as long as they really are. The rest, whose berth nobody knows, is returned. */
    private List<Ship> berth(List<Ship> in, double zoom, double perKm) {
        List<Ship> rest = new ArrayList<>();
        for (Ship s : in) {
            Berth b = new Berth();
            b.ship = s;
            b.place = place(s);
            if (!b.place.tied) { rest.add(s); continue; }
            put(b.place);
            if (x == GONE || x < -250 || x > m.w + 250 || y < -250 || y > m.h + 250) continue;
            b.real = (float) (metres(s) / 1000 * perKm);
            b.size = moored(s, zoom, perKm);
            b.course = b.place.course;
            b.x = x; b.y = y;
            berths.add(b);
        }
        return rest;
    }

    private final Map<Ship.Port, Float> scales = new HashMap<>();  // The least that a ship is drawn with in a port, where it had to be less than usual.

    /** Ships drawn longer than they are would lie on top of each other where the piers are close. So none is longer than there is room for, and all of a port have the same scale. */
    private void apart() {
        for (Berth a : berths) {
            double turn = Math.toRadians(a.course), ux = Math.sin(turn), uy = -Math.cos(turn);
            for (Berth b : berths) if (a != b) {
                double along = Math.abs((b.x - a.x) * ux + (b.y - a.y) * uy), beside = Math.abs((b.x - a.x) * uy - (b.y - a.y) * ux);
                a.size = Math.max(Math.max(a.real, 14), Math.min(a.size, (float) Math.max(along * 0.95, beside / 0.2)));
            }
        }
        scales.clear();
        for (Berth b : berths) if (b.size > b.real) { Float had = scales.get(b.place.in); if (had == null || b.size < had) scales.put(b.place.in, b.size); }
        for (Berth b : berths) { Float all = scales.get(b.place.in); if (all != null) b.size = Math.max(b.real, Math.min(b.size, all)); }
    }

    private static double off(Berth b, float x, float y) { return off(b.x, b.y, b.size, b.course, x, y); }

    /** How far a place is from the middle line of a ship. */
    private static double off(float sx, float sy, float size, float course, float x, float y) {
        double a = Math.toRadians(course), ux = Math.sin(a), uy = -Math.cos(a), along = (x - sx) * ux + (y - sy) * uy, half = size * 0.46;
        along = Math.max(-half, Math.min(half, along));
        return Math.hypot(x - sx - along * ux, y - sy - along * uy);
    }

    private static float metres(Ship s) { return Ship.length(s.kind) > 0 ? Ship.length(s.kind) : 290; }

    private void ship(Canvas c, Ship s, Ship.Place p, float x, float y, float size, boolean chosen) { ship(c, s, p, x, y, size, p.course, chosen); }

    /** How far below the ship the ring around it reaches. */
    private static float ring(float size, float course) {
        float broad = size * 0.11f + 5;
        return broad + (size * 0.5f + 5 - broad) * (float) Math.abs(Math.cos(Math.toRadians(course)));
    }

    private void ship(Canvas c, Ship s, Ship.Place p, float x, float y, float size, float course, boolean chosen) {
        spots.add(new Object[] {s.id(), x, y, size, course});
        if (chosen) {
            paint.setStyle(Paint.Style.STROKE);
            boolean among = p.tied && size < 200;  // Between other ships it has to be seen at once.
            paint.setStrokeWidth(among ? 2.8f : 2.2f);
            paint.setColor(among ? RING : 0xb3ffffff);
            float half = size * 0.5f + 5, broad = size * 0.11f + 5;
            c.save();
            c.rotate(course - 270, x, y);
            c.drawRoundRect(new RectF(x - half, y - broad, x + half, y + broad), broad, broad, paint);
            c.restore();
            paint.setStyle(Paint.Style.FILL);
        }
        boolean small = size <= ShipArt.SMALL;
        Bitmap b = art.top(s.kind, small);
        if (b == null) return;
        int seen = p.how == Ship.LATE || p.how == Ship.STILL && p.guess ? 120 : p.guess && !Party.at(p) ? 175 : 255;
        seen = Math.round(seen * fade * p.shown);
        float edge = small ? 0 : 1 - (size - ShipArt.SMALL) / 60;  // The pale edge goes little by little, or the ship would seem to get narrower at once.
        Bitmap pale = edge > 0 ? art.top(s.kind, true) : null;
        if (pale != null) top(c, pale, 8, x, y, size, course, Math.round(seen * edge));
        top(c, b, small ? 8 : 0, x, y, size, course, seen);
        float ux = (float) Math.sin(Math.toRadians(course)), uy = -(float) Math.cos(Math.toRadians(course)), wide = size * 0.05f + 2;
        int n = size < 100 ? 1 : 4;
        if (n == 1) wide = size * 0.1f;
        for (int i = -n; i <= n; i++) { float bx = x + ux * size * i / (2 * n + 1), by = y + uy * size * i / (2 * n + 1); m.taken.add(new RectF(bx - wide, by - wide, bx + wide, by + wide)); }
    }

    /** Two boats between a ship at anchor and the shore, where they are at this moment. The map isn't drawn again for them. */
    private void boats(Canvas c, Berth b, double perKm) {
        Bitmap a = art.top("tender", true);
        if (a == null || b.place.how == Ship.LATE) return;
        float tx = m.sx(b.place.in.x, b.place.in.y), ty = m.sy(b.place.in.x, b.place.in.y);
        double far = Math.hypot(tx - b.x, ty - b.y), clear = b.size * 0.16 + 6;
        if (tx == GONE || far < clear * 2.5 || far / perKm > 8) return;
        float toward = (float) Math.toDegrees(Math.atan2(tx - b.x, b.y - ty)), size = Math.max(12, (float) (0.013 * perKm));
        for (int i = 0; i < 2; i++) {
            double go = (System.currentTimeMillis() % 1200000 / 600000.0 + i) % 2, k = go < 1 ? go : 2 - go, at = (clear + (far * 0.8 - clear) * k) / far;
            top(c, a, 8, b.x + (tx - b.x) * (float) at, b.y + (ty - b.y) * (float) at, size, go < 1 ? toward : toward + 180, b.place.guess ? 175 : 255);
        }
    }

    private void top(Canvas c, Bitmap b, int edges, float x, float y, float size, float course, int seen) {
        float k = size / (b.getWidth() - edges);
        turn.setTranslate(-b.getWidth() / 2f, -b.getHeight() / 2f);
        turn.postScale(k, k);
        turn.postRotate(course - 270);
        turn.postTranslate(x, y);
        image.setAlpha(seen);
        c.drawBitmap(b, turn, image);
    }

    /** Two faint lines behind the stern. */
    private void wake(Canvas c, float x, float y, float course, float size) {
        c.save();
        c.translate(x, y);
        c.rotate(course - 270);
        final float made = Math.max(8, Math.round(size / 8) * 8);  // Not a picture for each step of a zoom.
        c.scale(size / made, size / made);
        m.mark(c, "wake" + made, made * 0.79f, 0, made * 0.29f + 2, made * 0.1f + 3, on -> { on.translate(-made * 0.79f, 0); wake(on, made); });
        c.restore();
    }

    private void wake(Canvas c, float size) {
        paint.setStrokeWidth(1.6f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 3; i++) {
            paint.setColor((0x70 - i * 0x26) << 24 | 0xffffff);
            float a = size * (0.5f + i * 0.2f), b = a + size * 0.17f, k = 0.16f;
            c.drawLine(a, 1 + (a - size * 0.5f) * k, b, 1 + (b - size * 0.5f) * k, paint);
            c.drawLine(a, -1 - (a - size * 0.5f) * k, b, -1 - (b - size * 0.5f) * k, paint);
        }
    }

    private void anchor(Canvas c, float x, float y, float k, boolean picked) {
        m.mark(c, "anchor" + k + picked, x, y, 11 * k, 11 * k, on -> anchor(on, k, picked));
    }

    private void anchor(Canvas c, float k, boolean picked) {
        c.save();
        c.scale(k, k);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(picked ? 0xffffffff : 0xd910303c);
        c.drawCircle(0, 0, 10, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(1.4f);
        paint.setColor(SEA);
        c.drawCircle(0, 0, 10, paint);
        paint.setColor(picked ? INK : 0xffffffff);
        paint.setStrokeWidth(1.6f);
        c.drawCircle(0, -4.6f, 1.5f, paint);
        c.drawLine(0, -3, 0, 5.5f, paint);
        c.drawLine(-2.6f, -1, 2.6f, -1, paint);
        c.drawArc(new RectF(-5, -4.5f, 5, 5.5f), 20, 140, false, paint);
        paint.setStyle(Paint.Style.FILL);
        c.restore();
    }

    /** What is at this place on the screen and nearer than so many pixels, or null. Ships go before their port. */
    String at(float tx, float ty, double near) {
        String best = null;
        if (near > 14) for (int i = plates.size() - 1; i >= 0; i--) if (((RectF) plates.get(i)[1]).contains(tx, ty)) return (String) plates.get(i)[0];
        double to = Math.min(near, 30);
        for (Object[] s : spots) {
            double d = Math.hypot((Float) s[1] - tx, (Float) s[2] - ty) + (((String) s[0]).startsWith("D") ? 5 : 0);
            if (s.length > 3 && (Float) s[3] > 60) d = Math.max(0, off((Float) s[1], (Float) s[2], (Float) s[3], (Float) s[4], tx, ty) - (Float) s[3] * 0.06);  // Anywhere on a large ship.
            if (d < to) { to = d; best = (String) s[0]; }
        }
        return best;
    }

    // ------------------------------------------------------------ list and card

    /** Stands for what the list and the card show. */
    long showing() {
        if (!on()) return 0;
        long k = m.tracker.guest.hashCode() + source.version * 7L + Ship.version;
        for (String id : m.prefs.fleet) k = k * 31 + id.hashCode();
        for (String code : m.prefs.ports) k = k * 31 + code.hashCode();
        return k;
    }

    String credit() { return !on() ? "" : ", Open Waters AIS (AISHub contributors), NOAA, Cruise Port Live (cruiseportlive.com)" + (ship(m.tracker.guest) != null ? ", Open-Meteo" : ""); }

    /** "In Miami", "To Nassau, 7:00 AM". */
    String state(Ship s, boolean time) {
        Ship.Place p = place(s);
        if (Party.at(p)) return time ? "Lost, last heard " + ago(s) : "Lost";
        switch (p.how) {
            case Ship.DOCKED: return (p.anchored ? "Off " : "In ") + p.in.name;
            case Ship.LATE: return time ? "Was due in " + p.in.name : "In " + p.in.name;
            case Ship.SAILING: return s.to == null ? "At sea" : (s.usual ? "Likely to " : "To ") + s.to.name + (time && p.lands > 0 ? ", " + when(p.lands, s.to) : "");
            case Ship.STILL: return p.guess ? "Last seen " + ago(s) : "Not moving";
            default: return s.at == 0 ? "No location yet" : "Last seen " + ago(s);
        }
    }

    /** "2 ships in port", or "". */
    String state(Ship.Port p) {
        List<Ship> in = lying.get(p);
        return in == null || in.isEmpty() ? "" : in.size() == 1 ? in.get(0).name + " is there" : in.size() + " ships in port";
    }

    /** On the port's clock. */
    private String when(long at, Ship.Port p) { return m.prefs.when(at, p.zone()); }

    private static String ago(Ship s) {
        long min = Math.max(0, System.currentTimeMillis() - s.heard) / 60000;
        return min < 2 ? "just now" : min < 60 ? min + " min ago" : min < 120 ? "an hour ago" : min < 48 * 60 ? min / 60 + " hours ago" : min / 1440 + " days ago";
    }

    /** The ships and ports somebody watches. */
    float rows(Canvas c, float top, boolean draw) {
        if (!on()) return top;
        List<Ship> all = new ArrayList<>();
        for (Ship s : Ship.all) if (m.prefs.sails(s)) all.add(s);
        List<Ship.Port> ports = new ArrayList<>();
        for (String code : m.prefs.ports) { Ship.Port p = Ship.port(code); if (p != null) ports.add(p); }
        if (all.isEmpty() && ports.isEmpty()) return top;
        Collections.sort(all, (a, b) -> m.prefs.sail(a) - m.prefs.sail(b));
        int fields = m.tracker.boards.size();
        float right = m.w - 22, room = m.h - 90 - top - 12 - (fields == 0 ? 0 : fields * 48 + 24), row = Math.max(38, Math.min(48, room / (all.size() + ports.size())));
        while (!ports.isEmpty() && (all.size() + ports.size()) * row > room + 1) ports.remove(ports.size() - 1);  // They are still on the map.
        if (all.isEmpty() && ports.isEmpty()) return top;
        RectF box = new RectF(right - 270, top, right, top + (all.size() + ports.size()) * row + 12);
        m.taken.add(new RectF(box));
        if (!draw) return box.bottom + 12;
        m.panel(c, box, 28);
        float y = top + 6;
        for (final Ship s : all) { row(c, s.brief(), s.id(), new RectF(box.left + 6, y, box.right - 6, y + row), state(s, false), () -> open(s.id())); y += row; }
        for (final Ship.Port p : ports) { row(c, p.name, p.id, new RectF(box.left + 6, y, box.right - 6, y + row), busy(p), () -> m.pick(p.id)); y += row; }
        return box.bottom + 12;
    }

    /** "3 in port", for the list. */
    String busy(Ship.Port p) {
        List<Ship> in = lying.get(p);
        if (in != null && !in.isEmpty()) return in.size() + " in port";
        int due = 0;
        for (Ship s : Ship.all) if (s.to == p && place(s).how == Ship.SAILING) due++;
        return due == 0 ? "Quiet" : due + " on the way";
    }

    private void row(Canvas c, String name, String id, RectF area, String state, final Runnable go) {
        final boolean on = m.tracker.guest.equals(id);
        float base = area.centerY() + 6;
        if (on || m.held(area.centerX(), area.centerY())) {
            paint.setColor(on ? 0xffffffff : 0x33ffffff);
            c.drawRoundRect(area, 22, 22, paint);
        }
        float room = area.width() - 32, wide = m.asideWide(state, 14, m.regular);
        boolean two = Times.halves(state)[1] != null;
        if (!two) wide = Math.min(wide, room * 0.56f);
        m.say(c, m.fit(name, 17, m.medium, room - wide - 10), area.left + 16, base, 17, on ? INK : TEXT, m.medium);
        m.aside(c, two ? state : m.fit(state, 14, m.regular, wide + 1), area.right - 16, base - 1, 14, on ? INK : SOFT, m.regular);
        m.buttons.add(new MapView.Button(area, () -> { if (on) m.tracker.stopGuest(); else go.run(); }));
    }

    void card(Canvas c, boolean draw) {
        final Ship s = ship(m.tracker.guest);
        if (s != null) { shipCard(c, s, draw); return; }
        Ship.Port p = port(m.tracker.guest);
        if (p != null) portCard(c, p, draw);
    }

    /** How much taller a line gets because the frame's own time goes below it. */
    private float more(String what, String says, float inner) {
        return Times.halves(says)[1] != null && m.measure(says, 17, m.medium) > inner - m.measure(what, 16, m.regular) - 14 ? 18 : 0;
    }

    private void line(Canvas c, String what, String says, float x, float y, float inner) {
        m.say(c, what, x, y, 16, SOFT, m.regular);
        m.text.setTextAlign(Paint.Align.RIGHT);
        if (more(what, says, inner) > 0) {
            String[] two = Times.halves(says);
            m.say(c, two[1], x + inner, y + 18, 14, SOFT, m.regular);
            says = two[0];
        }
        m.say(c, m.fit(says, 17, m.medium, inner - m.measure(what, 16, m.regular) - 14), x + inner, y, 17, TEXT, m.medium);
        m.text.setTextAlign(Paint.Align.LEFT);
    }

    private static final int DAYS = 7;
    private static final float STEP = 25;

    /** One line of a ship's week. */
    private static final class Stop {
        final String day, port, time;
        final boolean on;  // It lies there now.
        /** The frame's own time goes below. */
        float more() { return Times.halves(time)[1] == null ? 0 : 15; }
        Stop(String day, String port, String time, boolean on) { this.day = day; this.port = port; this.time = time; this.on = on; }
    }

    private static String day(int day, int today, boolean date) {
        return day == today ? "Today" : android.text.format.DateFormat.format(date ? "EEE d" : "EEE", new java.util.GregorianCalendar(1970, 0, 1 + day)).toString();
    }

    /** Today and the next six days by the ports' calendars, and by what the ship said. Empty when no calendar has it. Days without a port share a line. */
    private List<Stop> week(Ship s, Ship.Place p, long now) {
        List<Stop> out = new ArrayList<>();
        int today = Times.today(now);
        List<Calls.Call> all = Calls.between(s, today, DAYS);
        if (all.isEmpty()) return out;
        Ship.Port in = p.how == Ship.DOCKED ? p.in : null;
        boolean here = false, said = s.listed || s.to == null || s.to == in || p.how == Ship.LATE || p.lands <= now;  // Whether these two already have a line.
        for (Calls.Call c : all) {
            if (c.at(in, now)) here = true;
            if (c.port == s.to && c.begins() - Calls.DAY < p.lands && p.lands < c.over() + Calls.DAY) said = true;
        }
        int bare = -1;  // The first of the days without anything.
        for (int d = today; d <= today + DAYS; d++) {
            List<Stop> some = new ArrayList<>();
            if (d < today + DAYS) {
                if (d == today && in != null && !here) some.add(new Stop(day(d, today, true), in.name, leaves(s, in, now), true));
                if (d == today && p.how == Ship.LATE) some.add(new Stop(day(d, today, true), p.in.name, "Was due " + when(p.lands, p.in), false));
                for (Calls.Call c : all) {
                    if (c.day != d && !(d == today && c.day < d)) continue;
                    boolean on = c.at(in, now);
                    some.add(new Stop(day(d, today, true), c.port.name, on ? leaves(s, in, now) : hours(c), on));
                }
                for (Scenic.Visit v : Plans.visits(s)) if (v.day == d) {
                    boolean on = sight(p) != null && v.from <= now && now < v.to;
                    String[] hours = v.timed && v.zone != null ? Times.span(v.from, v.to, v.zone, m.prefs.here(), m.prefs.wholeDay) : null;
                    some.add(new Stop(day(d, today, true), v.of.name, hours == null ? "Sailing there" : hours[0] + (hours[1] == null ? "" : " (" + hours[1] + ")"), on));
                }
                if (!said && (s.to.zone() == null ? Times.today(p.lands) : s.to.zone().day(p.lands)) == d) { some.add(new Stop(day(d, today, true), s.to.name, "Due " + m.prefs.time(p.lands, s.to.zone()), false)); said = true; }
            }
            if (some.isEmpty() && d < today + DAYS) { if (bare < 0) bare = d; continue; }
            if (bare >= 0) { out.add(new Stop(bare == d - 1 ? day(bare, today, true) : day(bare, today, false) + "\u2013" + day(d - 1, today, false), "", atSea(s, p, now, bare, today) ? "At sea" : "At sea or not listed", false)); bare = -1; }
            out.addAll(some);
        }
        return out.size() > DAYS + 1 ? new ArrayList<>(out.subList(0, DAYS + 1)) : out;
    }

    /**
     * Whether the days without a port, from this one on, are days at sea. One or two between ports nearly always are. In more there was a port
     * that has no calendar each time it could be checked, and so there was when the ship could have been there long before: its home port, mostly.
     */
    private static boolean atSea(Ship s, Ship.Place p, long now, int first, int today) {
        Ship.Port from = null, next = null;
        int left = today - 1, comes = 0;
        if (p.in != null && first > today) { from = p.in; left = today; }
        if (s.to != null && s.to != p.in && p.lands > now) {
            int d = s.to.zone() == null ? Times.today(p.lands) : s.to.zone().day(p.lands);
            if (d < first) { from = s.to; left = d; } else { next = s.to; comes = d; }
        }
        for (Calls.Call c : Calls.between(s, today - 3, DAYS + 6)) {
            if (c.lastDay() < first) { if (from == null || c.lastDay() >= left) { from = c.port; left = c.lastDay(); } }
            else if (next == null || c.day < comes) { next = c.port; comes = c.day; }
        }
        if (next == null || comes - left > 3) return false;
        if (first == today && p.how == Ship.SAILING) return true;  // It is under way right now.
        return from != null && Geo.km(from.lat, from.lon, next.lat, next.lon) > 8 * 24 * (comes - left);
    }

    /** What is known about when a ship leaves the port it lies in. */
    private String leaves(Ship s, Ship.Port in, long now) {
        Calls.Leaving l = Calls.leaving(s, in, now);
        return l == null ? "Leaving time not known" : (l.at < now ? "Was due out " : l.likely ? "Likely leaves " : "Leaves ") + when(l.at, in);
    }

    /** On the port's own clock, as the ship's guests know it, and then on the frame's. */
    private String hours(Calls.Call c) {
        if (c.arrives > 0 && c.leaves > 0) {
            String[] s = Times.span(c.arrives, c.leaves, c.clock(), m.prefs.here(), m.prefs.wholeDay);
            return s[0] + (s[1] == null ? "" : " (" + s[1] + ")");
        }
        return c.arrives > 0 ? "From " + m.prefs.time(c.arrives, c.clock()) : c.leaves > 0 ? "Until " + m.prefs.time(c.leaves, c.clock()) : c.likely ? "Likely" : "Time not listed";
    }

    /** The picture on a ship's card. The first time it appears when all of it is painted, not the pier before the ship. */
    private void look(Ship s, Ship.Place p, float left, float top, float less) {
        int across = Math.round(336 * m.unit), shore = Math.round(Scene.WIDE * m.unit), before = art.missing;
        Scenic.Scene sight = sight(p);
        Ship.Port in = sight == null ? behind(s, p) : null;
        boolean dark = m.scene.dark(p.lat, p.lon, System.currentTimeMillis()) > 0;
        Bitmap side = art.side(s, across), lit = dark ? art.lit(s, across) : null, land = art.behind(in, shore, false), lamps = dark ? art.behind(in, shore, true) : null;
        Bitmap tender = p.anchored ? art.boat("tender", Math.round(SeaArt.BOAT * m.unit)) : null, pontoon = p.anchored ? art.boat("pontoon", Math.round(SeaArt.BOAT * m.unit)) : null;
        Bitmap scenery = sight == null ? null : art.sight(sight.drawing, shore, false), glow = sight == null || !dark ? null : art.sight(sight.drawing, shore, true);
        if (left > -1) { m.scene.boats(tender, pontoon); m.scene.sight(sight, scenery, glow); }
        if (left > -1) m.scene.show(s, p, side, lit, land, lamps, art.missing == before, left, top, less);
    }

    /** The place worth seeing that a ship is sailing through, or null. */
    static Scenic.Scene sight(Ship.Place p) { return p.how == Ship.SAILING || p.how == Ship.STILL ? Scenic.at(p.lat, p.lon) : null; }

    private static final double DOCKS_KM = 12, CLEAR_KM = 15;  // So close to a port it is behind the ship, and until so far away: one that lies right there doesn't go to and fro.
    private String portOf = "";                               // The ship that had a port behind it last, and that port.
    private Ship.Port portAt;

    /** The port that is behind a ship: the one it lies in, or the one it is coming into or has just left. Null out at sea. */
    Ship.Port behind(Ship s, Ship.Place p) {
        Ship.Port at = null;
        if (p.how == Ship.DOCKED || p.how == Ship.LATE) at = p.in;
        else if (p.how == Ship.SAILING || p.how == Ship.STILL) {
            Ship.Port had = portOf.equals(s.id()) ? portAt : null, from = s.origin();
            double to = away(s.to, p, had), left = away(from, p, had);
            if (Math.min(to, left) < 1) at = to <= left ? s.to : from;
            else if (s.to == null || p.how == Ship.STILL) at = Ship.near(p.lat, p.lon, had == null ? DOCKS_KM : CLEAR_KM);  // Nobody said where to, or it waits outside another one.
        }
        portOf = s.id();
        return portAt = at;
    }

    /** How far it is from a port, 1 where that is no longer behind it. */
    private static double away(Ship.Port to, Ship.Place p, Ship.Port had) { return to == null ? 9 : Geo.km(p.lat, p.lon, to.lat, to.lon) / (to == had ? CLEAR_KM : DOCKS_KM); }

    /** Somebody touched the map here. Whether once or twice is known a moment later, enough to begin painting the ship. */
    void touched(float x, float y) {
        Ship s = on() ? ship(at(x, y, 44)) : null;
        if (s != null && place(s).how != Ship.LOST) look(s, place(s), -1, -1, 0);
    }

    private void shipCard(Canvas c, final Ship s, boolean draw) {
        final Ship.Place p = place(s);
        final boolean lost = Party.at(p);
        List<Stop> week = lost ? new ArrayList<Stop>() : week(s, p, System.currentTimeMillis());
        boolean listed = !week.isEmpty(), docked = p.how == Ship.DOCKED || p.how == Ship.LATE;
        final Ship.Port origin = docked ? null : s.origin();  // Without it there is no such line.
        float wide = Math.min(404, m.w - 44), left = 22, inner = wide - 48, body = 226;
        String bound = s.to == null || docked && p.in == s.to ? "" : s.to.name + (p.lands > 0 ? ", " + when(p.lands, s.to) : "");
        String[][] lines = {docked ? new String[] {p.how == Ship.LATE ? "Was due in" : "In port", p.how == Ship.LATE ? p.in.name + ", " + when(p.lands, p.in) : p.in.name} : origin == null ? null : new String[] {"From", origin.name},
            {docked ? s.usual ? "Likely next" : "Next" : s.usual ? "Likely to" : "To", bound.isEmpty() ? docked || s.said.isEmpty() ? "Not known yet" : Ships.nice(s.said) : bound}};
        if (p.how == Ship.DOCKED && !lost) {
            Calls.Leaving l = Calls.leaving(s, p.in, System.currentTimeMillis());
            boolean late = l != null && l.at < System.currentTimeMillis();
            lines = new String[][] {lines[0], {late ? "Was due out" : l != null && l.likely ? "Likely leaves" : "Leaves", l == null ? "Not known yet" : when(l.at, p.in)}, lines[1]};
            if (!listed) body += 26;
        }
        if (lost) { String was = Party.bound(s); lines = new String[][] {{"Lost, partying in", p.in.name}, {"Was bound for", was.isEmpty() ? "Nobody knows" : was}}; }
        float tight = 1;
        if (listed) {
            body -= 46;
            float days = 0, room = m.h - 18 - Scene.TALL + 90 - body - 40 - 168;
            for (Stop o : week) days += STEP + o.more();
            if (origin != null) {
                while (week.size() > 1 && (days + STEP) * 0.78f > room) days -= STEP + week.remove(week.size() - 1).more();  // The last day makes way for it.
                week.add(0, new Stop("From", origin.name, "", false));
                days += STEP;
            }
            tight = Math.max(0.78f, Math.min(1, room / days));  // Many second lines move closer together instead of reaching the clock.
            body += days * tight;
        }
        else for (String[] l : lines) body += l == null ? -26 : more(l[0], l[1], inner);
        float less = Math.max(0, Math.min(90, 18 + Scene.TALL + body + 40 + 168 - m.h));  // The clock is above.
        float high = Scene.TALL - less, tall = 18 + high + body, top = m.h - tall - 40;
        RectF box = new RectF(left, top, left + wide, top + tall);
        m.taken.add(new RectF(box));
        if (!draw) return;
        m.panel(c, box, 36);
        look(s, p, left + (wide - Scene.WIDE) / 2, top + 18, less);
        float x = left + 24, y = top + 18 + high + 28;
        m.say(c, m.fit(s.name, 28, m.medium, inner), x, y, 28, TEXT, m.medium);
        int length = Ship.length(s.kind);
        String about = s.guest() ? "Cruise ship" : s.line + " \u00b7 " + s.year + (length > 0 ? " \u00b7 " + (m.prefs.miles ? String.format(java.util.Locale.US, "%,d ft", Math.round(length * 3.28084f)) : length + " m") : "");
        m.say(c, m.fit(about, 16, m.regular, inner), x, y + 25, 16, SOFT, m.regular);
        y += 60;
        if (listed) week(c, week, x, y - 4, inner, tight);
        else {
            for (String[] l : lines) if (l != null) {
                line(c, l[0], l[1], x, y, inner);
                y += 26 + more(l[0], l[1], inner);
            }
        }
        String word = lost ? "Nobody knows where it is. Last heard " + ago(s) : (s.posted && s.in != null ? p.guess ? "Estimated. Pilots' board " : "In port by the pilots' board " : p.guess ? "Estimated. " + (s.seen ? "Weather report " : "Last heard ") : s.seen ? "By its weather report " : "Heard ") + ago(s)
            + (listed ? ". Port times, can change" : p.guess && !s.supposed() && !s.said.isEmpty() ? ", bound for " + s.said : "");
        m.say(c, m.fit(word, 12.5f, m.regular, inner), x, top + tall - 80, 12.5f, 0xffaeb7b5, m.regular);
        boolean watched = m.prefs.sails(s);
        float half = (inner - 10) / 2, foot = top + tall - 68;
        m.textButton(c, watched ? "Watching \u2713" : "Watch", new RectF(x, foot, x + half, foot + 48), false, () -> watch(s, !watched));
        m.textButton(c, "Close", new RectF(x + half + 10, foot, x + inner, foot + 48), true, m.tracker::stopGuest);
    }

    private void week(Canvas c, List<Stop> week, float x, float y, float inner, float tight) {
        for (Stop s : week) {
            if (s.on) {
                paint.setColor(0x26ffffff);
                c.drawRoundRect(new RectF(x - 8, y - 18, x + inner + 8, y + (STEP + s.more()) * tight - 18), 9, 9, paint);
            }
            boolean bare = s.port.isEmpty();
            String[] two = Times.halves(s.time);
            float wide = m.measure(two[0], 14.5f, m.regular);
            m.say(c, s.day, x, y, 15.5f, SOFT, m.regular);
            if (bare) m.say(c, s.time, x + Math.max(64, m.measure(s.day, 15.5f, m.regular) + 12), y, 15.5f, 0xff8b9694, m.regular);
            else {
                m.say(c, m.fit(s.port, 16, m.medium, inner - 64 - wide - 8), x + 64, y, 16, TEXT, m.medium);
                m.text.setTextAlign(Paint.Align.RIGHT);
                m.say(c, two[0], x + inner, y, 14.5f, SOFT, m.regular);
                if (two[1] != null) m.say(c, two[1], x + inner, y + 15 - (1 - tight) * 8, 12.5f, 0xffaeb7b5, m.regular);
                m.text.setTextAlign(Paint.Align.LEFT);
            }
            y += (STEP + s.more()) * tight;
        }
    }

    private void watch(Ship s, boolean on) {
        if (on && m.prefs.fleet.size() >= Prefs.MAX_SHIPS) { m.message("The list of ships is full", "Take one off in Settings, under Ships", false); return; }
        m.prefs.sail(s, on);
        if (!on) Ship.back(s);  // Its card stays until it is closed.
        m.panels.invalidate();
    }

    private void portCard(Canvas c, final Ship.Port p, boolean draw) {
        List<Ship> in = lying.containsKey(p) ? new ArrayList<>(lying.get(p)) : new ArrayList<>(), due = new ArrayList<>();
        Collections.sort(in, (a, b) -> place(a).how - place(b).how);
        for (Ship s : Ship.all) if (s.to == p && place(s).how == Ship.SAILING) due.add(s);
        Collections.sort(due, (a, b) -> Long.compare(place(a).lands, place(b).lands));
        final boolean lost = p.code.equals(Party.CODE);
        float picture = p.shore.isEmpty() ? 0 : 158;
        int ins = Math.min(lost ? 6 : 5, in.size()), dues = Math.min(5, due.size());
        // On a screen this low, more than five rows would reach the clock. The longer list gives way.
        boolean low = picture > 0 && m.h < 860;
        if (low) while (Math.max(1, ins) + Math.max(1, dues) > 5) { if (ins > dues) ins--; else dues--; }
        float row = low ? 37 : 40, wide = Math.min(404, m.w - 44), left = 22, tall = picture + 88 + 30 + Math.max(1, ins) * row + (lost ? 40 : 14 + 30 + Math.max(1, dues) * row + 78), top = m.h - tall - 40;
        RectF box = new RectF(left, top, left + wide, top + tall);
        m.taken.add(new RectF(box));
        if (!draw) return;
        m.panel(c, box, 36);
        if (picture > 0) {
            RectF room = new RectF(left + 18, top + 18, left + wide - 18, top + 18 + picture - 8);
            int shore = Math.round(room.width() * m.unit);
            float dark = m.scene.dark(p.lat, p.lon, System.currentTimeMillis());
            int before = art.missing;
            Bitmap land = art.shore(p, shore, false), lamps = dark > 0 ? art.shore(p, shore, true) : null;
            if (art.missing == before) sea.port(c, room, land, lamps, dark);  // Not the water before the port.
        }
        float x = left + 24, inner = wide - 48, y = top + picture + 88;
        m.say(c, m.fit(p.name, 30, m.medium, inner - 44), x, top + picture + 52, 30, TEXT, m.medium);
        m.cross(c, left + wide - 40, top + picture + 40, false, m.tracker::stopGuest);
        if (!p.code.equals(turnedFor)) { turnedFor = p.code; turned[0] = turned[1] = 0; }
        if (lost) {
            y = part(c, "Lost ships", in, ins, x, y, inner, row, true);
            m.say(c, m.fit("They sail home as soon as somebody hears them.", 14, m.regular, inner), x, y + 14, 14, SOFT, m.regular);
            return;
        }
        y = part(c, "In port", in, ins, x, y, inner, row, true) + 14;
        part(c, "On the way", due, dues, x, y, inner, row, false);
        final boolean watched = m.prefs.ports.contains(p.code);
        m.textButton(c, watched ? "Watching \u2713" : "Watch", new RectF(x, top + tall - 66, x + inner, top + tall - 18), !watched, () -> watch(p, !watched));
    }

    private void watch(Ship.Port p, boolean on) {
        if (on && m.prefs.ports.size() >= Prefs.MAX_PORTS) { m.message("Already watching " + Prefs.MAX_PORTS + " ports", "Remove one in Settings, under Ships", false); return; }
        m.prefs.ports.remove(p.code);
        if (on) m.prefs.ports.add(p.code);
        m.prefs.save();
        if (on) m.tracker.hold(p.id); else m.tracker.unwatched(p.id);
        m.message(on ? "Watching " + p.name : "No longer watching " + p.name, !on ? "It's off your list" : m.prefs.portAlerts ? "Ships that come and go will show up here" : "Notifications are off in settings", false);
    }

    private final int[] turned = new int[2];  // Which ships of the two lists come first, when there are more than fit.
    private String turnedFor = "";

    private float part(Canvas c, String title, List<Ship> all, int n, float x, float y, float inner, float row, boolean here) {
        final int which = here ? 0 : 1, many = all.size(), step = n;
        if (turned[which] >= many) turned[which] = 0;
        final int from = turned[which];
        m.say(c, title + (many > n ? " (" + many + ")" : ""), x, y + 14, 15, SOFT, m.regular);
        if (many > n) {
            String more = from + 1 + " to " + Math.min(many, from + n) + ", show more";
            m.text.setTextAlign(Paint.Align.RIGHT);
            m.say(c, more, x + inner, y + 14, 15, SEA, m.medium);
            m.text.setTextAlign(Paint.Align.LEFT);
            m.buttons.add(new MapView.Button(new RectF(x + inner - m.measure(more, 15, m.medium) - 12, y - 12, x + inner + 12, y + 28), () -> { turned[which] = from + step >= many ? 0 : from + step; m.panels.invalidate(); }));
        }
        y += 30;
        if (all.isEmpty()) { m.say(c, here ? "No cruise ship that is known" : "None that is known", x, y + 26, 17, TEXT, m.regular); return y + row; }
        for (int i = from; i < Math.min(many, from + n); i++, y += row) {
            final Ship s = all.get(i);
            Ship.Place p = place(s);
            row(c, s.brief(), s.id(), new RectF(x - 12, y, x + inner + 12, y + row), Party.at(p) ? "Heard " + ago(s) : here ? p.how == Ship.LATE ? "Was due " + when(p.lands, p.in) : p.guess && Calls.leaving(s, p.in, System.currentTimeMillis()) == null ? "Estimated" : leaves(s, p.in, System.currentTimeMillis()) : when(p.lands, s.to), () -> open(s.id()));
        }
        return y + (from + n - many > 0 && from > 0 ? (from + n - many) * row : 0);
    }
}
