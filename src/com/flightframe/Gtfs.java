package com.flightframe;

import java.io.BufferedInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A city that publishes GTFS-realtime: one file says where every vehicle is, another when each comes to its stations. Both are protocol buffers,
 * read here by hand, as that is a page of code and no library. One entry at a time, and buses are passed over: of Denver's 350 KB 24 are of trains.
 * Worker only.
 */
final class Gtfs extends Transit {
    private static final int ENTRY = 256 * 1024, TIMES = 4000;  // Bytes of one entry; times of all trains.
    private static final long FRESH = 60000;
    private static final double STANDS = 0.09;                  // Km from a station.

    private final String vehicles, updates;
    private final boolean both;    // The trains themselves don't say where they go next, so the second file is read with every first one. Their ids are the cars' numbers.
    private volatile Map<String, Trip> trips = Collections.emptyMap();
    private volatile Map<String, String> runs = Collections.emptyMap();  // Which train makes a trip.
    private volatile long tripsAt = Long.MIN_VALUE;             // By System.nanoTime, in ms.

    Gtfs(String name, String file, String tag, String credit, long card, double lat, double lon, double high, double wide, String vehicles, String updates, boolean both) {
        super(name, file, tag, credit, card, lat, lon, high, wide); this.vehicles = vehicles; this.updates = updates; this.both = both;
    }

    /** What is known of a trip that runs or is about to. */
    static final class Trip {
        String id = "", route = "";
        int way = -1;                                    // Its direction, when somebody says.
        boolean off;                                     // Cancelled.
        final List<City.Due> ahead = new ArrayList<>();  // When it comes to each station, the next one first.
        final List<Long> leaves = new ArrayList<>();     // And when it leaves, 0 when it doesn't.
        /** Whether it goes the other way than its line's ways: by what was said, or by the order of its stations. */
        boolean back(City c) {
            if (way >= 0) return way == 1;
            City.Stop a = ahead.get(0).stop, b = last();
            for (Rails.Way w : c.routes.get(route).ways) { float[] p = w.nearest(a.x, a.y, 0), q = w.nearest(b.x, b.y, 0); if (a != b && p[1] < 0.3f && q[1] < 0.3f) return q[0] < p[0]; }
            return false;
        }
        City.Stop last() { return ahead.isEmpty() ? null : ahead.get(ahead.size() - 1).stop; }
    }

    private static long now() { return System.nanoTime() / 1000000; }
    boolean holds() { long at = tripsAt; return at != Long.MIN_VALUE && now() - at < FRESH; }
    void forget() { trips = Collections.emptyMap(); runs = Collections.emptyMap(); tripsAt = Long.MIN_VALUE; }

    List<City.Car> cars(City c) throws IOException {
        if (both) times(c);
        List<City.Car> out = Net.read(vehicles, MOST, in -> cars(c, in, both ? trips : Collections.<String, Trip>emptyMap(), both));
        Map<String, String> by = new HashMap<>();
        for (City.Car one : out) by.put(one.trip, one.id);
        runs = by;
        return out;
    }

    private void times(City c) throws IOException { trips = Net.read(updates, MOST, in -> trips(c, in)); tripsAt = now(); }

    List<City.Due> ahead(City c, String trip) throws IOException {
        if (!holds()) times(c);
        Trip t = trips.get(trip);
        return t == null ? new ArrayList<>() : t.ahead;
    }

    List<City.Due> leaving(City c, City.Stop s) throws IOException {
        if (!holds()) times(c);
        return leaving(c, s, trips, runs);
    }

    /** Not those that end there. */
    static List<City.Due> leaving(City c, City.Stop s, Map<String, Trip> trips, Map<String, String> runs) {
        List<City.Due> out = new ArrayList<>();
        for (Trip t : trips.values()) for (int i = 0; i < t.ahead.size() - 1; i++) {
            if (t.ahead.get(i).stop != s || t.leaves.get(i) == 0) continue;
            City.Due d = new City.Due(s, t.leaves.get(i));
            d.route = c.routes.get(t.route); d.to = d.route.goes(t.back(c), t.last()); d.car = runs.containsKey(t.id) ? runs.get(t.id) : "";
            out.add(d);
        }
        Collections.sort(out, (a, b) -> Long.compare(a.at, b.at));
        return out.size() > 60 ? new ArrayList<>(out.subList(0, 60)) : out;
    }

    // ------------------------------------------------------------ the two files

    static Map<String, Trip> trips(City c, InputStream in) throws IOException {
        Map<String, Trip> out = new HashMap<>();
        int[] times = {0};
        entries(in, e -> {
            while (e.next()) {
                if (e.field != 3) continue;
                Trip t = trip(e.part());
                if (!c.routes.containsKey(t.route) || t.off) continue;
                for (Part u = e.part(); u.next(); ) {
                    if (u.field != 2 || times[0] >= TIMES) continue;
                    String stop = ""; long comes = 0, goes = 0; boolean skipped = false;
                    for (Part s = u.part(); s.next(); ) switch (s.field) {
                        case 2: comes = time(s.part()); break;
                        case 3: goes = time(s.part()); break;
                        case 4: stop = s.text(); break;
                        case 5: skipped = s.value != 0; break;
                        default:
                    }
                    City.Stop at = c.byId.get(stop);
                    if (at == null || skipped || comes == 0 && goes == 0) continue;
                    t.ahead.add(new City.Due(at, comes != 0 ? comes : goes));
                    t.leaves.add(goes);
                    times[0]++;
                }
                if (!t.ahead.isEmpty()) out.put(t.id, t);
            }
        });
        return out;
    }

    /** The trip in a TripUpdate or a VehiclePosition. */
    private static Trip trip(Part of) throws IOException {
        Trip t = new Trip();
        while (of.next()) if (of.field == 1 && of.type == 2) for (Part d = of.part(); d.next(); ) switch (d.field) {
            case 1: t.id = d.text(); break;
            case 4: t.off = d.value == 3; break;
            case 5: t.route = d.text(); break;
            case 6: t.way = (int) d.value; break;
            default:
        }
        return t;
    }

    /** In ms, or 0. */
    private static long time(Part p) throws IOException { long at = 0; while (p.next()) if (p.field == 2) at = p.value * 1000; return at; }

    /** numbers: the id of a vehicle is the number on the car. Those that make no trip stand in a yard. */
    static List<City.Car> cars(City c, InputStream in, Map<String, Trip> trips, boolean numbers) throws IOException {
        List<City.Car> out = new ArrayList<>();
        entries(in, e -> {
            String entry = "";
            while (e.next()) {
                if (e.field == 1) entry = e.text();
                if (e.field != 4) continue;
                Trip t = trip(e.part());
                City.Route route = c.routes.get(t.route);
                if (route == null || t.id.isEmpty() || out.size() >= City.MANY) continue;
                String id = "", stop = ""; int state = -1; long at = 0;
                double lat = Double.NaN, lon = Double.NaN, speed = -1, bearing = Double.NaN;
                for (Part v = e.part(); v.next(); ) switch (v.field) {
                    case 2: for (Part p = v.part(); p.next(); ) switch (p.field) {
                        case 1: lat = p.real(); break;
                        case 2: lon = p.real(); break;
                        case 3: bearing = p.real(); break;
                        case 5: speed = p.real() * 3.6; break;
                        default:
                    } break;
                    case 4: state = (int) v.value; break;
                    case 5: at = v.value * 1000; break;
                    case 7: stop = v.text(); break;
                    case 8: for (Part p = v.part(); p.next(); ) if (p.field == 1) id = p.text(); break;
                    default:
                }
                if (id.isEmpty()) id = entry;
                if (id.isEmpty() || at <= 0 || !(Math.abs(lat) < 85 && Math.abs(lon) <= 180) || lat == 0 && lon == 0) continue;
                City.Car k = new City.Car();
                k.id = "M" + id; k.trip = t.id; k.route = route; k.at = at; k.rx = Geo.x(lon); k.ry = Geo.y(lat);
                k.speed = speed >= 0 ? (float) Math.min(200, speed) : -1;
                k.bearing = Double.isNaN(bearing) ? 0 : (float) bearing;
                if (numbers && id.matches("\\d{1,5}")) k.cars = new String[] {id};
                k.stop = c.byId.get(stop);
                Trip then = trips.get(t.id);
                if (k.stop == null && then != null) for (City.Due d : then.ahead) { k.stop = d.stop; if (d.at > at - 30000) break; }
                k.stands = state == 1 || state < 0 && k.stop != null && speed >= 0 && speed < 2 && Math.hypot(k.stop.x - k.rx, k.stop.y - k.ry) * Rails.kmPerWorld(k.ry) < STANDS;
                k.back = t.way >= 0 ? t.way == 1 : back(k, then == null ? null : then.last(), !Double.isNaN(bearing));
                k.to = route.goes(k.back, then == null ? null : then.last());
                out.add(k);
            }
        });
        return out;
    }

    /** Whether a train goes the other way than its line's ways, when nobody says: by where it ends, or else by where it looks. */
    private static boolean back(City.Car k, City.Stop last, boolean looks) {
        Rails.Way best = null; float off = 0.4f, at = 0;
        for (Rails.Way w : k.route.ways) { float[] near = w.nearest(k.rx, k.ry, 0); if (near[1] < off) { off = near[1]; at = near[0]; best = w; } }
        if (best == null) return false;
        if (last != null) { float[] end = best.nearest(last.x, last.y, 0); if (end[1] < 0.3f && Math.abs(end[0] - at) > 0.1f) return end[0] < at; }
        if (!looks) return false;
        int i = best.before(at);
        return Math.cos(Math.atan2(best.x[i + 1] - best.x[i], best.y[i] - best.y[i + 1]) - Math.toRadians(k.bearing)) < 0;
    }

    // ------------------------------------------------------------ protocol buffers

    interface Entry { void take(Part e) throws IOException; }

    /** Every entry of a feed, one after the other. Anything that isn't a feed throws. */
    static void entries(InputStream from, Entry to) throws IOException {
        InputStream in = new BufferedInputStream(from, 16384);
        boolean any = false;
        for (int first; (first = in.read()) >= 0; ) {
            long key = number(in, first);
            if ((key & 7) != 2) throw new IOException("another answer than usual");
            long n = number(in, in.read());
            if (n < 0 || n > ENTRY) throw new IOException("an entry of " + n);
            byte[] b = new byte[(int) n];
            for (int had = 0, k; had < n; had += k) if ((k = in.read(b, had, (int) n - had)) < 0) throw new EOFException();
            any |= key >> 3 == 1;
            if (key >> 3 == 2) to.take(new Part(b, 0, b.length));
        }
        if (!any) throw new IOException("another answer than usual");
    }

    private static long number(InputStream in, int b) throws IOException {
        long v = 0;
        for (int shift = 0; shift < 64; shift += 7, b = in.read()) { if (b < 0) throw new EOFException(); v |= (long) (b & 127) << shift; if (b < 128) return v; }
        throw new IOException("a number without end");
    }

    /** One message, field by field: next(), then what it says. */
    static final class Part {
        private final byte[] b;
        private final int end;
        private int at, from;
        int field, type;
        long value;            // Of a number, or how long the text or the part is.
        Part(byte[] b, int at, int end) { this.b = b; this.at = at; this.end = end; }

        private long number() throws IOException {
            long v = 0;
            for (int shift = 0; shift < 64; shift += 7) { if (at >= end) throw new EOFException(); byte k = b[at++]; v |= (long) (k & 127) << shift; if (k >= 0) return v; }
            throw new IOException("a number without end");
        }

        private long plain(int n) throws IOException { if (end - at < n) throw new EOFException(); long v = 0; for (int i = 0; i < n; i++) v |= (b[at++] & 255L) << 8 * i; return v; }

        boolean next() throws IOException {
            if (at >= end) return false;
            long key = number();
            field = (int) (key >>> 3); type = (int) (key & 7);
            switch (type) {
                case 0: value = number(); break;
                case 1: value = plain(8); break;
                case 5: value = plain(4); break;
                case 2: value = number(); if (value < 0 || value > end - at) throw new EOFException(); from = at; at += (int) value; break;
                default: throw new IOException("another answer than usual");
            }
            return true;
        }

        private void has() throws IOException { if (type != 2) throw new IOException("another answer than usual"); }
        Part part() throws IOException { has(); return new Part(b, from, from + (int) value); }
        String text() throws IOException { has(); return new String(b, from, (int) Math.min(80, value), "UTF-8"); }
        double real() { return type == 5 ? Float.intBitsToFloat((int) value) : Double.longBitsToDouble(value); }
    }
}
