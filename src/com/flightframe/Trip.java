package com.flightframe;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/** One flight on one day that somebody looked up, such as AA123 tomorrow. Unlike a watched tail it goes away when it is over. */
final class Trip {
    private static final long HOUR = 3600000, DAY = 24 * HOUR;

    final String number;       // As on the ticket: AA123.
    final List<String> calls;  // What it may call itself on the radio, the likeliest first.
    final long day;            // The chosen day: midnight where the frame is.
    final long from, until;    // When it may take off.
    boolean picked;            // Chosen while in the air: that aircraft, whatever its takeoff.
    String start = "", end = "";  // The airports it usually flies between, or "".

    // What has been seen of it so far. Clock times in milliseconds, 0 for not yet.
    String call = "", reg = "";
    long first, seen, landed;
    private String not = "";  // An aircraft that is flying an earlier day's flight.
    private long notAt;

    Trip(String number, List<String> calls, long day, long from, long until) {
        this.number = number; this.calls = new ArrayList<>(calls); this.day = day; this.from = from; this.until = until;
    }

    /** The one in the air right now. */
    static Trip now(String number, Plane p, long now) {
        Trip t = new Trip(number, Arrays.asList(p.callsign), midnight(now), now - HOUR, now + HOUR);
        t.picked = true;
        t.call = p.callsign;
        t.reg = p.reg;
        return t;
    }

    /**
     * On a chosen day. lastLeft: when that number last took off, or 0. startLon: of the airport it leaves from, or NaN.
     * The day is the one at that airport, whose clock its longitude gives closely enough.
     */
    static Trip on(String number, List<String> calls, long day, long lastLeft, double startLon) {
        long begins = Double.isNaN(startLon) ? day : utcDay(day) - Math.round(startLon / 15) * HOUR;
        // Usually it leaves at about the same time every day. Yesterday's, still on its way, isn't it.
        if (lastLeft > 0) {
            long due = begins + ((lastLeft - begins) % DAY + DAY) % DAY;
            return new Trip(number, calls, day, due - 4 * HOUR, due + 16 * HOUR);
        }
        return new Trip(number, calls, day, begins - HOUR, begins + 30 * HOUR);
    }

    /** Whether an aircraft with its number can be this flight now. */
    boolean open(long now) {
        if (now < from) return false;
        return now <= until || first > 0 && landed == 0 && now - seen < 12 * HOUR;
    }

    /** The callsigns to look for now. */
    List<String> asks() { return call.isEmpty() ? calls : Arrays.asList(call); }

    /** Whether it left before the chosen day, and so is an earlier flight with the same number. */
    boolean early(double tookOff) { return !picked && tookOff > 0 && tookOff * 1000 < from - 2 * HOUR; }

    void sighted(Plane p, long now) {
        call = p.callsign;
        if (!p.reg.isEmpty()) reg = p.reg;
        if (p.airborne()) { if (first == 0) first = now; landed = 0; }
        if (first > 0) seen = now;
    }

    /** It wasn't this one after all. */
    void forget(String hex, long now) { call = reg = ""; first = seen = landed = 0; not = hex; notAt = now; }

    /** Whether this is the one that was found to be an earlier flight. It counts again once it has landed or been gone a while. */
    boolean ruledOut(Plane p, long now) {
        if (!p.hex.equals(not) || now - notAt > HOUR) return false;
        if (p.airborne()) notAt = now; else not = "";
        return true;
    }

    /** It goes off the list the day after. */
    boolean over(long now) {
        if (first == 0) return now > until + 12 * HOUR;
        long last = landed > 0 ? landed : seen;
        return now > Math.max(tomorrow(last), last + (landed > 0 ? 6 : 12) * HOUR);
    }

    /** What there is to say while it isn't in sight and hasn't landed. brief: for the narrow list on the map. */
    String state(long now, boolean brief, Route.Clock clock) {
        if (first > 0) return "Last seen " + clock.at(seen / 1000.0);
        if (now > until) return "Not seen";
        long today = midnight(now);
        if (day <= today) return brief ? "Not up yet" : "Today, not in the air yet";
        return day == tomorrow(now) ? "Tomorrow" : new java.text.SimpleDateFormat(day - today < 7 * DAY - HOUR && brief ? "EEEE" : "EEE, MMM d", java.util.Locale.getDefault()).format(new java.util.Date(day));
    }

    // ------------------------------------------------------------ days

    static long midnight(long t) { return plus(t, 0); }
    static long tomorrow(long t) { return plus(t, 1); }

    /** Midnight so many days on, where the frame is. */
    static long plus(long t, int days) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        c.add(Calendar.DATE, days);
        return c.getTimeInMillis();
    }

    /** The same date, begun in Greenwich. */
    private static long utcDay(long day) {
        Calendar here = Calendar.getInstance(), there = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        here.setTimeInMillis(day);
        there.clear();
        there.set(here.get(Calendar.YEAR), here.get(Calendar.MONTH), here.get(Calendar.DATE));
        return there.getTimeInMillis();
    }

    // ------------------------------------------------------------ kept over a restart

    String pack() {
        return number + "|" + join(calls) + "|" + day + "|" + from + "|" + until + "|" + (picked ? 1 : 0) + "|" + start + "|" + end + "|" + call + "|" + reg + "|" + first + "|" + seen + "|" + landed;
    }

    private static String join(List<String> words) {
        StringBuilder s = new StringBuilder();
        for (String w : words) s.append(s.length() == 0 ? "" : " ").append(w);
        return s.toString();
    }

    /** null when it can't be read. */
    static Trip unpack(String s) {
        String[] f = s.split("\\|", -1);
        if (f.length != 13) return null;
        try {
            Trip t = new Trip(f[0], Arrays.asList(f[1].split(" ")), Long.parseLong(f[2]), Long.parseLong(f[3]), Long.parseLong(f[4]));
            t.picked = f[5].equals("1");
            t.start = f[6]; t.end = f[7]; t.call = f[8]; t.reg = f[9];
            t.first = Long.parseLong(f[10]); t.seen = Long.parseLong(f[11]); t.landed = Long.parseLong(f[12]);
            return t;
        } catch (NumberFormatException e) { return null; }
    }
}
