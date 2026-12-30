package com.flightframe;

import java.util.Arrays;

/**
 * Where an aircraft that has gone quiet in flight should be by now: on from its last report at the speed it had, along the
 * way an earlier flight took, or else bending towards where it is going and lining up with the runway the wind favors. Only
 * for the map. How far off it is: see OnwardChecks and the README.
 */
final class Onward {
    static final long STRAIGHT_MS = 20 * 60000, LOW_MS = 6 * 60000;  // How far to trust it without knowing where it goes.
    private static final double BEND_KM = 400, CLIMB_BEND_KM = 150, EARTH_KM = 6371;
    private static final double FINAL_KM = 18, FINAL_FROM_KM = 60;  // Where it is lined up, and how far out it must be for that to be its way.
    private static final double BESIDE_KM = 30, BESIDE_DEG = 12, BACK_KM = 300;  // From an earlier flight's way, and how soon it is back on it.
    // What lining up adds, as Route.extra: some of it is in the way already when that goes by the runway or an earlier flight.
    private static final double LINED_UP = 9.5 / 12, FLOWN = 8 / 12.0;
    private static final float HIGH_FT = 18000, CRUISE_FT = 25000;

    final Airports.Airport to;  // Or null: then straight on.
    final float runway;         // The direction it is taken to land in, NaN when unknown.
    final long limitMs;         // It gets there then, or nobody can tell any more where it is. It stays in place from then on.
    double lat, lon, course;    // Where it is at the time of the last at().

    // The way ahead, from the last report on.
    private double[] lats = new double[64], lons = new double[64], kms = new double[64];
    private final double[] xs, ys;  // The same on the map: it is drawn many times a second.
    private int count, at;      // at: the last point it has passed.
    private final double kmh, extra;

    /**
     * intoMs: how long it takes to get to that airport, when it is already coming down to it; 0 to work that out.
     * runway: the direction to land in, or NaN. flown: the way an earlier flight took there, as pairs of degrees, or null.
     */
    Onward(double lat, double lon, double course, float speedKt, float altFt, float climbFpm, Airports.Airport to, long intoMs, float runway, float[] flown) {
        this.to = to;
        this.runway = runway;
        double straight = to == null ? Double.MAX_VALUE : Geo.km(lat, lon, to.lat, to.lon);
        double v = Math.max(60, speedKt * 1.852);
        boolean climbs = climbFpm > 300 && altFt < CRUISE_FT;
        if (climbs && speedKt > 250 && v < 700 && straight > 400) v += (780 - v) * 0.6;  // It will be going faster.
        double bend = climbs ? CLIMB_BEND_KM : Math.min(BEND_KM, Math.max(20, straight)), share = 1;
        add(lat, lon);
        if (to == null) {
            long most = altFt >= HIGH_FT ? STRAIGHT_MS : LOW_MS;
            ahead(course, v * most / 3600000.0);
            limitMs = most;
            kmh = v;
        } else {
            if (intoMs <= 0 && flown != null && along(flown, course)) share = FLOWN;
            else if (intoMs <= 0 && !Float.isNaN(runway) && speedKt > 200 && straight > FINAL_FROM_KM && linedUp(course, bend, straight)) share = LINED_UP;
            else { count = 1; bend(course, bend, to.lat, to.lon, 5, 2 * straight + 50); add(to.lat, to.lon); }
            double left = kms[count - 1];
            kmh = intoMs > 0 ? Math.max(1, left) / (intoMs / 3600000.0) : v;
            if (intoMs > 0) share = 0;
            limitMs = intoMs > 0 ? intoMs : (long) (3600000 * left / kmh + share * Route.extra(left) * 60000);
        }
        extra = share;
        xs = new double[count]; ys = new double[count];
        for (int i = 0; i < count; i++) { xs[i] = Geo.x(lons[i]); ys[i] = Geo.y(lats[i]); }
        at(0);
    }

    // ------------------------------------------------------------ the way

    private void add(double la, double lo) {
        if (count == lats.length) { lats = Arrays.copyOf(lats, 2 * count); lons = Arrays.copyOf(lons, 2 * count); kms = Arrays.copyOf(kms, 2 * count); }
        kms[count] = count == 0 ? 0 : kms[count - 1] + Geo.km(lats[count - 1], lons[count - 1], la, lo);
        lats[count] = la; lons[count++] = lo;
    }

    /** One step of a great circle from the last point. */
    private void step(double course, double km) {
        double a = Math.toRadians(lats[count - 1]), d = km / EARTH_KM, c = Math.toRadians(course);
        double s = Math.sin(a) * Math.cos(d) + Math.cos(a) * Math.sin(d) * Math.cos(c);
        double lo = lons[count - 1] + Math.toDegrees(Math.atan2(Math.sin(c) * Math.sin(d) * Math.cos(a), Math.cos(d) - Math.sin(a) * s));
        add(Math.toDegrees(Math.asin(s)), lo > 180 ? lo - 360 : lo < -180 ? lo + 360 : lo);
    }

    private void ahead(double course, double km) {
        final int n = 40;
        for (int i = 0; i < n; i++) {
            step(course, km / n);
            // On a great circle the course changes along the way.
            course = (Geo.bearing(lats[count - 1], lons[count - 1], lats[count - 2], lons[count - 2]) + 180) % 360;
        }
    }

    /** On with that course, turning towards there until it is that close. False when the way gets longer than most. Leaves the course in bent. */
    private boolean bend(double course, double bend, double toLat, double toLon, double close, double most) {
        for (double rest; (rest = Geo.km(lats[count - 1], lons[count - 1], toLat, toLon)) > close; ) {
            if (kms[count - 1] > most) return false;
            double km = Math.max(5, Math.min(25, rest / 40)), off = turn(course, Geo.bearing(lats[count - 1], lons[count - 1], toLat, toLon));
            course += off * (1 - Math.exp(-km / Math.min(bend, Math.max(5, rest / 3))));  // Tighter close by, or it would circle the place.
            step(course, km);
        }
        bent = course;
        return true;
    }

    private double bent;

    /** By the start of the final approach. */
    private boolean linedUp(double course, double bend, double straight) {
        double c = Math.toRadians(runway + 180), km = FINAL_KM / 111.195;
        double la = to.lat + km * Math.cos(c), lo = to.lon + km * Math.sin(c) / Math.max(0.05, Math.cos(Math.toRadians(to.lat)));
        if (!bend(course, bend, la, lo, 8, 1.4 * straight + 50) || !bend(bent, bend, to.lat, to.lon, 5, 1.4 * straight + 100)) return false;
        add(to.lat, to.lon);
        return true;
    }

    /** The way that flight took from about here on, moving over to it. False when it didn't come by here in this direction. */
    private boolean along(float[] w, double course) {
        double best = BESIDE_KM, share = 0;
        int leg = -1;
        for (int i = 0; i + 3 < w.length; i += 2) {
            // Close enough to flat for a few hundred kilometers.
            double k = Math.cos(Math.toRadians(lats[0])), ax = turn(lons[0], w[i + 1]) * k, ay = w[i] - lats[0], bx = turn(lons[0], w[i + 3]) * k, by = w[i + 2] - lats[0];
            double dx = bx - ax, dy = by - ay, len = dx * dx + dy * dy, f = len == 0 ? 0 : Math.max(0, Math.min(1, -(ax * dx + ay * dy) / len));
            double km = Math.hypot(ax + f * dx, ay + f * dy) * 111.195;
            if (km < best && Math.abs(turn(course, Geo.bearing(w[i], w[i + 1], w[i + 2], w[i + 3]))) < BESIDE_DEG) { best = km; leg = i; share = f; }
        }
        if (leg < 0) return false;
        double la = w[leg] + share * (w[leg + 2] - w[leg]), lo = w[leg + 1] + share * turn(w[leg + 1], w[leg + 3]);
        double offLat = lats[0] - la, offLon = turn(lo, lons[0]), run = 0;
        for (int i = leg + 2; i < w.length; i += 2) {
            double km = Geo.km(la, lo, w[i], w[i + 1]), dLat = w[i] - la, dLon = turn(lo, w[i + 1]);
            int n = Math.max(1, (int) (km / 10));
            for (int j = 1; j <= n; j++) {
                double off = Math.exp(-(run + km * j / n) / BACK_KM), x = lo + dLon * j / n + offLon * off;
                add(la + dLat * j / n + offLat * off, x > 180 ? x - 360 : x < -180 ? x + 360 : x);
            }
            run += km;
            la = w[i]; lo = w[i + 1];
        }
        add(to.lat, to.lon);
        return true;
    }

    /** From one direction to another, -180 to 180. */
    private static double turn(double from, double to) { return ((to - from) % 360 + 540) % 360 - 180; }

    // ------------------------------------------------------------ the time

    private double flown(long ms) {
        double h = Math.max(0, Math.min(ms, limitMs)) / 3600000.0, all = kms[count - 1];
        if (to == null || extra == 0) return Math.min(all, h * kmh);
        // The slowing down is where Route has it: mostly in the last 100 km.
        double left = limitMs / 3600000.0 - h, low = 0, high = all;
        for (int i = 0; i < 24; i++) {
            double mid = (low + high) / 2;
            if (mid / kmh + extra * Route.extra(mid) / 60 < left) low = mid; else high = mid;
        }
        return all - low;
    }

    /** Sets lat, lon and course to where it is so long after its last report. */
    void at(long ms) {
        double km = flown(ms);
        if (at >= count - 1 || km < kms[at]) at = 0;
        while (at < count - 2 && km >= kms[at + 1]) at++;
        if (count < 2) { lat = lats[0]; lon = lons[0]; return; }
        double len = kms[at + 1] - kms[at], f = len == 0 ? 1 : Math.max(0, Math.min(1, (km - kms[at]) / len));
        lat = lats[at] + f * (lats[at + 1] - lats[at]);
        lon = lons[at] + f * turn(lons[at], lons[at + 1]);
        if (lon > 180) lon -= 360; else if (lon < -180) lon += 360;
        if (len > 0.01) course = (Geo.bearing(lats[at], lons[at], lats[at + 1], lons[at + 1]) + 360) % 360;
    }

    /** The points it has passed since its last report, without that one, as of the last at(). */
    int passed() { return at; }
    double passedX(int i) { return xs[i + 1]; }
    double passedY(int i) { return ys[i + 1]; }
}
