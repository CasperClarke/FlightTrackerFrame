package com.flightframe;

import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Makes Pittsburgh's lines and stations out of its published timetable, on the frame itself. Whoever gets that data has to agree to its license first and
 * may not pass it on to others who haven't, so it can't come with the app as Boston's and Denver's does (Permit). The same as tools/make_city.py, which
 * CitiesChecks compares it with. Worker only: it goes through 90 MB, most of it the times of buses.
 */
final class Timetable {
    /** The license wants exactly this on whatever is made of the data. */
    static final String NOTICE = "Reproduced with permission granted by Pittsburgh Regional Transit (PRT). The information has been provided by means of a nonexclusive, limited, and revocable license granted by PRT. "
        + "PRT does not guarantee the accuracy, adequacy, completeness, or usefulness of any information. PRT provides this information \"as is\" without warranty of any kind, express or implied, including, but not limited to, "
        + "warranties of merchantability or fitness for a particular purpose and assumes no responsibility for anyone's use of the information.";

    // Route, name, color, as in tools/make_city.py.
    private static final String[][] LINES = {{"RED", "Red Line", "#f0544a"}, {"BLUE", "Blue Line", "#35c5f0"}, {"SLVR", "Silver Line", "#d3d7da"}};
    private static final List<String> BELOW = Arrays.asList("Gateway", "Wood Street", "Steel Plaza", "North Side");
    private static final double EXACT = 10, SAME = 35, CELL = 80;  // Meters: a line may be off by; two ways run along the same track; of a cell in Near.
    private static final double RARE = 0.03, SURE = 0.85;
    private static final int SHORT = 6;

    private Timetable() { }

    // ------------------------------------------------------------ reading

    /** A table of the timetable, line by line. Nothing is made of what isn't asked for: there are a million and a half lines. */
    private static final class Table implements Closeable {
        private final InputStream in;
        private final Map<String, Integer> names = new HashMap<>();
        private byte[] buf = new byte[65536];
        private int from, next, end, fields;
        private final int[] at = new int[64], to = new int[64];
        private boolean over;

        Table(ZipFile z, String name) throws IOException {
            ZipEntry e = z.getEntry(name);
            if (e == null) throw new IOException("no " + name);
            in = z.getInputStream(e);
            if (!next()) throw new IOException("empty " + name);
            for (int i = 0; i < fields; i++) names.put(get(i).replace("\ufeff", ""), i);
        }

        int column(String name) throws IOException { Integer i = names.get(name); if (i == null) throw new IOException("no column " + name); return i; }

        boolean next() throws IOException {
            from = next;
            int i = from;
            boolean quoted = false;
            fields = 0;
            at[0] = 0;
            while (true) {
                if (i == end) {
                    if (over) { if (i == from) return false; break; }
                    if (from > 0) { System.arraycopy(buf, from, buf, 0, end - from); i -= from; end -= from; from = 0; }
                    if (end == buf.length) { if (end > 1 << 20) throw new IOException("a line without an end"); buf = Arrays.copyOf(buf, 2 * end); }
                    int n = in.read(buf, end, buf.length - end);
                    if (n < 0) over = true; else end += n;
                    continue;
                }
                byte b = buf[i];
                if (b == '"') quoted = !quoted;
                else if (!quoted && b == '\n') break;
                else if (!quoted && b == ',' && fields < at.length - 1) { to[fields++] = i - from; at[fields] = i - from + 1; }
                i++;
            }
            to[fields++] = i - from - (i > from && buf[i - 1] == '\r' ? 1 : 0);
            next = Math.min(end, i + 1);
            return true;
        }

        String get(int c) throws IOException {
            if (c >= fields) return "";
            String s = new String(buf, from + at[c], to[c] - at[c], "UTF-8");
            return s.startsWith("\"") && s.length() > 1 ? s.substring(1, s.length() - 1).replace("\"\"", "\"") : s;
        }
        /** Whether that is what stands there: lines of one trip follow each other. */
        boolean is(int c, String s) {
            if (s == null || c >= fields || to[c] - at[c] != s.length()) return false;
            for (int i = 0; i < s.length(); i++) if (buf[from + at[c] + i] != s.charAt(i)) return false;
            return true;
        }
        double number(int c) throws IOException { try { return Double.parseDouble(get(c).trim()); } catch (NumberFormatException e) { throw new IOException("no number: " + get(c)); } }
        @Override public void close() throws IOException { in.close(); }
    }

    // ------------------------------------------------------------ geometry

    private static final double EAST = 111320 * Math.cos(Math.toRadians(42.3)), NORTH = 110540;
    /** In meters, good enough within a city. A point is its latitude and longitude. */
    private static double x(double[] p) { return p[1] * EAST; }
    private static double y(double[] p) { return p[0] * NORTH; }
    private static double apart(double[] a, double[] b) { return Math.hypot(x(a) - x(b), y(a) - y(b)); }
    private static double length(List<double[]> w) { double s = 0; for (int i = 1; i < w.size(); i++) s += apart(w.get(i - 1), w.get(i)); return s; }

    private static double off(double[] p, double[] a, double[] b) {
        double ax = x(a), ay = y(a), dx = x(b) - ax, dy = y(b) - ay, all = dx * dx + dy * dy, t = all == 0 ? 0 : Math.max(0, Math.min(1, ((x(p) - ax) * dx + (y(p) - ay) * dy) / all));
        return Math.hypot(ax + dx * t - x(p), ay + dy * t - y(p));
    }

    /** Without the points that nobody would miss. */
    private static List<double[]> simple(List<double[]> w) {
        boolean[] keep = new boolean[w.size()];
        keep[0] = keep[w.size() - 1] = true;
        List<int[]> todo = new ArrayList<>();
        todo.add(new int[] {0, w.size() - 1});
        while (!todo.isEmpty()) {
            int[] o = todo.remove(todo.size() - 1);
            double far = -1;
            int k = -1;
            for (int i = o[0] + 1; i < o[1]; i++) { double d = off(w.get(i), w.get(o[0]), w.get(o[1])); if (d >= far) { far = d; k = i; } }
            if (far <= EXACT) continue;
            keep[k] = true;
            todo.add(new int[] {o[0], k}); todo.add(new int[] {k, o[1]});
        }
        List<double[]> out = new ArrayList<>();
        for (int i = 0; i < keep.length; i++) if (keep[i]) out.add(w.get(i));
        return out;
    }

    /** With a point at least every so many meters. */
    private static List<double[]> fine(List<double[]> w, double step) {
        List<double[]> out = new ArrayList<>();
        out.add(w.get(0));
        for (int k = 1; k < w.size(); k++) {
            double[] a = w.get(k - 1), b = w.get(k);
            int n = (int) Math.max(1, Math.ceil(apart(a, b) / step));
            for (int i = 1; i <= n; i++) out.add(new double[] {a[0] + (b[0] - a[0]) * i / n, a[1] + (b[1] - a[1]) * i / n});
        }
        return out;
    }

    /** Whether a point is near some way, asked for thousands of points. */
    private static final class Near {
        private final Map<Long, List<double[]>> cells = new HashMap<>();
        Near(List<List<double[]>> ways) { for (List<double[]> w : ways) add(w); }
        private static long key(long a, long b) { return a * 1000003L + b; }
        void add(List<double[]> w) {
            for (double[] p : fine(w, 20)) {
                long k = key((long) Math.floor(x(p) / CELL), (long) Math.floor(y(p) / CELL));
                List<double[]> l = cells.get(k);
                if (l == null) cells.put(k, l = new ArrayList<>());
                l.add(new double[] {x(p), y(p)});
            }
        }
        boolean has(double[] p, double meters) {
            double x = x(p), y = y(p);
            long a = (long) Math.floor(x / CELL), b = (long) Math.floor(y / CELL);
            for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
                List<double[]> l = cells.get(key(a + i, b + j));
                if (l != null) for (double[] q : l) if (Math.hypot(q[0] - x, q[1] - y) < meters) return true;
            }
            return false;
        }
    }

    private static String encode(List<double[]> w) {
        StringBuilder out = new StringBuilder();
        long[] was = {0, 0};
        for (double[] p : w) for (int k = 0; k < 2; k++) {
            long now = (long) Math.rint(p[k] * 1e5), v = now - was[k];
            was[k] = now;
            v = v < 0 ? ~(v << 1) : v << 1;
            while (v >= 32) { out.append((char) ((32 | v & 31) + 63)); v >>= 5; }
            out.append((char) (v + 63));
        }
        return out.toString();
    }

    // ------------------------------------------------------------ making

    /** As people write it: without Station, platforms and capitals. */
    static String name(String s) {
        s = s.trim().replaceAll("\\s+((Track|Gate|Platform)\\s+\\w+|[NSEW]-Bound)$", "").replaceAll("\\s+", " ");
        if (s.toUpperCase(Locale.US).equals(s)) {
            StringBuilder b = new StringBuilder();
            boolean in = false;
            for (char c : s.toCharArray()) { boolean letter = c >= 'A' && c <= 'Z'; b.append(letter && in ? Character.toLowerCase(c) : c); in = letter || in && c == '\''; }
            s = b.toString();
        }
        s = s.replaceAll("\\bMt\\b(?!\\.)", "Mt.").replaceAll("^St\\b(?!\\.)", "St.").replaceAll("\\bAt\\b", "at").replace("Mclaughlin", "McLaughlin").replace("Mcneilly", "McNeilly");
        return s.equals("Union Station") ? s : s.replaceAll("\\s+(Station|Stn)$", "");
    }

    private static final class Trip { String route, way, shape, last; int order = -1; }
    private static final class Shape { String id, route, way; int trips; List<double[]> points = new ArrayList<>(); }
    private static final class Halt { String name; final List<double[]> at = new ArrayList<>(); final List<String> ids = new ArrayList<>(); }

    static void make(File zip, OutputStream to) throws IOException {
        Map<String, Trip> trips = new LinkedHashMap<>();
        Map<String, Shape> wanted = new LinkedHashMap<>();   // By line, direction and shape.
        final Map<String, List<double[]>> shapes = new HashMap<>();
        Set<String> platforms = new HashSet<>();
        Map<String, String[]> stops = new HashMap<>();
        try (ZipFile z = new ZipFile(zip)) {
            Set<String> known = new HashSet<>();
            for (String[] l : LINES) known.add(l[0]);
            Set<String> rail = new HashSet<>();
            try (Table t = new Table(z, "routes.txt")) { int id = t.column("route_id"), type = t.column("route_type"); while (t.next()) if (t.get(type).matches("[012]") && known.contains(t.get(id))) rail.add(t.get(id)); }
            try (Table t = new Table(z, "trips.txt")) {
                int id = t.column("trip_id"), route = t.column("route_id"), way = t.column("direction_id"), shape = t.column("shape_id");
                while (t.next()) {
                    String r = t.get(route);
                    if (!rail.contains(r)) continue;
                    Trip o = new Trip();
                    o.route = r; o.way = t.get(way); o.shape = t.get(shape);
                    trips.put(t.get(id), o);
                    Shape s = wanted.get(r + "\t" + o.way + "\t" + o.shape);
                    if (s == null) { wanted.put(r + "\t" + o.way + "\t" + o.shape, s = new Shape()); s.id = o.shape; s.route = r; s.way = o.way; }
                    s.trips++;
                    shapes.put(o.shape, s.points);
                }
            }
            if (trips.isEmpty()) throw new IOException("no trains");
            final Map<String, TreeMap<Integer, double[]>> sorted = new HashMap<>();
            try (Table t = new Table(z, "shapes.txt")) {
                int id = t.column("shape_id"), n = t.column("shape_pt_sequence"), lat = t.column("shape_pt_lat"), lon = t.column("shape_pt_lon");
                String was = null;
                TreeMap<Integer, double[]> now = null;
                while (t.next()) {
                    if (!t.is(id, was)) { was = t.get(id); now = null; if (shapes.containsKey(was)) { now = sorted.get(was); if (now == null) sorted.put(was, now = new TreeMap<>()); } }
                    if (now != null) now.put((int) t.number(n), new double[] {t.number(lat), t.number(lon)});
                }
            }
            shapes.clear();
            for (Map.Entry<String, TreeMap<Integer, double[]>> e : sorted.entrySet()) if (e.getValue().size() > 1) shapes.put(e.getKey(), new ArrayList<>(e.getValue().values()));
            try (Table t = new Table(z, "stop_times.txt")) {
                int id = t.column("trip_id"), n = t.column("stop_sequence"), stop = t.column("stop_id");
                String was = null;
                Trip now = null;
                while (t.next()) {
                    if (!t.is(id, was)) { was = t.get(id); now = trips.get(was); }
                    if (now == null) continue;
                    String s = t.get(stop);
                    platforms.add(s);
                    int k = (int) t.number(n);
                    if (k > now.order) { now.order = k; now.last = s; }
                }
            }
            try (Table t = new Table(z, "stops.txt")) {
                int id = t.column("stop_id"), name = t.column("stop_name"), lat = t.column("stop_lat"), lon = t.column("stop_lon");
                Integer up = t.names.get("parent_station");
                while (t.next()) { String s = t.get(id); if (platforms.contains(s)) stops.put(s, new String[] {t.get(name), t.get(lat), t.get(lon), up == null ? "" : t.get(up)}); }
            }
        }

        List<String[]> order = new ArrayList<>();
        for (String[] l : LINES) for (Trip t : trips.values()) if (t.route.equals(l[0])) { order.add(l); break; }

        // Where its trains run. Those of the other direction only where they have a track of their own, a block away.
        Map<String, List<List<double[]>>> ways = new HashMap<>();
        for (String[] l : order) {
            int many = 0;
            for (Shape s : wanted.values()) if (s.route.equals(l[0])) many += s.trips;
            List<List<double[]>> have = new ArrayList<>();
            List<Near> near = new ArrayList<>();
            for (String way : new String[] {"0", "1"}) {
                List<Shape> all = new ArrayList<>();
                for (Shape s : wanted.values()) if (s.route.equals(l[0]) && s.way.equals(way) && shapes.containsKey(s.id)) all.add(s);
                final Map<Shape, Double> size = new HashMap<>();
                for (Shape s : all) size.put(s, length(shapes.get(s.id)));
                Collections.sort(all, (a, b) -> Double.compare(size.get(b), size.get(a)));
                for (Shape s : all) {
                    if (s.trips < RARE * many) continue;
                    List<double[]> w = new ArrayList<>(shapes.get(s.id));
                    if (!way.equals("0")) Collections.reverse(w);
                    boolean had = false;
                    for (Near n : near) { boolean every = true; for (double[] p : fine(w, 200)) if (!n.has(p, 2 * SAME)) { every = false; break; } had |= every; }
                    if (had) continue;
                    w = simple(w);
                    have.add(w);
                    near.add(new Near(Collections.singletonList(w)));
                }
            }
            if (have.isEmpty()) throw new IOException("no way for " + l[1]);
            ways.put(l[0], have);
        }

        // Platforms of one station: those with the same parent, or the same name close by.
        List<String> ids = new ArrayList<>(platforms);
        Collections.sort(ids, (a, b) -> a.length() != b.length() ? a.length() - b.length() : a.compareTo(b));
        Map<String, Halt> halts = new TreeMap<>();
        List<String> met = new ArrayList<>();
        Map<String, String> last = new HashMap<>();
        for (String p : ids) {
            String[] s = stops.get(p);
            if (s == null) throw new IOException("no station " + p);
            double[] at;
            try { at = new double[] {Double.parseDouble(s[1].trim()), Double.parseDouble(s[2].trim())}; } catch (NumberFormatException e) { throw new IOException("nowhere: " + p); }
            String label = name(s[0]), code = s[3].isEmpty() ? null : s[3];
            if (code == null) for (String k : met) { Halt h = halts.get(k); if (h.name.equals(label) && apart(h.at.get(0), at) < 300) { code = k; break; } }
            if (code == null) code = p;
            Halt h = halts.get(code);
            if (h == null) { halts.put(code, h = new Halt()); h.name = label; met.add(code); }
            h.at.add(at); h.ids.add(p);
            last.put(p, code);
        }

        StringBuilder out = new StringBuilder("# The lines and stations of Pittsburgh's light rail. Made on this frame from PRT's timetable\n# " + NOTICE + "\n");
        for (String[] l : order) {
            out.append("L\t").append(l[0]).append('\t').append(l[1]).append("\tt\t").append(l[2]).append("\t30\t27\n");
            for (String way : new String[] {"0", "1"}) {
                final Map<String, Integer> n = new LinkedHashMap<>();
                int all = 0;
                for (Trip t : trips.values()) if (t.route.equals(l[0]) && t.way.equals(way) && t.last != null) { String e = last.get(t.last); n.put(e, n.containsKey(e) ? n.get(e) + 1 : 1); all++; }
                if (n.isEmpty()) continue;
                List<String> ends = new ArrayList<>(n.keySet());
                Collections.sort(ends, (a, b) -> n.get(b) - n.get(a));
                out.append("T\t").append(l[0]).append('\t').append(way).append('\t').append(n.get(ends.get(0)) >= SURE * all ? 1 : 0).append('\t');
                for (int i = 0; i < ends.size(); i++) out.append(i == 0 ? "" : ",").append(ends.get(i));
                out.append('\n');
            }
            for (List<double[]> w : ways.get(l[0])) out.append("W\t").append(l[0]).append('\t').append(encode(w)).append('\n');
        }
        pieces(out, order, ways);
        for (Map.Entry<String, Halt> e : halts.entrySet()) {
            Halt h = e.getValue();
            double lat = 0, lon = 0;
            StringBuilder all = new StringBuilder();
            for (double[] p : h.at) { lat += p[0]; lon += p[1]; }
            for (String id : h.ids) all.append(all.length() == 0 ? "" : ",").append(id);
            out.append(String.format(Locale.US, "S\t%s\t%s\t%.5f\t%.5f\tt%s\t%s\n", e.getKey(), h.name, lat / h.at.size(), lon / h.at.size(), BELOW.contains(h.name) ? "u" : "", all));
        }
        to.write(out.toString().getBytes("UTF-8"));
    }

    /** All track once, cut where other lines join or leave, and beside each other the lines that run on it. */
    private static void pieces(StringBuilder out, List<String[]> order, Map<String, List<List<double[]>>> ways) {
        List<Near> near = new ArrayList<>();
        for (String[] l : order) near.add(new Near(ways.get(l[0])));
        Near done = new Near(Collections.<List<double[]>>emptyList());
        for (String[] l : order) for (List<double[]> w : ways.get(l[0])) {
            List<double[]> p = fine(w, 40);
            int n = p.size();
            int[] what = new int[n];  // A bit for each line; 0 where it is drawn already.
            for (int i = 0; i < n; i++) if (!done.has(p.get(i), SAME)) for (int k = 0; k < near.size(); k++) if (near.get(k).has(p.get(i), SAME)) what[i] |= 1 << k;
            for (int i = 0, j; i < n; i = j) {  // Short ones belong to what is before them.
                for (j = i; j < n && what[j] == what[i]; ) j++;
                if (j - i < SHORT && i > 0) Arrays.fill(what, i, j, what[i - 1]);
            }
            for (int i = 0, j; i < n; i = j) {
                for (j = i; j < n && what[j] == what[i]; ) j++;
                if (what[i] == 0 || j - i <= 2) continue;
                String line = encode(simple(new ArrayList<>(p.subList(Math.max(0, i - 1), Math.min(n, j + 1)))));
                int lines = Integer.bitCount(what[i]), at = 0;
                for (int k = 0; k < order.size(); k++) if ((what[i] >> k & 1) != 0) {
                    double side = at++ - (lines - 1) / 2.0;
                    out.append("P\t").append(order.get(k)[2]).append("\tt\t").append(line).append('\t').append(side == Math.rint(side) ? String.valueOf((int) side) : String.valueOf(side)).append('\n');
                }
            }
            done.add(w);
        }
    }
}
