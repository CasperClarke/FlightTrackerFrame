package com.flightframe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * When a ship is due where, from the calendars that ports publish: lines Q calls of the livery file, which tools/liveries/ship_calls.py
 * explains. Few ports have a calendar, so a week can have holes. What is heard of a ship always goes before what is written here.
 */
final class Calls {
    static final long DAY = 24 * Ship.HOUR;
    private static final int MANY = 8;
    private static final double FAST = 50, NEAR = 30;  // In km/h, more than a cruise ship makes from port to port; and in km.

    static final class Call {
        final Ship.Port port;
        final boolean likely;        // Only from the calendar of the port before or after, or because it has been coming there every week or two.
        final int day;               // Since 1970, on the port's clock.
        final long arrives, leaves;  // 0 when not known.
        final int zone;              // How far that clock is from UTC, in milliseconds.

        Call(Ship.Port port, boolean likely, int day, long arrives, long leaves, int zone) { this.port = port; this.likely = likely; this.day = day; this.arrives = arrives; this.leaves = leaves; this.zone = zone; }

        /** The port's clock. The calendar goes before the map, should they disagree. */
        Times.Zone clock() {
            Times.Zone z = Times.at(port.lat, port.lon);
            return z != null && z.offset(begins()) == zone ? z : new Times.Zone(new long[] {0}, new int[] {zone / 60000}, new String[] {Times.plain(zone / 60000)});
        }
        /** The latest it can still be there, for one without times the end of that day. */
        long over() { return leaves > 0 ? leaves : (day + 1) * DAY - zone; }
        /** The latest it comes in. Ships come in the morning, so without a time that is early in the afternoon. */
        long latest() { return arrives > 0 ? arrives + 2 * Ship.HOUR : likely ? begins() + 14 * Ship.HOUR : over(); }
        long begins() { return arrives > 0 ? arrives : day * DAY - zone; }
        /** Whether a ship that lies in that port now is there for this call. */
        boolean at(Ship.Port in, long now) { return port == in && begins() - DAY / 2 <= now && now < over() + DAY / 2; }
        int lastDay() { return leaves > 0 ? Math.max(day, (int) Math.floor((leaves + zone) / (double) DAY)) : day; }
    }

    private static final Map<Long, List<Call>> read = new HashMap<>(), filed = new HashMap<>();  // filed: what the livery file alone says. Reading it takes far longer than all the rest, and it is the same after every new page of a board or plan.
    private static final Map<String, Long> until = new HashMap<>();  // By port: until when its calendar has every ship.
    private static Object from, harbors;
    private static int boards, plans;

    /** All of a ship's, in their order. Main thread. */
    static List<Call> of(Ship s) {
        if (from != Tables.mark() || harbors != Ship.ports) {
            filed.clear(); until.clear();
            for (String[] f : Tables.of("calls")) try { filed.put(Long.parseLong(f[0]), read(f[1], f[2])); } catch (NumberFormatException e) { }
            for (String[] f : Tables.of("listed")) try { until.put(f[0], first(f[1]) * DAY); } catch (RuntimeException e) { }
        }
        if (from != Tables.mark() || harbors != Ship.ports || boards != Boards.version || plans != Plans.version) { read.clear(); from = Tables.mark(); harbors = Ship.ports; boards = Boards.version; plans = Plans.version; }
        List<Call> l = read.get(s.ids[0]);
        if (l == null) {
            l = filed.get(s.ids[0]);
            if (l == null) l = Collections.emptyList();
            l = planned(s, posted(s, l));
            read.put(s.ids[0], l);
        }
        return l;
    }

    /** The same with what the pilots' boards say: they know better than a calendar that was made months ago. */
    private static List<Call> posted(Ship s, List<Call> had) {
        List<Call> out = new ArrayList<>();
        List<Boards.Visit> all = Boards.of(s);
        for (Call c : had) {
            long comes = c.arrives > 0 ? c.arrives : c.begins() + 7 * Ship.HOUR;
            boolean stays = !Boards.absent(s, c.port, comes) && !Boards.off(s, c.port, comes);
            for (Boards.Visit v : all) if (v.port == c.port && c.begins() < Math.max(v.comes, v.goes) + 14 * Ship.HOUR && c.over() > (v.comes > 0 ? v.comes : v.goes) - 14 * Ship.HOUR) stays = false;
            if (stays) out.add(c);
        }
        for (Boards.Visit v : all) {
            if (v.port == null) continue;
            Times.Zone z = v.port.zone();
            long begins = v.comes > 0 ? v.comes : v.goes - 10 * Ship.HOUR;
            int zone = z == null ? 0 : z.offset(begins);
            // One that is still there leaves later than was planned, one that isn't left before.
            long goes = v.goes == 0 ? 0 : v.state == Boards.IN ? Math.max(v.goes, v.read + Ship.HOUR / 2) : v.state == Boards.GONE ? Math.min(v.goes, v.read) : v.goes;
            out.add(new Call(v.port, false, (int) Math.floor((begins + zone) / (double) DAY), v.comes, goes, zone));
        }
        Collections.sort(out, (a, b) -> Long.compare(a.begins(), b.begins()));
        return out;
    }

    /**
     * The same with the plans of web sites, which fill the days that neither a port's own calendar nor a board has. They go before a call that is
     * only thought likely because of other weeks or the port next to it.
     */
    private static List<Call> planned(Ship s, List<Call> had) {
        List<Call> plan = Plans.of(s);
        if (plan.isEmpty()) return had;
        List<Call> out = new ArrayList<>(), more = new ArrayList<>();
        for (Call c : had) if (!c.likely) out.add(c);
        for (Call p : plan) {
            long comes = p.arrives > 0 ? p.arrives : p.begins() + 7 * Ship.HOUR;
            boolean free = !Boards.absent(s, p.port, comes) && !Boards.off(s, p.port, comes) && !(full(p.port, comes) && !Tables.of("calls").isEmpty());
            for (Call c : out) if (c.port == p.port ? p.begins() < c.over() + 14 * Ship.HOUR && p.over() > c.begins() - 14 * Ship.HOUR : p.day <= c.lastDay() && p.lastDay() >= c.day && !(c.leaves > 0 && c.leaves < comes || p.leaves > 0 && p.leaves < c.begins())) free = false;
            if (free) more.add(p);
        }
        int[] whole = Plans.whole(s);
        for (Call c : had) if (c.likely) {
            boolean stays = whole == null || c.lastDay() < whole[0] || c.day > whole[1];
            for (Call p : more) if (p.day <= c.lastDay() && p.lastDay() >= c.day) stays = false;
            if (stays) out.add(c);
        }
        out.addAll(more);
        Collections.sort(out, (a, b) -> Long.compare(a.begins(), b.begins()));
        return out;
    }

    /** Whether that port's calendar has every ship then. */
    private static boolean full(Ship.Port p, long then) {
        Long end = until.get(p.code);
        return end != null && then < end;
    }

    /** "20261230", "BSNAS 4 0830 1800 -5;~KNBAS 7 - - -4;...". A call that makes no sense, or in a port the file doesn't have, is left out. */
    static List<Call> read(String first, String all) {
        List<Call> out = new ArrayList<>();
        int start = first(first);
        for (String c : all.split(";")) try {
            String[] f = c.split(" ");
            boolean likely = f[0].startsWith("~");
            Ship.Port p = Ship.port(likely ? f[0].substring(1) : f[0]);
            int day = start + Integer.parseInt(f[1]), zone = (int) (Tables.number(f[4], -12, 14) * Ship.HOUR);
            if (p != null) out.add(new Call(p, likely, day, time(f[2], day, zone), time(f[3], day, zone), zone));
        } catch (RuntimeException e) { }
        return out;
    }

    private static final int[] BEFORE = {0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334};  // Days of the year before each month.

    /** That day since 1970. Throws when it is none. */
    static int first(String s) {
        // Without a pattern and a calendar: thousands of lines of the livery file begin with a day, and the map stands still meanwhile.
        boolean good = s.length() == 8 && s.startsWith("20");
        for (int i = 2; good && i < 8; i++) good = s.charAt(i) >= '0' && s.charAt(i) <= '9';
        if (!good) throw new IllegalArgumentException(s);
        int all = Integer.parseInt(s), month = all / 100 % 100 - 1 + 12 * (all / 10000), year = month / 12;
        month %= 12;
        int leap = year % 4 == 0 && (year % 100 != 0 || year % 400 == 0) && month > 1 ? 1 : 0, before = year - 1;
        return before * 365 + before / 4 - before / 100 + before / 400 - 719162 + BEFORE[month] + leap + all % 100 - 1;
    }

    private static long time(String s, int day, int zone) {
        if (s.equals("-")) return 0;
        long t = (Integer.parseInt(s.substring(0, 2)) * 60 + Integer.parseInt(s.substring(2, 4))) * 60000L;
        return (day + (s.length() > 5 ? Integer.parseInt(s.substring(5)) : 0)) * DAY + t - zone;
    }

    /** Whether what was last heard of the ship leaves room for this call. */
    static boolean fits(Ship s, Call c) {
        if (s.at == 0) return true;
        if (c.over() > s.heard && !both(s, c)) return false;
        // Only thought to be coming, to the port that it has just left.
        if (c.likely && s.in == null && c.port == s.from && c.over() > s.leftAt && c.begins() < s.leftAt + DAY * 3 / 2) return s.told == c.port;
        if (c.likely && c.port == s.in && c.begins() > s.heard && c.begins() < s.heard + DAY * 3 / 2) return false;  // Not two days in a row.
        double km = Geo.km(s.lat, s.lon, c.port.lat, c.port.lon);
        if (km < NEAR) return true;
        if (c.over() <= s.at) return true;  // Over by then: nothing says that it wasn't there.
        return km / FAST * Ship.HOUR <= c.over() - s.at && !(c.arrives > 0 && s.at > c.arrives + 2 * Ship.HOUR);
    }

    /** Whether it can make that call and also be where it said last that it goes, before or after. */
    private static boolean both(Ship s, Call c) {
        if (s.told == null || s.told == c.port || s.toldDue - s.heard > 10 * DAY) return true;
        long sails = (long) (Geo.km(s.told.lat, s.told.lon, c.port.lat, c.port.lon) / (c.likely ? 37 : FAST) * Ship.HOUR);
        long gone = c.leaves > 0 ? c.leaves : (c.arrives > 0 ? c.arrives : c.begins() + 5 * Ship.HOUR) + (c.likely ? 6 : 3) * Ship.HOUR;
        return gone + sails <= s.toldDue + 2 * Ship.HOUR || s.toldDue + 4 * Ship.HOUR + sails <= c.latest();
    }

    /** When a ship that lies in that port is to leave it: what a board says goes first, then its schedule. Null when neither has a time. */
    static final class Leaving {
        final long at;
        final boolean likely;
        Leaving(long at, boolean likely) { this.at = at; this.likely = likely; }
    }

    static Leaving leaving(Ship s, Ship.Port in, long now) {
        // As planned. In of() a ship that is still there after that leaves half an hour from now, again and again.
        for (Boards.Visit v : Boards.of(s)) if (v.port == in && v.state == Boards.IN && v.goes > 0 && v.comes < now && now < v.goes + DAY / 2) return new Leaving(v.goes, false);
        Call on = null;
        for (Call c : of(s)) if (c.at(in, now) && c.leaves > 0 && (on == null || !c.likely || on.likely)) on = c;
        return on == null ? null : new Leaving(on.leaves, on.likely);
    }

    /** The next port that the ship can be on its way to, or null. Only a day and a half ahead: there may be a stop between that no calendar has. */
    static Call next(Ship s) {
        Call here = here(s);
        for (Call c : of(s)) {
            if (c.over() <= s.at || c.arrives > 0 && c.arrives <= s.at || c == here || c.port == s.in) continue;
            if (c.likely && !fits(s, c)) continue;
            if (!fits(s, c) || c.begins() - (here != null && here.leaves > 0 ? here.leaves : s.at) > DAY * 3 / 2) return null;
            if (s.in == null && s.speed >= 1.5 && s.course >= 0 && Geo.km(s.lat, s.lon, c.port.lat, c.port.lon) > 100
                    && Math.abs(Sea.turn(s.course, (float) Geo.bearing(s.lat, s.lon, c.port.lat, c.port.lon))) > 100) return null;  // Going somewhere else.
            return c;
        }
        return null;
    }

    /**
     * The one after a call that it leaves at that time, however many days are between, when its schedule looks complete: so many calls have
     * no hole that a habit should fill. Null when it doesn't, or comes back to the same port, so that one must be missing.
     */
    static Call then(Ship s, long leaves) {
        Call on = null, next = null;
        int n = 0;
        for (Call c : of(s)) {
            if (c.likely) continue;
            if (Math.abs(c.begins() - leaves) < 10 * DAY) n++;
            if (c.port == s.in && c.begins() < leaves && leaves < c.over() + 6 * Ship.HOUR) on = c;
            else if (on != null && next == null && c.begins() > leaves) next = c;
        }
        return next == null || n < MANY || next.port == s.in || next.begins() - leaves > 9 * DAY || !fits(s, next) ? null : next;
    }

    /** The first call after it left the port it is in, when that begins before then, or null. */
    static Call before(Ship s, long then) {
        for (Call c : of(s)) if (c.begins() > s.sails && c.port != s.in && (!c.likely || fits(s, c))) return c.begins() < then && fits(s, c) ? c : null;
        return null;
    }

    /** The first call that a port's calendar has for it in the next so many days, after it left the port it is in, or null. */
    static Call coming(Ship s, int days) {
        for (Call c : of(s)) if (!c.likely && c.port != s.in && c.latest() > Math.max(s.at, s.sails) && c.begins() < Math.max(s.at, s.sails) + days * DAY) return fits(s, c) ? c : null;
        return null;
    }

    /** Whether a calendar that has every ship says that it doesn't come there about then. */
    static boolean absent(Ship s, Ship.Port p, long then) {
        if (Boards.absent(s, p, then)) return true;
        if (!full(p, then) || Tables.of("calls").isEmpty()) return false;
        for (Call c : of(s)) if (c.port == p && Math.abs(c.begins() + 7 * Ship.HOUR - then) < 30 * Ship.HOUR) return false;
        return true;
    }

    /** When it comes into that port, if it is thought to be there at "then" otherwise: on the day of its next call there. In the morning, like most. */
    static long day(Ship s, Ship.Port p, long then) {
        for (Call c : of(s)) {
            long comes = c.arrives > 0 ? c.arrives : c.begins() + 7 * Ship.HOUR;
            if (c.port != p || c.begins() < s.sails || comes < then - 30 * Ship.HOUR || !fits(s, c)) continue;
            // Days later only where every ship is listed. Elsewhere it may well call there twice, and the first one is missing.
            return comes - then < (full(p, then) ? 8 * DAY : DAY * 3 / 2) ? comes : then;
        }
        return then;
    }

    /** The port it left last by its calendar, not long before it was last heard, or null. */
    static Call last(Ship s) {
        Call best = null;
        for (Call c : of(s)) {
            if (c.likely || c.leaves == 0 || c.port == s.in || c.leaves > s.at || s.at - c.leaves > DAY * 3 / 2) continue;
            if (Geo.km(s.lat, s.lon, c.port.lat, c.port.lon) / FAST * Ship.HOUR <= s.at - c.leaves + Ship.HOUR) best = c;
        }
        return best;
    }

    /** The call it is on, lying in that port, or null. */
    static Call here(Ship s) {
        if (s.in != null) for (Call c : of(s)) if (c.port == s.in && c.begins() - 6 * Ship.HOUR <= s.at && s.at < c.over() + 6 * Ship.HOUR) return c;
        return null;
    }

    /** When the calendar has it reach that port, soon after its last report, or 0. */
    static long due(Ship s, Ship.Port p) {
        for (Call c : of(s)) {
            long comes = c.arrives > 0 ? c.arrives : c.begins() + 7 * Ship.HOUR;
            if (c.port == p && comes > s.at && comes - s.at < 5 * DAY) return fits(s, c) ? comes : 0;
        }
        return 0;
    }

    /** From the first of these days on, so many: those that can still be true. */
    static List<Call> between(Ship s, int first, int days) {
        List<Call> out = new ArrayList<>();
        for (Call c : of(s)) if (c.lastDay() >= first && c.day < first + days && fits(s, c)) out.add(c);
        return out;
    }

    private Calls() {}
}
