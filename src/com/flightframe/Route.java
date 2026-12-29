package com.flightframe;

import com.flightframe.Airports.Airport;
import java.util.List;

/**
 * Where an aircraft came from and where it is going, as far as that can be known.
 *
 * The departure is where its path left the ground. No free source says where a flight is really going: tables that go
 * by flight number are wrong about a third of the time. So the table's destination is only used, and only as "likely",
 * when the table also has the real departure and the aircraft has kept to a sensible course. On 846 flights that was
 * right 97% of the time by the departure alone, and on 507 US ones 99% with the course as well.
 */
final class Route {
    static final double LINER_KM = 25, OTHER_KM = 8;  // How far from the field a landing is recognized.
    static final int LIKELY = 0, LANDING = 1, LANDED = 2;
    Airport from, to;
    double tookOff;  // Unix seconds.
    int kind;
    double gone;     // Share of the way flown, 0 to 1; only with both ends.

    /** An airline style callsign, such as UAL123. Others may use any small field. */
    static boolean airline(String callsign) {
        // By hand: as a pattern this was a good part of the work for a watched airport.
        int n = callsign.length();
        if (n < 4) return false;
        for (int i = 0; i < n; i++) {
            char c = callsign.charAt(i);
            if (!(i != 3 && c >= 'A' && c <= 'Z' || i > 2 && c >= '0' && c <= '9')) return false;
        }
        return true;
    }

    /**
     * path: the flight so far, newest last. table: airport codes the flight number calls at, or null.
     * altFt, climbFpm, course: from the last report; NaN when unknown.
     */
    static Route work(List<Track.Fix> path, String callsign, String[] table, Airports airports, boolean ground,
                      float altFt, float climbFpm, float course) {
        Route r = new Route();
        int n = path.size(), start = -1;
        if (n < 2) return r;
        // The last time it left the ground. Before that is an earlier flight.
        for (int i = n - 1; i > 0 && start < 0; i--) {
            Track.Fix a = path.get(i - 1), b = path.get(i);
            if (b.alt > 0 && (a.alt == 0 || (b.t - a.t > 1800 && a.alt < 5000))) start = a.alt == 0 && b.t - a.t < 1800 ? i - 1 : i;
        }
        if (start < 0) start = 0;
        if (path.get(Math.min(n - 1, start + 1)).alt == 0) return r;  // Hasn't left yet.
        final boolean liner = airline(callsign);
        final Track.Fix first = path.get(start);
        final double lat = Geo.lat(first.y), lon = Geo.lon(first.x);
        if (first.alt == 0) r.from = onGround(airports, lat, lon);
        else if (liner && first.alt <= 7000) r.from = airborne(airports, lat, lon, first.alt);
        else if (first.alt <= 14000) {  // A field below, and close to it.
            r.from = airports.best(lat, lon, 5, true, (a, km) -> first.alt - a.elevation < 1500 ? km : Double.NaN);
        }
        r.tookOff = path.get(Math.min(n - 1, start + (first.alt == 0 ? 1 : 0))).t;

        final Track.Fix last = path.get(n - 1);
        final double nowLat = Geo.lat(last.y), nowLon = Geo.lon(last.x);
        if (ground) {
            r.to = onGround(airports, nowLat, nowLon);
            r.kind = LANDED;
            r.gone = 1;
            return r;
        }
        // Allegiant reuses its numbers so freely that its listings were wrong 3 times out of 5.
        final Airport likely = likely(r.from, callsign.startsWith("AAY") ? null : table, airports, path, start);
        if (climbFpm < -200 && !Float.isNaN(altFt) && !Float.isNaN(course) && last.t - r.tookOff > 480) {
            r.to = landing(airports, nowLat, nowLon, altFt, course, liner, likely);
            r.kind = LANDING;
        }
        if (r.to == null) { r.to = likely; r.kind = LIKELY; }
        if (r.from != null && r.to != null) {
            double done = Geo.km(r.from.lat, r.from.lon, nowLat, nowLon), left = Geo.km(nowLat, nowLon, r.to.lat, r.to.lon);
            r.gone = done + left < 1 ? 0 : done / (done + left);
        }
        return r;
    }

    private static Airport onGround(Airports airports, double lat, double lon) {
        // Small strips sit close beside big airports, whose runways reach kilometers from the listed middle.
        return airports.best(lat, lon, 6, true, (a, km) -> a.small() ? km + 3 : km);
    }

    /** Where an airliner first seen in the air came from. Blank when two airports are about as likely. */
    static Airport airborne(Airports airports, double lat, double lon, final float alt) {
        final double[] two = {Double.MAX_VALUE, Double.MAX_VALUE};
        Airport best = airports.best(lat, lon, 15, false, (a, km) -> {
            double s = alt - a.elevation > 4000 ? Double.NaN : km + (a.kind == 'L' ? 0 : a.kind == 'M' ? 5 : 10);
            if (s < two[0]) { two[1] = two[0]; two[0] = s; } else if (s < two[1]) two[1] = s;
            return s;
        });
        return two[1] - two[0] < 4 ? null : best;
    }

    /** The field it is coming down to, once no other is a close second. */
    static Airport landing(Airports airports, final double lat, final double lon, final float altFt, final float course,
                                   final boolean liner, final Airport likely) {
        final double[] two = {Double.MAX_VALUE, Double.MAX_VALUE};
        Airport a = airports.best(lat, lon, liner ? LINER_KM : OTHER_KM, !liner, (b, km) -> {
            double s = approach(b, km, lat, lon, altFt, course, liner, likely);
            if (s < two[0]) { two[1] = two[0]; two[0] = s; } else if (s < two[1]) two[1] = s;
            return s;
        });
        if (a == null) return null;
        double high = altFt - a.elevation;
        boolean expected = likely != null && likely.code.equals(a.code), low = high < (liner ? 700 : 400);
        if (expected || (low && two[1] - two[0] > 2)) return a;
        if (two[1] - two[0] < 5 || (liner && a.kind == 'N')) return null;
        // Still short of where it was expected: more likely just passing this one.
        if (likely != null) return null;
        return high < (liner ? 3000 : 1000) ? a : null;
    }

    /** How well an aircraft coming down fits a landing at this field: near the usual 3 degree slope, and pointed at it. */
    private static double approach(Airport a, double km, double lat, double lon, float altFt, float course, boolean liner, Airport likely) {
        double high = altFt - a.elevation, slope = 172 * km;
        if (high > 5000 || high < -300 || high > slope * 1.8 + 800 || high < slope * 0.35 - 300) return Double.NaN;
        double turn = Math.abs((Geo.bearing(lat, lon, a.lat, a.lon) - course + 540) % 360 - 180);
        if (turn > 40 && km > 3) return Double.NaN;
        double beside = km * Math.sin(Math.toRadians(Math.min(90, turn)));
        if (beside > (liner ? 5 : 2)) return Double.NaN;
        // Airliners pass low over smaller fields on the way to the big one next door.
        double size = !liner ? a.small() ? 2 : 0 : a.kind == 'L' ? 0 : a.kind == 'M' ? 5 : 10;
        return Math.abs(high - slope) / 172 + beside + size - (likely != null && likely.code.equals(a.code) ? 8 : 0);
    }

    private static Airport likely(Airport from, String[] table, Airports airports, List<Track.Fix> path, int start) {
        if (from == null || table == null) return null;
        Airport to = null;
        for (int i = 0; i + 1 < table.length; i++) {
            Airport a = airports.find(table[i]);
            if (a == null || Geo.km(a.lat, a.lon, from.lat, from.lon) > 8) continue;
            Airport b = airports.find(table[i + 1]);
            if (b == null || (to != null && !to.code.equals(b.code))) return null;  // Two answers are no answer.
            to = b;
        }
        if (to == null) return null;
        // An aircraft going somewhere else sooner or later strays from the way there.
        double way = Geo.km(from.lat, from.lon, to.lat, to.lon), nearest = Double.MAX_VALUE;
        for (int i = start; i < path.size(); i++) {
            double lat = Geo.lat(path.get(i).y), lon = Geo.lon(path.get(i).x);
            double left = Geo.km(lat, lon, to.lat, to.lon);
            nearest = Math.min(nearest, left);
            if (left > nearest + 90 || Geo.km(from.lat, from.lon, lat, lon) + left - way > Math.max(0.2 * way, 120)) return null;
        }
        return to;
    }
}
