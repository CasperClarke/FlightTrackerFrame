package com.flightframe;

import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

/** Boston's lines and stations as they are in the app, and where its trains are thought to be between two reports. */
public class BostonChecks {
    static City c; static final long S = 1000, T = 1798800000000L; private static int bad;
    static void is(String what, boolean ok, Object got) { if (!ok) bad++; System.out.println((ok ? "ok    " : "WRONG ") + what + (ok ? "" : ": " + got)); }
    static City.Stop stop(String name) { for (City.Stop s : c.stops) if (s.name.equals(name)) return s; throw new IllegalArgumentException(name); }
    /** A train between two stations, this part of the way from the first to the second. */
    static City.Car car(String route, String from, String to, double part, boolean back, boolean stands, long at) {
        City.Car t = new City.Car(); t.id = "M1"; t.route = c.routes.get(route); t.stop = stop(to); t.back = back; t.stands = stands; t.at = at;
        City.Stop a = stop(from); Rails.Way w = null;
        for (Rails.Way o : t.route.ways) if (o.nearest(a.x, a.y, 0)[1] < 0.15 && o.nearest(t.stop.x, t.stop.y, 0)[1] < 0.15) w = o;
        float p = w.nearest(a.x, a.y, 0)[0], q = w.nearest(t.stop.x, t.stop.y, 0)[0], km = (float) (p + (q - p) * part);
        t.rx = w.x(km); t.ry = w.y(km); return t;
    }
    static double apart(City.Car t, double x, double y) { return Math.hypot(t.x - x, t.y - y) * Rails.kmPerWorld(y); }

    static String link(String what, String id) { return "\"" + what + "\":{\"data\":" + (id == null ? "null" : "{\"id\":\"" + id + "\",\"type\":\"" + what + "\"}") + "}"; }
    static String due(String at, String route, String stop, String trip, String car) {
        return "{\"type\":\"prediction\",\"id\":\"p\",\"attributes\":{\"arrival_time\":null,\"departure_time\":" + (at == null ? "null" : "\"" + at + "\"") + "},\"relationships\":{" + link("route", route) + "," + link("stop", stop) + "," + link("trip", trip) + "," + link("vehicle", car) + "}}";
    }

    static String seen(String id, String route, String cars) { return "{\"type\":\"vehicle\",\"id\":\"" + id + "\",\"attributes\":{\"latitude\":42.36,\"longitude\":-71.06,\"current_status\":\"STOPPED_AT\",\"updated_at\":\"2027-01-01T01:20:00-05:00\"" + cars + "},\"relationships\":{" + link("route", route) + "," + link("stop", "70061") + "," + link("trip", "t") + "}}"; }
    static String names(java.util.List<Metro.Coach> l) { StringBuilder b = new StringBuilder(); for (Metro.Coach k : l) b.append(k.kind.name).append(k.number.isEmpty() ? "" : "=" + k.number).append(' '); return b.toString().trim(); }
    /** Which cars a train is shown with. */
    static void cars() throws Exception {
        Metro m; try (InputStream in = new FileInputStream("assets/liveries.txt")) { m = new Metro(in); }
        StringBuilder none = new StringBuilder(); for (City.Route r : c.routes.values()) if (m.has(r.id) == (r.kind == 'c')) none.append(r.id).append(' ');
        is("a picture for each subway and streetcar line, none for commuter trains", none.length() == 0, none);
        java.util.List<City.Car> all = c.cars(new ByteArrayInputStream(("{\"data\":[" + seen("R-1", "Red", ",\"carriages\":[{\"occupancy_status\":\"X\",\"label\":\"1938\"},{\"label\":\"1939\"},{\"label\":null},{\"label\":\"a\\\"b\"}]") + "," + seen("R-2", "Red", ",\"carriages\":[]") + "," + seen("R-3", "Blue", "") + "]}").getBytes("UTF-8")));
        is("the numbers of its cars, and only numbers", all.size() == 3 && String.join(" ", all.get(0).cars).equals("1938 1939") && all.get(1).cars.length == 0 && all.get(2).cars.length == 0, all.size());
        String[][] t = {{"Red", "1938 1939 1940", "red4=1938 red4.r=1939 red4=1940"}, {"Red", "1857 1743 1522", "red3=1857 red2.r=1743 red1=1522"}, {"Orange", "1432 1433", "orange=1432 orange.r=1433"}, {"Blue", "0713 0712", "blue=0713 blue.r=0712"},
            {"Green-D", "3647 3821 3904", "type7=3647 type8=3821 type9=3904"}, {"Mattapan", "3265", "pcc=3265"}, {"Red", "", "red3 red3.r red3 red3.r red3 red3.r"}, {"Green-B", "", "type7 type7"}, {"Green-B", "4001", "type7=4001"}, {"CR-Providence", "1938", ""}};
        for (String[] o : t) { String got = names(m.train(o[0], o[1].isEmpty() ? new String[0] : o[1].split(" "))); is(o[0] + " " + o[1], got.equals(o[2]), got); }
        is("a number nobody knows isn't called certain", !m.sure("Green-B", new String[] {"4001"}) && !m.sure("Red", new String[0]) && m.sure("Red", new String[] {"1938"}), "");
        is("below ground, and the one that never is", !m.land("Red", false, false).open && m.land("Mattapan", false, false).open && m.land("Red", true, false) != m.land("Red", false, false) && m.land("Red", true, false).signs.length == 2, "");
        String filled = MetroScene.fill("[\"0####\",\"####\",\"#WIN\",\"#LINE\"]", "1522", 0xfff0544a, true), empty = MetroScene.fill("[\"0####\",\"####\"]", "", 0, false);
        is("its number, light and the line's color", filled.equals("[\"01522\",\"1522\",\"#f6e3ae\",\"#f0544a\"]") && empty.equals("[\" \",\" \"]"), filled + empty);
    }

    public static void main(String[] a) throws Exception {
        try (InputStream in = new FileInputStream("assets/boston.txt")) { c = new City(in); }
        is("all its lines", c.routes.size() >= 20 && c.stops.size() > 240 && c.byId.containsKey("70061") && c.byId.containsKey("Alewife-01"), c.routes.size() + " " + c.stops.size());
        StringBuilder none = new StringBuilder(); int points = 0;
        for (City.Route r : c.routes.values()) if (r.ways.isEmpty()) none.append(r.id).append(' ');
        is("each has a way", none.length() == 0, none);
        for (City.Stop s : c.stops) { double off = 9; for (City.Route r : c.routes.values()) for (Rails.Way w : r.ways) off = Math.min(off, w.nearest(s.x, s.y, 0)[1]); if (off > 0.25) none.append(s.name).append(' ').append(off).append("; "); }
        is("each station is on a line", none.length() == 0, none);
        double lost = 0;
        for (City.Route r : c.routes.values()) for (Rails.Way w : r.ways) for (float k = 0; k < w.length(); k += 0.3f) { double off = 9; for (City.Piece p : c.pieces) if (p.color == r.color) off = Math.min(off, new Rails.Way(p.x, p.y, true).nearest(w.x(k), w.y(k), 0)[1]); lost = Math.max(lost, off); }
        is("all that trains run on is drawn", lost < 0.08, lost + " km");
        for (City.Piece p : c.pieces) points += p.x.length;
        is("few enough points to draw", points < 5000, points);

        // Park Street to Downtown Crossing and on, toward Braintree: direction 0.
        City.Car t = car("Red", "Harvard", "Central", 0.2, false, false, T); t.on(null, T); double x0 = t.x, y0 = t.y, most = 0; boolean ever = false; double before = apart(t, t.stop.x, t.stop.y);
        for (int i = 1; i <= 300; i++) { double ox = t.x, oy = t.y; t.place(T + i * S); most = Math.max(most, apart(t, ox, oy) * 3600); double now = apart(t, t.stop.x, t.stop.y); ever |= now > before + 0.001 && now > 0.1; before = now; }
        is("goes on to its next station and waits there", apart(t, t.stop.x, t.stop.y) < 0.12 && !ever, apart(t, t.stop.x, t.stop.y));
        is("at a usual speed", most < 32 * 1.7, most + " km/h");
        City.Car b = car("Red", "Central", "Harvard", 0.2, true, false, T); b.on(null, T); b.place(T + 30 * S); float one = b.course; City.Car f = car("Red", "Harvard", "Central", 0.8, false, false, T); f.on(null, T);
        is("the other way it looks the other way", Math.abs(Math.IEEEremainder(one - f.course, 360)) > 120, one + " " + f.course);
        is("and goes that way", apart(b, stop("Harvard").x, stop("Harvard").y) < 0.8 * Geo.km(stop("Harvard").lat, stop("Harvard").lon, stop("Central").lat, stop("Central").lon) * 1.3, "");
        // A report behind where it is drawn, and one ahead.
        City.Car g = car("Red", "Harvard", "Central", 0.1, false, false, T); g.on(null, T); for (int i = 1; i <= 60; i++) g.place(T + i * S); double gx = g.x, gy = g.y;
        City.Car h = car("Red", "Harvard", "Central", 0.15, false, true, T + 60 * S); h.on(g, T + 60 * S); double moved = apart(h, gx, gy); for (int i = 61; i < 90; i++) h.place(T + i * S);
        is("a report behind it: it waits and doesn't go back", moved < 0.03 && apart(h, gx, gy) < 0.03, moved + " " + apart(h, gx, gy));
        City.Car j = car("Red", "Harvard", "Central", 0.7, false, false, T + 90 * S); j.on(h, T + 90 * S); double jump = apart(j, gx, gy); for (int i = 91; i < 135; i++) j.place(T + i * S);
        is("one ahead: no jump, and it catches up", jump < 0.05 && apart(j, j.rx, j.ry) < 0.7 && j.km >= 0, jump + " " + apart(j, j.rx, j.ry));
        City.Car k = car("Red", "Andrew", "JFK/UMass", 0.5, false, true, T + 140 * S); k.on(j, T + 140 * S);
        is("far off: at its new place at once", apart(k, k.rx, k.ry) < 0.05, apart(k, k.rx, k.ry));
        // Where the line parts.
        City.Car q = car("Red", "JFK/UMass", "North Quincy", 0.02, false, false, T), v = car("Red", "JFK/UMass", "Savin Hill", 0.05, false, false, T); q.on(null, T); v.on(null, T);
        is("at a fork: on the way to its next station", q.way.nearest(q.stop.x, q.stop.y, 0)[1] < 0.2 && v.way.nearest(v.stop.x, v.stop.y, 0)[1] < 0.2 && q.way != v.way, "");
        City.Car o = car("Red", "Harvard", "Central", 0.5, false, false, T); o.ry += 3 / Rails.kmPerWorld(o.ry); o.on(null, T); o.place(T + 60 * S);
        is("off its line: where it was reported", o.way == null && apart(o, o.rx, o.ry) < 0.001, o.way);
        // The card of a station.
        String two = "{\"data\":[" + due("2027-01-01T01:30:00-05:00", "Orange", "70015", "t1", "O-1") + "," + due("2027-01-01T01:20:00-05:00", "CR-Providence", "NEC-2276", "t2", null) + "," + due(null, "Orange", "70015", "t1", "O-2")
            + "],\"included\":[{\"type\":\"trip\",\"id\":\"t1\",\"attributes\":{\"headsign\":\"Oak Grove\",\"name\":\"\"}},{\"type\":\"trip\",\"id\":\"t2\",\"attributes\":{\"headsign\":\"Providence\",\"name\":\"845\"}}]}";
        java.util.List<City.Due> next = c.leaving(new ByteArrayInputStream(two.getBytes("UTF-8")));
        is("a station's trains by time, without those that don't leave", next.size() == 2 && next.get(0).to.equals("Providence") && next.get(0).number.equals("845") && next.get(1).car.equals("MO-1") && next.get(1).number.isEmpty(), next.size());
        is("Amtrak's stations are found among them", c.beside(42.3473, -71.0752) == stop("Back Bay") && c.beside(42.3522, -71.0553) == stop("South Station") && c.beside(41.83, -71.41) != stop("Back Bay") && c.beside(40.75, -73.99) == null, c.beside(42.3473, -71.0752));
        cars();
        boolean threw = false; try { new City(new ByteArrayInputStream(new byte[0])); } catch (IOException e) { threw = true; }
        is("an empty file is refused", threw, "taken");
        System.out.println(bad == 0 ? "ALL OK" : bad + " WRONG"); System.exit(bad == 0 ? 0 : 1);
    }
}
