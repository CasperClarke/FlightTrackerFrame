package com.flightframe;

/**
 * A crew coming back to earth. The launch list tells when and roughly where they land. How they get there is worked out
 * from the tilt of their orbit and the usual times: about 13 minutes from the first air to the ground.
 */
final class Homecoming {
    String id = "", title = "", place = "", ship = "", where = "";
    long lands;
    boolean exact, american, water, practice;
    double lat, lon, course;  // course: the way it arrives.
    private double tilt;

    /** The clock where it lands, or null. */
    Times.Zone zone() { return Times.at(lat, lon); }

    static final int LEAD = 20 * 60, AIR = 13 * 60, CHUTES = 5 * 60, AFTER = 90;  // Seconds before landing, and after.
    private static final double AIR_KM = 2400, FAST = 7.6;

    // What the place is called in the list, how to say it, where it is, and whether that is water.
    private static final Object[][] PLACES = {{"White Sands", "in New Mexico", 32.94, -106.42, false}, {"Dongfeng|Jiuquan|Inner Mongolia", "in Inner Mongolia", 41.6, 100.1, false}, {"Kazakh", "in Kazakhstan", 47.4, 69.6, false},
        {"San Diego|Pacific|California", "off California", 32.6, -118.3, true}, {"Gulf|Pensacola|Tallahassee|Panama City", "in the Gulf, off Florida", 29.7, -86.2, true}, {"Atlantic|Jacksonville|Daytona|Cape Canaveral", "off Florida's east coast", 29.6, -80.6, true}, {"Kennedy", "in Florida", 28.61, -80.69, false}};
    // Ships with crews, how to call them, the tilt of their orbits, and whether they are American.
    private static final Object[][] SHIPS = {{"Crew-\\d|Crew Dragon|Ax-\\d|Axiom|Polaris|Vast", "Crew Dragon", 51.6, true}, {"Starliner", "Starliner", 51.6, true}, {"Orion|Artemis", "Orion", 33.0, true}, {"Soyuz MS", "Soyuz", 51.6, false}, {"Shenzhou", "Shenzhou", 41.5, false}, {"Gaganyaan", "Gaganyaan", 51.5, false}};

    private static boolean fits(Object pattern, String s) { return java.util.regex.Pattern.compile((String) pattern).matcher(s).find(); }

    /** False when it isn't a crew, or nobody knows where they land. */
    boolean settle() {
        for (String[] f : Tables.of("crew")) if (ship.isEmpty() && fits(f[0], title)) { ship = f[1]; tilt = Double.parseDouble(f[2]); american = Tables.yes(f[3]); }
        for (Object[] s : SHIPS) if (ship.isEmpty() && fits(s[0], title)) { ship = (String) s[1]; tilt = (Double) s[2]; american = (Boolean) s[3]; }
        if (ship.isEmpty()) { ship = Craft.named(title, "chutes", true); tilt = 51.6; }  // One that the livery file brought.
        for (String[] f : Tables.of("place")) if (where.isEmpty() && fits(f[0], place)) { where = f[1]; lat = Double.parseDouble(f[2]); lon = Double.parseDouble(f[3]); water = Tables.yes(f[4]); }
        for (Object[] p : PLACES) if (where.isEmpty() && fits(p[0], place)) { where = (String) p[1]; lat = (Double) p[2]; lon = (Double) p[3]; water = (Boolean) p[4]; }
        arrive(null);
        return !ship.isEmpty() && !where.isEmpty() && lands > 0;
    }

    /** Which of the two ways over the place its orbit takes then. station: the orbit it comes from, if known. */
    void arrive(Orbit station) {
        double t = Math.toRadians(station == null ? tilt : station.tilt), sin = Math.max(-1, Math.min(1, Math.cos(t) / Math.cos(Math.toRadians(lat)))), north = Math.toDegrees(Math.asin(sin));
        boolean up = true;
        if (station != null) {
            double here = Math.toRadians(lon) + Orbit.turned(lands), side = Math.asin(Math.max(-1, Math.min(1, Math.tan(Math.toRadians(lat)) / Math.tan(t)))), node = station.node(lands);
            up = off(here - side - node) <= off(here - (Math.PI - side) - node);
        }
        course = up ? north : 180 - north;
    }

    private static double off(double a) { return Math.abs(Math.IEEEremainder(a, 2 * Math.PI)); }

    double left(long now) { return (lands - now) / 1000.0; }
    boolean on(long now) { double t = left(now); return exact && t <= LEAD && t > -AFTER; }

    private static double far(double left) {
        if (left <= CHUTES) return 0;
        if (left >= AIR) return AIR_KM + FAST * (left - AIR);
        double span = AIR - CHUTES;
        return AIR_KM * Math.pow((left - CHUTES) / span, FAST * span / AIR_KM);
    }

    private static double high(double left) {
        if (left <= 0) return 0;
        if (left <= CHUTES) return 8 * left / CHUTES;
        if (left >= AIR) return Math.min(400, 120 + (left - AIR) * 0.3);
        return 8 + 112 * Math.pow((left - CHUTES) / (AIR - CHUTES), 0.9);
    }

    /** The place this many km before the landing. */
    private double[] before(double km) {
        double d = km / 6371, a = Math.toRadians(lat), b = Math.toRadians(course + 180), la = Math.asin(Math.sin(a) * Math.cos(d) + Math.cos(a) * Math.sin(d) * Math.cos(b));
        double lo = Math.toRadians(lon) + Math.atan2(Math.sin(b) * Math.sin(d) * Math.cos(a), Math.cos(d) - Math.sin(a) * Math.sin(la));
        return new double[] {Math.toDegrees(la), (Math.toDegrees(lo) + 540) % 360 - 180};
    }

    Launch.Spot at(double left) {
        Launch.Spot s = new Launch.Spot();
        double[] p = before(far(left)), on = before(Math.max(0, far(left) - 5));
        s.lat = p[0]; s.lon = p[1]; s.high = high(left);
        s.course = far(left) < 5 ? course : Geo.bearing(p[0], p[1], on[0], on[1]);
        s.fast = left <= 0 ? 0 : Math.hypot(far(left + 0.5) - far(left - 0.5), high(left + 0.5) - high(left - 0.5));
        return s;
    }

    Object[][] steps() { return new Object[][] {{"Meets the air", (double) AIR}, {"Parachutes open", (double) CHUTES}, {water ? "Splashdown" : "Landing", 0.0}}; }
}
