package com.flightframe;

import java.util.ArrayList;
import java.util.List;

/**
 * Which aircraft are worth keeping. A request is answered with a circle around the view, or around a watched airport,
 * and most of those in it are nowhere on the screen: reading them, moving them and going through them all the time is
 * wasted on a weak frame. Never changes once made, so the thread that reads the answers can use it too.
 */
final class Keep {
    /** In screens beyond each edge. New ones just outside are taken in, so that a short drag finds them there. */
    static final double NEW = 0.35, OLD = 1;

    private final boolean all;
    private final double cx, cy, halfX, halfY;  // Of the view, in flat map coordinates.
    private final double[][] airports;          // {lat, lon} of those with a board.
    private final List<String> tails, calls;    // Of watched aircraft and flights.
    private final String hexes;

    /** hexes: of the aircraft that stay wherever they are, with a space after each. */
    Keep(boolean all, double cx, double cy, double halfX, double halfY, List<double[]> airports, List<String> tails, List<String> calls, String hexes) {
        this.all = all; this.cx = cx; this.cy = cy; this.halfX = halfX; this.halfY = halfY;
        this.airports = airports.toArray(new double[0][]);
        this.tails = new ArrayList<>(tails);
        this.calls = new ArrayList<>(calls);
        this.hexes = hexes;
    }

    boolean wants(Plane p, double beyond) {
        if (all) return true;
        double dx = Math.abs(Geo.x(p.lon) - cx);
        if (Math.min(dx, Math.abs(1 - dx)) <= halfX * (1 + 2 * beyond) && Math.abs(Geo.y(p.lat) - cy) <= halfY * (1 + 2 * beyond)) return true;
        if (hexes.contains(p.hex)) return true;
        // A board needs those in the air as far out as it looks, and those on the ground to see that they have landed.
        for (double[] a : airports) {
            if (Math.abs(p.lat - a[0]) > Board.REACH_KM / 110) continue;
            if (Geo.km(p.lat, p.lon, a[0], a[1]) <= (p.ground ? 10 : Board.REACH_KM)) return true;
        }
        if (!p.reg.isEmpty()) for (String t : tails) if (Prefs.sameTail(t, p.reg)) return true;
        if (!calls.isEmpty() && calls.contains(p.callsign)) return true;
        return false;
    }
}
