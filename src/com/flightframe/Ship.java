package com.flightframe;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/**
 * A cruise ship: what the livery file says about it, what it last reported, and from that where it is now. Only stations on
 * the shore hear ships. Far from it many can be placed by the weather reports they send (Sightings); for the rest of the time that is
 * worked out from where it said it was going, and when it would be there.
 */
final class Ship {
    /** A place where cruise ships call. */
    static final class Port {
        final String code, name, shore;  // shore: which drawing stands behind the ships there, or "".
        final double lat, lon;
        private final String[] words;  // What crews type for it, without spaces.
        List<Berth> berths = Collections.emptyList();  // Where which line usually ties up, the likeliest first. Few ports have them.

        Port(String code, String name, double lat, double lon, String more, String shore) {
            this.shore = shore;
            this.code = code; this.name = name; this.lat = lat; this.lon = lon;
            List<String> w = new ArrayList<>();
            w.add(code);
            w.add(plain(name));
            for (String s : more.split(",")) if (!s.isEmpty()) w.add(plain(s));
            words = w.toArray(new String[0]);
        }
    }

    /** Where a ship lies at a terminal: its middle, and where the bow points. */
    static final class Berth {
        final List<String> lines;  // "*" is any line.
        final double lat, lon;
        final float course;

        Berth(String s) {
            int cut = s.indexOf(':');
            String[] at = s.substring(cut + 1).split(",");
            lines = java.util.Arrays.asList(s.substring(0, cut).split(","));
            lat = Double.parseDouble(at[0]); lon = Double.parseDouble(at[1]); course = Float.parseFloat(at[2]);
        }

        /** "Carnival:25.77926,-80.17498,115;*:..." What makes no sense is left out. */
        static List<Berth> read(String all) {
            List<Berth> b = new ArrayList<>();
            for (String s : all.split(";")) if (!s.isEmpty()) try { b.add(new Berth(s)); } catch (RuntimeException e) { }
            return b;
        }
    }

    /**
     * Gives those of a port's ships that nobody heard there a berth: one their line uses, or any that is free. Those that
     * reported from their pier stay where they are. One that finds none stays at the port's own place.
     */
    static void tie(Port port, List<Ship> in, Map<Ship, Place> places) {
        if (port.berths.isEmpty()) return;
        List<Berth> free = new ArrayList<>(port.berths);
        for (Ship s : in) {
            Place p = places.get(s);
            if (!p.tied) continue;
            Berth near = null;
            double to = 0.2;
            for (Berth b : free) { double km = Geo.km(p.lat, p.lon, b.lat, b.lon); if (km < to) { to = km; near = b; } }
            if (near == null) continue;
            free.remove(near);
            if (s.heading < 0) p.course = near.course;
        }
        for (int pass = 0; pass < 2; pass++) for (Ship s : in) {
            Place p = places.get(s);
            if (p.tied) continue;
            for (Berth b : free) if (b.lines.contains(pass == 0 ? s.line : "*")) {
                p.lat = b.lat; p.lon = b.lon; p.course = b.course; p.tied = true;
                free.remove(b);
                break;
            }
        }
    }

    // ------------------------------------------------------------ the fleet. Main thread.

    static List<Ship> all = Collections.emptyList();
    static List<Port> ports = Collections.emptyList();
    static volatile int fleet, harbors;  // How many of each the livery file has.
    static int version;  // Goes up when another livery file comes into use.

    /** ships, ports and hulls: lines B and D and the beginning of lines W of the livery file, without that letter. Lines that make no sense are left out. */
    static void take(List<String> ships, List<String> ports, List<String> hulls) {
        lengths.clear();
        for (String l : hulls) { String[] f = l.split("\t"); try { lengths.put(f[0], Integer.parseInt(f[1])); } catch (RuntimeException e) { } }
        Map<Long, Ship> before = new HashMap<>();
        for (Ship s : all) for (long id : s.ids) before.put(id, s);
        Ship.ports = readPorts(ports);  // First: what is known of a ship names its ports.
        List<Ship> s = readShips(ships);
        for (Ship x : s) for (long id : x.ids) if (before.containsKey(id)) x.keep(before.get(id));
        fleet = s.size();
        harbors = Ship.ports.size();
        for (Ship x : all) if (x.guest() && !x.isIn(s)) { x.again(); s.add(x); }
        all = s;
        version++;
    }

    /** Lines D. Any thread. */
    static List<Port> readPorts(List<String> lines) {
        List<Port> p = new ArrayList<>();
        for (String l : lines) {
            String[] f = l.split("\t", -1);
            try {
                Port x = new Port(f[0], f[1], Double.parseDouble(f[2]), Double.parseDouble(f[3]), f.length > 4 ? f[4] : "", f.length > 5 ? f[5] : "");
                if (f.length > 6) x.berths = Berth.read(f[6]);
                p.add(x);
            } catch (RuntimeException e) { }
        }
        return p;
    }

    /** Lines B. Any thread. */
    static List<Ship> readShips(List<String> lines) {
        List<Ship> s = new ArrayList<>();
        for (String l : lines) {
            String[] f = l.split("\t", 6);
            try {
                String[] n = f[0].split(",");
                long[] ids = new long[n.length];
                for (int i = 0; i < n.length; i++) ids[i] = Long.parseLong(n[i]);
                s.add(new Ship(ids, f[1], f[2], f[3], Integer.parseInt(f[4])));
            } catch (RuntimeException e) { }
        }
        return s;
    }

    private static final Map<String, Integer> lengths = new HashMap<>();

    /** Of a class, in meters; 0 when not known. */
    static int length(String kind) { Integer l = lengths.get(kind); return l == null || kind.equals(PLAIN) ? 0 : l; }

    private boolean isIn(List<Ship> l) { for (Ship s : l) for (long id : s.ids) if (is(id)) return true; return false; }

    boolean is(long id) { for (long i : ids) if (i == id) return true; return false; }

    static Ship of(long id) { for (Ship s : all) if (s.is(id)) return s; return null; }

    /** One that isn't in the file, added by hand. */
    static Ship add(long id, String name) {
        Ship s = of(id);
        if (s != null) return s;
        s = new Ship(new long[] {id}, name, "", PLAIN, 0);
        List<Ship> more = new ArrayList<>(all);
        more.add(s);
        all = more;
        version++;
        return s;
    }

    /** One that was taken off the list, but is still looked at. */
    static void back(Ship s) {
        if (of(s.ids[0]) != null) return;
        List<Ship> more = new ArrayList<>(all);
        more.add(s);
        all = more;
        version++;
    }

    /** One that was added by hand is taken off the list again. */
    static void drop(Ship s) {
        if (!s.guest()) return;
        List<Ship> fewer = new ArrayList<>(all);
        fewer.remove(s);
        all = fewer;
        version++;
    }

    /** The one somebody means by "Icon", "icon of the seas" or "world america", or null when that fits none or several. */
    static Ship called(String typed) {
        String t = plain(typed);
        if (t.length() < 4) return null;
        Ship found = null;
        for (Ship s : all) {
            String n = plain(s.name);
            if (n.equals(t)) return s;
            if (!n.startsWith(t) && !n.replaceFirst("^(CARNIVAL|NORWEGIAN|MSC)", "").equals(t)) continue;
            if (found != null) return null;
            found = s;
        }
        return found;
    }

    static List<Ship> like(String typed) {
        List<Ship> out = new ArrayList<>();
        String t = plain(typed);
        if (t.length() < 2) return out;
        for (int first = 1; first >= 0; first--) for (Ship s : all) {
            String n = plain(s.name);
            if ((n.startsWith(t) || n.replaceFirst("^(CARNIVAL|NORWEGIAN|MSC)", "").startsWith(t)) == (first == 1) && n.contains(t)) out.add(s);
        }
        return out;
    }

    static Port port(String code) { for (Port p : ports) if (p.code.equals(code)) return p; return null; }

    static Port near(double lat, double lon, double km) {
        Port best = null;
        for (Port p : ports) {
            if (Math.abs(p.lat - lat) > 1) continue;
            double d = Geo.km(lat, lon, p.lat, p.lon);
            if (d < km) { km = d; best = p; }
        }
        return best;
    }

    private static String plain(String s) { return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).toUpperCase(Locale.US).replaceAll("[^A-Z]", ""); }

    /** The port a crew means by "US PCV >>> BS COC", "NASSAU, BS" or "MXCOM", or null. Two ports can go by one code: then the nearer. */
    static Port bound(String said, double lat, double lon) {
        String s = said.toUpperCase(Locale.US).replaceFirst("^.*(>| TO )", "").replaceFirst("^[A-Z]{2} ?[A-Z]{3} ?[-/] ?(?=[A-Z]{2} ?[A-Z]{3}$)", "");
        String t = plain(s);
        if (t.length() < 3) return null;
        Port best = null;
        double km = 1e9;
        for (Port p : ports) for (String w : p.words) if (w.equals(t)) { double d = Geo.km(lat, lon, p.lat, p.lon); if (d < km) { km = d; best = p; } }
        if (best != null) return best;
        int most = 3;  // Else the longest name that is in there somewhere.
        for (Port p : ports) for (String w : p.words) if (w.length() > most && w != p.words[0] && !w.matches("[A-Z]{5}") && t.contains(w)) { most = w.length(); best = p; }
        if (best != null) return best;
        for (String part : s.split("[^A-Z]+")) for (Port p : ports) for (String w : p.words) if (part.length() > 2 && w.equals(part)) return p;
        return null;
    }

    // ------------------------------------------------------------ one ship

    static final String PLAIN = "plain";
    static final long HOUR = 3600000, HEARD = HOUR, SEEN = 5 * HOUR / 2, CALL = 12 * HOUR;  // Heard so lately that nothing is an estimate; the same for one in port by its weather reports; how long a call in a port may last at most.
    private static final long ALONG = 3 * HOUR;  // So long one is thought to keep its course.
    private static final double USUAL = 31, MOST = 45;  // In km/h.

    final long[] ids;
    final String name, line, kind;
    final int year;

    double lat, lon;
    float speed, course = -1, heading = -1;  // In knots, and degrees; -1 when not known.
    int status = 15;
    String said = "";     // Where it goes, as the crew typed it.
    long due, at;         // When it should be there, 0 when that isn't known; and when it reported all this, 0 for never. In milliseconds.
    Port to, in, from;    // Bound for; lies in; was last seen lying in.
    Sea.Way way;          // From there to the port it goes to, once that is worked out.
    String wayFor = "";
    String call = "";     // Its call sign, or "".
    boolean seen, rough;  // Known by a weather report; and only by that, which can be 10 km off.
    long leftAt;          // When it was last known to lie in "from".
    private List<Sightings.Fix> track = Collections.emptyList();
    private Radio radio;
    float wave = -1, period;  // In meters and seconds; -1 when not known.
    long waveAt;

    Ship(long[] ids, String name, String line, String kind, int year) { this.ids = ids; this.name = name; this.line = line; this.kind = kind; this.year = year; }

    /** Short enough for a list: "Icon" of the Seas. */
    String brief() { return name.replaceFirst(" of the Seas$", ""); }

    String id() { return "B" + ids[0]; }
    boolean guest() { return year == 0; }

    /** What it last said by radio, as it was received. */
    static final class Radio {
        double lat, lon;
        float speed, course, heading;
        int status;
        String said;
        long due, at;
    }

    Radio radio() { return radio; }

    private void keep(Ship o) {
        if (o.call.length() > 0) call = o.call;
        if (o.at == 0 || o.at < at) return;
        radio = o.radio;
        track = o.track;
        left(o.from == null ? null : port(o.from.code), o.leftAt);
        settle();
        if (o.way != null && o.wayFor.equals(leg()) && (to == null ? o.to == null : o.to != null && o.to.lat == to.lat && o.to.lon == to.lon)) { way = o.way; wayFor = o.wayFor; }
        wave = o.wave; period = o.period; waveAt = o.waveAt;
    }

    /** The ports are new ones: finds those of the last report among them. */
    private void again() {
        if (at == 0) return;
        from = from == null ? null : port(from.code);
        settle();
    }

    /** Where it lay at that time. */
    void left(Port p, long at) { if (p != null && at >= leftAt) { from = p; leftAt = at; } }

    /** A report by radio. Older ones than the last change nothing. */
    boolean report(double lat, double lon, float speed, float course, float heading, int status, String said, long due, long at, Port from) {
        if (radio != null && at < radio.at) return false;
        Radio r = new Radio();
        r.lat = lat; r.lon = lon; r.speed = speed; r.course = course; r.heading = heading; r.status = status; r.said = said; r.due = due; r.at = at;
        radio = r;
        if (from != null) left(from, Math.max(leftAt, 1));
        settle();
        return true;
    }

    /** Weather reports, in any order. */
    void sighted(List<Sightings.Fix> more) {
        track = Sightings.join(track, more);
        settle();
    }

    /** Puts together what the radio and the weather reports say. The later one counts, but a berth stays exact while weather reports only confirm it. */
    private void settle() {
        in = to = null;
        seen = rough = false;
        Radio r = radio;
        if (r != null) {
            lat = r.lat; lon = r.lon; speed = r.speed; course = r.course; heading = r.heading; status = r.status; said = r.said; due = r.due; at = r.at;
            in = speed < 1.5 && (speed < 0.7 || status == 1 || status == 5) ? near(lat, lon, 14) : null;
            if (in != null) left(in, at);
            else if (said.indexOf('>') > 0) left(bound(said.substring(0, said.indexOf('>')), lat, lon), at);  // "USMIA>BSCOC"
            to = bound(said, lat, lon);
            if (to == in) to = null;
            if (to != null && in == null && Geo.km(lat, lon, to.lat, to.lon) < 1) { in = to; to = null; }
        }
        if (!track.isEmpty()) weigh(r);
        if (!wayFor.equals(leg())) way = null;
    }

    private void weigh(Radio r) {
        Sightings.Fix last = track.get(track.size() - 1), heard = r == null ? null : new Sightings.Fix(r.at, r.lat, r.lon);
        boolean wrong = false;  // The radio, which can be garbled or made up.
        if (heard != null) {
            Sightings.Fix by = null;
            for (Sightings.Fix f : track) if (by == null || Math.abs(f.at - r.at) < Math.abs(by.at - r.at)) by = f;
            if (!Sightings.fits(by, heard)) {
                if (track.size() < 3) return;  // More likely that single report.
                wrong = Math.abs(by.at - r.at) < 3 * HOUR;
            }
            if (!wrong && last.at <= r.at) return;
        }
        at = last.at;
        seen = true;
        if (!wrong && in != null && last.km(heard) < 12) { left(in, at); return; }  // Still there.
        rough = true;
        Port berth = wrong ? null : in, wanted = to;
        in = null;
        lat = last.lat; lon = last.lon; status = 15; heading = course = -1; speed = 0;
        if (Sightings.still(track)) {
            in = Sightings.port(last, line, wanted);
            left(in, at);
        } else {
            Sightings.Fix e = Sightings.earlier(track);
            if (e == null && !wrong && heard != null && last.at - r.at < 6 * HOUR && last.at - r.at > HOUR / 2) e = heard;
            if (e != null && e.km(last) > 5) {
                speed = (float) Math.min(26, e.km(last) / ((last.at - e.at) / (double) HOUR) / 1.852);
                course = (float) Geo.bearing(e.lat, e.lon, last.lat, last.lon);
            }
        }
        // Where it said it goes holds until it has been there, or sails away from it.
        if (to == null && berth != null && in != berth) to = bound(said, lat, lon);
        boolean been = to != null && (to == in || to == berth || r != null && to == from && leftAt >= r.at);
        if (been || to != null && in == null && away(to)) { to = null; said = ""; due = 0; }
        if (due <= at) due = 0;
    }

    /** Whether it has been sailing away from there for hours. */
    private boolean away(Port p) {
        Sightings.Fix last = track.get(track.size() - 1);
        for (Sightings.Fix f : track) {
            double gone = f.km(last);
            if (last.at - f.at >= 3 * HOUR && last.at - f.at <= 7 * HOUR && gone > 60 && Geo.km(last.lat, last.lon, p.lat, p.lon) - Geo.km(f.lat, f.lon, p.lat, p.lon) > 0.7 * gone) return true;
        }
        return false;
    }

    /** Placed by a weather report, and not known where it goes: then it keeps its course for a while. */
    private boolean astray() { return rough && to == null && in == null && speed >= 1.5 && course >= 0; }

    private String leg() { return at + (to == null ? "" : to.code); }

    /** Whether the way ahead still has to be worked out. always: also while it isn't needed to say where the ship is. */
    boolean needsWay(long now, boolean always) { return (to != null || astray()) && at > 0 && !wayFor.equals(leg()) && (always || rough || now - at > 20 * 60000) && now - at < 8 * 24 * HOUR; }

    /** Any thread. */
    Sea.Way work(Sea sea, double[] e) {
        return e.length == 4 ? sea.way(e[0], e[1], e[2], e[3]) : e.length == 5 ? sea.straight(e[0], e[1], e[2], e[3]) : sea.way(e[0], e[1], e[2], e[3], e[4], e[5]);
    }

    /** From where to where; by a weather report first straight on, because its course and speed say more about the next hours than a plan does. */
    double[] ends() {
        double km = speed * 1.852 * ALONG / HOUR, a = Math.toRadians(course);
        if (to != null && (!rough || in != null || speed < 1.5 || course < 0 || Geo.km(lat, lon, to.lat, to.lon) < km * 1.3)) return new double[] {lat, lon, to.lat, to.lon};
        double lat2 = lat + km * Math.cos(a) / 111.2, lon2 = lon + km * Math.sin(a) / 111.2 / Math.max(0.1, Math.cos(Math.toRadians(lat)));
        return to == null ? new double[] {lat, lon, lat2, lon2, 1} : new double[] {lat, lon, lat2, lon2, to.lat, to.lon};
    }
    void took(Sea.Way w, long at) { if ((to != null || astray()) && at == this.at) { way = w; wayFor = leg(); } }

    static final int SAILING = 0, DOCKED = 1, STILL = 2, LATE = 3, LOST = 4;

    /** Where it is now, as far as anybody can tell. */
    static final class Place {
        int how = LOST;       // LATE: it should have been in that port long ago, and nothing was heard. LOST: not shown.
        double lat, lon;
        float course;
        double gone = -1;     // How far along its way, in km, or -1.
        Port in;
        long lands;           // When it should reach the port ahead, 0 when not known.
        boolean guess;        // Not heard for a while: an estimate.
        boolean tied;         // In port, and lat and lon are those of its berth, not of the port.
    }

    Place place(long now) {
        Place p = new Place();
        if (at == 0) return p;
        double age = Math.max(0, now - at);
        p.lat = lat; p.lon = lon;
        p.course = heading >= 0 ? heading : course >= 0 ? course : 270;
        p.guess = age > (seen && in != null ? SEEN : HEARD);
        double hours = 0;                      // Until it gets there, from leaving.
        long leaves = in != null ? Long.MAX_VALUE : at, lands = 0;
        if (to != null) {
            double km = way != null ? way.length() : Geo.km(lat, lon, to.lat, to.lon) * 1.1;
            boolean planned = due > at && due - at < 25 * 24 * HOUR;
            double usual = in == null && speed > 8 ? Math.min(MOST, speed * 1.852) : USUAL;
            hours = km / usual;
            lands = planned ? Math.max(due, at + (long) (km / MOST * HOUR)) : at + (long) (hours * HOUR);
            if (in != null && planned) leaves = Math.max(at, lands - (long) (km / USUAL * HOUR));
            if (planned || in == null) p.lands = lands;
        }
        if (in != null && (now < leaves || !p.guess)) {  // Tied up, until it should have left or is heard again.
            p.how = age > 4 * 24 * HOUR ? LOST : DOCKED;
            p.in = in;
            p.tied = !rough;                   // It was heard there, so that is where it lies, however long ago. By a weather report only the port is known.
            if (rough) { p.lat = in.lat; p.lon = in.lon; p.course = 270; }
            return p;
        }
        if (to == null) {
            p.how = age > 24 * HOUR ? LOST : speed < 1.5 ? STILL : SAILING;
            if (p.how == SAILING && age > (rough ? ALONG : HEARD)) p.how = STILL;
            if (p.how != SAILING) return p;
            if (rough && way != null) along(p, Math.min(way.length(), speed * 1.852 * age / HOUR)); else ahead(p, age);
            return p;
        }
        if (now >= lands && age > 20 * 60000) {
            p.lat = to.lat; p.lon = to.lon;
            p.in = to;
            p.guess = true;
            p.how = now < lands + CALL ? DOCKED : now < lands + 3 * CALL ? LATE : LOST;
            return p;
        }
        p.how = SAILING;
        if (way == null || age <= 20 * 60000 && in == null && !rough) { ahead(p, age); return p; }
        if (way.bend > 0) {
            double most = Math.max(way.bend, way.length() * 0.98);
            along(p, age <= ALONG ? Math.min(way.bend, speed * 1.852 * age / HOUR) : Math.min(most, way.bend + (way.length() - way.bend) * (age - ALONG) / Math.max(1.0, lands - at - ALONG)));
        } else along(p, way.length() * Math.min(1, (now - leaves) / Math.max(1.0, lands - leaves)));
        return p;
    }

    private void along(Place p, double km) {
        double[] w = way.after(p.gone = km);
        p.lat = w[0]; p.lon = w[1]; p.course = (float) w[2];
    }

    /** Straight on, for a short while. */
    private void ahead(Place p, double age) {
        if (course < 0 || speed < 1.5) return;
        double km = speed * 1.852 * Math.min(age, 20 * 60000) / HOUR, a = Math.toRadians(course);
        p.lat += km * Math.cos(a) / 111.2;
        p.lon += km * Math.sin(a) / 111.2 / Math.max(0.1, Math.cos(Math.toRadians(lat)));
    }

    /** "12-30 11:15", of the year that lies nearest. It is in UTC. 0 when it says nothing. */
    static long due(String eta, long at) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d\\d)-(\\d\\d) (\\d\\d):(\\d\\d)").matcher(eta == null ? "" : eta);
        if (!m.matches()) return 0;
        int month = Integer.parseInt(m.group(1)), day = Integer.parseInt(m.group(2)), hour = Integer.parseInt(m.group(3)), minute = Integer.parseInt(m.group(4));
        if (month < 1 || month > 12 || day < 1 || day > 31 || hour > 23 || minute > 59) return 0;
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US);
        c.setTimeInMillis(at);
        int year = c.get(Calendar.YEAR);
        long best = 0;
        for (int y = year - 1; y <= year + 1; y++) {
            c.clear();
            c.set(y, month - 1, day, hour, minute, 0);
            if (best == 0 || Math.abs(c.getTimeInMillis() - at) < Math.abs(best - at)) best = c.getTimeInMillis();
        }
        return best;
    }
}
