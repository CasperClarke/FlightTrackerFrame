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
