package com.flightframe;

import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;

/**
 * Santa's way around the world on Christmas Eve: he reaches each place just after midnight there, from the first islands
 * to see the 25th to the last. The route is made here, so it needs no connection and no looking after. He also comes by the home of
 * the frame. Times are clock milliseconds.
 */
final class Santa {
    /** One place on the way. home: where the frame is. */
    static final class Stop {
        final String name;
        final double x, y;   // On the map, x going on past 1 so that the way never jumps.
        final long at;
        final boolean home;
        Stop(String name, double x, double y, long at, boolean home) { this.name = name; this.x = x; this.y = y; this.at = at; this.home = home; }
    }

    private static final long HOUR = 3600000, DAY = 24 * HOUR;
    static final double PRESENTS = 2.2e9;  // A guess at how many children there are.
    private static final double POLE = 84;   // The flat map ends at 85.

    // Name, latitude, longitude, hours ahead of UTC in December.
    private static final Object[][] PLACES = {
        {"Kiritimati", 1.87, -157.43, 14.0}, {"Samoa", -13.83, -171.76, 13.0}, {"Tonga", -21.14, -175.20, 13.0}, {"Auckland", -36.85, 174.76, 13.0},
        {"Wellington", -41.29, 174.78, 13.0}, {"Fiji", -18.14, 178.44, 12.0}, {"Kamchatka", 53.02, 158.65, 12.0}, {"Hobart", -42.88, 147.33, 11.0},
        {"Sydney", -33.87, 151.21, 11.0}, {"Melbourne", -37.81, 144.96, 11.0}, {"Brisbane", -27.47, 153.03, 10.0}, {"Guam", 13.44, 144.79, 10.0}, {"Vladivostok", 43.12, 131.89, 10.0},
        {"Tokyo", 35.68, 139.69, 9.0}, {"Sapporo", 43.06, 141.35, 9.0}, {"Seoul", 37.57, 126.98, 9.0},
        {"Beijing", 39.90, 116.40, 8.0}, {"Shanghai", 31.23, 121.47, 8.0}, {"Hong Kong", 22.32, 114.17, 8.0}, {"Manila", 14.60, 120.98, 8.0}, {"Singapore", 1.35, 103.82, 8.0}, {"Perth", -31.95, 115.86, 8.0},
        {"Jakarta", -6.21, 106.85, 7.0}, {"Bangkok", 13.76, 100.50, 7.0}, {"Hanoi", 21.03, 105.85, 7.0}, {"Novosibirsk", 55.03, 82.92, 7.0},
        {"Dhaka", 23.81, 90.41, 6.0}, {"Kathmandu", 27.72, 85.32, 5.75}, {"Delhi", 28.61, 77.21, 5.5}, {"Mumbai", 19.08, 72.88, 5.5}, {"Colombo", 6.93, 79.86, 5.5},
        {"Karachi", 24.86, 67.01, 5.0}, {"Tashkent", 41.30, 69.24, 5.0}, {"Dubai", 25.20, 55.27, 4.0}, {"Tbilisi", 41.72, 44.83, 4.0},
        {"Moscow", 55.76, 37.62, 3.0}, {"Istanbul", 41.01, 28.98, 3.0}, {"Baghdad", 33.31, 44.37, 3.0}, {"Nairobi", -1.29, 36.82, 3.0}, {"Madagascar", -18.88, 47.51, 3.0},
        {"Cape Town", -33.92, 18.42, 2.0}, {"Johannesburg", -26.20, 28.05, 2.0}, {"Cairo", 30.04, 31.24, 2.0}, {"Bethlehem", 31.70, 35.20, 2.0}, {"Athens", 37.98, 23.73, 2.0}, {"Kyiv", 50.45, 30.52, 2.0}, {"Helsinki", 60.17, 24.94, 2.0},
        {"Stockholm", 59.33, 18.07, 1.0}, {"Berlin", 52.52, 13.40, 1.0}, {"Rome", 41.90, 12.50, 1.0}, {"Paris", 48.86, 2.35, 1.0}, {"Madrid", 40.42, -3.70, 1.0}, {"Lagos", 6.52, 3.38, 1.0},
        {"Accra", 5.60, -0.19, 0.0}, {"Dakar", 14.72, -17.47, 0.0}, {"Lisbon", 38.72, -9.14, 0.0}, {"London", 51.51, -0.13, 0.0}, {"Dublin", 53.35, -6.26, 0.0}, {"Reykjavik", 64.15, -21.94, 0.0},
        {"Cape Verde", 14.93, -23.51, -1.0}, {"Nuuk", 64.18, -51.72, -2.0}, {"Rio de Janeiro", -22.91, -43.17, -3.0}, {"Buenos Aires", -34.60, -58.38, -3.0}, {"Santiago", -33.45, -70.67, -3.0},
        {"La Paz", -16.50, -68.15, -4.0}, {"Caracas", 10.48, -66.90, -4.0}, {"Puerto Rico", 18.47, -66.11, -4.0}, {"Halifax", 44.65, -63.58, -4.0}, {"St. John's", 47.56, -52.71, -3.5},
        {"Montreal", 45.50, -73.57, -5.0}, {"Boston", 42.36, -71.06, -5.0}, {"New York", 40.71, -74.01, -5.0}, {"Washington", 38.91, -77.04, -5.0}, {"Atlanta", 33.75, -84.39, -5.0}, {"Miami", 25.76, -80.19, -5.0}, {"Lima", -12.05, -77.04, -5.0}, {"Detroit", 42.33, -83.05, -5.0},
        {"Chicago", 41.88, -87.63, -6.0}, {"Dallas", 32.78, -96.80, -6.0}, {"New Orleans", 29.95, -90.07, -6.0}, {"Mexico City", 19.43, -99.13, -6.0}, {"Winnipeg", 49.90, -97.14, -6.0},
        {"Denver", 39.74, -104.99, -7.0}, {"Calgary", 51.05, -114.07, -7.0}, {"Phoenix", 33.45, -112.07, -7.0}, {"Los Angeles", 34.05, -118.24, -8.0}, {"San Francisco", 37.77, -122.42, -8.0}, {"Seattle", 47.61, -122.33, -8.0},
        {"Anchorage", 61.22, -149.90, -9.0}, {"Honolulu", 21.31, -157.86, -10.0}, {"Pago Pago", -14.28, -170.70, -11.0}};

    final List<Stop> stops = new ArrayList<>();
    final long eve, from, until;
    final Stop home;  // null when no home is set.

    /** eve: midnight UTC at the start of December 24. */
    Santa(long eve, double homeLat, double homeLon, boolean hasHome, TimeZone zone) {
        List<Object[]> left = new ArrayList<>();
        for (Object[] p : PLACES) {
            // Home has its own stop, and a town close to it would only be in the way.
            if (!hasHome || Geo.km((Double) p[1], (Double) p[2], homeLat, homeLon) > 40) left.add(p);
        }
        if (hasHome) left.add(new Object[] {null, homeLat, homeLon, zone.getOffset(eve + DAY) / (double) HOUR});
        double x = Geo.x(-160), y = Geo.y(POLE);
        this.eve = eve;
        from = eve + DAY - 15 * HOUR;
        stops.add(new Stop("the North Pole", x, y, from, false));
        Stop own = null;
        while (!left.isEmpty()) {
            double ahead = -99, after = -99;
            for (Object[] p : left) ahead = Math.max(ahead, (Double) p[3]);
            List<Object[]> now = new ArrayList<>();
            for (Object[] p : left) if ((Double) p[3] == ahead) now.add(p); else after = Math.max(after, (Double) p[3]);
            left.removeAll(now);
            long begins = eve + DAY - Math.round(ahead * HOUR);
            double span = Math.min(1, after == -99 ? 1 : ahead - after) * HOUR;
            int n = now.size();
            for (int i = 0; i < n; i++) {  // The nearest one next.
                Object[] best = null;
                double least = 9;
                for (Object[] p : now) {
                    double d = Math.hypot(ahead(x, Geo.x((Double) p[2])) - x, Geo.y((Double) p[1]) - y);
                    if (d < least) { least = d; best = p; }
                }
                now.remove(best);
                x = ahead(x, Geo.x((Double) best[2]));
                y = Geo.y((Double) best[1]);
                Stop s = new Stop(best[0] == null ? "your place" : (String) best[0], x, y, begins + Math.round(span * (i + 0.5) / n), best[0] == null);
                if (s.home) own = s;
                stops.add(s);
            }
        }
        home = own;
        Stop last = stops.get(stops.size() - 1);
        until = last.at + 2 * HOUR;
        stops.add(new Stop("the North Pole", x, Geo.y(POLE), until, false));
    }

    /** The same place on the map, the short way round from there. */
    private static double ahead(double from, double x) { return x - Math.rint(x - from); }

    /** The Christmas Eve that is on or comes next: midnight UTC at the start of December 24. */
    static long eve(long now) {
        java.util.Calendar c = java.util.Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        c.setTimeInMillis(now - 2 * DAY);  // The way ends on the 25th.
        int year = c.get(java.util.Calendar.YEAR);
        c.clear();
        c.set(year, java.util.Calendar.DECEMBER, 24);
        if (c.getTimeInMillis() + 2 * DAY < now) { c.clear(); c.set(year + 1, java.util.Calendar.DECEMBER, 24); }
        return c.getTimeInMillis();
    }

    boolean on(long t) { return t >= from && t < until; }

    /** The stop he is on his way to. */
    Stop next(long t) {
        for (Stop s : stops) if (s.at > t) return s;
        return stops.get(stops.size() - 1);
    }

    /** The one he comes from. */
    Stop last(long t) { return stops.get(Math.max(0, stops.indexOf(next(t)) - 1)); }

    /** Where he is on the map: x from 0 to 1, and y. */
    double[] at(long t) {
        Stop a = last(t), b = next(t);
        double k = b.at == a.at ? 1 : Math.max(0, Math.min(1, (t - a.at) / (double) (b.at - a.at)));
        k = k * k * (3 - 2 * k);  // Slower at the stops, for the chimneys.
        double x = a.x + (b.x - a.x) * k;
        return new double[] {x - Math.floor(x), a.y + (b.y - a.y) * k};
    }

    /** Whether he is flying to the left. */
    boolean leftward(long t) { return next(t).x < last(t).x; }

    long presents(long t) {
        long first = stops.get(1).at, end = stops.get(stops.size() - 2).at;
        return Math.round(PRESENTS * Math.max(0, Math.min(1, (t - first) / (double) (end - first))));
    }
}
