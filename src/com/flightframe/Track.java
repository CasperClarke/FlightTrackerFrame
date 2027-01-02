package com.flightframe;

import android.util.JsonReader;
import android.util.JsonToken;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/** The path one aircraft has flown on its current flight. */
final class Track {
    static final class Fix {
        final double t, x, y;  // Unix seconds, world position.
        final float alt;       // Feet; 0 on the ground; NaN when unknown.
        Fix(double t, double lat, double lon, float alt) { this.t = t; x = Geo.x(lon); y = Geo.y(lat); this.alt = alt; }
    }

    final String hex;
    List<Fix> fixes = new ArrayList<>();  // Every point, for the altitude chart.
    List<Fix> line = new ArrayList<>();   // Simplified, for the map.
    double lastT;
    double alarmAt;      // When it began to send the emergency code it sends now, in Unix seconds; 0 when it sends none, or nobody saw it begin.
    private String code = "";  // The last one it was heard with, "" before that.
    Airports airports;  // For the height above the ground; null while they aren't read.

    private final GoArounds rounds = new GoArounds();

    Track(String hex) { this.hex = hex; }

    /** Where it went around on this flight, oldest first. Main thread. */
    List<GoArounds.One> goArounds(Airports airports, boolean sure) {
        rounds.sure = sure;
        if (fixes.isEmpty()) return rounds.all;
        rounds.read(fixes, airports);
        while (!rounds.all.isEmpty() && rounds.all.get(0).t < fixes.get(0).t) rounds.all.remove(0);  // On a flight that was cut off since.
        return rounds.all;
    }

    /** Adds the rows of a trace file that are newer than what is already here. */
    void read(byte[] json) throws IOException {
        double base = Double.NaN;
        List<double[]> rows = new ArrayList<>();  // Taken in only once the whole file has been read.
        List<String> codes = new ArrayList<>();
        try (JsonReader in = new JsonReader(new InputStreamReader(new ByteArrayInputStream(json), "UTF-8"))) {
            in.beginObject();
            while (in.hasNext()) {
                String name = in.nextName();
                if (name.equals("timestamp")) base = in.nextDouble();
                else if (name.equals("trace")) {
                    in.beginArray();
                    while (in.hasNext()) rows.add(row(in, codes));
                    in.endArray();
                } else in.skipValue();
            }
            in.endObject();
        }
        if (Double.isNaN(base)) throw new IOException("no time in the path");
        for (int i = 0; i < rows.size(); i++) {
            double[] r = rows.get(i);
            double t = base + r[0];
            if (t <= lastT) continue;
            sends(codes.get(i), t);
            boolean newLeg = ((int) r[4] & 2) != 0;
            boolean longGap = !fixes.isEmpty() && t - lastT > 5 * 3600;
            if (newLeg || longGap) fixes.clear();
            fixes.add(new Fix(t, r[1], r[2], (float) r[3]));
            lastT = t;
        }
        dropEarlier();
        simplify();
    }

    /** Heard with this transponder code, or "" when it didn't say. */
    private void sends(String now, double t) {
        if (now.isEmpty() || now.equals(code)) return;
        alarmAt = !code.isEmpty() && Distress.is(now) ? t : 0;
        code = now;
    }

    /** Seconds, latitude, longitude, altitude and flags of one row, which has much more. Its transponder code, or "", goes to codes. */
    private static double[] row(JsonReader in, List<String> codes) throws IOException {
        double[] out = {0, 0, 0, Double.NaN, 0};
        String code = "";
        in.beginArray();
        for (int i = 0; i < 3; i++) out[i] = in.nextDouble();
        for (int i = 3; in.hasNext(); i++) {
            JsonToken kind = in.peek();
            if (i == 3 && kind == JsonToken.STRING) out[3] = in.nextString().equals("ground") ? 0 : Double.NaN;
            else if (i == 3 && kind == JsonToken.NUMBER) out[3] = air((float) in.nextDouble());
            else if (i == 6 && kind == JsonToken.NUMBER) out[4] = in.nextInt();
            else if (i == 8 && kind == JsonToken.BEGIN_OBJECT) {
                in.beginObject();
                while (in.hasNext()) if (in.nextName().equals("squawk") && in.peek() == JsonToken.STRING) code = in.nextString(); else in.skipValue();
                in.endObject();
            }
            else in.skipValue();
        }
        in.endArray();
        codes.add(code);
        return out;
    }

    /** Altitudes are by air pressure, so at a sea level airport they can be below 0 in flight. Here 0 means on the ground. */
    static float air(float alt) { return Math.max(1, alt); }

    /** How high a point is above the airfields around it. */
    static float above(Fix f, Airports airports) { return airports == null || !(f.alt > 0) ? f.alt : airports.above(Geo.lat(f.y), Geo.lon(f.x), f.alt); }

    void append(Plane p, double t) {
        if (t <= lastT + 1) return;
        sends(p.drill ? Distress.GENERAL : p.squawk, t);
        Fix f = new Fix(t, p.lat, p.lon, p.ground ? 0 : air(p.sentFt()));
        fixes.add(f);
        line.add(f);
        lastT = t;
        int n = fixes.size();
        boolean justLeft = n > 2 && f.alt > 0 && fixes.get(n - 2).alt > 0 && fixes.get(n - 3).alt == 0;
        if ((justLeft && dropEarlier()) || line.size() > 900) simplify();
    }

    /**
     * Cuts off flights before the current one. The files usually mark where a flight begins, but miss it at some short
     * stops. A stop is at least five minutes on the ground in one place: less is a touch and go, or a false report.
     */
    boolean dropEarlier() {
        int n = fixes.size();
        for (int i = n - 2; i > 0; i--) {
            Fix off = fixes.get(i), before = fixes.get(i - 1);
            if (off.alt == 0 || fixes.get(i + 1).alt == 0) continue;
            int cut = -1;
            if (before.alt == 0) {
                int down = i - 1;
                while (down > 0 && fixes.get(down - 1).alt == 0) down--;
                Fix landed = fixes.get(down);
                if (down > 0 && off.t - landed.t >= 300 && km(landed, off) < 15) cut = off.t - before.t < 300 ? i - 1 : i;
            } else if (off.t - before.t > 1800 && above(before, airports) < 5000) cut = i;  // Out of sight down low: landed there, as in Route.
            if (cut < 0) continue;
            fixes = new ArrayList<>(fixes.subList(cut, n));
            return true;
        }
        return false;
    }

    private static double km(Fix a, Fix b) { return Geo.km(Geo.lat(a.y), Geo.lon(a.x), Geo.lat(b.y), Geo.lon(b.x)); }

    /** True when the path starts at or near the ground, so its start is the takeoff. */
    boolean fromTakeoff() {
        if (fixes.isEmpty()) return false;
        if (fixes.get(0) != asked || airports != askedOf) {  // The card asks at every drawing.
            asked = fixes.get(0); askedOf = airports; low = false;
            for (int i = 0; i < Math.min(3, fixes.size()); i++) low |= above(fixes.get(i), airports) < 2500;
        }
        return low;
    }

    private Fix asked;
    private Airports askedOf;
    private boolean low;

    /** Time the aircraft left the ground, or of the first point. */
    double start() {
        for (Fix f : fixes) if (f.alt > 0) return f.t;
        return fixes.isEmpty() ? 0 : fixes.get(0).t;
    }

    /** Time of the last point off the ground, or 0. */
    double lastAirborne() {
        for (int i = fixes.size() - 1; i >= 0; i--) if (fixes.get(i).alt > 0) return fixes.get(i).t;
        return 0;
    }

    private void simplify() { line = simplify(fixes, 1.5e-7, 600); }  // From about 6 m.

    /** Leaves out points that lie on the way between others, by eps or more until at most so many are left. */
    static List<Fix> simplify(List<Fix> fixes, double eps, int most) {
        List<Fix> out;
        do {
            out = new ArrayList<>();
            int n = fixes.size();
            if (n < 3) return new ArrayList<>(fixes);
            boolean[] keep = new boolean[n];
            keep[0] = keep[n - 1] = true;
            java.util.ArrayDeque<int[]> spans = new java.util.ArrayDeque<>();
            spans.push(new int[] {0, n - 1});
            while (!spans.isEmpty()) {
                int[] s = spans.pop();
                Fix a = fixes.get(s[0]), b = fixes.get(s[1]);
                double dx = b.x - a.x, dy = b.y - a.y, len = Math.hypot(dx, dy), worst = 0;
                int at = -1;
                for (int i = s[0] + 1; i < s[1]; i++) {
                    Fix f = fixes.get(i);
                    double d = len < 1e-12 ? Math.hypot(f.x - a.x, f.y - a.y) : Math.abs((f.x - a.x) * dy - (f.y - a.y) * dx) / len;
                    // Keep points where the altitude changes too, since it colors the line.
                    float part = (float) (i - s[0]) / (s[1] - s[0]), da = Math.abs(f.alt - (a.alt + (b.alt - a.alt) * part));
                    if (da > 2500) d = Math.max(d, eps * da / 2500);
                    if (d > worst) { worst = d; at = i; }
                }
                if (at > 0 && worst > eps) {
                    keep[at] = true;
                    spans.push(new int[] {s[0], at});
                    spans.push(new int[] {at, s[1]});
                }
            }
            for (int i = 0; i < n; i++) if (keep[i]) out.add(fixes.get(i));
            eps *= 2;
        } while (out.size() > most);
        return out;
    }
}
