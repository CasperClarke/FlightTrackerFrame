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
 * the shore hear ships, so for much of the time that is worked out from where it said it was going, and when it would be there.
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
    static final long HOUR = 3600000, HEARD = HOUR, CALL = 12 * HOUR;  // Heard so lately that nothing is an estimate; how long a call in a port may last at most.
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
    float wave = -1, period;  // In meters and seconds; -1 when not known.
    long waveAt;

    Ship(long[] ids, String name, String line, String kind, int year) { this.ids = ids; this.name = name; this.line = line; this.kind = kind; this.year = year; }

    /** Short enough for a list: "Icon" of the Seas. */
    String brief() { return name.replaceFirst(" of the Seas$", ""); }

    String id() { return "B" + ids[0]; }
    boolean guest() { return year == 0; }

    private void keep(Ship o) {
        if (o.at == 0 || o.at < at) return;
        report(o.lat, o.lon, o.speed, o.course, o.heading, o.status, o.said, o.due, o.at, o.from == null ? null : port(o.from.code));
        if (o.way != null && to != null && o.to != null && o.wayFor.equals(leg()) && o.to.lat == to.lat && o.to.lon == to.lon) { way = o.way; wayFor = o.wayFor; }
        wave = o.wave; period = o.period; waveAt = o.waveAt;
    }

    /** The ports are new ones: finds those of the last report among them. */
    private void again() {
        if (at == 0) return;
        Port left = from == null ? null : port(from.code);
        from = null;
        report(lat, lon, speed, course, heading, status, said, due, at, left);
    }

    /** A report. Older ones than what is known change nothing. */
    boolean report(double lat, double lon, float speed, float course, float heading, int status, String said, long due, long at, Port from) {
        if (at < this.at) return false;
        this.lat = lat; this.lon = lon; this.speed = speed; this.course = course; this.heading = heading; this.status = status; this.said = said; this.due = due; this.at = at;
        in = speed < 1.5 && (speed < 0.7 || status == 1 || status == 5) ? near(lat, lon, 14) : null;
        if (from != null) this.from = from;
        if (in != null) this.from = in;
        else if (said.indexOf('>') > 0) { Port left = bound(said.substring(0, said.indexOf('>')), lat, lon); if (left != null) this.from = left; }  // "USMIA>BSCOC"
        to = bound(said, lat, lon);
        if (to == in) to = null;
        if (to != null && in == null && Geo.km(lat, lon, to.lat, to.lon) < 1) { in = to; to = null; }
        if (!wayFor.equals(leg())) way = null;
        return true;
    }

    private String leg() { return at + (to == null ? "" : to.code); }

    /** Whether the way ahead still has to be worked out. always: also while it isn't needed to say where the ship is. */
    boolean needsWay(long now, boolean always) { return to != null && at > 0 && !wayFor.equals(leg()) && (always || now - at > 20 * 60000) && now - at < 8 * 24 * HOUR; }

    /** Any thread. */
    Sea.Way work(Sea sea, double[] ends) { return sea.way(ends[0], ends[1], ends[2], ends[3]); }
    double[] ends() { return new double[] {lat, lon, to.lat, to.lon}; }
    void took(Sea.Way w, long at) { if (to != null && at == this.at) { way = w; wayFor = leg(); } }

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
        p.guess = age > HEARD;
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
        if (in != null && (now < leaves || age <= HEARD)) {  // Tied up, until it should have left or is heard again.
            p.how = age > 4 * 24 * HOUR ? LOST : DOCKED;
            p.in = in;
            p.tied = true;                     // It was heard there, so that is where it lies, however long ago.
            return p;
        }
        if (to == null) {
            p.how = age > 24 * HOUR ? LOST : speed < 1.5 ? STILL : SAILING;
            if (p.how == SAILING && age > HEARD) p.how = STILL;
            if (p.how == SAILING) ahead(p, age);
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
        if (way == null || age <= 20 * 60000 && in == null) { ahead(p, age); return p; }
        p.gone = way.length() * Math.min(1, (now - leaves) / Math.max(1.0, lands - leaves));
        double[] w = way.after(p.gone);
        p.lat = w[0]; p.lon = w[1]; p.course = (float) w[2];
        return p;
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
