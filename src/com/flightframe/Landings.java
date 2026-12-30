package com.flightframe;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import java.io.IOException;
import java.net.URLEncoder;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.concurrent.Executor;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Where and when each watched tail last landed: seen by the frame itself, or from FreeFlightMap, which also knows
 * private aircraft but only goes back two days. What is known is kept, so it outlasts both that and a restart.
 * Main thread only.
 */
final class Landings {
    static final class Landing {
        String code = "";  // The airport, or "" when only the time it was last heard is known.
        long at;           // Clock time in milliseconds.
        long checked;      // Up to here FreeFlightMap has been asked about newer flights.
        boolean own;       // Seen by the frame itself, so the time is right.
        boolean guess;     // Only gone quiet: on the way there, or without an airport anywhere at all.
        Landing before;    // What was known until that guess, or null.
    }

    /** What FreeFlightMap says about one aircraft. */
    static final class Answer {
        long seen;         // When it was last heard, or 0.
        boolean read;      // Its flights were looked at too.
        boolean flying;    // The newest flight isn't over yet.
        long ended;        // When its last finished flight was over, or 0.
        String code = "";  // Where that was, or "" when it isn't known.
        String hex = "";
        List<FlightLog.Flight> all = new java.util.ArrayList<>();  // Every finished flight it lists.
    }

    private static final String BASE = "https://api.freeflightmap.com/v1/aircraft";
    private static final long MINUTE = 60000, SAME_MS = 30 * MINUTE, WINDOW_MS = 48 * 60 * MINUTE;
    private static final long GAP_MS = 12000, EVERY_MS = 30 * MINUTE, AGAIN_MS = 5 * MINUTE, SETTLE_MS = 15 * MINUTE;

    private final Prefs prefs;
    private final Flights flights;  // Shares its limit on requests.
    private final Executor worker;
    FlightLog log;  // Told about the flights in the same answer, or null.
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<String, Landing> known = new HashMap<>();  // By tail.
    private final Map<String, Long> askedAt = new HashMap<>(), dueAt = new HashMap<>();
    private long nextAt;
    private boolean busy;

    Landings(Prefs prefs, Flights flights, Executor worker) {
        this.prefs = prefs; this.flights = flights; this.worker = worker;
        known.putAll(unpack(prefs.landings));
    }

    /** null until something is known. */
    Landing of(String tail) { return known.get(tail); }

    // ------------------------------------------------------------ asking

    /** Called often. Asks about one parked aircraft at a time. */
    void tick(List<Tracker.Watch> watches) {
        long now = SystemClock.elapsedRealtime();
        if (busy || now < nextAt || flights.resting()) return;
        for (Tracker.Watch w : watches) {
            if (w.live() || w.checkedAt < 0) continue;  // In sight, or not known yet whether it is.
            if (w.trip != null && (w.trip.first == 0 || w.trip.reg.isEmpty())) continue;  // Which aircraft flies it isn't known.
            Long asked = askedAt.get(w.tail), due = dueAt.get(w.tail);
            // A landing takes a while to be listed.
            if (w.seenAt >= 0 && (asked == null || asked < w.seenAt + SETTLE_MS)) due = w.seenAt + SETTLE_MS;
            if (due != null && now < due) continue;
            askedAt.put(w.tail, now);
            dueAt.put(w.tail, now + EVERY_MS);
            nextAt = now + GAP_MS;
            busy = true;
            ask(w.tail, w.trip == null ? w.tail : w.trip.reg, w.trip == null ? 0 : w.trip.first, known.get(w.tail));
            return;
        }
    }

    /** reg: of the aircraft. since: landings before that belong to other flights. */
    private void ask(final String tail, final String reg, final long since, Landing l) {
        final long checked = l == null || since == 0 && log != null && !log.heard(tail) ? 0 : l.checked;  // The log wants the whole list once.
        worker.execute(() -> {
            Answer a = null;
            try {
                a = look(reg, checked);
                if (since > 0 && a.ended < since) a.ended = a.seen = 0;
            } catch (Net.HttpError e) {
                if (e.code != 404) flights.rest(e.code);
            } catch (IOException | JSONException | RuntimeException e) {
                Log.i("FlightFrame", "landing " + tail + ": " + e);
            }
            final Answer found = a;
            main.post(() -> {
                busy = false;
                if (found == null) { dueAt.put(tail, SystemClock.elapsedRealtime() + AGAIN_MS); return; }
                if (log != null && since == 0) log.told(tail, found.hex, found.all);
                Landing n = merge(known.get(tail), found, System.currentTimeMillis());
                if (n != null) { known.put(tail, n); save(); }
            });
        });
    }

    private static Answer look(String tail, long checked) throws IOException, JSONException {
        Answer a = new Answer();
        String hex = a.hex = newest(Net.text(BASE + "?registration=" + URLEncoder.encode(tail, "UTF-8")), a);
        if (!hex.isEmpty() && a.seen > checked && System.currentTimeMillis() - a.seen < WINDOW_MS) flights(Net.text(BASE + "/" + hex + "/flights"), a);
        return a;
    }

    /** The transponder address behind a tail number, or "". Of several aircraft that have had it, the one heard last. */
    static String newest(String json, Answer a) throws JSONException {
        JSONArray all = new JSONObject(json).getJSONArray("aircraft");
        String hex = "";
        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.getJSONObject(i), activity = o.optJSONObject("activity");
            long seen = activity == null ? 0 : time(activity, "lastSeen");
            if (seen <= a.seen || !o.optString("hex").matches("[0-9a-f]{6}")) continue;
            a.seen = seen;
            hex = o.optString("hex");
        }
        return hex;
    }

    /** Takes in the list of flights, which has the newest first. */
    static void flights(String json, Answer a) throws JSONException {
        JSONArray all = new JSONObject(json).getJSONArray("flights");
        a.read = true;
        for (int i = 0; i < all.length(); i++) {
            JSONObject f = all.getJSONObject(i);
            long ended = time(f, "ended");
            if (ended == 0) { a.flying |= i == 0; continue; }
            FlightLog.Flight one = new FlightLog.Flight();
            one.left = time(f, "started"); one.landed = ended;
            // Where it only meant to go doesn't count.
            one.from = recorded(f, "departure"); one.to = recorded(f, "destination");
            one.sureFrom = !one.from.isEmpty(); one.sureTo = !one.to.isEmpty();
            if (one.left > 0 && one.left < ended) a.all.add(one);
            if (a.ended > 0) continue;
            a.ended = ended;
            a.code = one.to;
        }
    }

    private static String recorded(JSONObject f, String end) {
        JSONObject seen = f.optJSONObject("recorded");  // Given beside a filed one, too.
        if (seen != null && !seen.isNull(end)) return seen.optString(end);
        return "recorded".equals(f.optString(end + "Basis")) && !f.isNull(end) ? f.optString(end) : "";
    }

    /** "2026-12-29T02:14:38.707Z" in milliseconds, or 0. */
    static long time(JSONObject o, String key) {
        String s = o.isNull(key) ? "" : o.optString(key);
        if (s.length() < 19) return 0;
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        try { return f.parse(s.substring(0, 19)).getTime(); } catch (ParseException e) { return 0; }
    }

    // ------------------------------------------------------------ what is known

    /** For a flight that is looked up anew. */
    void forget(String tail) { known.remove(tail); askedAt.remove(tail); dueAt.remove(tail); }

    /** The frame saw it come down. a is null away from any airport. guessed: it only went quiet on the way there, so an answer may correct it. */
    void landed(String tail, Airports.Airport a, long at, boolean guessed) {
        Landing l = new Landing();
        l.code = a == null ? "" : a.code;
        l.at = at;
        l.checked = guessed ? 0 : at;
        l.own = !guessed;
        l.guess = guessed;
        Landing was = known.get(tail);
        if (guessed) l.before = was != null && was.guess && was.code.isEmpty() ? was.before : was;
        known.put(tail, l);
        save();
    }

    /** It went quiet in the air at that time, and nobody can tell where it is. Better than to go on showing the landing before that flight. */
    void lost(String tail, long at) {
        Landing l = known.get(tail);
        if (l == null || l.at < at) landed(tail, null, at, true);
    }

    /** It is heard in the air again: that guess was wrong. An answer that has come in since stands. */
    void takeBack(String tail) {
        Landing l = known.get(tail);
        if (l == null || !l.guess) return;
        if (l.before == null) known.remove(tail); else known.put(tail, l.before);
        save();
    }

    /** What to believe after an answer; old may be null, and so may the result. */
    static Landing merge(Landing old, Answer a, long now) {
        Landing n = new Landing();
        if (old != null) { n.code = old.code; n.at = old.at; n.checked = old.checked; n.own = old.own; }
        // The same landing told again, not a short hop to somewhere else.
        boolean there = old != null && (a.code.equals(old.code) || a.code.equals("K" + old.code) || a.code.isEmpty() || old.code.isEmpty());
        boolean same = old != null && Math.abs(a.ended - old.at) < (there ? SAME_MS : 10 * MINUTE);
        // Gone quiet in the air: a landing long before that was the one before this flight.
        if (old != null && old.guess && old.code.isEmpty() && a.ended < old.at - 10 * MINUTE) same = false;
        if (a.ended > 0 && (old == null || a.ended > old.at || same)) {
            if (!same) { n.code = a.code; n.at = a.ended; n.own = false; }
            else if (!old.own) { if (!a.code.isEmpty()) n.code = a.code; n.at = a.ended; }
            else if (old.code.isEmpty() || a.code.equals("K" + old.code)) n.code = a.code;  // Its name for the same field.
        } else if (a.seen > 0) {
            // No landing in the list. Heard since, too long ago to look up: it may have flown.
            boolean lost = !a.read && now - a.seen >= WINDOW_MS && a.seen > (old == null ? 0 : Math.max(old.at, old.checked) + SAME_MS);
            if (old == null || lost || old.code.isEmpty() && a.seen > old.at) { n.code = ""; n.at = a.seen; n.own = false; }
        }
        // The list lags: only once it has caught up is there no need to look again.
        if (a.read && !a.flying && (a.ended > a.seen - SAME_MS || now - a.seen > 3 * 60 * MINUTE)) n.checked = Math.max(n.checked, a.seen);
        if (old != null && n.code.equals(old.code) && (n.at == old.at || same && a.code.isEmpty())) { n.guess = old.guess; n.before = old.before; }  // It says nothing about that guess.
        return n.at == 0 ? null : n;
    }

    private void save() {
        List<String> names = new java.util.ArrayList<>(prefs.tails);
        for (Trip t : prefs.trips) names.add(t.number);
        prefs.landings = pack(known, names);
        prefs.save();
    }

    /** Only for tails that are still on the list. */
    static String pack(Map<String, Landing> all, List<String> tails) {
        StringBuilder s = new StringBuilder();
        for (String t : tails) {
            Landing l = all.get(t);
            if (l != null) s.append(s.length() == 0 ? "" : ",").append(t).append(' ').append(l.code.isEmpty() ? "?" : l.code).append(' ').append(l.at).append(' ').append(l.checked).append(' ').append(l.own ? 1 : l.guess ? 2 : 0);
        }
        return s.toString();
    }

    static Map<String, Landing> unpack(String s) {
        Map<String, Landing> out = new HashMap<>();
        for (String one : s.split(",")) {
            String[] f = one.split(" ");
            if (f.length != 5) continue;
            try {
                Landing l = new Landing();
                l.code = f[1].equals("?") ? "" : f[1];
                l.at = Long.parseLong(f[2]);
                l.checked = Long.parseLong(f[3]);
                l.own = f[4].equals("1");
                l.guess = f[4].equals("2");  // Older versions take it for one they were told of.
                out.put(f[0], l);
            } catch (NumberFormatException e) { }  // Then it is asked about again.
        }
        return out;
    }

    // ------------------------------------------------------------ in words

    /** For the list on the map: "KFCI · yesterday". */
    static String brief(Landing l, long now, Route.Clock clock) { return brief(l, l.code, now, clock, null); }

    /** code: what to call the airport. place: its clock, which is the one that clock writes; null for the frame's. */
    static String brief(Landing l, String code, long now, Route.Clock clock, Times.Zone place) {
        int days = days(l.at, now, place);
        String when = days <= 0 ? (days < 0 ? day(l.at, days, "EEE", place) + " " : "") + clock.at(l.at / 1000.0) : day(l.at, days, "EEEE", place);
        return l.code.isEmpty() ? "Last seen " + when : (l.guess ? "Near " : "") + code + " \u00b7 " + when;
    }

    /** For the flight log: "Today 2:10 PM", "Mon 9:14 PM". */
    static String when(long at, long now, Route.Clock clock) { return when(at, now, clock, null); }

    static String when(long at, long now, Route.Clock clock, Times.Zone place) {
        String d = day(at, days(at, now, place), "EEE", place);
        return Character.toUpperCase(d.charAt(0)) + d.substring(1) + " " + clock.at(at / 1000.0);
    }

    /** For Settings: "Landed KFCI, yesterday 9:14 PM". */
    static String full(Landing l, long now, Route.Clock clock) { return full(l, l.code, now, clock, null); }

    static String full(Landing l, String code, long now, Route.Clock clock, Times.Zone place) {
        int days = days(l.at, now, place);
        String when = day(l.at, days, "EEE", place) + (days < 7 ? " " + clock.at(l.at / 1000.0) : "");
        return l.code.isEmpty() ? "Last seen " + when : (l.guess ? "Probably landed near " : "Landed ") + code + ", " + when;
    }

    /** The date there. A day ahead of the frame's, as in Tokyo by the evening here, it has the name of the day. */
    private static String day(long at, int days, String week, Times.Zone place) {
        if (days == 0 || days == 1) return days == 0 ? "today" : "yesterday";
        SimpleDateFormat f = new SimpleDateFormat(days < 7 ? week : "MMM d", Locale.getDefault());
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new Date(at + (place == null ? TimeZone.getDefault().getOffset(at) : place.offset(at))));
    }

    /** From the date it was there to today's here. Negative when it is tomorrow there already. */
    private static int days(long at, long now, Times.Zone place) { return place == null ? Math.max(0, Times.today(now) - Times.today(at)) : Times.today(now) - place.day(at); }
}
