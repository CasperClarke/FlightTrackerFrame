package com.flightframe;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Where there is water, and from that the way a ship is thought to take. assets/sea.bin, made by tools/make_sea.py, has
 * one bit for each quarter of a degree. Land isn't quite closed: a way over it counts as very long, which leads through the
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

        Way(List<double[]> places) {
            at = places.toArray(new double[0][]);
            far = new double[at.length];
            for (int i = 1; i < at.length; i++) far[i] = far[i - 1] + Geo.km(at[i - 1][0], at[i - 1][1], at[i][0], at[i][1]);
        }

        double length() { return far[far.length - 1]; }

        /** Latitude, longitude and course after so many km. */
        double[] after(double km) {
            int i = 1;
            while (i < at.length - 1 && far[i] < km) i++;
            double[] a = at[i - 1], b = at[i];
            double span = far[i] - far[i - 1], k = span <= 0 ? 1 : Math.max(0, Math.min(1, (km - far[i - 1]) / span)), turn = turn(a[1], b[1]);
            return new double[] {a[0] + (b[0] - a[0]) * k, wrap(a[1] + turn * k), Geo.bearing(a[0], a[1], b[0], b[1])};
        }
    }

    private static double turn(double from, double to) { double d = (to - from) % 360; return d > 180 ? d - 360 : d < -180 ? d + 360 : d; }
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

    /** Straight on to the second place, or as far as there is water, and from there to the third. */
    Way way(double lat1, double lon1, double lat2, double lon2, double lat3, double lon3) {
        Way a = straight(lat1, lon1, lat2, lon2);
        double[] end = a.at[1];
        Way b = way(end[0], end[1], lat3, lon3);
        List<double[]> all = new ArrayList<>();
        all.add(a.at[0]);
        all.addAll(Arrays.asList(b.at));
        Way w = new Way(all);
        w.bend = a.length();
        return w;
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
