package com.flightframe;

import android.util.JsonReader;
import android.util.JsonToken;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A city's own trains: its lines and stations, from its file in assets (tools/make_boston.py, tools/make_city.py), and where its trains are by now. They are reported
 * every few seconds and stop every few minutes, other than those of Train: so each goes on from where it was reported to its next station at a
 * usual speed, waits there for the next report, and nobody works out a timetable. Not changed after reading, but for the trains: main thread.
 */
final class City {
    static final class Route {
        final String id, name;
        final String look;                // What it is called in the livery file, see Metro.
        final int color;
        final char kind;                  // s subway, t streetcar or light rail, c commuter rail.
        final List<Rails.Way> ways = new ArrayList<>();  // All lead to where trains of direction 0 go.
        private final String[][] ends = {{}, {}};  // The stations where trains of direction 0 and 1 end, the most common first,
        private final boolean[] most = {false, false};  // and whether nearly all end at that one.
        /** Where a train goes whose last known station is this one, or null. That may be one on the way: times are told for an hour ahead. "" when nobody knows. */
        String goes(boolean back, Stop last) {
            int way = back ? 1 : 0;
            if (last != null) for (String s : ends[way]) if (s.equals(last.code)) return last.name;
            return most[way] ? names[way] : "";
        }
        private final String[] names = {"", ""};
        private final float usual, metres;
        Route(String[] f, String tag) {
            id = f[1]; name = f[2]; kind = f[3].charAt(0); color = color(f[4]); look = tag + id;
            usual = f.length > 6 ? (float) Tables.number(f[5], 5, 200) : kind == 'c' ? 55 : kind == 's' ? 32 : 18;
            metres = f.length > 6 ? (float) Tables.number(f[6], 5, 400) : kind == 'c' ? 180 : kind == 's' ? 115 : 45;
        }
        /** Km an hour between stations, when nobody says. */
        float usual() { return usual; }
        /** In meters. */
        float metres() { return metres; }
    }

    static final class Stop {
        final String code, name;
        final double lat, lon, x, y;
        final boolean city;               // More than commuter trains stop there.
        final boolean below;              // Known to be below ground.
        Stop(String[] f) {
            code = f[1]; name = f[2]; lat = Tables.number(f[3], -85, 85); lon = Tables.number(f[4], -180, 180);
            x = Geo.x(lon); y = Geo.y(lat);
            city = !f[5].equals("c"); below = f[5].indexOf('u') >= 0;
        }
    }

    /** A piece of a line, as it is drawn. */
    static final class Piece {
        final int color;
        final boolean thin;
        final float side;                 // Where several lines share a track they are drawn side by side: this many widths to the right.
        final double[] x, y;
        double west = 9, east = -9, north = 9, south = -9;
        Piece(int color, boolean thin, float side, double[][] at) {
            this.color = color; this.thin = thin; this.side = side; x = at[0]; y = at[1];
            for (double v : x) { west = Math.min(west, v); east = Math.max(east, v); }
            for (double v : y) { north = Math.min(north, v); south = Math.max(south, v); }
        }
    }

    /** When a train comes to a station ahead; or, for the card of a station, leaves it. */
    static final class Due {
        final Stop stop; final long at;
        Route route; String to = "", number = "", car = "";  // Only for a station: which train that is, as in Car.
        Due(Stop stop, long at) { this.stop = stop; this.at = at; }
    }

    static final class Car {
        String id = "", trip = "", to = "", number = "";
        String[] cars = {};      // The numbers of its cars, the front one first, when somebody says.
        Route route;
        Stop stop;                // Where it is or goes next; null when nobody said.
        boolean stands, back;     // back: it goes the other way than its line's ways.
        double rx, ry;            // Where it was reported.
        float speed = -1, bearing;
        long at;                  // When.
        int missed;               // In so many answers in a row it wasn't there.
        Rails.Way way;            // Null when it isn't on any of its line's.
        private float told, until;  // How far along the way that is, and its next station.
        float km;                 // And where it is drawn.
        double x, y;
        float course, sx, sy;     // And where that is on the screen.
        final MapView.Word word = new MapView.Word();
        private long placedAt;

        /** Finds its place on its line, and goes on from where the one of the last report was drawn. */
        void on(Car old, long now) {
            way = null;
            float best = OFF;
            for (Rails.Way w : route.ways) {
                float[] near = w.nearest(rx, ry, 0);
                float far = near[1] + (stop == null ? 0 : w.nearest(stop.x, stop.y, 0)[1]);  // Where lines part, the one that also leads to its next station.
                if (near[1] < OFF && far < best - 0.002f) { best = far; way = w; told = near[0]; }
            }
            x = rx; y = ry; course = bearing;
            if (way == null) return;
            until = stop == null ? told : way.nearest(stop.x, stop.y, 0)[0];
            km = told;
            if (old != null && old.way != null && old.placedAt > 0) {
                float[] was = way.nearest(old.x, old.y, 0);
                if (was[1] < 0.1f) { km = was[0]; placedAt = old.placedAt; }
            }
            place(now);
        }

        /** How far along it should be by now. */
        float should(long now) {
            float left = (until - told) * (back ? -1 : 1);
            if (stands || left <= 0) return told;
            float hours = Math.max(0, Math.min(now - at, GOES_ON)) / 3600000f;
            return told + Math.min(left, hours * (speed >= 5 ? speed : route.usual())) * (back ? -1 : 1);
        }

        /** Where to draw it. Nobody is to see it jump or go backward: it waits when it was ahead, and catches up when it is behind. */
        void place(long now) {
            if (way == null) return;
            float to = should(now), ahead = (to - km) * (back ? -1 : 1), step = Math.max(0, Math.min(now - placedAt, 5000)) / 3600000f;
            if (placedAt == 0 || now - placedAt > UNSEEN || ahead > FAR || ahead < -BACK) km = to;
            else if (ahead > 0) km += Math.min(ahead, step * Math.max(route.usual() * 1.6f, ahead * 120)) * (back ? -1 : 1);  // Made up for within half a minute.
            placedAt = now;
            x = way.x(km); y = way.y(km);
            int i = way.before(km);
            course = (float) (Math.toDegrees(Math.atan2(way.x[i + 1] - way.x[i], way.y[i] - way.y[i + 1])) + (back ? 540 : 360)) % 360;
        }
    }

    private static final float OFF = 0.4f;      // Km from its line, and its next station with that.
    private static final float FAR = 3, BACK = 0.8f;  // Km: farther off it appears at its new place.
    private static final long GOES_ON = 3 * 60000, UNSEEN = 20000;
    static final long OLD = 25 * 60000;         // At the ends of lines they stand for long without a word.
    static final int MANY = 400;                // Trains. A weekday's rush hour has about 200.

    final Map<String, Route> routes = new HashMap<>();
    final List<Piece> pieces = new ArrayList<>();
    final List<Stop> stops = new ArrayList<>();
    final Map<String, Stop> byId = new HashMap<>();  // By the id of a platform, and of the station.
    double west = 9, east = -9, north = 9, south = -9;  // What all of it lies within, as in Geo.

    City(InputStream in) throws IOException { this(in, ""); }

    /** tag: as in Transit. */
    City(InputStream in, String tag) throws IOException {
        Geo.Rows rows = new Geo.Rows();
        BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        for (String l; (l = r.readLine()) != null; ) {
            if (l.isEmpty() || l.charAt(0) == '#') continue;
            String[] f = l.split("\t", -1);
            switch (l.charAt(0)) {
                case 'L': routes.put(f[1], new Route(f, tag)); break;
                case 'T': { Route one = routes.get(f[1]); int way = f[2].equals("1") ? 1 : 0; one.ends[way] = f[4].split(","); one.most[way] = f[3].equals("1"); break; }
                case 'W': { double[][] at = points(f[2], rows); routes.get(f[1]).ways.add(new Rails.Way(at[0], at[1], true)); break; }
                case 'P': pieces.add(new Piece(color(f[1]), f[2].equals("c"), f.length > 4 ? (float) Tables.number(f[4], -9, 9) : 0, points(f[3], rows))); break;
                case 'S': {
                    Stop s = new Stop(f);
                    stops.add(s);
                    byId.put(s.code, s);
                    for (String id : f[6].split(",")) byId.put(id, s);
                    west = Math.min(west, s.x); east = Math.max(east, s.x); north = Math.min(north, s.y); south = Math.max(south, s.y);
                    break;
                }
                default:
            }
        }
        if (stops.isEmpty() || routes.isEmpty()) throw new IOException("no lines");
        for (Route one : routes.values()) for (int way = 0; way < 2; way++) if (one.ends[way].length > 0) { Stop s = byId.get(one.ends[way][0]); if (s != null) one.names[way] = s.name; }
    }

    private static int color(String s) { return 0xff000000 | Integer.parseInt(s.substring(1), 16); }

    /** As in Google's "encoded polylines": five bits in a letter, the lowest first. */
    static double[][] points(String s, Geo.Rows rows) {
        double[] x = new double[s.length() / 2 + 1], y = new double[x.length];
        int n = 0;
        int[] sum = new int[2];
        for (int i = 0; i < s.length(); n++) {
            for (int k = 0; k < 2; k++) {
                int v = 0, shift = 0, b;
                do { b = s.charAt(i++) - 63; v |= (b & 31) << shift; shift += 5; } while (b >= 32);
                sum[k] += (v & 1) != 0 ? ~(v >> 1) : v >> 1;
            }
            x[n] = Geo.x(sum[1] / 1e5); y[n] = rows.y(sum[0] / 1e5);
        }
        return new double[][] {java.util.Arrays.copyOf(x, n), java.util.Arrays.copyOf(y, n)};
    }

    // ------------------------------------------------------------ the answers of api-v3.mbta.com

    private static String text(JsonReader r) throws IOException {
        JsonToken t = r.peek();
        if (t == JsonToken.STRING || t == JsonToken.NUMBER) { String s = r.nextString(); return s.length() > 80 ? s.substring(0, 80) : s; }
        r.skipValue();
        return "";
    }

    private static double number(JsonReader r) throws IOException { try { return Double.parseDouble(text(r)); } catch (NumberFormatException e) { return Double.NaN; } }

    /** {"route": {"data": {"id": "Red", ...}}, "stop": {"data": null}, ...}: the ids by their name. */
    private static Map<String, String> links(JsonReader r) throws IOException {
        Map<String, String> out = new HashMap<>();
        r.beginObject();
        while (r.hasNext()) {
            String what = r.nextName();
            if (r.peek() != JsonToken.BEGIN_OBJECT) { r.skipValue(); continue; }
            r.beginObject();
            while (r.hasNext()) {
                if (!r.nextName().equals("data") || r.peek() != JsonToken.BEGIN_OBJECT) { r.skipValue(); continue; }
                r.beginObject();
                while (r.hasNext()) if (r.nextName().equals("id")) out.put(what, text(r)); else r.skipValue();
                r.endObject();
            }
            r.endObject();
        }
        r.endObject();
        return out;
    }

    /** One to five of them, and nothing else. By hand: as a pattern it was most of the work of reading the trains. */
    private static boolean digits(String s) {
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) < '0' || s.charAt(i) > '9') return false;
        return !s.isEmpty() && s.length() <= 5;
    }

    /** [{"label": "1938", ...}, ...]: the labels with a space between them. */
    private static String labels(JsonReader r) throws IOException {
        StringBuilder out = new StringBuilder();
        r.beginArray();
        while (r.hasNext()) {
            if (r.peek() != JsonToken.BEGIN_OBJECT) { r.skipValue(); continue; }
            r.beginObject();
            while (r.hasNext()) if (r.nextName().equals("label")) { String s = text(r); if (digits(s) && out.length() < 70) out.append(out.length() == 0 ? "" : " ").append(s); } else r.skipValue();
            r.endObject();
        }
        r.endArray();
        return out.toString();
    }

    private interface Thing { void take(Map<String, String> said, String id, Map<String, String> links); }

    /** Every thing in the list with this name: what is said of it, its id, and what belongs to it. One at a time. */
    private static void things(JsonReader r, Thing to) throws IOException {
        r.beginArray();
        while (r.hasNext()) {
            Map<String, String> said = new HashMap<>(), links = new HashMap<>();
            String id = "";
            r.beginObject();
            while (r.hasNext()) switch (r.nextName()) {
                case "id": id = text(r); break;
                case "relationships": links = links(r); break;
                case "attributes":
                    r.beginObject();
                    while (r.hasNext()) { String k = r.nextName(); said.put(k, k.equals("carriages") && r.peek() == JsonToken.BEGIN_ARRAY ? labels(r) : text(r)); }
                    r.endObject();
                    break;
                default: r.skipValue();
            }
            r.endObject();
            to.take(said, id, links);
        }
        r.endArray();
    }

    private static double number(String s) { try { return s == null ? Double.NaN : Double.parseDouble(s); } catch (NumberFormatException e) { return Double.NaN; } }
    private static String or(String s) { return s == null ? "" : s; }

    /** All trains. Any thread. */
    List<Car> cars(InputStream in) throws IOException {
        final List<Car> out = new ArrayList<>();
        final Map<String, String[]> trips = new HashMap<>();
        JsonReader r = new JsonReader(new InputStreamReader(in, "UTF-8"));
        boolean any = false;
        r.beginObject();
        while (r.hasNext()) {
            String name = r.nextName();
            if (name.equals("data")) {
                any = true;
                things(r, (said, id, links) -> {
                    double lat = number(said.get("latitude")), lon = number(said.get("longitude")), speed = number(said.get("speed")), bearing = number(said.get("bearing"));
                    Route route = routes.get(or(links.get("route")));
                    if (route == null || id.isEmpty() || out.size() >= MANY || !(Math.abs(lat) < 85 && Math.abs(lon) <= 180)) return;
                    Car c = new Car();
                    c.id = "M" + id; c.route = route; c.trip = or(links.get("trip")); c.stop = byId.get(or(links.get("stop")));
                    c.rx = Geo.x(lon); c.ry = Geo.y(lat); c.at = Train.time(said.get("updated_at"));
                    c.stands = "STOPPED_AT".equals(said.get("current_status"));
                    String cars = or(said.get("carriages"));
                    if (!cars.isEmpty()) c.cars = cars.split(" ");
                    c.back = "1".equals(said.get("direction_id"));
                    c.speed = Double.isNaN(speed) ? -1 : (float) Math.max(0, Math.min(200, speed * 3.6));
                    c.bearing = Double.isNaN(bearing) ? 0 : (float) bearing;
                    if (c.at > 0) out.add(c);
                });
            } else if (name.equals("included")) things(r, (said, id, links) -> trips.put(id, new String[] {or(said.get("headsign")), or(said.get("name"))}));
            else r.skipValue();
        }
        r.endObject();
        if (!any) throw new IOException("another answer than usual");
        for (Car c : out) { String[] t = trips.get(c.trip); if (t != null) { c.to = t[0]; if (c.route.kind == 'c') c.number = t[1]; } }
        return out;
    }

    /** The stations ahead of one train, and when it comes there. Any thread. */
    List<Due> dues(InputStream in) throws IOException {
        final List<Due> out = new ArrayList<>();
        JsonReader r = new JsonReader(new InputStreamReader(in, "UTF-8"));
        r.beginObject();
        while (r.hasNext()) if (r.nextName().equals("data")) things(r, (said, id, links) -> {
            Stop s = byId.get(or(links.get("stop")));
            String at = or(said.get("arrival_time"));
            long when = Train.time(at.isEmpty() ? said.get("departure_time") : at);
            if (s != null && when > 0 && out.size() < 60) out.add(new Due(s, when));
        }); else r.skipValue();
        r.endObject();
        java.util.Collections.sort(out, (a, b) -> Long.compare(a.at, b.at));
        return out;
    }

    /** The next trains that leave a station. Those that end there, and those that were cancelled, have no time of leaving. Any thread. */
    List<Due> leaving(InputStream in) throws IOException {
        final List<Due> out = new ArrayList<>();
        final List<String> of = new ArrayList<>();
        final Map<String, String[]> trips = new HashMap<>();
        JsonReader r = new JsonReader(new InputStreamReader(in, "UTF-8"));
        boolean any = false;
        r.beginObject();
        while (r.hasNext()) {
            String name = r.nextName();
            if (name.equals("data")) {
                any = true;
                things(r, (said, id, links) -> {
                    Due d = new Due(byId.get(or(links.get("stop"))), Train.time(said.get("departure_time")));
                    d.route = routes.get(or(links.get("route")));
                    if (d.stop == null || d.route == null || d.at <= 0 || out.size() >= 60) return;
                    String car = or(links.get("vehicle"));
                    d.car = car.isEmpty() ? "" : "M" + car;
                    out.add(d);
                    of.add(or(links.get("trip")));
                });
            } else if (name.equals("included")) things(r, (said, id, links) -> trips.put(id, new String[] {or(said.get("headsign")), or(said.get("name"))}));
            else r.skipValue();
        }
        r.endObject();
        if (!any) throw new IOException("another answer than usual");
        for (int i = 0; i < out.size(); i++) { Due d = out.get(i); String[] t = trips.get(of.get(i)); if (t != null) { d.to = t[0]; if (d.route.kind == 'c') d.number = t[1]; } }
        java.util.Collections.sort(out, (a, b) -> Long.compare(a.at, b.at));
        return out;
    }

    /** Its station at the same place as another railroad's, or null. */
    Stop beside(double lat, double lon) {
        Stop best = null;
        double to = 0.3;
        for (Stop s : stops) { if (Math.abs(s.lat - lat) > 0.01 || Math.abs(s.lon - lon) > 0.01) continue; double d = Geo.km(lat, lon, s.lat, s.lon); if (d < to) { to = d; best = s; } }
        return best;
    }
}
