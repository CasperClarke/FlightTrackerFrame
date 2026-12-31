package com.flightframe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Where ships really sail between two ports, learned from a year of them: lines "way" of the livery file, "USMIA>MXCZM", then "lat,lon lat,lon ..." between
 * the two, the most sailed way first. Without one the shortest way over the water is taken. Any thread.
 */
final class Lanes {
    private static final double END = 45;      // So near to a port, in km, a way ends there.

    private static final class Lane {
        double[][] at;      // With both ports at its ends.
        int rank;           // 0 for the most sailed one between two ports.
    }

    private static List<Lane> all = Collections.emptyList();
    private static Object from;

    private static synchronized List<Lane> all() {
        Object mark = Tables.mark();
        if (from == mark) return all;
        List<Lane> l = new ArrayList<>();
        String last = "";
        int rank = 0;
        for (String[] f : Tables.of("way")) {
            Ship.Port p = Ship.port(f[0].substring(0, f[0].indexOf('>'))), q = Ship.port(f[0].substring(f[0].indexOf('>') + 1));
            if (p == null || q == null) continue;
            double[][] in = read(f[1]), at = new double[in.length + 2][];
            at[0] = new double[] {p.lat, p.lon};
            System.arraycopy(in, 0, at, 1, in.length);
            at[at.length - 1] = new double[] {q.lat, q.lon};
            rank = f[0].equals(last) ? rank + 1 : 0;
            last = f[0];
            Lane one = new Lane();
            one.at = at; one.rank = rank;
            l.add(one);
        }
        from = mark;
        return all = l;
    }

    /** Throws when it is none. */
    static double[][] read(String s) {
        String[] p = s.split(" ");
        double[][] at = new double[p.length][];
        for (int i = 0; i < p.length; i++) { String[] f = p[i].split(","); at[i] = new double[] {Tables.number(f[0], -80, 80), Tables.number(f[1], -180, 180)}; }
        return at;
    }

    /** The places to sail by on the way from here to there, or null when nobody sails there. */
    static List<double[]> via(double lat, double lon, double lat2, double lon2) {
        double straight = Geo.km(lat, lon, lat2, lon2);
        if (straight < 80) return null;
        List<double[]> best = null;
        double most = Math.max(12, Math.min(60, 0.1 * straight)), least = Double.MAX_VALUE;  // So far off it at most.
        for (Lane lane : all()) for (int back = 0; back < 2; back++) {
            double[][] l = lane.at;
            int n = l.length;
            double[] end = l[back == 0 ? n - 1 : 0];
            if (Math.abs(end[0] - lat2) > 0.5) continue;
            double stop = Geo.km(end[0], end[1], lat2, lon2);
            if (stop > END) continue;
            // First the most sailed one between just these two ports, the same way round, unless it is nearer to another.
            double[] start = l[back == 0 ? 0 : n - 1];
            double less = back * 4 + lane.rank * 6 + stop / 2 + (Geo.km(start[0], start[1], lat, lon) > END ? 8 : 0);
            double off = Double.MAX_VALUE;
            int next = 0;
            for (int i = 0; i + 1 < n; i++) {
                double d = off(lat, lon, l[back == 0 ? i : n - 1 - i], l[back == 0 ? i + 1 : n - 2 - i]);
                if (d < off) { off = d; next = i + 1; }
            }
            if (off > most || off + less >= least) continue;
            List<double[]> out = new ArrayList<>();
            for (int i = next; i < n - 1; i++) {
                double[] a = l[back == 0 ? i : n - 1 - i];
                if (out.isEmpty() && Geo.km(lat, lon, a[0], a[1]) < Math.max(5, 2 * off)) continue;  // It joins farther on, not at a right angle.
                if (Geo.km(a[0], a[1], end[0], end[1]) < stop + 3) break;
                out.add(a);
            }
            if (out.isEmpty() && next < n - 1) continue;
            least = off + less;
            best = out;
        }
        return best;
    }

    /** How far a place is from a line, in km. */
    private static double off(double lat, double lon, double[] a, double[] b) {
        double k = Math.max(0.05, Math.cos(Math.toRadians(lat))) * 111.2, ax = Sea.turn(lon, a[1]) * k, ay = (a[0] - lat) * 111.2, dx = Sea.turn(lon, b[1]) * k - ax, dy = (b[0] - lat) * 111.2 - ay;
        double all = dx * dx + dy * dy, t = all == 0 ? 0 : Math.max(0, Math.min(1, -(ax * dx + ay * dy) / all));
        return Math.hypot(ax + t * dx, ay + t * dy);
    }

    private Lanes() {}
}
