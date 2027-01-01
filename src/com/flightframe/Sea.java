package com.flightframe;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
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
    // Room to work in, used again for every way: a frame has little memory, and clearing up after each one would make the map stutter.
    private static final char INSIDE = 0xffff;
    private float[] cost;                                // For the squares: how far each is,
    private byte[] came;                                 // and from where.
    private final char[] place = new char[WIDE * TALL];  // Where a square's parts are in partFar and partCame, from 1. INSIDE: may be used, but nothing got there yet.
    private int[] squares = new int[256];                // The same the other way round.
    private float[] partFar = new float[256 * FINE * FINE];
    private byte[] partCame = new byte[256 * FINE * FINE];
    private int many;
    private final Heap open = new Heap();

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
        static final double USUAL = 17;     // Knots at sea, when nothing else is known.
        final double[] far;
        List<Passage> passages = Collections.emptyList();  // Where it takes its time on purpose: in a canal, at a glacier.
        double bend;           // Up to here, in km, it only goes straight on.

        private final double out, in;        // How much of it is a channel, at its start and at its end, in km.
        private final float first, last;     // How the ship lies at its berths there, or -1.
        private static final double DOCK = 0.6, ROUND = 0.15;  // Close to a berth it slides over, so near a basin it turns.
        // How fast ships go in and out of ports, in knots: the middle of real ones, tools/ports/tempo.py. By km from the berth, and for leaving also by km from where the channel ends.
        // The livery file can have better ones, lines "pace".
        private static final double[] AWAY = {0, 0.8, 0.1, 1.8, 0.25, 2.5, 0.5, 3.5, 1, 6, 1.5, 8, 2, 9, 3, 10, 5, 11}, OPEN = {0, 11, 2, 13, 5, 16, 8, 18, 15, 26};
        private static final double[] HOME = {0, 0.8, 0.1, 1.7, 0.25, 2.5, 0.5, 3.7, 1, 6, 2, 8.5, 3, 9.7, 5, 10.7, 8, 11.5, 12, 12, 20, 13.5, 30, 16, 45, 26};
        private double[] away = AWAY, open = OPEN, home = HOME;
        private double slow = TURNING, slow2 = TURNING;
        private Object paces;
        private String port, port2;          // Where it leaves and where it comes in, and which piers.
        private Ship.Berth berth, berth2;

        void between(Ship.Berth from, Ship.Berth to) { berth = from; berth2 = to; port = code(from); port2 = code(to); }

        private static String code(Ship.Berth b) { if (b != null) for (Ship.Port p : Ship.ports) if (p.berths.contains(b)) return p.code; return ""; }

        /** where: "*", "USMIA" or "USMIA 25.7793,-80.1750", the middle of a berth. 0 when it is another. */
        private static int fits(String where, String port, Ship.Berth b) {
            if (where.equals("*")) return 1;
            if (!where.startsWith(port) || port.isEmpty()) return 0;
            if (where.length() == port.length()) return 2;
            String[] f = where.substring(port.length() + 1).split(",");
            return Geo.km(b.lat, b.lon, Double.parseDouble(f[0]), Double.parseDouble(f[1])) < 0.1 ? 3 : 0;
        }

        private static final java.util.regex.Pattern WHERE = java.util.regex.Pattern.compile("\\*|[A-Z0-9]{5}( -?[0-9.]+,-?[0-9.]+)?");

        /** Whether a line "pace" is good: where, what, table or minutes. Throws when it isn't. */
        static boolean check(String[] f) {
            if (!WHERE.matcher(f[0]).matches()) throw new IllegalArgumentException(f[0]);
            if (f[1].equals("turn")) Tables.number(f[2], 0, 60); else if (f[1].equals("away") || f[1].equals("open") || f[1].equals("home")) table(f[2]); else return false;
            return true;
        }

        /** "0,0.8 0.1,1.8 ...": km and knots, for AWAY, OPEN or HOME. Throws when it makes no sense. */
        static double[] table(String s) {
            String[] all = s.split(" ");
            double[] out = new double[all.length * 2];
            for (int i = 0; i < all.length; i++) {
                String[] f = all[i].split(",");
                out[2 * i] = Tables.number(f[0], i == 0 ? 0 : out[2 * i - 2] + 0.01, i == 0 ? 0 : 100);
                out[2 * i + 1] = Tables.number(f[1], 0.3, 30);
            }
            if (all.length < 2 || all.length > 30) throw new IllegalArgumentException("pace");
            return out;
        }

        private void tables() {
            if (paces == Tables.mark()) return;
            paces = Tables.mark();
            paced = wanted = -1; Arrays.fill(asked, -1);
            away = AWAY; open = OPEN; home = HOME;
            slow = slow2 = TURNING;
            int a = 0, o = 0, h = 0, t = 0, t2 = 0;  // How closely the best line fits so far: 1 all ports, 2 this one, 3 this pier.
            for (String[] f : Tables.of("pace")) {
                int from = berth == null ? 0 : fits(f[0], port, berth), to = berth2 == null ? 0 : fits(f[0], port2, berth2);
                switch (f[1]) {
                    case "away": if (from > a) { a = from; away = table(f[2]); } break;
                    case "open": if (from > o) { o = from; open = table(f[2]); } break;
                    case "home": if (to > h) { h = to; home = table(f[2]); } break;
                    default:
                        if (from > t) { t = from; slow = Double.parseDouble(f[2]) / 60; }
                        if (to > t2) { t2 = to; slow2 = Double.parseDouble(f[2]) / 60; }
                }
            }
        }

        private static final double TURNING = 5 / 60.0, LEAST = 2, MOST = 26, NOW = 2.5, SEA = 15, BRISK = 15;  // How much longer it takes when it turns in a basin, in hours; and for so many km what a ship was heard doing counts more than what is usual.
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

        double begun;                        // How far from its berth it already was at the start of this way, in km.
        private double heard;                // How fast it went there, in knots, or 0.
        private double[] x, v, t;            // Places in km, how fast it is there and how many hours that takes, all for this speed at sea:
        private double paced = -1;
        private final double[] asked = {-1, -1, -1, -1}, took = new double[4];  // How long it takes at the speeds asked for last, so that x, v and t aren't worked out again for that.
        private int next;
        private double wanted = -1, found;   // The hours that a speed was last looked for, and that.

        /** What it was heard doing at the start. It goes on like that, and after a while as is usual there. */
        void heard(double knots) { heard = knots; paced = wanted = -1; Arrays.fill(asked, -1); }

        /** Whether it is near a port there: in a channel, or up to so far outside. */
        boolean beside(double km) { return out > 0 && km < out + 8 || in > 0 && length() - km < in + 8; }

        /** Whether it begins in the channel of a port. */
        boolean leaves() { return out > 0; }

        /** Whether it ends in one. */
        boolean lands() { return in > 0; }

        private static double in(double[] table, double km) {
            int i = 2;
            while (i < table.length - 2 && table[i] < km) i += 2;
            double k = Math.max(0, Math.min(1, (km - table[i - 2]) / (table[i] - table[i - 2])));
            return table[i - 1] + (table[i + 1] - table[i - 1]) * k;
        }

        /** How fast it usually is there, in knots, when it goes that fast at sea. */
        private double usual(double km, double knots) {
            double v = knots;
            if (out > 0 && v < BRISK) v += (BRISK - v) * Math.exp(-Math.max(0, km - out) / 40);  // One with time to spare spends it later.
            if (out > 0) v = Math.min(v, Math.min(begun + km < away[away.length - 2] ? in(away, begun + km) : 26, in(open, km - out)));
            if (in > 0) v = Math.min(v, in(home, length() - km));
            return v;
        }

        /** Works out x, v and t. */
        private void pace(double knots) {
            tables();
            if (knots == paced) return;
            paced = knots;
            double end = length();
            double[] all = new double[away.length / 2 + open.length / 2 + home.length / 2 + 14];
            int n = 0;
            all[n++] = 0; all[n++] = end;
            if (out > 0) { for (int i = 0; i < away.length; i += 2) all[n++] = away[i] - begun; for (int i = 0; i < open.length; i += 2) all[n++] = out + open[i]; }
            if (in > 0) for (int i = 0; i < home.length; i += 2) all[n++] = end - home[i];
            if (turns > 0) { all[n++] = turns - ROUND; all[n++] = turns + ROUND; }
            if (turns2 > 0) { all[n++] = turns2 - ROUND; all[n++] = turns2 + ROUND; }
            double more = heard > 0 ? Math.max(0.5, Math.min(2.5, heard / usual(0, knots))) - 1 : 0;
            double fade = !channels() || out == 0 && end >= 30 ? SEA : out > 0 && more < 0 ? DOCK : NOW;  // One that is slow on its way out soon speeds up.
            if (heard > 0) for (double k = 0.25; k <= 4; k *= 2) all[n++] = fade * k;
            Arrays.sort(all, 0, n);
            int m = 0;
            for (int i = 0; i < n; i++) if (all[i] >= 0 && all[i] <= end && (m == 0 || all[i] > all[m - 1] + 1e-6)) all[m++] = all[i];
            x = Arrays.copyOf(all, m); v = new double[m]; t = new double[m];
            for (int i = 0; i < m; i++) {
                v[i] = usual(x[i], knots) * (1 + more * Math.exp(-x[i] / fade));
                if (i == 0) continue;
                double a = v[i - 1], b = v[i], mid = Math.abs(b - a) < 0.01 ? a : (b - a) / Math.log(b / a);
                t[i] = t[i - 1] + (x[i] - x[i - 1]) / 1.852 / mid + turning(i);
            }
        }

        /** How much longer the piece up to there takes because it turns. */
        private double turning(int i) {
            double at = (x[i] + x[i - 1]) / 2, part = (x[i] - x[i - 1]) / (2 * ROUND);
            return (turns > 0 && Math.abs(at - turns) < ROUND ? slow * part : 0) + (turns2 > 0 && Math.abs(at - turns2) < ROUND ? slow2 * part : 0);
        }

        /** How many hours it takes at so many knots at sea. */
        double hours(double knots) {
            tables();
            for (int i = 0; i < asked.length; i++) if (asked[i] == knots) return took[i];
            double all = took(knots);
            asked[next] = knots; took[next] = all; next = (next + 1) % asked.length;
            return all;
        }

        private double took(double knots) { pace(knots); return t[t.length - 1]; }

        /** The same up to there. */
        private double until(double km) {
            int i = 1;
            while (i < x.length - 1 && x[i] < km) i++;
            if (i >= x.length || x[i] <= x[i - 1]) return 0;
            double k = Math.max(0, Math.min(1, (km - x[i - 1]) / (x[i] - x[i - 1])));
            double a = v[i - 1], b = a + (v[i] - a) * k, mid = Math.abs(b - a) < 0.01 ? a : (b - a) / Math.log(b / a);
            return t[i - 1] + (x[i] - x[i - 1]) * k / 1.852 / mid + turning(i) * k;
        }

        /** How many hours it takes up to there. */
        double hours(double km, double knots) { pace(knots); return until(km); }

        /** How far it has come, in km, after so many hours at so many knots at sea. */
        double gone(double hours, double knots) {
            pace(knots);
            if (hours <= 0 || x.length < 2) return 0;
            if (hours >= t[t.length - 1]) return length();
            int i = 1;
            while (i < t.length - 1 && t[i] < hours) i++;
            double a = x[i - 1], b = x[i];
            for (int k = 0; k < 20; k++) { double c = (a + b) / 2; if (until(c) < hours) a = c; else b = c; }
            return (a + b) / 2;
        }

        /** How fast it has to be at sea to need that long, in knots. In port it is no faster or slower because of that. */
        double knots(double hours) {
            tables();
            if (hours == wanted) return found;
            double a = LEAST, b = MOST;
            for (int i = 0; i < 24; i++) { double c = (a + b) / 2; if (took(c) > hours) a = c; else b = c; }
            wanted = hours;
            return found = (a + b) / 2;
        }

        /** How fast it is there, in knots. */
        double pace(double km, double knots) {
            pace(knots);
            if (x.length < 2) return knots;
            int i = 1;
            while (i < x.length - 1 && x[i] < km) i++;
            double k = Math.max(0, Math.min(1, (km - x[i - 1]) / (x[i] - x[i - 1]))), span = x[i] - x[i - 1], slow = turning(i);
            double now = v[i - 1] + (v[i] - v[i - 1]) * k;
            return slow > 0 ? span / (span / now + slow * 1.852) : now;
        }

        /** How far it has come, in km, when it was at "from" and since then this share of the time has gone by. */
        double after(double from, double share) {
            double all = took(USUAL), before = until(from);
            return gone(before + (all - before) * Math.max(0, Math.min(1, share)), USUAL);
        }

        /** How far it has come, in km, after this share of the time. */
        double gone(double share) { return share >= 1 ? length() : gone(hours(USUAL) * share, USUAL); }

        /** The same way with another before it, which only goes straight on. */
        Way after(Way before) {
            List<double[]> all = new ArrayList<>();
            all.add(before.at[0]);
            all.addAll(Arrays.asList(at));
            Way w = new Way(all, 0, in, -1, last, -1, turns2 < 0 ? -1 : before.length() + turns2);
            w.bend = before.length();
            return w;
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
            double round = 0.2 + 0.2 * Math.max(0, Math.min(1, Math.min(km, rest) / 2 - 0.5)), a = Math.max(low, km - round), b = Math.min(high, km + round);  // Wider where it is faster.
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

    /** The way between two places, as ships usually sail it, else the shortest. Always finds one. */
    Way way(double lat1, double lon1, double lat2, double lon2) {
        List<double[]> by = Lanes.via(lat1, lon1, lat2, lon2);
        if (by == null || by.isEmpty()) return direct(lat1, lon1, lat2, lon2);
        List<double[]> all = new ArrayList<>();
        double[] at = {lat1, lon1};
        all.add(at);
        by.add(new double[] {lat2, lon2});
        for (double[] to : by) {
            double[][] part = direct(at[0], at[1], to[0], to[1]).at;
            all.addAll(Arrays.asList(part).subList(1, part.length));
            at = to;
        }
        return new Way(all);
    }

    private static final int CORNERS = 24, ROUND = 150;  // A round has so many corners and is at most about so long, in km.
    private static final double[] CLEAR = {60, 45, 30};  // So far it stays from where it left and from the port ahead, in km.

    /** The same with so many km more: rounds on the open sea, away from both ends. Without them if there is no room. */
    Way way(double lat1, double lon1, double lat2, double lon2, double more) {
        Way w = way(lat1, lon1, lat2, lon2);
        if (more < 20) return w;
        double end = w.length();
        List<double[]> spots = new ArrayList<>();  // Where it could leave its way: latitude, longitude, course, km along it or -1.
        for (int i = 1; i < 16; i++) { double[] p = w.on(end * i / 16); spots.add(new double[] {p[0], p[1], p[2], end * i / 16}); }
        for (double off = 60; off <= 180 && off * 2 < more; off += 40) for (int i = 0; i < 12; i++) {
            double[] p = off(w.on(end / 2), i * 30, off);
            if (Math.abs(p[0]) < 75) spots.add(new double[] {p[0], p[1], Geo.bearing(lat1, lon1, p[0], p[1]), -1});
        }
        int least = (int) Math.ceil(more / ROUND);
        for (double clear : CLEAR) for (int n = -3; n < least; n++) {
            int rounds = n <= 0 ? least + 3 + n : least - n;  // Rather small rounds near its way, else large ones.
            int tries = 0;
            for (double[] p : spots) {
                if (Math.min(Geo.km(p[0], p[1], lat1, lon1), Geo.km(p[0], p[1], lat2, lon2)) < clear || shore(p[0], p[1], 20) < 15) continue;
                double left = more;
                Way out = null, back = null;
                if (p[3] < 0) {  // Off its way: there, and on from there.
                    if (tries >= 6) break;
                    if (Geo.km(lat1, lon1, p[0], p[1]) + Geo.km(p[0], p[1], lat2, lon2) - end > more * 0.7 || round(p, more * 0.3 / rounds, lat1, lon1, lat2, lon2, clear) == null) continue;
                    tries++;
                    out = way(lat1, lon1, p[0], p[1]); back = way(p[0], p[1], lat2, lon2);
                    left = more + end - out.length() - back.length();
                    if (left < 20) continue;
                }
                List<double[]> round = round(p, left / rounds, lat1, lon1, lat2, lon2, clear), all = new ArrayList<>();
                if (round == null) continue;
                if (out != null) all.addAll(Arrays.asList(out.at)); else { for (int i = 0; i < w.at.length && w.far[i] < p[3]; i++) all.add(w.at[i]); all.add(new double[] {p[0], p[1]}); }
                for (int i = 0; i < rounds; i++) all.addAll(round);
                if (back != null) all.addAll(Arrays.asList(back.at).subList(1, back.at.length)); else for (int i = 0; i < w.at.length; i++) if (w.far[i] > p[3]) all.add(w.at[i]);
                return new Way(all);
            }
        }
        return w;
    }

    /** A long round of so many km from there and back to it, over open sea only; null if there is no room. Without its start. */
    private List<double[]> round(double[] p, double km, double lat1, double lon1, double lat2, double lon2, double clear) {
        double wide = km / 9, tall = (km - Math.PI * wide) / 2;  // Two straights with half a circle at each end.
        for (int turned = 0; turned < 12; turned++) {
            double course = p[2] + (turned + 1) / 2 / 2 * 30 * (turned % 4 < 2 ? 1 : -1);
            List<double[]> all = new ArrayList<>();
            double[] last = {p[0], p[1]};
            boolean good = true;
            for (int i = 1; i <= CORNERS && good; i++) {
                double at = km * i / CORNERS, x, y, side = turned % 2 == 0 ? 1 : -1;  // y along its course, x beside it.
                double half = Math.PI * wide / 2;
                if (at <= tall / 2) { x = 0; y = at; }
                else if (at <= tall / 2 + half) { double a = (at - tall / 2) / wide * 2; x = wide / 2 * (1 - Math.cos(a)); y = tall / 2 + wide / 2 * Math.sin(a); }
                else if (at <= tall * 1.5 + half) { x = wide; y = tall / 2 - (at - tall / 2 - half); }
                else if (at <= tall * 1.5 + 2 * half) { double a = (at - tall * 1.5 - half) / wide * 2; x = wide / 2 * (1 + Math.cos(a)); y = -tall / 2 - wide / 2 * Math.sin(a); }
                else { x = 0; y = -tall / 2 + at - tall * 1.5 - 2 * half; }
                double[] q = i == CORNERS ? new double[] {p[0], p[1]} : off(p, course + Math.toDegrees(Math.atan2(x * side, y)), Math.hypot(x, y));
                good = Math.abs(q[0]) < 78 && Math.min(Geo.km(q[0], q[1], lat1, lon1), Geo.km(q[0], q[1], lat2, lon2)) >= clear && clear(last, q, OPEN);
                all.add(last = q);
            }
            if (good) return all;
        }
        return null;
    }

    private static double[] off(double[] p, double course, double km) {
        double a = Math.toRadians(course);
        return new double[] {p[0] + km * Math.cos(a) / 111.2, wrap(p[1] + km * Math.sin(a) / 111.2 / Math.max(0.1, Math.cos(Math.toRadians(p[0]))))};
    }

    private synchronized Way direct(double lat1, double lon1, double lat2, double lon2) {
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
        mark(cells, wide, INSIDE);
        many = 0;
        try { return parts(from, to, cost); } finally { mark(cells, wide, (char) 0); }
    }

    private void mark(int[] cells, int wide, char as) {
        for (int cell : cells) for (int y = -wide; y <= wide; y++) for (int x = -wide; x <= wide; x++) {
            int r = cell / WIDE + y;
            if (r >= 0 && r < TALL) place[r * WIDE + (cell % WIDE + x + WIDE) % WIDE] = as;
        }
    }

    // The same for all parts of a row. Worked out once, as on Android 6 that was a third of the work for a way.
    private final double[] rowCos = new double[DOWNWARD];
    private final float[] rowEast = new float[DOWNWARD], rowSlant = new float[DOWNWARD];

    private int[] parts(double[] from, double[] to, float[] cost) {
        int r1 = fineRow(from[0]), c1 = fineColumn(from[1]), r2 = fineRow(to[0]), c2 = fineColumn(to[1]);
        if (place[(r2 >> 4) * WIDE + (c2 >> 4)] == 0 || place[(r1 >> 4) * WIDE + (c1 >> 4)] == 0) return null;
        int start = node(r1, c1), end = node(r2, c2);
        partFar[start] = 0;
        open.size = 0;
        open.add(start, 0);
        double cosTo = Math.cos(Math.toRadians(to[0]));
        while (open.size > 0) {
            int n = open.take();
            if (partCame[n] >= 16) continue;  // Done before.
            partCame[n] |= 16;
            if (n == end) break;
            int cell = squares[n / 256], r = (cell / WIDE) * FINE + (n & 255) / FINE, c = (cell % WIDE) * FINE + (n & 15);
            if (rowCos[r] == 0) {
                rowCos[r] = Math.cos(Math.toRadians(fineLat(r)));
                rowEast[r] = (float) (1.7375 * rowCos[r]);
                rowSlant[r] = (float) Math.hypot(rowEast[r], 1.7375);
            }
            double cos = rowCos[r];
            float east = rowEast[r], slant = rowSlant[r];
            for (int d = 0; d < 8; d++) {
                int nr = r + DOWN[d], nc = (c + OVER[d] + ACROSS) % ACROSS;
                if (nr < 0 || nr >= DOWNWARD || place[(nr >> 4) * WIDE + (nc >> 4)] == 0) continue;
                int next = node(nr, nc);
                if (partCame[next] >= 16) continue;
                int state = next == end ? OPEN : state(nr, nc);
                float all = partFar[n] + (DOWN[d] == 0 ? east : OVER[d] == 0 ? 1.7375f : slant) * COST[state];
                if (all >= partFar[next]) continue;
                partFar[next] = all;
                partCame[next] = (byte) d;
                double dy = (nr - r2) * 1.7375, dx = Math.abs(nc - c2);
                dx = Math.min(dx, ACROSS - dx) * 1.7375 * Math.min(cos, cosTo) * 0.99;
                open.add(next, all + (float) Math.sqrt(dx * dx + dy * dy));
            }
        }
        if (partCame[end] < 16) return null;
        int n = 1, r = r2, c = c2;
        while (r != r1 || c != c1) { int d = partCame[node(r, c)] & 7; r -= DOWN[d]; c = (c - OVER[d] + ACROSS) % ACROSS; n++; }
        int[] out = new int[n];
        r = r2; c = c2;
        for (int i = n - 1; ; i--) {
            out[i] = r * ACROSS + c;
            if (i > 4 && i < n - 5 && state(r, c) == LAND) cost[1]++;
            if (i == 0) break;
            int d = partCame[node(r, c)] & 7; r -= DOWN[d]; c = (c - OVER[d] + ACROSS) % ACROSS;
        }
        cost[0] = partFar[end];
        return out;
    }

    /** Where that part is in partFar and partCame. Makes room for its square when it is the first one there. */
    private int node(int r, int c) {
        int o = (r >> 4) * WIDE + (c >> 4);
        if (place[o] == INSIDE) {
            if (++many == squares.length) { squares = Arrays.copyOf(squares, 2 * many); partFar = Arrays.copyOf(partFar, 2 * partFar.length); partCame = Arrays.copyOf(partCame, 2 * partCame.length); }
            place[o] = (char) many;
            squares[many] = o;
            Arrays.fill(partFar, many * FINE * FINE, (many + 1) * FINE * FINE, Float.MAX_VALUE);
            Arrays.fill(partCame, many * FINE * FINE, (many + 1) * FINE * FINE, (byte) 0);
        }
        return place[o] * FINE * FINE + (r & 15) * FINE + (c & 15);
    }

    /** From square to square. -1 - 2 * lane, or one less when it goes the other way, stands between two squares where it takes a lane. */
    private int[] search(int from, int to) {
        if (cost == null) { cost = new float[WIDE * TALL]; came = new byte[WIDE * TALL]; }
        Arrays.fill(cost, Float.MAX_VALUE);
        Arrays.fill(came, (byte) 0);
        cost[from] = 0;
        open.size = 0;
        double latTo = Math.toRadians(lat(to)), sinTo = Math.sin(latTo), cosTo = Math.cos(latTo), lonTo = lon(to);
        float[] east = new float[TALL], slant = new float[TALL];
        for (int r = 0; r < TALL; r++) { east[r] = (float) (27.8 * Math.cos(Math.toRadians(80 - (r + 0.5) / 4))); slant[r] = (float) Math.hypot(east[r], 27.8); }
        int[] ends = new int[lanes.size() * 2];
        for (int i = 0; i < lanes.size(); i++) { double[][] at = lanes.get(i).at; ends[2 * i] = cell(at[0][0], at[0][1]); ends[2 * i + 1] = cell(at[at.length - 1][0], at[at.length - 1][1]); }
        double[] sin = new double[TALL], cos = new double[TALL], aside = new double[WIDE];
        for (int r = 0; r < TALL; r++) { double la = Math.toRadians(lat(r * WIDE)); sin[r] = Math.sin(la); cos[r] = Math.cos(la); }
        for (int c = 0; c < WIDE; c++) aside[c] = Math.cos(Math.toRadians(lon(c) - lonTo));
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
                double left = 6371 * Math.acos(Math.max(-1, Math.min(1, sin[next / WIDE] * sinTo + cos[next / WIDE] * cosTo * aside[next % WIDE])));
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
