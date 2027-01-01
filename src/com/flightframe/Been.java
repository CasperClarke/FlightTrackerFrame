package com.flightframe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Where each ship has been lying in the last months, and so where it is likely to go next: most sail the same few trips again and again.
 * Lines Q been of the livery file, from tools/liveries/ship_been.py, and what this frame has heard itself since. Main thread.
 */
final class Been {
    static final class Stop {
        final Ship.Port port;
        long comes, goes;
        Stop(Ship.Port port, long comes, long goes) { this.port = port; this.comes = comes; this.goes = goes; }
    }

    /** What it does after a call: how long it stays there, and the next port with its times. */
    static final class Next {
        double stays;       // In hours, 0 when not known.
        Ship.Port port;
        long comes;
    }

    private static final long HOUR = Ship.HOUR, DAY = 24 * HOUR, KEPT = 130 * DAY;
    private static final int MOST = 11000;   // Stops, about 37 for each of 300 ships: 400,000 letters.
    private static final double FAST = 22 * 1.852;   // In km/h, over the direct way.
    private static final Map<Long, List<Stop>> read = new HashMap<>(), heard = new HashMap<>();
    private static final Map<Long, Round> rounds = new HashMap<>();
    private static Object from, harbors;

    /** A trip that a ship sails again and again: its last one, and after how many days it begins anew. */
    static final class Round {
        List<Stop> all;     // What it was worked out from.
        final List<Stop> trip = new ArrayList<>();
        long takes;         // 0 for a ship without one.
        double sure;        // The part of its last calls that were the same one trip before.

        /** The first call that begins after that time, in another port than this one. Null when there is none within so many days. */
        Stop next(long after, Ship.Port not, int days) {
            Stop best = null;
            for (Stop x : trip) {
                if (x.port == not) continue;
                long by = Math.max(1, (long) Math.floor((after - x.comes) / (double) takes) + 1) * takes;
                if (best == null || x.comes + by < best.comes) best = new Stop(x.port, x.comes + by, x.goes + by);
            }
            return best == null || best.comes - after > days * DAY ? null : best;
        }
    }

    private static final double ROUND = 0.4, SURE = 0.6;  // From when on that is a trip; and when it is, already in the first days after its last call.
    private static final long SOON = 5 * DAY;

    /** The trip that it repeats, or null. */
    static Round round(Ship s) {
        List<Stop> all = of(s);
        Round r = rounds.get(s.ids[0]);
        if (r == null || r.all != all) {
            r = new Round();
            r.all = all;
            int n = all.size();
            long end = n == 0 ? 0 : all.get(n - 1).goes, last = n == 0 ? 0 : all.get(n - 1).comes;
            for (int d = 3; d <= 28 && n >= 5; d++) {
                int good = 0, bad = 0;
                for (Stop x : all) if (last - x.comes < 35 * DAY) { if (same(all, x.port, x.comes - d * DAY, 13) > 0) good++; else bad++; }
                double k = good / (double) Math.max(1, good + bad);
                if (good >= 4 && k >= ROUND && k > r.sure + 0.03) { r.sure = k; r.takes = d * DAY; }
            }
            if (r.takes > 0) for (Stop x : all) if (x.comes > last - r.takes + 13 * HOUR) r.trip.add(x);
            rounds.put(s.ids[0], r);
        }
        return r.takes > 0 ? r : null;
    }

    /** It lies there now, or lay there for that time. */
    static void saw(Ship s, Ship.Port p, long comes, long goes) {
        if (p == null || comes <= 0 || goes < comes) return;
        List<Stop> l = heard.get(s.ids[0]);
        if (l == null) heard.put(s.ids[0], l = new ArrayList<>());
        int i = l.size();
        while (i > 0 && l.get(i - 1).comes > comes) i--;
        Stop a = i > 0 ? l.get(i - 1) : null, b = i < l.size() ? l.get(i) : null;
        if (a != null && a.port.code.equals(p.code) && comes - a.goes < 14 * HOUR) a.goes = Math.max(a.goes, goes);
        else if (b != null && b.port.code.equals(p.code) && b.comes - goes < 14 * HOUR) b.comes = comes;
        else l.add(i, new Stop(p, comes, goes));
        while (!l.isEmpty() && goes - l.get(0).goes > KEPT) l.remove(0);
        read.remove(s.ids[0]);
    }

    /** All stops that are known, in their order. */
    static List<Stop> of(Ship s) {
        if (from != Tables.mark() || harbors != Ship.ports) { read.clear(); from = Tables.mark(); harbors = Ship.ports; }
        List<Stop> l = read.get(s.ids[0]);
        if (l != null) return l;
        l = new ArrayList<>();
        for (String[] f : Tables.of("been")) if (f[0].equals(String.valueOf(s.ids[0]))) l.addAll(read(f[1], f[2]));
        List<Stop> own = heard.get(s.ids[0]);
        if (own != null) for (Stop o : own) {
            Ship.Port p = Ship.port(o.port.code);
            if (p == null) continue;
            Stop n = new Stop(p, o.comes, o.goes);
            for (int i = l.size() - 1; i >= 0; i--) {  // The same call in the file: together.
                Stop x = l.get(i);
                if (x.goes + 6 * HOUR < n.comes || n.goes + 6 * HOUR < x.comes) continue;
                l.remove(i);
                if (x.port == p) { n.comes = Math.min(n.comes, x.comes); n.goes = Math.max(n.goes, x.goes); }
            }
            l.add(n);
        }
        Collections.sort(l, (a, b) -> Long.compare(a.comes, b.comes));
        read.put(s.ids[0], l);
        return l;
    }

    /** "20260901", "USMIA 12 22;BSNAS 36 46;...": hours since that day began, UTC. What makes no sense is left out. */
    static List<Stop> read(String first, String all) {
        List<Stop> out = new ArrayList<>();
        long start = Calls.first(first) * DAY;
        for (String c : all.split(";")) try {
            String[] f = c.split(" ");
            Ship.Port p = Ship.port(f[0]);
            long a = start + (long) Tables.number(f[1], 0, 9000) * HOUR, b = start + (long) Tables.number(f[2], 0, 9000) * HOUR;
            if (p != null && b >= a) out.add(new Stop(p, a, b));
        } catch (RuntimeException e) { }
        return out;
    }

    /** When it came into the port where it lies at that time, or 0. */
    static long came(Ship s, Ship.Port p, long at) {
        for (Stop x : of(s)) if (x.port == p && x.comes <= at && at - x.goes < 14 * HOUR) return x.comes;
        return 0;
    }

    /**
     * When it leaves a port where nobody hears it go. In a port that it knows ships keep to the clock, whenever they came in: so between that and
     * its usual stay, in hours. came: when it tied up there, or 0; at: when it was last known to lie there, or is thought to have come in.
     */
    static long leaves(Ship s, Ship.Port p, long came, long at, double stays) {
        long by = (came > 0 ? came : at) + (long) (stays * HOUR);
        List<Long> clock = new ArrayList<>();
        List<Stop> all = of(s);
        for (int i = all.size() - 1; i >= 0 && clock.size() < 12; i--) {
            Stop x = all.get(i);
            if (x.port == p && x.goes < at - DAY && x.goes - x.comes >= 3 * HOUR && x.goes - x.comes <= 30 * HOUR) clock.add(at + (x.goes - at % DAY + 400 * DAY) % DAY);
        }
        if (clock.size() > 1) {
            Collections.sort(clock);
            long then = clock.get((int) (clock.size() * 0.6));
            if (then - at > 2 * HOUR && Math.abs(then - by) < 8 * HOUR) by = (then + by) / 2;
        }
        return Math.max(at + HOUR, by);
    }

    /**
     * It lay in a until it left, and is bound for b, where it comes in then; without b, what comes after a. Finds the time in its own past that
     * is most like this one, by where it was before, where it goes, the day of the week and how long ago that is, and goes on as it did then.
     * Null when nothing fits.
     */
    static Next after(Ship s, Ship.Port a, long left, Ship.Port b, long comes) {
        List<Stop> all = of(s);
        long t0 = b != null ? comes : left, least = 130 * HOUR;
        if (all.size() < 4 || t0 <= 0) return null;
        Round r = round(s);
        if (r != null && (r.sure >= SURE || t0 - all.get(all.size() - 1).goes > SOON)) {
            Ship.Port last = b != null ? b : a;
            Next n = new Next();
            Stop here = b == null ? null : r.next(comes - 16 * HOUR, null, 2);
            if (here != null && here.port == b && here.goes > comes + 3 * HOUR) n.stays = (here.goes - comes) / (double) HOUR;
            long gone = b == null ? left : comes + (long) ((n.stays > 0 ? n.stays : Habits.STAY) * HOUR), from = Math.max(t0, gone - 6 * HOUR);
            Stop back = last == null ? null : r.next(gone + 6 * HOUR, null, 8);
            if (back != null && back.port == last && back.comes - gone > DAY) {  // It comes back there, and nobody heard it between.
                Map<Ship.Port, Integer> often = new HashMap<>();
                long most = 0;
                for (Stop x : all) {
                    long needs = (long) (Geo.km(last.lat, last.lon, x.port.lat, x.port.lon) / FAST * HOUR);
                    if (x.port == last || needs < 3 * HOUR || 2 * needs + 8 * HOUR > back.comes - gone) continue;
                    int k = often.containsKey(x.port) ? often.get(x.port) + 1 : 1;
                    often.put(x.port, k);
                    if (k > most) { most = k; n.port = x.port; n.comes = gone + Math.max(needs, (back.comes - gone) / 2 - 5 * HOUR); }
                }
                if (n.port != null) return n;
            }
            for (int i = 0; i < 4; i++) {
                Stop x = r.next(from, last, 8);
                if (x == null) break;
                long needs = last == null ? 0 : (long) (Geo.km(last.lat, last.lon, x.port.lat, x.port.lon) / FAST * HOUR);
                if (x.comes - gone >= needs - 10 * HOUR) { n.port = x.port; n.comes = Math.max(x.comes, gone + needs); return n; }
                from = x.comes;
            }
        }
        double best = -1e9;
        long shift = 0;
        for (Stop x : all) for (int by = 0; by < 2; by++) {
            Ship.Port p = by == 0 ? a : b;
            if (p == null || x.port != p) continue;
            long sh = by == 0 ? left - x.goes : comes - x.comes;
            if (sh < least || by == 0 && left <= 0) continue;
            double v = like(all, sh, a, left, b, comes, t0);
            if (v > best) { best = v; shift = sh; }
        }
        if (best < 0) return null;
        Next n = new Next();
        long gone = t0;
        if (b != null) {
            for (Stop x : all) if (x.port == b && Math.abs(x.comes + shift - comes) < 16 * HOUR && x.goes - x.comes >= 3 * HOUR && x.goes - x.comes < 30 * HOUR) n.stays = (x.goes - x.comes) / (double) HOUR;
            gone += (long) ((n.stays > 0 ? n.stays : Habits.STAY) * HOUR);
        }
        Ship.Port last = b != null ? b : a;
        for (Stop x : all) {
            long in = x.comes + shift, out = x.goes + shift;
            if (in <= t0 || out < gone - 2 * HOUR || x.port == last && in - gone < DAY) continue;
            if (in - gone > 6 * DAY) return null;
            long needs = last == null ? 0 : (long) (Geo.km(last.lat, last.lon, x.port.lat, x.port.lon) / FAST * HOUR);
            if (in - gone < needs - 10 * HOUR) continue;
            if (x.port == last) return null;  // Something is missing between.
            // A leg that slow hides a stop that nobody heard. Better what is usual then.
            if (last != null && in - gone > 4 * DAY && in - gone > 3 * needs) return null;
            n.port = x.port;
            n.comes = Math.max(in, gone + needs);
            return n;
        }
        return null;
    }

    /** How much the days before were like those so long before. */
    private static double like(List<Stop> all, long sh, Ship.Port a, long left, Ship.Port b, long comes, long t0) {
        double v = 0;
        for (Stop x : all) {
            if (x.comes > t0 || t0 - x.goes > 21 * DAY) continue;
            v += Math.pow(0.5, (t0 - x.goes) / (double) (7 * DAY)) * same(all, x.port, x.comes - sh, 14);
        }
        if (a != null && left > 0 && (all.isEmpty() || !has(all, a, left))) v += same(all, a, left - sh - 9 * HOUR, 14);
        if (b != null) { int k = same(all, b, comes - sh, 16); v += k > 0 ? 3 : k < 0 ? -2 : 0; }
        double week = sh / (double) (7 * DAY);
        if (Math.abs(week - Math.round(week)) * 7 < 0.45) v += 2;
        v -= sh / (double) DAY / 45;
        return v;
    }

    private static boolean has(List<Stop> all, Ship.Port p, long at) {
        for (Stop x : all) if (x.port == p && x.comes - 6 * HOUR < at && at < x.goes + 6 * HOUR) return true;
        return false;
    }

    /** 1 when it came into that port about then, -1 when it was in another one, 0 when nobody knows. */
    private static int same(List<Stop> all, Ship.Port p, long at, int hours) {
        int k = 0;
        for (Stop x : all) {
            if (Math.abs(x.comes - at) >= hours * HOUR) continue;
            if (x.port == p) return 1;
            if (Math.abs(x.comes - at) < 8 * HOUR) k = -1;
        }
        return k;
    }

    // ------------------------------------------------------------ over a restart

    /**
     * What it takes to write them down: ships, times and ports. With more than MOST the oldest stops of all ships are let go: the livery file
     * has those, and Ships reads no file that is much longer.
     */
    static Object[] keep() {
        int n = 0;
        for (List<Stop> l : heard.values()) n += l.size();
        if (n > MOST) {
            long[] ends = new long[n];
            int i = 0;
            for (List<Stop> l : heard.values()) for (Stop x : l) ends[i++] = x.goes;
            java.util.Arrays.sort(ends);
            long since = ends[n - MOST * 9 / 10];  // Some more, so that it isn't needed every time.
            n = 0;
            for (List<Stop> l : heard.values()) { for (int j = l.size() - 1; j >= 0; j--) if (l.get(j).goes < since) l.remove(j); n += l.size(); }
            read.clear();
        }
        long[] all = new long[3 * n];
        String[] ports = new String[n];
        int i = 0;
        for (Map.Entry<Long, List<Stop>> e : heard.entrySet()) for (Stop x : e.getValue()) { all[3 * i] = e.getKey(); all[3 * i + 1] = x.comes / 60000; all[3 * i + 2] = x.goes / 60000; ports[i++] = x.port.code; }
        return new Object[] {all, ports};
    }

    /** From keep(). Any thread, for with many stops it takes a moment. */
    static String text(Object[] kept) {
        long[] all = (long[]) kept[0];
        String[] ports = (String[]) kept[1];
        StringBuilder b = new StringBuilder(36 * ports.length);
        for (int i = 0; i < ports.length; i++) b.append(all[3 * i]).append(' ').append(ports[i]).append(' ').append(all[3 * i + 1]).append(' ').append(all[3 * i + 2]).append('\n');
        return b.toString();
    }

    static void open(String kept) {
        for (String l : kept.split("\n")) try {
            String[] f = l.split(" ");
            Ship s = Ship.of(Long.parseLong(f[0]));
            if (s != null) saw(s, Ship.port(f[1]), Long.parseLong(f[2]) * 60000, Long.parseLong(f[3]) * 60000);
        } catch (RuntimeException e) { }
    }

    private Been() {}
}
