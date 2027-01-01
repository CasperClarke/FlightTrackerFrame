package com.flightframe;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The cities whose trains come as GTFS-realtime: their files, what is read from an answer, and where a train is said to go. */
public class CitiesChecks {
    private static int bad;
    static void is(String what, Object got, Object want) { boolean ok = String.valueOf(want).equals(String.valueOf(got)); if (!ok) bad++; System.out.println((ok ? "ok    " : "WRONG ") + what + (ok ? "" : ": " + got + ", not " + want)); }

    // A protocol buffer, written by hand.
    static byte[] join(byte[]... all) { ByteArrayOutputStream o = new ByteArrayOutputStream(); for (byte[] b : all) o.write(b, 0, b.length); return o.toByteArray(); }
    static byte[] number(long v) { ByteArrayOutputStream o = new ByteArrayOutputStream(); while ((v & ~127L) != 0) { o.write((int) (v & 127 | 128)); v >>>= 7; } o.write((int) v); return o.toByteArray(); }
    static byte[] n(int field, long v) { return join(number(field << 3), number(v)); }
    static byte[] part(int field, byte[]... all) { byte[] b = join(all); return join(number(field << 3 | 2), number(b.length), b); }
    static byte[] s(int field, String text) throws IOException { return part(field, text.getBytes("UTF-8")); }
    static byte[] f(int field, double v) { int i = Float.floatToIntBits((float) v); return join(number(field << 3 | 5), new byte[] {(byte) i, (byte) (i >> 8), (byte) (i >> 16), (byte) (i >> 24)}); }
    static byte[] feed(byte[]... entries) throws IOException { byte[] o = part(1, s(1, "2.0")); for (byte[] e : entries) o = join(o, part(2, e)); return o; }
    static byte[] trip(String id, String route, int way) throws IOException { return part(1, s(1, id), s(5, route), way < 0 ? new byte[0] : n(6, way)); }
    static byte[] call(String stop, long comes, long goes) throws IOException { return part(2, comes == 0 ? new byte[0] : part(2, n(2, comes)), goes == 0 ? new byte[0] : part(3, n(2, goes)), s(4, stop)); }
    static byte[] seen(String id, byte[] trip, City.Stop at, double off, int state, String next, long when, double speed) throws IOException {
        return join(s(1, id), part(4, trip, part(2, f(1, at.lat + off), f(2, at.lon), f(5, speed)), next == null ? new byte[0] : s(7, next), state < 0 ? new byte[0] : n(4, state), n(5, when), part(8, s(1, id))));
    }
    static InputStream in(byte[] b) { return new ByteArrayInputStream(b); }

    /** A file as it is in the app. */
    static City file(Transit t, int stops, String most) throws Exception {
        City c; try (InputStream in = new FileInputStream("assets/" + t.file)) { c = new City(in, t.tag); }
        Metro m; try (InputStream in = new FileInputStream("assets/liveries.txt")) { m = new Metro(in); }
        is(t.name + ": stations", c.stops.size(), stops);
        List<String> odd = new ArrayList<>(), plain = new ArrayList<>();
        for (City.Stop s : c.stops) { double near = 9; for (City.Route r : c.routes.values()) for (Rails.Way w : r.ways) near = Math.min(near, w.nearest(s.x, s.y, 0)[1]); if (near > 0.15) odd.add(s.name); if (s.name.matches(".*(Station Station|Platform|Track \\d|-Bound).*")) odd.add(s.name); }
        for (City.Route r : c.routes.values()) { if (!m.has(r.look)) plain.add(r.id); if (r.ways.isEmpty()) odd.add(r.id); for (boolean back : new boolean[] {false, true}) if (r.goes(back, null).isEmpty()) odd.add(r.id + (back ? " back" : "")); }
        Collections.sort(odd);
        is(t.name + ": its lines pass its stations, and nearly all trains end where they usually do", odd, most);
        is(t.name + ": a picture for every line", plain, "[]");
        is(t.name + ": where it is thought to be before its file was read", c.west > Geo.x(t.lon - t.wide) && c.east < Geo.x(t.lon + t.wide) && c.north > Geo.y(t.lat + t.high) && c.south < Geo.y(t.lat - t.high), true);
        double x = (c.west + c.east) / 2, y = (c.north + c.south) / 2;
        is(t.name + ": found by the map", Transit.at(x, y, 1e-6, 1e-6) == t, true);
        for (City.Stop s : c.stops) if (Transit.of(Transit.id(t, s.code)) != t || !Transit.id(t, s.code).substring(2 + t.tag.length()).equals(s.code)) is("whose station", s.code, t.name);
        return c;
    }

    public static void main(String[] args) throws Exception {
        // The D Line has trains in one direction only for now, and half of the W Line's end short of its last station.
        City d = file(Transit.ALL[1], 67, "[101D, 103W back]"), p = file(Transit.ALL[2], 51, "[]");
        is("below ground", p.byId.get("99998") != null && p.stops.stream().filter(s -> s.below).count() >= 4, true);

        long now = 1798800000L;
        City.Stop union = d.byId.get("33727"), jeffco = d.byId.get("34241"), federal = d.byId.get("33741"), airport = d.byId.get("34503");
        City.Route w = d.routes.get("103W"), a = d.routes.get("A");
        is("where a line has two ends", w.goes(true, jeffco) + ", " + w.goes(true, federal), jeffco.name + ", " + federal.name);
        is("a station on the way is no end", "'" + w.goes(true, union) + "'", "''");
        is("but where nearly all go to one, that is said", a.goes(false, d.byId.get("33727")), airport.name);

        byte[] times = feed(join(s(1, "1"), part(3, trip("t1", "A", 0), call("33727", 0, now + 60), call("34503", now + 2400, 0))),
            join(s(1, "2"), part(3, trip("bus", "15", 0), call("33727", 0, now + 60))),
            join(s(1, "3"), part(3, trip("t2", "103W", 1), call("33727", now + 30, now + 90), call("33741", now + 900, 0))),
            join(s(1, "4"), part(3, trip("t3", "A", 1), call("34503", 0, now - 600), call("33727", now + 120, 0))));
        Map<String, Gtfs.Trip> trips = Gtfs.trips(d, in(times));
        is("trains, and no buses", new java.util.TreeSet<>(trips.keySet()), "[t1, t2, t3]");
        Map<String, String> runs = new HashMap<>(); runs.put("t1", "Mcar");
        StringBuilder out = new StringBuilder(); for (City.Due one : Gtfs.leaving(d, union, trips, runs)) out.append(one.route.name).append(" to ").append(one.to).append(' ').append(one.at / 1000 - now).append(' ').append(one.car).append("; ");
        is("leaves the station: not the one that ends there", out, "A Line to " + airport.name + " 60 Mcar; W Line to " + federal.name + " 90 ; ");

        byte[] cars = feed(seen("v1", trip("t1", "A", 0), union, 0, 1, "33727", now, 0), seen("v2", trip("bus", "15", 0), union, 0, 1, "33727", now, 0), seen("v3", trip("t2", "103W", 1), union, 0.01, 2, "33741", now, 10), seen("v4", trip("", "A", 0), union, 0, 1, "33727", now, 0), seen("v5", trip("t9", "A", 0), union, 0, 2, "no such", 0, 0));
        out = new StringBuilder(); for (City.Car one : Gtfs.cars(d, in(cars), Collections.<String, Gtfs.Trip>emptyMap(), false)) out.append(one.id).append(one.stands ? " at " : " next ").append(one.stop.name).append(one.back ? " back " : " ").append(one.to).append(' ').append(Math.round(one.speed)).append(' ').append(one.cars.length).append("; ");
        is("who is where", out, "Mv1 at " + union.name + " " + airport.name + " 0 0; Mv3 next " + federal.name + " back  36 0; ");

        // Pittsburgh's trains don't say where they go next, and are known by the number on the car.
        City.Stop first = null, then = null; for (City.Stop s : p.stops) { if (s.name.equals("Gateway")) first = s; if (s.name.equals("Wood Street")) then = s; }
        trips = Gtfs.trips(p, in(feed(join(s(1, "1"), part(3, trip("r1", "RED", 1), call(first.code, now - 200, now - 180), call(then.code, now + 60, now + 80))))));
        List<City.Car> got = Gtfs.cars(p, in(feed(seen("4207", trip("r1", "RED", 1), first, 0.002, -1, null, now, 8))), trips, true);
        is("its next station comes from the times", got.get(0).stop.name + " " + got.get(0).stands + " " + got.get(0).cars[0], "Wood Street false 4207");
        got = Gtfs.cars(p, in(feed(seen("4207", trip("r1", "RED", 1), then, 0.0002, -1, null, now, 0))), trips, true);
        is("and that it stands there from where it is", got.get(0).stands, true);

        for (byte[] broken : new byte[][] {"<html>busy</html>".getBytes(), {}, java.util.Arrays.copyOf(times, times.length - 7), {10, -1, -1, -1, -1, 127}}) {
            String was = "taken"; try { Gtfs.trips(d, in(broken)); } catch (IOException e) { was = "refused"; }
            is("half an answer, or another one", was, "refused");
        }
        System.out.println(bad == 0 ? "ALL OK" : bad + " WRONG"); if (bad > 0) System.exit(1);
    }
}
