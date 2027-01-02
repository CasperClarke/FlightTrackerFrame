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
        final String id;             // On the map.
        final double lat, lon, x, y;  // x and y: as in Geo.
        final String[] also;           // Other names for it, and codes.
        private final String[] words;  // What crews type for it, without spaces.
        float wind, windFrom = -1;     // In knots, and where it comes from; -1 when not known.
        long windAt;
        List<Berth> berths = Collections.emptyList();  // Where which line usually ties up, the likeliest first, and after those where ships anchor.

        private Times.Zone zone;
        /** Its clock, or null when that isn't known. */
        Times.Zone zone() { return zone != null ? zone : (zone = Times.at(lat, lon)); }

        Port(String code, String name, double lat, double lon, String more, String shore) {
            this.shore = shore;
            this.code = code; this.name = name; this.lat = lat; this.lon = lon;
            id = "D" + code; x = Geo.x(lon); y = Geo.y(lat);
            List<String> w = new ArrayList<>();
            w.add(code);
            w.add(plain(name));
            also = more.split(",");
            for (String s : also) if (!s.isEmpty()) w.add(plain(s));
            words = w.toArray(new String[0]);
        }
    }

    /** Where a ship lies at a terminal: its middle, and where the bow points. */
    static final class Berth {
        final List<String> lines;  // "*" is any line.
        final double lat, lon;
        final float course;
        final boolean anchor;      // Not at a pier but off the shore, where it swings with the wind and small boats go ashore.
        double[] basin;            // Where ships turn that lie there, or null.
        final double[][] track;    // How ships come in to it: places from the open sea to beside it. Empty when that isn't known.

        Berth(String s) {
            int cut = s.indexOf(':');
            String[] at = s.substring(cut + 1).split(",");
            lines = java.util.Arrays.asList(s.substring(0, cut).split(","));
            lat = Tables.value(at[0]); lon = Tables.value(at[1]);
            track = new double[(at.length - 3) / 2][];
            for (int i = 0; i < track.length; i++) track[i] = new double[] {Tables.value(at[3 + 2 * i]), Tables.value(at[4 + 2 * i])};
            float points = Float.parseFloat(at[2]);
            anchor = points < 0;
            double[] before = track.length < 2 ? null : track[track.length - 2];
            course = !anchor ? points : before == null ? 90 : (float) ((Geo.bearing(before[0], before[1], lat, lon) + 360) % 360);  // As it comes in.
        }

        /** Where the bow points at anchor: into the wind. When that isn't known, east where the trade winds blow, else out to sea. */
        float swings(Port p) { return p.windFrom >= 0 ? p.windFrom : Math.abs(lat) < 25 ? 80 : (course + 180) % 360; }

        /** The way round that comes closer to this heading. */
        float like(float heading) { return Math.abs(Sea.turn(course, heading)) > 90 ? (course + 180) % 360 : course; }

        /** Where the bow points there in this wind: as usual, but not with a strong one from behind. */
        float lies(Port p) { return !anchor && p.windFrom >= 0 && p.wind >= STRONG && Math.abs(Sea.turn(course, p.windFrom)) > 120 ? (course + 180) % 360 : course; }

        /** "Carnival:25.77926,-80.17498,115;*:...", maybe with a track: "...,115,25.7681,-80.0701,25.7611,-80.1270". What makes no sense is left out. */
        static List<Berth> read(String all) {
            List<Berth> b = new ArrayList<>();
            for (String s : all.split(";")) if (!s.isEmpty()) try { b.add(new Berth(s)); } catch (RuntimeException e) { }
            return b;
        }
    }

    /**
     * Gives those of a port's ships that nobody heard there a berth: one their line uses, or any that is free. Those that
     * reported from their pier stay where they are, unless another was heard at that very place later: then the first must have
     * moved, to a dry dock if the port has one. One that should have left long ago takes what the others leave. Those that find
     * no berth anchor: where ships do that there, else along the way in.
     */
    static void tie(Port port, List<Ship> in, Map<Ship, Place> places) {
        List<Berth> free = new ArrayList<>(port.berths);
        List<Ship> heard = new ArrayList<>(), moved = new ArrayList<>();
        for (Ship s : in) if (places.get(s).tied) heard.add(s);
        Collections.sort(heard, (a, b) -> Long.compare(b.at, a.at));
        for (int i = 0; i < heard.size(); i++) {
            Ship s = heard.get(i);
            Place p = places.get(s);
            for (int j = 0; j < i && p.tied; j++) {
                Ship o = heard.get(j);
                Place q = places.get(o);
                if (q.tied && o.at - s.at > HOUR && same(q.lat, q.lon, q.course, p.lat, p.lon)) p.tied = false;
            }
            if (!p.tied) { moved.add(s); p.guess = true; p.lat = port.lat; p.lon = port.lon; p.course = 270; continue; }
            Berth near = null;
            double to = 0.2, pier = 0.5;
            for (Berth b : free) { double km = Geo.km(p.lat, p.lon, b.lat, b.lon); if (km < (b.anchor ? Math.max(to, 0.5) : to)) { to = km; near = b; } }
            Berth off = null;
            for (Berth b : port.berths) if (b.anchor) off = b; else pier = Math.min(pier, Geo.km(p.lat, p.lon, b.lat, b.lon));
            p.anchored = near != null ? near.anchor : pier >= 0.5 && (s.status == 1 || off != null && s.status != 5);
            if (near != null) free.remove(near);
            for (int j = free.size() - 1; j >= 0; j--) { Berth b = free.get(j); if (!b.anchor && same(b.lat, b.lon, b.course, p.lat, p.lon)) free.remove(j); }
            if (s.heading < 0 && (near != null || p.anchored)) p.course = near == null ? off == null ? p.course : off.swings(port) : near.anchor ? near.swings(port) : near.course;
        }
        for (int turn = 0; turn < 8; turn++) for (Ship s : in) {  // First to where it was seen going.
            int pass = turn % 4 - 1;
            Place p = places.get(s);
            if ((p.how == LATE) != turn > 3) continue;
            if (p.tied || pass < 0 && !moved.contains(s)) continue;
            for (Berth b : free) if (pass == 0 ? b == (s.pier != null ? s.pier : s.goal) : b.lines.contains(pass < 0 ? "dock" : pass == 1 ? s.line : "*")) {
                p.lat = b.lat; p.lon = b.lon; p.course = b.anchor ? b.swings(port) : pass == 0 && b == s.goal && s.lies >= 0 ? s.lies : b.course; p.tied = true; p.anchored = b.anchor;
                free.remove(b);
                break;
            }
        }
        for (Ship s : in) {
            Place p = places.get(s);
            for (int pass = 0; pass < 4 && !p.tied; pass++) roads(port, in, places, p, pass % 2 == 0, pass < 2 ? 0.7 : 0.35);
        }
    }

    /** A place on the way in to an anchorage or a pier, this many kilometers from the other ships and clear of the piers. None: it stays where it is. */
    private static void roads(Port port, List<Ship> in, Map<Ship, Place> places, Place p, boolean anchor, double room) {
        for (Berth b : port.berths) if (b.anchor == anchor) for (int i = b.track.length - 1; i > 0; i--) {
            double[] from = b.track[i], to = b.track[i - 1];
            int steps = (int) Math.ceil(Geo.km(from[0], from[1], to[0], to[1]) / 0.1);
            for (int j = 0; j <= steps; j++) {
                double k = j / (double) Math.max(1, steps), lat = from[0] + (to[0] - from[0]) * k, lon = from[1] + (to[1] - from[1]) * k;
                boolean clear = true;
                for (Berth o : port.berths) clear &= o.anchor || Geo.km(lat, lon, o.lat, o.lon) > 0.8;
                for (Ship o : in) { Place q = places.get(o); clear &= !q.tied || Geo.km(lat, lon, q.lat, q.lon) > room; }
                if (!clear) continue;
                p.lat = lat; p.lon = lon; p.course = b.swings(port); p.tied = p.anchored = true;
                return;
            }
        }
    }

    /** Whether a ship here would lie in the place of one that lies there. Ships side by side at one pier, or behind each other, don't. */
    private static boolean same(double lat, double lon, float course, double otherLat, double otherLon) {
        double north = (otherLat - lat) * 111.2, east = (otherLon - lon) * 111.2 * Math.cos(Math.toRadians(lat)), a = Math.toRadians(course);
        return Math.abs(east * Math.cos(a) - north * Math.sin(a)) < 0.03 && Math.abs(north * Math.cos(a) + east * Math.sin(a)) < 0.17;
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
                Port x = new Port(f[0], f[1], Tables.value(f[2]), Tables.value(f[3]), f.length > 4 ? f[4] : "", f.length > 5 ? f[5] : "");
                if (f.length > 6) x.berths = Berth.read(f[6]);
                if (f.length > 7) basins(x.berths, f[7]);
                if (f.length > 8 && !f[8].isEmpty()) { x.berths = new ArrayList<>(x.berths); x.berths.addAll(Berth.read(f[8])); }
                p.add(x);
            } catch (RuntimeException e) { }
        }
        return p;
    }

    /** "25.7826,-80.1808,0 1 2;...": a place, and which of the port's berths use it, from 0. */
    private static void basins(List<Berth> berths, String all) {
        for (String s : all.split(";")) if (!s.isEmpty()) {
            String[] f = s.split(",");
            double[] at = {Tables.value(f[0]), Tables.value(f[1])};
            for (String n : f[2].split(" ")) berths.get(Integer.parseInt(n)).basin = at;
        }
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

    static Port port(String code) {
        Codes c = codes;
        if (c.of != ports) codes = c = new Codes(ports);
        return c.by.get(code);
    }

    /** The ports by their code. A ship's plan asks for dozens of them, and looking through all of them each time took a fifth of the work after a start. */
    private static final class Codes {
        final List<Port> of;
        final Map<String, Port> by = new HashMap<>();
        Codes(List<Port> of) { this.of = of; for (int i = of.size() - 1; i >= 0; i--) by.put(of.get(i).code, of.get(i)); }  // Of two with one code, the first.
    }

    private static volatile Codes codes = new Codes(Collections.<Port>emptyList());

    static Port near(double lat, double lon, double km) {
        Port best = null;
        for (Port p : ports) {
            if (Math.abs(p.lat - lat) > 1) continue;
            double d = Geo.km(lat, lon, p.lat, p.lon);
            if (d < km) { km = d; best = p; }
        }
        return best;
    }

    private static String plain(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c > 127) return plainest(s);
            if (c >= 'a' && c <= 'z') c -= 32;
            if (c >= 'A' && c <= 'Z') b.append(c);
        }
        return b.toString();
    }

    /** With accents, which few names have. */
    private static String plainest(String s) { return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).toUpperCase(Locale.US).replaceAll("[^A-Z]", ""); }

    /** Five letters, as in USMIA. By hand: a pattern is slow on Android 6, and there are 2,000 names. */
    private static boolean code(String w) {
        if (w.length() != 5) return false;
        for (int i = 0; i < 5; i++) if (w.charAt(i) < 'A' || w.charAt(i) > 'Z') return false;
        return true;
    }

    private static final java.util.regex.Pattern LEFT = java.util.regex.Pattern.compile("^.*(>| TO )"), FROM = java.util.regex.Pattern.compile("^[A-Z]{2} ?[A-Z]{3} ?[-/] ?(?=[A-Z]{2} ?[A-Z]{3}$)");

    /** The port a crew means by "US PCV >>> BS COC", "NASSAU, BS" or "MXCOM", or null. Two ports can go by one code: then the nearer. */
    static Port bound(String said, double lat, double lon) {
        String s = FROM.matcher(LEFT.matcher(said.toUpperCase(Locale.US)).replaceFirst("")).replaceFirst("");
        String t = plain(s);
        if (t.length() < 3) return null;
        Port best = null;
        double km = 1e9;
        for (Port p : ports) for (String w : p.words) if (w.equals(t)) { double d = Geo.km(lat, lon, p.lat, p.lon); if (d < km) { km = d; best = p; } }
        if (best != null) return best;
        int most = 3;  // Else the longest name that is in there somewhere.
        for (Port p : ports) for (String w : p.words) if (w.length() > most && w != p.words[0] && t.contains(w) && !code(w)) { most = w.length(); best = p; }
        if (best != null) return best;
        for (String part : s.split("[^A-Z]+")) for (Port p : ports) for (String w : p.words) if (part.length() > 2 && w.equals(part)) return p;
        return null;
    }

    // ------------------------------------------------------------ one ship

    static final String PLAIN = "plain";
    static final long HOUR = 3600000, HEARD = HOUR, SEEN = 5 * HOUR / 2, CALL = 12 * HOUR;  // Heard so lately that nothing is an estimate; the same for one in port by its weather reports; how long a call in a port may last at most.
    private static final long EARLY = 10 * 60000;  // Ships come in a bit before the published time: typically 12 minutes, on 37 calls of December 2026.
    private static final long SILENT = 14 * 24 * HOUR;  // So long after its last report it is thought to go on with its voyage. No worse at ten days than at eight, but twice as far off after two weeks.
    private static final long LONG = 28 * 24 * HOUR;  // The same for one that sails the same trip again and again. After four weeks those are as near as others after one.
    private static final long RUNS = 14 * 24 * HOUR, LOOKS = 14;  // So far ahead a schedule may begin again.
    private static final long ALONG = 3 * HOUR;  // So long one is thought to keep its course.
    private static final double CLOSE = 35, USUAL = Sea.Way.USUAL, MOST = 24, IDLE = 8;  // In knots.
    private static final double SLOW = 10, EASY = 10.5;  // Slower than that hardly any ship sails: with more time it takes a longer way, at this speed.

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
    boolean posted;       // Known by a pilots' board, which had it in port at that time, or gone.
    private boolean gone;
    private Berth pier;   // The berth that the board names, or null.
    private String boards = "";  // What the boards said about it when that was last looked at.
    boolean seen, rough;  // Known by a weather report; and only by that, which can be 10 km off.
    long leftAt;          // When it was last known to lie in "from".
    long sails;           // When it leaves "in" by the port's calendar, 0 when that isn't known.
    boolean listed;       // "to" comes from a port's calendar, not from the ship.
    boolean usual;        // Or only from what it usually does.
    boolean answered;     // The service said something about it, or that it has nothing, since the start.
    boolean found;        // That or its first way came just now: if it isn't where it was drawn, it fades over there.
    long askedAt;         // When the service was last asked about it, by the time since the start.
    long heard;           // When it was last really heard. "at" can be later: when it is thought to have come into "in", see onward().
    Port told;            // Where it said that it goes, and when it wants to be there. Null without a time.
    long toldDue;
    private Sea.Way had;  // Before the last report, and what for.
    private String hadFor = "";
    private long looked;  // When onward() last found nothing to do.
    private List<Sightings.Fix> track = Collections.emptyList();
    long sends;           // Which of its numbers was heard last.
    private Radio radio;
    Voyage past;          // Where it has been, once somebody looked at it, or null.
    float wave = -1, period;  // In meters and seconds; -1 when not known.
    long waveAt;

    Ship(long[] ids, String name, String line, String kind, int year) { this.ids = ids; this.name = name; this.line = line; this.kind = kind; this.year = year; id = "B" + ids[0]; sends = ids[0]; }

    /** Short enough for a list: "Icon" of the Seas. */
    String brief() { return name.replaceFirst(" of the Seas$", ""); }

    private final String id;
    String id() { return id; }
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
        past = o.past; sends = o.sends;
        if (past != null) { past.changed = true; past.builtAt = 0; }  // Its ports are other objects now.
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

    /** The port it came from, or null when nobody knows. */
    Port origin() {
        if (supposed()) return in;
        Calls.Call c = Calls.last(this);
        if (c != null && c.leaves > leftAt && (past == null || past.line == null || past.agrees(c))) return c.port;
        return past != null && past.line != null && past.line.hidden > leftAt ? null : from;
    }

    /** Where it lay at that time. */
    void left(Port p, long at) { if (p != null && at >= leftAt) { from = p; leftAt = at; } }

    /** It lies in "in" at that time. */
    private void lies(long at) { left(in, at); Been.saw(this, in, at, at); }

    /** A report by radio. Older ones than the last change nothing. */
    boolean report(double lat, double lon, float speed, float course, float heading, int status, String said, long due, long at, Port from) {
        if (radio != null && at < radio.at) return false;
        if (supposed() && radio != null && at == radio.at && from == null && due == radio.due && said.equals(radio.said) && status == radio.status) return true;  // Nothing new: it sails on.
        Radio r = new Radio();
        r.lat = lat; r.lon = lon; r.speed = speed; r.course = course; r.heading = heading; r.status = status; r.said = said; r.due = due; r.at = at;
        radio = r;
        if (from != null) left(from, Math.max(leftAt, 1));
        if (past != null) past.hear(at, lat, lon);
        settle();
        return true;
    }

    /**
     * When it was there. The message with a ship's destination has no place in it: the service adds the last one that it knows, and after a fault
     * that was a day old. One that seems to come in to its port half a day or more after it wanted to be there did so back then.
     */
    static long really(long at, double lat, double lon, double speed, double course, String said, long due) {
        if (due <= 0 || at - due < CALL || at - due > 4 * CALL || speed < 5 || course < 0) return at;
        Port p = bound(said, lat, lon);
        double km = p == null ? 0 : Geo.km(lat, lon, p.lat, p.lon);
        if (km < 2 || km > 60 || Math.abs(Sea.turn((float) course, Geo.bearing(lat, lon, p.lat, p.lon))) > 45) return at;
        return due - (long) (km / 1.852 / speed * HOUR);
    }

    /** Weather reports, in any order. */
    void sighted(List<Sightings.Fix> more) {
        long last = track.isEmpty() ? 0 : track.get(track.size() - 1).at;
        track = Sightings.join(track, more);
        if (past != null) past.see(more);
        if (supposed() && !track.isEmpty() && track.get(track.size() - 1).at == last) return;
        settle();
    }

    /** Whether its crew says that it is at anchor or tied up. */
    boolean moored() { return status == 1 || status == 5; }

    /** Whether it is worth asking for often: in a port, or so close to one that it soon ties up or has just left. */
    boolean calls(long now) { return at > 0 && !supposed() && (in != null ? now - at < 24 * HOUR : !rough && now - at < HOUR && near(lat, lon, 20) != null); }

    /** Puts together what the radio and the weather reports say. The later one counts, but a berth stays exact while weather reports only confirm it. */
    private void settle() {
        in = to = told = null;
        sails = toldDue = 0;
        if (at > heard) { had = way; hadFor = wayFor; }
        seen = rough = listed = usual = posted = gone = false;
        pier = null;
        Radio r = radio;
        if (r == null && track.isEmpty()) at = 0;
        if (r != null) {
            lat = r.lat; lon = r.lon; speed = r.speed; course = r.course; heading = r.heading; status = r.status; said = r.said; due = r.due; at = r.at;
            in = speed < 1.5 && (speed < 0.7 || moored()) && !Scenic.inside(lat, lon) ? near(lat, lon, 14) : null;
            if (in != null) lies(at);
            else if (said.indexOf('>') > 0) left(bound(said.substring(0, said.indexOf('>')), lat, lon), at);  // "USMIA>BSCOC"
            to = bound(said, lat, lon);
            if (to == in) to = null;
            if (to != null && in == null && to == from && speed >= 5 && at - leftAt < 3 * HOUR) to = null;  // It lay there a while ago and sails out. The crew hasn't said where to yet.
            if (to != null && in == null && speed < 1.5 && Geo.km(lat, lon, to.lat, to.lon) < 1) { in = to; to = null; }  // One that is faster still has to turn and come alongside.
        }
        if (!track.isEmpty()) weigh(r);
        board();
        heard = at;
        looked = 0;
        if (to != null && due > at) { told = to; toldDue = due; }
        if (at > 0) plan();
        if (!wayFor.equals(leg())) way = null;
    }

    /** The boards were read again. True when they have something new about this ship. */
    boolean boarded() {
        StringBuilder b = new StringBuilder();
        for (Boards.Visit v : Boards.of(this)) b.append(v.state).append(' ').append(v.comes).append(' ').append(v.goes).append(' ').append(v.state == Boards.IN ? v.read : 0).append(' ');
        String now = b.toString();
        if (now.equals(boards)) return false;
        boards = now;
        settle();
        return true;
    }

    /** A pilots' board had it in port later than anybody heard it, or has it gone since. */
    private void board() {
        Boards.Visit v = null;
        for (Boards.Visit x : Boards.of(this)) if (x.port != null && (x.state == Boards.IN || x.state == Boards.GONE && x.goes > 0)) v = x;
        if (v == null) return;
        long then = v.state == Boards.IN ? v.read : Math.min(v.goes, v.read) - 60000;
        // Heard sailing out while the board still has it in port: then the ship's card doesn't say so any more either.
        if (v.state == Boards.IN && in == null && speed >= 3 && radio != null && at == radio.at && v.comes > 0 && at > v.comes + 2 * HOUR && at > then - HOUR) { v.state = Boards.GONE; v.goes = at; Boards.version++; return; }
        if (then <= at) return;
        if (in == null && at > then - HOUR && (radio != null && at == radio.at)) return;  // Heard at sea just before: the board is slow.
        if (in != v.port && to != v.port && v.comes > 0 && at > v.comes + 2 * HOUR) return;  // It has been there and left.
        pier = Boards.berth(v);
        boolean there = in == v.port && !rough && (pier == null || Geo.km(lat, lon, pier.lat, pier.lon) < 0.25);
        at = then;
        posted = true;
        seen = v.state == Boards.IN;
        gone = !seen;
        if (in != v.port) { to = null; said = ""; due = 0; }
        if (due <= at) due = 0;
        in = v.port;
        if (!there) { rough = true; lat = in.lat; lon = in.lon; status = 15; speed = 0; heading = course = -1; }
        lies(at);
        if (v.comes > 0 && v.comes < at) Been.saw(this, in, v.comes, at);
    }

    /** What the ship itself doesn't say, the calendars of the ports may know. */
    private void plan() {
        Calls.Call here = Calls.here(this);
        if (here != null) sails = here.leaves;
        if (to != null && in == null && !rough && !listed) {  // Crews forget to change it.
            double km = Geo.km(lat, lon, to.lat, to.lon);
            // Turned round, to where it came from: somebody is ill, or the weather is too bad.
            double home = from == null || from == to ? 0 : Geo.km(lat, lon, from.lat, from.lon);
            if (speed > 8 && course >= 0 && home > 5 && home < 300 && off(from) < 20 && off(to) > 110) { to = from; due = 0; usual = true; return; }
            Port ahead = ahead(to);
            boolean away = speed > 8 && course >= 0 && (due <= at && km > 5 && km < 60 && off(to) > 110 || due > 0 && due < at - 2 * HOUR && km >= 60 && off(to) > 100);  // It has been there.
            if (ahead != null || away) {
                if (ahead == null && (from == null || leftAt < due)) left(to, at);
                to = ahead; due = 0; usual = ahead != null;
                if (ahead != null) return;
            }
        }
        if (to == null) {
            Calls.Call next = Calls.next(this);
            Port ahead = next == null ? ahead(null) : null;
            if (ahead != null) { to = ahead; due = 0; usual = true; return; }
            if (next == null) { likely(); return; }
            if (in == null && Geo.km(lat, lon, next.port.lat, next.port.lon) < 1) return;
            to = next.port; due = next.arrives; listed = true;  // 0 for one without a time.
        } else if (due <= at) due = Calls.due(this, to);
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
        if (!wrong && in != null && last.km(heard) < 12) { lies(at); return; }  // Still there.
        rough = true;
        Port berth = wrong ? null : in, wanted = to;
        in = null;
        lat = last.lat; lon = last.lon; status = 15; heading = course = -1; speed = 0;
        if (Sightings.still(track)) {
            in = Sightings.port(last, line, wanted);
            if (in != null) lies(at);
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

    /** Under way, and not known where it goes: then it keeps its course for a while. */
    private boolean astray() { return to == null && in == null && speed >= 1.5 && course >= 0; }

    private String leg() {
        if (legText == null || legAt != at || legTo != to || legDue != due || legPlans != Plans.version || legFile != Tables.mark()) {
            legAt = at; legTo = to; legDue = due; legPlans = Plans.version; legFile = Tables.mark();
            StringBuilder b = new StringBuilder().append(at).append(to == null ? "" : to.code);
            for (Scenic.Visit v : visits()) b.append(' ').append(v.of.id).append(v.from / 60000);
            legText = b.toString();
        }
        return legText;
    }

    /** What its schedule has it see on the way to the port ahead. */
    private List<Scenic.Visit> visits() {
        List<Scenic.Visit> out = new ArrayList<>();
        if (to == null) return out;
        for (Scenic.Visit v : Plans.visits(this)) if (v.to > at && v.from < (due > at ? due : at + 36 * HOUR)) out.add(v);
        return out;
    }
    private long legAt, legDue;
    private int legPlans;
    private Object legFile;
    private Port legTo;
    private String legText;

    /** How far that port is off its course, in degrees. */
    private double off(Port p) { return Math.abs(Sea.turn(course, Geo.bearing(lat, lon, p.lat, p.lon))); }

    /** The port that it is just coming to, or null. When it names another one, only a slow ship right in front of a port that doesn't go there at all. */
    private Port ahead(Port named) {
        if (in != null || rough || speed < 1.5 || course < 0) return null;
        Port best = null;
        double least = named == null ? 45 : 20;
        if (named != null && (speed > 13 || Geo.km(lat, lon, named.lat, named.lon) < 60 || off(named) < 75)) return null;
        for (Port p : ports) {
            if (p == named || Math.abs(p.lat - lat) > 0.5) continue;
            double km = Geo.km(lat, lon, p.lat, p.lon), off = off(p);
            if (km > least || off > (km < 5 ? 60 : 25)) continue;
            if (km < 5 && named != null || p == from && at - leftAt < 6 * HOUR) continue;
            least = km; best = p;
        }
        return best;
    }

    /** Under way and it doesn't say where to: the port it usually goes to from the last one, unless it sails away from it. */
    private void likely() {
        if (in != null || speed < 1.5) return;
        if (from == null) before();
        Port last = from != null && leftAt >= 2 && at - leftAt <= 4 * 24 * HOUR ? from : null;
        if (last == null && !rough && course >= 0) { last = near(lat, lon, 60); if (last != null && off(last) < 90) last = null; }  // The one it sails away from.
        Been.Next n = last != null && last == from ? next(last, leftAt, null, 0) : null;
        Habits.Step s = last == null ? null : Habits.in(this, last, null);
        Calls.Call c = Calls.coming(this, 4);
        if (n != null && toward(n.port, n.comes)) return;
        if (s != null && toward(port(s.next), 0)) return;
        if (c != null) toward(c.port, c.arrives > 0 ? c.arrives : c.begins() + 7 * HOUR);
    }

    /** Takes that for the port ahead, unless it sails away from it, or its calendar doesn't have it. */
    private boolean toward(Port p, long then) {
        double km = p == null ? 0 : Geo.km(lat, lon, p.lat, p.lon);
        if (km < 1 || course >= 0 && km > 100 && off(p) > 60) return false;
        long comes = Math.max(then, at + (long) (km * 1.1 / 1.852 / USUAL * HOUR));
        if (Calls.absent(this, p, Calls.day(this, p, comes))) return false;
        to = p; due = then > at ? then : 0; usual = true;
        return true;
    }

    /** The frame didn't see it there itself, but the livery file may know. */
    private void before() {
        List<Been.Stop> l = Been.of(this);
        for (int i = l.size() - 1; i >= 0; i--) {
            Been.Stop x = l.get(i);
            if (x.goes > heard) continue;
            if (heard - x.goes < 4 * 24 * HOUR && x.port != to) left(x.port, x.goes);
            return;
        }
    }

    private String nextFor = "";
    private Been.Next next;

    /** What it did after that at times like this. */
    private Been.Next next(Port a, long left, Port b, long comes) {
        String k = heard + " " + (a == null ? "" : a.code) + left + (b == null ? "" : b.code) + comes / HOUR;
        if (!k.equals(nextFor)) { nextFor = k; next = Been.after(this, a, left, b, comes); }
        return next;
    }

    /** The call that a port's calendar has for it and that it would miss by way of that other port, where it would come in then. Or null. */
    private Calls.Call instead(Port by, long then) {
        Calls.Call c = Calls.coming(this, 5);
        if (c == null || c.port == by || sails + (long) (apart(in, c.port) * USUAL / MOST * HOUR) > c.latest()) return null;
        return by == null || by == in || then + (long) ((5 + apart(by, c.port) * USUAL / MOST) * HOUR) > c.latest() ? c : null;
    }

    /** Hours at sea between two ports, at an easy speed. */
    private static double apart(Port a, Port b) { return Geo.km(a.lat, a.lon, b.lat, b.lon) * 1.2 / 1.852 / USUAL; }

    /**
     * Nobody heard it leave the port it was bound for: after its usual stay there it sails on to the next one, and so forth, for some days.
     * Then "in", "to", "at" and "due" are what it is thought to do, until a report comes. True when that changed something.
     */
    boolean onward(long now) {
        if (now >= looked && now - looked < 60000) return false;  // Once a minute is enough.
        boolean any = false;
        if (!supposed()) any = quiet(now);
        any |= scheduled(now, false);
        for (int i = 0; i < 16 && at > 0 && to != null && !given(now) && (way != null || due > at); i++) {
            Place p = place(now);
            // One that would have been lost by now too: the frame may just have been switched on.
            if (p.how != DOCKED && p.how != LATE && p.how != LOST || p.in != to || !p.guess || p.lands <= at) break;
            if (in == null && from == null) before();
            Been.Next then = in != null ? next(in, sails > 0 ? sails : at, to, p.lands) : next(from, from == null ? 0 : leftAt, to, p.lands);
            Habits.Step s = Habits.in(this, to, in != null ? in : from);
            long leaves = Been.leaves(this, to, p.lands, p.lands, then != null && then.stays > 0 ? then.stays : s == null ? Habits.STAY : s.stays);
            for (Calls.Call c : Calls.of(this)) if (c.port == to && c.leaves > p.lands && c.begins() < p.lands + 6 * HOUR) { leaves = c.leaves; break; }
            if (now < leaves) break;
            Port was = in, bound = to;
            double[] old = {lat, lon, speed, course, heading};
            long oldAt = at, oldSails = sails, oldDue = due;
            in = to; at = p.lands; sails = leaves; to = null; due = 0;
            lat = goal != null ? goal.lat : in.lat; lon = goal != null ? goal.lon : in.lon;
            Calls.Call next = Calls.next(this);
            if (next == null) next = Calls.then(this, sails);
            if (next == null && then != null) {
                to = then.port;
                due = then.comes;
            } else if (next == null && s != null) {
                to = port(s.next);
                if (s.sails > 0) due = leaves + (long) (s.sails * HOUR);
                else if (s.trip > 0 && (from == to || from == null && radio != null)) {  // Not seen leaving home: it came straight from there, then.
                    due = (from == to ? leftAt : radio.at - (long) (Geo.km(radio.lat, radio.lon, to.lat, to.lon) / 1.852 / USUAL * HOUR)) + (long) (s.trip * HOUR);
                }
            }
            if (next == null && to != null && to != in) {
                due = Calls.day(this, to, Math.max(due, sails + (long) (apart(in, to) * (then != null ? USUAL / MOST : 1) * HOUR)));
                if (Calls.absent(this, to, due)) {  // Home, then.
                    Port home = Habits.home(this);
                    to = home == in || home == to ? null : home;
                    due = to == null ? 0 : Calls.day(this, to, sails + (long) (apart(in, to) * HOUR));
                }
            }
            // The calendars go before the habit, also with days between, when it would still be on its way there by then.
            if (next == null) next = Calls.before(this, Math.max(due, sails + (to == null ? 0 : (long) (apart(in, to) * HOUR))));
            if (next == null) next = instead(to, due);
            if (next == null && to != null) {  // Listed there only some days later: then it isn't there before, whatever its habit is.
                Calls.Call c = Calls.before(this, sails + 6 * 24 * HOUR);
                if (c != null && !c.likely && c.port == to && c.begins() > due + 12 * HOUR) next = c;
            }
            boolean whole = next != null && next == Calls.then(this, sails);  // Then its home would be in the schedule too.
            Port home = next == null || whole ? null : to != null && to != next.port && to != in ? to : Habits.home(this);
            if (home != null && home != in && home != next.port) {
                // Far too early for that one: it calls at home first, which has no calendar, and leaves there just in time.
                long latest = (next.arrives > 0 ? next.arrives : next.begins() + 7 * HOUR) - (long) ((apart(home, next.port) + Habits.STAY) * HOUR);
                if (latest > sails + (long) (apart(in, home) * HOUR) && next.begins() - sails > (long) ((apart(in, next.port) + 24) * HOUR)) { next = null; due = to == home && due > 0 ? Math.min(due, latest) : latest; to = home; }
            }
            if (next != null) { to = next.port; due = next.arrives > 0 ? next.arrives : next.begins() + 7 * HOUR; }  // In the morning, like most.
            if (to == null && (to = trip(in, sails)) != null) due = tripDue;
            if (to == null) {  // Nobody knows: there it stays for the time being.
                in = was; to = bound; at = oldAt; sails = oldSails; due = oldDue; lat = old[0]; lon = old[1];
                break;
            }
            due = Math.max(due, sails + (long) (Geo.km(in.lat, in.lon, to.lat, to.lon) * 1.2 / 1.852 / (next == null && then == null && s != null && s.sails == 0 ? USUAL : MOST) * HOUR));
            speed = 0; heading = course = -1; rough = false; listed = next != null; usual = next == null;
            goal = null;
            boolean same = hadFor.equals(leg());
            way = same ? had : null; wayFor = same ? hadFor : "";
            any = true;
        }
        any |= scheduled(now, true);
        looked = any ? 0 : looked == 0 ? now - ids[0] % 6 * 10000 : now;  // Not all of them in the same moment, again and again.
        return any;
    }

    /** When its schedule has it leave that port, where it is by then, or else its longest usual stay. */
    private long until(Port p, long then) {
        for (Calls.Call c : Calls.of(this)) if (c.port == p && !c.likely && c.leaves > then && c.begins() < then + 6 * HOUR) return c.leaves;
        return then + CALL;
    }

    private long tripDue;

    /**
     * Its schedule has it leave that port and come back there days later, and nobody knows where it goes between: it certainly isn't in port. Then to where
     * most ships of its line call that can be reached and left in that time. Null when there is no such round trip. tripDue: when it is there.
     */
    private Port trip(Port home, long leaves) {
        Calls.Call left = null, back = null;
        for (Calls.Call c : Calls.of(this)) if (c.port == home && !c.likely) {
            if (c.leaves > 0 && Math.abs(c.leaves - leaves) < 3 * HOUR) left = c;
            else if (left != null) { back = c; break; }
        }
        if (back == null || back.begins() - leaves > 15 * 24 * HOUR) return null;
        double hours = (back.begins() - leaves) / (double) HOUR;
        Map<Port, Integer> often = new HashMap<>();
        Port best = null;
        for (Ship s : all) if (s.line.equals(line)) for (Calls.Call c : Calls.of(s)) {
            if (c.likely || c.port == home || Geo.km(c.port.lat, c.port.lon, home.lat, home.lon) < 60 || 2 * apart(home, c.port) + Habits.STAY > hours) continue;
            int n = often.containsKey(c.port) ? often.get(c.port) + 1 : 1;
            often.put(c.port, n);
            if (best == null || n > often.get(best)) best = c.port;
        }
        if (best != null) tripDue = leaves + (long) (Math.max(apart(home, best), (hours - Habits.STAY) / 2) * HOUR);
        return best;
    }

    /**
     * Its schedule has it in a port now that it isn't thought to be in, or nobody knows where it is and it will be in one within three days:
     * there it goes, when it can have come there since its last report. Not from a guess made from other weeks. True when that changed something.
     */
    private boolean scheduled(long now, boolean far) {
        if (now - heard < 12 * HOUR || at == 0 || far && needsWay(now, true)) return false;  // Late only because its way isn't worked out yet.
        Place p = place(now);
        boolean lost = far && (p.how == LOST || p.how == LATE || p.how == STILL);
        if (far && !lost) return false;
        Calls.Call last = null;
        for (Calls.Call c : Calls.of(this)) {
            long comes = c.arrives > 0 ? c.arrives : c.begins() + 7 * HOUR;
            if (c.likely || comes <= heard) continue;
            if (c.over() <= now) { last = c; continue; }
            // It has been somewhere since, which this frame missed because it had no schedule or was off: from there on, then, not from where it was last heard.
            if (last != null && passed(last)) return true;
            if (comes > now + (lost ? LOOKS * 24 * HOUR : 0)) return false;
            if (c.port == p.in || c.port == to && p.how == SAILING && due <= comes + HOUR / 2) return false;
            double la = radio != null ? radio.lat : lat, lo = radio != null ? radio.lon : lon;
            if (Geo.km(la, lo, c.port.lat, c.port.lon) / 45 * HOUR > comes - heard) return false;
            if (told != null && told != c.port && toldDue > heard && Math.abs(toldDue - comes) < 8 * HOUR) return false;  // It said that it is somewhere else then.
            long came = last == null ? 0 : last.arrives > 0 ? last.arrives : last.begins() + 7 * HOUR;
            if (came > at && to == last.port) {  // It lies there since, because nobody knew where it goes next.
                in = to; at = came; lat = in.lat; lon = in.lon; speed = 0; heading = course = -1; rough = false;
            }
            to = c.port; due = comes; at = Math.max(heard + 1, Math.min(at, comes - (long) (Geo.km(lat, lon, to.lat, to.lon) * 1.3 / 1.852 / MOST * HOUR)));
            sails = in == null ? 0 : until(in, at);
            listed = true; usual = false; goal = null; way = null; wayFor = "";
            return true;
        }
        return last != null && passed(last);
    }

    /** Takes it to a call that is over by now, unless it has been thought to be there, or can't have been. onward() goes on from there. */
    private boolean passed(Calls.Call c) {
        long comes = c.arrives > 0 ? c.arrives : c.begins() + 7 * HOUR;
        if (comes <= at || c.port == to || c.port == in) return false;
        double la = radio != null ? radio.lat : lat, lo = radio != null ? radio.lon : lon;
        if (Geo.km(la, lo, c.port.lat, c.port.lon) / 45 * HOUR > comes - heard) return false;
        if (told != null && told != c.port && toldDue > heard && Math.abs(toldDue - comes) < 8 * HOUR) return false;
        to = c.port; due = comes; at = Math.max(heard + 1, Math.min(at, comes - (long) (Geo.km(lat, lon, to.lat, to.lon) * 1.3 / 1.852 / MOST * HOUR))); sails = 0;
        listed = true; usual = false; goal = null; way = null; wayFor = "";
        return true;
    }

    /** When its schedule has it leave the port where it was last heard, on that day, or 0. */
    private long planned() {
        for (Calls.Call c : Calls.of(this)) if (c.port == in && !c.likely && c.leaves > 0 && c.begins() < heard + 6 * HOUR && c.leaves > heard - 4 * HOUR) return c.leaves;
        return 0;
    }

    /** Last heard lying in a port, and then no more: it leaves by the calendar or after its usual stay. Not from a dry dock. True when it has left. */
    private boolean quiet(long now) {
        long planned = in == null || at == 0 || gone ? 0 : planned();
        if (in == null || at == 0 || now - heard < (planned > 0 && planned < now - HOUR / 2 ? 5 * HOUR / 4 : 4 * HOUR) && !gone || given(now)) return false;
        for (Berth b : in.berths) if (b.lines.contains("dock") && Geo.km(lat, lon, b.lat, b.lon) < 0.4) return false;
        Habits.Step s = Habits.in(this, in, from == in ? null : from);
        long came = Been.came(this, in, at);
        double stays = s == null ? Habits.STAY : s.stays;
        long leaves = sails > at ? sails : planned > 0 && planned <= at ? at + HOUR / 4 : Been.leaves(this, in, came, at, stays);  // When nobody knows how long it had been there, rather too late.
        if (due > at && to != null) {  // It said when it will be in the next one: it leaves in time, not at the last moment.
            if (sails > 0 || leaves >= due) return false;
            sails = leaves;
            return true;
        }
        if (now < leaves) return false;
        Calls.Call next = to != null ? null : Calls.next(this);
        if (to == null && next == null) next = Calls.then(this, leaves);
        Been.Next n = to != null || next != null ? null : next(in, leaves, null, 0);
        if (to == null && next == null) {
            long old = sails;
            sails = leaves;
            Port p = n != null ? n.port : s != null ? port(s.next) : null;
            next = instead(p, p == null ? 0 : n != null ? n.comes : leaves + (long) (apart(in, p) * HOUR));
            sails = old;
        }
        Port then = to != null ? to : next != null ? next.port : n != null ? n.port : s != null ? port(s.next) : null;
        boolean trip = then == null || then == in;
        if (trip) then = trip(in, leaves);
        if (then == null || then == in) return false;
        boolean said = to != null;
        to = then; sails = leaves;
        due = Math.max(trip ? tripDue : next != null ? next.arrives : n != null ? n.comes : !said && s != null && s.sails > 0 ? leaves + (long) (s.sails * HOUR) : 0, leaves + (long) (Geo.km(in.lat, in.lon, to.lat, to.lon) * 1.2 / 1.852 / USUAL * HOUR));
        listed = next != null && !trip; usual = !said && !listed;
        at = heard + 1;  // supposed(): the same report coming again doesn't bring it back.
        way = null; wayFor = "";
        return true;
    }

    private long knownFor, known;

    /**
     * When something last said where it is: its last report, or, as long as a schedule still has it, a call by then. A guess made from other weeks
     * is none. Somebody who looks its schedule up every night never loses it, then.
     */
    private long known(long now) {
        if (now - heard <= SILENT) return heard;
        if (knownFor != now / HOUR) {
            knownFor = now / HOUR; known = 0;
            for (Calls.Call c : Calls.of(this)) if (!c.likely && c.begins() <= now + RUNS) known = Math.max(known, Math.min(now, c.begins()));
        }
        return Math.max(heard, known);
    }

    /** Whether that is so long ago that nobody can say any more where its voyage goes. */
    private boolean given(long now) {
        long since = now - known(now);
        return since > SILENT && (since > LONG || Been.round(this) == null);
    }

    /** Whether it is only thought to be on this leg. */
    boolean supposed() { return at > heard; }

    /** Whether the way ahead still has to be worked out. always: also while it isn't needed to say where the ship is. */
    boolean needsWay(long now, boolean always) { return (to != null || astray()) && at > 0 && !wayFor.equals(leg()) && (always || rough || piloted() || now - at > 20 * 60000) && now - at < SILENT; }

    private long pilotedFor;
    private boolean piloted;

    /** Whether it was heard in a channel: there straight on would soon be over land. */
    private boolean piloted() {
        if (pilotedFor != at) { pilotedFor = at; piloted = to != null && in == null && !rough && speed >= 0.7 && Approach.from(lat, lon, null) != null; }
        return piloted;
    }

    /** The berth at that port that its line uses and no other ship is bound for about then, or null. */
    private Berth berth(Port p) {
        if (p == in && pier != null) return pier;
        for (Boards.Visit v : Boards.of(this)) if (v.port == p && v.comes > 0 && Math.abs(v.comes - due) < 14 * HOUR && Boards.berth(v) != null) return Boards.berth(v);
        for (int pass = 0; pass < 2; pass++) for (Berth b : p.berths) {
            if (!b.lines.contains(pass == 0 ? line : "*")) continue;
            boolean taken = false;
            for (Ship s : all) if (s != this && s.goal == b && s.to == p && Math.abs(s.due - due) < 14 * HOUR) taken = true;
            if (!taken) return b;
        }
        return null;
    }

    Berth goal;           // Where in the port ahead it is thought to tie up.
    float lies = -1;      // And where its bow will point there.
    private String liesFor = "";
    private static final float STRONG = 15;  // Knots.
    private static final long WIND = 3 * HOUR;

    /** The port whose wind should be asked for, because it gets there soon, or null. */
    Port wind(long now) {
        if (to == null || to.berths.isEmpty() || now - to.windAt < WIND || (to.code + leftAt).equals(liesFor)) return null;
        Place p = place(now);
        return p.how == SAILING && p.lands > 0 && p.lands - now < 6 * HOUR ? to : null;
    }

    /** The wind there is known: is it another way round then? Settled once for each call, or it would turn for every gust. */
    void blows(Port p, long now) {
        if (to != p || goal == null || (p.code + leftAt).equals(liesFor) || p.windAt == 0) return;
        Place at = place(now);
        if (at.how != SAILING || at.lands - now > 6 * HOUR) return;
        liesFor = p.code + leftAt;
        if (goal.lies(p) != lies && !at.inside) wayFor = "";
    }

    /** What its way is worked out from. */
    static final class Leg {
        double lat, lon, lat2, lon2, lat3, lon3;
        boolean on, then;      // Straight on to the second place; and from there to the third.
        Berth out, goal;
        double hours;          // How long it has for all that, 0 when that isn't known.
        float heading = -1, lies, lies2;  // Where the bow points now, at the one and at the other.
        List<Scenic.Visit> visits = Collections.emptyList();  // What it goes to see between.
        long now;              // When it is here.
    }

    /** Any thread. */
    Sea.Way work(Sea sea, Leg e) {
        Sea.Way ahead = e.on ? sea.straight(e.lat, e.lon, e.lat2, e.lon2) : null;
        if (e.on && !e.then) return ahead;
        double[] from = e.on ? ahead.at[1] : new double[] {e.lat, e.lon};
        Sea.Way w = Approach.way(sea, from[0], from[1], e.heading, e.on ? null : e.out, e.lies, e.goal, e.lies2, e.on ? e.lat3 : e.lat2, e.on ? e.lon3 : e.lon2, 0, e.on ? Collections.<Scenic.Visit>emptyList() : e.visits, e.now);
        double hours = e.hours - (e.on ? ALONG / (double) HOUR : 0);
        if (hours > 0 && w.passages.isEmpty() && w.knots(hours) < SLOW) w = Approach.way(sea, from[0], from[1], e.heading, e.on ? null : e.out, e.lies, e.goal, e.lies2, e.on ? e.lat3 : e.lat2, e.on ? e.lon3 : e.lon2, (hours - w.hours(EASY)) * EASY * 1.852);
        return e.on ? w.after(ahead) : w;
    }

    /** From where to where; by a weather report first straight on, because its course and speed say more about the next hours than a plan does. Main thread. */
    Leg ends() {
        Leg e = new Leg();
        e.lat = lat; e.lon = lon;
        long from = in == null ? at : sails > at ? sails : 0;
        // One that was heard going slowly close to a port has its reasons.
        if (from > 0 && to != null && due > from && due - from < 10 * 24 * HOUR && (in != null || rough || speed >= SLOW || Geo.km(lat, lon, to.lat, to.lon) > 100)) e.hours = (due - from) / (double) HOUR;
        e.visits = visits(); e.now = from > 0 ? from : at;
        goal = to == null ? null : berth(to);
        e.goal = goal;
        e.heading = heading;
        e.lies2 = lies = goal == null ? -1 : (to.code + leftAt).equals(liesFor) ? goal.lies(to) : goal.course;
        double km = speed * 1.852 * ALONG / HOUR, a = Math.toRadians(course);
        double lat2 = lat + km * Math.cos(a) / 111.2, lon2 = lon + km * Math.sin(a) / 111.2 / Math.max(0.1, Math.cos(Math.toRadians(lat)));
        if (to != null && (!rough || in != null || speed < 1.5 || course < 0 || Geo.km(lat, lon, to.lat, to.lon) < km * 1.3)) {
            if (rough && in != null) {  // Somewhere in that port: from its usual berth.
                e.out = berth(in);
                if (e.out != null) { e.lat = e.out.lat; e.lon = e.out.lon; if (e.out.track.length < 2) e.out = null; } else { e.lat = in.lat; e.lon = in.lon; }
            } else if (!rough) e.out = Approach.from(lat, lon, to);
            if (e.out != null) e.lies = !rough && heading >= 0 ? e.out.like(heading) : e.out.course;
            e.lat2 = to.lat; e.lon2 = to.lon;
            return e;
        }
        e.on = true;
        e.lat2 = lat2; e.lon2 = lon2;
        if (to != null) { e.then = true; e.lat3 = to.lat; e.lon3 = to.lon; }
        return e;
    }
    void took(Sea.Way w, long at) { if ((to != null || astray()) && at == this.at) { way = w; wayFor = leg(); if (w != null) w.heard(in == null && !rough ? speed : 0); } }

    private static final double POINTS = 5 * 60000;  // For so long its last heading counts.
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
        boolean anchored;     // The same, and it lies off the shore there.
        boolean inside;       // In the channel of a port, close to its berth.
        float knots = -1;     // Its speed there when that is an estimate, or -1.
        Sea.Way way;          // The one it is on, or null.
        float shown = 1;      // Less while it fades out in one place and in at another.
        private double x, y, xFor = Double.NaN, yFor = Double.NaN;

        // As in Geo, worked out again only once it has moved.
        double x() { if (xFor != lon) { xFor = lon; x = Geo.x(lon); } return x; }
        double y() { if (yFor != lat) { yFor = lat; y = Geo.y(lat); } return y; }
    }

    Place place(long now) {
        Place p = new Place();
        if (at == 0 || supposed() && given(now)) return p;
        double age = Math.max(0, now - at);
        p.lat = lat; p.lon = lon;
        p.course = heading >= 0 ? heading : course >= 0 ? course : 270;
        p.guess = gone || age > (seen && in != null ? SEEN : HEARD);
        double hours = 0;                      // Until it gets there, from leaving.
        long leaves = in != null ? Long.MAX_VALUE : at, lands = 0;
        if (to != null) {
            double km = way != null ? 0 : Geo.km(lat, lon, to.lat, to.lon) * 1.1 / 1.852;
            boolean planned = due > at && due - at < 25 * 24 * HOUR;
            if (in == null && !rough && way != null && way.lands() && way.length() < CLOSE) planned = false;  // So close its own speed says more than a plan.
            double usual = in == null && speed > 8 && (way == null || !way.leaves()) ? Math.min(MOST, speed) : USUAL;
            hours = way != null ? way.hours(usual) + Passage.longer(way, usual) : km / usual;
            lands = planned ? Math.max(due, at + (long) ((way != null ? way.hours(MOST) : km / MOST) * HOUR)) : at + (long) (hours * HOUR);
            if (in != null && planned) leaves = Math.max(at, lands - (long) ((way != null ? way.hours(USUAL) : km / USUAL) * HOUR));
            if (in != null && sails > at && sails < lands) leaves = sails;
            if (planned && listed && supposed() && lands - at > HOUR) lands -= EARLY;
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
            if (p.how != SAILING) return p;
            if (age > (way != null ? ALONG : HEARD)) p.how = STILL;
            if (way != null && (rough || age > 20 * 60000)) along(p, Math.min(way.length(), speed * 1.852 * Math.min(age, ALONG) / HOUR)); else ahead(p, age);
            return p;
        }
        if (now >= lands && age > 20 * 60000) {
            p.lat = to.lat; p.lon = to.lon;
            p.in = to;
            p.guess = true;
            p.how = now < lands + CALL || now < lands + 3 * CALL && now < until(to, lands) ? DOCKED : now < lands + 3 * CALL ? LATE : LOST;
            return p;
        }
        p.how = SAILING;
        if (way == null || age <= 20 * 60000 && in == null && !rough && !way.channels()) { ahead(p, age); return p; }
        if (way.bend > 0) {
            double most = Math.max(way.bend, way.length() * 0.98), rest = (age - ALONG) / Math.max(1.0, lands - at - ALONG);
            along(p, age <= ALONG ? Math.min(way.bend, speed * 1.852 * age / HOUR) : Math.min(most, way.after(way.bend, rest)));
        } else {
            Passage.Clock sights = clock(leaves, lands);
            if (sights != null) {
                double[] there = sights.at(now);
                along(p, there[0]);
                p.knots = (float) there[1];
                return p;
            }
            double all = (lands - leaves) / (double) HOUR, knots = way.knots(all);
            double far = way.gone((now - leaves) / (double) HOUR * way.hours(knots) / Math.max(0.01, all), knots);  // With days to spare it goes slowly, and doesn't wait outside.
            // But hardly any ship is that slow. It stays out longer and hurries home in the end, or calls somewhere that nobody knows of: once it is
            // well clear of the port, between the two.
            if (knots < IDLE && (supposed() || !usual)) far -= (far - way.gone((now - lands) / (double) HOUR + way.hours(USUAL), USUAL)) * 0.5 * far / (far + 60);
            if (in == null && !rough && way.lands()) far = lately(far, age);
            along(p, far);
            if (p.inside) p.knots = (float) Math.max(1, way.pace(p.gone, knots));
        }
        // It may be turning otherwise than the way does: first as it said, and within minutes as the way runs.
        if (in == null && !rough && heading >= 0 && age < POINTS) p.course = (float) ((heading + Sea.turn(heading, p.course) * Math.max(0, age - 2 * 60000) / (POINTS - 2 * 60000) + 360) % 360);
        return p;
    }

    private static final double OWN = 20 * 60000;  // For so long its own speed counts more than its plan.

    /** How far along its way it is, in km, if it was heard just now: as fast as it was, and slower toward the pier as ships are there. Only later as it has to be for its plan. So the next report finds it about where it is drawn. */
    private double lately(double planned, double age) {
        double own = way.gone(Math.min(age, OWN) / HOUR, speed > 8 ? Math.min(MOST, speed) : USUAL);
        return own >= planned ? own : own + (planned - own) * Math.min(1, age / OWN);
    }

    private Passage.Clock sights;
    private Sea.Way sightsFor;
    private long sightsLeaves, sightsLands;

    /** When it is where, if its way leads through a canal or to a glacier; else null. */
    private Passage.Clock clock(long leaves, long lands) {
        if (sightsFor != way || sightsLeaves != leaves || sightsLands != lands) { sights = Passage.clock(way, leaves, lands); sightsFor = way; sightsLeaves = leaves; sightsLands = lands; }
        return sights;
    }

    private void along(Place p, double km) {
        double[] w = way.after(p.gone = km);
        p.way = way;
        p.lat = w[0]; p.lon = w[1]; p.course = (float) w[2];
        p.inside = way.inside(km);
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
