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

    /** A timetable with made-up places, as the real one can't be in this repository: two lines that share a track and part, a bus, and everything that is odd about the real one. */
    static java.io.File timetable() throws Exception {
        java.io.File f = java.io.File.createTempFile("timetable", ".zip"); f.deleteOnExit();
        try (java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(new java.io.FileOutputStream(f))) {
            String[][] files = {{"routes.txt", "\ufeffroute_id,route_long_name,route_type\r\nRED,\"Red, by way of the hill\",0\r\nBLUE,Blue,0\r\n61C,A bus,3\r\nNEW,Unknown,0\r\n"}, {"shapes.txt", ""}, {"stop_times.txt", ""}, {"stops.txt", "stop_id,stop_name,stop_lat,stop_lon\n"}, {"trips.txt", "route_id,trip_id,direction_id,shape_id\n"}};
            StringBuilder shapes = new StringBuilder("shape_id,shape_pt_lat,shape_pt_lon,shape_pt_sequence\n"), times = new StringBuilder("trip_id,arrival_time,stop_id,stop_sequence\n"), stops = new StringBuilder(files[3][1]), trips = new StringBuilder(files[4][1]);
            // Gateway, Wood Street and Steel Plaza on one line to the south, then RED goes on, and BLUE turns to the west.
            String[] names = {"GATEWAY STATION", "\"WOOD STREET STATION\"", "Steel Plaza Station Platform 1", "MT LEBANON STATION", "ST ANNE'S AT HILL"}; double[][] at = {{40.44, -80.0}, {40.43, -80.0}, {40.42, -80.0}, {40.40, -80.0}, {40.42, -80.03}};
            for (int i = 0; i < 5; i++) for (int k = 0; k < 2; k++) stops.append(10 * (i + 1) + k).append(',').append(names[i]).append(',').append(at[i][0]).append(',').append(at[i][1] + k * 0.0001).append('\n');
            stops.append("900,A BUS STOP,40.5,-80.1\n");
            int[][] runs = {{0, 1, 2, 3}, {0, 1, 2, 4}};
            for (int r = 0; r < 2; r++) for (int way = 0; way < 2; way++) {
                String shape = "s" + r + way; int n = 4; for (int i = 0; i < n; i++) { double[] p = at[runs[r][way == 0 ? i : n - 1 - i]]; shapes.append(shape).append(',').append(p[0]).append(',').append(p[1]).append(',').append(10 * (i + 1)).append('\n'); }
                for (int t = 0; t < 10; t++) { String id = "t" + r + way + t; trips.append(r == 0 ? "RED," : "BLUE,").append(id).append(',').append(way).append(',').append(shape).append('\n'); for (int i = 0; i < (t == 0 ? 3 : n); i++) times.append(id).append(",8:00:00,").append(10 * (runs[r][way == 0 ? i : n - 1 - i] + 1) + way).append(',').append(i + 1).append('\n'); }
            }
            for (int t = 0; t < 3000; t++) for (int i = 0; i < 20; i++) times.append("bus").append(t).append(",9:00:00,900,").append(i).append('\n');
            trips.append("61C,bus1,0,sb\nNEW,n1,0,sb\n"); shapes.append("sb,40.5,-80.1,1\nsb,40.6,-80.1,2\n");
            files[1][1] = shapes.toString(); files[2][1] = times.toString(); files[3][1] = stops.toString(); files[4][1] = trips.toString();
            for (String[] one : files) { z.putNextEntry(new java.util.zip.ZipEntry(one[0])); z.write(one[1].getBytes("UTF-8")); z.closeEntry(); }
        }
        return f;
    }
    static byte[] made() throws Exception { ByteArrayOutputStream o = new ByteArrayOutputStream(); Timetable.make(timetable(), o); return o.toByteArray(); }

    /** What a frame makes of a timetable, and when it asks for it. */
    static void permit() throws Exception {
        String s = new String(made(), "UTF-8");
        is("the notice that the license wants", s.contains("# " + Timetable.NOTICE), true);
        StringBuilder lines = new StringBuilder(), stops = new StringBuilder(); int shared = 0, alone = 0;
        for (String l : s.split("\n")) { String[] f = l.split("\t"); if (f[0].equals("T")) lines.append(f[1]).append(f[2]).append(f[3]).append(f[4]).append(' '); if (f[0].equals("S")) stops.append(f[2]).append(f[5]).append(f[6]).append("; "); if (f[0].equals("P")) { if (f[4].equals("0")) alone++; else shared++; } }
        is("where its trains end", lines, "RED0140,30 RED1110,20 BLUE0150,30 BLUE1110,20 ");
        is("its stations", stops, "Gatewaytu10,11; Wood Streettu20,21; Steel Plazatu30,31; Mt. Lebanont40,41; St. Anne's at Hillt50,51; ");
        is("one track for both lines, and one each", shared + " " + alone, "2 2");
        java.io.File broken = java.io.File.createTempFile("timetable", ".zip"); broken.deleteOnExit(); try (java.io.FileOutputStream o = new java.io.FileOutputStream(broken)) { o.write("<html>busy</html>".getBytes()); }
        String was = "taken"; try { Timetable.make(broken, new ByteArrayOutputStream()); } catch (IOException e) { was = "refused"; } is("another answer", was, "refused");
        long H = Permit.HOUR, D = Permit.DAY, now = 1000 * D;
        is("first", Permit.due(now, 0, 0, 0), true); is("there already", Permit.due(now, now - 29 * D, now - 29 * D, 0), false); is("a month later", Permit.due(now, now - 31 * D, now - 31 * D, 0), true);
        is("after a failure an hour, then two", Permit.due(now, 0, now - H + 1, 1) + " " + Permit.due(now, 0, now - H, 1) + " " + Permit.due(now, 0, now - H, 2), "false true false"); is("at the latest a day", Permit.due(now, 0, now - D, 40), true);
        StringBuilder p = new StringBuilder("<html><main class=\"x\"><h1>Developer License&nbsp;Agreement</h1><script>var a = '<p>';</script><p>PRT hereby grants you</p>"); for (int i = 1; i < 60; i++) p.append("<p>(").append(i).append(") no right to sublicense &ldquo;Data&rdquo; &amp; Licensee&#39;s duties, which go on for a while.</p>"); p.append("</main><footer>Contact</footer></html>");
        String t = Permit.terms(p.toString()); is("the license as text", t != null && t.startsWith("Developer License Agreement\n\nPRT hereby grants you\n\n(1) no right to sublicense \"Data\" & Licensee's duties") && !t.contains("<") && !t.contains("Contact") && !t.contains("var a"), true);
        is("another page", Permit.terms("<html><main>We are working on our site</main></html>"), null); is("no page", Permit.terms(""), null);
    }

    /** A file as it is in the app. */
    static City file(Transit t, int stops, String most) throws Exception {
        City c; try (InputStream in = t == Transit.PITTSBURGH ? in(made()) : new FileInputStream("assets/" + t.file)) { c = new City(in, t.tag); }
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

    /** With a real timetable and a file to write: what a frame would make of it, for comparing with build/pittsburgh.txt of tools/make_city.py. */
    public static void main(String[] args) throws Exception {
        if (args.length == 2) { try (java.io.OutputStream o = new java.io.FileOutputStream(args[1])) { Timetable.make(new java.io.File(args[0]), o); } return; }
        is("Pittsburgh isn't in the app", new java.io.File("assets/pittsburgh.txt").exists() + " " + Transit.PITTSBURGH.there, "false false");
        is("nor asked for", String.valueOf(Transit.at(Geo.x(-80.0), Geo.y(40.42), 1e-6, 1e-6)), "null");
        Transit.PITTSBURGH.there = true;
        permit();
        // The D Line has trains in one direction only for now, and half of the W Line's end short of its last station.
        City d = file(Transit.ALL[1], 67, "[101D, 103W back]"), p = file(Transit.ALL[2], 5, "[]");
        is("below ground", p.stops.stream().filter(s -> s.below).count() == 3, true);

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
