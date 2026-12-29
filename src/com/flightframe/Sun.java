package com.flightframe;

/** Where the sun stands, and so where on the map it is day, dusk or night. Good to within a minute or two. */
final class Sun {
    // City lights start to show as the sun sets and are full once it is 12 degrees down, the end of nautical twilight.
    private static final double SETS = Math.sin(Math.toRadians(-0.833)), DARK = Math.sin(Math.toRadians(-12));
    static final int CELLS = 4, POINTS = (CELLS + 1) * (CELLS + 1);

    boolean on = true;                  // The night map can be switched off.
    private long at = Long.MIN_VALUE;
    private double sinNorth, cosNorth, east;
    float sinEast, cosEast, up, level;  // For World, which has its own sines: height = sin(lat) * up + cos(lat) * level * cos(lon - east).

    /** Moves the sun to where it is at this time. It creeps a pixel or two a minute, so not for every frame. */
    void set(long ms) {
        if (Math.abs(ms - at) < 10000) return;
        at = ms;
        double days = ms / 86400000.0 + 2440587.5 - 2451545.0;  // Since noon on 1 January 2000.
        double mean = Math.toRadians(357.529 + 0.98560028 * days), slant = Math.toRadians(23.439 - 0.00000036 * days);
        double along = Math.toRadians(280.459 + 0.98564736 * days + 1.915 * Math.sin(mean) + 0.020 * Math.sin(2 * mean));
        sinNorth = Math.sin(slant) * Math.sin(along);
        cosNorth = Math.sqrt(1 - sinNorth * sinNorth);
        east = Math.atan2(Math.cos(slant) * Math.sin(along), Math.cos(along)) - Math.toRadians((280.46062 + 360.98564737 * days) % 360);
        sinEast = (float) Math.sin(east);
        cosEast = (float) Math.cos(east);
        up = (float) sinNorth;
        level = (float) cosNorth;
    }

    /** Whether it is below the horizon at a place. */
    boolean down(double lat, double lon) {
        double la = Math.toRadians(lat);
        return Math.sin(la) * sinNorth + Math.cos(la) * cosNorth * Math.cos(Math.toRadians(lon) - east) < SETS;
    }

    /** Whether it both rises and sets there at this time of year. */
    boolean sets(double lat) {
        double a = Math.sin(Math.toRadians(lat)) * sinNorth, b = Math.cos(Math.toRadians(lat)) * cosNorth;
        return a - b < SETS && a + b > SETS;
    }

    /** 0 by day, 1 at night, in between at dusk and dawn. high: the sine of the sun's height. */
    float dark(double high) {
        if (!on) return 0;
        double t = Math.max(0, Math.min(1, (SETS - high) / (SETS - DARK)));
        return (float) (t * t * (3 - 2 * t));
    }

    /** The same for a place in flat map coordinates. */
    float dark(double x, double y) {
        if (!on) return 0;
        double e = Math.exp(Math.PI * (1 - 2 * y)), sin = (e * e - 1) / (e * e + 1), cos = 2 * e / (e * e + 1);
        return dark(sin * sinNorth + cos * cosNorth * Math.cos((2 * x - 1) * Math.PI - east));
    }

    // What shade() found: the least and most darkness in the piece, and how much of the night picture to show at each point.
    float least, most;
    final int[] shades = new int[POINTS];

    /** Looks over a square of the flat map, n to a side of the world. shown: how much of it to show at all. */
    void shade(int n, int x, int y, float shown) {
        least = 1; most = 0;
        for (int i = 0; i < 5; i++) {  // The corners and the middle.
            float d = i == 4 ? dark((x + 0.5) / n, (y + 0.5) / n) : dark((double) (x + (i & 1)) / n, (double) (y + (i >> 1)) / n);
            least = Math.min(least, d);
            most = Math.max(most, d);
        }
        if (least == 1 || most == 0) return;
        for (int j = 0, k = 0; j <= CELLS; j++) for (int i = 0; i <= CELLS; i++, k++) {
            shades[k] = (int) (255 * shown * dark((x + (double) i / CELLS) / n, (y + (double) j / CELLS) / n)) << 24 | 0xffffff;
        }
    }
}
