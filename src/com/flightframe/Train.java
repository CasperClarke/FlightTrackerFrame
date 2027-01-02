package com.flightframe;

import java.util.ArrayList;
import java.util.List;

/**
 * A train as it was last reported, and where it is thought to be since. Reports are some minutes old, so in between it goes on along its
 * track: about as fast as it was, and as fast as it has to be for the time at which it is expected at its next stop. Run works that out.
 * It never goes past that stop before its time there is over. What was reported always wins over the timetable: a train that stood still when
 * it was last heard stays there until it is heard again, and one that isn't on the track it should be on is shown where it was reported.
 * Made by the source's thread, then used by the main thread only.
 */
final class Train {
    static final long MINUTE = 60000, OLD = 45 * MINUTE;  // Without news for so long it leaves the map.
    private static final long SLACK = 90000, WORD = 8 * 60000;  // After a report it stands at least so long: two or three more are due by then.
    private static final long SILENT = 6 * 60000;         // So long it waits at its next stop for the word that it left.
    static final float OFF = 1;                // So many km from its track it is somewhere else: a detour, or a track nobody told of.
    private static final float FASTEST = 260;  // Km an hour.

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
    int stale;                // How many answers after this one had the same place again.
    int doubts;               // How many such reports came in a row.
    private double goodX, goodY;  // Where it was last without a doubt; 0 when nobody knows.
    boolean asked;            // The way is being looked for,
    boolean judged;           // or was, for this report.
    private float began;      // How far along the way it was reported.
    private float lag;        // So many km ahead of where it should be it is drawn, or behind when negative: it makes up for that calmly.
    private Rails.Way off;    // The way it wasn't on. Each report is held against it again.
    private boolean settled;  // It stands, and its place is worked out.
    Rails.Way on;             // The track its cars are drawn on, and where its middle is there. The last one still counts while a new one is looked for.
    float onKm;
    boolean near;             // The map is closer to it, as a station is near.
    String berthAt = "";      // The code of that station.
    Rails.Way berth;          // The track through the station where it stands, or that it is just leaving. Railway's.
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

    /** Whether it is drawn closer to the station where its way ends than to the one where it starts. */
    boolean ends() { return Math.abs(onKm - on.length()) < Math.abs(onKm - on.start); }
    /** And how many km it is beyond that one: negative when it is still ahead. */
    float gap() { return onKm - (ends() ? on.length() : on.start); }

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
            run = null;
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
        float[] near = w.nearest(x, y, w.start), early = w.start > 0 && last != null && !last.here ? w.nearest(x, y, 0) : near;
        began = Math.max(w.start, near[0]);
        // Said to have left a stop that it has yet to come to.
        if (near[1] > OFF && early[1] < OFF || early[0] < w.start - AT && early[1] < near[1] - AT) { near = early; began = near[0]; }
        // One that stands at a station stands at its platform, whatever part of it reports where it is.
        if (last != null && last.here && Math.abs(began - w.start) < AT) began = w.start;
        else if (still > 0 && w.length() - began < AT) began = w.length();
        fresh = true;
        run = null;
        place.km = -1;
        // A way that isn't the one it takes.
        if (near[1] > OFF || !w.known) { way = null; off = w; return; }
        doubts = 0; held = free = away = false;
    }

    /** Nobody has looked at it for a while, so its track needn't be kept. Once somebody does, it is looked for again and the train is put where it is by then. */
    void forget() { way = on = null; judged = false; went = -1; }

    /** As fast as it may be thought to go. Most lines in America allow 79 mph; where one allows more, its last two reports tell. Brightline says nothing. */
    float most() { return speed < 0 && provider.equals("Brightline") ? QUICK : Math.min(FASTEST, Math.max(USUAL, Math.max(speed, before1))); }
    private static final float USUAL = 127, QUICK = 200;
    private float before1;    // The speed of the report before this one.

    /** When it leaves the stop where it was said to stand, if no other word comes. They seldom leave on the minute, it isn't to come back, and the next report mostly tells. */
    private long goes() { return reckoned ? Math.max(last.departs(), at) : Math.max(last.departs() + SLACK, at + WORD); }

    /** How it goes on from its last report. */
    private Run run() {
        if (run != null) return run;
        Stop d = due();
        float end = way.length(), start = way.start, top = most();
        if (away || d == null) return run = still > 0 || speed <= 0 ? new Run(at, began, 0, top) : new Run(at, began, speed, top).go(end, 0, speed);
        if (last != null && last.here) {
            if (last.departs() <= at && !reckoned) return run = new Run(at, began, 0, top);  // Nothing says when it goes on.
            long goes = goes();
            return run = on(new Run(at, began, 0, top).stand(goes), goes, end, d, 0, false);
        }
        if (still > 0) return run = new Run(at, began, 0, top);
        boolean off = last != null && last.goes > 0 && last.goes <= at && at - last.goes < STARTS;  // It is still gaining speed.
        float pace = speed >= 0 ? speed : Math.min(top, 100);
        if (speed > 0 && !off && average > 0) pace = Math.min(top, speed + MIX * (average - speed));
        if (began < start - AT && last != null) {
            long there = Math.max(last.goes, at + (long) ((start - began) / Math.max(30, pace) * 3600000));
            Run r = new Run(at, began, pace, top).go(start, 0, Math.max(40, pace)).stand(there + MINUTE / 2);
            return run = on(r, there + MINUTE / 2, end, d, 0, false);
        }
        if (speed < 0 && average > 0 && !off) pace = Math.min(top, average);  // It never says how fast it is, but where.
        else if (speed < 0) {
            float hours = d.comes > at ? (d.comes - at) / 3600000f : 0;
            pace = hours > 0 ? Math.min(top, (end - began) / hours) : 50;
            if (off) for (long s = last.goes; s < at && began > start; s += 5000) { if (s == last.goes) pace = 0; pace += Run.gain(pace, top) * 5; }
        }
        return run = on(new Run(at, began, pace, top), at, end, d, pace, off);
    }
    private Run run;
    private float average;  // Km an hour since the report before this one, as the crow flies; 0 when it stood.

    /** On to its next stop. off: it has just left the last one, so its speed says nothing about how fast it will be. */
    private Run on(Run r, long from, float end, Stop d, float pace, boolean off) {
        float cruise = d.comes > from ? r.cruise(end, pace > 0 && !off ? KEEP : 0, (d.comes - from) / 1000.0) : Math.max(50, pace), keep = 0;
        if (pace > 0 && (!off || cruise < pace)) {
            keep = cruise > pace ? 60 : KEEP;
            cruise = Math.min(cruise, Math.max(pace * 1.15f, pace + 20));  // Most are as fast in the next minutes as they were: on a slow piece of track, or in a city.
        }
        return r.go(end, keep, cruise);
    }
    private static final long STARTS = 6 * MINUTE;
    private static final float KEEP = 420;  // Seconds.

    /** Takes over how the one with the last report was drawn. */
    void follows(Train old, long now) {
        before1 = old.speed; went = old.went; pull = old.pull; drawn = old.drawn;
        seenAt = old.seenAt; docked = old.docked; track = old.track; berth = old.berth; berthAt = old.berthAt; on = old.on; onKm = old.onKm; near = old.near; toCome = old.toCome; drawnAt = old.drawnAt;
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
     * Nobody is to see a train jump, go backward, race, or slow down and speed up for no reason: it goes on from where it is drawn, and only gets
     * to where it should be by going a little faster or slower than that for some minutes. Its speed changes as slowly as that of a real train,
     * and when it is only to make up for something, much slower still.
     */
    private void closer(long now) {
        long from = placedAt;
        int n = (int) Math.max(1, Math.min(200, (now - from + 249) / 250));
        double dt = (now - from) / 1000.0 / n, end = way.length();
        float top = most();
        for (int i = 1; i <= n; i++) {
            long t = from + (now - from) * i / n;
            double to = waiting || done ? began : run().at(t), behind = to - drawn, want, room;
            float real = waiting || done ? 0 : run().speed(t), up = (float) Run.gain(went, top), down = Run.DOWN;
            if (real < 1 && went == 0 && Math.abs(behind) < 0.15) { drawn += Math.signum(behind) * Math.min(Math.abs(behind), CREEP * dt / 3600); continue; }  // So little is no reason to set out again.
            if (real < 1 && behind < 0.003) { want = 0; room = 1; }  // The real one stands.
            else {
                // Its speed belongs to the place, not to the time: one that is late brakes where the station is, not where it is when the real one gets there.
                boolean ahead = drawn < way.start - 0.03, before = ahead && to >= way.start, goal = real < 1;  // Its last stop, which the real one may have left already, is still ahead.
                room = (before || ahead && !goal ? way.start : goal ? to : end) - drawn;
                float usual = before || drawn < run().begin() || goal ? Math.max(went, Math.min(top, 80)) : Math.max(run().there(drawn), run().there(drawn + 0.03 + went * 0.002));
                want = Math.max(usual, 8);
                if (!goal) want = Math.min(Math.max(top, usual), usual + Math.max(-LESS * usual, Math.min(Math.max(MORE * usual, 5), behind / CALM)));
                if (went > usual * (behind > 1 ? 1 : 0.85f)) up *= SOFTER;
                if (went < usual * 1.3f) down *= SOFTER * 0.7f;
            }
            double brake = Math.max(4, Run.before(room - went * LAG));
            if (brake < went * 1.2) down = Run.DOWN * 1.2f;
            want = Math.min(want, brake);
            double pulls = Math.max(-down, Math.min(up, (want - went) / 4));
            pull += Math.max(-SOFT * dt, Math.min(SOFT * dt, pulls - pull));
            went = (float) Math.max(0, went + pull * dt);
            if (want == 0 && went < 1) went = pull = 0;
            drawn += went * dt / 3600;
            if (drawn + 0.003 >= to && real < 1 && went < 8 && behind > 0 || drawn >= end) { drawn = Math.min(end, Math.max(drawn, Math.min(to, end))); went = pull = 0; }
        }
        if (went == 0 && drawn > began && now - at > LONG && still > 0) drawn = Math.max(began, drawn - (now - from) / 3600000.0 * CREEP);
    }
    private double drawn;      // Where along its way it is drawn, in km,
    private float went = -1;   // how fast, in km an hour; -1 before it was on a track;
    private float pull;        // and what it gains in a second.
    private static final float MORE = 0.12f, LESS = 0.2f, SOFTER = 0.25f, MIX = 0.5f;  // So much faster or slower than the real one it goes at most to get to its place.
    private static final float LAG = 3 / 3600f; // Hours: brakes take hold slowly, so it thinks so far ahead.
    private static final float CALM = 0.05f;   // Hours that it takes its time for it.
    private static final float SOFT = 0.1f;    // How fast what it gains changes: nobody is thrown off their seat.
    private static final float HOP = 10, CREEP = 8;  // Km: farther off it appears at the new place. Km an hour: one that stands for long gets to its place so slowly that nobody sees it.
    private static final long UNSEEN = 30000;
    private long placedAt;
    private boolean fresh;    // There was a new report, or a new way.
    private long hopAt;

    /** How much of it is to be seen: one that had to be put somewhere else appears there softly. */
    float seen(long now) { return hopAt == 0 || now < hopAt || now - hopAt > 2000 ? 1 : (now - hopAt) / 2000f; }

    private void put(long now) { drawn = waiting || done ? began : run().at(now); went = waiting || done ? 0 : run().speed(now); pull = 0; }

    /** It is still drawn ahead of the station where it stands. */
    boolean ahead() { return lag > 0.3f; }

    Place place(long now) {
        Place p = place;
        p.gone = now - at > OLD;
        p.stands = waiting || done || (last != null && last.here && !reckoned ? now < goes() || last.departs() <= at : reckoned ? now < last.departs() : still > 0);
        if (settled && p.stands && Math.abs(lag) < 0.01f && went <= 0) { placedAt = now; p.guess = now - at > 5 * MINUTE; return p; }
        settled = true;
        if (held || way == null && !judged && !free && goodX != 0) { if (goodX != 0) { p.x = goodX; p.y = goodY; } p.km = -1; p.guess |= held && judged; settled = false; placedAt = now; return p; }
        if (way == null) {
            if (p.x != 0 && Math.hypot(p.x - x, p.y - y) * Rails.kmPerWorld(y) > 0.3) hopAt = now;
            p.x = x; p.y = y; p.km = -1; p.course = heading;
            on = null;
            placedAt = now;
            p.guess = now - at > 5 * MINUTE;
            return p;
        }
        float km = (float) (waiting || done ? began : run().at(now));
        if (fresh) {
            fresh = false;
            shiftX = shiftY = 0;
            boolean put = went < 0 || p.x == 0 || now - placedAt >= UNSEEN;
            if (!put) {  // Somebody may be looking: it goes on from where it was drawn.
                float[] near = p.km >= 0 ? new float[] {p.km, 0} : way.nearest(p.x, p.y, 0);
                double far = Math.hypot(p.x - way.x(km), p.y - way.y(km)) * Rails.kmPerWorld(p.y);
                if (near[1] < 0.3f && Math.abs(near[0] - km) < HOP) { if (p.km < 0) drawn = near[0]; }
                else {
                    if (far < 1.5) { shiftX = p.x - way.x(km); shiftY = p.y - way.y(km); shiftAt = now; }
                    else hopAt = now;
                    put = true;
                }
            }
            if (put) {
                put(now);
                if (p.x != 0 && Math.hypot(p.x - way.x((float) drawn), p.y - way.y((float) drawn)) * Rails.kmPerWorld(p.y) > 0.3 && shiftX == 0) hopAt = now;
            } else closer(now);
        } else if (now - placedAt > UNSEEN) put(now);
        else if (now > placedAt) closer(now);
        placedAt = now;
        lag = (float) (drawn - km);
        km = (float) Math.max(0, Math.min(way.length(), drawn));
        if (went > 4 && !waiting && !done) p.stands = false;  // It still rolls.
        on = way; p.km = onKm = km;
        toCome = km < way.start - AT || toCome && km < way.start - 0.05f && !p.stands;  // One that leaves from a little before it isn't on its way there.
        double tox = way.x(km), toy = way.y(km);
        if (shiftX != 0 || shiftY != 0) {  // From another track it glides over.
            double k = Math.max(0, 1 - (now - shiftAt) / 60000.0);
            if (k == 0) shiftX = shiftY = 0;
            k *= k * (3 - 2 * k);
            tox += shiftX * k; toy += shiftY * k;
            settled = false;
        }
        goodX = p.x = tox; goodY = p.y = toy;
        p.course = way.course(km);
        p.guess = now - at > 5 * MINUTE;
        p.stands |= km >= way.length() - 0.01f && went <= 4;
        return p;
    }

    /** It should have left its next stop by now: then the way goes on from there. True when a new one is needed. */
    boolean onward(Rails r, long now) {
        Stop d = due();
        if (d == null || next.size() < 2 || d.departs() <= 0 || now < d.departs() + SILENT || still > 0 && !reckoned && (last == null || !last.here) || at + OLD < now || held || away || free) return false;
        if (way != null && began < way.length() && run().at(now) < way.length() - 0.05f) return false;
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

    /** Km an hour that it goes now, for its card: what the map shows, so that the two agree. */
    float pace() { return place.stands ? 0 : way != null && place.km >= 0 ? Math.max(0, went) : Math.max(0, speed); }

    /** The stop it is drawn before, though it is there or has left it already: its next one for everybody who looks at the map. Else null. */
    Stop coming() { return way != null && place.km >= 0 && toCome && last != null && !waiting && !done && !held ? last : null; }

    private boolean toCome;   // It is drawn before the stop that it was said to have left.
    private boolean reckoned;  // It left its last stop by our own reckoning.

    /** How much later than expected everything ahead is by now: it should have left, or been there, already. */
    long slip(long now) {
        Stop d = due();
        if (last != null && last.here && !reckoned && last.departs() > 0 && now > last.departs()) return now - last.departs();
        return d != null && d.comes > 0 && now > d.comes && at() != d ? now - d.comes : 0;
    }

    /** In minutes, by the next stop; negative when early. */
    int late(long now) { Stop c = coming(), d = c != null ? c : due() != null ? due() : last; return d == null ? 0 : Math.round((d.late() + (c != null ? 0 : slip(now))) / 60000f); }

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
        float hours = (at - old.at) / 3600000f;
        if (!same && old.still == 0 && speed != 0 && hours > 0.01f && hours < 0.2f) average = (float) (Math.hypot(rx - old.rx, ry - old.ry) * Rails.kmPerWorld(ry)) / hours;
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
