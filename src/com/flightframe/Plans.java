package com.flightframe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.GregorianCalendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TimeZone;

/**
 * What web sites say of the coming weeks: Cruise Port Live, a page per ship with its next cruise and its calls by the calendars of ports;
 * CruiseTimetables.com, a page per ship and month; Crew Center, OnShore and Schiffsradar24, a page per ship; and the Caribbean Shore Excursion Planner, a page per port and month. No key. These are
 * plans, days or months old, so they come after everything that is heard or posted by a port, and never count as a report. A frame looks
 * through them once a night, one page at a time and not at the same minute as other frames. Each site can be switched off by itself in "on".
 * read() may run on any thread, the rest is for the main thread.
 */
final class Plans {
    static final int CARIBBEAN = 0, TIMETABLES = 1, LIVE = 2, CREW = 3, SHORE = 4, RADAR = 5, COUNT = 6;
    private static final int FILE = -1;  // Stops of the livery file, which the monthly job reads from the same sites. A new frame begins with them.
    private static final int[] ORDER = {LIVE, TIMETABLES, RADAR, CREW, SHORE, CARIBBEAN, FILE};  // Best first.
    static final String[] NAMES = {"Caribbean Shore Excursion Planner", "CruiseTimetables.com", "Cruise Port Live", "Crew Center", "OnShore", "Schiffsradar24"};
    static final boolean[] on = {true, false, true, false, true, true};  // CruiseTimetables.com is off: it refused on December 31, 2026. Zack's list from there is in the livery file and stays. Crew Center is off: it answered 307 to every frame that asked, until January 2, 2027, probably a check for programs. The monthly job still reads it for the livery file.
    static int most = 60;  // Pages of CruiseTimetables.com in a night, and of Crew Center, so that each of the 290 ships comes round about every five nights. The site refused a reader on December 31, 2026, after 108 pages at nine a minute.
    static boolean quiet = true;  // Nobody uses the frame, and it isn't getting an update. Pages are only read then.
    static final int FROM = 1, UNTIL = 5;  // The hours of the night on the frame's clock.

    private static final long MINUTE = 60000, HOUR = 60 * MINUTE, DAY = 24 * HOUR;
    static final long APART = MINUTE / 2, PAUSE = 5 * MINUTE, NIGHT = 20 * HOUR, FIRST_REST = HOUR, LAST_REST = DAY;
    private static final long AGAIN = 12 * HOUR, MISSED = 30 * HOUR, LONG_RUN = 7 * HOUR;
    private static final long[] GOOD = {12 * HOUR, 5 * DAY - 4 * HOUR, 36 * HOUR, 5 * DAY - 4 * HOUR, 5 * DAY - 4 * HOUR, 20 * HOUR};  // The last one only has the cruise that a ship is on.
    private static final String[][] PAGES = {{"crew", "https://crew-center.com/", ""}, {"shore", "https://www.onshoreday.com/", ""}, {"radar", "https://schiffsradar24.de/kreuzfahrtschiffe/", "/"}};  // From CREW on: what "Q page" calls the site, and its addresses.
    static int ahead = 40;  // Days that are kept, and the past ones, which say where a ship is that nobody hears, after a restart too.
    private static final int BEFORE = 35, SOON = 15;
    private static final double FAST = 55;            // In km/h. More than any cruise ship makes from port to port.
    private static final String MONTHS = "JanFebMarAprMayJunJulAugSepOctNovDec";
    private static final String[] LONG = {"january", "february", "march", "april", "may", "june", "july", "august", "september", "october", "november", "december"};
    private static final String[][] PORTS = {{"nassau", "BSNAS"}, {"cozumel", "MXCZM"}, {"puerto-plata", "DOPOP"}, {"costa-maya", "MXCTM"}, {"roatan", "HNRTB"}, {"st-thomas", "VISTT"}, {"st-maarten", "SXPHI"},
            {"antigua", "AGSJO"}, {"tortola", "VGTOV"}, {"aruba", "AWORJ"}, {"grand-cayman", "KYGEC"}, {"ocho-rios", "JMOCJ"}, {"puerto-limon", "CRLIO"}, {"st-kitts", "KNBAS"}};
    private static final Random random = new Random();

    /** A page to read. */
    static final class Page {
        final int source, month;  // month: since the year 0.
        final String of, url;     // of: the port's code, or the ship's name as in Boards.plain().
        Page(int source, String of, int month, String url) { this.source = source; this.of = of; this.month = month; this.url = url; }
        String key() { return source + " " + of + " " + month; }
    }

    /** One call. Times are minutes of that day on the port's clock, more than 1440 on the day after; -1 when not known. */
    static final class Stop {
        String ship, port;
        int day, comes = -1, goes = -1;  // day: since 1970.
        int source, month;               // Of which page.
        int nights;                      // While a page is read.
        boolean sails;                   // A coming cruise begins here. Only while a page is read.
    }

    static int version;  // Goes up when a page has something new.
    private static Map<String, List<Stop>> all = new HashMap<>();  // By ship.
    private static final Map<String, List<Calls.Call>> made = new HashMap<>();
    private static Object harbors, file;
    private static final Map<String, String[]> filed = new HashMap<>();  // By ship.
    private static final Map<String, Long> tried = new HashMap<>();  // When a page was read or asked for in vain, by its key.
    private static final long[] next = new long[COUNT], rest = new long[COUNT];
    private static Map<String, String> listed = new HashMap<>();  // The ships that Cruise Port Live has a page for, and what it is called there.
    private static final long[] until = new long[COUNT];  // How long a site that refused is left alone, and how often in a row it did.
    private static final int[] times = new int[COUNT];
    private static long ranAt;    // When the last look through the sites began.
    private static boolean done;  // That one is over.
    private static int pair;       // CruiseTimetables.com is asked for two pages, then left alone for some minutes.
    private static final int late = random.nextInt(60);  // Minutes, so that a dozen frames don't all begin at once.

    // ------------------------------------------------------------ for the ships

    /** Its planned calls, by day. Where both sites have it on one day, the one with a page of its own for the ship goes first. */
    static List<Calls.Call> of(Ship s) {
        if (harbors != Ship.ports || file != Tables.mark()) {
            made.clear();
            filed.clear();
            harbors = Ship.ports; file = Tables.mark();
            Map<String, String[]> ids = new HashMap<>();
            for (String[] f : Tables.of("plan")) if (!f[2].equals("-")) ids.put(f[0], f);
            for (Ship x : Ship.all) { String[] f = ids.get(String.valueOf(x.ids[0])); if (f != null) filed.put(Boards.plain(x.name), f); }
        }
        String name = Boards.plain(s.name);
        List<Calls.Call> l = made.get(name);
        if (l != null) return l;
        l = new ArrayList<>();
        for (Stop t : one(name)) {
            Ship.Port p = Ship.port(t.port);
            Times.Zone z = p == null ? null : Times.at(p.lat, p.lon);
            if (z == null) continue;
            int zone = z.offset(t.day * DAY + 12 * HOUR);
            l.add(new Calls.Call(p, false, t.day, t.comes < 0 ? 0 : t.day * DAY + t.comes * MINUTE - zone, t.goes < 0 ? 0 : t.day * DAY + t.goes * MINUTE - zone, zone));
        }
        made.put(name, l);
        return l;
    }

    private static final String SIGHT = "*";  // In front of what is no port, but seen from the ship: "*canal".
    private static final Map<String, List<Scenic.Visit>> sights = new HashMap<>();
    private static int sightsOf = -1;
    private static Object sightsIn;

    /** What its schedule has it see without calling there, by day. */
    static List<Scenic.Visit> visits(Ship s) {
        if (sightsOf != version || sightsIn != Tables.mark()) { sights.clear(); sightsOf = version; sightsIn = Tables.mark(); }
        List<Scenic.Visit> l = sights.get(s.id());
        if (l != null) return l;
        l = new ArrayList<>();
        of(s);  // So that the lines of a new livery file are known.
        for (Stop t : one(Boards.plain(s.name))) {
            Scenic.Pass p = t.port.startsWith(SIGHT) ? Scenic.pass(t.port.substring(1)) : null;
            if (p != null) l.add(new Scenic.Visit(p, t.day, t.comes, t.goes, Times.at(p.path[0][0], p.path[0][1])));
        }
        sights.put(s.id(), l);
        return l;
    }

    /** The code of the port that a page means, or of what is only seen from the ship, or null. */
    private static String code(Map<String, Ship.Port> ports, String name) {
        Scenic.Pass s = Scenic.named(letters(name));
        if (s != null) return SIGHT + s.id;
        Ship.Port p = port(ports, name);
        return p == null ? null : p.code;
    }

    /** The site that one of those calls is from, to count which of them helps; -1 for none. */
    static int source(Ship s, Calls.Call c) {
        for (Stop t : one(Boards.plain(s.name))) if (t.day == c.day && t.port.equals(c.port.code)) return t.source;
        return -1;
    }

    /** From the first to the last day of what CruiseTimetables.com has for it, or null. On the days between without a call it is at sea. */
    static int[] whole(Ship s) {
        int[] d = null;
        for (Stop t : one(Boards.plain(s.name))) if (t.source == TIMETABLES || t.source == CREW) { if (d == null) d = new int[] {t.day, t.day}; d[1] = Math.max(d[1], t.day); }
        return d;
    }

    private static List<Stop> one(String name) {
        List<Stop> out = new ArrayList<>(), sights = new ArrayList<>();
        Set<Integer> days = new HashSet<>();
        List<Stop> its = all.get(name);
        for (int source : ORDER) {
            if (source == FILE) its = file(name, its);
            if (its == null || source >= 0 && !on[source]) continue;
            int had = out.size();
            for (Stop t : its) if (t.source == source) {
                if (t.port.startsWith(SIGHT)) {  // It can also call somewhere that day, and a site that only knows ports doesn't speak against it.
                    boolean has = false;
                    for (Stop o : out) has |= o.day == t.day && o.port.equals(t.port);
                    if (!has) sights.add(t);
                    continue;
                }
                if (!days.contains(t.day)) { out.add(t); continue; }
                for (int i = 0; i < had; i++) {  // The same call: a time that the better site doesn't have.
                    Stop o = out.get(i);
                    if (o.day != t.day || !o.port.equals(t.port) || o.comes >= 0 && o.goes >= 0) continue;
                    Stop both = new Stop();
                    both.ship = o.ship; both.port = o.port; both.day = o.day; both.source = o.source; both.month = o.month;
                    both.comes = o.comes; both.goes = o.goes;
                    fill(both, t);
                    if (both.comes < 0 || both.goes < 0 || both.comes < both.goes) out.set(i, both);
                }
            }
            for (Stop t : out.subList(had, out.size())) for (int d = t.day; d <= t.day + Math.max(0, t.goes) / 1440; d++) days.add(d);
            out.addAll(sights); sights.clear();
        }
        Collections.sort(out, (x, y) -> x.day != y.day ? Integer.compare(x.day, y.day) : Integer.compare(x.comes, y.comes));
        return out;
    }

    /** What the livery file has for that ship, but for the days that its pages at CruiseTimetables.com or Crew Center cover: those are newer and leave nothing out. */
    private static List<Stop> file(String name, List<Stop> its) {
        String[] f = filed.get(name);
        if (f == null) return null;
        int from = Integer.MAX_VALUE, to = 0, first = Calls.first(f[1]);
        if (its != null) for (Stop t : its) if ((t.source == TIMETABLES || t.source == CREW) && on[t.source]) { from = Math.min(from, t.day); to = Math.max(to, t.day); }
        List<Stop> out = new ArrayList<>();
        for (String c : f[2].split(";")) try {
            String[] w = c.split(" ");
            Stop t = new Stop();
            t.source = FILE;
            t.ship = name; t.port = w[0];
            t.day = first + Integer.parseInt(w[1]); t.comes = Integer.parseInt(w[2]); t.goes = Integer.parseInt(w[3]);
            if (t.day < from || t.day > to || t.port.startsWith(SIGHT)) out.add(t);
        } catch (RuntimeException e) { }  // One that makes no sense is left out.
        return out;
    }

    // ------------------------------------------------------------ what to read

    /** Whether Cruise Port Live has a page for it. */
    static boolean listed(Ship s) { return listed.containsKey(Boards.plain(s.name)); }

    /** Whether it is time to look through the sites: at night, or at any hour when the last night was missed or there never was one. */
    static boolean ready(long now, long real) {
        if (now < ranAt) ranAt = 0;
        if (done || now - ranAt > LONG_RUN) {
            java.util.Calendar c = java.util.Calendar.getInstance();
            c.setTimeInMillis(now);
            int m = c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE);
            if (now - ranAt < AGAIN || (m < FROM * 60 + late || m >= UNTIL * 60) && now - ranAt < MISSED) return false;
            ranAt = now;
            done = false;
        }
        for (int i = 0; i < COUNT; i++) if (on[i] && real >= next[i] && !shut(i, now)) return true;
        return false;
    }

    /**
     * The page to ask for now, or null. wanted: the ships whose plan is worth most, best first. Cruise Port Live is read for all others too: it
     * only has a ship's next cruise, so that one has to be known before the ship sails. real: milliseconds since the start of the device.
     */
    static Page due(List<Ship> wanted, long now, long real) {
        int today = (int) (now / DAY), month = month(today);
        boolean waits = false;
        for (int i = 0; i < COUNT; i++) waits |= on[i] && real < next[i];
        if (on[LIVE] && real >= next[LIVE] && !shut(LIVE, now)) {
            Page g = new Page(LIVE, "", month, "https://cruiseportlive.com/ships/");
            Long t = tried.get(g.key());
            if (t == null || now - t > 7 * DAY || listed.isEmpty() && old(g, now)) return g;
            for (int k = 0; k < 2; k++) for (Ship s : k == 0 ? wanted : Ship.all) {
                String name = Boards.plain(s.name), slug = listed.get(name);
                if (slug != null && old(g = new Page(LIVE, name, 0, "https://cruiseportlive.com/ships/" + slug + "/"), now)) return g;
            }
        }
        if (on[CARIBBEAN] && real >= next[CARIBBEAN] && !shut(CARIBBEAN, now)) for (Page g : caribbean(today, today + 7)) if (old(g, now)) return g;
        for (int i = CREW; i < COUNT; i++) if (on[i] && real >= next[i] && !shut(i, now) && lately(i, now) < most) {
            String[] site = PAGES[i - CREW];
            Map<String, String> slugs = new HashMap<>();
            for (String[] f : Tables.of("page")) if (f[1].equals(site[0])) slugs.put(f[0], f[2]);
            Page best = null;
            long since = 0;
            for (Ship s : wanted) {
                String slug = slugs.get(String.valueOf(s.ids[0]));
                if (slug == null) continue;
                Page g = new Page(i, Boards.plain(s.name), 0, site[1] + slug + site[2]);
                Long t = tried.get(g.key());
                if (old(g, now) && (best == null || (t == null ? 0 : t) < since)) { best = g; since = t == null ? 0 : t; }
            }
            if (best != null) return best;
        }
        if (on[TIMETABLES] && real >= next[TIMETABLES] && !shut(TIMETABLES, now) && lately(TIMETABLES, now) < most) for (int k = 0; k < 3; k++) {  // The pages never read, then the oldest: what one night has no time for comes first in the next.
            Page best = null;
            long since = 0;
            for (Ship s : wanted) {
                Page g = need(Boards.plain(s.name), today, month, now, k);
                Long t = g == null ? null : tried.get(g.key());
                if (g != null && (best == null || (t == null ? 0 : t) < since)) { best = g; since = t == null ? 0 : t; }
            }
            if (best != null) return best;
        }
        if (!waits) done = true;
        return null;
    }

    /** That site's pages for those days. */
    static List<Page> caribbean(int from, int to) {
        List<Page> l = new ArrayList<>();
        for (int m = month(from); m <= month(to); m++) for (String[] p : PORTS) l.add(new Page(CARIBBEAN, p[1], m, "https://caribbeanshoreexcursion.com/ship-schedules/" + p[0] + "/" + LONG[m % 12] + "-" + m / 12 + "/"));
        return l;
    }

    /** For the monthly job: whether a page was read or asked for in vain, and all stops of a ship by day. */
    static boolean asked(Page g) { return tried.containsKey(g.key()); }
    static List<Stop> stops(Ship s) { return one(Boards.plain(s.name)); }

    /** A page lists the cruises that begin in its month. So the first days of a month are on the page before, which is read once, and the last ones can reach into the month after. */
    private static Page need(String ship, int today, int month, long now, int round) {
        Page g = page(ship, month + (round == 0 ? 0 : round == 1 ? -1 : 1));
        if (!old(g, now) || round == 2 && tried.containsKey(g.key())) return null;
        if (round == 0) return g;
        if (round == 2) return month(today + SOON) > month ? g : null;
        int first = Integer.MAX_VALUE;
        if (all.get(ship) != null) for (Stop t : all.get(ship)) if (t.source == TIMETABLES && t.month == month) first = Math.min(first, t.day);
        return first > today && first < Integer.MAX_VALUE && !tried.containsKey(g.key()) ? g : null;
    }

    private static Page page(String ship, int month) {
        return new Page(TIMETABLES, ship, month, "https://www.cruisetimetables.com/cruiseson" + theirs(ship) + "-" + MONTHS.substring(month % 12 * 3, month % 12 * 3 + 3).toLowerCase(Locale.US) + month / 12 + ".html");
    }

    private static boolean old(Page g, long now) { Long t = tried.get(g.key()); return t == null || now - t > GOOD[g.source] || t > now + DAY; }

    private static int lately(int source, long now) {
        int n = 0;
        for (Map.Entry<String, Long> e : tried.entrySet()) if (e.getKey().startsWith(source + " ") && Math.abs(now - e.getValue()) < AGAIN) n++;
        return n;
    }

    /** Takes over what read() made of a page; null when there was none or it made no sense. gone: the site has no such page, which isn't a fault. */
    static void took(Page g, List<Stop> stops, boolean gone, long now, long real) {
        tried.put(g.key(), stops != null || gone ? now : now - Math.max(0, GOOD[g.source] - NIGHT));  // One that failed is due again the next night.
        for (Iterator<Long> i = tried.values().iterator(); i.hasNext(); ) if (Math.abs(now - i.next()) > 40 * DAY) i.remove();
        rest[g.source] = stops != null || gone ? 0 : Math.min(LAST_REST, Math.max(FIRST_REST, rest[g.source] * 2));
        next[g.source] = real + (long) ((rest[g.source] > 0 ? rest[g.source] : g.source == TIMETABLES && ++pair % 2 == 0 ? PAUSE : APART) * (1 + 0.3 * random.nextDouble()));
        if (stops == null) return;
        times[g.source] = 0;
        if (g.source == LIVE && g.of.isEmpty()) {  // The list of ships.
            Map<String, String> m = new HashMap<>();
            for (Stop t : stops) m.put(t.ship, t.port);
            listed = m;
            return;
        }
        int today = (int) (now / DAY), first = Integer.MAX_VALUE;  // The sites drop a cruise once it has begun: of that, and of days gone by, what was read before stays.
        for (Stop t : stops) if (t.sails || g.source != LIVE) first = Math.min(first, t.day);
        if (first == Integer.MAX_VALUE || g.source == CARIBBEAN && first > today) first = today;  // A port's page has every day of its month.
        for (Iterator<List<Stop>> i = all.values().iterator(); i.hasNext(); ) {
            List<Stop> l = i.next();
            for (Iterator<Stop> k = l.iterator(); k.hasNext(); ) {
                Stop t = k.next();
                if (t.day < today - BEFORE || t.source == g.source && t.month == g.month && (g.source == CARIBBEAN ? t.port : t.ship).equals(g.of) && t.day >= first) k.remove();
            }
            if (l.isEmpty()) i.remove();
        }
        for (Stop t : stops) {
            if (t.day < today - BEFORE || t.day > today + ahead) continue;
            List<Stop> l = all.get(t.ship);
            if (l == null) all.put(t.ship, l = new ArrayList<>());
            boolean twice = false;  // The day that a cruise ends in one month's page and the next begins in another's.
            for (Stop o : l) if (o.source == g.source && (o.month != t.month || g.source == LIVE) && o.day == t.day && o.port.equals(t.port)) {
                if (g.source == LIVE) { fill(t, o); o.comes = t.comes; o.goes = t.goes; } else fill(o, t);
                twice = true;
            }
            if (!twice) l.add(t);
        }
        made.clear();
        version++;
    }

    /** The site doesn't want to be asked: it is left alone until the next night, then for two nights, four, eight and at most sixteen. What was read before stays. */
    static void refused(int source, long now) {
        times[source] = Math.min(times[source] + 1, 5);
        until[source] = now + (DAY << times[source] - 1) - 12 * HOUR;
    }

    /** For the log: how many seconds that site is left alone from now on. */
    static long pause(int source, long now, long real) { return Math.max(0, Math.max(next[source] - real, shut(source, now) ? until[source] - now : 0)) / 1000; }

    /** Whether the site has to be left alone. */
    private static boolean shut(int source, long now) { return now < until[source] && until[source] - now < 17 * DAY; }


    private static void fill(Stop o, Stop t) {
        if (o.comes < 0) o.comes = t.comes;
        if (o.goes < 0) o.goes = t.goes;
    }

    // ------------------------------------------------------------ reading the pages

    /** Null when the page isn't what it should be. */
    static List<Stop> read(Page g, String page) {
        if (!page.contains("</html>")) return null;
        List<Stop> l = g.source == CARIBBEAN ? caribbean(g, page) : g.source == TIMETABLES ? timetables(g, page) : g.source == CREW ? crew(g, page) : g.source == SHORE ? shore(g, page) : g.source == RADAR ? radar(g, page) : g.of.isEmpty() ? list(page) : live(g, page);
        if (l != null) for (Stop t : l) { t.source = g.source; t.month = g.month; }
        return l;
    }

    private static List<Stop> caribbean(Page g, String page) {
        int at = page.indexOf("<table"), until = page.indexOf("</table>", Math.max(at, 0));
        if (at < 0 || until < 0) return null;
        Map<String, String> ships = ships();
        List<Stop> out = new ArrayList<>();
        int[] col = null;
        int rows = 0;
        for (int a; (a = page.indexOf("<tr", at)) >= 0 && a < until; ) {
            int b = page.indexOf("</tr>", a);
            if (b < 0) break;
            at = b + 5;
            String row = page.substring(a, b);
            if (col == null) {
                List<String> head = Boards.cells(row, "<th", "</th>");
                col = new int[] {head.indexOf("Date"), head.indexOf("Ship"), head.indexOf("Arrival"), head.indexOf("Departure")};
                for (int c : col) if (c < 0) return null;
                continue;
            }
            List<String> f = Boards.cells(row, "<td", "</td>");
            if (f.size() <= Math.max(Math.max(col[0], col[1]), Math.max(col[2], col[3]))) continue;
            Stop t = new Stop();
            t.port = g.of;
            t.day = day(f.get(col[0]));
            if (t.day == 0) continue;
            rows++;
            t.ship = known(ships, f.get(col[1]));
            t.comes = clock(f.get(col[2]));
            t.goes = clock(f.get(col[3]));
            if (t.goes >= 0 && t.goes <= t.comes) t.goes += 1440;
            if (t.ship != null && month(t.day) == g.month) out.add(t);
        }
        return rows == 0 ? null : out;
    }

    /** The names of all ships' pages, as calls without a day. */
    private static List<Stop> list(String page) {
        List<Stop> out = new ArrayList<>();
        Map<String, String> ships = ships();
        for (int at = 0; (at = page.indexOf("href=\"/ships/", at)) >= 0; ) {
            at += 13;
            int end = page.indexOf('/', at);
            if (end < 0 || end - at > 60 || end <= at) continue;
            Stop t = new Stop();
            t.port = page.substring(at, end);
            t.ship = known(ships, t.port);
            if (t.ship != null) out.add(t);
        }
        return out.size() < 20 ? null : out;
    }

    /**
     * A ship's page of Cruise Port Live. data-route has the next cruise: {"itin":{"from":{"code":"USMIA","short":"Miami","date":"2027-01-03","depart":"15:30"},
     * "stops":[{"name":..,"short":..,"lat":..,"lon":..,"date":"2027-01-06","arrive":"07:00","depart_date":"2027-01-06","depart":"16:00"}],"back":{..}}}. The
     * tables below that have the calls in ports with a calendar of their own, the departures from the six ports and the last departures there.
     */
    private static List<Stop> live(Page g, String page) {
        int at = page.indexOf("Upcoming departures</h2>");
        if (at < 0) return null;
        Map<String, Ship.Port> ports = ports();
        Map<String, Stop> found = new HashMap<>();
        List<Stop> out = new ArrayList<>();
        int a = page.indexOf("data-route=\""), b = a < 0 ? -1 : page.indexOf('"', a + 12), made = 0;
        if (b > 0) {
            String json = page.substring(a + 12, b).replace("&quot;", "\"").replace("&#39;", "'").replace("&amp;", "&");
            made = day(cut(Boards.value(json, "generated_at")));
            int itin = json.indexOf("\"itin\"");
            for (int i = itin < 0 ? -1 : json.indexOf('{', itin) + 1; i > 0 && (i = json.indexOf('{', i)) > 0; ) {
                int end = json.indexOf('}', i);
                if (end < 0) return null;
                String one = json.substring(i, end);
                boolean from = json.startsWith("\"from\"", Math.max(0, i - 7));
                i = end;
                Stop t = new Stop();
                t.day = day(Boards.value(one, "date"));
                Ship.Port p = ports.get(letters(Boards.value(one, "short")));
                if (p == null) p = port(ports, Boards.value(one, "name"));
                if (p == null) p = near(number(one, "lat"), number(one, "lon"));
                if (t.day == 0 || p == null) continue;
                t.port = p.code;
                t.comes = clock(Boards.value(one, "arrive"));
                t.goes = clock(Boards.value(one, "depart"));
                int leaves = day(Boards.value(one, "depart_date"));
                if (t.goes >= 0 && leaves > t.day && leaves < t.day + 5) t.goes += (leaves - t.day) * 1440;
                t.sails = from;
                put(t, found, out, g.of);
            }
        }
        String[] titles = {"Published port calls</h2>", "Upcoming departures</h2>", "Recent departures</h2>"};
        int rows = 0;
        for (int k = 0; k < 3; k++) {
            at = page.indexOf(titles[k]);
            int until = at < 0 ? -1 : page.indexOf("<h2", at);
            if (at >= 0 && until < 0) until = page.indexOf("</main>", at);
            while (at >= 0 && (at = page.indexOf("<div class=\"dep\">", at)) >= 0 && at < until) {
                int end = page.indexOf("</div>", at);
                if (end < 0) return null;
                List<String> f = Boards.cells(page.substring(at, end), "<span", "</span>");
                at = end;
                if (f.size() < 4) continue;
                rows++;
                Ship.Port p = port(ports, f.get(1));
                Stop t = new Stop();
                t.day = day(f.get(0), made);
                if (p == null || t.day == 0) continue;
                t.port = p.code;
                t.sails = k == 1;
                if (k == 0) t.comes = clock(f.get(2));
                t.goes = clock(k == 0 ? f.get(3) : last(f.get(2)));
                if (k == 2 && clock(last(f.get(3))) >= 0) t.goes = clock(last(f.get(3)));  // When it really left.
                if (t.goes >= 0 && t.goes <= t.comes) t.goes += 1440;
                put(t, found, out, g.of);
            }
        }
        return rows > 0 && out.isEmpty() ? null : out;
    }

    private static void put(Stop t, Map<String, Stop> found, List<Stop> out, String ship) {
        t.ship = ship;
        Stop o = found.get(t.day + t.port);
        if (o != null) { fill(o, t); return; }
        found.put(t.day + t.port, t);
        out.add(t);
    }

    /** The day that "Thu, Dec 31" or "Sun 3 Jan" is, in the year that is closest to when the page was made. */
    private static int day(String s, int made) {
        String[] f = s.split("[ ,]+");
        if (f.length < 3) return 0;
        if (made == 0) made = (int) (System.currentTimeMillis() / DAY);
        int best = 0, y = month(made) / 12;
        for (int i = y - 1; i <= y + 1; i++) { int d = day(f[1], f[2], i); if (d > 0 && (best == 0 || Math.abs(d - made) < Math.abs(best - made))) best = d; }
        return best;
    }

    private static String cut(String s) { return s.length() > 10 ? s.substring(0, 10) : s; }

    /** "scheduled 3:30 PM" as "3:30 PM". */
    private static String last(String s) { int i = s.lastIndexOf(' '), k = i < 0 ? -1 : s.lastIndexOf(' ', i - 1); return s.substring(k + 1); }

    private static double number(String json, String name) {
        int a = json.indexOf("\"" + name + "\":"), b = a < 0 ? -1 : a + name.length() + 3, c = b;
        while (c >= 0 && c < json.length() && "-.0123456789".indexOf(json.charAt(c)) >= 0) c++;
        try { return b < 0 ? Double.NaN : Double.parseDouble(json.substring(b, c)); } catch (NumberFormatException e) { return Double.NaN; }
    }

    private static Ship.Port near(double lat, double lon) {
        Ship.Port best = null;
        double km = 10;
        if (!Double.isNaN(lat) && !Double.isNaN(lon)) for (Ship.Port p : Ship.ports) { double d = Geo.km(lat, lon, p.lat, p.lon); if (d < km) { km = d; best = p; } }
        return best;
    }

    /** "Nassau, Bahamas  (Jan 3 10am-6pm); ... (Jan 9 arr 8am)". Cruises that make up a longer one are listed once more as that. */
    private static List<Stop> timetables(Page g, String page) {
        if (!page.contains("id=\"idContent\"") && !page.contains("cd-listing")) return null;
        Map<String, Ship.Port> ports = ports();
        Map<String, Stop> found = new HashMap<>();
        List<Stop> out = new ArrayList<>();
        int listed = 0, understood = 0;
        for (int at = 0; (at = page.indexOf("Cruise Itinerary</b>", at)) >= 0; ) {
            int from = page.lastIndexOf("From <b>", at), until = page.indexOf("</div>", at);
            if (from < 0 || until < 0) break;
            String[] begin = Boards.clean(page.substring(from + 8, page.indexOf("<", from + 8))).split("[ ,]+");  // "Sat, Jan 2, 2027"
            int start = begin.length == 4 ? day(begin[1], begin[2], number(begin[3])) : 0;
            listed++;
            String[] parts = Boards.clean(page.substring(at + 20, until)).split(";");
            at = until;
            if (start == 0) continue;
            List<Stop> trip = new ArrayList<>();
            for (String part : parts) {
                int a = part.lastIndexOf('('), b = part.indexOf(')', a);
                if (a < 0 || b < 0) continue;
                String[] f = part.substring(a + 1, b).trim().split(" +");
                if (f.length < 2) continue;
                int year = number(begin[3]), day = day(f[0], f[1], year);
                if (day == 0) continue;
                if (day < start) day = day(f[0], f[1], year + 1);
                understood++;
                String name = part.substring(0, a).trim();
                if (name.startsWith(":")) name = name.substring(1).trim();
                String code = code(ports, name);
                if (code == null) continue;
                Stop t = new Stop();
                t.ship = g.of;
                t.port = code;
                t.day = day;
                String when = f[f.length - 1];
                if (f.length == 4 && f[2].equals("arr")) t.comes = clock(when);
                else if (f.length == 4 && f[2].equals("dep")) t.goes = clock(when);
                else if (f.length == 3 && when.indexOf('-') > 0) {
                    t.comes = clock(when.substring(0, when.indexOf('-')));
                    t.goes = clock(when.substring(when.indexOf('-') + 1));
                    if (t.goes >= 0 && t.goes <= t.comes) t.goes += 1440;
                }
                trip.add(t);
            }
            for (Stop t : trip) {
                if (odd(t, trip)) continue;
                String key = t.day + t.port;
                Stop o = found.get(key);
                if (o != null) { fill(o, t); continue; }
                found.put(key, t);
                out.add(t);
            }
        }
        if (listed > 0 && understood == 0) return null;
        // Over night: "Jan 6 arr 8am", then "Jan 7 dep 6pm".
        for (Iterator<Stop> i = out.iterator(); i.hasNext(); ) {
            Stop t = i.next(), o = t.comes < 0 && t.goes >= 0 ? found.get(t.day - 1 + t.port) : null;
            if (o == null || o.comes < 0 || o.goes >= 0) continue;
            o.goes = t.goes + 1440;
            i.remove();
        }
        return out;
    }

    /** A row per call: "1-Jan-27" or "2027-01-01", "Philipsburg St Maarten", "08:00", "17:00", other ships there. Some have the ship first and no times. 00:00 stands for the night in port, or for nothing. */
    private static List<Stop> crew(Page g, String page) {
        Map<String, Ship.Port> ports = ports();
        List<Stop> all = new ArrayList<>(), out = new ArrayList<>();
        if (!page.contains("tinerar")) return null;
        for (int a = 0; (a = page.indexOf("<tr", a)) >= 0; ) {
            int b = page.indexOf("</tr>", a);
            if (b < 0) return null;
            List<String> f = Boards.cells(page.substring(a, b), "<td", "</td>");
            a = b;
            int day = 0, c = -1;  // c: the column of the day. Before it stands the ship's name on some pages.
            while (day == 0 && ++c < 2 && c + 1 < f.size()) {
                String[] d = f.get(c).split("-");
                day = d.length != 3 ? 0 : d[1].length() == 3 ? day(d[1], d[0], 2000 + number(d[2])) : day(f.get(c));
            }
            if (day == 0) continue;
            String port = f.get(c + 1), from = c + 2 < f.size() ? f.get(c + 2) : "", to = c + 3 < f.size() ? f.get(c + 3) : "";
            Ship.Port p = port(ports, port);
            String[] words = port.split("[ ,-]+");
            for (int n = words.length - 1; p == null && n > 0; n--) {
                StringBuilder w = new StringBuilder();
                for (int i = 0; i < n; i++) w.append(words[i]);
                p = ports.get(letters(w.toString()));
            }
            Ship.Port land = null;
            for (int n = 1; land == null && n < words.length; n++) {  // "St Johns Antigua" isn't the one in Newfoundland.
                StringBuilder w = new StringBuilder();
                for (int i = n; i < words.length; i++) w.append(words[i]);
                land = ports.get(letters(w.toString()));
            }
            if (land != null && (p == null || Geo.km(p.lat, p.lon, land.lat, land.lon) > 500)) p = land;
            if (p == null) continue;
            Stop t = new Stop();
            t.ship = g.of;
            t.port = p.code;
            t.day = day;
            t.comes = from.equals("00:00") ? -1 : clock(from);
            t.goes = to.equals("00:00") || to.equals("23:59") ? -1 : clock(to);
            if (t.comes >= 0 && t.goes >= 0 && t.goes <= t.comes) t.goes += 1440;
            Stop o = all.isEmpty() ? null : all.get(all.size() - 1);
            if (o != null && o.port.equals(t.port) && o.goes < 0 && t.comes < 0 && t.day == o.day + 1 + o.nights && (o.comes >= 0 || t.goes >= 0 || o.nights == 0 && from.isEmpty())) {  // Over night.
                o.nights++;
                if (t.goes >= 0) o.goes = t.goes + 1440 * o.nights;
                continue;
            }
            all.add(t);
        }
        for (Stop t : all) if (!odd(t, all)) out.add(t);
        return out;  // Some ships' pages have no days.
    }

    /**
     * OnShore has the Caribbean's ports and the American home ports: "<b>Nassau</b><small>Sat, Jan 2, 2027 &middot; 9:00 AM to 5:30 PM &middot; Berth 3</small>", also "7:00 AM to 5:00 AM next
     * day", "docks 7:00 AM, sailing time not published", "Leaves Miami" and "Back at Miami" without a time.
     */
    private static List<Stop> shore(Page g, String page) {
        if (!page.contains("onshoreday.com")) return null;
        page = page.replace("<!-- -->", "");
        Map<String, Ship.Port> ports = ports();
        List<Stop> all = new ArrayList<>(), out = new ArrayList<>();
        int today = (int) (System.currentTimeMillis() / DAY);
        for (int a = 0; (a = page.indexOf("<b>", a)) >= 0; ) {
            int b = page.indexOf("</b><small", a), e = b < 0 ? -1 : page.indexOf("</small>", b);
            if (e < 0) break;
            int inner = page.lastIndexOf("<b>", b);
            String name = Boards.clean(page.substring(inner + 3, b)), text = Boards.clean(page.substring(b + 4, e));
            a = e;
            String[] f = text.split(" \u00b7 ");
            String[] d = f[0].split("[ ,]+");
            int day = d.length == 4 ? day(d[1], d[2], number(d[3])) : d.length == 3 ? day(f[0], today) : 0;  // Without a year: the current one.
            if (day == 0) continue;
            for (String w : new String[] {"Leaves ", "Back at ", "Ends at "}) if (name.startsWith(w)) name = name.substring(w.length());
            Ship.Port p = port(ports, name);
            if (p == null && f.length > 2) p = port(ports, f[2]);  // "Jamaica", then "Ocho Rios".
            if (p == null) continue;
            Stop t = new Stop();
            t.ship = g.of; t.port = p.code; t.day = day;
            String when = f.length > 1 ? f[1] : "";
            int to = when.indexOf(" to ");
            if (to > 0) {
                boolean night = when.endsWith(" next day");
                t.comes = clock(when.substring(0, to));
                t.goes = clock(when.substring(to + 4, when.length() - (night ? 9 : 0)));
                if (t.comes == t.goes) t.comes = t.goes = -1;  // Two times that say nothing.
                else if (t.goes >= 0 && (night || t.goes < t.comes)) t.goes += 1440;
            }
            else if (when.startsWith("docks ")) t.comes = clock(when.substring(6, Math.max(6, when.indexOf(','))));
            else if (when.startsWith("sails ")) t.goes = clock(when.substring(6, Math.max(6, when.indexOf(','))));
            Stop o = all.isEmpty() ? null : all.get(all.size() - 1);
            if (o != null && o.port.equals(t.port) && o.day == t.day) { fill(o, t); continue; }  // One cruise ends and the next begins.
            if (o != null && o.port.equals(t.port) && t.day == o.day + 1 + o.nights && o.goes == 1440 * (o.nights + 1) && t.comes <= 1 && t.goes >= 0) {  // Over night.
                o.nights++;
                o.goes = t.goes + 1440 * o.nights;
                continue;
            }
            all.add(t);
        }
        for (Stop t : all) if (!odd(t, all)) out.add(t);
        return out;
    }

    /** Schiffsradar24 has the cruise that a German ship is on, by its line: a list, in each row the port, "an" and "ab", each with data-lokal="2026-12-29 07:00". AIDAmar's page has another list: data-von and data-bis with the days, then "an 08:00, ab 07:00 (01.01.)". */
    private static List<Stop> radar(Page g, String page) {
        if (!page.contains("schiffsradar24")) return null;
        List<Stop> all = new ArrayList<>(), out = new ArrayList<>();
        int at = page.indexOf("<ol class=\"sr24b-route\"");
        boolean days = at < 0;
        if (days) at = page.indexOf("<ol class=\"sr24rk-verlauf\"");
        int until = at < 0 ? -1 : page.indexOf("</ol>", at);
        if (until < 0) return at < 0 ? out : null;  // Some ships have none.
        Map<String, Ship.Port> ports = ports();
        while ((at = page.indexOf("<li", at)) >= 0 && at < until) {
            int end = Math.min(until, page.indexOf("</li>", at) < 0 ? until : page.indexOf("</li>", at));
            String row = page.substring(at, end);
            at = end;
            List<String> name = days ? Boards.cells(row, "<span class=\"sr24rk-v-ort\"", "</span>") : Boards.cells(row, "<b>", "</b>");
            Ship.Port p = name.isEmpty() ? null : german(ports, name.get(0));
            if (p == null) continue;
            Stop t = new Stop();
            t.ship = g.of; t.port = p.code;
            if (days) {
                int from = row.indexOf("data-von=\""), to = row.indexOf("data-bis=\""), times = row.indexOf("</span>", row.indexOf("sr24rk-v-ort"));
                if (from < 0 || to < 0 || times < 0 || Math.max(from, to) + 20 > row.length()) continue;
                t.day = day(row.substring(from + 10, from + 20));
                int nights = day(row.substring(to + 10, to + 20)) - t.day;
                t.comes = after(row, " an ", times);
                t.goes = after(row, " ab ", times);
                if (nights < 0 || nights > 4) t.goes = -1; else if (t.goes >= 0) t.goes += nights * 1440;
            }
            else for (int a = 0; (a = row.indexOf("data-lokal=\"", a)) >= 0; ) {
                a += 12;
                if (a + 16 > row.length()) break;
                int day = day(row.substring(a, a + 10)), clock = clock(row.substring(a + 11, a + 16));
                if (day == 0 || clock < 0) continue;
                boolean goes = row.lastIndexOf("ab ", a) > row.lastIndexOf("an ", a);
                if (t.day == 0) t.day = day;
                if (!goes) t.comes = clock; else if (day >= t.day && day < t.day + 5) t.goes = clock + (day - t.day) * 1440;
            }
            if (t.day > 0) all.add(t);
        }
        for (Stop t : all) if (!odd(t, all)) out.add(t);
        return all.isEmpty() ? null : out;
    }

    /** The time after that word, or -1. */
    private static int after(String row, String word, int from) { int a = row.indexOf(word, from) + word.length(); return a < word.length() || a + 5 > row.length() ? -1 : clock(row.substring(a, a + 5)); }

    /** "Palma (Mallorca)", "Santa Cruz (Teneriffa)", "Lissabon": what is in brackets tells ports of one name apart. */
    private static Ship.Port german(Map<String, Ship.Port> ports, String name) {
        for (String[] w : GERMAN) if (name.equals(w[0]) && Ship.port(w[1]) != null) return Ship.port(w[1]);
        int a = name.indexOf('('), b = name.indexOf(')');
        String town = a < 0 ? name : name.substring(0, a).trim(), land = a < 0 || b < a ? "" : name.substring(a + 1, b);
        for (String[] w : GERMAN) { if (town.equals(w[0])) town = w[1]; if (land.equals(w[0])) land = w[1]; }
        if (land.isEmpty()) return port(ports, town);
        Ship.Port p = ports.get(letters(town + land));
        return p != null ? p : port(ports, town + ", " + land);
    }

    private static final String[][] GERMAN = {{"Santa Cruz (La Palma)", "ESSPC"}, {"Palma de Mallorca", "ESPMI"}, {"Las Palmas de Gran Canaria", "ESLPA"}, {"Isla Catalina", "DOCAT"}, {"Pir\u00e4us (Athen)", "GRPIR"}, {"Pir\u00e4us", "GRPIR"}, {"Uturoa", "PFRFP"}, {"Lissabon", "Lisbon"}, {"Kopenhagen", "Copenhagen"}, {"Singapur", "Singapore"}, {"A Coru\u00f1a", "La Coruna"}, {"Osterinsel", "Easter Island"}, {"G\u00f6teborg", "Gothenburg"}, {"Neapel", "Naples"}, {"Genua", "Genoa"}, {"Venedig", "Venice"},
            {"Korfu", "Corfu"}, {"Rhodos", "Rhodes"}, {"Danzig", "Gdansk"}, {"Br\u00fcgge", "Zeebrugge"}, {"Teneriffa", "Tenerife"}, {"Jamaika", "Jamaica"}, {"Reykjav\u00edk", "Reykjavik"},
            {"Ibiza-Stadt", "Ibiza"}, {"Kapstadt", "Cape Town"}, {"Hongkong", "Hong Kong"}, {"Antwerpen", "Antwerp"}, {"Travem\u00fcnde", "Travemunde"}, {"Warnem\u00fcnde", "Warnemunde"}};

    /** Too far from the calls before and after it for a ship: a port of the same name somewhere else. At an end of the trip, too far from most. */
    private static boolean odd(Stop t, List<Stop> trip) {
        Stop before = null, after = null;
        int no = 0, of = 0;
        for (Stop o : trip) if (o.day != t.day) {
            if (o.day < t.day) before = o; else if (after == null) after = o;
            of++;
            if (far(t, o)) no++;
        }
        return before != null && after != null ? far(t, before) && far(t, after) : no * 2 > of;
    }

    private static boolean far(Stop t, Stop o) {
        if (t.port.startsWith(SIGHT) || o.port.startsWith(SIGHT)) return false;
        Ship.Port p = Ship.port(t.port), q = Ship.port(o.port);
        return p == null || q == null || Geo.km(p.lat, p.lon, q.lat, q.lon) > FAST * 24 * (Math.abs(o.day - t.day) + 0.5);
    }

    /** Ports by all their names, letters only. One that two ports share says nothing. */
    static Map<String, Ship.Port> ports() {
        Map<String, Ship.Port> m = new HashMap<>();
        for (Ship.Port p : Ship.ports) for (int i = -1; i < p.also.length; i++) {
            String w = letters(i < 0 ? p.name : p.also[i]);
            if (w.length() < 3) continue;
            if (m.containsKey(w) && m.get(w) != p) m.put(w, null); else m.put(w, p);
        }
        for (String[] o : OTHER) { Ship.Port p = m.get(o[1]); if (p != null && m.get(o[0]) == null) m.put(o[0], p); }
        return m;
    }

    /** What CruiseTimetables.com calls some ports, and one of the names that the livery file has for them. */
    private static final String[][] OTHER = {{"IRAKLION", "HERAKLION"}, {"CORK", "COBH"}, {"PORTMAHON", "MAHON"}, {"STBARTHELEMY", "STBARTS"}, {"CHEJU", "JEJU"}, {"KLANG", "PORTKLANG"}, {"VILA", "PORTVILA"}, {"PORTDENARAU", "DENARAU"},
            {"ISAFJORD", "ISAFJORDUR"}, {"STCRUZDELAPALMA", "LAPALMA"}, {"PORTSTANLEY", "STANLEY"}, {"PUERTOCALDERA", "CALDERA"}, {"STJOHNUSVIRGINISLANDS", "CRUZBAY"}, {"PORTO", "LEIXOES"}, {"KOTAKINABULU", "KOTAKINABALU"},
            {"PORTMIAMI", "MIAMI"}, {"PORTOFGALVESTON", "GALVESTON"}, {"PORTOFSEATTLE", "SEATTLE"}, {"PORTTAMPABAY", "TAMPA"},  // The last four: Cruise Port Live.
            {"SANTACATALINAISLAND", "AVALON"}};  // Crew Center.

    /** "Puerto Plata/Amber Cove, Dominican Republic", "New York (Manhattan), New York", "Puerto del Rosario, Fuerteventura". */
    static Ship.Port port(Map<String, Ship.Port> ports, String name) {
        int comma = name.indexOf(',');
        String town = comma < 0 ? name : name.substring(0, comma);
        Ship.Port p = ports.get(letters(name));
        if (p == null) p = ports.get(letters(town));
        if (p == null) for (String s : town.split("[/()]")) if (p == null) p = ports.get(letters(s));
        Ship.Port land = comma < 0 ? null : ports.get(letters(name.substring(comma + 1)));
        return p == null || land != null && Geo.km(p.lat, p.lon, land.lat, land.lon) > 500 ? land : p;  // "St Johns, Antigua" isn't the one in Newfoundland.
    }

    /** As the ports are named: "St. Johns" is "ST JOHNS". */
    private static String letters(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) > 127) { s = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD); break; }  // "Roat\u00e1n" as Roatan.
        for (int i = 0; i < s.length(); i++) { char c = Character.toUpperCase(s.charAt(i)); if (c >= 'A' && c <= 'Z') b.append(c); }
        return b.toString();
    }

    private static Map<String, String> ships() {
        Map<String, String> m = new HashMap<>();
        for (Ship s : Ship.all) { String n = Boards.plain(s.name); m.put(n, n); m.put(Boards.plain(theirs(n)), n); }
        return m;
    }

    private static String known(Map<String, String> ships, String name) {
        String n = Boards.plain(name);
        return ships.get(n.startsWith("NCL") ? "NORWEGIAN" + n.substring(3) : n.startsWith("REGENT") ? "SEVENSEAS" + n.substring(6) : n);
    }

    /** What both sites call a ship, in small letters: the same, but for Oceania's. */
    private static String theirs(String ship) {
        for (String o : new String[] {"VISTA", "ALLURA", "MARINA", "RIVIERA", "INSIGNIA", "REGATTA", "NAUTICA", "SIRENA"}) if (o.equals(ship)) return "oceania" + ship.toLowerCase(Locale.US);
        return ship.toLowerCase(Locale.US);
    }

    // ------------------------------------------------------------ days and times

    private static int month(int day) {
        GregorianCalendar g = new GregorianCalendar(TimeZone.getTimeZone("UTC"), Locale.US);
        g.setTimeInMillis(day * DAY);
        return g.get(GregorianCalendar.YEAR) * 12 + g.get(GregorianCalendar.MONTH);
    }

    private static int day(int y, int m, int d) {
        if (y < 2026 || y > 2100 || m < 1 || m > 12 || d < 1 || d > 31) return 0;
        GregorianCalendar g = new GregorianCalendar(TimeZone.getTimeZone("UTC"), Locale.US);
        g.clear();
        g.set(y, m - 1, d);
        return (int) (g.getTimeInMillis() / DAY);
    }

    /** "2027-01-31", or 0. */
    private static int day(String s) { return s.length() == 10 && s.charAt(4) == '-' && s.charAt(7) == '-' ? day(number(s.substring(0, 4)), number(s.substring(5, 7)), number(s.substring(8))) : 0; }

    /** "Jan", "31". */
    private static int day(String m, String d, int y) { int i = m.length() == 3 ? MONTHS.indexOf(m) : -1; return i < 0 || i % 3 != 0 ? 0 : day(y, i / 3 + 1, number(d)); }

    private static int number(String s) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) { char c = s.charAt(i); if (c < '0' || c > '9' || i > 5) return -1; n = n * 10 + c - '0'; }
        return s.isEmpty() ? -1 : n;
    }

    /** "17:30", "7:30am", "6pm", "noon" in minutes, else -1. */
    static int clock(String s) {
        s = s.trim().toLowerCase(Locale.US);
        if (s.equals("noon")) return 720;
        if (s.equals("midnight")) return 1439;
        boolean pm = s.endsWith("pm"), am = s.endsWith("am");
        if (pm || am) s = s.substring(0, s.length() - 2).trim();
        int c = s.indexOf(':'), h = number(c < 0 ? s : s.substring(0, c)), m = c < 0 ? 0 : number(s.substring(c + 1));
        if (h < 0 || m < 0 || m > 59 || h > (pm || am ? 12 : 23) || c < 0 && !pm && !am) return -1;
        return (pm || am ? h % 12 + (pm ? 12 : 0) : h) * 60 + m;
    }

    // ------------------------------------------------------------ over a restart

    /** A copy of everything, for text(). */
    static Object[] keep() {
        List<Stop> l = new ArrayList<>();
        for (List<Stop> x : all.values()) l.addAll(x);
        return new Object[] {l, new HashMap<>(tried), listed, ranAt, until.clone(), times.clone()};
    }

    /** That, to be kept in a file. Any thread. */
    @SuppressWarnings("unchecked")
    static String text(Object[] kept) {
        StringBuilder b = new StringBuilder("1\nR\t").append(kept[3]);
        for (int i = 0; i < COUNT; i++) b.append("\nU\t").append(i).append('\t').append(((long[]) kept[4])[i]).append('\t').append(((int[]) kept[5])[i]);
        for (Map.Entry<String, String> e : ((Map<String, String>) kept[2]).entrySet()) b.append("\nL\t").append(e.getKey()).append('\t').append(e.getValue());
        for (Map.Entry<String, Long> e : ((Map<String, Long>) kept[1]).entrySet()) b.append("\nP\t").append(e.getKey()).append('\t').append(e.getValue());
        String ship = "";
        for (Stop t : (List<Stop>) kept[0]) {  // They are in the order of ships.
            if (!t.ship.equals(ship)) b.append("\nS\t").append(ship = t.ship);
            b.append('\t').append(t.source).append(' ').append(t.month).append(' ').append(t.port).append(' ').append(t.day).append(' ').append(t.comes).append(' ').append(t.goes);
        }
        return b.toString();
    }

    /** What text() gave, for open(). Null when it makes no sense. Any thread. */
    static Object[] parse(String kept) {
        if (!kept.startsWith("1\n")) return null;
        Map<String, List<Stop>> out = new HashMap<>();
        Map<String, Long> at = new HashMap<>();
        Map<String, String> list = new HashMap<>();
        long ran = 0;
        long[] shut = new long[COUNT];
        int[] often = new int[COUNT];
        Map<String, String> same = new HashMap<>();  // One copy of each name.
        try {
            for (String l : kept.split("\n")) {
                String[] f = l.split("\t", -1);
                if (f[0].equals("P")) at.put(f[1], Long.parseLong(f[2]));
                if (f[0].equals("R")) ran = Long.parseLong(f[1]);
                if (f[0].equals("U")) { int i = Integer.parseInt(f[1]); shut[i] = Long.parseLong(f[2]); often[i] = Math.max(0, Math.min(5, Integer.parseInt(f[3]))); }
                if (f[0].equals("L")) list.put(f[1], f[2]);
                if (!f[0].equals("S")) continue;
                List<Stop> its = new ArrayList<>();
                for (int i = 2; i < f.length; i++) {
                    String[] w = f[i].split(" ");
                    Stop t = new Stop();
                    t.ship = f[1];
                    t.source = Integer.parseInt(w[0]); t.month = Integer.parseInt(w[1]);
                    if (!same.containsKey(w[2])) same.put(w[2], w[2]);
                    t.port = same.get(w[2]);
                    t.day = Integer.parseInt(w[3]); t.comes = Integer.parseInt(w[4]); t.goes = Integer.parseInt(w[5]);
                    if (t.source < 0 || t.source >= COUNT) return null;
                    its.add(t);
                }
                out.put(f[1], its);
            }
        } catch (RuntimeException e) { return null; }
        return new Object[] {out, at, list, ran, shut, often};
    }

    /** Without effect once a page was read. */
    @SuppressWarnings("unchecked")
    static void open(Object[] had) {
        if (had == null || !tried.isEmpty()) return;
        all = (Map<String, List<Stop>>) had[0];
        tried.putAll((Map<String, Long>) had[1]);
        listed = (Map<String, String>) had[2];
        ranAt = (Long) had[3];
        System.arraycopy((long[]) had[4], 0, until, 0, COUNT);
        System.arraycopy((int[]) had[5], 0, times, 0, COUNT);
        made.clear();
        version++;
    }

    /** For tests. */
    static void forget() {
        all = new HashMap<>();
        made.clear(); tried.clear();
        harbors = null; file = null;
        listed = new HashMap<>();
        ranAt = 0;
        done = false;
        for (int i = 0; i < COUNT; i++) { next[i] = rest[i] = until[i] = times[i] = 0; on[i] = true; }
    }

    private Plans() {}
}
