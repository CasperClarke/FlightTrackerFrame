package com.flightframe;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Where there is water, and from that the way a ship is thought to take. assets/coast.bin, made by tools/make_coast.py from the
 * real coastlines, has squares of a quarter of a degree, and those at a coast have 16 x 16 parts of about a mile. A way is first looked
 * for from square to square and then, beside that, from part to part. Land counts as very long instead of closed, so that there is
 * always a way. Canals are lanes, lines "lane" in the livery file. Any thread but the main one.
 */
final class Sea {
    static final int WIDE = 1440, TALL = 580;  // Squares.
    private static final int FINE = 16, ACROSS = WIDE * FINE, DOWNWARD = TALL * FINE;
    private static final int OPEN = 0, NEAR = 1, TIGHT = 2, LAND = 3;  // A part: open sea, close to land, with some land in it, land.
    private static final float[] COST = {1, 1.4f, 9, 150}, LINKED = {1, 3, 40, 40};
    private final char[] kind = new char[WIDE * TALL];  // 0: water, 1: land, else 2 more than its place in parts.
    private final short[] links = new short[WIDE * TALL];  // How to get to the squares to the east, southwest, south and southeast.
    private final byte[] parts;
    private final List<Way> lanes = new ArrayList<>();

    Sea(InputStream from, List<String[]> lanes) throws IOException {
        try (InputStream in = from) {
            byte[] b = full(in, new byte[WIDE * TALL]);
            int n = 0;
            for (int i = 0; i < b.length; i++) kind[i] = b[i] < 2 ? (char) b[i] : (char) (2 + n++);
            for (int i = 0; i < TALL; i++) {
                byte[] row = full(in, new byte[WIDE * 2]);
                for (int k = 0; k < WIDE; k++) links[i * WIDE + k] = (short) (row[2 * k] << 8 | row[2 * k + 1] & 255);
            }
            parts = full(in, new byte[n * FINE * FINE / 4]);
        }
        for (String[] f : lanes) this.lanes.add(lane(f[1]));
    }

    private static byte[] full(InputStream in, byte[] b) throws IOException {
        int n = 0;
        for (int k; n < b.length && (k = in.read(b, n, b.length - n)) > 0; ) n += k;
        if (n < b.length) throw new IOException("coast");
        return b;
    }

    /** "9.36,-79.92 9.33,-79.92 ...": a way that is known. Throws when it is none. */
    static Way lane(String s) {
        List<double[]> at = new ArrayList<>();
        for (String p : s.split(" ")) { String[] f = p.split(","); at.add(new double[] {Tables.number(f[0], -65, 80), Tables.number(f[1], -180, 180)}); }
        if (at.size() < 2) throw new IllegalArgumentException("lane");
        return new Way(at);
    }

    private static int row(double lat) { return Math.max(0, Math.min(TALL - 1, (int) Math.floor((80 - lat) * 4))); }
    private static int column(double lon) { return (((int) Math.floor((lon + 180) * 4)) % WIDE + WIDE) % WIDE; }
    private static int cell(double lat, double lon) { return row(lat) * WIDE + column(lon); }
    private static double lat(int cell) { return 80 - (cell / WIDE + 0.5) / 4; }
    private static double lon(int cell) { return (cell % WIDE + 0.5) / 4 - 180; }

    // The same for parts: rows and columns, 64 to a degree.
    private static int fineRow(double lat) { return Math.max(0, Math.min(DOWNWARD - 1, (int) Math.floor((80 - lat) * 64))); }
    private static int fineColumn(double lon) { return (((int) Math.floor((lon + 180) * 64)) % ACROSS + ACROSS) % ACROSS; }
    private static double fineLat(int r) { return 80 - (r + 0.5) / 64; }
    private static double fineLon(int c) { return (c + 0.5) / 64 - 180; }

    private int state(int r, int c) {
        int k = kind[(r >> 4) * WIDE + (c >> 4)];
        if (k < 2) return k == 1 ? LAND : OPEN;
        int i = (r & 15) * FINE + (c & 15);
        return parts[(k - 2) * (FINE * FINE / 4) + (i >> 2)] >> 6 - 2 * (i & 3) & 3;
    }

    /** Whether there is land there, to within a mile. */
    boolean land(double lat, double lon) { return state(fineRow(lat), fineColumn(lon)) >= TIGHT; }

    /** How far the nearest land is in km, to within a mile; most if there is none that near. */
    double shore(double lat, double lon, double most) {
        double tall = 27.8, wide = tall * Math.max(0.1, Math.cos(Math.toRadians(lat))), best = most;
        int r = row(lat), c = column(lon), down = (int) Math.ceil(most / tall), over = (int) Math.ceil(most / wide);
        for (int y = Math.max(0, r - down); y <= Math.min(TALL - 1, r + down); y++) for (int x = -over; x <= over; x++) {
            int cell = y * WIDE + ((c + x) % WIDE + WIDE) % WIDE;
            if (kind[cell] == 0) continue;
            double north = Math.abs(lat(cell) - lat), east = Math.abs(turn(lon, lon(cell)));
            // To the square's edge, not its middle.
            double edge = Math.hypot(Math.max(0, east - 0.125) * 4 * wide, Math.max(0, north - 0.125) * 4 * tall);
            if (edge >= best) continue;
            if (kind[cell] == 1) { best = edge; continue; }
            for (int i = 0; i < FINE * FINE; i++) {
                int fr = y * FINE + i / FINE, fc = (cell % WIDE) * FINE + i % FINE;
                if (state(fr, fc) >= TIGHT) best = Math.min(best, Math.hypot(turn(lon, fineLon(fc)) * 4 * wide, (fineLat(fr) - lat) * 4 * tall));
            }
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
        double[] from = {lat1, lon1}, to = {lat2, lon2};
        List<double[]> out = new ArrayList<>();
        out.add(from);
        if (clear(from, to, OPEN)) { out.add(to); return new Way(out); }
        int[] cells = search(cell(lat1, lon1), cell(lat2, lon2));
        int start = 0;
        double[] last = from;
        for (int i = 1; i < cells.length; i++) if (cells[i] < 0) {  // Through a canal: a way to its end, and one from the other end.
            int n = -1 - cells[i];
            Way lane = lanes.get(n / 2);
            double[][] at = lane.at;
            boolean back = n % 2 == 1;
            fine(last, at[back ? at.length - 1 : 0], Arrays.copyOfRange(cells, start, i), out);
            for (int k = 1; k < at.length; k++) out.add(at[back ? at.length - 1 - k : k]);
            last = at[back ? 0 : at.length - 1];
            start = i + 1;
        }
        fine(last, to, Arrays.copyOfRange(cells, start, cells.length), out);
        return new Way(out);
    }

    /** Straight on, as far as there is water. */
    Way straight(double lat1, double lon1, double lat2, double lon2) {
        double dx = turn(lon1, lon2), dy = lat2 - lat1, free = 0;
        int n = Math.max(1, (int) Math.ceil(Math.max(Math.abs(dx), Math.abs(dy)) * 128));
        boolean out = false;  // Whether it has left the land that it may begin beside.
        for (int i = 1; i <= n; i++) {
            boolean land = land(lat1 + dy * i / n, wrap(lon1 + dx * i / n));
            if (land && (out || i > 6)) break;
            out |= !land;
            free = i / (double) n;
        }
        List<double[]> out2 = new ArrayList<>();
        out2.add(new double[] {lat1, lon1});
        out2.add(new double[] {lat1 + dy * free, wrap(lon1 + dx * free)});
        return new Way(out2);
    }

    /** Whether a straight line on the chart meets nothing worse than that, but for the parts where it begins and ends. */
    private boolean clear(double[] a, double[] b, int worst) {
        double dx = turn(a[1], b[1]), dy = b[0] - a[0];
        int n = (int) Math.ceil(Math.max(Math.abs(dx), Math.abs(dy)) * 128), r1 = fineRow(a[0]), c1 = fineColumn(a[1]), r2 = fineRow(b[0]), c2 = fineColumn(b[1]), seen = 0;
        for (int i = 1; i < n; ) {
            int r = fineRow(a[0] + dy * i / n), c = fineColumn(a[1] + dx * i / n);
            if (kind[(r >> 4) * WIDE + (c >> 4)] == 0) { seen = i; i = Math.min(n - 1, i + 8); if (i == seen) return true; continue; }  // Over open sea in leaps,
            if (i > seen + 1) { i = seen + 1; seen = i; continue; }  // and back where that ends.
            if (state(r, c) > worst && !(r == r1 && c == c1) && !(r == r2 && c == c2)) return false;
            seen = i++;
        }
        return true;
    }

    /** Whether a straight line has no land between its ends, to within a mile. */
    boolean clear(double lat1, double lon1, double lat2, double lon2) { return clear(new double[] {lat1, lon1}, new double[] {lat2, lon2}, NEAR); }

    /** From one place to another along these squares: put into out, without the start. Far from land only the squares count. */
    private void fine(double[] from, double[] to, int[] cells, List<double[]> out) {
        List<double[]> all = new ArrayList<>();
        all.add(from);
        double[] last = from;
        int start = 0, n = cells.length;
        for (int i = 1; i < n - 1; i++) {
            int k = i;
            while (k < n - 1 && far(cells[k])) k++;
            if (k - i < 4) { i = k; continue; }
            double[] in = {lat(cells[i]), lon(cells[i])};
            parts(last, in, Arrays.copyOfRange(cells, start, i + 1), all);
            for (int j = i + 1; j < k; j++) all.add(new double[] {lat(cells[j]), lon(cells[j])});
            start = k - 1;
            last = all.get(all.size() - 1);
            i = k;
        }
        parts(last, to, Arrays.copyOfRange(cells, start, n), all);
        all = pulled(all);
        // The way on the chart only knows eight directions. Pulled tight at its corners, again and again, it becomes the shortest.
        for (int round = 0; round < 6 && all.size() > 2; round++) {
            List<double[]> cut = new ArrayList<>();
            cut.add(from);
            for (int i = 1; i < all.size() - 1; i++) {
                double[] a = all.get(i - 1), b = all.get(i), c = all.get(i + 1);
                double k = 0.5;
                while (k > 0.05 && !clear(part(b, a, k), part(b, c, k), OPEN)) k /= 2;
                if (k > 0.05 && Math.abs(turn(Geo.bearing(a[0], a[1], b[0], b[1]), Geo.bearing(b[0], b[1], c[0], c[1]))) > 4 && clear(a, b, OPEN) && clear(b, c, OPEN)) { cut.add(part(b, a, k)); cut.add(part(b, c, k)); } else cut.add(b);
            }
            cut.add(to);
            all = pulled(cut);
        }
        out.addAll(all.subList(1, all.size()));
    }

    /** Without the corners that aren't needed. */
    private List<double[]> pulled(List<double[]> all) {
        List<double[]> out = new ArrayList<>();
        out.add(all.get(0));
        for (int i = 0; i < all.size() - 1; ) {
            int good = i + 1;
            for (int j = i + 2, missed = 0; j < all.size() && missed < 3; j++) if (clear(all.get(i), all.get(j), OPEN)) { good = j; missed = 0; } else missed++;
            out.add(all.get(i = good));
        }
        return out;
    }

    /** A place on the straight line between two. */
    private static double[] part(double[] a, double[] b, double k) { return new double[] {a[0] + (b[0] - a[0]) * k, wrap(a[1] + turn(a[1], b[1]) * k)}; }

    /** Whether there is only open sea for two squares around. */
    private boolean far(int cell) {
        int r = cell / WIDE;
        if (r < 2 || r > TALL - 3) return false;
        for (int y = -2; y <= 2; y++) for (int x = -2; x <= 2; x++) if (kind[(r + y) * WIDE + (cell % WIDE + x + WIDE) % WIDE] != 0) return false;
        return true;
    }

    /** From part to part along these squares, and the corners of that put into out, without the start. Twice as wide when that only leads over land. */
    private void parts(double[] from, double[] to, int[] cells, List<double[]> out) {
        int[] best = null;
        float least = Float.MAX_VALUE;
        if (!clear(from, to, OPEN)) for (int wide = 2; wide <= 8; wide += 6) {
            float[] cost = new float[2];
            int[] way = parts(from, to, cells, wide, cost);
            if (way != null && cost[0] < least) { least = cost[0]; best = way; }
            if (way != null && cost[1] == 0) break;
        }
        if (best != null && best.length > 2) {
            int n = best.length;
            double[][] at = new double[n][];
            int[] state = new int[n];
            for (int i = 0; i < n; i++) { int r = best[i] / ACROSS, c = best[i] % ACROSS; at[i] = new double[] {fineLat(r), fineLon(c)}; state[i] = state(r, c); }
            at[0] = from; at[n - 1] = to;
            // Only the corners stay: as far as can be seen over water that is no narrower than on the way.
            for (int i = 0; i < n - 1; ) {
                int good = i + 1, worst = OPEN;
                for (int j = i + 2, seen = i; j < n; j += 1 + (j - i) / 24) {
                    while (seen < j - 1) worst = Math.max(worst, state[++seen]);
                    if (worst > NEAR || !clear(at[i], at[j], worst)) break;
                    good = j;
                }
                if (good < n - 1 && good + 1 + (good - i) / 24 >= n && worst <= NEAR && clear(at[i], at[n - 1], worst)) good = n - 1;
                i = good;
                if (i < n - 1) out.add(at[i]);
            }
        }
        out.add(to);
    }

    /** The parts on the shortest way that stays within so many squares of these. cost: how long that is, and how many of them are land, not counting the ends. */
    private int[] parts(double[] from, double[] to, int[] cells, int wide, float[] cost) {
        int[] place = new int[WIDE * TALL];  // Where the parts of a square are, from 1.
        int many = 0;
        for (int cell : cells) for (int y = -wide; y <= wide; y++) for (int x = -wide; x <= wide; x++) {
            int r = cell / WIDE + y;
            if (r < 0 || r >= TALL) continue;
            int o = r * WIDE + (cell % WIDE + x + WIDE) % WIDE;
            if (place[o] == 0) place[o] = ++many;
        }
        int[] squares = new int[many + 1];
        for (int i = 0; i < place.length; i++) if (place[i] > 0) squares[place[i]] = i;
        float[] far = new float[(many + 1) * FINE * FINE];
        byte[] came = new byte[far.length];
        Arrays.fill(far, Float.MAX_VALUE);
        int r1 = fineRow(from[0]), c1 = fineColumn(from[1]), r2 = fineRow(to[0]), c2 = fineColumn(to[1]);
        if (place[(r2 >> 4) * WIDE + (c2 >> 4)] == 0 || place[(r1 >> 4) * WIDE + (c1 >> 4)] == 0) return null;
        int start = node(place, r1, c1), end = node(place, r2, c2);
        far[start] = 0;
        Heap open = new Heap();
        open.add(start, 0);
        double cosTo = Math.cos(Math.toRadians(to[0]));
        while (open.size > 0) {
            int n = open.take();
            if (came[n] >= 16) continue;  // Done before.
            came[n] |= 16;
            if (n == end) break;
            int cell = squares[n / 256], r = (cell / WIDE) * FINE + (n & 255) / FINE, c = (cell % WIDE) * FINE + (n & 15);
            double cos = Math.cos(Math.toRadians(fineLat(r)));
            float east = (float) (1.7375 * cos), slant = (float) Math.hypot(east, 1.7375);
            for (int d = 0; d < 8; d++) {
                int nr = r + DOWN[d], nc = (c + OVER[d] + ACROSS) % ACROSS;
                if (nr < 0 || nr >= DOWNWARD || place[(nr >> 4) * WIDE + (nc >> 4)] == 0) continue;
                int next = node(place, nr, nc);
                if (came[next] >= 16) continue;
                int state = next == end ? OPEN : state(nr, nc);
                float all = far[n] + (DOWN[d] == 0 ? east : OVER[d] == 0 ? 1.7375f : slant) * COST[state];
                if (all >= far[next]) continue;
                far[next] = all;
                came[next] = (byte) d;
                double dy = (nr - r2) * 1.7375, dx = Math.abs(nc - c2);
                dx = Math.min(dx, ACROSS - dx) * 1.7375 * Math.min(cos, cosTo) * 0.99;
                open.add(next, all + (float) Math.sqrt(dx * dx + dy * dy));
            }
        }
        if (came[end] < 16) return null;
        int n = 1, r = r2, c = c2;
        while (r != r1 || c != c1) { int d = came[node(place, r, c)] & 7; r -= DOWN[d]; c = (c - OVER[d] + ACROSS) % ACROSS; n++; }
        int[] out = new int[n];
        r = r2; c = c2;
        for (int i = n - 1; ; i--) {
            out[i] = r * ACROSS + c;
            if (i > 4 && i < n - 5 && state(r, c) == LAND) cost[1]++;
            if (i == 0) break;
            int d = came[node(place, r, c)] & 7; r -= DOWN[d]; c = (c - OVER[d] + ACROSS) % ACROSS;
        }
        cost[0] = far[end];
        return out;
    }

    private static int node(int[] place, int r, int c) { return place[(r >> 4) * WIDE + (c >> 4)] * 256 + (r & 15) * FINE + (c & 15); }

    /** From square to square. -1 - 2 * lane, or one less when it goes the other way, stands between two squares where it takes a lane. */
    private int[] search(int from, int to) {
        float[] cost = new float[WIDE * TALL];
        byte[] came = new byte[cost.length];
        Arrays.fill(cost, Float.MAX_VALUE);
        cost[from] = 0;
        Heap open = new Heap();
        double latTo = Math.toRadians(lat(to)), sinTo = Math.sin(latTo), cosTo = Math.cos(latTo), lonTo = lon(to);
        float[] east = new float[TALL], slant = new float[TALL];
        for (int r = 0; r < TALL; r++) { east[r] = (float) (27.8 * Math.cos(Math.toRadians(80 - (r + 0.5) / 4))); slant[r] = (float) Math.hypot(east[r], 27.8); }
        int[] ends = new int[lanes.size() * 2];
        for (int i = 0; i < lanes.size(); i++) { double[][] at = lanes.get(i).at; ends[2 * i] = cell(at[0][0], at[0][1]); ends[2 * i + 1] = cell(at[at.length - 1][0], at[at.length - 1][1]); }
        open.add(from, 0);
        while (open.size > 0) {
            int cell = open.take();
            if (came[cell] >= 64) continue;  // Done before.
            came[cell] |= 64;
            if (cell == to) break;
            int r = cell / WIDE, c = cell % WIDE;
            for (int d = 0; d < 8 + ends.length; d++) {
                int next;
                float step;
                if (d < 8) {
                    int nr = r + DOWN[d];
                    next = nr * WIDE + (c + OVER[d] + WIDE) % WIDE;
                    if (nr < 0 || nr >= TALL) continue;
                    int k = LINK[d], link = k >= 0 ? links[cell] >> 2 * k & 3 : links[next] >> 2 * (-1 - k) & 3;
                    step = (DOWN[d] == 0 ? east[r] : OVER[d] == 0 ? 27.8f : slant[r]) * LINKED[link];
                } else {
                    if (ends[d - 8] != cell) continue;
                    next = ends[(d - 8) ^ 1];
                    step = (float) lanes.get((d - 8) / 2).length() * 1.5f;
                }
                if (came[next] >= 64) continue;
                float all = cost[cell] + step;
                if (all >= cost[next]) continue;
                cost[next] = all;
                came[next] = (byte) d;
                double la = Math.toRadians(lat(next));
                double left = 6371 * Math.acos(Math.max(-1, Math.min(1, Math.sin(la) * sinTo + Math.cos(la) * cosTo * Math.cos(Math.toRadians(lon(next) - lonTo)))));
                open.add(next, all + (float) left * 0.98f);
            }
        }
        int[] out = new int[64];
        int n = 0;
        for (int c = to; ; ) {
            if (n + 2 > out.length) out = Arrays.copyOf(out, 2 * n);
            out[n++] = c;
            if (c == from) break;
            int d = came[c] & 63;
            if (d < 8) c = back(c, d); else { out[n++] = -1 - (d - 8); c = ends[d - 8]; }
        }
        int[] turned = new int[n];
        for (int i = 0; i < n; i++) turned[i] = out[n - 1 - i];
        return turned;
    }

    // Which of a square's links leads there; below 0: 1 more than which of the next one's leads back.
    private static final int[] DOWN = {0, 0, 1, -1, 1, 1, -1, -1}, OVER = {1, -1, 0, 0, 1, -1, 1, -1}, LINK = {0, -1, 2, -3, 3, 1, -2, -4};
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
