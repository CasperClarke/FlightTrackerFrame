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
    long from, until;          // When it may take off.
    boolean picked;            // Chosen while in the air: that aircraft, whatever its takeoff.
    String start = "", end = "";  // The airports it usually flies between, or "".

    // What has been seen of it so far. Clock times in milliseconds, 0 for not yet.
    String call = "", reg = "";
    long first, seen, landed;
    private String not = "";  // An aircraft that is flying an earlier day's flight.
    private long notAt;
    private long up, upFix;    // The first of the reports at flying speed: when it was heard, and its fixAt.
    private static final int FLYING_KT = 60, PROOF_MS = 5000;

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
    static Trip on(String number, List<String> calls, long day, long lastLeft, double startLon) { return on(number, calls, day, lastLeft, startLon, true); }

    /** sure: false when the number is used for several flights a day, so that the last one's time says nothing. */
    static Trip on(String number, List<String> calls, long day, long lastLeft, double startLon, boolean sure) {
        long begins = Double.isNaN(startLon) ? day : utcDay(day) - Math.round(startLon / 15) * HOUR;
        // Usually it leaves at about the same time every day. Yesterday's, still on its way, isn't it.
        if (lastLeft > 0) {
            long due = begins + ((lastLeft - begins) % DAY + DAY) % DAY;
            return new Trip(number, calls, day, due - BEFORE, due - BEFORE + (sure ? TIMED : VAGUE));
        }
        return new Trip(number, calls, day, begins - HOUR, begins - HOUR + WHOLE);
    }

    // How long it may take off tells what is known about its time, so that nothing more has to be kept.
    private static final long BEFORE = 4 * HOUR, TIMED = 20 * HOUR, SURE = TIMED + 60000, VAGUE = SURE + 60000, WHOLE = 31 * HOUR, CLOSE = 45 * 60000;

    /** When it usually takes off, on its day, or 0 when that isn't known. */
    long leaves() { return !picked && until - from <= SURE ? from + BEFORE : 0; }

    /** Whether two days had about that time. One alone was within half an hour for only half of a sample of flights. */
    private boolean usual() { return until - from == SURE; }

    /** Its number was in the air again. Where that was at quite another time, no time is given any more. True when something changed. */
    boolean heard(long left) {
        if (picked || first > 0 || left <= 0) return false;
        if (until - from == WHOLE) {
            if (left >= from) return false;  // Perhaps this very flight.
            long due = from + HOUR + ((left - from - HOUR) % DAY + DAY) % DAY;
            from = due - BEFORE; until = from + TIMED;
            return true;
        }
        long was = leaves();
        if (was == 0 || left >= from) return false;
        long due = left + Math.round((was - left) / (double) DAY) * DAY;
        if (due == was) return false;
        if (Math.abs(due - was) <= CLOSE) { from = due - BEFORE; until = from + SURE; return true; }
        from = Math.min(due, was) - BEFORE;
        until = Math.max(due, was) - BEFORE + VAGUE;
        return true;
    }

    /** Whether an aircraft with its number can be this flight now. */
    boolean open(long now) {
        if (now < from) return false;
        // Just after a landing too: one odd report from the ground is taken back by the next.
        return now <= until || first > 0 && (landed == 0 ? now - seen < 12 * HOUR : now - landed < HOUR / 12);
    }

    /** The callsigns to look for now. */
    List<String> asks() { return call.isEmpty() ? calls : Arrays.asList(call); }

    /** Whether it left before the chosen day, and so is an earlier flight with the same number. */
    boolean early(double tookOff) { return !picked && tookOff > 0 && tookOff * 1000 < from - 2 * HOUR; }

    void sighted(Plane p, long now) {
        call = p.callsign;
        if (!p.reg.isEmpty()) reg = p.reg;
        if (p.airborne()) landed = 0;
        // One odd report at the gate isn't a takeoff, or the flight would count as landed after the next: two at flying speed are.
        if (!p.airborne() || !(p.speedKt > FLYING_KT)) up = 0;
        else if (up == 0) { up = now; upFix = p.fixAt; }
        else if (first == 0 && p.fixAt - upFix >= PROOF_MS) first = up;
        if (first > 0) seen = now;
    }

    /** It wasn't this one after all. */
    void forget(String hex, long now) { call = reg = ""; first = seen = landed = up = 0; not = hex; notAt = now; }

    /** Whether this is the one that was found to be an earlier flight. It counts again once it has landed or been gone a while. */
    boolean ruledOut(Plane p, long now) {
        if (!p.hex.equals(not) || now - notAt > HOUR) return false;
        if (p.airborne()) notAt = now; else not = "";
        return true;
    }

    /** When nobody saw it land, it goes off the list the day after. */
    boolean over(long now) {
        if (first == 0) return now > until + 12 * HOUR;
        long last = landed > 0 ? landed : seen;
        return now > Math.max(tomorrow(last), last + (landed > 0 ? 6 : 12) * HOUR);
    }

    /** What there is to say while it isn't in sight and hasn't landed. brief: for the narrow list on the map. */
    String state(long now, boolean brief, Route.Clock clock) { return state(now, brief, clock, null); }

    /** place: the clock where it leaves from, which is the one that clock writes; null for the frame's. */
    String state(long now, boolean brief, Route.Clock clock, Times.Zone place) {
        if (first > 0) return "Last seen " + clock.at(seen / 1000.0);
        if (now > until) return "Not seen";
        long today = midnight(now), due = leaves(), day = due == 0 ? this.day : place == null ? midnight(due) : plus(now, place.day(due) - Times.today(now));  // Midnight may be between that airport and here.
        String at = due == 0 || now > due + LATE ? "" : clock.at(Math.round(due / 300000.0) * 300);
        if (day <= today) return at.isEmpty() ? brief ? "Not up yet" : "Today, not in the air yet" : (usual() ? brief ? "Usually " : "Usually takes off " : brief ? "Last left " : "Last took off at ") + at;
        return on(now, today, day, brief) + (at.isEmpty() ? "" : brief ? " ~" + at : (usual() ? ", usually " : ", last left ") + at);
    }

    private static final long LATE = 30 * 60000;  // After that its usual time says nothing any more.

    private static String on(long now, long today, long day, boolean brief) {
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
