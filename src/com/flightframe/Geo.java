package com.flightframe;

/** Web Mercator and great-circle helpers. World coordinates run 0..1 west to east and north to south. */
final class Geo {
    static final int TILE = 512;
    private static final double EARTH_KM = 6371.0;

    static double x(double lon) { return (lon + 180.0) / 360.0; }

    static double y(double lat) {
        double s = Math.sin(Math.toRadians(Math.max(-85.0, Math.min(85.0, lat))));
        return 0.5 - Math.log((1 + s) / (1 - s)) / (4 * Math.PI);
    }

    /** Like y(), for reading long lines: a table in steps of a fiftieth of a degree, good to 20 cm. The frame is slow at sines and logarithms. */
    static final class Rows {
        private final double[] at = new double[170 * 50 + 1];  // Filled where it is asked for.
        double y(double lat) {
            double k = Math.max(0, Math.min(at.length - 1.001, (lat + 85) * 50));
            int i = (int) k;
            return row(i) + (k - i) * (row(i + 1) - row(i));
        }
        private double row(int i) { return at[i] != 0 ? at[i] : (at[i] = Geo.y(i / 50.0 - 85)); }
    }

    static double lon(double x) { return x * 360.0 - 180.0; }

    static double lat(double y) { return Math.toDegrees(Math.atan(Math.sinh(Math.PI * (1 - 2 * y)))); }

    /** Whether a place lies on a sensible way from a to b. */
    static boolean onWay(double aLat, double aLon, double lat, double lon, double bLat, double bLon) {
        return km(aLat, aLon, lat, lon) + km(lat, lon, bLat, bLon) < km(aLat, aLon, bLat, bLon) * 1.2 + 100;
    }

    static double km(double lat1, double lon1, double lat2, double lon2) {
        double a = Math.toRadians(lat2 - lat1) / 2, b = Math.toRadians(lon2 - lon1) / 2;
        double h = Math.sin(a) * Math.sin(a)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(b) * Math.sin(b);
        return 2 * EARTH_KM * Math.asin(Math.min(1, Math.sqrt(h)));
    }

    static double bearing(double lat1, double lon1, double lat2, double lon2) {
        double p1 = Math.toRadians(lat1), p2 = Math.toRadians(lat2), d = Math.toRadians(lon2 - lon1);
        double deg = Math.toDegrees(Math.atan2(Math.sin(d) * Math.cos(p2),
                Math.cos(p1) * Math.sin(p2) - Math.sin(p1) * Math.cos(p2) * Math.cos(d)));
        return (deg + 360) % 360;
    }

    /** Kilometers per pixel at a latitude and zoom, for 512 px tiles. */
    static double kmPerPx(double lat, double zoom) {
        return 40075.017 * Math.cos(Math.toRadians(lat)) / (TILE * Math.pow(2, zoom));
    }

    static String compass(double deg) {
        String[] n = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        return n[(int) Math.round(((deg % 360) + 360) % 360 / 45.0) % 8];
    }

    // Around the lower 48 states: {lon, lat}, along the borders and some way out to sea.
    private static final double[][] LOWER_48 = {{-123.1, 49}, {-95.2, 49}, {-94.6, 48.7}, {-89.5, 48}, {-84.8, 46.6}, {-82.5, 45.3},
            {-82.4, 43}, {-83.1, 42.2}, {-82.7, 41.7}, {-78.9, 42.8}, {-79.1, 43.4}, {-76.5, 44.1}, {-74.8, 45}, {-71.5, 45}, {-70.3, 46},
            {-69.2, 47.4}, {-67.8, 47.1}, {-67.8, 45.7}, {-66.8, 44.8}, {-66, 43}, {-69, 40}, {-74, 37}, {-75, 34}, {-79, 31}, {-79.5, 25},
            {-81, 24.2}, {-83.5, 24.5}, {-84, 28}, {-90, 28}, {-96.5, 25.9}, {-97.4, 25.85}, {-99.1, 26.4}, {-99.5, 27.5}, {-101.4, 29.7},
            {-103.1, 28.9}, {-104.5, 29.6}, {-106.5, 31.75}, {-108.2, 31.75}, {-108.2, 31.3}, {-111, 31.3}, {-114.8, 32.5}, {-117.1, 32.5},
            {-121, 33}, {-125.5, 40}, {-125.5, 48.4}, {-123.2, 48.3}};

    /** Whether a place is outside the lower 48 states. Roughly: near the border either answer will do. */
    static boolean abroad(double lat, double lon) {
        boolean in = false;
        double[] a = LOWER_48[LOWER_48.length - 1];
        for (double[] b : LOWER_48) {
            if (a[1] > lat != b[1] > lat && lon < a[0] + (b[0] - a[0]) * (lat - a[1]) / (b[1] - a[1])) in = !in;
            a = b;
        }
        return !in;
    }

    // The rest of the US, roughly: {south, north, west, east}.
    private static final double[][] FURTHER = {{54.5, 72, -169, -141}, {51, 56, -180, -160}, {55.5, 60, -141, -134}, {54.7, 58, -134, -130.5}, {18, 23, -161, -154}, {17.5, 18.8, -67.8, -64.4}};

    /** Whether a place is in or just off the US: the lower 48 states, Alaska, Hawaii or Puerto Rico. */
    static boolean american(double lat, double lon) {
        if (!abroad(lat, lon)) return true;
        for (double[] b : FURTHER) if (lat > b[0] && lat < b[1] && lon > b[2] && lon < b[3]) return true;
        return false;
    }

    private Geo() {}
}
