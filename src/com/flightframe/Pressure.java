package com.flightframe;

import java.util.HashMap;
import java.util.Map;

/**
 * The air pressure around, for heights. Aircraft report their height as if it were 1013.25 hPa everywhere, so on most days it is some
 * hundred feet off: on January 2, 2027, one on the runway read 380 feet below it in Chicago and 300 above it in London. Most airliners
 * also say which pressure their pilots have set, as the airport told them, and that holds for everyone around. Where nobody says it,
 * the weather report of an airport does. Asks nobody. Main thread.
 */
final class Pressure {
    private static final int MOST = 128, ASKED = 7;  // How many are kept, and how many of the nearest decide.
    private static final double FAR_KM = 150;
    private static final long GOOD_MS = 40 * 60000, FRESH_MS = 20000;
    private static final float STANDARD = 1013.25f;
    private static final float HIGH_FT = 15000;  // Higher up they set the standard one.
    private static final float FROM_FT = 17000, UNTIL_FT = 18000;  // In between its part in the height ends: above, everyone goes by the standard one.

    private final String[] who = new String[MOST];
    private final double[] lat = new double[MOST], lon = new double[MOST];
    private final float[] hPa = new float[MOST];
    private final long[] until = new long[MOST];
    private int next;

    private static final class Cell { float feet; long at; }
    private final Map<Integer, Cell> cells = new HashMap<>();  // By half degrees: a crowded sky asks for hundreds of aircraft at once.

    /** What its pilots have set. */
    void hear(Plane p) {
        if (Float.isNaN(p.setHpa) || p.ground || p.wide || !(p.baroFt < HIGH_FT)) return;
        if (Math.abs(p.setHpa - STANDARD) < 0.6f) return;  // Not changed yet on the way down, or already on the way up. They report it in steps of 0.8.
        put(p.hex, p.lat, p.lon, p.setHpa, p.fixAt + GOOD_MS);
    }

    /** An airport's weather report. */
    void report(Airports.Airport a, float value, long now) { put(a.code, a.lat, a.lon, value, now + 2 * GOOD_MS); }

    private void put(String from, double atLat, double atLon, float value, long goodUntil) {
        if (!(value > 940 && value < 1060)) return;
        int i = 0;
        while (i < MOST && !from.equals(who[i])) i++;
        if (i == MOST) { i = next; next = (next + 1) % MOST; }
        who[i] = from; lat[i] = atLat; lon[i] = atLon; hPa[i] = value; until[i] = goodUntil;
    }

    /** How much higher than it says an aircraft is there, in feet, or NaN when nobody has said anything around. */
    float feet(double atLat, double atLon, long now) {
        int key = (int) Math.floor(atLat * 2) * 1000 + (int) Math.floor(atLon * 2);
        Cell c = cells.get(key);
        if (c != null && now - c.at < FRESH_MS) return c.feet;
        float value = around(Math.floor(atLat * 2) / 2 + 0.25, Math.floor(atLon * 2) / 2 + 0.25, now);
        if (Float.isNaN(value)) return value;
        if (c == null) { if (cells.size() > 300) cells.clear(); cells.put(key, c = new Cell()); }
        c.at = now;
        return c.feet = feet(value);
    }

    static float feet(float value) { return (float) (145366.45 * (Math.pow(value / STANDARD, 0.190284) - 1)); }

    /** The middle one of what the nearest say: now and then someone has set a wrong one. */
    private float around(double atLat, double atLon, long now) {
        double[] km = new double[ASKED];
        float[] said = new float[ASKED];
        int n = 0;
        for (int i = 0; i < MOST; i++) {
            if (who[i] == null || now > until[i] || Math.abs(lat[i] - atLat) > FAR_KM / 111) continue;
            double d = Geo.km(atLat, atLon, lat[i], lon[i]);
            if (d > FAR_KM || n == ASKED && d >= km[n - 1]) continue;
            int k = n < ASKED ? n++ : n - 1;
            for (; k > 0 && km[k - 1] > d; k--) { km[k] = km[k - 1]; said[k] = said[k - 1]; }
            km[k] = d; said[k] = hPa[i];
        }
        if (n == 0) return Float.NaN;
        java.util.Arrays.sort(said, 0, n);
        return said[n / 2];
    }

    private static final float OFF_FT = 400;  // What is left can't be more than this.

    /** Sets the height of one that is flying. airports: nothing that flies is a little below the airfield it is over. May be null. */
    void correct(Plane p, Airports airports, long now) {
        if (p.ground || p.wide || !p.byPressure || p.downAt > 0) return;
        float more = p.baroFt < UNTIL_FT ? feet(p.lat, p.lon, now) : Float.NaN;
        p.altFt = Float.isNaN(more) ? p.baroFt : p.baroFt + more * Math.min(1, (UNTIL_FT - p.baroFt) / (UNTIL_FT - FROM_FT));
        if (airports == null || !(p.altFt < 15000)) return;
        Airports.Airport a = airports.best(p.lat, p.lon, 5, true, (b, km) -> km);
        if (a != null && p.altFt < a.elevation && p.altFt > a.elevation - OFF_FT) p.altFt = a.elevation;
        else if (p.altFt < 0 && p.altFt > -OFF_FT && !(airports.above(p.lat, p.lon, 0) > 0)) p.altFt = 0;  // Some land is below the sea.
    }
}
