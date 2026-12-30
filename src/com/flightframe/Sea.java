package com.flightframe;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Where there is water, and from that the way a ship is thought to take. assets/sea.bin, made by tools/make_sea.py, has
 * one bit for each quarter of a degree; the livery file has the same with corrections. Land isn't quite closed: a way over it counts as very long, which leads through the
 * canals of Panama and Suez, up rivers and into fjords. Any thread but the main one.
 */
final class Sea {
    static final int WIDE = 1440, TALL = 580;
    private static final int LAND = 25;
    private final byte[] bits = new byte[WIDE * TALL / 8];

    Sea(InputStream from) throws IOException {
        try (InputStream in = from) {
            int n = 0;
            for (int k; n < bits.length && (k = in.read(bits, n, bits.length - n)) > 0; ) n += k;
            if (n < bits.length) throw new IOException("sea");
        }
    }

    /** The one in the livery file, or null when it hasn't got all of it: a line for each row, how many squares are water, land, water and so on. */
    static Sea drawn() {
        List<String[]> rows = Tables.of("sea");
        if (rows.size() != TALL) return null;
        try { return new Sea(rows); } catch (RuntimeException e) { android.util.Log.w("FlightFrame", "sea", e); return null; }
    }

    private Sea(List<String[]> rows) {
        boolean[] had = new boolean[TALL];
        for (String[] f : rows) {
            int row = Integer.parseInt(f[0]), at = 0;
            boolean land = false;
            if (had[row]) throw new IllegalArgumentException("twice: " + row);
            had[row] = true;
            for (String n : f[1].split(" ")) {
                int many = Integer.parseInt(n);
                if (many < 0 || at + many > WIDE) throw new IllegalArgumentException("row " + row);
                if (land) for (int i = row * WIDE + at; i < row * WIDE + at + many; i++) bits[i >> 3] |= (byte) (0x80 >> (i & 7));
                at += many;
                land = !land;
            }
            if (at != WIDE) throw new IllegalArgumentException("row " + row);
        }
    }

    private static int row(double lat) { return Math.max(0, Math.min(TALL - 1, (int) Math.floor((80 - lat) * 4))); }
    private static int column(double lon) { return (((int) Math.floor((lon + 180) * 4)) % WIDE + WIDE) % WIDE; }
    private static double lat(int cell) { return 80 - (cell / WIDE + 0.5) / 4; }
    private static double lon(int cell) { return (cell % WIDE + 0.5) / 4 - 180; }

    private boolean land(int cell) { return (bits[cell >> 3] & 0x80 >> (cell & 7)) != 0; }
    boolean land(double lat, double lon) { return land(row(lat) * WIDE + column(lon)); }

    /** How far the nearest land is in km, to within half a cell; most if there is none that near. */
    double shore(double lat, double lon, double most) {
        double tall = 27.8, wide = tall * Math.max(0.1, Math.cos(Math.toRadians(lat))), best = most;
        int r = row(lat), c = column(lon), down = (int) Math.ceil(most / tall), over = (int) Math.ceil(most / wide);
        for (int y = Math.max(0, r - down); y <= Math.min(TALL - 1, r + down); y++) for (int x = -over; x <= over; x++) {
            int cell = y * WIDE + ((c + x) % WIDE + WIDE) % WIDE;
            if (!land(cell)) continue;
            // To the cell's edge, not its middle.
            double dy = Math.max(0, Math.abs(lat(cell) - lat) - 0.125) * 4 * tall, dx = Math.max(0, Math.abs(turn(lon, lon(cell))) - 0.125) * 4 * wide;
            best = Math.min(best, Math.hypot(dx, dy));
        }
        return best;
    }

    /** A way over the sea: places {latitude, longitude}, and how far each is from the start in km. */
    static final class Way {
        final double[][] at;
        final double[] far;
        double bend;           // Up to here, in km, it only goes straight on.

        private final double out, in;        // How much of it is a channel, at its start and at its end, in km.
        private final float first, last;     // How the ship lies at its berths there, or -1.
        private static final double CHANNEL = 15, SLOW = 1.2, DOCK = 0.6, CRAWL = 7, ROUND = 0.15, SPIN = 20;  // Up to so far from a berth it takes that much longer, and close to it that much more; and so near a basin it turns, which takes long.
        private double turns = -1, turns2 = -1;   // Where it turns in a basin, on the way out and on the way in, in km. 0: it already has.
        private boolean astern, astern2;          // Whether it goes backwards between the berth and the basin.

        Way(List<double[]> places) { this(places, 0, 0, -1, -1); }

        Way(List<double[]> places, double out, double in, float first, float last) {
            this.out = out; this.in = in; this.first = first; this.last = last;
            at = places.toArray(new double[0][]);
            far = new double[at.length];
            for (int i = 1; i < at.length; i++) far[i] = far[i - 1] + Geo.km(at[i - 1][0], at[i - 1][1], at[i][0], at[i][1]);
        }

        Way(List<double[]> places, double out, double in, float first, float last, double turns, double turns2) {
            this(places, out, in, first, last);
            this.turns = turns; this.turns2 = turns2;
            if (turns >= 0) astern = Math.abs(turn(between(0.13, Math.max(0.2, Math.min(turns, 0.6))), first)) > 90;
            if (turns2 >= 0) astern2 = Math.abs(turn(between(Math.min(length() - 0.2, Math.max(turns2, length() - 0.6)), length() - 0.13), last)) > 90;
        }

        double length() { return far[far.length - 1]; }

        /** Whether it begins or ends in a channel. */
        boolean channels() { return out > 0 || in > 0; }

        /** Whether it is in a channel there, and near the berth. */
        boolean inside(double km) { return first >= 0 && km < Math.min(out, 7) || last >= 0 && length() - km < Math.min(in, 7); }

        /** Its length as time counts it: a ship is slow in a channel, and slowest at the berth. */
        double weight() { return weight(length()); }

        private double weight(double km) {
            double w = km, rest = length() - km;
            if (out > 0) w += SLOW * Math.min(km, Math.min(out, CHANNEL));
            if (first >= 0) w += CRAWL * Math.min(km, DOCK);
            if (in > 0) { double c = Math.min(in, CHANNEL); w += SLOW * Math.max(0, c - rest); }
            if (last >= 0) w += CRAWL * Math.max(0, DOCK - rest);
            if (turns > 0) w += SPIN * Math.max(0, Math.min(2 * ROUND, km - turns + ROUND));
            if (turns2 > 0) w += SPIN * Math.max(0, Math.min(2 * ROUND, km - turns2 + ROUND));
            return w;
        }

        /** The same way with another before it, which only goes straight on. */
        Way after(Way before) {
            List<double[]> all = new ArrayList<>();
            all.add(before.at[0]);
            all.addAll(Arrays.asList(at));
            Way w = new Way(all, 0, in, -1, last, -1, turns2 < 0 ? -1 : before.length() + turns2);
            w.bend = before.length();
            return w;
        }

        /** How far it has come, in km, when it was at "from" and since then this share of the time has gone by. */
        double after(double from, double share) {
            double before = weight(from) / weight();
            return gone(before + (1 - before) * Math.max(0, Math.min(1, share)));
        }

        /** How far it has come, in km, after this share of the time. */
        double gone(double share) {
            if (!channels()) return length() * Math.max(0, Math.min(1, share));
            double want = weight() * Math.max(0, Math.min(1, share)), a = 0, b = length();
            for (int i = 0; i < 26; i++) { double c = (a + b) / 2; if (weight(c) < want) a = c; else b = c; }
            return share >= 1 ? length() : (a + b) / 2;
        }

        /** Latitude, longitude and course after so many km. In a channel it turns gradually, in a basin round, and at a berth to how it lies there. */
        double[] after(double km) {
            double[] p = on(km);
            double end = length(), rest = end - km;
            boolean leaving = out > 0 && km < out, coming = in > 0 && rest < in;
            if (!leaving && !coming) return p;
            double course, basin = leaving && turns > 0 && Math.abs(km - turns) < ROUND ? turns : coming && turns2 > 0 && Math.abs(km - turns2) < ROUND ? turns2 : -1;
            if (basin >= 0) {
                double before = Math.min(ROUND, basin * 0.4), then = Math.min(ROUND, (end - basin) * 0.4), k = Math.max(0, Math.min(1, (km - basin + before) / (before + then)));
                course = course(basin - before);
                course += turn(course, course(basin + then)) * k * k * (3 - 2 * k);
            } else course = course(km);
            p[2] = (course % 360 + 360) % 360;
            return p;
        }

        private double between(double a, double b) { double[] p = on(a), q = on(b); return Geo.bearing(p[0], p[1], q[0], q[1]); }

        /** Where the bow points there, but for the turn in a basin. */
        private double course(double km) {
            double end = length(), rest = end - km, low = first >= 0 ? 0.13 : 0, high = last >= 0 ? end - 0.13 : end;
            boolean out = turns > 0 && km < turns, in = turns2 >= 0 && km >= turns2;  // Between a berth and its basin.
            if (out && turns < 0.45) return first;  // The basin is right beside the pier: it turns, and slides over.
            if (in && turns2 > 0 && end - turns2 < 0.45) return last;
            if (out) high = turns; else if (turns > 0) low = turns;
            if (in) low = Math.max(low, turns2); else if (turns2 >= 0) high = turns2;
            double a = Math.max(low, km - 0.2), b = Math.min(high, km + 0.2);
            if (b - a < 0.05) { a = Math.max(0, Math.min(a, b) - 0.1); b = Math.min(end, a + 0.2); }
            double course = between(a, b) + (out && astern || in && astern2 ? 180 : 0);
            // Turned to how it lies before it slides over to the pier, but only after the basin.
            double zone = Math.min(DOCK, turns > 0 ? turns * 0.6 : DOCK), zone2 = Math.min(DOCK, turns2 > 0 ? (end - turns2) * 0.6 : DOCK), k = -1;
            float berth = -1;
            if (first >= 0 && this.out > 0 && km < zone) { berth = first; k = (zone - km) / Math.max(0.05, zone - 0.12); }
            else if (last >= 0 && this.in > 0 && rest < zone2) { berth = last; k = (zone2 - rest) / Math.max(0.05, zone2 - 0.12); }
            if (berth >= 0) { k = Math.max(0, Math.min(1, k)); course += turn(course, berth) * k * k * (3 - 2 * k); }
            return course;
        }

        private double[] on(double km) {
            int i = 1;
            while (i < at.length - 1 && far[i] < km) i++;
            double[] a = at[i - 1], b = at[i];
            double span = far[i] - far[i - 1], k = span <= 0 ? 1 : Math.max(0, Math.min(1, (km - far[i - 1]) / span)), turn = turn(a[1], b[1]);
            return new double[] {a[0] + (b[0] - a[0]) * k, wrap(a[1] + turn * k), Geo.bearing(a[0], a[1], b[0], b[1])};
        }
    }

    static double turn(double from, double to) { double d = (to - from) % 360; return d > 180 ? d - 360 : d < -180 ? d + 360 : d; }
    private static double wrap(double lon) { return lon > 180 ? lon - 360 : lon < -180 ? lon + 360 : lon; }

    /** The way between two places. Always finds one. */
    Way way(double lat1, double lon1, double lat2, double lon2) {
        int from = row(lat1) * WIDE + column(lon1), to = row(lat2) * WIDE + column(lon2);
        List<double[]> out = new ArrayList<>();
        out.add(new double[] {lat1, lon1});
        if (from != to && !clear(lat1, lon1, lat2, lon2)) {
            int[] cells = search(from, to);
            double[] last = out.get(0);
            // Only the corners stay: as far as can be seen over open water.
            for (int i = 1; i < cells.length; i++) {
                double[] here = {lat(cells[i]), lon(cells[i])}, before = {lat(cells[i - 1]), lon(cells[i - 1])};
                if (i > 1 && !clear(last[0], last[1], here[0], here[1])) { out.add(before); last = before; }
            }
        }
        out.add(new double[] {lat2, lon2});
        return new Way(out);
    }

    /** Straight on, as far as there is water. */
    Way straight(double lat1, double lon1, double lat2, double lon2) {
        double dx = turn(lon1, lon2), dy = lat2 - lat1, free = 0;
        int n = Math.max(1, (int) Math.ceil(Math.max(Math.abs(dx), Math.abs(dy)) * 16)), from = row(lat1) * WIDE + column(lon1);
        for (int i = 1; i <= n; i++) {
            int cell = row(lat1 + dy * i / n) * WIDE + column(lon1 + dx * i / n);
            if (cell != from && land(cell)) break;
            free = i / (double) n;
        }
        List<double[]> out = new ArrayList<>();
        out.add(new double[] {lat1, lon1});
        out.add(new double[] {lat1 + dy * free, wrap(lon1 + dx * free)});
        return new Way(out);
    }

    /** Whether a straight line on the grid meets no land between its ends. */
    private boolean clear(double lat1, double lon1, double lat2, double lon2) {
        double dx = turn(lon1, lon2), dy = lat2 - lat1;
        int n = (int) Math.ceil(Math.max(Math.abs(dx), Math.abs(dy)) * 8), a = row(lat1) * WIDE + column(lon1), b = row(lat2) * WIDE + column(lon2);
        for (int i = 1; i < n; i++) {
            int cell = row(lat1 + dy * i / n) * WIDE + column(lon1 + dx * i / n);
            if (cell != a && cell != b && land(cell)) return false;
        }
        return true;
    }

    private int[] search(int from, int to) {
        float[] cost = new float[WIDE * TALL];
        byte[] came = new byte[cost.length];
        Arrays.fill(cost, Float.MAX_VALUE);
        cost[from] = 0;
        Heap open = new Heap();
        double latTo = Math.toRadians(lat(to)), sinTo = Math.sin(latTo), cosTo = Math.cos(latTo), lonTo = lon(to);
        float[] east = new float[TALL], slant = new float[TALL];
        for (int r = 0; r < TALL; r++) { east[r] = (float) (27.8 * Math.cos(Math.toRadians(80 - (r + 0.5) / 4))); slant[r] = (float) Math.hypot(east[r], 27.8); }
        open.add(from, 0);
        while (open.size > 0) {
            int cell = open.take();
            if (came[cell] >= 16) continue;  // Done before.
            came[cell] |= 16;
            if (cell == to) break;
            int r = cell / WIDE, c = cell % WIDE;
            for (int d = 0; d < 8; d++) {
                int nr = r + DOWN[d], next = nr * WIDE + (c + OVER[d] + WIDE) % WIDE;
                if (nr < 0 || nr >= TALL || came[next] >= 16) continue;
                float step = (DOWN[d] == 0 ? east[r] : OVER[d] == 0 ? 27.8f : slant[r]) * (next != to && land(next) ? LAND : 1), all = cost[cell] + step;
                if (all >= cost[next]) continue;
                cost[next] = all;
                came[next] = (byte) d;
                double la = Math.toRadians(lat(next));
                double left = 6371 * Math.acos(Math.max(-1, Math.min(1, Math.sin(la) * sinTo + Math.cos(la) * cosTo * Math.cos(Math.toRadians(lon(next) - lonTo)))));
                open.add(next, all + (float) left * 0.98f);
            }
        }
        int n = 1;
        for (int c = to; c != from; c = back(c, came[c] & 7)) n++;
        int[] out = new int[n];
        for (int c = to; ; c = back(c, came[c] & 7)) { out[--n] = c; if (c == from) return out; }
    }

    private static final int[] DOWN = {0, 0, 1, -1, 1, 1, -1, -1}, OVER = {1, -1, 0, 0, 1, -1, 1, -1};
    private static int back(int cell, int d) { return (cell / WIDE - DOWN[d]) * WIDE + (cell % WIDE - OVER[d] + WIDE) % WIDE; }

    /** The nearest first. */
    private static final class Heap {
        int[] cells = new int[4096];
        float[] rank = new float[4096];
        int size;

        void add(int cell, float r) {
            if (size == cells.length) { cells = Arrays.copyOf(cells, size * 2); rank = Arrays.copyOf(rank, size * 2); }
            int i = size++;
            for (int up; i > 0 && rank[up = (i - 1) / 2] > r; i = up) { cells[i] = cells[up]; rank[i] = rank[up]; }
            cells[i] = cell; rank[i] = r;
        }

        int take() {
            int out = cells[0], last = cells[--size];
            float r = rank[size];
            int i = 0;
            for (int k; (k = 2 * i + 1) < size; i = k) {
                if (k + 1 < size && rank[k + 1] < rank[k]) k++;
                if (rank[k] >= r) break;
                cells[i] = cells[k]; rank[i] = rank[k];
            }
            cells[i] = last; rank[i] = r;
            return out;
        }
    }
}
