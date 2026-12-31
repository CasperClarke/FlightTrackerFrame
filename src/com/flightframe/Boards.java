package com.flightframe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.GregorianCalendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.TimeZone;

/**
 * What ports show of today's ships. First the boards on which the harbor pilots of Port Canaveral and Miami show the ships they bring in and take out: which are in port, at which
 * berth, and when they leave. Two web pages, no key. They are small sites, so a frame asks seldom, and less and less while one fails. A page
 * that no longer looks as expected counts as a failure: what was read last stays, with its time, and gets old.
 * After them Cruise Port Live (cruiseportlive.com), which has the ships of today in six ports with the times they really came and left. It is
 * free with a visible link back, which Harbor.credit() has. Where both have a call, the pilots' board goes first.
 * And the port authority of Cozumel, whose list of the month says which ships have arrived and which were called off. Its times are the planned ones.
 * read() may run on any thread, the rest is for the main thread.
 */
final class Boards {
    static final int CANAVERAL = 0, MIAMI = 1, LIVE = 2, COZUMEL = 8, COUNT = 9;  // From LIVE to 7: Cruise Port Live.
    static final boolean[] on = {true, true, true};           // The pilots, Cruise Port Live, Cozumel's port: to leave one of them out.
    static final int PLANNED = 0, IN = 1, GONE = 2, OFF = 3;           // Visit.state
    static final int UNKNOWN = 0, PORT_SIDE = 1, STARBOARD = 2;  // Visit.side
    static final String[] CODES = {"USPCV", "USMIA", "USMIA", "USPEF", "USPCV", "USGLS", "USSEA", "USTPA", "MXCZM"};
    private static final String FEEDS = "https://cruiseportlive.com/feeds/";
    static final String[] SOURCES = {
        "https://3867087.extforms.netsuite.com/app/site/hosting/scriptlet.nl?script=1183&deploy=1&compid=3867087&ns-at=AAEJ7tMQo3zDG9o8drR5sYhZx-SzIrCmA26Jo-BI8lM707JC8Hc",
        "https://www.bbpilots.com/",
        FEEDS + "miami.json", FEEDS + "port-everglades.json", FEEDS + "port-canaveral.json", FEEDS + "galveston.json", FEEDS + "seattle.json", FEEDS + "tampa.json",
        "https://servicios.apiqroo.com.mx/programacion/"};

    /** One call of a ship. Times are the ones the ship was ordered for, in UTC milliseconds, 0 when the board doesn't say. */
    static final class Visit {
        Ship.Port port;
        String berth = "";      // As the board writes it: "CT06", "P9 B".
        long comes, goes;
        int state, side;        // side: the one that lies at the pier.
        long read;              // When the board last said so.
        Ship.Port next;         // Where it goes from there, or null when the board doesn't say.
        private String then = "";
        int board;
        private String ship;    // See plain().
    }

    /** What a board said, not yet put together with what it said before. */
    static final class Answer {
        long read;
        final List<Visit> visits = new ArrayList<>(), off = new ArrayList<>();
    }

    private static final long MINUTE = 60000, HOUR = 60 * MINUTE, DAY = 24 * HOUR;
    static final long SOON = 20 * MINUTE, CALM = 60 * MINUTE, FIRST_REST = 30 * MINUTE, LAST_REST = 4 * HOUR;
    private static final long NEAR = 5 * HOUR / 2, KEPT = 3 * DAY, LONGEST = 4 * DAY;
    private static final TimeZone EASTERN = TimeZone.getTimeZone("America/New_York");
    private static final String MONTHS = "JanFebMarAprMayJunJulAugSepOctNovDec";
    private static final Random random = new Random();

    /** Where a ship lies at these berths: 40 calls of December 2026, by what the ships reported. */
    private static final Object[][] PLACES = {{"CT01", 28.4087, -80.6117}, {"CT03", 28.4087, -80.5977}, {"CT05", 28.4167, -80.6255}, {"CT06", 28.4157, -80.6281}, {"CT08", 28.4138, -80.6290}, {"CT10", 28.4119, -80.6273}};

    static int version;  // Goes up when a board has something new.
    private static List<Visit> all = new ArrayList<>();
    private static Map<String, List<Visit>> byShip = new HashMap<>();
    private static List<Visit> dropped = new ArrayList<>();  // Calls that were called off in Cozumel.
    private static Object harbors;
    private static final long[] readAt = new long[COUNT], next = new long[COUNT], rest = new long[COUNT];

    // ------------------------------------------------------------ for the ships

    /** Its calls on both boards, by time. Empty when there are none. */
    static List<Visit> of(Ship s) {
        if (harbors != Ship.ports) sort();
        List<Visit> l = byShip.get(plain(s.name));
        return l == null ? Collections.<Visit>emptyList() : l;
    }

    /** The one of the port's berths that the board names, or null. */
    static Ship.Berth berth(Visit v) {
        for (Object[] p : PLACES) if (v.board == CANAVERAL && p[0].equals(v.berth))
            for (Ship.Berth b : v.port.berths) if (!b.anchor && Geo.km(b.lat, b.lon, (Double) p[1], (Double) p[2]) < 0.15) return b;
        return null;
    }

    /** Whether it says that this ship doesn't come into its port about then. Both boards have every ship for the next week. */
    static boolean absent(Ship s, Ship.Port p, long then) {
        long r = read(p);
        if (r == 0 || then < r - DAY || then > r + 6 * DAY) return false;
        for (Visit v : of(s)) if (v.port == p && then > time(v) - 30 * HOUR && then < Math.max(v.comes, v.goes) + 30 * HOUR) return false;
        return true;
    }

    private static int site(int board) { return board < LIVE ? 0 : board < COZUMEL ? 1 : 2; }

    /** Whether Cozumel's port says that this call there was called off. */
    static boolean off(Ship s, Ship.Port p, long then) {
        if (!p.code.equals(CODES[COZUMEL]) || !on[2]) return false;
        String name = plain(s.name);
        boolean off = false;
        for (Visit v : dropped) if (v.ship.equals(name) && Math.abs(time(v) - then) < 14 * HOUR) off = true;
        for (Visit v : of(s)) if (v.port == p && Math.abs(time(v) - then) < 14 * HOUR) off = false;
        return off;
    }

    /** When the pilots' board of that port was last read, 0 for never or for a port without one. */
    static long read(Ship.Port p) {
        for (int i = 0; p != null && i < LIVE; i++) if (CODES[i].equals(p.code)) return readAt[i];
        return 0;
    }

    /** The board to ask for now, or -1. real: milliseconds since the start of the device. */
    static int due(long now, long real) {
        for (int i = 0; i < COUNT; i++) if (real >= next[i] && on[site(i)]) {
            if (next[i] == 0 && readAt[i] > 0 && now >= readAt[i] && now - readAt[i] < SOON) { next[i] = real + SOON - (now - readAt[i]); continue; }  // Read shortly before a restart.
            return i;
        }
        return -1;
    }

    /** Takes over what read() made of a page; null when there was no page or it made no sense. */
    static void took(int board, Answer a, long now, long real) {
        if (a == null) {
            rest[board] = Math.min(LAST_REST, Math.max(FIRST_REST, rest[board] * 2));
            next[board] = real + apart(rest[board]);
            return;
        }
        rest[board] = 0;
        List<Visit> had = new ArrayList<>(), keep = new ArrayList<>();
        for (Visit v : all) (v.board == board ? had : keep).add(v);
        keep.addAll(board == MIAMI ? join(had, a) : site(board) == 1 ? add(had, a) : a.visits);
        all = keep;
        if (board == COZUMEL) dropped = a.off;
        readAt[board] = a.read;
        sort();
        boolean soon = false;
        for (Visit v : a.visits) soon |= v.state != GONE && (Math.abs(v.comes - now) < NEAR || Math.abs(v.goes - now) < NEAR);
        next[board] = real + apart(soon && !(site(board) == 1 && now - read(Ship.port(CODES[board])) < 2 * CALM) ? SOON : CALM);
    }

    /** Never quite the same, so that a dozen frames don't all ask at once. */
    private static long apart(long ms) { return (long) (ms * (0.9 + 0.2 * random.nextDouble())); }

    private static void sort() {
        harbors = Ship.ports;
        version++;
        Ship.Port[] ports = new Ship.Port[COUNT];
        for (int i = 0; i < COUNT; i++) ports[i] = Ship.port(CODES[i]);
        Map<String, List<Visit>> m = new HashMap<>();
        Map<String, Ship.Port> names = null;
        for (Visit v : all) {
            v.port = ports[v.board];
            if (v.port == null || !on[site(v.board)] || site(v.board) == 1 && posted(v)) continue;
            if (!v.then.isEmpty()) { if (names == null) names = Plans.ports(); v.next = Plans.port(names, v.then); }
            List<Visit> l = m.get(v.ship);
            if (l == null) m.put(v.ship, l = new ArrayList<>());
            l.add(v);
        }
        for (List<Visit> l : m.values()) Collections.sort(l, (x, y) -> Long.compare(time(x), time(y)));
        byShip = m;
    }

    /** Whether the pilots' board has this call as well and isn't much older. What only the other one knows is filled in there. */
    private static boolean posted(Visit v) {
        for (Visit p : all) if (p.board < LIVE && on[0] && CODES[p.board].equals(CODES[v.board]) && p.ship.equals(v.ship) && readAt[p.board] > readAt[v.board] - 3 * HOUR
                && time(p) < Math.max(v.comes, v.goes) + 14 * HOUR && Math.max(p.comes, p.goes) > time(v) - 14 * HOUR) {
            if (p.comes == 0 && v.comes < p.goes) p.comes = v.comes;
            if (p.then.isEmpty()) p.then = v.then;
            if (v.state == GONE && p.state != GONE) { p.state = GONE; p.goes = v.goes; }  // It sees a ship leave within minutes; the pilots' board keeps it "in progress" for a while.
            return true;
        }
        return false;
    }

    /** Cruise Port Live only has today's ships: the ones of the days before stay for a while. */
    private static List<Visit> add(List<Visit> had, Answer a) {
        List<Visit> out = new ArrayList<>(a.visits);
        for (Visit o : had) {
            boolean again = o.state == PLANNED || a.read - Math.max(o.goes, o.read) > (o.state == GONE ? KEPT : DAY);
            for (Visit v : a.visits) again |= v.ship.equals(o.ship) && Math.abs(time(v) - time(o)) < 14 * HOUR;
            if (!again) out.add(o);
        }
        return out;
    }

    private static long time(Visit v) { return v.comes > 0 ? v.comes : v.goes; }

    /**
     * Miami's board only shows what is still to come. A ship that is in port has just its departure there, and one that has left nothing at
     * all, so both follow from what the board said before.
     */
    private static List<Visit> join(List<Visit> had, Answer a) {
        List<Visit> out = new ArrayList<>(a.visits);
        for (Visit o : had) {
            if (o.state == GONE) { if (a.read - o.goes < KEPT) out.add(o); continue; }
            Visit same = null, other = null;
            for (Visit v : a.visits) if (v.ship.equals(o.ship)) {
                if (v.state == IN) { if (o.state == IN || o.comes <= a.read) same = v; else other = v; }
                else if (other == null) other = v;
            }
            if (same != null) { if (same.comes == 0 && same.goes - o.comes < LONGEST) same.comes = o.comes; if (same.side == UNKNOWN) same.side = o.side; continue; }
            if (o.state == IN) {
                if (a.read - o.read > KEPT) continue;
                o.state = GONE;
                o.goes = o.goes > 0 && o.goes <= a.read ? o.goes : a.read;
                out.add(o);
            } else if (o.comes <= a.read && o.goes == 0 && a.read - o.comes < DAY && (other == null || other.comes - o.comes > DAY)) {  // Its arrival is done, and no departure is known yet.
                o.state = IN;
                o.read = a.read;
                out.add(o);
            }  // Else it was called off, or moved to another day.
        }
        return out;
    }

    // ------------------------------------------------------------ reading the pages

    /** Null when the page isn't what it should be. */
    static Answer read(int board, String page, long now) {
        if (site(board) != 1 && !page.contains("</html>")) return null;  // Cut off: the ships in the missing part would seem to have left.
        Answer a = board == COZUMEL ? cozumel(page, now) : board >= LIVE ? live(page, now) : board == MIAMI ? miami(page, now) : canaveral(page, now);
        if (a == null || a.visits.isEmpty() && site(board) != 1) return null;
        for (Visit v : a.visits) { v.board = board; if (v.read == 0) v.read = a.read; }
        return a;
    }

    private static Answer canaveral(String page, long now) {
        int at = page.indexOf("id=\"ship-schedule\"");
        if (at < 0) return null;
        Answer a = new Answer();
        a.read = now;
        int[] col = null;
        boolean current = false;
        for (String row; (row = part(page, "<tr", "</tr>", at)) != null; ) {
            at = page.indexOf("</tr>", page.indexOf("<tr", at)) + 5;
            if (col == null) {
                List<String> head = cells(row, "<th", "</th>");
                col = new int[] {head.indexOf("Status"), head.indexOf("Vessel"), head.indexOf("Arrival Berth"), head.indexOf("Arrival Date"), head.indexOf("ETA Time"),
                        head.indexOf("Departure Date"), head.indexOf("ETD Time"), head.indexOf("Cargo Type")};
                for (int c : col) if (c < 0) return null;
                continue;
            }
            List<String> f = cells(row, "<td", "</td>");
            boolean whole = true;
            for (int c : col) whole &= c < f.size();
            if (!whole || !f.get(col[7]).equals("Passenger")) continue;
            Visit v = new Visit();
            String status = f.get(col[0]);
            v.state = status.equals("In Port") ? IN : status.equals("Departed") ? GONE : status.equals("Scheduled") || status.equals("Confirmed") ? PLANNED : -1;
            v.ship = plain(f.get(col[1]));
            v.berth = f.get(col[2]);
            v.comes = when(f.get(col[3]), f.get(col[4]));
            v.goes = when(f.get(col[5]), f.get(col[6]));
            if (v.state < 0 || v.ship.isEmpty() || v.comes == 0 && v.goes == 0 || v.comes > 0 && v.goes > 0 && v.goes < v.comes) continue;
            current |= Math.abs(time(v) - now) < 3 * DAY;
            if (v.state != GONE || now - v.goes < KEPT) a.visits.add(v);
        }
        return current ? a : null;
    }

    private static Answer miami(String page, long now) {
        int at = page.indexOf("As of ");
        if (at < 0) return null;
        String[] stamp = clean(page.substring(at + 6, end(page, "<", at))).split(",", 2);  // "15:41, Thu, Dec 31, 2026"
        long said = stamp.length < 2 ? 0 : when(day(stamp[1]), stamp[0]);
        if (said == 0) return null;
        Answer a = new Answer();
        a.read = Math.min(now, said);
        String day = "";
        Map<String, Visit> open = new HashMap<>();
        for (String row; (row = part(page, "<tr", "</tr>", at)) != null; ) {
            at = page.indexOf("</tr>", page.indexOf("<tr", at)) + 5;
            if (row.contains("day-title")) { day = day(clean(row)); continue; }
            String type = inside(row, "vessel-type"), badge = inside(row, "bbp-service-badge-top"), name = inside(row, "font-weight-bold"), clock = inside(row, "service-time-col");
            if (!type.equals("CRUISE") || name.isEmpty()) continue;
            boolean comes = badge.startsWith("ARRIVAL");
            long t = when(day, clock);
            if (t == 0 || !comes && !badge.startsWith("DEPARTURE")) continue;
            String ship = plain(name);
            Visit v = open.get(ship);
            if (comes) {
                v = new Visit();
                v.ship = ship;
                v.comes = t;
                open.put(ship, v);
                a.visits.add(v);
            } else {
                if (v == null || v.goes > 0 || t - v.comes > LONGEST) {
                    if (v != null) continue;  // Its arrival between the two isn't there: nothing sure can be said.
                    v = new Visit();
                    v.ship = ship;
                    v.state = IN;
                    open.put(ship, v);
                    a.visits.add(v);
                }
                v.goes = t;
            }
            String place = part(row, "location-col", "</td>", 0);
            List<String> spans = place == null ? new ArrayList<String>() : cells(place, "<span", "</span>");
            for (int i = 0; i + 1 < spans.size(); i++) if (spans.get(i).equals("Loc:")) {
                v.berth = spans.get(i + 1);
                String side = i + 2 < spans.size() ? spans.get(i + 2) : "";
                v.side = side.equals("(PS)") ? PORT_SIDE : side.equals("(SS)") ? STARBOARD : UNKNOWN;
            }
        }
        return a;
    }

    /** Only times that were measured make a ship one that is in or gone. A planned time alone would move ships that are late. */
    private static Answer live(String page, long now) {
        int from = page.indexOf("\"departures\""), until = from < 0 ? -1 : page.indexOf(']', from);
        String date = value(page, "date"), made = value(page, "generated_at"), zone = value(page, "timezone");  // "2026-12-31", "2026-12-31T21:25:06.709Z", "America/New_York"
        if (until < 0 || !page.trim().endsWith("}") || date.length() != 10 || made.length() < 16 || zone.isEmpty()) return null;
        String day = american(date);
        long said = when(american(made.substring(0, 10)), made.substring(11, 16), TimeZone.getTimeZone("UTC"));
        if (said == 0 || now - said > 12 * HOUR) return null;  // It has come to a stop.
        TimeZone clock = TimeZone.getTimeZone(zone);
        Answer a = new Answer();
        a.read = Math.min(now, said);
        for (int at = from; (at = page.indexOf('{', at)) >= 0 && at < until; ) {
            int end = page.indexOf('}', at);
            if (end < 0) return null;
            String one = page.substring(at, end);
            at = end;
            Visit v = new Visit();
            v.ship = plain(value(one, "ship"));
            v.berth = value(one, "terminal");
            v.then = value(one, "next_port");
            long came = when(day, value(one, "arrived_at"), clock), left = when(day, value(one, "departed_at"), clock);
            v.comes = came > 0 ? came : when(day, value(one, "scheduled_arrival"), clock);
            v.goes = when(day, value(one, "scheduled_departure"), clock);
            if (v.goes > 0 && v.goes < v.comes) v.goes += DAY;
            if (left > 0 && left < came) left += DAY;
            if (left > 0 && left <= a.read + HOUR) { v.state = GONE; v.goes = left; }
            else if (came > 0 && came <= a.read + HOUR) {
                v.state = IN;
                if (v.goes > 0) v.read = Math.min(a.read, v.goes + 2 * HOUR);  // Later than that it may have left without being heard.
            }
            if (!v.ship.isEmpty() && time(v) > 0) a.visits.add(v);
        }
        return a;
    }

    /** Rows of the month. The light at the end is green for arrived, yellow for expected and red for called off. */
    private static Answer cozumel(String page, long now) {
        Answer a = new Answer();
        a.read = now;
        TimeZone clock = TimeZone.getTimeZone("America/Cancun");
        boolean current = false;
        for (int at = 0; (at = page.indexOf("data-title=\"PUERTO\"", at)) >= 0; ) {
            int end = page.indexOf("</tr>", at);
            if (end < 0) return null;
            String row = page.substring(at, end);
            at = end;
            List<String> f = cells(row, "<td", "</td>");  // Without the first, whose tag is cut: country, ship, day, ETA, day, ETD, light.
            int light = row.indexOf("circle_");
            if (f.size() < 7 || light < 0) continue;
            Visit v = new Visit();
            v.ship = plain(f.get(1).startsWith("M/") && f.get(1).length() > 4 ? f.get(1).substring(4) : f.get(1));
            v.berth = clean(row.substring(row.indexOf('>') + 1, row.indexOf("</td>")));
            v.comes = when(mexican(f.get(2)), f.get(3), clock);
            v.goes = when(mexican(f.get(4)), f.get(5), clock);
            if (v.ship.isEmpty() || v.comes == 0 || v.goes > 0 && v.goes < v.comes) continue;
            current |= Math.abs(v.comes - now) < 4 * DAY;
            if (Math.max(v.comes, v.goes) < now - KEPT) continue;
            if (row.startsWith("circle_red", light)) { v.board = COZUMEL; v.read = now; a.off.add(v); continue; }
            if (row.startsWith("circle_green", light)) {
                v.state = IN;
                v.comes = Math.min(v.comes, now);
                // When it left isn't said. So it was there until half an hour before it was to leave, and may be gone after that.
                v.read = Math.max(v.comes, Math.min(now, (v.goes > 0 ? v.goes : v.comes + 8 * HOUR) - HOUR / 2));
            }
            a.visits.add(v);
        }
        return current ? a : null;
    }

    /** "31/12/2026" as "12/31/2026". */
    private static String mexican(String s) { String[] f = s.split("/"); return f.length == 3 ? f[1] + "/" + f[0] + "/" + f[2] : ""; }

    /** What stands behind "name": in simple JSON, "" for null or nothing. */
    static String value(String json, String name) {
        int a = json.indexOf("\"" + name + "\"");
        if (a < 0) return "";
        a = json.indexOf(':', a + name.length() + 2) + 1;
        while (a > 0 && a < json.length() && json.charAt(a) <= ' ') a++;
        if (a <= 0 || a >= json.length() || json.charAt(a) != '"') return "";
        int b = json.indexOf('"', a + 1);
        return b < 0 ? "" : json.substring(a + 1, b);
    }

    private static String american(String s) { return s.length() == 10 ? s.substring(5, 7) + "/" + s.substring(8) + "/" + s.substring(0, 4) : ""; }

    /** "NORWEGIAN GETAWAY" and "Norwegian Getaway" are the same ship. Only whole names count. */
    static String plain(String name) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < name.length(); i++) {
            char c = Character.toUpperCase(name.charAt(i));
            if (c >= 'A' && c <= 'Z' || c >= '0' && c <= '9') b.append(c);
        }
        return b.toString();
    }

    /** "Thu, Dec 31, 2026" as "12/31/2026", else "". */
    private static String day(String s) {
        String[] f = s.trim().split("[ ,]+");
        int m = f.length == 4 && f[1].length() == 3 ? MONTHS.indexOf(f[1]) : -1;
        return m < 0 || m % 3 != 0 ? "" : m / 3 + 1 + "/" + f[2] + "/" + f[3];
    }

    /** "12/31/2026" and "16:15", as clocks in Florida show it. 0 when it isn't a time. */
    private static long when(String day, String clock) { return when(day, clock, EASTERN); }

    private static long when(String day, String clock, TimeZone zone) {
        try {
            String[] d = day.split("/"), c = clock.trim().split(":");
            if (d.length != 3 || c.length != 2) return 0;
            int m = Integer.parseInt(d[0]), n = Integer.parseInt(d[1]), y = Integer.parseInt(d[2]), h = Integer.parseInt(c[0]), min = Integer.parseInt(c[1]);
            if (m < 1 || m > 12 || n < 1 || n > 31 || y < 2026 || y > 2100 || h < 0 || h > 23 || min < 0 || min > 59) return 0;
            GregorianCalendar g = new GregorianCalendar(zone, Locale.US);
            g.clear();
            g.set(y, m - 1, n, h, min);
            return g.getTimeInMillis();
        } catch (NumberFormatException e) { return 0; }
    }

    private static int end(String s, String mark, int from) { int i = s.indexOf(mark, from); return i < 0 ? s.length() : i; }

    /** From the first "from" up to "to", or null. */
    private static String part(String s, String from, String to, int at) {
        int a = s.indexOf(from, at), b = a < 0 ? -1 : s.indexOf(to, a);
        return b < 0 ? null : s.substring(a, b);
    }

    static List<String> cells(String row, String from, String to) {
        List<String> out = new ArrayList<>();
        int at = 0;
        for (String c; (c = part(row, from, to, at)) != null; ) {
            at = row.indexOf(to, row.indexOf(from, at)) + to.length();
            out.add(clean(c));
        }
        return out;
    }

    /** The text of the first element with that class, up to where the element after it ends. */
    private static String inside(String row, String kind) {
        int a = row.indexOf(kind);
        if (a < 0) return "";
        int b = end(row, ">", a), c = row.indexOf("</", b);
        return c < 0 ? "" : clean(row.substring(Math.min(b + 1, c), c));
    }

    /** Text without tags. What comes before the first '>' is the rest of one when there is no '<' before it. */
    static String clean(String s) {
        StringBuilder b = new StringBuilder();
        boolean tag = false;
        int start = s.indexOf('>'), first = s.indexOf('<');
        for (int i = start >= 0 && (first < 0 || first > start) ? start + 1 : 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '<') tag = true;
            else if (c == '>') { tag = false; c = ' '; }
            if (tag) continue;
            if (c == '&') {
                int e = s.indexOf(';', i);
                if (e > 0 && e - i < 8) { c = s.startsWith("&amp;", i) ? '&' : s.startsWith("&#39;", i) || s.startsWith("&#x27;", i) ? '\'' : ' '; i = e; }
            }
            if (c <= ' ' || c == '\u00a0') { if (b.length() > 0 && b.charAt(b.length() - 1) != ' ') b.append(' '); }
            else b.append(c);
        }
        return b.toString().trim();
    }

    // ------------------------------------------------------------ over a restart

    /** Everything, to be kept in a file. */
    static String text() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < COUNT; i++) b.append(i > 0 ? "\t" : "").append(readAt[i]);
        List<Visit> every = new ArrayList<>(all);
        for (Visit v : dropped) { v.state = OFF; every.add(v); }
        for (Visit v : every) b.append('\n').append(v.board).append('\t').append(v.ship).append('\t').append(v.berth.replace('\t', ' ').replace('\n', ' ')).append('\t').append(v.comes).append('\t').append(v.goes)
                .append('\t').append(v.state).append('\t').append(v.side).append('\t').append(v.read).append('\t').append(v.then.replace('\t', ' ').replace('\n', ' '));
        return b.toString();
    }

    /** What text() gave. Without effect once a board was read, or when it makes no sense. */
    static void open(String kept) {
        for (long t : readAt) if (t > 0) return;
        List<Visit> out = new ArrayList<>(), off = new ArrayList<>();
        long[] at = new long[COUNT];
        try {
            String[] lines = kept.split("\n"), t = lines[0].split("\t");
            for (int i = 0; i < COUNT; i++) at[i] = i < t.length ? Long.parseLong(t[i]) : 0;
            for (int i = 1; i < lines.length; i++) {
                String[] f = lines[i].split("\t", -1);
                Visit v = new Visit();
                v.board = Integer.parseInt(f[0]);
                v.ship = f[1]; v.berth = f[2];
                v.comes = Long.parseLong(f[3]); v.goes = Long.parseLong(f[4]);
                v.state = Integer.parseInt(f[5]); v.side = Integer.parseInt(f[6]);
                v.read = Long.parseLong(f[7]);
                if (f.length > 8) v.then = f[8];
                if (v.board < 0 || v.board >= COUNT || v.state < PLANNED || v.state > OFF) return;
                (v.state == OFF ? off : out).add(v);
            }
        } catch (RuntimeException e) { return; }
        all = out;
        dropped = off;
        System.arraycopy(at, 0, readAt, 0, COUNT);
        sort();
    }

    /** For tests. */
    static void forget() {
        all = new ArrayList<>();
        dropped = new ArrayList<>();
        byShip = new HashMap<>();
        harbors = null;
        on[0] = on[1] = on[2] = true;
        for (int i = 0; i < COUNT; i++) readAt[i] = next[i] = rest[i] = 0;
    }
}
