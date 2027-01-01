package com.flightframe;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * The stations, the tracks between them, and which vehicles trains are made of: lines X, Y and Z of the livery file, explained in
 * tools/liveries/tracks.py and trains.py. Read on a worker once trains are switched on, and let go when they are switched off.
 * Tracks stay as short as they are in the file and are only spelled out for the trains somebody sees. Not changed after reading: any thread.
 */
final class Rails {
    static final class Station {
        final String code, name;
        final double lat, lon, x, y;
        private int[] tracks = {};  // The pieces that begin or end here.
        private final int number;
        final boolean big;          // Many trains stop there.
        boolean twin;               // Another railroad's name for a station that is on the map already.
        Station one = this;         // And that one; else itself. Trains at either are at the same place.
        private Station(int number, String[] f) {
            big = f.length > 4 && f[4].equals("b");
            this.number = number;
            code = f[0]; name = f[1]; lat = Tables.number(f[2], -85, 85); lon = Tables.number(f[3], -180, 180);
            x = Geo.x(lon); y = Geo.y(lat);
        }
        String id() { return "V" + code; }
    }

    /** One vehicle, or a piece of a platform: how long it is, in meters, and what it is called. TrainArt reads how it looks. */
    static final class Kind {
        final String name, label;
        final float metres;
        private final long begins;  // Where its line is in the file.
        final String head;        // What its line begins with.
        private Kind(String head, String[] f, long begins) { this.head = head; this.begins = begins; name = f[0]; metres = (float) Tables.number(f[1], 3, 60); label = f[2]; }
    }

    /** What the trains of a route usually look like. */
    static final class Look {
        final String provider, route, numbers, text;
        final Kind[] kinds;
        final int nose, body, stripe;
        final float metres;
        private Look(String[] f, Map<String, Kind> known) {
            provider = f[0]; route = f[1]; numbers = f[2]; text = f[4];
            List<Kind> all = new ArrayList<>();
            for (String s : f[3].split(" ")) {
                int cut = s.indexOf('*');
                Kind k = known.get(cut < 0 ? s : s.substring(0, cut));
                for (int i = cut < 0 ? 1 : Math.min(40, Integer.parseInt(s.substring(cut + 1))); i > 0 && k != null && all.size() < 60; i--) all.add(k);
            }
            kinds = all.toArray(new Kind[0]);
            float m = 0;
            for (Kind k : kinds) m += k.metres;
            metres = m;
            String[] c = f[5].split(",");
            nose = color(c[0]); body = color(c[1]); stripe = color(c[2]);
        }

        private static int color(String s) { return 0xff000000 | Integer.parseInt(s.substring(1), 16); }

        private boolean fits(String provider, String route, String number) {
            if (!this.provider.equals("*") && !this.provider.equals(provider) || !this.route.equals("*") && !this.route.equals(route)) return false;
            if (numbers.equals("*")) return true;
            int n;
            try { n = Integer.parseInt(number); } catch (NumberFormatException e) { return false; }
            for (String s : numbers.split(",")) {
                String[] ends = s.split("-");
                if (n >= Integer.parseInt(ends[0]) && n <= Integer.parseInt(ends[ends.length - 1])) return true;
            }
            return false;
        }
    }

    /** A track from one place to another, spelled out. x and y as in Geo; far: km from its start. */
    static final class Way {
        final double[] x, y;
        final float[] far;
        final boolean known;  // Else it is only a straight line.
        private List<Object[]> land = new ArrayList<>();  // Of its pieces: where each begins, what the file says of it, and its length when it is run through backward, else 0.
        final float start;    // The train is on its way from here on, in km: what is before is for its last cars.
        Way(double[] x, double[] y, boolean known) { this(x, y, known, 0); }
        private Way(double[] x, double[] y, boolean known, int first) {
            this.x = x; this.y = y; this.known = known;
            far = new float[x.length];
            double sum = 0;
            for (int i = 1; i < x.length; i++) far[i] = (float) (sum += apart(x[i - 1], y[i - 1], x[i], y[i]));
            start = far[first];
        }

        /** So that it leads to where a train there with this heading goes. */
        Way toward(float heading, double px, double py) {
            int i = before(nearest(px, py, 0)[0]);
            double a = Math.toRadians(heading);
            return (x[i + 1] - x[i]) * Math.sin(a) - (y[i + 1] - y[i]) * Math.cos(a) < 0 ? back() : this;
        }

        /** The other way round. Only for one piece of track. */
        private Way back() {
            int n = x.length;
            double[] px = new double[n], py = new double[n];
            for (int i = 0; i < n; i++) { px[i] = x[n - 1 - i]; py[i] = y[n - 1 - i]; }
            Way w = new Way(px, py, known);
            if (!land.isEmpty()) w.land.add(new Object[] {0f, land.get(0)[1], length()});
            return w;
        }

        /** With the track that leads to it. */
        private Way after(Way w) {
            int n = w.x.length, m = x.length;
            double[] px = Arrays.copyOf(w.x, n + m), py = Arrays.copyOf(w.y, n + m);
            System.arraycopy(x, 0, px, n, m);
            System.arraycopy(y, 0, py, n, m);
            Way out = new Way(px, py, known, n);
            for (Object[] o : w.land) out.land.add(o);
            for (Object[] o : land) out.land.add(new Object[] {(Float) o[0] + out.start, o[1], o[2]});
            return out;
        }

        /** The letter of the landscape there; 'p' when nobody said. */
        char land(float km) {
            Object[] in = null;
            for (Object[] o : land) if (in == null || (Float) o[0] <= km) in = o;
            if (in == null || ((String) in[1]).isEmpty()) return 'p';
            float at = km - (Float) in[0], all = (Float) in[2];
            if (all > 0) at = all - at;
            char best = 'p';
            boolean first = true;
            for (String s : ((String) in[1]).split(",")) {
                int n = s.length() - 1;
                if (n < 1) continue;
                try { if (first || Integer.parseInt(s.substring(0, n)) <= at) best = s.charAt(n); } catch (NumberFormatException e) { return best; }
                first = false;
            }
            return best;
        }

        /** Only its first km. */
        private Way part(float km) { int n = km >= length() ? x.length : before(km) + 2; return new Way(Arrays.copyOf(x, n), Arrays.copyOf(y, n), known); }
        /** Only its last km. */
        private Way end(float km) { int i = km >= length() ? 0 : before(length() - km); return new Way(Arrays.copyOfRange(x, i, x.length), Arrays.copyOfRange(y, i, y.length), known); }

        float length() { return far[far.length - 1]; }

        /**
         * Which way a train points whose nose is there, in degrees: along the track under it. Over the same length at every zoom, so that it
         * doesn't turn when the map is zoomed, and long enough that it turns steadily where the line on the map has corners.
         */
        float course(float km) {
            float from = Math.max(0, km - LONG), to = Math.min(length(), km + 0.1f);
            double bx = x(km) - x(from), by = y(km) - y(from), fx = x(to) - x(km), fy = y(to) - y(km);
            if (to - km > 0.05f && from < start && km >= start && bx * fx + by * fy < 0 || km - from < 0.05f) { bx = fx; by = fy; }  // It has just turned back at a station.
            return (float) (Math.toDegrees(Math.atan2(bx, -by)) + 360) % 360;
        }
        private static final float LONG = 0.6f;

        /** The point that lies before this many km. */
        int before(float km) {
            int i = Arrays.binarySearch(far, km);
            return Math.max(0, Math.min(far.length - 2, i < 0 ? -i - 2 : i));
        }

        /** Before its start and after its end it goes straight on. */
        double x(float km) { int i = before(km); return x[i] + (x[i + 1] - x[i]) * part(i, km); }
        double y(float km) { int i = before(km); return y[i] + (y[i + 1] - y[i]) * part(i, km); }
        private double part(int i, float km) { float d = far[i + 1] - far[i]; return d <= 0 ? 0 : (km - far[i]) / d; }

        /** {how many km along it comes closest to there, how many km off that is}. Only from so many km on. */
        float[] nearest(double px, double py, float from) {
            double k = kmPerWorld(py), best = Double.MAX_VALUE;
            float at = from;
            for (int i = 0; i + 1 < x.length; i++) {
                if (far[i + 1] < from) continue;
                double dx = x[i + 1] - x[i], dy = y[i + 1] - y[i], all = dx * dx + dy * dy;
                double t = all == 0 ? 0 : Math.max(0, Math.min(1, ((px - x[i]) * dx + (py - y[i]) * dy) / all));
                double ox = x[i] + dx * t - px, oy = y[i] + dy * t - py, off = ox * ox + oy * oy;
                if (off < best) { best = off; at = (float) (far[i] + (far[i + 1] - far[i]) * t); }
            }
            return new float[] {at, (float) (Math.sqrt(best) * k)};
        }
    }

    /** Km for the whole width of the map at this height. */
    static double kmPerWorld(double y) { return 40075.017 / Math.cosh(Math.PI * (1 - 2 * y)); }
    private static double apart(double x1, double y1, double x2, double y2) { return Math.hypot(x2 - x1, y2 - y1) * kmPerWorld((y1 + y2) / 2); }

    Station[] stations = {};
    final Map<String, Station> byCode = new HashMap<>();
    final Map<String, Kind> kinds = new HashMap<>(), platforms = new HashMap<>(), lands = new HashMap<>();  // By name; the last two by their letter.
    private final Map<String, Kind[]> sets = new HashMap<>();  // A small and a big station's platform.
    private String[] landOf = {};                    // For each track, "0m,120p": from which km on which landscape.
    private final List<Look> looks = new ArrayList<>();
    private byte[] lines = {};                       // All tracks, one after the other.
    private int[] starts = {}, from = {}, to = {};   // Where each of them begins in there, and its two stations.
    private float[] km = {};
    private float[] west = {}, east = {}, north = {}, south = {};  // What each of them lies within, as in Geo.

    /** From the newest livery file that has trains. */
    static Rails load(Context c) throws IOException {
        File newer = LiveryFile.newer(c);
        if (newer != null) try (InputStream in = new FileInputStream(newer)) {
            Rails r = new Rails(in);
            r.file = newer;
            if (!r.looks.isEmpty() && r.stations.length > 0) return r;
        } catch (IOException | RuntimeException e) { android.util.Log.i("FlightFrame", "trains: " + e); }
        try (InputStream in = c.getAssets().open("liveries.txt")) { return new Rails(in); }
    }

    /** The file has megabytes, of which this needs a twentieth: nothing else is turned into text. */
    Rails(InputStream in) throws IOException {
        byte[] part = new byte[65536];
        ByteArrayOutputStream line = new ByteArrayOutputStream(4096), all = new ByteArrayOutputStream(300 * 1024);
        List<Station> places = new ArrayList<>();
        List<String> tracks = new ArrayList<>(), sets = new ArrayList<>();
        List<Integer> begins = new ArrayList<>();
        int column = 0, tabs = 0;
        long at = 0, here = 0;  // How much was read before, and where this line begins.
        byte kind = 0;
        int long1 = 99;  // After so many tabs the drawing begins.
        for (int n; (n = in.read(part)) > 0; at += n) for (int i = 0; i < n; i++) {
            byte b = part[i];
            if (b == '\n') {
                if (kind != 0) try { take(kind, line.toString("UTF-8").trim(), here, places, tracks, sets); } catch (RuntimeException e) { android.util.Log.w("FlightFrame", "train line left out: " + e); }
                line.reset();
                column = tabs = 0; kind = 0; here = at + i + 1;
                continue;
            }
            if (column++ == 0) { kind = b == 'X' || b == 'Y' || b == 'Z' ? b : 0; continue; }
            if (kind == 0) {  // On to its end.
                while (i + 1 < n && part[i + 1] != '\n') i++;
                continue;
            }
            if (b == '\t') tabs++;
            if (kind == 'X' && tabs > 2) continue;  // How it looks is read when it is painted.
            if (kind == 'Z' && column == 2) { if (b == 'T') kind = 'T'; else long1 = b == 'P' ? 2 : b == 'L' ? 1 : 99; }
            if (kind == 'Z' && tabs > long1) continue;
            if (kind == 'T' && tabs == 2) { if (b == '\t') { begins.add(all.size()); } else if (b != '\r') all.write(b); continue; }
            line.write(b);
        }
        if (kind != 0) take(kind, line.toString("UTF-8").trim(), here, places, tracks, sets);
        for (String s : rows) set(s.split("\t"));
        stations = places.toArray(new Station[0]);
        for (Station s : stations) byCode.put(s.code, s);
        for (String s : sets) try { looks.add(new Look(s.split("\t", -1), kinds)); } catch (RuntimeException e) { android.util.Log.w("FlightFrame", "train left out: " + e); }
        lines = all.toByteArray();
        int many = Math.min(tracks.size(), begins.size());
        starts = new int[many + 1]; from = new int[many]; to = new int[many]; km = new float[many]; landOf = new String[many];
        starts[many] = lines.length;
        west = new float[many]; east = new float[many]; north = new float[many]; south = new float[many];
        for (int i = 0; i < many; i++) {
            starts[i] = begins.get(i);
            String[] f = tracks.get(i).split("\t");
            Station a = byCode.get(f[0]), b = byCode.get(f[1]);
            if (a == null || b == null) { from[i] = to[i] = -1; continue; }
            from[i] = a.number; to[i] = b.number;
            landOf[i] = f.length > 2 ? f[2].intern() : "";
            a.tracks = add(a.tracks, i); b.tracks = add(b.tracks, i);
        }
        for (int i = 0; i < many; i++) km[i] = long1(i);
        for (Station s : stations) for (Station o : stations) if (o != s && !o.twin && Math.abs(o.x - s.x) < 1.5e-5 && Math.abs(o.y - s.y) < 1.5e-5 && (o.big || !s.big && o.tracks.length >= s.tracks.length)) { s.twin = true; s.one = o; }
        for (Station s : stations) while (s.one.one != s.one) s.one = s.one.one;
    }

    private File file;  // Null for the app's own.

    /** All of a vehicle's line. On a worker. */
    String line(Context c, Kind k) throws IOException {
        try (java.io.BufferedInputStream in = new java.io.BufferedInputStream(file == null ? c.getAssets().open("liveries.txt") : new FileInputStream(file), 8192)) {
            for (long far = k.begins; far > 0; ) { long n = in.skip(far); if (n <= 0) throw new IOException("shorter than it was"); far -= n; }
            ByteArrayOutputStream line = new ByteArrayOutputStream(4096);
            for (int b; (b = in.read()) >= 0 && b != '\n'; ) line.write(b);
            String l = line.toString("ISO-8859-1").trim();
            if (!l.startsWith(k.head + "\t")) throw new IOException("another file by now");
            return l;
        }
    }

    private static int[] add(int[] a, int i) { int[] b = Arrays.copyOf(a, a.length + 1); b[a.length] = i; return b; }

    private void take(byte kind, String l, long begins, List<Station> places, List<String> tracks, List<String> sets) {
        if (kind == 'X') { Kind k = new Kind("X" + l.substring(0, l.indexOf('\t')), l.split("\t"), begins); kinds.put(k.name, k); }
        else if (kind == 'Y') sets.add(l);
        else if (kind == 'T') tracks.add(l.substring(1));
        else if (l.startsWith("P")) { Kind k = new Kind("Z" + l.substring(0, l.indexOf('\t')), l.substring(1).split("\t"), begins); platforms.put(k.name, k); }
        else if (l.startsWith("L")) { String[] f = l.substring(1).split("\t"); Kind k = new Kind("ZL" + f[0], new String[] {f[0], "25", f[1]}, begins); lands.put(k.name, k); }
        else if (l.startsWith("R")) rows.add(l.substring(1));
        else if (l.startsWith("V")) { String[] f = l.substring(1).split("\t", -1); scenic.addAll(Arrays.asList(f[1].split(";"))); fast.addAll(Arrays.asList(f[2].split(";"))); }
        else if (l.startsWith("S")) places.add(new Station(places.size(), l.substring(1).split("\t")));
    }

    /** What it usually looks like; null when the file says nothing at all. */
    Look look(String provider, String route, String number) {
        for (Look l : looks) if (l.fits(provider, route, number)) return l;
        return null;
    }

    /** Routes worth a stop of the world tour: for what can be seen by day, and for the train itself at any time. */
    final java.util.Set<String> scenic = new java.util.HashSet<>(), fast = new java.util.HashSet<>();
    private final List<String> rows = new ArrayList<>();

    private void set(String[] f) {
        List<Kind> all = new ArrayList<>();
        for (String s : f[2].split(" ")) {
            int cut = s.indexOf('*');
            Kind k = platforms.get(cut < 0 ? s : s.substring(0, cut));
            for (int i = cut < 0 ? 1 : Math.min(20, Integer.parseInt(s.substring(cut + 1))); i > 0 && k != null; i--) all.add(k);
        }
        sets.put(f[0], all.toArray(new Kind[0]));
    }

    /** What its platform is made of; empty when the file says nothing. */
    Kind[] platform(Station s) { Kind[] k = sets.get(s.big ? "b" : "s"); return k == null ? new Kind[0] : k; }

    /** Some km of track to both sides of a station, which lies at start. For its platforms. */
    Way through(Station s) {
        Way best = null;
        double straight = 2;
        for (int i = 0; i < s.tracks.length && i < 8; i++) for (int k = 0; k < i || k == 0 && i == 0; k++) {
            Station a = stations[from[s.tracks[i]] == s.number ? to[s.tracks[i]] : from[s.tracks[i]]], b = stations[from[s.tracks[k]] == s.number ? to[s.tracks[k]] : from[s.tracks[k]]];
            Way out = way(s, a);
            if (i == k) { if (s.tracks.length == 1) best = out.part(8); continue; }
            if (a == b) continue;
            Way in = way(b, s), on = way(s, a);
            // How well one goes on as the other came, over the first km.
            double ax = in.x(in.length()) - in.x(in.length() - 1), ay = in.y(in.length()) - in.y(in.length() - 1), bx = on.x(1) - on.x(0), by = on.y(1) - on.y(0);
            double turn = 1 - (ax * bx + ay * by) / Math.max(1e-12, Math.hypot(ax, ay) * Math.hypot(bx, by));
            if (best == null || turn < straight) { straight = turn; best = on.part(8).after(in.end(8)); }
        }
        return best;
    }

    int tracks() { return from.length; }

    // Each step is written as in Google's "encoded polylines": five bits in a letter, the lowest first.
    private int at;
    private int step() {
        int v = 0, shift = 0, b;
        do { b = lines[at++] - 63; v |= (b & 31) << shift; shift += 5; } while (b >= 32);
        return (v & 1) != 0 ? ~(v >> 1) : v >> 1;
    }

    private synchronized float long1(int i) {
        at = starts[i];
        long lat = 0, lon = 0;
        double sum = 0, px = 0, py = 0;
        for (boolean first = true; at < starts[i + 1]; first = false) {
            lat += step(); lon += step();
            double x = Geo.x(lon / 1e5), y = Geo.y(lat / 1e5);
            if (!first) sum += apart(px, py, x, y);
            if (first || x < west[i]) west[i] = (float) x;
            if (first || x > east[i]) east[i] = (float) x;
            if (first || y < north[i]) north[i] = (float) y;
            if (first || y > south[i]) south[i] = (float) y;
            px = x; py = y;
        }
        return (float) sum;
    }

    /** The track that comes closest to there, or null when none comes within so many km. It leads to where a train with this heading goes. */
    synchronized Way closest(double x, double y, float most, float heading) {
        double room = most / kmPerWorld(y) + 1e-6;
        Way best = null;
        float off = most;
        for (int i = 0; i < km.length; i++) {
            if (from[i] < 0 || x < west[i] - room || x > east[i] + room || y < north[i] - room || y > south[i] + room) continue;
            Way w = alone(i);
            float[] near = w.nearest(x, y, 0);
            if (near[1] < off) { off = near[1]; best = w; }
        }
        if (best == null) return null;
        return best.toward(heading, x, y);
    }

    private Way alone(int t) {
        double[] x = new double[(starts[t + 1] - starts[t]) / 2 + 1], y = new double[x.length];
        int m = 0;
        at = starts[t];
        for (long lat = 0, lon = 0; at < starts[t + 1]; m++) { lat += step(); lon += step(); x[m] = Geo.x(lon / 1e5); y[m] = Geo.y(lat / 1e5); }
        Way w = new Way(Arrays.copyOf(x, m), Arrays.copyOf(y, m), true);
        w.land.add(new Object[] {0f, landOf[t], 0f});
        return w;
    }

    /** From one stop to the next, with the track that leads there from the one before, which may be null. */
    Way way(Station before, Station a, Station b) {
        Way w = way(a, b);
        if (before == null || before == a || !w.known) return w;
        Way first = way(before, a);
        return first.known ? w.after(first) : w;
    }

    /** The shortest way over the tracks, or a straight line when there is none that makes sense. Takes some milliseconds. */
    synchronized Way way(Station a, Station b) {
        int n = stations.length;
        float[] best = new float[n];
        int[] by = new int[n];
        Arrays.fill(best, Float.MAX_VALUE);
        PriorityQueue<float[]> next = new PriorityQueue<>(64, (p, q) -> Float.compare(p[0], q[0]));
        double most = Geo.km(a.lat, a.lon, b.lat, b.lon) * 2.2 + 40;
        best[a.number] = 0; by[a.number] = -1;
        next.add(new float[] {0, a.number});
        while (!next.isEmpty()) {
            float[] p = next.poll();
            int s = (int) p[1];
            if (p[0] > best[s]) continue;
            if (s == b.number) break;
            for (int t : stations[s].tracks) {
                int o = from[t] == s ? to[t] : from[t];
                float far = p[0] + km[t];
                if (far < best[o] && far < most) { best[o] = far; by[o] = t; next.add(new float[] {far, o}); }
            }
        }
        if (a == b || best[b.number] == Float.MAX_VALUE) return new Way(new double[] {a.x, b.x}, new double[] {a.y, b.y}, false);
        List<Integer> back = new ArrayList<>();
        for (int s = b.number; s != a.number; ) { int t = by[s]; back.add(t); s = from[t] == s ? to[t] : from[t]; }
        int room = 0;
        for (int t : back) room += (starts[t + 1] - starts[t]) / 2 + 1;
        double[] x = new double[room], y = new double[room];
        int m = 0, s = a.number;
        float sum = 0;
        List<Object[]> land = new ArrayList<>();
        for (int i = back.size() - 1; i >= 0; i--) {
            int t = back.get(i), first = m;
            at = starts[t];
            for (long lat = 0, lon = 0; at < starts[t + 1]; m++) { lat += step(); lon += step(); x[m] = Geo.x(lon / 1e5); y[m] = Geo.y(lat / 1e5); }
            if (from[t] != s) for (int p = first, q = m - 1; p < q; p++, q--) { double v = x[p]; x[p] = x[q]; x[q] = v; v = y[p]; y[p] = y[q]; y[q] = v; }
            land.add(new Object[] {sum, landOf[t], from[t] == s ? 0f : km[t]});
            sum += km[t];
            s = from[t] == s ? to[t] : from[t];
        }
        Way w = new Way(Arrays.copyOf(x, m), Arrays.copyOf(y, m), true);
        w.land = land;
        return w;
    }

    // ------------------------------------------------------------ how much of a train is drawn

    static final int SHORT = 4;  // While they are drawn larger than they are, a train has only so many vehicles: all of them would cover miles of track.

    /** How many of them are drawn: as many as fit into the real length, and all from where they are drawn in their real size. share: real size to drawn size. */
    static int many(Kind[] set, float share) { return Math.min(set.length, Math.max(SHORT, (int) Math.ceil(set.length * share - 0.01f))); }
    /** Which one is the i-th of them: the last stays the last, and a second locomotive is the first to be left out. */
    static Kind one(Kind[] set, int i, int many) {
        if (i == 0 || many == set.length) return set[i];
        return set[i == many - 1 ? set.length - 1 : set[1] == set[0] ? i + 1 : i];
    }
    /** The meters of those that are drawn. */
    static float long1(Kind[] set, float share) {
        float all = 0;
        for (int i = 0, n = many(set, share); i < n; i++) all += one(set, i, n).metres;
        return all;
    }
}
