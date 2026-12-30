package com.flightframe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The ends of a ship's way: from its berth through the channel out to sea, and from the sea in to a berth, along the tracks
 * in the livery file. The way between them is Sea's.
 */
final class Approach {
    private static final double JOIN = 10, BESIDE = 1.5, AT = 0.3;  // In km: how near to a track one belongs to it, on the way in, on the way out, and at its berth.

    private Approach() {}

    /** A place on a track: how far it is, and which points come after it. */
    private static final class Spot {
        double km = 1e9, lat, lon;
        int next;
    }

    private static Spot nearest(double[][] track, double lat, double lon) {
        Spot s = new Spot();
        double wide = Math.max(0.1, Math.cos(Math.toRadians(lat)));
        for (int i = 1; i < track.length; i++) {
            double[] a = track[i - 1], b = track[i];
            double x = (b[1] - a[1]) * wide, y = b[0] - a[0], span = x * x + y * y;
            double k = span == 0 ? 0 : Math.max(0, Math.min(1, ((lon - a[1]) * wide * x + (lat - a[0]) * y) / span));
            double la = a[0] + (b[0] - a[0]) * k, lo = a[1] + (b[1] - a[1]) * k, km = Geo.km(lat, lon, la, lo);
            if (km < s.km) { s.km = km; s.lat = la; s.lon = lo; s.next = i; }
        }
        return s;
    }

    /** The berth at this place, or else the one whose track runs past it; null when there is none. */
    static Ship.Berth from(double lat, double lon, Ship.Port not) {
        Ship.Berth best = null;
        double km = BESIDE;
        for (Ship.Port p : Ship.ports) {
            if (p == not || p.berths.isEmpty() || Math.abs(p.lat - lat) > 3 || Math.abs(p.lon - lon) > 4) continue;
            for (Ship.Berth b : p.berths) {
                if (b.track.length < 2) continue;
                double d = Geo.km(lat, lon, b.lat, b.lon);
                if (d > AT) d = AT + nearest(b.track, lat, lon).km;
                if (d < km) { km = d; best = b; }
            }
        }
        return best;
    }

    /**
     * From a place to a port. out: the berth it leaves or whose channel it is in, or null. goal: the berth it is bound for, or null when
     * that isn't known. lat2 and lon2: the port, for then.
     */
    static Sea.Way way(Sea sea, double lat, double lon, Ship.Berth out, Ship.Berth goal, double lat2, double lon2) {
        List<double[]> all = new ArrayList<>();
        all.add(new double[] {lat, lon});
        double left = 0;       // How long the channels are at both ends.
        float first = -1;
        double[] at = all.get(0);
        if (out != null) {
            boolean tied = Geo.km(lat, lon, out.lat, out.lon) < AT;
            Spot s = nearest(out.track, lat, lon);
            if (tied) first = out.course; else if (s.km > 0.05) all.add(new double[] {s.lat, s.lon});
            for (int i = (tied ? out.track.length : s.next) - 1; i >= 0; i--) all.add(out.track[i]);
            left = length(all);
            at = all.get(all.size() - 1);
        }
        if (goal == null || goal.track.length < 2) {
            join(all, sea.way(at[0], at[1], lat2, lon2).at);
            return new Sea.Way(all, left, 0, first, -1);
        }
        Spot s = nearest(goal.track, at[0], at[1]);
        List<double[]> in = new ArrayList<>();
        if (s.km < JOIN) {
            in.add(at);
            if (s.km > 0.05) in.add(new double[] {s.lat, s.lon});
            in.addAll(java.util.Arrays.asList(goal.track).subList(s.next, goal.track.length));
        } else {
            join(all, sea.way(at[0], at[1], goal.track[0][0], goal.track[0][1]).at);
            Collections.addAll(in, goal.track);
        }
        in.add(new double[] {goal.lat, goal.lon});
        join(all, in.toArray(new double[0][]));
        return new Sea.Way(all, left, length(in), first, goal.course);
    }

    private static void join(List<double[]> all, double[][] more) { for (int i = 1; i < more.length; i++) all.add(more[i]); }

    private static double length(List<double[]> l) {
        double km = 0;
        for (int i = 1; i < l.size(); i++) km += Geo.km(l.get(i - 1)[0], l.get(i - 1)[1], l.get(i)[0], l.get(i)[1]);
        return km;
    }
}
