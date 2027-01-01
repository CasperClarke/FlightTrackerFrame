package com.flightframe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The part of a ship's way that leads through a place like the Panama Canal, and when it is there. Without this a ship that nobody hears would cross the canal
 * at night and in three hours. No Android in here. Any thread.
 */
final class Passage {
    private static final double ON = 1, BESIDE = 3, FAST = 24;  // So near to its ends a way goes through a place, and so near to its path a ship is in it already, in km; and in knots.
    private static final long HOUR = 3600000, LATE = 3 * HOUR;    // So far it may be off what a schedule says.

    final Scenic.Pass of;
    final Scenic.Visit visit;     // Null when no schedule has it.
    final double a, b;            // From here to there on the ship's way, in km.
    private final double[] km, part;  // On the way, and which share of the time has gone by there.

    private Passage(Scenic.Pass of, Scenic.Visit visit, double[] km, double[] part) { this.of = of; this.visit = visit; this.km = km; this.part = part; a = km[0]; b = km[km.length - 1]; }

    private double hours() { return visit == null ? of.hours() : (visit.to - visit.from) / (double) HOUR; }

    // ------------------------------------------------------------ where

    /** From there to there over the sea, by way of what its schedule has between. */
    static List<double[]> through(Sea sea, double[] from, double lat, double lon, double more, List<Scenic.Visit> visits, long at) {
        List<double[]> all = new ArrayList<>();
        all.add(from);
        for (Scenic.Visit v : visits) {
            if (v.of.always && crosses(sea.way(from[0], from[1], lat, lon).at, v.of)) continue;  // It sails through anyway.
            if (v.of.always && across(sea, from, lat, lon, v.of)) continue;  // It is in there and comes out at the other end.
            double[][] p = v.of.path;
            int near = nearest(p, from);
            boolean in = Geo.km(from[0], from[1], p[near][0], p[near][1]) < BESIDE * 2 && v.of.turn >= 0;
            if (in && at > (v.from + v.to) / 2) continue;  // On its way out again.
            List<double[]> by = new ArrayList<>();
            if (v.of.turn >= 0) {
                for (int i = in ? near : 0; i <= v.of.turn; i++) by.add(p[i]);
                for (int i = v.of.turn - 1; i >= 0; i--) by.add(p[i]);
            } else {
                boolean back = Geo.km(from[0], from[1], p[0][0], p[0][1]) > Geo.km(from[0], from[1], p[p.length - 1][0], p[p.length - 1][1]);
                for (int i = 0; i < p.length; i++) by.add(p[back ? p.length - 1 - i : i]);
            }
            if (by.isEmpty()) continue;
            double[] first = by.get(0);
            join(all, sea.way(from[0], from[1], first[0], first[1]).at);
            all.addAll(by.subList(1, by.size()));
            from = by.get(by.size() - 1);
        }
        for (Scenic.Pass p : Scenic.passes()) {  // Heard last in the middle of a canal: along it to the sea, not over the hills.
            if (!p.always || !within(p, from)) continue;
            int near = nearest(p.path, from), step = across(sea, from, lat, lon, p) ? 1 : -1;
            for (int i = near; i >= 0 && i < p.path.length; i += step) all.add(p.path[i]);
            from = all.get(all.size() - 1);
        }
        join(all, (visits.isEmpty() ? sea.way(from[0], from[1], lat, lon, more) : sea.way(from[0], from[1], lat, lon)).at);
        return all;
    }

    private static boolean within(Scenic.Pass p, double[] at) {
        int i = nearest(p.path, at);
        return i > 0 && i < p.path.length - 1 && Geo.km(at[0], at[1], p.path[i][0], p.path[i][1]) < BESIDE;
    }

    /** Whether a ship inside is nearer to where it wants by the last end than by the first. */
    private static boolean across(Sea sea, double[] from, double lat, double lon, Scenic.Pass p) {
        if (!within(p, from)) return false;
        double[] a = p.path[0], z = p.path[p.path.length - 1];
        return Geo.km(z[0], z[1], lat, lon) < 2 || Geo.km(a[0], a[1], lat, lon) > 15 && length(sea.way(z[0], z[1], lat, lon).at) < length(sea.way(a[0], a[1], lat, lon).at);
    }

    private static double length(double[][] at) {
        double km = 0;
        for (int i = 1; i < at.length; i++) km += Geo.km(at[i - 1][0], at[i - 1][1], at[i][0], at[i][1]);
        return km;
    }

    private static void join(List<double[]> all, double[][] more) { for (int i = 1; i < more.length; i++) all.add(more[i]); }

    private static int nearest(double[][] path, double[] p) {
        int best = 0;
        for (int i = 1; i < path.length; i++) if (Geo.km(path[i][0], path[i][1], p[0], p[1]) < Geo.km(path[best][0], path[best][1], p[0], p[1])) best = i;
        return best;
    }

    private static boolean crosses(double[][] way, Scenic.Pass p) { return find(way, p.path[0], 0) >= 0 && find(way, p.path[p.path.length - 1], 0) >= 0; }

    /** The first point of the way from that one on that lies there, or -1. */
    private static int find(double[][] way, double[] p, int from) {
        for (int i = from; i < way.length; i++) if (Math.abs(way[i][0] - p[0]) < 0.02 && Geo.km(way[i][0], way[i][1], p[0], p[1]) < ON) return i;
        return -1;
    }

    /** What of that way leads through such places, in their order. */
    static List<Passage> on(Sea.Way w, List<Scenic.Visit> visits) {
        List<Passage> out = new ArrayList<>();
        List<Scenic.Pass> done = new ArrayList<>();
        for (Scenic.Visit v : visits) { Passage p = on(w, v.of, v); if (p != null) out.add(p); done.add(v.of); }
        for (Scenic.Pass p : Scenic.passes()) if (p.always && !done.contains(p)) { Passage q = on(w, p, null); if (q != null) out.add(q); }
        Collections.sort(out, (x, y) -> Double.compare(x.a, y.a));
        for (int i = out.size() - 1; i > 0; i--) if (out.get(i).a < out.get(i - 1).b - 0.01) out.remove(i);
        return out.isEmpty() ? Collections.<Passage>emptyList() : out;
    }

    private static Passage on(Sea.Way w, Scenic.Pass p, Scenic.Visit v) {
        double[][] at = w.at;
        int last = p.path.length - 1, a = find(at, p.path[0], 0), z = find(at, p.path[last], 0);
        int here = nearest(p.path, at[0]);
        boolean in = Geo.km(at[0][0], at[0][1], p.path[here][0], p.path[here][1]) < BESIDE && here > 0 && here < last;  // It begins inside.
        double all = p.length();
        if (a >= 0 && z >= 0 && p.turn != last) {  // Right through, one way or the other.
            boolean back = z < a;
            return made(p, v, w.far[back ? z : a], w.far[back ? a : z], 0, back);
        }
        if (in && p.turn != last && (a >= 0) != (z >= 0)) {
            boolean back = a >= 0;
            double gone = p.far[here] / all;
            return made(p, v, 0, w.far[back ? a : z], back ? 1 - gone : gone, back);
        }
        if (p.turn < 0 || v == null || a < 0) return null;
        // In, and out again the same way.
        int turns = find(at, p.path[p.turn], 0), out = turns < 0 ? -1 : find(at, p.path[0], turns);
        if (out < 0) return in ? new Passage(p, v, new double[] {0, w.far[a]}, new double[] {1 - share(p, p.far[here]), 1}) : null;
        double to = p.far[p.turn], most = Math.min(0.48, p.time(to / all) * p.hours() / (v.timed ? (v.to - v.from) / (double) HOUR : p.hours()));
        boolean begins = a < turns;
        double x = begins ? w.far[a] : 0, had = begins ? 0 : share(p, p.far[here]) * most / share(p, to);
        // As fast as ships go through there, and the rest of the time it stays where it turns.
        double scale = most / p.time(to / all);
        int n = p.tempo.length / 2, k = 0;
        double[] km = new double[2 * n + 4], part = new double[2 * n + 4];
        km[k] = x; part[k++] = had;
        double zero = begins ? x : -p.far[here];
        for (int i = 1; i < n; i++) { double s = p.tempo[2 * i] * all; if (s < to && zero + s > x) { km[k] = zero + s; part[k++] = p.tempo[2 * i + 1] * scale; } }
        km[k] = w.far[turns]; part[k++] = most;
        double leaves = w.far[out] - to;
        km[k] = Math.max(km[k - 1], leaves) + 0.001; part[k++] = 1 - most;
        for (int i = n - 1; i > 0; i--) { double s = p.tempo[2 * i] * all; if (s < to) { km[k] = w.far[out] - s; part[k++] = 1 - p.tempo[2 * i + 1] * scale; } }
        km[k] = w.far[out]; part[k++] = 1;
        return new Passage(p, v, java.util.Arrays.copyOf(km, k), java.util.Arrays.copyOf(part, k));
    }

    private static double share(Scenic.Pass p, double km) { return p.time(km / p.length()); }

    private static Passage made(Scenic.Pass p, Scenic.Visit v, double a, double b, double gone, boolean back) {
        int n = p.tempo.length / 2, k = 0;
        double[] km = new double[n + 1], part = new double[n + 1];
        double end = p.tempo[p.tempo.length - 1];
        for (int i = 0; i < n; i++) {
            int j = back ? n - 1 - i : i;
            double s = back ? 1 - p.tempo[2 * j] : p.tempo[2 * j], t = (back ? end - p.tempo[2 * j + 1] : p.tempo[2 * j + 1]) / end;
            if (s <= gone) { km[0] = a; double q = back ? (end - p.time(1 - gone)) / end : p.time(gone) / end; part[0] = q; k = 1; continue; }
            km[k] = a + (b - a) * (s - gone) / (1 - gone); part[k++] = t;
        }
        return k < 2 ? null : new Passage(p, v, java.util.Arrays.copyOf(km, k), java.util.Arrays.copyOf(part, k));
    }

    // ------------------------------------------------------------ when

    /** So many hours longer than the way alone they take, at that speed. */
    static double longer(Sea.Way w, double knots) {
        double more = 0;
        for (Passage p : w.passages) more += Math.max(0, p.hours() * (1 - p.part[0]) - (w.hours(p.b, knots) - w.hours(p.a, knots)));
        return more;
    }

    /** When a ship is where that leaves and lands then. */
    static final class Clock {
        private final Sea.Way way;
        private final List<Passage> all;
        private final long[] from, to;
        final long leaves, lands;
        private final double knots;

        private Clock(Sea.Way way, long leaves, long lands, double knots) { this.way = way; this.leaves = leaves; this.lands = lands; this.knots = knots; all = way.passages; from = new long[all.size()]; to = new long[all.size()]; }

        /** How far it has come, in km, and how fast it is, in knots. */
        double[] at(long now) {
            double a = 0;
            long t = leaves;
            for (int i = 0; i < from.length; i++) {
                Passage p = all.get(i);
                if (now < from[i]) return sails(a, p.a, t, from[i], now);
                if (now < to[i]) {
                    double share = p.part[0] + (1 - p.part[0]) * (now - from[i]) / (double) (to[i] - from[i]);
                    int k = 1;
                    while (k < p.part.length - 1 && p.part[k] < share) k++;
                    double span = p.part[k] - p.part[k - 1], length = p.km[k] - p.km[k - 1], hours = span / (1 - p.part[0]) * (to[i] - from[i]) / HOUR;
                    return new double[] {p.km[k - 1] + length * Math.max(0, Math.min(1, (share - p.part[k - 1]) / Math.max(1e-9, span))), length / 1.852 / Math.max(0.01, hours)};
                }
                a = p.b; t = to[i];
            }
            return sails(a, way.length(), t, lands, now);
        }

        private double[] sails(double a, double b, long t, long u, long now) {
            double x = way.hours(a, knots), y = way.hours(b, knots), k = Math.max(0, Math.min(1, (now - t) / Math.max(1.0, u - t))), km = Math.max(a, Math.min(b, way.gone(x + (y - x) * k, knots)));
            return new double[] {km, Math.max(0.5, way.pace(km, knots) * (y - x) * HOUR / Math.max(1, u - t))};
        }
    }

    /** Null when there is no such place on the way, or no time for it: then the ship sails on as if it weren't there. */
    static Clock clock(Sea.Way w, long leaves, long lands) {
        if (w == null || w.passages.isEmpty() || w.bend > 0) return null;
        Clock c = new Clock(w, leaves, lands, Sea.Way.USUAL);
        int n = c.from.length;
        long last = leaves;
        double km = 0;
        for (int i = 0; i < n; i++) {
            Passage p = w.passages.get(i);
            long first = last + quickest(w, km, p.a), stays = (long) (p.hours() * HOUR), rest = lands - quickest(w, p.b, w.length());
            for (int j = i + 1; j < n; j++) rest -= (long) (w.passages.get(j).hours() * HOUR);
            if (p.part[0] > 0) { stays = (long) (stays * (1 - p.part[0])); c.from[i] = last; c.to[i] = last + stays; }
            else if (p.visit != null) {
                c.from[i] = Math.max(first, p.visit.from); c.to[i] = Math.min(rest, p.visit.to);
                if (c.from[i] > p.visit.from + LATE || c.to[i] < p.visit.to - LATE) return null;
            } else {  // On the morning that is nearest to when it would come there by itself.
                long by = last + (long) ((lands - last) * (w.hours(p.a, c.knots) - w.hours(km, c.knots)) / Math.max(0.01, w.hours(w.length(), c.knots) - w.hours(km, c.knots)));
                Times.Zone z = Times.at(p.of.path[0][0], p.of.path[0][1]);
                long best = 0, off = z == null ? 0 : z.offset(by);
                int day = (int) Math.floor((by + off) / (double) Calls.DAY);
                for (int d = day - 3; d <= day + 3; d++) {
                    long begins = d * Calls.DAY - off + p.of.comes * 60000L;
                    if (begins >= first && begins + stays <= rest && (best == 0 || Math.abs(begins - by) < Math.abs(best - by))) best = begins;
                }
                if (best == 0) best = Math.max(first, Math.min(rest - stays, by));
                if (best + stays > rest) return null;
                c.from[i] = best; c.to[i] = best + stays;
            }
            if (c.to[i] - c.from[i] < stays / 3 || c.to[i] > rest) return null;
            last = c.to[i]; km = p.b;
        }
        return c;
    }

    private static long quickest(Sea.Way w, double a, double b) { return (long) (Math.max(0, w.hours(b, FAST) - w.hours(a, FAST)) * HOUR); }
}
