package com.flightframe;

/**
 * The last half minute of a landing, for the time between two reports. Near the ground few antennas hear an aircraft: on twelve landings
 * at six airports on January 2, 2027, it took 30 seconds from the last report in the air to the first on the ground, and some showed
 * 60 knots or more too much all that time. So it goes on coming down as it did, touches down, and brakes as airliners usually do,
 * until it is heard again. Only for what is drawn and read: landings are told and written down as before. Asks nobody.
 */
final class Touchdown {
    private static final float BRAKE = 2.3f, ROLL = 1, SLOW_KT = 30;  // Knots a second, down to SLOW_KT and from there. Fits those landings best.
    private static final float HIGH_FT = 1000, FLARE_FT = 150, SINK_FPM = 300;
    private static final double LONGEST_S = 90;

    final Airports.Airport field;  // Null for one that has said itself that it is on the ground.
    final long airMs, endMs;       // From its report until it touches down, and until it stands.
    private final float kt, high, feet;
    private final double slowS, standS;  // How long it brakes, and how long it then rolls out.

    private Touchdown(Airports.Airport field, double airS, float kt, float feet) {
        this.field = field; this.kt = kt; this.feet = feet;
        airMs = (long) (airS * 1000);
        high = field == null ? 0 : Math.max(0, feet - field.elevation);
        slowS = Math.max(0, kt - SLOW_KT) / BRAKE;
        standS = Math.min(kt, SLOW_KT) / ROLL;
        endMs = airMs + (long) ((slowS + standS) * 1000);
    }

    /** Its speed so long after the report. */
    float kt(long ms) {
        double s = (ms - airMs) / 1000.0;
        if (s <= 0) return kt;
        return (float) Math.max(0, s < slowS ? kt - BRAKE * s : Math.min(kt, SLOW_KT) - ROLL * (s - slowS));
    }

    /** How far it has gone by then, in nautical miles. */
    double nm(long ms) {
        double s = Math.max(0, ms) / 1000.0, air = Math.min(s, airMs / 1000.0), brakes = Math.min(slowS, s - air), rolls = Math.min(standS, s - air - brakes);
        return (kt * (air + brakes) - BRAKE * brakes * brakes / 2 + Math.min(kt, SLOW_KT) * rolls - ROLL * rolls * rolls / 2) / 3600;
    }

    /** Its height above the sea by then, while it is in the air. */
    float feet(long ms) { return feet - high * Math.max(0, Math.min(1, airMs == 0 ? 1 : ms / (float) airMs)); }

    /** Whether it is landing by its newest report, and how, or null. Its height has to be corrected already. */
    static Touchdown of(final Plane p, Airports airports) {
        if (!p.coming || p.wide || p.downAt > 0 || Float.isNaN(p.trackDeg) || !GoArounds.can(p.category)) return null;
        if (p.ground) return p.speedKt >= Plane.SLOW_KT ? new Touchdown(null, 0, p.speedKt, 0) : null;
        if (airports == null || !(p.altFt < 16000) || !(p.speedKt >= 40 && p.speedKt <= 200) || p.climbFpm > SINK_FPM) return null;
        final boolean sinks = p.climbFpm < -200;
        Airports.Airport a = airports.best(p.lat, p.lon, 8, true, (b, km) -> {
            float high = p.altFt - b.elevation;
            if (high < -300 || high > (sinks ? HIGH_FT : FLARE_FT)) return Double.NaN;
            double s = air(p, b);
            if (s > LONGEST_S) return Double.NaN;
            // It has to come down on the field. The runways of large ones reach far from the listed middle.
            double go = p.speedKt * s / 3600 / 60, way = Math.toRadians(p.trackDeg);
            double off = Geo.km(p.lat + go * Math.cos(way), p.lon + go * Math.sin(way) / Math.max(0.05, Math.cos(Math.toRadians(p.lat))), b.lat, b.lon);
            if (off > (b.kind == 'L' ? 6 : b.kind == 'M' ? 3.5 : b.kind == 'N' ? 2.5 : 1.5)) return Double.NaN;
            return off + (b.kind == 'L' ? 0 : b.kind == 'M' ? 1 : b.kind == 'N' ? 2 : 3);
        });
        return a == null ? null : new Touchdown(a, air(p, a), p.speedKt, p.altFt);
    }

    /** Seconds until it touches down there. */
    private static double air(Plane p, Airports.Airport a) {
        return Math.max(2, (p.altFt - a.elevation) / Math.max(SINK_FPM, Float.isNaN(p.climbFpm) ? 0 : -p.climbFpm) * 60);
    }

    /** Small aircraft often never say that they are on the ground: one that is slow, at an airfield and about as high as that, is. */
    static boolean rests(Plane p, Airports airports) {
        if (p.ground || p.wide || airports == null || p.airborne() || Float.isNaN(p.altFt)) return false;
        return airports.best(p.lat, p.lon, 4, true, (b, km) -> Math.abs(p.altFt - b.elevation) < FLARE_FT ? km : Double.NaN) != null;
    }
}
