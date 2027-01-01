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
    private static final long SLACK = 90000;
    private static final long SILENT = 6 * 60000;         // So long it waits at its next stop for the word that it left.
    private static final long SAME = 7 * MINUTE;               // It keeps its speed for so long.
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
    boolean judged;           // or was, for this report.
    private float began;      // How far along the way it was reported.
    private float lag;        // So far behind that it was drawn when a new report came: it makes up for that calmly.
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
        if (way != null) return;
        if (other != null) {
            way = other;
            away = true;
            began = other.nearest(x, y, 0)[0];
            fresh = true;
            place.km = -1;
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
        fresh = true;
        place.km = -1;
        // A way that isn't the one it takes.
        if (near[1] > OFF || !w.known) { way = null; off = w; return; }
        doubts = 0; held = free = away = false;
    }

    /** As fast as it may be thought to go. Most lines in America allow 79 mph; where one allows more, its last two reports tell. Brightline says nothing. */
    float most() { return speed < 0 && provider.equals("Brightline") ? QUICK : Math.min(FASTEST, Math.max(USUAL, Math.max(speed, before1))); }
    private static final float USUAL = 127, QUICK = 200;
    private float before1;    // The speed of the report before this one.

    /** How far it comes in so many hours while it gets from one speed to a higher one. */
    private static float gains(float from, float to, float hours) {
        float until = Math.max(0, to - from) / PICKS, in = Math.min(hours, until);
        return from * in + PICKS * in * in / 2 + to * (hours - in);
    }
    private static final float PICKS = 2400, SLOWS = 5000, STOPS = 15000;  // Km an hour in an hour: how it gains speed, and loses it, and at most before a stop.
    private static final long SOON = MINUTE;  // One that is slower than it should be goes on like that for so long.

    /** How far it is along the way by now. */
    private float along(long now) {
        Stop d = due();
        float left = way.length() - began, gone = Math.max(0, now - at) / 3600000f;
        if (away) return still > 0 || speed < 0 ? began : began + Math.min(left, speed * Math.min(gone, 2f * SAME / 3600000f));
        if (d == null || left <= 0) return began;
        float hours = d.comes > at ? (d.comes - at) / 3600000f : 0;
        float must = hours > 0 ? Math.max(0, Math.min(most(), left / hours)) : Math.max(SLOWEST * 2, speed);
        boolean in = last != null && last.here;
        if (in ? last.departs() <= at && !reckoned : still > 0) return began;  // It stood there, and nothing says when it goes on.
        if (in) {  // At a station until it leaves.
            long goes = Math.max(last.departs(), at) + (reckoned ? 0 : SLACK);  // They seldom leave on the minute, and it isn't to go back.
            gone = Math.max(0, now - goes) / 3600000f;
            hours = d.comes > goes ? (d.comes - goes) / 3600000f : 0;
            return began + Math.min(left, gains(0, hours > 0 ? Math.min(left / hours, most()) : 50, gone));
        }
        if (speed < 0) return began + Math.min(left, must * gone);
        float same = Math.min(gone, (must > speed ? SOON : SAME) / 3600000f), far = speed * same;
        if (gone > same) {
            float rest = Math.max(0, left - far);
            must = hours > same ? Math.min(most(), rest / (hours - same)) : Math.max(SLOWEST * 2, speed);
            must = Math.min(must, Math.max(speed * 1.15f, speed + 20));  // Most are as fast in the next minutes as they were: on a slow piece of track, or in a city.
            far += must > speed ? gains(speed, must, gone - same) : must * (gone - same);
        }
        return began + Math.min(left, far);
    }

    /** Takes over how the one with the last report was drawn. */
    void follows(Train old, long now) {
        before1 = old.speed; went = old.went;
        seenAt = old.seenAt; docked = old.docked; track = old.track; drawnAt = old.drawnAt;
        if (all == null) all = old.all;
        place.x = old.place.x; place.y = old.place.y; place.course = old.place.course; place.guess = old.place.guess;
        placedAt = old.placedAt; hopAt = old.hopAt;
        if (done) return;
        doubts = old.doubts;
        goodX = old.goodX; goodY = old.goodY;
        free = old.free;
        held = old.held || goodX != 0 && !free;  // Until it is known on which track it is now.
        Rails.Way w = old.way != null && !old.away ? old.way : old.off;
        if (w != null && old.a == a && old.b == b) {
            set(w);
            if (way != null && !old.away) place.km = old.place.km;
        }
    }

    /**
     * Nobody is to see a train jump, or go backward because we had thought it was farther, or race: it goes on from where it is drawn and only
     * gets to where it should be by now, km, by going a little faster or slower than that. It gains and loses speed as trains do. Where it is then.
     */
    private float closer(float km, long now) {
        float hours = Math.max(0, now - placedAt) / 3600000f, behind, at1 = lastKm + lag, goes = hours == 0 ? 0 : Math.max(0, km - lastKm) / hours, want;
        if (hours == 0) return at1;
        behind = km - at1;
        if (goes < 1) {  // The real one stands.
            want = behind > 0 ? Math.min(most(), Math.max(20, behind * 60)) : still > 0 && now - still > LONG || last != null && last.here && now - at > LONG ? CREEP : 0;
            if (behind <= 0 && want > 0) { went = 0; return Math.max(km, at1 - hours * CREEP); }
        } else want = behind > 0 ? goes + Math.min(EASY * goes, behind * 60) : goes - Math.min(MORE * goes, -behind * 60);
        float room = Math.max(0, goes < 1 && behind > 0 ? behind : way.length() - at1);
        want = Math.min(want, (float) Math.sqrt(2 * SLOWS * room) + 3);
        went = want > went ? Math.min(want, went + 1.5f * PICKS * hours) : Math.max(want, went - STOPS * hours);
        if (went < 1 && want < 1) went = 0;
        float to = at1 + went * hours;
        return goes < 1 && behind > 0 ? Math.min(km, to) : to;
    }
    private float went = -1, lastKm;  // Km an hour that it is drawn with, -1 before it was on a track, and where it should have been then.
    private static final float EASY = 0.1f, MORE = 0.35f;  // So much faster than the real one where it is behind, and slower where it is ahead.
    private static final float HOP = 15, CREEP = 8;  // Km: farther off it appears at the new place. Km an hour: one that stands for long gets to its place so slowly that nobody sees it.
    private static final long UNSEEN = 30000;
    private long placedAt;
    private boolean fresh;    // There was a new report, or a new way.
    private long hopAt;

    /** How much of it is to be seen: one that had to be put somewhere else appears there softly. */
    float seen(long now) { return hopAt == 0 || now < hopAt || now - hopAt > 2000 ? 1 : (now - hopAt) / 2000f; }

    private float pacing(long now) { return waiting || done ? 0 : Math.max(0, along(now + 1000) - along(now)) * 3600; }

    /** It is still drawn ahead of the station where it stands. */
    boolean ahead() { return lag > 0.3f; }

    Place place(long now) {
        Place p = place;
        p.gone = now - at > OLD;
        p.stands = waiting || done || (last != null && last.here && !reckoned ? now < last.departs() || last.departs() <= at : reckoned ? now < last.departs() : still > 0);
        if (settled && p.stands && lag == 0 && went <= 0) { placedAt = now; p.guess = now - at > 5 * MINUTE; return p; }
        settled = true;
        if (held || way == null && !judged && !free && goodX != 0) { if (goodX != 0) { p.x = goodX; p.y = goodY; } p.km = -1; p.guess |= held && judged; settled = false; placedAt = now; return p; }
        if (way == null) {
            if (p.x != 0 && Math.hypot(p.x - x, p.y - y) * Rails.kmPerWorld(y) > 0.3) hopAt = now;
            p.x = x; p.y = y; p.km = -1; p.course = heading;
            placedAt = now;
            p.guess = now - at > 5 * MINUTE;
            return p;
        }
        float km = waiting || done ? began : along(now);
        if (fresh) {
            fresh = false;
            lag = 0;
            shiftX = shiftY = 0;
            if (p.x != 0 && now - placedAt < UNSEEN) {  // Somebody may be looking: it goes on from where it was drawn.
                float[] near = p.km >= 0 ? new float[] {p.km, 0} : way.nearest(p.x, p.y, 0);
                double far = Math.hypot(p.x - way.x(km), p.y - way.y(km)) * Rails.kmPerWorld(p.y);
                if (near[1] < 0.3f && Math.abs(near[0] - km) < HOP) lag = near[0] - km;
                else if (far < 1.5) { shiftX = p.x - way.x(km); shiftY = p.y - way.y(km); shiftAt = now; }
                else hopAt = now;
            }
            if (went < 0 || p.x == 0 || hopAt == now || now - placedAt >= UNSEEN) went = pacing(now);
        } else if (now - placedAt > UNSEEN) { lag = 0; went = pacing(now); }
        else lag = closer(km, now) - km;
        placedAt = now;
        lastKm = km;
        km += lag;
        km = Math.max(0, Math.min(way.length(), km));
        lag = km - lastKm;
        if (went > 4 && !waiting && !done) p.stands = false;  // It still rolls.
        p.km = km;
        double tox = way.x(km), toy = way.y(km);
        if (shiftX != 0 || shiftY != 0) {  // From another track it glides over.
            double k = Math.max(0, 1 - (now - shiftAt) / 60000.0);
            if (k == 0) shiftX = shiftY = 0;
            k *= k * (3 - 2 * k);
            tox += shiftX * k; toy += shiftY * k;
            settled = false;
        }
        goodX = p.x = tox; goodY = p.y = toy;
        int i = way.before(km);
        p.course = (float) (Math.toDegrees(Math.atan2(way.x[i + 1] - way.x[i], way.y[i] - way.y[i + 1])) + 360) % 360;
        p.guess = now - at > 5 * MINUTE;
        p.stands |= km >= way.length() - 0.01f && went <= 4;
        return p;
    }

    /** It should have left its next stop by now: then the way goes on from there. True when a new one is needed. */
    boolean onward(Rails r, long now) {
        Stop d = due();
        if (d == null || next.size() < 2 || d.departs() <= 0 || now < d.departs() + SILENT || still > 0 && !reckoned && (last == null || !last.here) || at + OLD < now || held || away || free) return false;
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
        way = off = null; held = away = settled = judged = false; lag = 0; place.km = -1;
        return true;
    }

    /** Km an hour that it goes now, for its card: as it was reported, and once that is old as fast as it is drawn. */
    float pace() {
        if (place.stands) return 0;
        long now = System.currentTimeMillis();
        boolean drawn = way != null && place.km >= 0;
        if (speed >= 4 && (now - at < SAID || !drawn) && !(drawn && went < speed * 0.6f)) return speed;
        return drawn ? Math.min(went, most()) : Math.max(0, speed);
    }
    static final long SAID = 150000;

    private boolean reckoned;  // It left its last stop by our own reckoning.

    /** How much later than expected everything ahead is by now: it should have left, or been there, already. */
    long slip(long now) {
        Stop d = due();
        if (last != null && last.here && !reckoned && last.departs() > 0 && now > last.departs()) return now - last.departs();
        return d != null && d.comes > 0 && now > d.comes && at() != d ? now - d.comes : 0;
    }

    /** In minutes, by the next stop; negative when early. */
    int late(long now) { Stop d = due() != null ? due() : last; return d == null ? 0 : Math.round((d.late() + slip(now)) / 60000f); }

    /** The stop where it stands, or null: the one it was said to be at, or the next one once it stands there, whoever says so. For the map, its card and the station's. */
    Stop at() {
        if (last != null && last.here) return last;
        if (!(place.x != 0 ? place.stands : still > 0)) return null;
        return last != null && near(a) ? last : due() != null && near(b) ? due() : null;  // It may not have left yet, though that was said.
    }
    private boolean near(Rails.Station s) { return s != null && Math.hypot((place.x != 0 ? place.x : x) - s.x, (place.x != 0 ? place.y : y) - s.y) * Rails.kmPerWorld(s.y) < AT; }
    static final double AT = 0.4;  // Km.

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
        Stop was = old.at(), is = was == null ? null : last != null && last.code.equals(was.code) ? last : due() != null && due().code.equals(was.code) ? due() : null;
        if (is != null && was.comes > 0 && is.comes > was.comes) is.comes = was.comes;  // It came once. Some railroads move that along with the clock.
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
