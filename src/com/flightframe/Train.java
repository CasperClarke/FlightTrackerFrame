package com.flightframe;

import java.util.ArrayList;
import java.util.List;

/**
 * A train as it was last reported, and where it is thought to be since. Reports are some minutes old, so in between it goes on along its
 * track: as fast as it was for a short while, then as fast as it has to be for the time at which it is expected at its next stop.
 * It never goes past that stop before its time there is over. What was reported always wins over the timetable: a train that stood still when
 * it was last heard stays there until it is heard again, and one that isn't on the track it should be on is shown where it was reported.
 * Made by the source's thread, then used by the main thread only.
 */
final class Train {
    static final long MINUTE = 60000, OLD = 45 * MINUTE;  // Without news for so long it leaves the map.
    private static final long SAME = 150000;              // It keeps its speed for so long.
    static final float OFF = 1;                // So many km from its track it is somewhere else: a detour, or a track nobody told of.
    private static final float FASTEST = 260, SLOWEST = 15;  // Km an hour between stops.

    static final class Stop {
        String code = "", name = "", platform = "";
        long planned, leaves, comes, goes;   // By the timetable, and as it is expected or was; 0 when not known.
        String zone = "";
        boolean left, here;
        /** How late it is there, in milliseconds. */
        /** When it leaves, which it doesn't before its time; 0 when nobody said. */
        long departs() { return Math.max(leaves, goes); }
        long late() { return planned > 0 && comes > 0 ? comes - planned : leaves > 0 && goes > 0 ? goes - leaves : 0; }
    }

    String id = "", number = "", route = "", provider = "", said = "";  // said: what its railroad says, if anything.
    double x, y;              // As in Geo.
    float speed;              // Km an hour; -1 when the source doesn't say.
    float heading;
    long at;                  // When it was there.
    boolean waiting;          // It hasn't left its first station.
    boolean done;             // It is at its last one.
    long still;               // Since when it stands where it is; 0 when it was moving.
    double rx, ry;            // Where it was reported; x and y may be a stop it is reckoned from.
    List<Stop> all;           // Every stop, only of the one somebody follows.
    String from = "", to = "";
    Stop last;                // Where it was before, or is now.
    List<Stop> next = new ArrayList<>();  // The stops ahead, a few, and the last of all.

    Rails.Look look;
    Rails.Station before, a, b;  // The stops it is between, and the one before those.
    Stop passed;              // And what is known of that one.
    Rails.Way way;            // Between those two; null until somebody looked.
    boolean away;             // It is on another track than the one between its stops.
    boolean free;             // So many reports came from where no track is known that there has to be one.
    boolean held;             // The last report can't be right, as trains don't leave their tracks: it is shown where it was before, or not at all.
    int stood;                // In how many reports in a row it stood where it is.
    int side;                 // It waits on a passing siding: 1 to its right, -1 to its left.
    boolean sided;            // Somebody looked whether there is one.
    private double shiftX, shiftY;  // How far from its new place it was drawn when it came to another track.
    private long shiftAt;
    int jumps;                // How many reports in a row had it farther off than it can have gone.
    int doubts;               // How many such reports came in a row.
    private double goodX, goodY;  // Where it was last without a doubt; 0 when nobody knows.
    boolean asked;            // The way is being looked for,
    private boolean strange;  // It just came to another track.
    boolean judged;           // or was, for this report.
    private float began;      // How far along the way it was reported.
    private float lag;        // So far behind that it was drawn when a new report came: it makes up for that calmly.
    private long lagAt;
    private Rails.Way off;    // The way it wasn't on. Each report is held against it again.
    private boolean settled;  // It stands, and its place is worked out.
    float docked, track;      // How far it has moved from the line to its track at a station, 0 to 1, and which that is, in meters. Railway's.
    long drawnAt;
    long seenAt;              // When it was last on the screen. Running time.

    /** "T2162" of "T2162-31", which also has the day it set out. Others stay as they are. */
    static String key(String id) { int cut = id.startsWith("T") ? id.indexOf('-') : -1; return cut < 0 ? id : id.substring(0, cut); }
    String key() { return key(id); }

    String name() { return route.isEmpty() ? provider + " " + number : route; }
    String title() { return name() + " " + number; }

    /** The stop it is at or comes to. */
    Stop due() { return next.isEmpty() ? null : next.get(0); }

    /** Where it is, as drawn. km: along the way, -1 when it isn't on one. */
    static final class Place { double x, y; float km = -1, course; boolean guess, stands, gone; }
    final Place place = new Place();

    /** It is known where the track goes. */
    /** And the track that comes closest to where it was reported: that is where it is when it isn't on its own. */
    void on(Rails.Way w, Rails.Way other) {
        set(w);
        judged = true;
        strange = way != null && place.x != 0 || other != null;
        if (way != null) return;
        if (other != null) {
            way = other;
            away = true;
            began = other.nearest(x, y, 0)[0];
            doubts = 0; held = free = false;
        } else if (++doubts >= SURE) {
            if (!free) android.util.Log.w("FlightFrame", "no track for " + id + " at " + Geo.lat(y) + ", " + Geo.lon(x) + (a == null || b == null ? "" : ", " + a.code + " to " + b.code));
            free = true; held = false;
        } else held = true;
    }
    private static final int SURE = 3;

    private void set(Rails.Way w) {
        asked = settled = false;
        way = w;
        if (w == null) return;
        float[] near = w.nearest(x, y, w.start);
        began = Math.max(w.start, near[0]);
        // A way that isn't the one it takes.
        if (near[1] > OFF || !w.known) { way = null; off = w; return; }
        doubts = 0; held = free = away = false;
    }

    /** How far it is along the way by now. */
    private float along(long now) {
        Stop d = due();
        float left = way.length() - began, gone = Math.max(0, now - at) / 3600000f;
        if (d == null || left <= 0) return began;
        float hours = d.comes > at ? (d.comes - at) / 3600000f : 0;
        float must = hours > 0 ? Math.max(0, Math.min(FASTEST, left / hours)) : Math.max(SLOWEST * 2, speed);
        if (away) return began;
        boolean in = last != null && last.here;
        if (in ? last.departs() <= at && !reckoned : still > 0) return began;  // It stood there, and nothing says when it goes on.
        if (in) {  // At a station until it leaves.
            long goes = Math.max(last.departs(), at);
            gone = Math.max(0, now - goes) / 3600000f;
            hours = d.comes > goes ? (d.comes - goes) / 3600000f : 0;
            return began + Math.min(left, hours > 0 ? left * Math.min(1, gone / hours) : 50 * gone);
        }
        if (speed < 0) return began + Math.min(left, must * gone);
        float same = Math.min(gone, SAME / 3600000f), far = speed * same;
        if (gone > same) {
            float rest = Math.max(0, left - far);
            must = hours > same ? Math.min(FASTEST, rest / (hours - same)) : Math.max(SLOWEST * 2, speed);
            far += must * (gone - same);
        }
        return began + Math.min(left, far);
    }

    /** Takes over how the one with the last report was drawn. */
    void follows(Train old, long now) {
        seenAt = old.seenAt; docked = old.docked; track = old.track; drawnAt = old.drawnAt;
        if (all == null) all = old.all;
        place.x = old.place.x; place.y = old.place.y; place.course = old.place.course;
        if (done) return;
        doubts = old.doubts;
        goodX = old.goodX; goodY = old.goodY;
        free = old.free;
        held = old.held || goodX != 0 && !free;  // Until it is known on which track it is now.
        Rails.Way w = old.way != null && !old.away ? old.way : old.off;
        if (w != null && old.a == a && old.b == b) {
            set(w);
            strange = old.away;
            if (way == null || old.place.km < 0 || old.away) return;
            lag = old.place.km - along(now);
            lagAt = now;
            if (Math.abs(lag) > 12) lag = 0;
        }
    }

    Place place(long now) {
        Place p = place;
        p.gone = now - at > OLD;
        p.stands = waiting || done || (last != null && last.here && !reckoned ? now < last.departs() || last.departs() <= at : reckoned ? now < last.departs() : still > 0);
        if (settled && p.stands && lag == 0) { p.guess = now - at > 5 * MINUTE; return p; }
        settled = true;
        if (held) { if (goodX != 0) { p.x = goodX; p.y = goodY; } p.km = -1; p.guess = true; settled = false; return p; }
        if (way == null) {
            p.x = x; p.y = y; p.km = -1; p.course = heading;
            p.guess = now - at > 5 * MINUTE;
            return p;
        }
        float km = waiting || done ? began : along(now);
        if (lag != 0) {
            float k = Math.max(0, 1 - (now - lagAt) / 30000f);
            km += lag * k * k;
            if (k == 0) lag = 0;
        }
        km = Math.max(way.start, Math.min(way.length(), km));
        p.km = km;
        double tox = way.x(km), toy = way.y(km);
        if (strange) {
            strange = false;
            shiftX = p.x - tox; shiftY = p.y - toy;
            if (p.x == 0 || Math.hypot(shiftX, shiftY) * Rails.kmPerWorld(toy) > 12) shiftX = shiftY = 0;
            shiftAt = now;
        }
        if (shiftX != 0 || shiftY != 0) {  // It glides there.
            double k = Math.max(0, 1 - (now - shiftAt) / 30000.0);
            k *= k;
            if (k == 0) shiftX = shiftY = 0;
            tox += shiftX * k; toy += shiftY * k;
            settled = false;
        }
        goodX = p.x = tox; goodY = p.y = toy;
        int i = way.before(km);
        p.course = (float) (Math.toDegrees(Math.atan2(way.x[i + 1] - way.x[i], way.y[i] - way.y[i + 1])) + 360) % 360;
        p.guess = now - at > 5 * MINUTE;
        p.stands |= km >= way.length() - 0.01f;
        return p;
    }

    /** It should have left its next stop by now: then the way goes on from there. True when a new one is needed. */
    boolean onward(Rails r, long now) {
        Stop d = due();
        if (d == null || next.size() < 2 || d.departs() <= 0 || now < d.departs() || still > 0 && !reckoned && (last == null || !last.here) || at + OLD < now || held || away || free) return false;
        if (way != null && began < way.length() && along(now) < way.length() - 0.05f) return false;
        Rails.Station s = r.byCode.get(d.code), t = r.byCode.get(next.get(1).code);
        if (s == null || t == null) return false;
        next.remove(0);
        passed = last;
        d.left = true; d.here = true;  // It is reckoned from there.
        last = d;
        reckoned = true;
        still = 0;
        before = a; a = s; b = t;
        x = s.x; y = s.y; speed = -1;
        way = off = null; held = away = settled = judged = false; lag = 0;
        return true;
    }

    /** Km an hour that it seems to go now. */
    float pace() {
        if (place.stands) return 0;
        Stop d = due();
        long now = System.currentTimeMillis();
        if (speed >= 0 && now - at < SAME) return speed;
        if (way == null || place.km < 0 || d == null || d.comes <= now) return speed >= 0 ? speed : 60;
        return Math.max(SLOWEST, Math.min(FASTEST, (way.length() - place.km) / ((d.comes - now) / 3600000f)));
    }

    private boolean reckoned;  // It left its last stop by our own reckoning.

    /** How much later than expected everything ahead is by now: it should have left, or been there, already. */
    long slip(long now) {
        Stop d = due();
        if (last != null && last.here && !reckoned && last.departs() > 0 && now > last.departs()) return now - last.departs();
        return d != null && d.comes > 0 && now > d.comes ? now - d.comes : 0;
    }

    /** In minutes, by the next stop; negative when early. */
    int late(long now) { Stop d = due() != null ? due() : last; return d == null ? 0 : Math.round((d.late() + slip(now)) / 60000f); }

    /** It stands, and will for a while or already has: nothing to look at. */
    boolean sits(long now) {
        if (waiting || done) return true;
        if (!place.stands) return false;
        return last != null && last.here && last.departs() - now > LONG || still > 0 && now - still > LONG;
    }
    static final long LONG = 10 * MINUTE, EARLY = 45 * MINUTE, AFTER = 20 * MINUTE;

    /** Whether it belongs on the map: one that has yet to set out shortly before, one that arrived for a little longer. */
    boolean shown(long now) {
        if (held && goodX == 0) return false;  // Nothing but that one report.
        if (waiting) return last != null && Math.abs(last.departs() - now) < EARLY;
        if (done) return last != null && now - last.comes < AFTER;
        return now - at < OLD;
    }

    /** Takes in where it was the last time. */
    void since(Train old) {
        if (waiting || done) return;
        boolean same = Math.hypot(rx - old.rx, ry - old.ry) * Rails.kmPerWorld(ry) < 0.15 && speed < 8;
        if (same) { stood = old.stood + 1; side = old.side; sided = old.sided; }
        still = same ? old.still > 0 ? old.still : old.at : speed >= 0 && speed < 4 ? at : 0;
    }

    private static int digits(String s, int from, int to) { int n = 0; for (int i = from; i < to; i++) n = n * 10 + s.charAt(i) - '0'; return n; }

    /** "2026-12-31T20:05:43-05:00", "...Z" or "....552Z". SimpleDateFormat would take most of the time of reading an answer. */
    static long time(String s) {
        if (s == null || s.length() < 19) return 0;
        long y = digits(s, 0, 4), m = digits(s, 5, 7), d = digits(s, 8, 10);
        long c = y - (m <= 2 ? 1 : 0), era = c / 400, of = c - era * 400, day = era * 146097 + of * 365 + of / 4 - of / 100 + (153 * (m + (m > 2 ? -3 : 9)) + 2) / 5 + d - 1 - 719468;
        long t = ((day * 24 + digits(s, 11, 13)) * 60 + digits(s, 14, 16)) * 60 + digits(s, 17, 19);
        int n = s.length();
        char sign = n >= 25 ? s.charAt(n - 6) : 'Z';
        if (sign == '+' || sign == '-') t -= (sign == '+' ? 1 : -1) * (digits(s, n - 5, n - 3) * 60 + digits(s, n - 2, n)) * 60;
        return t * 1000;
    }
}
