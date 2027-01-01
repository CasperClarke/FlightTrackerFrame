package com.flightframe;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The ends of a ship's way: from its berth through the channel out to sea, and from the sea in to a berth, along the tracks
 * in the livery file. A ship that lies the other way round than it came turns in the port's basin and backs in, or it comes in
 * bow first, and then it backs out and turns there when it leaves. The way between the two ends is Sea's.
 */
final class Approach {
    private static final double JOIN = 10, BESIDE = 1.5, AT = 0.3, OFF = 0.4;  // In km: how near to a track one belongs to it, on the way in, on the way out, at its berth, and how far from a basin it leaves the track for it.

    private Approach() {}

    /** A place on a track: how far it is, and which points come after it. */
    private static final class Spot {
        double km = 1e9, lat, lon, gone;  // gone: along the track.
        int next;
    }

    private static Spot nearest(double[][] track, double lat, double lon) {
        Spot s = new Spot();
        double wide = Math.max(0.1, Math.cos(Math.toRadians(lat))), far = 0;
        for (int i = 1; i < track.length; i++) {
            double[] a = track[i - 1], b = track[i];
            double x = (b[1] - a[1]) * wide, y = b[0] - a[0], span = x * x + y * y;
            double k = span == 0 ? 0 : Math.max(0, Math.min(1, ((lon - a[1]) * wide * x + (lat - a[0]) * y) / span));
            double la = a[0] + (b[0] - a[0]) * k, lo = a[1] + (b[1] - a[1]) * k, km = Geo.km(lat, lon, la, lo);
            if (km < s.km) { s.km = km; s.lat = la; s.lon = lo; s.next = i; s.gone = far + Geo.km(a[0], a[1], la, lo); }
            far += Geo.km(a[0], a[1], b[0], b[1]);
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

    /** The rest of the way from there out to sea, along the track of this berth. */
    static List<double[]> rest(Ship.Berth b, double lat, double lon) {
        List<double[]> all = new ArrayList<>();
        Spot s = nearest(b.track, lat, lon);
        if (s.km > 0.05) all.add(new double[] {s.lat, s.lon});
        for (int i = s.next - 1; i >= 0; i--) all.add(b.track[i]);
        return all;
    }

    /** The place on a track after so many km. */
    private static double[] on(double[][] track, double km) {
        for (int i = 1; i < track.length; i++) {
            double[] a = track[i - 1], b = track[i];
            double d = Geo.km(a[0], a[1], b[0], b[1]);
            if (km <= d) { double k = d == 0 ? 0 : Math.max(0, km / d); return new double[] {a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k}; }
            km -= d;
        }
        return track[track.length - 1];
    }

    /** Whether a ship that lies like this at a berth points back to where it came from. */
    static boolean back(Ship.Berth b, float lies) {
        double[] end = b.track[b.track.length - 1], from = on(b.track, Math.max(0, length(Arrays.asList(b.track)) - 0.6));
        return Math.abs(Sea.turn(Geo.bearing(from[0], from[1], end[0], end[1]), lies)) > 90;
    }

    /** In to a berth from a place on its track, by way of the basin. Puts the places into all, and says which of those is the basin. */
    private static int basin(Ship.Berth b, double gone, List<double[]> all) {
        double end = length(Arrays.asList(b.track)), at = nearest(b.track, b.basin[0], b.basin[1]).gone, off = Math.max(0, at - OFF), on = at + OFF, far = 0;
        for (int i = 0; i < b.track.length; i++) {
            if (i > 0) far += Geo.km(b.track[i - 1][0], b.track[i - 1][1], b.track[i][0], b.track[i][1]);
            if (far > gone && far < off) all.add(b.track[i]);
        }
        if (off >= gone) all.add(on(b.track, off));
        int turns = all.size();
        all.add(b.basin);
        if (on < end) all.add(on(b.track, on));
        far = 0;
        for (int i = 0; i < b.track.length; i++) {
            if (i > 0) far += Geo.km(b.track[i - 1][0], b.track[i - 1][1], b.track[i][0], b.track[i][1]);
            if (far > on || i == b.track.length - 1) all.add(b.track[i]);
        }
        all.add(new double[] {b.lat, b.lon});
        return turns;
    }

    /**
     * From a place to a port. out: the berth it leaves or whose channel it is in, or null. goal: the berth it is bound for, or null when
     * that isn't known. lies and lies2: where the bow points at those two. heading: where it points now, or -1. lat2 and lon2: the port, for then.
     */
    static Sea.Way way(Sea sea, double lat, double lon, float heading, Ship.Berth out, float lies, Ship.Berth goal, float lies2, double lat2, double lon2) {
        return way(sea, lat, lon, heading, out, lies, goal, lies2, lat2, lon2, 0);
    }

    /** The same with so many km more at sea. */
    static Sea.Way way(Sea sea, double lat, double lon, float heading, Ship.Berth out, float lies, Ship.Berth goal, float lies2, double lat2, double lon2, double more) {
        return way(sea, lat, lon, heading, out, lies, goal, lies2, lat2, lon2, more, java.util.Collections.<Scenic.Visit>emptyList(), 0);
    }

    /** The same by way of what it goes to see between, when it is there at "now". */
    static Sea.Way way(Sea sea, double lat, double lon, float heading, Ship.Berth out, float lies, Ship.Berth goal, float lies2, double lat2, double lon2, double more, List<Scenic.Visit> visits, long now) {
        List<double[]> all = new ArrayList<>();
        all.add(new double[] {lat, lon});
        double left = 0;       // How long the channels are at both ends.
        double begun = 0;      // How far from its berth it already is.
        double turns = -1;     // Where it turns on the way out, in km.
        float first = -1;
        double[] at = all.get(0);
        if (out != null) {
            boolean tied = Geo.km(lat, lon, out.lat, out.lon) < AT;
            Spot s = nearest(out.track, lat, lon);
            if (tied) first = out.anchor || heading >= 0 && Math.abs(Sea.turn(heading, lies)) > 45 ? -1 : lies; else if (s.km > 0.05) all.add(new double[] {s.lat, s.lon});
            if (tied && out.basin != null && !back(out, lies)) {
                List<double[]> in = new ArrayList<>();
                int basin = basin(out, -1, in);
                for (int i = in.size() - 2; i >= 0; i--) { all.add(in.get(i)); if (i == basin) turns = length(all); }
            } else for (int i = (tied ? out.track.length : s.next) - 1; i >= 0; i--) all.add(out.track[i]);
            begun = tied ? Geo.km(lat, lon, out.lat, out.lon) : Math.max(0, length(Arrays.asList(out.track)) - s.gone);
            left = length(all);
            at = all.get(all.size() - 1);
        }
        if (goal == null || goal.track.length < 2) {
            join(all, Passage.through(sea, at, lat2, lon2, more, visits, now).toArray(new double[0][]));
            Sea.Way w = new Sea.Way(all, left, 0, first, -1, turns, -1);
            w.begun = begun;
            w.between(out, null);
            w.passages = Passage.on(w, visits);
            return w;
        }
        if (goal.anchor) lies2 = -1;  // It comes as the track runs, and swings with the wind once it is there.
        Spot s = nearest(goal.track, at[0], at[1]);
        List<double[]> in = new ArrayList<>();
        boolean back = goal.basin != null && !goal.anchor && back(goal, lies2);
        int basin = -1;
        if (s.km < JOIN && visits.isEmpty()) {
            in.add(at);
            double along = track(goal.track, s);
            // Past the basin, or already the way round that it will lie: it only has to back in.
            if (back && (s.gone > nearest(goal.track, goal.basin[0], goal.basin[1]).gone + 0.1 || heading >= 0 && Math.abs(Sea.turn(heading, lies2)) < 60 && Math.abs(Sea.turn(heading, along)) > 90 && Geo.km(at[0], at[1], goal.lat, goal.lon) < 4)) { back = false; basin = 0; }
            if (s.km > 0.05) in.add(new double[] {s.lat, s.lon});
            if (back) basin = basin(goal, s.gone, in); else in.addAll(Arrays.asList(goal.track).subList(s.next, goal.track.length));
        } else {
            join(all, Passage.through(sea, at, goal.track[0][0], goal.track[0][1], more, visits, now).toArray(new double[0][]));
            if (back) basin = basin(goal, -1, in); else Collections.addAll(in, goal.track);
        }
        if (!back) in.add(new double[] {goal.lat, goal.lon});
        double before = length(all);
        join(all, in.toArray(new double[0][]));
        Sea.Way w = new Sea.Way(all, left, length(in), first, lies2, turns, basin < 0 ? -1 : before + length(in.subList(0, basin + 1)));
        w.begun = begun;
        w.between(out, goal);
        w.passages = Passage.on(w, visits);
        return w;
    }

    /** Which way the track runs there. */
    private static double track(double[][] track, Spot s) { double[] a = track[s.next - 1], b = track[s.next]; return Geo.bearing(a[0], a[1], b[0], b[1]); }

    private static void join(List<double[]> all, double[][] more) { for (int i = 1; i < more.length; i++) all.add(more[i]); }

    private static double length(List<double[]> l) {
        double km = 0;
        for (int i = 1; i < l.size(); i++) km += Geo.km(l.get(i - 1)[0], l.get(i - 1)[1], l.get(i)[0], l.get(i)[1]);
        return km;
    }
}
