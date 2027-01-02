package com.flightframe;

import com.flightframe.Airports.Airport;
import java.util.List;

/**
 * Where an aircraft came from and where it is going, as far as that can be known.
 *
 * The departure is where its path left the ground. No free source says where a flight is really going: tables that go
 * by flight number are wrong about a third of the time. So the table's destination is only used, and only as "likely",
 * when the table also has the real departure and the aircraft has kept to a sensible course. On 846 flights that was
 * right 97% of the time by the departure alone, and on 507 US ones 99% with the course as well. Where the same number went
 * in the last two days comes before the table, and is treated the same way.
 */
final class Route {
    static final double LINER_KM = 25, OTHER_KM = 8;  // How far from the field a landing is recognized.
    static final int LIKELY = 0, LANDING = 1, LANDED = 2;
    Airport from, to;
    double tookOff;  // Unix seconds.
    int kind;
    double gone;     // Share of the way flown, 0 to 1; only with both ends.
    Airport missed;  // Where it was expected, when it is landing or has landed somewhere else.
    Airport strayed; // Where its flight number usually goes, when it has left the way there.
    double due;      // When it should land, in Unix seconds; 0 when that can't be told.
    double landed;   // When it landed, in Unix seconds; 0 when that isn't known.
    boolean guess;   // That it landed, and where, is only likely.
    String delays = "";        // What holds up flights to where it is going.

    /** Stands for all of it that can be seen: it is worked out every few seconds, mostly with the same result. */
    long showing() {
        long k = kind + (guess ? 7 : 0) + delays.hashCode();
        for (Airport a : new Airport[] {from, to, missed, strayed}) k = k * 31 + (a == null ? 0 : a.code.hashCode());
        for (double t : new double[] {tookOff, due, landed}) k = k * 31 + (long) (t / 60);
        return k * 31 + Math.round(gone * 300);
    }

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
     * path: the flight so far, newest last. history: where its number went lately, or null. table: airport codes the
     * flight number calls at, or null. altFt, climbFpm, course, speedKt, lat, lon: from the last report; NaN when unknown.
     */
    static Route work(List<Track.Fix> path, String callsign, History history, String[] table, Airports airports, boolean ground,
                      float altFt, float climbFpm, float course, float speedKt, String type, double lat, double lon, double now) {
        // Allegiant reuses its numbers so freely that its listings were wrong 3 times out of 5.
        String[][] listing = table == null || callsign.startsWith("AAY") ? NONE : new String[][] {table}, flown = history == null ? NONE : history.ways;
        Route r = work(path, callsign, flown, listing, airports, ground, altFt, climbFpm, course);
        if (r.from == null && r.to == null && !ground && !r.passing(flown, airports, altFt, course, lat, lon)) r.passing(listing, airports, altFt, course, lat, lon);
        if (r.from == null || r.to == null) return r;
        if (r.kind != LANDED) {
            double done = Geo.km(r.from.lat, r.from.lon, lat, lon), left = Geo.km(lat, lon, r.to.lat, r.to.lon);
            r.gone = done + left < 1 ? 0 : done / (done + left);
            r.due = r.landing(altFt, speedKt, type, left, now);
        }
        return r;
    }

    private static final String[][] NONE = {};

    /**
     * What was told about one flight, so that it stays. For one whose takeoff nobody heard it is only told high up, far from the
     * end and pointed there: without this it went away in the descent or in a turn. It holds until the aircraft clearly goes elsewhere.
     */
    static final class Known {
        private static final double DOWN_S = 300;
        private String callsign = "";
        private Airport from, to;
        private double nearest, downAt;  // How close it came to there, in km. Since when it is on the ground, in Unix seconds, or 0.
        private boolean landing;         // Where it goes was told by its descent alone.

        /** Takes in what was worked out now, and fills in what is missing there. */
        void keep(Route r, Plane p, Airports airports, double now) {
            if (!p.callsign.equals(callsign)) { callsign = p.callsign; from = to = null; downAt = 0; }
            if (p.ground) { if (downAt == 0) downAt = now; }
            else if (downAt > 0) { if (now - downAt > DOWN_S) from = to = null; downAt = 0; }  // Another flight by the same number.
            if (r.from != null && r.to != null) {
                if (r.kind == LANDED) return;
                if (to == null || !to.code.equals(r.to.code)) { nearest = Double.MAX_VALUE; landing = true; }
                from = r.from; to = r.to; landing &= r.kind == LANDING;
                nearest = Math.min(nearest, Geo.km(p.showLat, p.showLon, to.lat, to.lon));
                return;
            }
            if (to == null || r.strayed != null || r.from != null && apart(r.from, from) > 8) return;
            double left = Geo.km(p.showLat, p.showLon, to.lat, to.lon), done = Geo.km(from.lat, from.lon, p.showLat, p.showLon), way = apart(from, to);
            nearest = Math.min(nearest, left);
            if (left > nearest + (landing ? 30 : 90) || done + left - way > Math.max(0.2 * way, 120)) { from = to = null; return; }  // As in keeps().
            if (p.ground) {
                Airport at = onGround(airports, p.showLat, p.showLon);
                if (at == null) return;
                r.to = at;
                r.kind = LANDED;
                r.gone = 1;
            } else {
                boolean down = p.climbFpm < -200 && !Float.isNaN(p.altFt) && !Float.isNaN(p.trackDeg);
                Airport at = down ? landing(airports, p.showLat, p.showLon, p.altFt, p.trackDeg, airline(callsign), to) : null;
                r.to = at == null ? to : at;
                r.kind = at == null ? LIKELY : LANDING;
                r.gone = done + left < 1 ? 0 : done / (done + left);
                r.due = r.landing(p.altFt, p.speedKt, p.type, left, now);
            }
            if (r.from == null) { r.from = from; r.tookOff = 0; }
            if (apart(r.to, to) > 40) r.missed = to;
        }
    }

    /**
     * For one whose takeoff nobody heard. The listing then has to fit where it is now: close to the way from one airport to
     * the next, and pointed along it.
     */
    private boolean passing(String[][] ways, Airports airports, float altFt, float course, double lat, double lon) {
        if (Float.isNaN(altFt) || altFt < 10000 || Float.isNaN(course)) return false;
        Airport a = null, b = null;
        for (String[] w : ways) for (int i = 0; i + 1 < w.length; i++) {
            Airport x = airports.find(w[i]), y = airports.find(w[i + 1]);
            if (x == null || y == null) continue;
            double way = apart(x, y), done = Geo.km(x.lat, x.lon, lat, lon), left = Geo.km(lat, lon, y.lat, y.lon);
            double off = Math.abs((Geo.bearing(lat, lon, y.lat, y.lon) - course + 540) % 360 - 180);
            if (left < 60 || done + left - way > Math.max(0.08 * way, 50) || off > 35) continue;
            if (b != null) return false;  // Two answers are no answer.
            a = x; b = y;
        }
        if (b == null) return false;
        from = a; to = b;
        tookOff = 0;  // So far it was the time it was first heard.
        kind = LIKELY;
        return true;
    }

    // ------------------------------------------------------------ times

    private static final double APPROACH_MIN = 12, APPROACH_KM = 60;

    /** What slowing down and lining up to land adds to the straight way at this speed, in minutes, from so far out. Most of it is in the last 100 km. */
    static double extra(double leftKm) { return APPROACH_MIN * (1 - Math.exp(-leftKm / APPROACH_KM)); }

    /** Airliners and business jets, by the code of their type. */
    private static final java.util.regex.Pattern JET = java.util.regex.Pattern.compile("A(19N|2[01]N|3\\d\\d|30B|3ST|35K|124|J27)|B(7\\w\\w|3[789X]M|46\\d|CS\\d|LCF)|C(919|RJ\\w|25\\w|5[0-9]\\w|6[58]\\w|7[05]0|L30|L35|L60|17)|DC[89]\\w|DC10|"
            + "E(13\\d|14\\d|17\\d|19\\d|2[79]\\d|35L|45X|75\\w|5[05]P|5[45]\\d)|F(100|70|2TH|900|A[5-8]X|A10|A20|A50|A6X)|G(150|200|280|ALX|A[4-8]C|L[5-7]T|LEX|LF\\d)|H(25\\w|A4T|DJT)|IL\\d\\w|LJ\\d\\d|MD[189]\\d|PC24|RJ\\w\\w|SU95|T204");

    /**
     * When it should be down, or 0. On 250 flights of a day in December half of these times were within 4 minutes, short
     * flights and long ones alike. Mixing in how long the flight took last time made it worse.
     */
    private double landing(float altFt, float speedKt, String type, double leftKm, double now) {
        // Still climbing: it will be going faster. One that is so slow may be a propeller aircraft that stays so, or a jet that has just left the runway.
        double kmh = speedKt * 1.852 < 700 && altFt < 25000 && leftKm > 400 && gone < 0.5 && (speedKt > 250 || type != null && JET.matcher(type).matches()) ? 780 : speedKt * 1.852;
        return kmh > 150 ? now + leftKm / kmh * 3600 + extra(leftKm) * 60 : 0;
    }

    /** When an aircraft that isn't on the card should be down, from where it is and the airports it flies between, or 0. */
    static double due(Plane p, Airport from, Airport to, double now) {
        if (to == null || !p.airborne()) return 0;
        Route r = new Route();
        double left = Geo.km(p.showLat, p.showLon, to.lat, to.lon), done = from == null ? left : Geo.km(from.lat, from.lon, p.showLat, p.showLon);
        r.gone = done + left < 1 ? 0 : done / (done + left);
        return r.landing(p.altFt, p.speedKt, p.type, left, now);
    }

    /** It went quiet just before it touched down here. at: when that must have been, in Unix seconds. */
    void downAt(Airport field, double at) { to = field; kind = LANDED; gone = 1; due = 0; landed = at; strayed = null; }

    interface Clock { String at(double unixSeconds); }

    /** Something about the flight is out of the ordinary. */
    boolean odd() { return missed != null || strayed != null; }

    /** One line on how the flight is doing, or "". */
    String note(Clock clock) {
        if (missed != null) return "This flight usually goes to " + missed.shown();
        if (strayed != null) return "Off the usual way to " + strayed.shown();
        String when = kind == LANDED && landed > 0 ? (guess ? "Probably landed " : "Landed ") + clock.at(landed) : due == 0 ? "" : "Expected " + clock.at(Math.round(due / 300) * 300);  // An estimate, and it shouldn't flicker.
        return when + (when.isEmpty() || delays.isEmpty() ? "" : " \u00b7 ") + delays;
    }

    /** From its path, and where its number went lately or is listed to go. */
    private static Route work(List<Track.Fix> path, String callsign, String[][] flown, String[][] listing, Airports airports, boolean ground,
                      float altFt, float climbFpm, float course) {
        Route r = new Route();
        int n = path.size(), start = -1;
        if (n < 2) return r;
        // The last time it left the ground. Before that is an earlier flight.
        for (int i = n - 1; i > 0 && start < 0; i--) {
            Track.Fix a = path.get(i - 1), b = path.get(i);
            if (b.alt > 0 && (a.alt == 0 || (b.t - a.t > 1800 && Track.above(a, airports) < 5000))) start = a.alt == 0 && b.t - a.t < 1800 ? i - 1 : i;
        }
        if (start < 0) start = 0;
        if (path.get(Math.min(n - 1, start + 1)).alt == 0) return r;  // Hasn't left yet.
        final boolean liner = airline(callsign);
        final Track.Fix first = path.get(start);
        final double lat = Geo.lat(first.y), lon = Geo.lon(first.x);
        if (first.alt == 0) r.from = onGround(airports, lat, lon);
        else if (liner && Track.above(first, airports) <= 7000) r.from = airborne(airports, lat, lon, first.alt);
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
            Airport meant = listed(r.from, flown, listing, airports);
            if (r.to != null && meant != null && apart(r.to, meant) > 40) r.missed = meant;
            return r;
        }
        final Airport listed = listed(r.from, flown, listing, airports);
        final Airport likely = listed != null && keeps(r.from, listed, path, start) ? listed : null;
        if (climbFpm < -200 && !Float.isNaN(altFt) && !Float.isNaN(course) && last.t - r.tookOff > 480) {
            r.to = landing(airports, nowLat, nowLon, altFt, course, liner, likely);
            r.kind = LANDING;
        }
        if (r.to == null) { r.to = likely; r.kind = LIKELY; r.strayed = likely == null ? listed : null; }
        else if (listed != null && apart(r.to, listed) > 40) r.missed = listed;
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

    /** Where a flight from here goes, or null: where it went lately, else what the listing says. */
    private static Airport listed(Airport from, String[][] flown, String[][] listing, Airports airports) {
        Airport to = listed(from, flown, airports);
        return to != null ? to : listed(from, listing, airports);
    }

    private static Airport listed(Airport from, String[][] ways, Airports airports) {
        if (from == null) return null;
        Airport to = null;
        for (String[] w : ways) for (int i = 0; i + 1 < w.length; i++) {
            Airport a = airports.find(w[i]);
            if (a == null || apart(a, from) > 8) continue;
            Airport b = airports.find(w[i + 1]);
            if (b == null || (to != null && !to.code.equals(b.code))) return null;  // Two answers are no answer.
            to = b;
        }
        return to;
    }

    private static double apart(Airport a, Airport b) { return Geo.km(a.lat, a.lon, b.lat, b.lon); }

    /** An aircraft going somewhere else sooner or later strays from the way there. */
    private static boolean keeps(Airport from, Airport to, List<Track.Fix> path, int start) {
        double way = Geo.km(from.lat, from.lon, to.lat, to.lon), nearest = Double.MAX_VALUE;
        for (int i = start; i < path.size(); i++) {
            double lat = Geo.lat(path.get(i).y), lon = Geo.lon(path.get(i).x);
            double left = Geo.km(lat, lon, to.lat, to.lon);
            nearest = Math.min(nearest, left);
            if (left > nearest + 90 || Geo.km(from.lat, from.lon, lat, lon) + left - way > Math.max(0.2 * way, 120)) return false;
        }
        return true;
    }
}
