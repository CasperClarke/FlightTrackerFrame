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

    private Geo() {}
}
