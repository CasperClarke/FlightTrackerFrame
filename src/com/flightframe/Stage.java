package com.flightframe;

/**
 * What an aircraft is doing, as far as its landing gear and lights go by it: worked out from its height above the nearest
 * airport, its speed and its climb. Asks nobody.
 */
final class Stage {
    static final int PARKED = 0, TAXI = 1, RUNWAY = 2, TAKEOFF = 3, LOW = 4, HIGH = 5, FINAL = 6;  // LOW and HIGH: flying below 10,000 feet, and above.
    private static final long STOPPED_MS = 60000;  // Standing for less than this is waiting its turn to go on.

    private int now = -1, away;
    private long fixAt = -1, movedAt = -1;
    private boolean came;  // It was on final approach last time it flew.
    float beam;            // How much of its light ahead shows on the map: comes on and goes off softly.

    /** The wheels are down. */
    static boolean down(int stage) { return stage < LOW || stage == FINAL; }
    static boolean running(int stage) { return stage != PARKED; }
    static boolean beacon(int stage) { return stage != PARKED; }
    static boolean strobes(int stage) { return stage > TAXI; }
    static boolean landing(int stage) { return stage > TAXI && stage != HIGH; }
    static boolean taxi(int stage) { return down(stage) && stage != PARKED; }

    /** On final approach, and after touching down until it has slowed. */
    static boolean arriving(Plane p, Airports airports) {
        int now = of(p, airports);
        return now == FINAL || now == RUNWAY && p.stage.came;
    }

    /** Only looks again when there is a new report. Main thread. */
    static int of(Plane p, Airports airports) {
        Stage s = p.stage;
        if (s.fixAt == p.fixAt || airports == null && !p.ground) return s.now < 0 ? air(p) : s.now;
        s.fixAt = p.fixAt;
        if (p.ground) {
            boolean moves = p.speedKt >= 3;
            if (moves || s.now > TAXI) s.movedAt = p.fixAt;  // It may have just landed.
            s.away = 0;
            if (p.speedKt < 45) s.came = false;
            return s.now = p.speedKt >= 45 ? RUNWAY : moves || s.movedAt >= 0 && p.fixAt - s.movedAt < STOPPED_MS ? TAXI : PARKED;
        }
        s.movedAt = -1;
        int next = s.flying(p, airports);
        // One odd report, as from a small plane going round the pattern, doesn't take the wheels up.
        if (next >= LOW && next != FINAL && s.now >= 0 && down(s.now) && s.now != PARKED && ++s.away < 2) return s.now;
        s.away = 0;
        s.came = next == FINAL;
        return s.now = next;
    }

    static final float TILT = 5;

    /** How far its side view is tilted, in degrees, nose up above 0: by how fast it climbs or comes down. Quick to show at first, never much. */
    static float tilt(Plane p) {
        if (p.ground || Float.isNaN(p.climbFpm) || p.type.equals("BALL")) return 0;
        float fast = Math.abs(p.climbFpm) - 200;  // Less than that is flying level.
        return fast <= 0 ? 0 : Math.copySign(TILT * (float) Math.sqrt(Math.min(1, fast / 2300)), p.climbFpm);
    }

    private static final long WAITING_MS = 2 * 60000;

    /**
     * Whether to call it taxiing. Only one that says itself that it is on the ground, below takeoff speed. In line for the runway many
     * stand for over a minute, so the words wait longer than the lights. Trucks report like aircraft, in the categories that begin with C.
     */
    static boolean taxiing(Plane p, Airports airports, long now) {
        return aircraftDown(p) && of(p, airports) != RUNWAY && p.stage.movedAt >= 0 && now - p.stage.movedAt < WAITING_MS;
    }

    /** The same by a single report, for one that a search found: its reports have no time of their own. */
    static boolean taxiing(Plane p) { return aircraftDown(p) && p.speedKt >= 3 && p.speedKt < 45; }

    private static boolean aircraftDown(Plane p) { return p.ground && !p.guessed && !p.category.startsWith("C"); }

    private static int air(Plane p) { return p.altFt < 10000 ? LOW : HIGH; }

    static final double SHORT_KM = 6, SHORT_FT = 1000;

    /**
     * The field it is about to touch down at, or null: only when it is low, close, coming down, pointed there, and no other field will do
     * about as well. Should it go quiet now, that is where it landed. likely: where its flight goes, or null.
     */
    static Airports.Airport shortFinal(Plane p, Airports airports, Airports.Airport likely) {
        if (p.ground || Float.isNaN(p.altFt) || Float.isNaN(p.trackDeg) || p.altFt > 16000) return null;
        Airports.Airport a = Route.landing(airports, p.lat, p.lon, p.altFt, p.trackDeg, Route.airline(p.callsign), likely);
        if (a == null) return null;
        double high = p.altFt - a.elevation;
        if (high > SHORT_FT || !(p.climbFpm < (high < 350 ? 300 : -200))) return null;  // Leveling off just above the runway.
        double km = Geo.km(p.lat, p.lon, a.lat, a.lon);
        // Over the runway the middle of the field may already lie beside it or behind.
        return km < 1.5 || km <= SHORT_KM && Math.abs((Geo.bearing(p.lat, p.lon, a.lat, a.lon) - p.trackDeg + 540) % 360 - 180) < 40 ? a : null;
    }

    static final double VALLEY_KM = 45, AHEAD_KM = 70;
    private static final int HIGH_FT = 3500, STRIP_KT = 170;

    /**
     * The field it was coming down to, or null, for one that goes quiet too far out for shortFinal. Among mountains the last that is
     * heard can be 7,000 to 10,000 feet above the field, level, and pointed past it. So this only asks whether it had begun to come down and
     * whether one field is the clear choice, and it counts only after minutes without a word. likely: as above. top: the highest it was.
     *
     * In lower country that choice is seldom right: with private flights of 29 December 2026 cut off on the way down, 100 of 161 came
     * down more than 32 km from the field it named. There the aircraft has to be pointed at the field instead.
     */
    static Airports.Airport valley(Plane p, Airports airports, Airports.Airport likely, float top) {
        if (p.ground || p.wide || Float.isNaN(p.altFt) || !(top - p.altFt > 3000 || p.climbFpm < -300) || p.climbFpm > 500) return null;
        if (likely != null) return reaches(p, likely, Geo.km(p.lat, p.lon, likely.lat, likely.lon)) ? likely : null;
        final double[] two = {Double.MAX_VALUE, Double.MAX_VALUE};
        final boolean large = p.category.equals("A3") || p.category.equals("A4") || p.category.equals("A5");  // Airliners.
        final int small = Route.airline(p.callsign) ? 25 : 10;  // Hired jets have such flight numbers too, and do use strips.
        Airports.Airport a = airports.best(p.lat, p.lon, VALLEY_KM + 10, true, (b, km) -> {
            double s = !reaches(p, b, km) || large && b.small() ? Double.NaN : km + (b.small() ? small : b.kind == 'N' ? 3 : 0);
            if (s < two[0]) { two[1] = two[0]; two[0] = s; } else if (s < two[1]) two[1] = s;
            return s;
        });
        return a == null || two[1] - two[0] < 8 || a.elevation < HIGH_FT ? ahead(p, airports) : a;
    }

    /**
     * The only field right ahead of it, or null. With the same flights, 53 of 59 came down within 32 km of it, but only 20 at the field
     * itself. So this is only good for saying near where.
     */
    private static Airports.Airport ahead(Plane p, Airports airports) {
        if (Float.isNaN(p.trackDeg)) return null;
        final int[] beside = {0};
        final boolean fast = !(p.speedKt <= STRIP_KT);  // No strip is long enough. The last report often lacks the speed.
        Airports.Airport a = airports.best(p.lat, p.lon, AHEAD_KM, true, (b, km) -> {
            double off = Math.abs((Geo.bearing(p.lat, p.lon, b.lat, b.lon) - p.trackDeg + 540) % 360 - 180), side = km * Math.sin(Math.toRadians(Math.min(90, off)));
            if (fast && b.small() || !lowEnough(p, b, km) || off > 8 && !(off < 40 && side < 4.5)) return Double.NaN;
            beside[0]++;
            return off;
        });
        if (beside[0] != 1) return null;
        double km = Geo.km(p.lat, p.lon, a.lat, a.lon), off = Math.abs((Geo.bearing(p.lat, p.lon, a.lat, a.lon) - p.trackDeg + 540) % 360 - 180);
        return off <= 3 || off < 30 && km * Math.sin(Math.toRadians(off)) < 1.5 ? a : null;
    }

    private static boolean reaches(Plane p, Airports.Airport a, double km) {
        return km <= VALLEY_KM && lowEnough(p, a, km);
    }

    private static boolean lowEnough(Plane p, Airports.Airport a, double km) {
        double high = p.altFt - a.elevation;
        return high > -500 && high < Math.min(11000, 260 * km + 3000);
    }

    /** It has landed, though no report says so. */
    void touchDown() { now = PARKED; came = false; movedAt = -1; }

    private int flying(final Plane p, Airports airports) {
        if (!(p.altFt < 17000)) return HIGH;  // No airport is as high as that.
        // Of those close together the larger one is the more likely.
        Airports.Airport a = airports.best(p.lat, p.lon, 16, true, (b, km) -> p.altFt < b.elevation - 400 ? Double.NaN : km + (b.kind == 'L' ? 0 : b.kind == 'M' ? 4 : 7));
        if (a == null) return air(p);
        double km = Geo.km(p.lat, p.lon, a.lat, a.lon);
        float high = p.altFt - a.elevation, climb = Float.isNaN(p.climbFpm) ? 0 : p.climbFpm;
        // This low the wheels are down, whatever the climb says: just after liftoff it still reads nothing.
        if (high < 350 && km < 7) return climb < -250 || now == FINAL && climb < 300 ? FINAL : TAKEOFF;
        if (climb > 300 && high < 600 && km < 8) return TAKEOFF;
        if (climb < -250 && high < 2200 && high < 260 * km + 500) return FINAL;
        return now == FINAL && climb < 300 && high < 2200 ? FINAL : air(p);  // Leveling off on the way down.
    }
}
