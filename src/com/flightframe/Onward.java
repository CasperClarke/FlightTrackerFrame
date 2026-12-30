package com.flightframe;

/**
 * Where an aircraft that has gone quiet in flight should be by now: on from its last report at the speed it had, bending
 * towards where it is going. Only for the map. On 250 airline flights of 29 December 2026, cut off while cruising, half were within
 * 2 km of it after 5 minutes, 5 after 10, 13 after 20 and 50 after an hour, and nine in ten within 7, 17, 42 and 98.
 */
final class Onward {
    static final long STRAIGHT_MS = 20 * 60000, LOW_MS = 6 * 60000;  // How far to trust it without knowing where it goes.
    private static final double STEP_KM = 5, BEND_KM = 400, CLIMB_BEND_KM = 150, EARTH_KM = 6371;
    private static final float HIGH_FT = 18000, CRUISE_FT = 25000;

    final Airports.Airport to;  // Or null: then straight on.
    final long limitMs;         // It gets there then, or nobody can tell any more where it is. It stays in place from then on.
    double lat, lon, course;    // Where it is at the time of the last at().

    private final double fromLat, fromLon, fromCourse, kmh, left, bend, slowKmh;
    private double doneKm, doneLat, doneLon, doneCourse;  // The whole steps so far: the map asks many times a second.

    /** intoMs: how long it takes to get to that airport, when it is already coming down to it; 0 to work that out. */
    Onward(double lat, double lon, double course, float speedKt, float altFt, float climbFpm, Airports.Airport to, long intoMs) {
        fromLat = this.lat = lat;
        fromLon = this.lon = lon;
        fromCourse = this.course = course;
        this.to = to;
        double straight = to == null ? Double.MAX_VALUE : Geo.km(lat, lon, to.lat, to.lon);
        double v = Math.max(60, speedKt * 1.852);
        boolean climbs = climbFpm > 300 && altFt < CRUISE_FT;
        if (climbs && speedKt > 250 && v < 700 && straight > 400) v += (780 - v) * 0.6;  // It will be going faster.
        bend = climbs ? CLIMB_BEND_KM : Math.min(BEND_KM, Math.max(20, straight));
        restart();
        left = to == null ? straight : way(straight);
        if (to != null && intoMs > 0) {
            kmh = slowKmh = left / (intoMs / 3600000.0);
            limitMs = intoMs;
        } else {
            kmh = v;
            // Lining up to land takes extra time, as in Route.
            slowKmh = 1 / (1 / v + Route.APPROACH_MIN / 60 / Route.APPROACH_KM);
            limitMs = to == null ? altFt >= HIGH_FT ? STRAIGHT_MS : LOW_MS : (long) (3600000 * (Math.max(0, left - Route.APPROACH_KM) / kmh + Math.min(left, Route.APPROACH_KM) / slowKmh));
        }
        restart();
        at(0);
    }

    /** How far it is with that bend. Usually hardly more than the straight way. */
    private double way(double straight) {
        double km = 0, rest = straight;
        for (; rest > STEP_KM && km < 2 * straight + 50; km += STEP_KM) {
            step(STEP_KM);
            doneLat = lat; doneLon = lon; doneCourse = course;
            rest = Geo.km(lat, lon, to.lat, to.lon);
        }
        return km + rest;
    }

    private void restart() { doneKm = 0; doneLat = fromLat; doneLon = fromLon; doneCourse = fromCourse; }

    private double flown(long ms) {
        double h = Math.max(0, Math.min(ms, limitMs)) / 3600000.0, far = to == null ? Double.MAX_VALUE : Math.max(0, left - Route.APPROACH_KM);
        return h * kmh <= far ? h * kmh : Math.min(left, far + (h - far / kmh) * slowKmh);
    }

    /** Sets lat, lon and course to where it is so long after its last report. */
    void at(long ms) {
        double km = flown(ms);
        if (km < doneKm) restart();
        while (km - doneKm >= STEP_KM) { step(STEP_KM); doneKm += STEP_KM; doneLat = lat; doneLon = lon; doneCourse = course; }
        step(km - doneKm);
        if (to != null && ms >= limitMs) { lat = to.lat; lon = to.lon; }
    }

    /** From the last whole step. */
    private void step(double km) {
        course = doneCourse;
        if (to != null) {
            double off = (Geo.bearing(doneLat, doneLon, to.lat, to.lon) - doneCourse + 540) % 360 - 180, rest = Geo.km(doneLat, doneLon, to.lat, to.lon);
            course += off * (1 - Math.exp(-km / Math.min(bend, Math.max(5, rest / 3))));  // Tighter close by, or it would circle the place.
        }
        double a = Math.toRadians(doneLat), d = km / EARTH_KM, c = Math.toRadians(course);
        double s = Math.sin(a) * Math.cos(d) + Math.cos(a) * Math.sin(d) * Math.cos(c);
        lat = Math.toDegrees(Math.asin(s));
        lon = doneLon + Math.toDegrees(Math.atan2(Math.sin(c) * Math.sin(d) * Math.cos(a), Math.cos(d) - Math.sin(a) * s));
        if (lon > 180) lon -= 360; else if (lon < -180) lon += 360;
        course = (course + 360) % 360;
    }
}
