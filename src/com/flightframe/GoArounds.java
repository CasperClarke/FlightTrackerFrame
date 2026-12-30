package com.flightframe;

import com.flightframe.Airports.Airport;
import java.util.ArrayList;
import java.util.List;

/**
 * Finds the go-arounds in the path of one flight: where it came down to a runway as if to land, and then climbed away over or along
 * that runway without having touched it. It is given the points of the path one after another, live or from a record, and asks nobody.
 *
 * What it can't be sure of is none: a dip far out, one that turns away before the field, one that says it was on the ground, and one that
 * nobody heard at the lowest point. Many small aircraft never say that they are down, so theirs also has to stay clearly above the field.
 */
final class GoArounds {
    static final class One {
        final double t, x, y;  // Where it was lowest: Unix seconds, place on the flat map.
        final String at;       // The airport, as it is shown.
        One(double t, double x, double y, String at) { this.t = t; this.x = x; this.y = y; this.at = at; }
    }

    private static final float DOWN_FT = 500, UP_FT = 400, LOW_FT = 1300, OVER_FT = 4000;  // Came down by, climbed by, how low at most, and how high at most over the runway.
    private static final float WOBBLE_FT = 250, FAST_FPM = 9000;  // What isn't yet a climb or a descent, and what no aircraft does this low.
    private static final double BEFORE_S = 45, AFTER_S = 210, GAP_S = 75, LOW_GAP_S = 45, CLIMB_S = 100, STEADY_S = 7, FAR_KM = 9, SURE_KM = 4.5;
    private static final float FLOOR_FT = 100, NEAR_FT = 50, SURE_FT = 500, TOUCH_FT = 300, SLOWED_FT = 600, FAST_KT = 190, FASTEST_KT = 215, LEVEL_S = 12, SLOW_KT = 100, STRIP_KT = 170, GONE_FT = 700;  // For small aircraft.

    boolean sure;  // It says so whenever it is on the ground: airliners and business jets do. Others may have rolled along the runway.
    final List<One> all = new ArrayList<>();
    private final List<Track.Fix> near = new ArrayList<>();  // The last minutes.
    private Track.Fix low, high, odd, last;  // The turning points of its height that count at the moment. high: before low.
    private float since;       // The highest since low.
    private Airport field;     // Whose runway it was coming down to, once it climbs again, until it has flown over that too.
    private Track.Fix lowest, up;  // Where it was lowest then, and where it had clearly climbed.
    private double pace;       // How fast it came down, in knots.
    private double course;     // On that approach.
    private boolean judged;
    private Airport ground;    // The field it was last low over, and
    private float floor;       // how low by its own reckoning: air pressure makes that some hundred feet more or less than nothing.

    private double fed = -1, down;  // How far the path has been read, and since when it has been on the ground, or 0.

    /** Reads on where it stopped last time. */
    void read(List<Track.Fix> path, Airports airports) {
        int n = path.size(), i = n;
        while (i > 0 && path.get(i - 1).t > fed) i--;
        for (; i < n; i++) add(path.get(i), airports);
    }

    private void forget() { near.clear(); low = high = odd = null; field = null; judged = false; }

    /** For sure. */
    static boolean sure(String category) { return category.length() == 2 && category.charAt(0) == 'A' && category.charAt(1) > '1' && category.charAt(1) < '6'; }

    /** Whether it may count at all: helicopters and airships come down to look, and leave again. */
    static boolean can(String category) { return !category.equals("A7") && !category.startsWith("B") && !category.startsWith("C"); }

    /** "Went around at ORF at 3:42 PM", or "". */
    static String note(List<One> all, Route.Clock clock) {
        if (all.isEmpty()) return "";
        One o = all.get(all.size() - 1);
        return "Went around " + times(all.size()) + "at " + o.at + (all.size() > 1 ? ", last at " : " at ") + clock.at(o.t);
    }

    private static String times(int n) { return n == 1 ? "" : n == 2 ? "twice " : n + " times "; }

    /** The next point of the path. */
    void add(Track.Fix f, Airports airports) {
        if (airports == null || f.t <= fed) return;
        fed = f.t;
        if (Float.isNaN(f.alt)) return;
        if (last != null && f.t - last.t > 600) forget();
        if (f.alt > 0 && last != null && (down > 0 && f.t - down >= 300 || f.t - last.t > 1800)) all.clear();  // The next flight, as in Track.
        // One wrong height among right ones. Two alike are right.
        if (f.alt > 0 && last != null && last.alt > 0 && Math.abs(f.alt - last.alt) > 300 + FAST_FPM / 60 * (f.t - last.t) && (odd == null || Math.abs(f.alt - odd.alt) > 1500)) { odd = f; return; }
        odd = null;
        last = f;
        if (f.alt == 0) { if (down == 0) down = f.t; forget(); return; }  // Down, or it touched.
        down = 0;
        if (f.alt > 17000) { if (!near.isEmpty()) forget(); return; }  // No airport is as high as that.
        near.add(f);
        while (near.size() > 1 && f.t - near.get(0).t > BEFORE_S + AFTER_S) near.remove(0);
        if (low == null) { low = high = f; since = f.alt; return; }
        if (f.alt < low.alt || since - f.alt > WOBBLE_FT && since - low.alt > WOBBLE_FT) {  // Lower than ever, or down again after a climb.
            if (f.alt > low.alt) { high = top(low.t); }
            low = f; since = f.alt; judged = false;
            if (field == null) return;
        }
        if (f.alt > since) since = f.alt;
        if (!judged && since - low.alt >= UP_FT) {
            judged = true;
            Airport a = f.t - low.t > CLIMB_S ? null : approached(airports);
            if (a != null) { field = a; lowest = low; up = f; }
            settle(airports);
        }
        if (field == null) return;
        if (f.t - lowest.t > AFTER_S || f.alt < lowest.alt) { field = null; return; }  // It turned away, or came down once more.
        if (f.t - up.t < STEADY_S || !over()) return;
        // Heights can jump on the ground too. What goes on flying goes on ahead, and keeps its speed or climbs on.
        if (f.alt < lowest.alt + UP_FT - WOBBLE_FT || turn(Geo.bearing(lat(lowest), lon(lowest), lat(up), lon(up)), course) > 90 || km(up, f) / 1.852 / (f.t - up.t) * 3600 < (sure && f.alt < up.alt + 50 ? 0.9 : 0.7) * pace) { field = null; return; }
        all.add(new One(lowest.t, lowest.x, lowest.y, field.shown()));
        field = null;
    }

    /** Remembers how low it was over a field, for the next time there. */
    private void settle(Airports airports) {
        final Track.Fix f = low;
        if (ground != null && Geo.km(lat(f), lon(f), ground.lat, ground.lon) < 2) { floor = Math.min(floor, f.alt - ground.elevation); return; }
        Airport a = airports.best(lat(f), lon(f), 1.5, true, (b, km) -> Math.abs(f.alt - b.elevation) < 500 ? km : Double.NaN);
        if (a != null) { ground = a; floor = f.alt - a.elevation; }
    }

    /** The highest point after that time. */
    private Track.Fix top(double after) {
        Track.Fix best = null;
        for (Track.Fix k : near) if (k.t >= after && (best == null || k.alt > best.alt)) best = k;
        return best;
    }

    private static double lat(Track.Fix f) { return Geo.lat(f.y); }
    private static double lon(Track.Fix f) { return Geo.lon(f.x); }
    private static double km(Track.Fix a, Track.Fix b) { return Geo.km(lat(a), lon(a), lat(b), lon(b)); }
    private static double turn(double a, double b) { return Math.abs((a - b + 540) % 360 - 180); }

    /** How far beside the middle of a field its runways may be. */
    private static double beside(Airport a) { return a.kind == 'L' ? 3.5 : a.kind == 'S' ? 0.8 : 1.8; }

    /** The field it was landing at when it was lowest, or null. */
    private Airport approached(Airports airports) {
        if (high.alt - low.alt < DOWN_FT) return null;
        Track.Fix from = null, prev = null;
        double gap = 0;
        for (Track.Fix k : near) {
            if (k.t <= low.t && k.t >= low.t - BEFORE_S && from == null && k != low) from = k;
            if (prev != null && k.t > low.t - 20 && prev.alt < low.alt + UP_FT && k.t - prev.t > gap) gap = k.t - prev.t;
            prev = k;
        }
        if (from == null) for (Track.Fix k : near) if (k.t < low.t) from = k;  // Reports come far apart.
        if (gap > GAP_S || from == null || low.t - from.t > GAP_S || km(from, low) < 0.3) return null;
        if ((from.alt - low.alt) / (low.t - from.t) * 60 < 200) return null;
        course = Geo.bearing(lat(from), lon(from), lat(low), lon(low));
        final double kt = km(from, low) / 1.852 / (low.t - from.t) * 3600;
        pace = kt;
        if (kt > FASTEST_KT) return null;  // Nobody lands that fast.
        final boolean level = !sure && level() >= LEVEL_S;
        final boolean gone = gap > LOW_GAP_S;
        final boolean slowed = (kt < SLOW_KT || !sure) && speed(low.t - 12, low.t + 40, false) < 0.78 * Math.max(kt, speed(low.t - 70, low.t - 20, true));
        return airports.best(lat(low), lon(low), FAR_KM, true, (a, km) -> {
            double feet = low.alt - a.elevation;
            if (feet > LOW_FT || feet < -500 || gone && feet < GONE_FT || kt > FAST_KT && feet < 600 || kt > STRIP_KT && a.small()) return Double.NaN;
            // Many small and military aircraft never say that they are down. One that came about as low as ever here, stayed that low, or lost
            // speed as on a runway, may have touched it.
            if (slowed && feet < SLOWED_FT || !sure && feet < (level ? TOUCH_FT : NEAR_FT)) return Double.NaN;
            if (kt < SLOW_KT && feet < (a == ground ? floor + FLOOR_FT : TOUCH_FT)) return Double.NaN;
            double off = turn(Geo.bearing(lat(low), lon(low), a.lat, a.lon), course), side = km * Math.sin(Math.toRadians(off));
            if (side > beside(a) || off > 90 && km > 3) return Double.NaN;
            return side + (a.kind == 'L' ? 0 : a.kind == 'M' ? 1 : a.kind == 'N' ? 1.5 : 2.5) + km / 5;
        });
    }

    /** For how many seconds it stayed as low as that. */
    private double level() {
        double from = low.t, to = low.t;
        for (int i = near.size() - 1; i >= 0; i--) if (near.get(i).t < from) { if (near.get(i).alt > low.alt + 30) break; from = near.get(i).t; }
        for (Track.Fix k : near) if (k.t > to) { if (k.alt > low.alt + 30) break; to = k.t; }
        return to - from;
    }

    /** Its lowest speed for a few seconds that began between those times, in knots; its highest for most. Without one, 0 for that and very much for the lowest. */
    private double speed(double from, double until, boolean most) {
        double best = most ? 0 : Double.MAX_VALUE;
        for (int i = 0; i < near.size(); i++) for (int k = i + 1; k < near.size(); k++) {
            Track.Fix a = near.get(i), b = near.get(k);
            if (a.t < from || a.t > until || b.t - a.t < 7) continue;  // Too close together, places are too rough for a speed.
            double kt = km(a, b) / 1.852 / (b.t - a.t) * 3600;
            best = most ? Math.max(best, kt) : Math.min(best, kt);
            break;
        }
        return best;
    }

    /** Whether it has flown over or along the runway by now. */
    private boolean over() {
        // Nobody comes this close and this low but to land, even if it turns away before the middle of the field.
        if (lowest.alt - field.elevation < SURE_FT && Geo.km(lat(lowest), lon(lowest), field.lat, field.lon) < SURE_KM) return true;
        Track.Fix prev = null;
        for (Track.Fix k : near) {
            if (k.t >= lowest.t && k.alt - field.elevation < OVER_FT) {
                double d = Geo.km(lat(k), lon(k), field.lat, field.lon), off = turn(Geo.bearing(lat(k), lon(k), field.lat, field.lon), course);
                if (off > 80 && d * Math.sin(Math.toRadians(off)) < beside(field) + 0.5 && (prev == null || prev == k || turn(Geo.bearing(lat(prev), lon(prev), lat(k), lon(k)), course) < 75)) return true;
            }
            if (k.t >= lowest.t) prev = k;
        }
        return false;
    }
}
